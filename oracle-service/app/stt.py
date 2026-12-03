from __future__ import annotations

import base64
import logging
import math
import re
import time
from dataclasses import dataclass
from typing import TYPE_CHECKING

from .config import Settings
from .tts import parse_wav_to_mono_pcm16

if TYPE_CHECKING:
    import httpx

LOGGER = logging.getLogger("synota_oracle_sidecar.stt")

MIN_AUDIO_SECONDS = 0.25
MIN_SPEECH_RMS = 35.0
MIN_SPEECH_PEAK = 110

SILENCE_MARKERS: frozenset[str] = frozenset(
    {
        "",
        "[silence]",
        "(silence)",
        "[blank_audio]",
        "(blank audio)",
        "[inaudible]",
        "(inaudible)",
        "[no speech]",
        "(no speech)",
        "[music]",
        "(music)",
        "...",
        ".",
    }
)

MULTI_WS_RE = re.compile(r"\s+")


class SttValidationError(ValueError):
    """Raised when uploaded audio is malformed, too short/long, silent, or produces an empty transcript."""


@dataclass(frozen=True)
class SttResult:
    transcript: str
    provider: str
    model: str
    duration_ms: int
    latency_ms: int


def validate_and_measure_wav(wav_bytes: bytes, max_seconds: int) -> int:
    """
    Validates RIFF WAV PCM audio bytes, rejects clipped/corrupt/oversized/silent clips before
    calling any external API, and returns duration in milliseconds.
    """
    if not wav_bytes or len(wav_bytes) < 44:
        raise SttValidationError("Voice clip is empty or corrupted.")
    max_bytes = max(64_000, int((max_seconds + 2) * 16000 * 2 * 2) + 4096)
    if len(wav_bytes) > max_bytes:
        raise SttValidationError(f"Voice clip exceeds maximum allowed payload size ({max_seconds}s limit).")

    try:
        samples, sample_rate = parse_wav_to_mono_pcm16(wav_bytes)
    except Exception as exc:
        raise SttValidationError(f"Invalid WAV audio payload: {exc}") from exc

    if not samples or sample_rate <= 0:
        raise SttValidationError("Voice clip contains no audio samples.")

    duration_sec = len(samples) / float(sample_rate)
    if duration_sec < MIN_AUDIO_SECONDS:
        raise SttValidationError("Voice clip was too short — hold the Talk to Verity key while speaking.")
    if duration_sec > float(max_seconds) + 1.0:
        raise SttValidationError(f"Voice clip is too long ({duration_sec:.1f}s > {max_seconds}s max).")

    peak = 0
    sum_sq = 0.0
    for s in samples:
        a = abs(s)
        if a > peak:
            peak = a
        sum_sq += float(s) * float(s)
    rms = math.sqrt(sum_sq / len(samples))
    if peak < MIN_SPEECH_PEAK and rms < MIN_SPEECH_RMS:
        raise SttValidationError(
            "No speech detected (audio was silent) — check that your microphone is unmuted in Simple Voice Chat."
        )

    return max(1, int(round(duration_sec * 1000.0)))


def clean_transcript(raw_text: str) -> str:
    if not raw_text:
        return ""
    cleaned = MULTI_WS_RE.sub(" ", raw_text).strip()
    if len(cleaned) >= 2 and (
        (cleaned[0] == '"' and cleaned[-1] == '"')
        or (cleaned[0] == "'" and cleaned[-1] == "'")
    ):
        cleaned = cleaned[1:-1].strip()
    if cleaned.lower() in SILENCE_MARKERS:
        return ""
    # Strip leading/trailing bracketed noise annotations when nothing else remains
    without_tags = re.sub(r"^[\[(][^\])]{1,24}[\])]\s*$", "", cleaned).strip()
    if not without_tags or without_tags.lower() in SILENCE_MARKERS:
        return ""
    return without_tags[:900]


def _redact(text: str, secret: str) -> str:
    if not secret:
        return text
    return text.replace(secret, "[REDACTED]")


async def transcribe_wav_audio(
    client: httpx.AsyncClient,
    settings: Settings,
    wav_bytes: bytes,
    language: str | None = None,
) -> SttResult:
    if not settings.stt_enabled:
        raise RuntimeError("Speech-to-text (STT_ENABLED) is disabled on oracle-service.")
    if not settings.stt_ready:
        raise RuntimeError(
            f"Speech-to-text provider '{settings.stt_provider}' is not configured with a valid API key/endpoint on oracle-service."
        )

    duration_ms = validate_and_measure_wav(wav_bytes, settings.stt_max_seconds)
    start = time.perf_counter()

    if settings.stt_provider == "gemini":
        raw_text = await _transcribe_gemini(client, settings, wav_bytes, language)
    elif settings.stt_provider in {"openai", "groq"}:
        raw_text = await _transcribe_openai_compatible(client, settings, wav_bytes, language)
    else:
        raise RuntimeError(f"Unsupported STT provider '{settings.stt_provider}'. Use auto, gemini, openai, or groq.")

    latency_ms = max(0, int((time.perf_counter() - start) * 1000))
    transcript = clean_transcript(raw_text)
    if not transcript:
        raise SttValidationError("Could not hear a clear question — try speaking a little closer to your mic.")

    return SttResult(
        transcript=transcript,
        provider=settings.stt_provider,
        model=settings.stt_model,
        duration_ms=duration_ms,
        latency_ms=latency_ms,
    )


async def _transcribe_gemini(
    client: httpx.AsyncClient,
    settings: Settings,
    wav_bytes: bytes,
    language: str | None,
) -> str:
    base = settings.stt_base_url.rstrip("/")
    if base.endswith("/openai"):
        base = base[: -len("/openai")]
    model = settings.stt_model.removeprefix("models/")
    url = f"{base}/models/{model}:generateContent"

    lang_hint = f" The speaker is speaking {language}." if language else ""
    instruction = (
        "Transcribe this spoken Minecraft player question verbatim into clean plain text."
        f"{lang_hint} Return ONLY the spoken transcript with no quotes, markdown, or extra commentary. "
        "If the clip contains only silence, breathing, clicks, or unintelligible noise with no spoken words, return an empty string."
    )
    payload = {
        "contents": [
            {
                "parts": [
                    {"text": instruction},
                    {
                        "inlineData": {
                            "mimeType": "audio/wav",
                            "data": base64.b64encode(wav_bytes).decode("ascii"),
                        }
                    },
                ]
            }
        ],
        "generationConfig": {
            "temperature": 0.0,
            "maxOutputTokens": 256,
        },
    }
    headers = {
        "Content-Type": "application/json",
        "Accept": "application/json",
        "User-Agent": "SynotaVeritySidecar/2.0.0",
    }
    if settings.stt_api_key:
        headers["x-goog-api-key"] = settings.stt_api_key

    resp = await client.post(
        url,
        headers=headers,
        json=payload,
        timeout=settings.stt_timeout_seconds,
    )
    if resp.status_code < 200 or resp.status_code >= 300:
        detail = _redact(resp.text[:260].replace("\n", " "), settings.stt_api_key)
        try:
            import httpx

            raise httpx.HTTPStatusError(
                f"Gemini STT HTTP {resp.status_code}: {detail}",
                request=resp.request,
                response=resp,
            )
        except ImportError as exc:
            raise RuntimeError(f"Gemini STT HTTP {resp.status_code}: {detail}") from exc

    data = resp.json()
    candidates = data.get("candidates")
    if not isinstance(candidates, list) or not candidates:
        return ""
    first = candidates[0]
    if not isinstance(first, dict):
        return ""
    content = first.get("content")
    if not isinstance(content, dict):
        return ""
    parts = content.get("parts")
    if not isinstance(parts, list):
        return ""
    texts = [str(p.get("text") or "") for p in parts if isinstance(p, dict) and p.get("text")]
    return " ".join(texts).strip()


async def _transcribe_openai_compatible(
    client: httpx.AsyncClient,
    settings: Settings,
    wav_bytes: bytes,
    language: str | None,
) -> str:
    url = settings.stt_base_url.rstrip("/")
    if not url.endswith("/audio/transcriptions"):
        if url.endswith("/chat/completions"):
            url = url[: -len("/chat/completions")]
        url = f"{url}/audio/transcriptions"

    headers = {
        "Accept": "application/json",
        "User-Agent": "SynotaVeritySidecar/2.0.0",
    }
    if settings.stt_api_key:
        headers["Authorization"] = f"Bearer {settings.stt_api_key}"

    form_data: dict[str, str] = {
        "model": settings.stt_model,
        "response_format": "json",
    }
    if language:
        form_data["language"] = language

    files = {
        "file": ("voice_query.wav", wav_bytes, "audio/wav"),
    }
    resp = await client.post(
        url,
        headers=headers,
        data=form_data,
        files=files,
        timeout=settings.stt_timeout_seconds,
    )
    if resp.status_code < 200 or resp.status_code >= 300:
        detail = _redact(resp.text[:260].replace("\n", " "), settings.stt_api_key)
        try:
            import httpx

            raise httpx.HTTPStatusError(
                f"STT ({settings.stt_provider}) HTTP {resp.status_code}: {detail}",
                request=resp.request,
                response=resp,
            )
        except ImportError as exc:
            raise RuntimeError(f"STT ({settings.stt_provider}) HTTP {resp.status_code}: {detail}") from exc

    data = resp.json()
    if isinstance(data, dict) and isinstance(data.get("text"), str):
        return data["text"].strip()
    return ""
