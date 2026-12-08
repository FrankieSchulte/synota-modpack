from __future__ import annotations

import math
import re
from collections import Counter
from dataclasses import dataclass
from typing import Any

from .indexer import KnowledgeChunk

STOPWORDS: frozenset[str] = frozenset(
    {
        "a", "an", "and", "are", "as", "at", "be", "but", "by", "can", "do", "does",
        "for", "from", "get", "have", "how", "i", "if", "in", "into", "is", "it",
        "its", "me", "my", "no", "not", "of", "on", "or", "out", "so", "that", "the",
        "their", "there", "these", "they", "this", "to", "up", "was", "we", "what",
        "when", "where", "which", "who", "why", "will", "with", "work", "working",
        "you", "your", "minecraft", "mod", "modpack",
    }
)

RECIPE_INTENT_WORDS: frozenset[str] = frozenset(
    {"craft", "crafting", "recipe", "recipes", "ingredient", "ingredients", "make", "making", "smelt", "shaped", "shapeless"}
)
ECONOMY_INTENT_WORDS: frozenset[str] = frozenset(
    {"sell", "selling", "shipping", "bin", "payout", "market", "buy", "buying", "cost", "price", "coin", "coins", "copper", "silver", "gold", "platinum"}
)
COMBAT_INTENT_WORDS: frozenset[str] = frozenset(
    {"boss", "bosses", "armor", "weapon", "weapons", "sword", "gun", "guns", "dps", "manual", "skill", "perk", "perks", "parry", "dodge", "guard", "combat", "trophy"}
)
BIOME_INTENT_WORDS: frozenset[str] = frozenset(
    {"biome", "biomes", "spawn", "spawns", "allium", "shrubland", "ocean", "trench", "aether", "nether", "starlight", "end", "dimension"}
)
MULTIBLOCK_COMPAT_INTENT_WORDS: frozenset[str] = frozenset(
    {"multiblock", "foundry", "reactor", "altar", "pentacle", "hephaestus", "tesla", "array", "capacitor", "compat", "compatibility", "bridge", "storage"}
)
EVENT_LOOT_INTENT_WORDS: frozenset[str] = frozenset(
    {"event", "events", "raid", "raids", "chat", "message", "banner", "toast", "loot", "lootr", "crate", "rarity", "rarities", "beam", "beams", "reroll", "fateweaver", "sleep"}
)
PROGRESSION_INTENT_WORDS: frozenset[str] = frozenset(
    {
        "next", "tier", "tiers", "stage", "stages", "unlock", "unlocks", "boss", "bosses",
        "quest", "quests", "progress", "progression", "locked", "sealed", "cant", "cannot",
        "shoot", "fire", "equip", "wield", "use", "remaining", "trophy", "trophies",
    }
)
QUEST_NEXT_INTENT_WORDS: frozenset[str] = frozenset({"next", "quest", "quests", "chapter", "step", "steps"})

# Matches `namespace:item_path` as a single exact token AND also standard words/numbers
ID_TOKEN_RE = re.compile(r"[a-z0-9_]+:[a-z0-9_/]+")
WORD_TOKEN_RE = re.compile(r"[a-z0-9]+")


def tokenize(text: str) -> list[str]:
    lower = text.lower()
    tokens: list[str] = []

    # Preserve exact Minecraft IDs (e.g. `tconstruct:smeltery_controller`, `synota:tech_proof_t2`)
    for full_id in ID_TOKEN_RE.findall(lower):
        tokens.append(full_id)
        if ":" in full_id:
            ns, path = full_id.split(":", 1)
            if ns and ns not in STOPWORDS:
                tokens.append(ns)
            if path:
                tokens.append(path)

    # Also emit individual alphanumeric tokens for fuzzy lexical matching
    for w in WORD_TOKEN_RE.findall(lower):
        if len(w) >= 2 and w not in STOPWORDS:
            tokens.append(w)

    return tokens


@dataclass(frozen=True)
class RetrievalHit:
    chunk: KnowledgeChunk
    score: float


class HybridRagRetriever:
    """
    Zero-GPU, pure-Python hybrid BM25 + TF-IDF cosine + exact Minecraft ID booster.

    Indexes ~500-2000 modpack chunks in milliseconds and retrieves top-K grounded
    passages in <5ms per request with zero external embedding models or GPU RAM.
    """

    def __init__(self, chunks: list[KnowledgeChunk], k1: float = 1.5, b: float = 0.72) -> None:
        self.chunks = chunks
        self.k1 = k1
        self.b = b
        self.n_docs = len(chunks)

        self._doc_tf: list[Counter[str]] = []
        self._doc_lens: list[int] = []
        self._doc_tfidf_norm: list[float] = []
        self._title_tokens: list[set[str]] = []
        self._exact_ids: list[set[str]] = []
        self._df: Counter[str] = Counter()

        for chunk in chunks:
            toks = tokenize(chunk.text)
            tf = Counter(toks)
            self._doc_tf.append(tf)
            self._doc_lens.append(max(1, len(toks)))
            self._title_tokens.append(set(tokenize(chunk.title)))
            self._exact_ids.append(set(ID_TOKEN_RE.findall(chunk.text.lower())))
            for term in tf.keys():
                self._df[term] += 1

        self.avg_dl = (sum(self._doc_lens) / self.n_docs) if self.n_docs > 0 else 1.0
        self._idf: dict[str, float] = {}
        for term, df in self._df.items():
            # BM25+ smoothed IDF (always positive)
            self._idf[term] = math.log(1.0 + (self.n_docs - df + 0.5) / (df + 0.5))

        # Precompute TF-IDF L2 norms for cosine similarity blend
        for tf in self._doc_tf:
            sq_sum = 0.0
            for term, count in tf.items():
                w = (1.0 + math.log(count)) * self._idf.get(term, 0.0)
                sq_sum += w * w
            self._doc_tfidf_norm.append(math.sqrt(sq_sum) if sq_sum > 0 else 1.0)

    def search(
        self,
        question: str,
        world_context: dict[str, Any] | None = None,
        top_k: int = 6,
    ) -> list[RetrievalHit]:
        if self.n_docs == 0:
            return []

        enriched_query, exact_boost_ids = self._build_enriched_query(question, world_context)
        q_tokens = tokenize(enriched_query)
        if not q_tokens:
            return []

        q_tf = Counter(q_tokens)
        q_weights: dict[str, float] = {}
        q_norm_sq = 0.0
        for term, count in q_tf.items():
            idf = self._idf.get(term)
            if idf is None:
                continue
            w = (1.0 + math.log(count)) * idf
            q_weights[term] = w
            q_norm_sq += w * w
        q_norm = math.sqrt(q_norm_sq) if q_norm_sq > 0 else 1.0

        scored: list[RetrievalHit] = []
        q_term_set = set(q_tf.keys())
        raw_q_words = set(WORD_TOKEN_RE.findall(question.lower()))
        has_recipe_intent = bool(raw_q_words & RECIPE_INTENT_WORDS)
        has_economy_intent = bool(raw_q_words & ECONOMY_INTENT_WORDS)
        has_combat_intent = bool(raw_q_words & COMBAT_INTENT_WORDS)
        has_quest_next_intent = bool(raw_q_words & QUEST_NEXT_INTENT_WORDS)
        has_biome_intent = bool(raw_q_words & BIOME_INTENT_WORDS)
        has_multiblock_compat_intent = bool(raw_q_words & MULTIBLOCK_COMPAT_INTENT_WORDS)
        has_event_loot_intent = bool(raw_q_words & EVENT_LOOT_INTENT_WORDS)

        for idx, chunk in enumerate(self.chunks):
            tf = self._doc_tf[idx]
            dl = self._doc_lens[idx]

            bm25 = 0.0
            dot_tfidf = 0.0
            for term, q_count in q_tf.items():
                doc_freq = tf.get(term, 0)
                if doc_freq <= 0:
                    continue
                idf = self._idf.get(term, 0.0)
                denom = doc_freq + self.k1 * (1.0 - self.b + self.b * (dl / self.avg_dl))
                bm25 += idf * ((doc_freq * (self.k1 + 1.0)) / denom) * (1.0 + 0.15 * min(q_count - 1, 3))

                qw = q_weights.get(term)
                if qw:
                    dw = (1.0 + math.log(doc_freq)) * idf
                    dot_tfidf += qw * dw

            if bm25 <= 0.0:
                continue

            cosine = dot_tfidf / (q_norm * self._doc_tfidf_norm[idx])
            score = bm25 + 3.5 * cosine

            # Boost when title directly mentions query terms
            title_overlap = len(q_term_set & self._title_tokens[idx])
            if title_overlap > 0:
                score += 1.2 * min(title_overlap, 4)

            # Strong boost when exact Minecraft item/block IDs from the question or live look target match
            if exact_boost_ids:
                id_matches = len(exact_boost_ids & self._exact_ids[idx])
                if id_matches > 0:
                    score += 4.5 * min(id_matches, 3)

            # Intent-aware category weighting (keeps live KubeJS/datapack recipes & Shipping Bin trades at the top!)
            if has_recipe_intent and (
                chunk.category == "datapack"
                or (chunk.category == "kubejs" and ("recipe" in chunk.source or "compat" in chunk.source))
            ):
                score *= 1.32
            elif has_economy_intent and (chunk.category == "shippingbin" or "market" in chunk.source):
                score *= 1.22
            elif has_combat_intent and (
                "side_weapons_" in chunk.source
                or "side_armors_compendium" in chunk.source
                or "side_scorched_guns" in chunk.source
                or "compendium" in chunk.source
                or "market_combat_manuals" in chunk.source
                or "side_boss_bestiary" in chunk.source
            ):
                score *= 1.16
            elif has_biome_intent and (
                "biome_tier_" in chunk.source
                or "VERITY_SYSTEMS_MULTIBLOCKS_AND_COMPAT" in chunk.source
                or "MODPACK_GUIDE_AND_VERITY_KB" in chunk.source
            ):
                score *= 1.18
            elif (has_multiblock_compat_intent or has_event_loot_intent) and (
                "VERITY_SYSTEMS_MULTIBLOCKS_AND_COMPAT" in chunk.source
                or "MODPACK_GUIDE_AND_VERITY_KB" in chunk.source
                or "05_compat_" in chunk.source
                or "06_loot_balance" in chunk.source
            ):
                score *= 1.18
            elif has_quest_next_intent and chunk.category == "quests":
                score *= 1.12
            elif chunk.category == "docs":
                score *= 1.05
            elif chunk.category == "quests":
                score *= 1.03

            scored.append(RetrievalHit(chunk=chunk, score=score))

        scored.sort(key=lambda h: h.score, reverse=True)
        return scored[:top_k]

    @staticmethod
    def _build_enriched_query(
        question: str,
        world_context: dict[str, Any] | None,
    ) -> tuple[str, set[str]]:
        parts = [question.strip(), question.strip()]  # Double-weight explicit player question
        exact_ids: set[str] = set(ID_TOKEN_RE.findall(question.lower()))

        if not world_context or not isinstance(world_context, dict):
            return " ".join(parts), exact_ids

        target_entity = world_context.get("target_entity")
        if isinstance(target_entity, dict):
            eid = str(target_entity.get("id") or "").strip()
            ename = str(target_entity.get("name") or "").strip()
            if eid:
                parts.append(eid)
                exact_ids.add(eid.lower())
            if ename:
                parts.append(ename)

        target = world_context.get("target_block")
        if isinstance(target, dict):
            tid = str(target.get("id") or "").strip()
            tname = str(target.get("name") or "").strip()
            if tid and tid != "minecraft:air":
                parts.append(tid)
                exact_ids.add(tid.lower())
            if tname:
                parts.append(tname)

        raw_q_words = set(WORD_TOKEN_RE.findall(question.lower()))
        has_prog_intent = bool(raw_q_words & PROGRESSION_INTENT_WORDS)

        held_lock = world_context.get("held_item_lock")
        if isinstance(held_lock, dict):
            lock_item = str(held_lock.get("item") or "").strip()
            lock_name = str(held_lock.get("display_name") or "").strip()
            lock_stage = str(held_lock.get("stage") or "").strip()
            lock_unlock = str(held_lock.get("how_to_unlock") or "").strip()
            if lock_item:
                parts.append(lock_item)
                exact_ids.add(lock_item.lower())
            if lock_name:
                parts.append(lock_name)
            if lock_stage:
                parts.append(lock_stage)
            if lock_unlock:
                parts.append(lock_unlock[:180])
                exact_ids.update(ID_TOKEN_RE.findall(lock_unlock.lower()))

        target_lock = world_context.get("target_lock")
        if isinstance(target_lock, dict):
            tlock_id = str(target_lock.get("block") or "").strip()
            tlock_name = str(target_lock.get("display_name") or "").strip()
            tlock_stage = str(target_lock.get("stage") or "").strip()
            tlock_unlock = str(target_lock.get("how_to_unlock") or "").strip()
            if tlock_id:
                parts.append(tlock_id)
                exact_ids.add(tlock_id.lower())
            if tlock_name:
                parts.append(tlock_name)
            if tlock_stage:
                parts.append(tlock_stage)
            if tlock_unlock:
                parts.append(tlock_unlock[:180])
                exact_ids.update(ID_TOKEN_RE.findall(tlock_unlock.lower()))

        player = world_context.get("player")
        if isinstance(player, dict):
            for hand_key in ("mainhand", "offhand"):
                hand = player.get(hand_key)
                if isinstance(hand, dict):
                    hid = str(hand.get("id") or "").strip()
                    if hid:
                        parts.append(hid)
                        exact_ids.add(hid.lower())
            prog = player.get("progression")
            if isinstance(prog, dict):
                tier_name = str(prog.get("party_tier_name") or "").strip()
                if tier_name:
                    parts.append(tier_name)
                if has_prog_intent:
                    bc = prog.get("boss_checklist")
                    if isinstance(bc, dict):
                        for k in ("next_tier_name", "next_stage", "missing_proof"):
                            val = str(bc.get(k) or "").strip()
                            if val:
                                parts.append(val)
                        rem_bosses = bc.get("remaining_bosses")
                        if isinstance(rem_bosses, list):
                            for b in rem_bosses[:4]:
                                bs = str(b).strip()
                                if bs:
                                    parts.append(bs)
                        req_txt = str(bc.get("unlock_requirement") or "").strip()
                        if req_txt:
                            exact_ids.update(ID_TOKEN_RE.findall(req_txt.lower()))
                    nq = prog.get("next_quests")
                    if isinstance(nq, dict):
                        chap = str(nq.get("chapter") or "").strip()
                        if chap:
                            parts.append(chap)
                        avail = nq.get("available")
                        if isinstance(avail, list):
                            for qtitle in avail[:4]:
                                qs = str(qtitle).strip()
                                if qs:
                                    parts.append(qs)
            curios = player.get("curios")
            if isinstance(curios, list):
                for entry in curios[:8]:
                    entry_s = str(entry)
                    if "cursed_ring" in entry_s:
                        parts.append(entry_s)
                        exact_ids.add("enigmaticlegacyplus:cursed_ring")

        diagnostics = world_context.get("diagnostics")
        if isinstance(diagnostics, list):
            for finding in diagnostics[:4]:
                if isinstance(finding, dict):
                    cat = str(finding.get("category") or "").strip()
                    msg = str(finding.get("message") or "").strip()
                    if cat:
                        parts.append(cat.replace("_", " "))
                    if msg:
                        exact_ids.update(ID_TOKEN_RE.findall(msg.lower()))

        return " ".join(parts), exact_ids
