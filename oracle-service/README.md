# Verity (Synota Frontier Oracle) — Proxmox / Pelican RAG & Voice Sidecar (`oracle-service`)

Lightweight, zero-GPU Python/FastAPI service designed to run on Proxmox alongside your Pelican Minecraft server container.

It powers **Verity** (your friendly yellow smiley companion in-game) with:
1. **Pack-Accurate Hybrid RAG:** Automatically indexes live docs, FTB Quests, KubeJS recipes/gating (including Wave 4b expansion mods: Blood Magic, Ars Elemental, Hexerei, Deep Aether, Aether Redux, Deeper & Darker, End's Delight, Supplementaries, Chipped, Nature's/Explorer's Compass), and Shipping Bin trades into a fast pure-Python BM25 + TF-IDF cosine + exact Minecraft ID retriever (<5ms/query).
2. **Pluggable Spoken Verity Voice (TTS):** Synthesizes friendly spoken voice replies server-side and streams compact 16 kHz µ-law audio (~16 KB/sec) back through the Minecraft server so **no TTS API keys ever touch clients** and **no extra Proxmox ports need to be exposed**.

## Recommended Gemini Brain Models

Google retired `gemini-2.5-flash` for new Gemini API keys (HTTP 404). Configure `UPSTREAM_MODEL` in `.env`:

- **`gemini-3.5-flash-lite`** *(Default)* — 15 RPM on free tier, ideal for 4–6 co-op players.
- **`gemini-3.1-flash-lite`** — 15 RPM on free tier, lightweight fallback.
- **`gemini-3.8-flash`** — 5 RPM on free tier, deeper reasoning when latency/rate limits allow.

## Supported TTS Voice Backends

Configure `TTS_PROVIDER` in `.env`:

| `TTS_PROVIDER` | Best For | Key Env Vars |
| :--- | :--- | :--- |
| **`gemini`** *(Default)* | Instant single-key setup — calm, dry male voice **`Charon`** (reuses your Gemini `UPSTREAM_API_KEY` automatically!) | `TTS_MODEL=gemini-2.5-flash-preview-tts`, `TTS_VOICE=Charon` |
| **`groq`** | First-class **Groq Orpheus** calm dry male voice **`daniel`** (`daniel`, `austin`, `troy`, `autumn`, `diana`, `hannah`) | `TTS_BASE_URL=https://api.groq.com/openai/v1/audio/speech`, `TTS_MODEL=canopylabs/orpheus-v1-english`, `TTS_VOICE=daniel`, `TTS_API_KEY=<groq-key>` |
| **`openai`** | 100% free self-hosted **Kokoro-FastAPI** (`am_fenrir`) / **Piper** on Proxmox OR OpenAI TTS | `TTS_BASE_URL=http://kokoro-tts:8880/v1`, `TTS_MODEL=kokoro`, `TTS_VOICE=am_fenrir` *(uncomment `kokoro-tts` in `docker-compose.yml`)* |
| **`cartesia`** | Expressive low-latency **Cartesia Sonic 3.5** voices | `TTS_BASE_URL=https://api.cartesia.ai/tts/bytes`, `TTS_MODEL=sonic-3.5`, `TTS_VOICE=<voice_uuid>`, `TTS_API_KEY=<key>` |
| **`fish`** | Custom Fish Audio `reference_id` voice UUIDs | `TTS_BASE_URL=https://api.fish.audio/v1/tts`, `TTS_MODEL=s1`, `TTS_VOICE=<reference_id>`, `TTS_API_KEY=<key>` |
| **`none`** | Silent mode (3D Verity sphere still animates with lip-sync) | `TTS_PROVIDER=none` |

## Quick Start on Proxmox / Docker

```bash
cd oracle-service
cp .env.example .env
# Edit .env and set UPSTREAM_API_KEY (and optional TTS_* overrides)
docker compose up -d --build
```

Verify health, RAG index & active voice:

```bash
curl http://127.0.0.1:8787/health
```

Open the Verity web chat & RAG inspector UI at `http://<proxmox-host>:8787/` (includes in-browser voice playback!).

## Connecting Your Pelican Minecraft Container (`synota_oracle`)

In your Pelican server's **Startup / Environment Variables** (never inside `pack/config/`!), set:

```bash
SYNOTA_ORACLE_SIDECAR_URL=http://<proxmox-sidecar-ip-or-docker-host>:8787
# Only needed if you set SIDECAR_AUTH_TOKEN in oracle-service/.env:
SYNOTA_ORACLE_API_KEY=<same-as-SIDECAR_AUTH_TOKEN>
```

> Both your LLM brain key and TTS voice key stay strictly inside `oracle-service/.env` on Proxmox.

## Hot-Reindexing After `git pull`

```bash
curl -X POST http://127.0.0.1:8787/v1/reindex
```

## API Contract

| Endpoint | Method | Purpose |
| :--- | :--- | :--- |
| `/health` | `GET` | Health check, chunk/file counts by category, active brain & TTS voice provider. |
| `/v1/ask` | `POST` | Main mod endpoint: `{ player, question, world_context, history, include_audio?, audio_container? }` → `{ answer, spoken_text, model, sources, retrieved_chunks, latency_ms, audio_b64?, audio_encoding?, audio_sample_rate? }`. |
| `/v1/search` | `POST` | Local RAG retrieval debug endpoint (0 LLM tokens). |
| `/v1/reindex` | `POST` | Reloads all docs/quests/KubeJS/Shipping Bin chunks from `PACK_ROOT`. |
| `/` | `GET` | Lightweight Verity web chat, voice preview & RAG inspector UI (`ENABLE_WEB_UI=true`). |
