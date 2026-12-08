from __future__ import annotations

import base64
import logging
import re
from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path

from .tts import (
    TARGET_SAMPLE_RATE,
    SynthesizedVoice,
    parse_wav_to_mono_pcm16,
    samples_to_ulaw16k,
    samples_to_wav16k,
)

LOGGER = logging.getLogger("synota_oracle_sidecar.easter_eggs")

EASTER_EGG_DIR = Path(__file__).resolve().parent / "easter_eggs"

_NON_WORD_RE = re.compile(r"[^a-z0-9\s]+")
_MULTI_SPACE_RE = re.compile(r"\s+")

_GAMEPLAY_BLOCKLIST = frozenset(
    {
        "recipe",
        "craft",
        "crafting",
        "mod",
        "mods",
        "biome",
        "boss",
        "tier",
        "quest",
        "server",
        "breed",
        "breeding",
        "drop",
        "drops",
        "milk",
        "milking",
        "leather",
        "beef",
        "steak",
        "feed",
        "feeding",
        "eat",
        "eating",
        "farm",
        "spawn",
        "spawning",
        "tame",
        "kill",
        "boat",
        "lead",
        "leash",
        "pen",
        "fence",
    }
)

_COW_GO_RE = re.compile(
    r"\b(?:what|how)\s+(?:does|do)\s+(?:a\s+|the\s+)?cows?\s+go\b"
    r"|\b(?:a|the)\s+cow\s+goes\s+what\b"
    r"|\bcows?\s+go\s+what\b"
)


@dataclass(frozen=True)
class VerityEasterEgg:
    egg_id: str
    answer: str
    expression: str
    wav_filename: str


CAPITAL_OF_FRANCE_EGG = VerityEasterEgg(
    egg_id="capital_of_france",
    answer="Oh oui oui oui! It is Paris!",
    expression="happy",
    wav_filename="capital_of_france.wav",
)

COW_SAYS_EGG = VerityEasterEgg(
    egg_id="cow_says",
    answer="Oh moo moo moo! I speak that too!",
    expression="happy",
    wav_filename="cow_says.wav",
)


def _normalize_question(raw_question: str) -> tuple[str, list[str], set[str]]:
    lowered = (raw_question or "").lower()
    # Expand common contractions before stripping punctuation so STT/typed variants match evenly.
    lowered = re.sub(r"\bwhat['’]?s\b", "what is", lowered)
    lowered = re.sub(r"\bfrance['’]s\b", "frances", lowered)
    lowered = re.sub(r"\bcow['’]s\b", "cows", lowered)
    cleaned = _NON_WORD_RE.sub(" ", lowered)
    cleaned = _MULTI_SPACE_RE.sub(" ", cleaned).strip()
    tokens = cleaned.split() if cleaned else []
    return cleaned, tokens, set(tokens)


def match_easter_egg(question: str) -> VerityEasterEgg | None:
    """
    Match Verity's hard-coded special-case questions (typed or Push-to-Talk voice)
    while avoiding false positives on normal Minecraft gameplay questions.
    """
    cleaned, tokens, token_set = _normalize_question(question)
    if not tokens or len(tokens) > 22:
        return None
    if token_set & _GAMEPLAY_BLOCKLIST:
        return None

    # 1. "What's the capital of France?" (and close phrasings / typos)
    has_capital = bool(token_set & {"capital", "capitol"})
    has_france = bool(token_set & {"france", "frances", "french"})
    if has_capital and has_france:
        return CAPITAL_OF_FRANCE_EGG

    # 2. "What does the cow say?" (and close phrasings / sound/noise variants)
    has_cow = bool(token_set & {"cow", "cows"})
    if has_cow:
        if token_set & {"say", "says", "saying", "speak", "speaks"}:
            return COW_SAYS_EGG
        if (token_set & {"sound", "sounds", "noise", "noises"}) and (
            token_set & {"what", "how", "make", "makes", "making", "does", "do", "like"}
        ):
            return COW_SAYS_EGG
        if _COW_GO_RE.search(cleaned):
            return COW_SAYS_EGG

    return None


@lru_cache(maxsize=16)
def _load_encoded_egg_audio(wav_filename: str, container: str) -> tuple[str, str, int] | None:
    wav_path = EASTER_EGG_DIR / wav_filename
    if not wav_path.is_file():
        LOGGER.warning("Verity easter-egg audio file missing: %s", wav_path)
        return None
    try:
        raw_wav = wav_path.read_bytes()
        samples, src_rate = parse_wav_to_mono_pcm16(raw_wav)
        if not samples:
            return None
        if container == "wav":
            out_bytes = samples_to_wav16k(samples, src_rate)
            encoding = "wav"
        else:
            out_bytes = samples_to_ulaw16k(samples, src_rate)
            encoding = "ulaw"
        return base64.b64encode(out_bytes).decode("ascii"), encoding, TARGET_SAMPLE_RATE
    except Exception as exc:
        LOGGER.warning("Failed to load Verity easter-egg audio '%s': %s", wav_filename, exc)
        return None


def load_easter_egg_audio(egg: VerityEasterEgg, container: str = "ulaw") -> SynthesizedVoice | None:
    norm_container = "wav" if container == "wav" else "ulaw"
    encoded = _load_encoded_egg_audio(egg.wav_filename, norm_container)
    if encoded is None:
        return None
    audio_b64, encoding, sample_rate = encoded
    return SynthesizedVoice(
        audio_b64=audio_b64,
        encoding=encoding,
        sample_rate=sample_rate,
        spoken_text=egg.answer,
    )
