from __future__ import annotations

import os
from dataclasses import dataclass
from pathlib import Path
from urllib.parse import urlparse


DEFAULT_UPSTREAM_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/openai"
# Google retired gemini-2.5-flash for new Gemini API keys (HTTP 404).
# gemini-3.5-flash-lite (15 RPM free tier) is ideal for 4-6 co-op players;
# alternatives: gemini-3.8-flash (5 RPM, higher reasoning), gemini-3.1-flash-lite (15 RPM).
DEFAULT_UPSTREAM_MODEL = "gemini-3.5-flash-lite"
DEFAULT_PERSONALITY_MODE = "verity"
DEFAULT_TTS_PROVIDER = "groq"
DEFAULT_GEMINI_TTS_VOICE = "Charon"
DEFAULT_GROQ_TTS_MODEL = "canopylabs/orpheus-v1-english"
DEFAULT_GROQ_TTS_VOICE = "daniel"
DEFAULT_KOKORO_TTS_VOICE = "am_fenrir"
DEFAULT_CARTESIA_TTS_MODEL = "sonic-3.5"
DEFAULT_FISH_TTS_MODEL = "s2.1-pro-free"
DEFAULT_FISH_TTS_TEMPERATURE = 0.90
DEFAULT_FISH_TTS_TOP_P = 0.88
DEFAULT_FISH_TTS_SPEED = 1.04
DEFAULT_STT_ENABLED = True
DEFAULT_STT_PROVIDER = "auto"
DEFAULT_STT_MAX_SECONDS = 15
DEFAULT_OPENAI_STT_MODEL = "whisper-1"
DEFAULT_GROQ_STT_MODEL = "whisper-large-v3-turbo"


def _parse_env_file(path: Path) -> dict[str, str]:
    """Read KEY=VALUE pairs from a mounted runtime .env file without external dependencies."""
    parsed: dict[str, str] = {}
    if not path.is_file():
        return parsed
    try:
        raw_text = path.read_text(encoding="utf-8", errors="replace")
    except OSError as exc:
        import logging
        logging.getLogger("synota_oracle_sidecar.config").warning(
            "Could not read ORACLE_ENV_FILE %s (%s) — check group/permissions for UID 10001",
            path,
            exc,
        )
        return parsed
    for raw_line in raw_text.splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("export "):
            line = line[7:].strip()
        if "=" not in line:
            continue
        key, val = line.split("=", 1)
        key = key.strip()
        if not key:
            continue
        val = val.strip()
        if len(val) >= 2 and val[0] == val[-1] and val[0] in {"'", '"'}:
            val = val[1:-1]
        elif " #" in val:
            val = val.split(" #", 1)[0].strip()
        parsed[key] = val.strip()
    return parsed


def _env_str(name: str, default: str = "", overrides: dict[str, str] | None = None) -> str:
    if overrides is not None and name in overrides:
        return overrides[name]
    val = os.getenv(name)
    return default if val is None else val.strip()


def _env_int(name: str, default: int, overrides: dict[str, str] | None = None) -> int:
    raw = _env_str(name, "", overrides)
    if not raw:
        return default
    try:
        return int(raw)
    except ValueError:
        return default


def _env_float(name: str, default: float, overrides: dict[str, str] | None = None) -> float:
    raw = _env_str(name, "", overrides)
    if not raw:
        return default
    try:
        return float(raw)
    except ValueError:
        return default


def _env_bool(name: str, default: bool, overrides: dict[str, str] | None = None) -> bool:
    raw = _env_str(name, "", overrides).lower()
    if not raw:
        return default
    return raw in {"1", "true", "yes", "on"}


def _normalize_tts_provider(raw: str) -> str:
    s = raw.strip().lower()
    if s in {"gemini", "google"}:
        return "gemini"
    if s in {"groq", "orpheus", "groq_orpheus"}:
        return "groq"
    if s in {"fish", "fishaudio", "fish_audio"}:
        return "fish"
    if s == "cartesia":
        return "cartesia"
    if s in {"openai", "kokoro", "piper", "local"}:
        return "openai"
    if s in {"", "none", "off", "disabled"}:
        return "none"
    return s


def _normalize_personality_mode(raw: str) -> str:
    s = raw.strip().lower()
    if s in {"friendly", "warm", "wholesome"}:
        return "friendly"
    return "verity"


def _normalize_stt_provider(raw: str) -> str:
    s = raw.strip().lower()
    if s in {"", "auto"}:
        return "auto"
    if s in {"gemini", "google"}:
        return "gemini"
    if s in {"groq", "groq_whisper"}:
        return "groq"
    if s in {"openai", "whisper", "local"}:
        return "openai"
    if s in {"none", "off", "disabled"}:
        return "none"
    return s


def is_key_mismatched_for_provider(provider: str, base_url: str, candidate_key: str) -> bool:
    if not candidate_key or not provider:
        return False
    k = candidate_key.strip()
    if provider == "gemini":
        return k.startswith("gsk_") or k.startswith("sk-")
    if provider == "groq":
        return k.startswith("AIza") or k.startswith("AQ.")
    if provider == "openai" and "api.openai.com" in (base_url or ""):
        return k.startswith("gsk_") or k.startswith("AIza") or k.startswith("AQ.")
    return False


def _is_local_host(url: str) -> bool:
    try:
        host = (urlparse(url).hostname or "").lower()
    except Exception:
        return False
    if host in {"localhost", "127.0.0.1", "::1", "host.docker.internal", "kokoro-tts", "piper-tts"}:
        return True
    if host.endswith(".local") or host.endswith(".internal"):
        return True
    if host.startswith("10.") or host.startswith("192.168."):
        return True
    if host.startswith("172."):
        parts = host.split(".")
        if len(parts) >= 2 and parts[1].isdigit() and 16 <= int(parts[1]) <= 31:
            return True
    return False


@dataclass(frozen=True)
class Settings:
    pack_root: Path
    upstream_base_url: str
    upstream_api_key: str
    upstream_model: str
    sidecar_auth_token: str
    request_timeout_seconds: float
    default_max_tokens: int
    default_temperature: float
    rag_top_k: int
    rag_max_context_chars: int
    pack_name: str
    personality_mode: str
    extra_system_instructions: str
    enable_web_ui: bool
    enable_mushroom_kingdom_immersion: bool
    # Verity Voice / TTS settings
    tts_provider: str
    tts_base_url: str
    tts_api_key: str
    tts_model: str
    tts_voice: str
    tts_max_chars: int
    tts_timeout_seconds: float
    tts_key_mismatched: bool = False
    tts_fish_temperature: float = DEFAULT_FISH_TTS_TEMPERATURE
    tts_fish_top_p: float = DEFAULT_FISH_TTS_TOP_P
    tts_fish_speed: float = DEFAULT_FISH_TTS_SPEED
    tts_fish_style_cue: str = ""
    # Push-to-Talk Speech-to-Text (STT) settings
    stt_enabled: bool = DEFAULT_STT_ENABLED
    stt_provider: str = "gemini"
    stt_base_url: str = "https://generativelanguage.googleapis.com/v1beta"
    stt_api_key: str = ""
    stt_model: str = DEFAULT_UPSTREAM_MODEL
    stt_max_seconds: int = DEFAULT_STT_MAX_SECONDS
    stt_timeout_seconds: float = 25.0

    @property
    def upstream_host(self) -> str:
        try:
            parsed = urlparse(self.upstream_base_url)
            if not parsed.hostname:
                return "(invalid URL)"
            port = f":{parsed.port}" if parsed.port else ""
            return f"{parsed.scheme}://{parsed.hostname}{port}"
        except Exception:
            return "(invalid URL)"

    @property
    def upstream_chat_completions_url(self) -> str:
        base = self.upstream_base_url.rstrip("/")
        if base.endswith("/chat/completions"):
            return base
        return f"{base}/chat/completions"

    @property
    def upstream_is_local(self) -> bool:
        return _is_local_host(self.upstream_base_url)

    @property
    def tts_is_local(self) -> bool:
        return _is_local_host(self.tts_base_url)

    @property
    def tts_ready(self) -> bool:
        if self.tts_provider in {"", "none"}:
            return False
        if not self.tts_base_url:
            return False
        if not self.tts_is_local and not self.tts_api_key:
            return False
        return True

    @property
    def tts_status(self) -> str:
        if self.tts_provider in {"", "none"}:
            return "disabled"
        if self.tts_ready:
            return "ready"
        if self.tts_key_mismatched:
            return f"key_mismatched_for_{self.tts_provider}"
        if not self.tts_api_key and not self.tts_is_local:
            return f"missing_tts_api_key_for_{self.tts_provider}"
        return "misconfigured"

    @property
    def stt_is_local(self) -> bool:
        return _is_local_host(self.stt_base_url)

    @property
    def stt_ready(self) -> bool:
        if not self.stt_enabled or self.stt_provider in {"", "none"}:
            return False
        if not self.stt_base_url or not self.stt_model:
            return False
        if not self.stt_is_local and not self.stt_api_key:
            return False
        return True


def load_settings() -> Settings:
    env_file_raw = (os.getenv("ORACLE_ENV_FILE") or "").strip()
    env_overrides: dict[str, str] | None = (
        _parse_env_file(Path(env_file_raw)) if env_file_raw else None
    )

    default_pack_root = Path(__file__).resolve().parents[2]
    pack_root = Path(_env_str("PACK_ROOT", str(default_pack_root), env_overrides)).resolve()

    base_url = (
        _env_str("UPSTREAM_BASE_URL", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_BASE_URL", "", env_overrides)
        or DEFAULT_UPSTREAM_BASE_URL
    )
    api_key = (
        _env_str("UPSTREAM_API_KEY", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_API_KEY", "", env_overrides)
    )
    model = (
        _env_str("UPSTREAM_MODEL", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_MODEL", "", env_overrides)
        or DEFAULT_UPSTREAM_MODEL
    )

    tts_provider = _normalize_tts_provider(
        _env_str("TTS_PROVIDER", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_TTS_PROVIDER", "", env_overrides)
        or DEFAULT_TTS_PROVIDER
    )
    default_tts_urls = {
        "gemini": "https://generativelanguage.googleapis.com/v1beta",
        "groq": "https://api.groq.com/openai/v1/audio/speech",
        "fish": "https://api.fish.audio/v1/tts",
        "cartesia": "https://api.cartesia.ai/tts/bytes",
        "openai": "http://host.docker.internal:8880/v1",
        "none": "",
    }
    default_tts_models = {
        "gemini": "gemini-2.5-flash-preview-tts",
        "groq": DEFAULT_GROQ_TTS_MODEL,
        "fish": DEFAULT_FISH_TTS_MODEL,
        "cartesia": DEFAULT_CARTESIA_TTS_MODEL,
        "openai": "kokoro",
        "none": "",
    }
    default_tts_voices = {
        "gemini": DEFAULT_GEMINI_TTS_VOICE,
        "groq": DEFAULT_GROQ_TTS_VOICE,
        "openai": DEFAULT_KOKORO_TTS_VOICE,
        "fish": "",
        "cartesia": "",
        "none": "",
    }

    tts_base_url = (
        _env_str("TTS_BASE_URL", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_TTS_BASE_URL", "", env_overrides)
        or default_tts_urls.get(tts_provider, "")
    ).rstrip("/")
    tts_model = (
        _env_str("TTS_MODEL", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_TTS_MODEL", "", env_overrides)
        or default_tts_models.get(tts_provider, "")
    )
    tts_voice = (
        _env_str("TTS_VOICE", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_TTS_VOICE", "", env_overrides)
        or default_tts_voices.get(tts_provider, "")
    )
    raw_tts_key = (
        _env_str("TTS_API_KEY", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_TTS_API_KEY", "", env_overrides)
    )
    tts_key_mismatched = is_key_mismatched_for_provider(tts_provider, tts_base_url, raw_tts_key)
    tts_api_key = "" if tts_key_mismatched else raw_tts_key
    if (
        not tts_api_key
        and tts_provider == "gemini"
        and "generativelanguage.googleapis.com" in base_url
        and not is_key_mismatched_for_provider("gemini", tts_base_url, api_key)
    ):
        tts_api_key = api_key
    elif (
        not tts_api_key
        and tts_provider == "groq"
        and "api.groq.com" in base_url
        and not is_key_mismatched_for_provider("groq", tts_base_url, api_key)
    ):
        tts_api_key = api_key
    elif (
        not tts_api_key
        and tts_provider == "openai"
        and "api.openai.com" in tts_base_url
        and "api.openai.com" in base_url
        and not is_key_mismatched_for_provider("openai", tts_base_url, api_key)
    ):
        tts_api_key = api_key

    personality_mode = _normalize_personality_mode(
        _env_str("PERSONALITY_MODE", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_PERSONALITY_MODE", "", env_overrides)
        or DEFAULT_PERSONALITY_MODE
    )

    stt_enabled = _env_bool(
        "STT_ENABLED",
        _env_bool("SYNOTA_ORACLE_STT_ENABLED", DEFAULT_STT_ENABLED, env_overrides),
        env_overrides,
    )
    raw_stt_provider = _normalize_stt_provider(
        _env_str("STT_PROVIDER", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_STT_PROVIDER", "", env_overrides)
        or DEFAULT_STT_PROVIDER
    )
    explicit_stt_base = (
        _env_str("STT_BASE_URL", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_STT_BASE_URL", "", env_overrides)
    ).rstrip("/")

    if raw_stt_provider == "auto":
        if (
            "generativelanguage.googleapis.com" in (explicit_stt_base or base_url)
            or model.lower().startswith("gemini-")
            or model.lower().startswith("models/gemini-")
        ):
            stt_provider = "gemini"
        elif "api.groq.com" in (explicit_stt_base or base_url):
            stt_provider = "groq"
        else:
            stt_provider = "openai"
    else:
        stt_provider = raw_stt_provider

    if stt_provider == "none":
        stt_enabled = False

    if stt_provider == "gemini":
        default_stt_url = "https://generativelanguage.googleapis.com/v1beta"
        norm_model = model.removeprefix("models/")
        default_stt_model = norm_model if norm_model.lower().startswith("gemini-") else DEFAULT_UPSTREAM_MODEL
    elif stt_provider == "groq":
        default_stt_url = "https://api.groq.com/openai/v1/audio/transcriptions"
        default_stt_model = DEFAULT_GROQ_STT_MODEL
    elif stt_provider == "openai":
        clean_up = base_url.rstrip("/")
        if clean_up.endswith("/chat/completions"):
            clean_up = clean_up[: -len("/chat/completions")]
        default_stt_url = (
            f"{clean_up}/audio/transcriptions"
            if clean_up and "generativelanguage.googleapis.com" not in clean_up
            else "https://api.openai.com/v1/audio/transcriptions"
        )
        default_stt_model = DEFAULT_OPENAI_STT_MODEL
    else:
        default_stt_url = ""
        default_stt_model = ""

    stt_base_url = (explicit_stt_base or default_stt_url).rstrip("/")
    stt_model = (
        _env_str("STT_MODEL", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_STT_MODEL", "", env_overrides)
        or default_stt_model
    )

    raw_stt_key = (
        _env_str("STT_API_KEY", "", env_overrides)
        or _env_str("SYNOTA_ORACLE_STT_API_KEY", "", env_overrides)
    )
    stt_api_key = "" if is_key_mismatched_for_provider(stt_provider, stt_base_url, raw_stt_key) else raw_stt_key
    if not stt_api_key and api_key and not is_key_mismatched_for_provider(stt_provider, stt_base_url, api_key):
        # Seamless single-key inheritance from UPSTREAM_API_KEY
        stt_api_key = api_key
    elif (
        not stt_api_key
        and stt_provider == "groq"
        and tts_provider == "groq"
        and tts_api_key
        and not is_key_mismatched_for_provider("groq", stt_base_url, tts_api_key)
    ):
        stt_api_key = tts_api_key

    stt_max_seconds = max(3, min(30, _env_int("STT_MAX_SECONDS", DEFAULT_STT_MAX_SECONDS, env_overrides)))
    stt_timeout_seconds = max(5.0, _env_float("STT_TIMEOUT_SECONDS", 25.0, env_overrides))

    return Settings(
        pack_root=pack_root,
        upstream_base_url=base_url.rstrip("/"),
        upstream_api_key=api_key,
        upstream_model=model,
        sidecar_auth_token=_env_str("SIDECAR_AUTH_TOKEN", "", env_overrides),
        request_timeout_seconds=max(5.0, _env_float("REQUEST_TIMEOUT_SECONDS", 30.0, env_overrides)),
        default_max_tokens=max(64, _env_int("DEFAULT_MAX_TOKENS", 1024, env_overrides)),
        default_temperature=max(0.0, min(1.5, _env_float("DEFAULT_TEMPERATURE", 0.65, env_overrides))),
        rag_top_k=max(1, min(12, _env_int("RAG_TOP_K", 6, env_overrides))),
        rag_max_context_chars=max(1000, min(24000, _env_int("RAG_MAX_CONTEXT_CHARS", 8500, env_overrides))),
        pack_name=_env_str(
            "PACK_NAME",
            "ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods",
            env_overrides,
        ),
        personality_mode=personality_mode,
        extra_system_instructions=_env_str("EXTRA_SYSTEM_INSTRUCTIONS", "", env_overrides),
        enable_web_ui=_env_bool("ENABLE_WEB_UI", True, env_overrides),
        enable_mushroom_kingdom_immersion=_env_bool(
            "ENABLE_MUSHROOM_KINGDOM_IMMERSION",
            _env_bool("SYNOTA_ORACLE_ENABLE_MUSHROOM_KINGDOM_IMMERSION", False, env_overrides),
            env_overrides,
        ),
        tts_provider=tts_provider,
        tts_base_url=tts_base_url,
        tts_api_key=tts_api_key,
        tts_model=tts_model,
        tts_voice=tts_voice,
        tts_max_chars=max(120, min(1200, _env_int("TTS_MAX_CHARS", 480, env_overrides))),
        tts_timeout_seconds=max(5.0, _env_float("TTS_TIMEOUT_SECONDS", 25.0, env_overrides)),
        tts_key_mismatched=tts_key_mismatched,
        tts_fish_temperature=max(
            0.0, min(1.0, _env_float("FISH_TTS_TEMPERATURE", DEFAULT_FISH_TTS_TEMPERATURE, env_overrides))
        ),
        tts_fish_top_p=max(
            0.0, min(1.0, _env_float("FISH_TTS_TOP_P", DEFAULT_FISH_TTS_TOP_P, env_overrides))
        ),
        tts_fish_speed=max(
            0.5, min(2.0, _env_float("FISH_TTS_SPEED", DEFAULT_FISH_TTS_SPEED, env_overrides))
        ),
        tts_fish_style_cue=_env_str("FISH_TTS_STYLE_CUE", "", env_overrides),
        stt_enabled=stt_enabled,
        stt_provider=stt_provider,
        stt_base_url=stt_base_url,
        stt_api_key=stt_api_key,
        stt_model=stt_model,
        stt_max_seconds=stt_max_seconds,
        stt_timeout_seconds=stt_timeout_seconds,
    )
