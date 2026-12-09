from __future__ import annotations

import base64
import logging
import secrets
from contextlib import asynccontextmanager
from pathlib import Path
from typing import Any

import httpx
from fastapi import FastAPI, Header, HTTPException
from fastapi.responses import HTMLResponse
from pydantic import BaseModel, Field

from .config import Settings, load_settings
from .easter_eggs import load_easter_egg_audio, match_easter_egg
from .indexer import IndexBuildReport, build_knowledge_chunks
from .llm import is_admin_action_spec, is_mushroom_kingdom_context, query_upstream_llm
from .retriever import HybridRagRetriever
from .stt import SttValidationError, transcribe_wav_audio
from .tts import prepare_for_speech, synthesize_voice

LOGGER = logging.getLogger("synota_oracle_sidecar")
logging.basicConfig(level=logging.INFO, format="%(asctime)s [%(levelname)s] %(name)s: %(message)s")

STATIC_INDEX_HTML = Path(__file__).resolve().parent / "static" / "index.html"


class HistoryTurn(BaseModel):
    role: str
    content: str


class AskRequest(BaseModel):
    player: str = Field(default="WebUser", max_length=64)
    question: str = Field(..., min_length=1, max_length=1000)
    world_context: dict[str, Any] | None = None
    history: list[HistoryTurn] = Field(default_factory=list)
    model: str | None = None
    max_tokens: int | None = Field(default=None, ge=64, le=4096)
    temperature: float | None = Field(default=None, ge=0.0, le=1.5)
    include_audio: bool = Field(default=False)
    audio_container: str = Field(default="ulaw")  # "ulaw" (Minecraft packets) or "wav" (Web UI)
    personality_mode: str | None = Field(default=None, max_length=24)
    admin_mode: bool = Field(default=False)


class AskResponse(BaseModel):
    answer: str
    spoken_text: str
    expression: str = Field(default="neutral")
    actions: list[str] = Field(default_factory=list)
    model: str
    sources: list[str]
    retrieved_chunks: int
    latency_ms: int
    audio_b64: str | None = None
    audio_encoding: str | None = None
    audio_sample_rate: int | None = None


class TranscribeRequest(BaseModel):
    audio_b64: str = Field(..., min_length=16, max_length=2_000_000)
    audio_format: str = Field(default="wav", max_length=16)
    language: str | None = Field(default=None, max_length=24)


class TranscribeResponse(BaseModel):
    transcript: str
    provider: str
    model: str
    duration_ms: int
    latency_ms: int


class AskAudioRequest(BaseModel):
    player: str = Field(default="WebUser", max_length=64)
    audio_b64: str = Field(..., min_length=16, max_length=2_000_000)
    audio_format: str = Field(default="wav", max_length=16)
    language: str | None = Field(default=None, max_length=24)
    world_context: dict[str, Any] | None = None
    history: list[HistoryTurn] = Field(default_factory=list)
    model: str | None = None
    max_tokens: int | None = Field(default=None, ge=64, le=4096)
    temperature: float | None = Field(default=None, ge=0.0, le=1.5)
    include_audio: bool = Field(default=True)
    audio_container: str = Field(default="ulaw")  # "ulaw" (Minecraft packets) or "wav" (Web UI)
    personality_mode: str | None = Field(default=None, max_length=24)
    admin_mode: bool = Field(default=False)


class AskAudioResponse(BaseModel):
    transcript: str
    reply: str
    answer: str
    spoken_text: str
    expression: str = Field(default="neutral")
    actions: list[str] = Field(default_factory=list)
    model: str
    stt_model: str
    sources: list[str]
    retrieved_chunks: int
    latency_ms: int
    stt_latency_ms: int
    audio_b64: str | None = None
    audio_encoding: str | None = None
    audio_sample_rate: int | None = None


class SearchRequest(BaseModel):
    question: str = Field(..., min_length=1, max_length=1000)
    world_context: dict[str, Any] | None = None
    top_k: int = Field(default=6, ge=1, le=15)


class SearchHitOut(BaseModel):
    chunk_id: str
    source: str
    category: str
    title: str
    score: float
    preview: str


class SearchResponse(BaseModel):
    query: str
    hits: list[SearchHitOut]


class SidecarState:
    def __init__(self, settings: Settings) -> None:
        self.settings = settings
        self.report: IndexBuildReport = IndexBuildReport([], 0, {})
        self.retriever: HybridRagRetriever = HybridRagRetriever([])
        self.http_client: httpx.AsyncClient | None = None

    def reindex(self) -> IndexBuildReport:
        report = build_knowledge_chunks(self.settings.pack_root)
        self.report = report
        self.retriever = HybridRagRetriever(report.chunks)
        LOGGER.info(
            "Indexed %d files into %d RAG chunks from %s (%s)",
            report.file_count,
            len(report.chunks),
            self.settings.pack_root,
            report.counts_by_category,
        )
        return report


def create_app(settings_override: Settings | None = None) -> FastAPI:
    settings = settings_override or load_settings()
    state = SidecarState(settings)

    @asynccontextmanager
    async def lifespan(_app: FastAPI):
        state.reindex()
        state.http_client = httpx.AsyncClient(follow_redirects=True)
        LOGGER.info(
            "Verity Oracle Sidecar ready (upstream=%s, model=%s, tts=%s/%s, stt=%s/%s, auth=%s)",
            state.settings.upstream_host,
            state.settings.upstream_model,
            state.settings.tts_provider if state.settings.tts_ready else "off",
            state.settings.tts_voice or "-",
            state.settings.stt_provider if state.settings.stt_ready else "off",
            state.settings.stt_model or "-",
            "bearer-token" if state.settings.sidecar_auth_token else "open-lan",
        )
        try:
            yield
        finally:
            if state.http_client is not None:
                await state.http_client.aclose()

    app = FastAPI(
        title="Verity (Synota Frontier Oracle) Sidecar",
        version="2.0.0",
        description="Lightweight local BM25/TF-IDF RAG + pluggable Verity TTS voice sidecar for Synota 2.0 (NeoForge 1.21.1).",
        lifespan=lifespan,
    )
    app.state.oracle = state

    def verify_auth(authorization: str | None) -> None:
        expected = state.settings.sidecar_auth_token
        if not expected:
            return
        if not authorization or not authorization.startswith("Bearer "):
            raise HTTPException(status_code=401, detail="Missing Bearer token for Verity sidecar.")
        provided = authorization[len("Bearer ") :].strip()
        if not secrets.compare_digest(provided, expected):
            raise HTTPException(status_code=403, detail="Invalid Bearer token for Verity sidecar.")

    @app.get("/health")
    async def health() -> dict[str, Any]:
        return {
            "status": "ok",
            "companion": "Verity",
            "platform": "neoforge-1.21.1",
            "indexed_files": state.report.file_count,
            "indexed_chunks": len(state.report.chunks),
            "categories": state.report.counts_by_category,
            "pack_root": str(state.settings.pack_root),
            "upstream_host": state.settings.upstream_host,
            "upstream_model": state.settings.upstream_model,
            "upstream_api_key_set": bool(state.settings.upstream_api_key),
            "personality_mode": state.settings.personality_mode,
            "mushroom_kingdom_immersion": state.settings.enable_mushroom_kingdom_immersion,
            "tts_provider": state.settings.tts_provider if state.settings.tts_ready else "off",
            "tts_configured_provider": state.settings.tts_provider,
            "tts_ready": state.settings.tts_ready,
            "tts_status": state.settings.tts_status,
            "tts_api_key_set": bool(state.settings.tts_api_key),
            "tts_model": state.settings.tts_model,
            "tts_voice": state.settings.tts_voice,
            "stt_enabled": state.settings.stt_enabled,
            "stt_provider": state.settings.stt_provider if state.settings.stt_ready else "off",
            "stt_model": state.settings.stt_model if state.settings.stt_ready else "",
            "stt_ready": state.settings.stt_ready,
            "stt_max_seconds": state.settings.stt_max_seconds,
            "auth_required": bool(state.settings.sidecar_auth_token),
        }

    @app.post("/v1/reindex")
    async def reindex(authorization: str | None = Header(default=None)) -> dict[str, Any]:
        verify_auth(authorization)
        if settings_override is None:
            state.settings = load_settings()
        report = state.reindex()
        return {
            "status": "reindexed",
            "indexed_files": report.file_count,
            "indexed_chunks": len(report.chunks),
            "categories": report.counts_by_category,
            "upstream_api_key_set": bool(state.settings.upstream_api_key),
            "tts_ready": state.settings.tts_ready,
            "tts_status": state.settings.tts_status,
            "stt_ready": state.settings.stt_ready,
        }

    @app.post("/v1/search", response_model=SearchResponse)
    async def search(
        req: SearchRequest,
        authorization: str | None = Header(default=None),
    ) -> SearchResponse:
        verify_auth(authorization)
        hits = state.retriever.search(req.question, req.world_context, top_k=req.top_k)
        return SearchResponse(
            query=req.question,
            hits=[
                SearchHitOut(
                    chunk_id=h.chunk.chunk_id,
                    source=h.chunk.source,
                    category=h.chunk.category,
                    title=h.chunk.title,
                    score=round(h.score, 3),
                    preview=h.chunk.text[:320].replace("\n", " "),
                )
                for h in hits
            ],
        )

    async def run_ask_pipeline(
        *,
        question: str,
        world_context: dict[str, Any] | None,
        history: list[HistoryTurn],
        model: str | None,
        max_tokens: int | None,
        temperature: float | None,
        include_audio: bool,
        audio_container: str,
        personality_mode: str | None,
        admin_mode: bool = False,
    ) -> AskResponse:
        easter_egg = match_easter_egg(question)
        if easter_egg is not None:
            egg_audio_b64: str | None = None
            egg_audio_encoding: str | None = None
            egg_audio_sample_rate: int | None = None
            if include_audio:
                container = "wav" if audio_container == "wav" else "ulaw"
                egg_audio = load_easter_egg_audio(easter_egg, container=container)
                if egg_audio is not None:
                    egg_audio_b64 = egg_audio.audio_b64
                    egg_audio_encoding = egg_audio.encoding
                    egg_audio_sample_rate = egg_audio.sample_rate
            LOGGER.info("Triggered Verity easter egg '%s' for question=%r", easter_egg.egg_id, question[:80])
            return AskResponse(
                answer=easter_egg.answer,
                spoken_text=easter_egg.answer,
                expression=easter_egg.expression,
                actions=[],
                model=f"verity-easter-egg:{easter_egg.egg_id}",
                sources=[],
                retrieved_chunks=0,
                latency_ms=1,
                audio_b64=egg_audio_b64,
                audio_encoding=egg_audio_encoding,
                audio_sample_rate=egg_audio_sample_rate,
            )

        if is_mushroom_kingdom_context(
            world_context,
            enabled=state.settings.enable_mushroom_kingdom_immersion,
        ):
            hits = []
        else:
            hits = state.retriever.search(
                question,
                world_context,
                top_k=state.settings.rag_top_k,
            )

        sources: list[str] = []
        seen_sources: set[str] = set()
        for hit in hits:
            src = hit.chunk.source
            if src not in seen_sources:
                seen_sources.add(src)
                sources.append(src)

        if state.http_client is None:
            state.http_client = httpx.AsyncClient(follow_redirects=True)

        try:
            result = await query_upstream_llm(
                client=state.http_client,
                settings=state.settings,
                question=question,
                world_context=world_context,
                history=[{"role": h.role, "content": h.content} for h in history],
                hits=hits,
                model_override=model,
                max_tokens_override=max_tokens,
                temperature_override=temperature,
                personality_mode_override=personality_mode,
                admin_mode=admin_mode,
            )
        except httpx.HTTPStatusError as exc:
            status = exc.response.status_code if exc.response is not None else 502
            raise HTTPException(status_code=status if 400 <= status < 600 else 502, detail=str(exc))
        except httpx.TimeoutException:
            raise HTTPException(status_code=504, detail="Upstream LLM request timed out.")
        except httpx.RequestError as exc:
            raise HTTPException(status_code=502, detail=f"Could not reach upstream LLM: {type(exc).__name__}")
        except RuntimeError as exc:
            raise HTTPException(status_code=500, detail=str(exc))

        spoken = prepare_for_speech(result.answer, state.settings.tts_max_chars)
        audio_b64: str | None = None
        audio_encoding: str | None = None
        audio_sample_rate: int | None = None

        if include_audio and state.settings.tts_ready:
            container = "wav" if audio_container == "wav" else "ulaw"
            synth = await synthesize_voice(
                state.http_client,
                state.settings,
                result.answer,
                container=container,
                expression=result.expression,
            )
            if synth is not None:
                audio_b64 = synth.audio_b64
                audio_encoding = synth.encoding
                audio_sample_rate = synth.sample_rate
                spoken = synth.spoken_text

        actions_out = result.actions if admin_mode else [a for a in result.actions if not is_admin_action_spec(a)]

        return AskResponse(
            answer=result.answer,
            spoken_text=spoken,
            expression=result.expression,
            actions=actions_out,
            model=result.model_used,
            sources=sources[:4],
            retrieved_chunks=len(hits),
            latency_ms=result.latency_ms,
            audio_b64=audio_b64,
            audio_encoding=audio_encoding,
            audio_sample_rate=audio_sample_rate,
        )

    def decode_wav_b64(raw_b64: str) -> bytes:
        try:
            return base64.b64decode(raw_b64, validate=True)
        except Exception as exc:
            raise HTTPException(status_code=400, detail=f"Invalid base64 audio payload: {exc}") from exc

    async def run_stt(wav_bytes: bytes, language: str | None = None):
        if not state.settings.stt_enabled:
            raise HTTPException(
                status_code=503,
                detail="Voice questioning (STT) is disabled on oracle-service (STT_ENABLED=false).",
            )
        if not state.settings.stt_ready:
            raise HTTPException(
                status_code=503,
                detail=f"Voice questioning (STT provider '{state.settings.stt_provider}') is not configured with an API key on oracle-service.",
            )
        if state.http_client is None:
            state.http_client = httpx.AsyncClient(follow_redirects=True)
        try:
            return await transcribe_wav_audio(
                client=state.http_client,
                settings=state.settings,
                wav_bytes=wav_bytes,
                language=language,
            )
        except SttValidationError as exc:
            raise HTTPException(status_code=422, detail=str(exc))
        except httpx.HTTPStatusError as exc:
            status = exc.response.status_code if exc.response is not None else 502
            raise HTTPException(status_code=status if 400 <= status < 600 else 502, detail=str(exc))
        except httpx.TimeoutException:
            raise HTTPException(status_code=504, detail="Speech-to-text request timed out.")
        except httpx.RequestError as exc:
            raise HTTPException(status_code=502, detail=f"Could not reach STT service: {type(exc).__name__}")
        except RuntimeError as exc:
            raise HTTPException(status_code=503, detail=str(exc))

    @app.post("/v1/ask", response_model=AskResponse)
    async def ask(
        req: AskRequest,
        authorization: str | None = Header(default=None),
    ) -> AskResponse:
        verify_auth(authorization)
        return await run_ask_pipeline(
            question=req.question,
            world_context=req.world_context,
            history=req.history,
            model=req.model,
            max_tokens=req.max_tokens,
            temperature=req.temperature,
            include_audio=req.include_audio,
            audio_container=req.audio_container,
            personality_mode=req.personality_mode,
            admin_mode=req.admin_mode,
        )

    @app.post("/v1/transcribe", response_model=TranscribeResponse)
    async def transcribe(
        req: TranscribeRequest,
        authorization: str | None = Header(default=None),
    ) -> TranscribeResponse:
        verify_auth(authorization)
        wav_bytes = decode_wav_b64(req.audio_b64)
        stt_res = await run_stt(wav_bytes, language=req.language)
        return TranscribeResponse(
            transcript=stt_res.transcript,
            provider=stt_res.provider,
            model=stt_res.model,
            duration_ms=stt_res.duration_ms,
            latency_ms=stt_res.latency_ms,
        )

    @app.post("/v1/ask-audio", response_model=AskAudioResponse)
    async def ask_audio(
        req: AskAudioRequest,
        authorization: str | None = Header(default=None),
    ) -> AskAudioResponse:
        verify_auth(authorization)
        wav_bytes = decode_wav_b64(req.audio_b64)
        stt_res = await run_stt(wav_bytes, language=req.language)
        ask_res = await run_ask_pipeline(
            question=stt_res.transcript,
            world_context=req.world_context,
            history=req.history,
            model=req.model,
            max_tokens=req.max_tokens,
            temperature=req.temperature,
            include_audio=req.include_audio,
            audio_container=req.audio_container,
            personality_mode=req.personality_mode,
            admin_mode=req.admin_mode,
        )
        return AskAudioResponse(
            transcript=stt_res.transcript,
            reply=ask_res.answer,
            answer=ask_res.answer,
            spoken_text=ask_res.spoken_text,
            expression=ask_res.expression,
            actions=ask_res.actions,
            model=ask_res.model,
            stt_model=stt_res.model,
            sources=ask_res.sources,
            retrieved_chunks=ask_res.retrieved_chunks,
            latency_ms=ask_res.latency_ms + stt_res.latency_ms,
            stt_latency_ms=stt_res.latency_ms,
            audio_b64=ask_res.audio_b64,
            audio_encoding=ask_res.audio_encoding,
            audio_sample_rate=ask_res.audio_sample_rate,
        )

    if state.settings.enable_web_ui:

        @app.get("/", response_class=HTMLResponse)
        async def web_ui() -> HTMLResponse:
            if STATIC_INDEX_HTML.exists():
                return HTMLResponse(STATIC_INDEX_HTML.read_text(encoding="utf-8"))
            return HTMLResponse("<h1>Verity (Synota Oracle) Sidecar</h1><p>Use POST /v1/ask or GET /health.</p>")

    return app


app = create_app()
