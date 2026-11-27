from __future__ import annotations

import os
from dataclasses import dataclass
from pathlib import Path
from urllib.parse import urlparse


def _env_str(name: str, default: str = "") -> str:
    val = os.getenv(name)
    return default if val is None else val.strip()


def _env_int(name: str, default: int) -> int:
    raw = _env_str(name, "")
    if not raw:
        return default
    try:
        return int(raw)
    except ValueError:
        return default


def _env_float(name: str, default: float) -> float:
    raw = _env_str(name, "")
    if not raw:
        return default
    try:
        return float(raw)
    except ValueError:
        return default


def _env_bool(name: str, default: bool) -> bool:
    raw = _env_str(name, "").lower()
    if not raw:
        return default
    return raw in {"1", "true", "yes", "on"}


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
    extra_system_instructions: str
    enable_web_ui: bool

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
        try:
            host = (urlparse(self.upstream_base_url).hostname or "").lower()
        except Exception:
            return False
        if host in {"localhost", "127.0.0.1", "::1", "host.docker.internal"}:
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


def load_settings() -> Settings:
    default_pack_root = Path(__file__).resolve().parents[2]
    pack_root = Path(_env_str("PACK_ROOT", str(default_pack_root))).resolve()

    # Accept both UPSTREAM_* (sidecar-native) and SYNOTA_ORACLE_* (shared naming convenience)
    base_url = (
        _env_str("UPSTREAM_BASE_URL")
        or _env_str("SYNOTA_ORACLE_BASE_URL")
        or "https://generativelanguage.googleapis.com/v1beta/openai"
    )
    api_key = _env_str("UPSTREAM_API_KEY") or _env_str("SYNOTA_ORACLE_API_KEY")
    model = (
        _env_str("UPSTREAM_MODEL")
        or _env_str("SYNOTA_ORACLE_MODEL")
        or "gemini-2.5-flash"
    )

    return Settings(
        pack_root=pack_root,
        upstream_base_url=base_url.rstrip("/"),
        upstream_api_key=api_key,
        upstream_model=model,
        sidecar_auth_token=_env_str("SIDECAR_AUTH_TOKEN"),
        request_timeout_seconds=max(5.0, _env_float("REQUEST_TIMEOUT_SECONDS", 30.0)),
        default_max_tokens=max(64, _env_int("DEFAULT_MAX_TOKENS", 1024)),
        default_temperature=max(0.0, min(1.5, _env_float("DEFAULT_TEMPERATURE", 0.25))),
        rag_top_k=max(1, min(12, _env_int("RAG_TOP_K", 6))),
        rag_max_context_chars=max(1000, min(24000, _env_int("RAG_MAX_CONTEXT_CHARS", 8500))),
        pack_name=_env_str(
            "PACK_NAME",
            "ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods",
        ),
        extra_system_instructions=_env_str("EXTRA_SYSTEM_INSTRUCTIONS", ""),
        enable_web_ui=_env_bool("ENABLE_WEB_UI", True),
    )
