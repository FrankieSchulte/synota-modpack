# Synota Frontier Oracle — Proxmox / Pelican RAG Sidecar (`oracle-service`)

Lightweight, zero-GPU Python/FastAPI service designed to run on Proxmox alongside your Pelican Minecraft server container.

It automatically indexes this modpack's live repository into a pure-Python hybrid **BM25 + TF-IDF cosine + exact Minecraft ID** retriever so in-game `/ask` replies are grounded in **this modpack's exact custom gates, recipes, Market prices, Shipping Bin payouts, and quest steps** with near-zero hallucination.

## What Gets Indexed Automatically

Mounted read-only at `PACK_ROOT` (`/data/pack` in Docker):

- **Canonical Docs & Handoffs:** `docs/PROGRESSION_CONTRACT.md`, `docs/stages_and_tiers.md`, `docs/DESIGN_BLUEPRINT.md`, `docs/PERFORMANCE_GUIDE.md`, and `docs/handoffs/from_*.md`.
- **FTB Quests Chapters & Market:** `pack/config/ftbquests/quests/chapters/*.snbt` (every quest & Frontier Guild Market trade parsed cleanly with SNBT escaping removed and Terraria coin labels normalized).
- **KubeJS Custom Scripts:** `pack/kubejs/startup_scripts/*.js` & `pack/kubejs/server_scripts/*.js` (custom items, Tier 0–5 AStages gating, pre-Nether recipes, unification, boss rules).
- **Shipping Bin Economy:** `pack/kubejs/data/shippingbin/trades/*.json` (converted into compact searchable payout tables using Copper/Silver/Gold/Platinum coin names).

## Quick Start on Proxmox / Docker

```bash
cd oracle-service
cp .env.example .env
# Edit .env and set UPSTREAM_API_KEY (for Gemini/Groq/OpenAI) or point UPSTREAM_BASE_URL to Ollama
docker compose up -d --build
```

Verify health & index stats:

```bash
curl http://127.0.0.1:8787/health
```

Test local retrieval without spending AI tokens:

```bash
curl -X POST http://127.0.0.1:8787/v1/search \
  -H "Content-Type: application/json" \
  -d '{"question": "How do I craft the Tier 2 Magic Proof?"}'
```

Open the optional web chat & search UI at `http://<proxmox-host>:8787/` (disable anytime via `ENABLE_WEB_UI=false`).

## Connecting Your Pelican Minecraft Container (`synota_oracle`)

In your Pelican server's **Startup / Environment Variables** (never inside `pack/config/`!), set:

```bash
SYNOTA_ORACLE_SIDECAR_URL=http://<proxmox-sidecar-ip-or-docker-host>:8787
# Only needed if you set SIDECAR_AUTH_TOKEN in oracle-service/.env:
SYNOTA_ORACLE_API_KEY=<same-as-SIDECAR_AUTH_TOKEN>
```

> **Notice:** With the sidecar enabled, your Gemini/OpenAI API key lives **only** inside `oracle-service/.env` on Proxmox — the Minecraft container never even holds your upstream LLM key!

## Hot-Reindexing After `git pull`

Whenever you pull a new modpack wave onto your Proxmox host, trigger an instant in-memory reindex with zero downtime:

```bash
curl -X POST http://127.0.0.1:8787/v1/reindex
# If SIDECAR_AUTH_TOKEN is set:
# curl -X POST -H "Authorization: Bearer <token>" http://127.0.0.1:8787/v1/reindex
```

## API Contract

| Endpoint | Method | Purpose |
| :--- | :--- | :--- |
| `/health` | `GET` | Health check, chunk/file counts by category, active upstream host & model. |
| `/v1/ask` | `POST` | Main `synota_oracle` mod endpoint: `{ player, question, world_context, history, model?, max_tokens?, temperature? }` → `{ answer, model, sources, retrieved_chunks, latency_ms }`. |
| `/v1/search` | `POST` | Local RAG retrieval debug endpoint (0 LLM tokens). |
| `/v1/reindex` | `POST` | Reloads all docs/quests/KubeJS/Shipping Bin chunks from `PACK_ROOT`. |
| `/` | `GET` | Lightweight dark Frontier web chat & RAG inspector UI (`ENABLE_WEB_UI=true`). |

## Running Locally Without Docker (Dev / Testing)

```bash
cd oracle-service
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
PACK_ROOT=.. uvicorn app.main:app --reload --port 8787
```
