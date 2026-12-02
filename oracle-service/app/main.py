from __future__ import annotations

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
from .indexer import IndexBuildReport, build_knowledge_chunks
from .llm import is_mushroom_kingdom_context, query_upstream_llm
from .retriever import HybridRagRetriever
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
            "Verity Oracle Sidecar ready (upstream=%s, model=%s, tts=%s/%s, auth=%s)",
            state.settings.upstream_host,
            state.settings.upstream_model,
            state.settings.tts_provider if state.settings.tts_ready else "off",
            state.settings.tts_voice or "-",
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
            "personality_mode": state.settings.personality_mode,
            "mushroom_kingdom_immersion": state.settings.enable_mushroom_kingdom_immersion,
            "tts_provider": state.settings.tts_provider if state.settings.tts_ready else "off",
            "tts_voice": state.settings.tts_voice,
            "auth_required": bool(state.settings.sidecar_auth_token),
        }

    @app.post("/v1/reindex")
    async def reindex(authorization: str | None = Header(default=None)) -> dict[str, Any]:
        verify_auth(authorization)
        report = state.reindex()
        return {
            "status": "reindexed",
            "indexed_files": report.file_count,
            "indexed_chunks": len(report.chunks),
            "categories": report.counts_by_category,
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

    @app.post("/v1/ask", response_model=AskResponse)
    async def ask(
        req: AskRequest,
        authorization: str | None = Header(default=None),
    ) -> AskResponse:
        verify_auth(authorization)
        if is_mushroom_kingdom_context(
            req.world_context,
            enabled=state.settings.enable_mushroom_kingdom_immersion,
        ):
            hits = []
        else:
            hits = state.retriever.search(
                req.question,
                req.world_context,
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
                question=req.question,
                world_context=req.world_context,
                history=[{"role": h.role, "content": h.content} for h in req.history],
                hits=hits,
                model_override=req.model,
                max_tokens_override=req.max_tokens,
                temperature_override=req.temperature,
                personality_mode_override=req.personality_mode,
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

        if req.include_audio and state.settings.tts_ready:
            container = "wav" if req.audio_container == "wav" else "ulaw"
            synth = await synthesize_voice(state.http_client, state.settings, result.answer, container=container)
            if synth is not None:
                audio_b64 = synth.audio_b64
                audio_encoding = synth.encoding
                audio_sample_rate = synth.sample_rate
                spoken = synth.spoken_text

        return AskResponse(
            answer=result.answer,
            spoken_text=spoken,
            expression=result.expression,
            actions=result.actions,
            model=result.model_used,
            sources=sources[:4],
            retrieved_chunks=len(hits),
            latency_ms=result.latency_ms,
            audio_b64=audio_b64,
            audio_encoding=audio_encoding,
            audio_sample_rate=audio_sample_rate,
        )

    if state.settings.enable_web_ui:

        @app.get("/", response_class=HTMLResponse)
        async def web_ui() -> HTMLResponse:
            if STATIC_INDEX_HTML.exists():
                return HTMLResponse(STATIC_INDEX_HTML.read_text(encoding="utf-8"))
            return HTMLResponse("<h1>Verity (Synota Oracle) Sidecar</h1><p>Use POST /v1/ask or GET /health.</p>")

    return app


app = create_app()
