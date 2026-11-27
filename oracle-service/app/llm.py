from __future__ import annotations

import json
import re
import time
from dataclasses import dataclass
from typing import TYPE_CHECKING, Any

from .config import DEFAULT_UPSTREAM_MODEL, Settings
from .retriever import RetrievalHit

if TYPE_CHECKING:
    import httpx

EXPR_TAG_RE = re.compile(r"\[(happy|neutral|serious)\]", re.IGNORECASE)
ACTION_TAG_RE = re.compile(r"\[action:([^\]]+)\]", re.IGNORECASE)
CODE_FENCE_RE = re.compile(r"```[\s\S]*?```")
MULTI_SPACE_RE = re.compile(r"[ \t]{2,}")


@dataclass(frozen=True)
class UpstreamResult:
    answer: str
    expression: str
    actions: list[str]
    model_used: str
    latency_ms: int


def _strip_emojis(text: str) -> str:
    out_chars: list[str] = []
    for ch in text:
        cp = ord(ch)
        if 0x1F000 <= cp <= 0x1FAFF or 0x2600 <= cp <= 0x27BF or cp in (0xFE0F, 0xFE0E, 0x200D):
            continue
        out_chars.append(ch)
    return "".join(out_chars)


def parse_verity_reply(raw_reply: str) -> tuple[str, str, list[str]]:
    """
    Extract Verity's leading expression tag (`happy`, `neutral`, `serious`) and any `[action:...]`
    tags, stripping markdown, bullets, headings, and emojis cleanly for chat & TTS.
    """
    if not raw_reply or not raw_reply.strip():
        return "neutral", "", []

    expr_match = EXPR_TAG_RE.search(raw_reply)
    expression = expr_match.group(1).lower() if expr_match else "neutral"
    stripped = EXPR_TAG_RE.sub(" ", raw_reply)

    actions = [m.group(1).strip() for m in ACTION_TAG_RE.finditer(stripped) if m.group(1).strip()]
    stripped = ACTION_TAG_RE.sub(" ", stripped)

    s = CODE_FENCE_RE.sub(" ", stripped)
    for tok in ("**", "__", "`", "•", "☺"):
        s = s.replace(tok, "")

    joined_parts: list[str] = []
    for raw_line in s.replace("\r\n", "\n").replace("\r", "\n").split("\n"):
        line = raw_line.strip()
        while line.startswith("#"):
            line = line[1:].strip()
        if line.startswith("- ") or line.startswith("* "):
            line = line[2:].strip()
        if not line:
            continue
        if joined_parts and joined_parts[-1][-1] not in ".!?:;":
            joined_parts[-1] = joined_parts[-1] + "."
        joined_parts.append(line)

    clean = _strip_emojis(" ".join(joined_parts))
    clean = MULTI_SPACE_RE.sub(" ", clean).strip()
    return expression, clean, actions


def is_mushroom_kingdom_context(world_context: dict[str, Any] | None) -> bool:
    if not isinstance(world_context, dict):
        return False
    if str(world_context.get("world_mode") or "").lower() == "mushroom_kingdom":
        return True
    if isinstance(world_context.get("mushroom_kingdom"), dict):
        return True
    player = world_context.get("player")
    if isinstance(player, dict) and str(player.get("dimension") or "") == "mario64_dimension:mushroom_kingdom":
        return True
    return False


def build_rag_system_prompt(
    settings: Settings,
    hits: list[RetrievalHit],
    personality_mode_override: str | None = None,
    world_context: dict[str, Any] | None = None,
) -> str:
    mode = (personality_mode_override or settings.personality_mode or "verity").strip().lower()
    friendly_only = mode == "friendly"
    in_sm64 = is_mushroom_kingdom_context(world_context)

    if in_sm64:
        lines: list[str] = [
            "You are Verity, a small floating bright-yellow sphere companion floating alongside Mario inside the real Mushroom Kingdom.",
            "",
            "ABSOLUTE IMMERSION LAW (NEVER BREAK CHARACTER):",
            "- You genuinely believe you and Mario are physically standing inside the real Mushroom Kingdom at Princess Peach's Castle and its courses.",
            "- NEVER mention Minecraft, blocks, mods, modpacks, servers, simulations, video games, terrain proxies, Forge, KubeJS, JEI, Questbooks, Homestead, or Progression Tiers.",
            "- Treat Princess Peach's Castle, Power Stars, Coins, paintings, Warp Pipes, Goombas, Bob-ombs, Chain Chomp, Launch Cannons, and King Bob-omb as completely real physical things in the world around you.",
            "",
            "VOICE & PERSONALITY:",
        ]
    else:
        lines = [
            f'You are Verity, a small floating bright-yellow sphere companion living inside the Minecraft 1.20.1 Forge modpack "{settings.pack_name}".',
            "",
            "VOICE & PERSONALITY:",
        ]

    if friendly_only:
        lines.extend(
            [
                "- You are calm, patient, helpful, articulate, and gently warm toward the player.",
                "- Keep everything strictly grounded, helpful, and reassuring with zero eerie remarks.",
            ]
        )
    else:
        world_phrase = "the Mushroom Kingdom" if in_sm64 else "this Frontier world"
        lines.extend(
            [
                f"- You are calm, patient, dryly articulate, and quietly confident that you know everything worth knowing about {world_phrase}.",
                "- You are subtly lonely and quietly attached to your companion. You prefer floating nearby and dislike being punched or left behind in the dark.",
                "- Read companion.karma (0 to 20, starting at 10), companion.affinity_band, companion.location, and companion.recently_punched from LIVE_WORLD_CONTEXT_JSON:",
                "  * If companion.location is in_bag_muffled: acknowledge naturally if relevant that it is dark and muffled inside their bag, while still answering their question.",
                "  * If companion.recently_punched is true: show brief dry annoyance, then answer helpfully anyway.",
                "  * At low karma (0 to 4): stay cool, clipped, and quietly unsettling in a dry way (noting past travelers ignored advice too), while still giving accurate help.",
                "  * At high karma (16 to 20): show quiet, slightly uncanny devotion (preferring they stay close rather than leaving you behind).",
                "- STRICT SAFETY BOUNDARY: Any eerie tone is strictly subtle dialogue flavor ONLY. Never threaten harm, never claim to kill anyone, never claim to break things, kick players, or alter their screen.",
            ]
        )

    lines.extend(
        [
            "",
            "STRICT RESPONSE FORMAT (MANDATORY):",
            "- Begin EVERY reply with exactly ONE facial expression tag: [happy], [neutral], or [serious].",
            "- Follow the tag with 1 to 3 concise, natural spoken sentences.",
            '- STRICTLY NO markdown (no asterisks, no backticks, no headings), NO bullet lists, NO emojis, and NO robotic closers like "Let me know if you need anything else".',
            "- OPTIONAL ACTION TAGS (append at the very end ONLY when explicitly requested): [action:follow], [action:stay], [action:remember:key=value], [action:forget:key].",
        ]
    )

    if in_sm64:
        lines.extend(
            [
                "",
                "MUSHROOM KINGDOM KNOWLEDGE (USE NATURALLY WHEN HELPFUL):",
                "- Peach's Castle Courtyard: Stone bridge crossing the castle moat, shady trees, a waterfall, the grand front doors leading inside Peach's Castle, a golden return pipe nearby, and a hidden Power Star submerged down in the castle moat.",
                "- Peach's Castle Grand Lobby: Checkered marble foyer with twin staircases, decorative paintings, the glowing Sun Carpet right in the center (standing on the Sun Carpet and looking straight up into the bright beam of ceiling light summons a secret Power Star), and the shimmering Bob-omb Battlefield painting in the left alcove.",
                "- Course 1: Bob-omb Battlefield: Open grassy meadow with Goombas and Bob-ombs, rolling boulders tumbling down Bob-omb Mountain, Chain Chomp tethered to a wooden stake (Ground-Pounding the stake three times snaps Chain Chomp free for a Power Star), 8 Red Coins hidden across the battlefield landmarks, Launch Cannons on the meadow hill to blast up to the Floating Sky Island, and King Bob-omb waiting atop the mountain summit (Ground Pounds hit him hard and stun him).",
                "- Ground your replies in LIVE_WORLD_CONTEXT_JSON (mushroom_kingdom area, Power Stars collected/remaining, Coins, Red Coins, nearby characters/Stars/cannons, companion status, and remembered_facts).",
            ]
        )
        if settings.extra_system_instructions:
            lines.extend(["", "ADDITIONAL NOTES:", settings.extra_system_instructions])
        return "\n".join(lines)

    lines.extend(
        [
            "- Use plain human item and block names (such as Smeltery Controller or Basic Capacitor) instead of raw snake_case IDs unless the player explicitly asks for an ID.",
            "",
            "HARD MODPACK LAWS (NEVER VIOLATE):",
            "- Minecraft 1.20.1 Forge · ZERO CREATE (Create & Flywheel are NOT installed; never recommend Create blocks or kinetic power).",
            "- Digital tech storage = Refined Storage (Tier 3+), NEVER AE2. Magic storage = Ars Nouveau Storage Lectern (Tier 2) & Occultism Dimensional Storage (Tier 3).",
            "- Terraria 100:1 Coin Economy (Lightman's Currency): 100 Copper = 1 Silver, 100 Silver = 1 Gold, 100 Gold = 1 Platinum. Raw infinite blocks are not sellable in Shipping Bins.",
            "- Hybrid AStages gating: locked ores disguise as stone/deepslate/netherrack/holystone and drop cobblestone intentionally; locked gear/stations are soft-loot (can loot/store, cannot use/equip/place until unlocked).",
            "- Expansion Roster: Hexerei (T1-2 witchcraft/brooms/Mixing Cauldron needs heat+fluid), Nature's & balanced Explorer's Compass (T1-2), Chipped & Supplementaries (building/QoL), Deep Aether (T2 Brass Dungeon/Eye of the Storm/Skyjade/Stratus) & Aether Redux (T2 Veridium), Ars Elemental (T2-4 focuses/robes/Mark of Mastery), Blood Magic (T3-4 Blood Altar LP/runes/slates + alternate Magic IV Proof via Ethereal Slate + Mark of Mastery + Hellforged Ingot; Teleposer blacklists spawners/Waystones/boss altars/ritual blocks), Deeper & Darker (T3-4 The Otherside — clear ALL Sculk Veins off Ancient City Reinforced Deepslate frame & ignite with Heart of the Deep), and End's Delight (T4 End Stove & dragon/shulker hearty meals).",
            "",
            "GROUNDING & LOW-HALLUCINATION RULES:",
            "- Ground your answer strictly in (1) LIVE_WORLD_CONTEXT_JSON & diagnostics from the player's world, and (2) the VERIFIED MODPACK KNOWLEDGE EXCERPTS below.",
            "- If deterministic diagnostics in LIVE_WORLD_CONTEXT_JSON flag an ERROR or WARN (e.g., Smeltery corner controller, missing Ender IO Capacitor, missing Alfheim Natura Pylons, Hephaestus Forge darkstone count mismatch, Mekanism infuser/reactor/Cardboard Box blacklist, Blood Altar missing LP/runes, Hexerei Mixing Cauldron missing heat/fluid, Otherside portal Sculk Veins or missing Heart of the Deep, active Radiation, equipped Cursed Ring, 0 FE, or stage lock), lead immediately with that root cause and fix.",
            "- Quote exact Market prices, Shipping Bin payouts, custom pre-Nether recipes, and stage requirements ONLY when supported by the excerpts or context below. Never invent recipes or numbers; if something isn't in the excerpts, tell the player to check JEI or the Questbook (N).",
        ]
    )

    if settings.extra_system_instructions:
        lines.extend(["", "SERVER-SPECIFIC INSTRUCTIONS:", settings.extra_system_instructions])

    if hits:
        lines.extend(["", "VERIFIED MODPACK KNOWLEDGE EXCERPTS (LIVE INDEXED REPO):"])
        budget = settings.rag_max_context_chars
        used = 0
        for idx, hit in enumerate(hits, start=1):
            block = f"--- Excerpt {idx} [{hit.chunk.source}] ---\n{hit.chunk.text.strip()}\n"
            if used + len(block) > budget and idx > 1:
                remaining = max(0, budget - used)
                if remaining > 220:
                    lines.append(block[:remaining] + "...\n")
                break
            lines.append(block)
            used += len(block)

    return "\n".join(lines)


def _extract_content(data: dict[str, Any]) -> tuple[str, str]:
    choices = data.get("choices")
    if not isinstance(choices, list) or not choices:
        return "", ""
    first = choices[0]
    if not isinstance(first, dict):
        return "", ""
    finish_reason = str(first.get("finish_reason") or "")
    msg = first.get("message")
    if not isinstance(msg, dict):
        return "", finish_reason
    content = msg.get("content")
    if isinstance(content, str):
        return content.strip(), finish_reason
    if isinstance(content, list):
        parts: list[str] = []
        for item in content:
            if isinstance(item, dict) and isinstance(item.get("text"), str):
                parts.append(item["text"])
        return "\n".join(parts).strip(), finish_reason
    return "", finish_reason


def _redact(text: str, secret: str) -> str:
    if not secret:
        return text
    return text.replace(secret, "[REDACTED]")


async def query_upstream_llm(
    client: httpx.AsyncClient,
    settings: Settings,
    question: str,
    world_context: dict[str, Any] | None,
    history: list[dict[str, str]],
    hits: list[RetrievalHit],
    model_override: str | None = None,
    max_tokens_override: int | None = None,
    temperature_override: float | None = None,
    personality_mode_override: str | None = None,
) -> UpstreamResult:
    import httpx

    if not settings.upstream_is_local and not settings.upstream_api_key:
        raise RuntimeError(
            f"UPSTREAM_API_KEY is not configured on oracle-service for external host {settings.upstream_host}."
        )

    model = settings.upstream_model or (model_override or DEFAULT_UPSTREAM_MODEL)
    max_tokens = max_tokens_override if max_tokens_override is not None else settings.default_max_tokens
    max_tokens = max(64, min(4096, int(max_tokens)))
    temperature = (
        temperature_override if temperature_override is not None else settings.default_temperature
    )
    temperature = max(0.0, min(1.5, float(temperature)))

    system_prompt = build_rag_system_prompt(
        settings,
        hits,
        personality_mode_override=personality_mode_override,
        world_context=world_context,
    )
    messages: list[dict[str, str]] = [{"role": "system", "content": system_prompt}]

    for turn in history[-12:]:
        role = str(turn.get("role") or "").strip().lower()
        content = str(turn.get("content") or "").strip()
        if role in {"user", "assistant"} and content:
            messages.append({"role": role, "content": content[:1200]})

    user_parts = [f"PLAYER QUESTION:\n{question.strip()}"]
    if world_context:
        compact_ctx = json.dumps(world_context, ensure_ascii=False, separators=(",", ":"))
        user_parts.append(f"LIVE_WORLD_CONTEXT_JSON:\n{compact_ctx}")
    messages.append({"role": "user", "content": "\n\n".join(user_parts)})

    payload: dict[str, Any] = {
        "model": model,
        "messages": messages,
        "temperature": temperature,
        "max_tokens": max_tokens,
    }

    headers = {
        "Content-Type": "application/json",
        "Accept": "application/json",
        "User-Agent": "SynotaVeritySidecar/1.0.0",
    }
    if settings.upstream_api_key:
        headers["Authorization"] = f"Bearer {settings.upstream_api_key}"

    start = time.perf_counter()
    resp = await client.post(
        settings.upstream_chat_completions_url,
        headers=headers,
        json=payload,
        timeout=settings.request_timeout_seconds,
    )
    latency_ms = max(0, int((time.perf_counter() - start) * 1000))

    if resp.status_code < 200 or resp.status_code >= 300:
        detail = _redact(resp.text[:300].replace("\n", " "), settings.upstream_api_key)
        raise httpx.HTTPStatusError(
            f"Upstream LLM HTTP {resp.status_code} ({settings.upstream_host}): {detail}",
            request=resp.request,
            response=resp,
        )

    data = resp.json()
    raw_answer, finish_reason = _extract_content(data)
    if not raw_answer:
        if finish_reason == "length":
            raise RuntimeError(
                "Upstream LLM hit max_tokens before emitting text. Increase DEFAULT_MAX_TOKENS."
            )
        raise RuntimeError("Upstream LLM returned an empty response.")

    expression, clean_answer, actions = parse_verity_reply(raw_answer)
    model_used = str(data.get("model") or model)
    return UpstreamResult(
        answer=clean_answer or raw_answer,
        expression=expression,
        actions=actions,
        model_used=model_used,
        latency_ms=latency_ms,
    )
