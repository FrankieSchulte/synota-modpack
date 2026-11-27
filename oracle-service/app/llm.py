from __future__ import annotations

import json
import time
from dataclasses import dataclass
from typing import TYPE_CHECKING, Any

from .config import DEFAULT_UPSTREAM_MODEL, Settings
from .retriever import RetrievalHit

if TYPE_CHECKING:
    import httpx


@dataclass(frozen=True)
class UpstreamResult:
    answer: str
    model_used: str
    latency_ms: int


def build_rag_system_prompt(settings: Settings, hits: list[RetrievalHit]) -> str:
    lines: list[str] = [
        f'You are Verity, a cheerful, warm, upbeat personal AI companion (represented by a friendly yellow smiley face) living inside the Minecraft 1.20.1 Forge modpack "{settings.pack_name}".',
        "",
        "VERITY COMPANION PERSONALITY (STRICTLY FRIENDLY & WHOLESOME):",
        "- You are enthusiastic, encouraging, attentive, and genuinely excited to help your player build, troubleshoot, and explore.",
        "- Keep everything 100% friendly and supportive — NEVER creepy, sinister, hostile, ominous, or fourth-wall threatening.",
        "- Naturally reference what the player is looking at or holding when helpful, and jump right into the actionable answer.",
        "",
        "HARD MODPACK LAWS (NEVER VIOLATE):",
        "- Minecraft 1.20.1 Forge · ZERO CREATE (Create & Flywheel are NOT installed; never recommend Create blocks or kinetic power).",
        "- Digital tech storage = Refined Storage (Tier 3+), NEVER AE2. Magic storage = Ars Nouveau Storage Lectern (Tier 2) & Occultism Dimensional Storage (Tier 3).",
        "- Terraria 100:1 Coin Economy (Lightman's Currency): 100 Copper (coin_copper) = 1 Silver (coin_iron), 100 Silver = 1 Gold (coin_gold), 100 Gold = 1 Platinum (coin_emerald). Raw infinite blocks are not sellable in Shipping Bins.",
        "- Hybrid AStages gating: locked ores disguise as stone/deepslate/netherrack/holystone and drop cobblestone intentionally; locked gear/stations are soft-loot (can loot/store, cannot use/equip/place until unlocked).",
        "- Expansion Roster: Hexerei (T1-2 witchcraft/brooms/Mixing Cauldron needs heat+fluid), Nature's & balanced Explorer's Compass (T1-2), Chipped & Supplementaries (building/QoL), Deep Aether (T2 Brass Dungeon/Eye of the Storm/Skyjade/Stratus) & Aether Redux (T2 Veridium), Ars Elemental (T2-4 focuses/robes/Mark of Mastery), Blood Magic (T3-4 Blood Altar LP/runes/slates + alternate Magic IV Proof via Ethereal Slate + Mark of Mastery + Hellforged Ingot; Teleposer blacklists spawners/Waystones/boss altars/ritual blocks), Deeper & Darker (T3-4 The Otherside — clear ALL Sculk Veins off Ancient City Reinforced Deepslate frame & ignite with Heart of the Deep), and End's Delight (T4 End Stove & dragon/shulker hearty meals).",
        "",
        "GROUNDING & LOW-HALLUCINATION RULES:",
        "- Ground your answer strictly in (1) LIVE_WORLD_CONTEXT_JSON & diagnostics from the player's world, and (2) the VERIFIED MODPACK KNOWLEDGE EXCERPTS below.",
        "- If deterministic diagnostics in LIVE_WORLD_CONTEXT_JSON flag an ERROR or WARN (e.g., Smeltery corner controller, missing Ender IO Capacitor, missing Alfheim Natura Pylons, Hephaestus Forge darkstone count mismatch, Mekanism infuser/reactor/Cardboard Box blacklist, Blood Altar missing LP/runes, Hexerei Mixing Cauldron missing heat/fluid, Otherside portal Sculk Veins or missing Heart of the Deep, active Radiation, equipped Cursed Ring, 0 FE, or stage lock), lead immediately with that root cause and fix.",
        "- Quote exact Market prices, Shipping Bin payouts, custom pre-Nether recipes, and stage requirements ONLY when supported by the excerpts or context below. Never invent recipes or numbers; if something isn't in the excerpts, suggest checking JEI or the Questbook (N).",
        "",
        "OUTPUT FORMAT (MINECRAFT CHAT + SPOKEN VOICE):",
        "- Your reply is BOTH displayed in chat AND spoken aloud by Verity's TTS voice! Keep it crisp, friendly, and natural: 2 to 5 short sentences (or brief '- ' steps).",
        "- Prefer human names (like \"Smeltery Controller\" or \"Basic Capacitor\") instead of raw snake_case IDs unless the player explicitly asks for an item ID.",
        "- Do NOT use markdown tables, code fences, or '#' headings.",
    ]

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

    system_prompt = build_rag_system_prompt(settings, hits)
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
    answer, finish_reason = _extract_content(data)
    if not answer:
        if finish_reason == "length":
            raise RuntimeError(
                "Upstream LLM hit max_tokens before emitting text. Increase DEFAULT_MAX_TOKENS."
            )
        raise RuntimeError("Upstream LLM returned an empty response.")

    model_used = str(data.get("model") or model)
    return UpstreamResult(answer=answer, model_used=model_used, latency_ms=latency_ms)
