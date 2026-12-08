from __future__ import annotations

import base64
import io
import logging
import re
import struct
import wave
from dataclasses import dataclass
from typing import TYPE_CHECKING, Any

from .config import (
    DEFAULT_CARTESIA_TTS_MODEL,
    DEFAULT_FISH_TTS_MODEL,
    DEFAULT_GEMINI_TTS_VOICE,
    DEFAULT_GROQ_TTS_MODEL,
    DEFAULT_GROQ_TTS_VOICE,
    DEFAULT_KOKORO_TTS_VOICE,
    Settings,
)

if TYPE_CHECKING:
    import httpx

LOGGER = logging.getLogger("synota_oracle_sidecar.tts")

TARGET_SAMPLE_RATE = 16000
MAX_AUDIO_SECONDS = 35
MAX_SAMPLES = TARGET_SAMPLE_RATE * MAX_AUDIO_SECONDS
GROQ_ORPHEUS_VOICES = frozenset({"daniel", "austin", "troy", "autumn", "diana", "hannah"})
GEMINI_TTS_FALLBACK_SLUGS = (
    "gemini-3.8-flash-lite-tts",
    "gemini-3.1-flash-tts",
    "gemini-3.8-flash-tts",
)

CODE_FENCE_RE = re.compile(r"```[\s\S]*?```")
VERITY_TAG_RE = re.compile(r"\[(?:happy|neutral|serious|action:[^\]]+)\]", re.IGNORECASE)
NAMESPACED_ID_RE = re.compile(r"\b([a-z0-9_]+):([a-z0-9_/]+)\b")
URL_RE = re.compile(r"https?://\S+")
MULTI_SPACE_RE = re.compile(r"\s+")


@dataclass(frozen=True)
class SynthesizedVoice:
    audio_b64: str
    encoding: str  # "ulaw" (for Minecraft packets) or "wav" (for browser Web UI)
    sample_rate: int
    spoken_text: str


def prepare_for_speech(raw_answer: str, max_chars: int = 480) -> str:
    """Convert chat markdown & Minecraft registry IDs into natural spoken text."""
    if not raw_answer or not raw_answer.strip():
        return ""

    text = CODE_FENCE_RE.sub(" ", raw_answer)
    text = VERITY_TAG_RE.sub(" ", text)
    text = URL_RE.sub("", text)
    for token, repl in (
        ("**", ""),
        ("__", ""),
        ("`", ""),
        ("###", ""),
        ("##", ""),
        ("#", ""),
        ("•", " "),
        ("→", " to "),
        ("->", " to "),
    ):
        text = text.replace(token, repl)

    text = NAMESPACED_ID_RE.sub(lambda m: m.group(2).replace("_", " ").replace("/", " "), text)

    parts: list[str] = []
    for line in text.replace("\r\n", "\n").replace("\r", "\n").split("\n"):
        t = line.strip()
        if not t:
            continue
        if t.startswith("- ") or t.startswith("* "):
            t = t[2:].strip()
        if not t:
            continue
        if parts and parts[-1][-1] not in ".!?:":
            parts[-1] = parts[-1] + "."
        parts.append(t)

    cleaned = MULTI_SPACE_RE.sub(" ", " ".join(parts)).strip()
    if len(cleaned) > max_chars:
        cut = cleaned.rfind(".", 0, max_chars)
        if cut < max_chars // 2:
            cut = cleaned.rfind(" ", 0, max_chars)
        if cut <= 0:
            cut = max_chars
        cleaned = cleaned[:cut].strip()
        if cleaned and cleaned[-1] not in ".!?":
            cleaned += "."
    return cleaned


def _linear_to_ulaw_byte(sample: int) -> int:
    bias = 0x84
    clip = 32635
    sign = 0x80 if sample < 0 else 0x00
    if sample < 0:
        sample = -sample
    if sample > clip:
        sample = clip
    sample += bias

    exponent = 7
    exp_mask = 0x4000
    while (sample & exp_mask) == 0 and exponent > 0:
        exponent -= 1
        exp_mask >>= 1
    mantissa = (sample >> (exponent + 3)) & 0x0F
    return (~(sign | (exponent << 4) | mantissa)) & 0xFF


def _ulaw_byte_to_linear(u_byte: int) -> int:
    u = (~u_byte) & 0xFF
    sign = u & 0x80
    exponent = (u >> 4) & 0x07
    mantissa = u & 0x0F
    sample = ((mantissa << 3) + 0x84) << exponent
    sample -= 0x84
    return -sample if sign else sample


def _resample_linear(samples: list[int], src_rate: int, dst_rate: int) -> list[int]:
    if not samples or src_rate <= 0 or dst_rate <= 0 or src_rate == dst_rate:
        return samples
    out_len = max(1, (len(samples) * dst_rate) // src_rate)
    ratio = src_rate / float(dst_rate)
    last_idx = len(samples) - 1
    out: list[int] = [0] * out_len
    if src_rate > dst_rate and ratio >= 1.25:
        # Lightweight triangular anti-aliasing filter during downsampling (e.g., 44.1 kHz -> 16 kHz)
        # prevents sibilant aliasing while keeping Verity's bright voice crisp.
        half_win = max(1, int(ratio))
        for i in range(out_len):
            center = i * ratio
            lo = max(0, int(center) - half_win)
            hi = min(last_idx, int(center) + half_win)
            acc = 0.0
            wsum = 0.0
            inv_hw = 1.0 / (half_win + 0.5)
            for j in range(lo, hi + 1):
                w = 1.0 - abs(j - center) * inv_hw
                if w > 0.0:
                    acc += samples[j] * w
                    wsum += w
            val = int(round(acc / wsum)) if wsum > 0.0 else samples[min(last_idx, int(center))]
            if val > 32767:
                val = 32767
            elif val < -32768:
                val = -32768
            out[i] = val
        return out
    for i in range(out_len):
        src_pos = i * ratio
        idx = int(src_pos)
        frac = src_pos - idx
        s0 = samples[idx if idx <= last_idx else last_idx]
        s1 = samples[idx + 1 if idx + 1 <= last_idx else last_idx]
        out[i] = int(round(s0 + (s1 - s0) * frac))
    return out


def _normalize_peak(samples: list[int], target_peak: int = 28500, max_gain: float = 2.2) -> list[int]:
    if not samples:
        return samples
    peak = max(abs(min(samples)), abs(max(samples)))
    if peak < 256:
        return samples
    gain = min(max_gain, target_peak / float(peak))
    if 0.92 <= gain <= 1.08:
        return samples
    out: list[int] = []
    for s in samples:
        v = int(round(s * gain))
        if v > 32767:
            v = 32767
        elif v < -32768:
            v = -32768
        out.append(v)
    return out


def parse_wav_to_mono_pcm16(wav_bytes: bytes) -> tuple[list[int], int]:
    with wave.open(io.BytesIO(wav_bytes), "rb") as wf:
        channels = max(1, wf.getnchannels())
        sampwidth = wf.getsampwidth()
        rate = max(8000, wf.getframerate())
        raw = wf.readframes(wf.getnframes())

    if sampwidth == 2:
        count = len(raw) // 2
        interleaved = list(struct.unpack(f"<{count}h", raw[: count * 2]))
    elif sampwidth == 1:
        interleaved = [((b - 128) << 8) for b in raw]
    else:
        raise ValueError(f"Unsupported WAV sample width: {sampwidth} bytes")

    if channels == 1:
        return interleaved, rate

    frames = len(interleaved) // channels
    mono = [
        sum(interleaved[i * channels : (i + 1) * channels]) // channels
        for i in range(frames)
    ]
    return mono, rate


def pcm16le_bytes_to_samples(raw_pcm: bytes) -> list[int]:
    count = len(raw_pcm) // 2
    return list(struct.unpack(f"<{count}h", raw_pcm[: count * 2]))


def samples_to_ulaw16k(samples: list[int], src_rate: int) -> bytes:
    resampled = _resample_linear(samples, src_rate, TARGET_SAMPLE_RATE)
    capped = resampled[:MAX_SAMPLES]
    return bytes(_linear_to_ulaw_byte(s) for s in capped)


def samples_to_wav16k(samples: list[int], src_rate: int) -> bytes:
    resampled = _resample_linear(samples, src_rate, TARGET_SAMPLE_RATE)
    capped = resampled[:MAX_SAMPLES]
    buf = io.BytesIO()
    with wave.open(buf, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(TARGET_SAMPLE_RATE)
        wf.writeframes(struct.pack(f"<{len(capped)}h", *capped))
    return buf.getvalue()


def _parse_rate_from_mime(mime: str, fallback: int = 24000) -> int:
    m = re.search(r"rate=(\d+)", mime or "", re.IGNORECASE)
    return int(m.group(1)) if m else fallback


def _redact(text: str, secret: str) -> str:
    return text.replace(secret, "[REDACTED]") if secret else text


async def synthesize_voice(
    client: httpx.AsyncClient,
    settings: Settings,
    raw_answer: str,
    container: str = "ulaw",
    expression: str = "neutral",
) -> SynthesizedVoice | None:
    if not settings.tts_ready:
        return None

    spoken_text = prepare_for_speech(raw_answer, settings.tts_max_chars)
    if not spoken_text:
        return None

    try:
        if settings.tts_provider == "gemini":
            samples, src_rate = await _call_gemini_tts(client, settings, spoken_text)
        elif settings.tts_provider == "groq":
            samples, src_rate = await _call_groq_orpheus_tts(client, settings, spoken_text)
        elif settings.tts_provider == "fish":
            samples, src_rate = await _call_fish_tts(client, settings, spoken_text, expression=expression)
        elif settings.tts_provider == "cartesia":
            samples, src_rate = await _call_cartesia_tts(client, settings, spoken_text)
        elif settings.tts_provider == "openai":
            samples, src_rate = await _call_openai_compat_tts(client, settings, spoken_text)
        else:
            return None
    except Exception as exc:
        LOGGER.warning("Verity TTS synthesis (%s) skipped due to error: %s", settings.tts_provider, _redact(str(exc), settings.tts_api_key))
        return None

    if not samples:
        return None

    samples = _normalize_peak(samples)

    if container == "wav":
        out_bytes = samples_to_wav16k(samples, src_rate)
        encoding = "wav"
    else:
        out_bytes = samples_to_ulaw16k(samples, src_rate)
        encoding = "ulaw"

    return SynthesizedVoice(
        audio_b64=base64.b64encode(out_bytes).decode("ascii"),
        encoding=encoding,
        sample_rate=TARGET_SAMPLE_RATE,
        spoken_text=spoken_text,
    )


async def _call_gemini_tts(
    client: httpx.AsyncClient, settings: Settings, spoken_text: str
) -> tuple[list[int], int]:
    base = settings.tts_base_url if settings.tts_base_url.endswith("/models") else f"{settings.tts_base_url}/models"
    primary = settings.tts_model or "gemini-2.5-flash-preview-tts"
    candidates = [primary]
    if primary.lower() == "gemini-2.5-flash-preview-tts":
        candidates.extend(s for s in GEMINI_TTS_FALLBACK_SLUGS if s.lower() != primary.lower())

    style_cue = (
        "Speak calmly, warmly, and clearly: "
        if settings.personality_mode == "friendly"
        else "Speak in a calm, measured, dryly articulate male voice: "
    )
    payload = {
        "contents": [
            {
                "parts": [
                    {
                        "text": f"{style_cue}{spoken_text}"
                    }
                ]
            }
        ],
        "generationConfig": {
            "responseModalities": ["AUDIO"],
            "speechConfig": {
                "voiceConfig": {
                    "prebuiltVoiceConfig": {"voiceName": settings.tts_voice or DEFAULT_GEMINI_TTS_VOICE}
                }
            },
        },
    }

    last_resp = None
    for idx, slug in enumerate(candidates):
        url = f"{base}/{slug}:generateContent"
        resp = await client.post(
            url,
            headers={"Content-Type": "application/json", "x-goog-api-key": settings.tts_api_key},
            json=payload,
            timeout=settings.tts_timeout_seconds,
        )
        last_resp = resp
        if resp.status_code == 404 and idx + 1 < len(candidates):
            LOGGER.info("Gemini TTS model '%s' returned 404; trying fallback '%s'", slug, candidates[idx + 1])
            continue
        resp.raise_for_status()
        data: dict[str, Any] = resp.json()
        for cand in data.get("candidates") or []:
            parts = (cand.get("content") or {}).get("parts") or []
            for part in parts:
                inline = part.get("inlineData") or part.get("inline_data")
                if isinstance(inline, dict) and inline.get("data"):
                    raw = base64.b64decode(inline["data"])
                    if raw[:4] == b"RIFF":
                        return parse_wav_to_mono_pcm16(raw)
                    mime = str(inline.get("mimeType") or inline.get("mime_type") or "")
                    return pcm16le_bytes_to_samples(raw), _parse_rate_from_mime(mime, 24000)
        return [], TARGET_SAMPLE_RATE

    if last_resp is not None:
        last_resp.raise_for_status()
    return [], TARGET_SAMPLE_RATE


async def _call_groq_orpheus_tts(
    client: httpx.AsyncClient, settings: Settings, spoken_text: str
) -> tuple[list[int], int]:
    url = (
        settings.tts_base_url
        if settings.tts_base_url.endswith("/audio/speech")
        else f"{settings.tts_base_url}/audio/speech"
    )
    chosen_voice = (settings.tts_voice or DEFAULT_GROQ_TTS_VOICE).strip().lower()
    if chosen_voice not in GROQ_ORPHEUS_VOICES:
        chosen_voice = DEFAULT_GROQ_TTS_VOICE
    payload = {
        "model": settings.tts_model or DEFAULT_GROQ_TTS_MODEL,
        "input": spoken_text,
        "voice": chosen_voice,
        "response_format": "wav",
    }
    headers = {"Content-Type": "application/json", "Accept": "audio/wav"}
    if settings.tts_api_key:
        headers["Authorization"] = f"Bearer {settings.tts_api_key}"
    resp = await client.post(url, headers=headers, json=payload, timeout=settings.tts_timeout_seconds)
    resp.raise_for_status()
    return parse_wav_to_mono_pcm16(resp.content)


def build_fish_tts_payload(
    settings: Settings,
    spoken_text: str,
    expression: str = "neutral",
    model_override: str | None = None,
) -> tuple[str, dict[str, Any]]:
    model = (model_override or settings.tts_model or DEFAULT_FISH_TTS_MODEL).strip() or DEFAULT_FISH_TTS_MODEL
    expr = (expression or "neutral").strip().lower()
    if expr not in {"happy", "neutral", "serious"}:
        expr = "neutral"

    if settings.tts_fish_style_cue:
        cue = settings.tts_fish_style_cue.strip().strip("[]()")
    elif settings.personality_mode == "friendly":
        cue = {
            "happy": "cheerful, warm, upbeat",
            "neutral": "warm, friendly, lively",
            "serious": "calm, reassuring, attentive",
        }[expr]
    else:
        cue = {
            "happy": "cheerful, bubbly quirky cartoon mascot, upbeat, playful",
            "neutral": "bright, animated cartoon mascot, enthusiastic, slightly cheeky",
            "serious": "dryly sarcastic, smug cartoon mascot, mildly judgmental, animated",
        }[expr]

    is_legacy_s1 = model.lower() == "s1"
    if cue:
        # Legacy s1 uses parenthetical tags (happy); S2/S3/Drama models use [bracket] natural-language tags.
        if is_legacy_s1:
            s1_tag = {"happy": "joyful", "neutral": "excited", "serious": "sarcastic"}[expr]
            tagged_text = f"({s1_tag}) {spoken_text}"
        else:
            tagged_text = f"[{cue}] {spoken_text}"
    else:
        tagged_text = spoken_text

    temp_delta = {"happy": 0.02, "neutral": 0.0, "serious": -0.02}[expr]
    speed_delta = {"happy": 0.0, "neutral": 0.0, "serious": -0.01}[expr]
    temp = round(max(0.0, min(1.0, settings.tts_fish_temperature + temp_delta)), 2)
    top_p = round(max(0.0, min(1.0, settings.tts_fish_top_p)), 2)
    speed = round(max(0.5, min(2.0, settings.tts_fish_speed + speed_delta)), 2)

    payload: dict[str, Any] = {
        "text": tagged_text,
        "format": "wav",
        "temperature": temp,
        "top_p": top_p,
        "prosody": {"speed": speed, "volume": 0},
    }
    if settings.tts_voice:
        payload["reference_id"] = settings.tts_voice
    return model, payload


async def _call_fish_tts(
    client: httpx.AsyncClient,
    settings: Settings,
    spoken_text: str,
    expression: str = "neutral",
) -> tuple[list[int], int]:
    import httpx

    url = settings.tts_base_url if settings.tts_base_url.endswith("/tts") else f"{settings.tts_base_url}/tts"
    primary_model, payload = build_fish_tts_payload(settings, spoken_text, expression=expression)
    candidates = [primary_model]
    if primary_model.lower() != DEFAULT_FISH_TTS_MODEL:
        candidates.append(DEFAULT_FISH_TTS_MODEL)

    last_exc: Exception | None = None
    last_resp = None
    for idx, model in enumerate(candidates):
        if idx > 0:
            model, payload = build_fish_tts_payload(
                settings, spoken_text, expression=expression, model_override=model
            )
        headers = {
            "Content-Type": "application/json",
            "Accept": "audio/wav",
            "model": model,
        }
        if settings.tts_api_key:
            headers["Authorization"] = f"Bearer {settings.tts_api_key}"
        try:
            resp = await client.post(url, headers=headers, json=payload, timeout=settings.tts_timeout_seconds)
            last_resp = resp
            if resp.status_code in {402, 404, 429, 502, 503, 504} and idx + 1 < len(candidates):
                LOGGER.warning(
                    "Fish Audio model '%s' returned HTTP %d; falling back to '%s'",
                    model,
                    resp.status_code,
                    candidates[idx + 1],
                )
                continue
            resp.raise_for_status()
            return parse_wav_to_mono_pcm16(resp.content)
        except httpx.TimeoutException as exc:
            last_exc = exc
            if idx + 1 < len(candidates):
                LOGGER.warning(
                    "Fish Audio model '%s' timed out; falling back to '%s'",
                    model,
                    candidates[idx + 1],
                )
                continue
            raise

    if last_resp is not None:
        last_resp.raise_for_status()
    if last_exc is not None:
        raise last_exc
    return [], TARGET_SAMPLE_RATE


async def _call_cartesia_tts(
    client: httpx.AsyncClient, settings: Settings, spoken_text: str
) -> tuple[list[int], int]:
    url = settings.tts_base_url if settings.tts_base_url.endswith("/bytes") else f"{settings.tts_base_url}/tts/bytes"
    payload = {
        "model_id": settings.tts_model or DEFAULT_CARTESIA_TTS_MODEL,
        "transcript": spoken_text,
        "voice": {"mode": "id", "id": settings.tts_voice},
        "output_format": {
            "container": "wav",
            "encoding": "pcm_s16le",
            "sample_rate": TARGET_SAMPLE_RATE,
        },
    }
    headers = {
        "Content-Type": "application/json",
        "Cartesia-Version": "2024-06-10",
    }
    if settings.tts_api_key:
        headers["X-API-Key"] = settings.tts_api_key
    resp = await client.post(url, headers=headers, json=payload, timeout=settings.tts_timeout_seconds)
    resp.raise_for_status()
    return parse_wav_to_mono_pcm16(resp.content)


async def _call_openai_compat_tts(
    client: httpx.AsyncClient, settings: Settings, spoken_text: str
) -> tuple[list[int], int]:
    url = (
        settings.tts_base_url
        if settings.tts_base_url.endswith("/audio/speech")
        else f"{settings.tts_base_url}/audio/speech"
    )
    payload = {
        "model": settings.tts_model or "kokoro",
        "input": spoken_text,
        "voice": settings.tts_voice or DEFAULT_KOKORO_TTS_VOICE,
        "response_format": "wav",
    }
    headers = {"Content-Type": "application/json"}
    if settings.tts_api_key:
        headers["Authorization"] = f"Bearer {settings.tts_api_key}"
    resp = await client.post(url, headers=headers, json=payload, timeout=settings.tts_timeout_seconds)
    resp.raise_for_status()
    return parse_wav_to_mono_pcm16(resp.content)
