# Handoff from Agent 6 (`synota_oracle` · `feat/synota-oracle`)

> **Mod Version:** `1.0.0` (`pack/mods/synota_oracle-1.0.0.jar`) — **Milestone 2 Complete**
> **Sidecar Service:** `oracle-service/` (FastAPI + Docker Compose + pure-Python hybrid BM25/TF-IDF RAG indexer)
> **Build Command:** `./scripts/build_oracle_mod.sh` (Gradle 8.8 + ForgeGradle 6.0 / Forge `1.20.1-47.4.0` / JDK 17, compiles with 0 errors and 0 warnings under `-Xlint:deprecation -Xlint:unchecked`).
> **Compatibility:** Zero hard mod dependencies and zero shaded libraries (Java 17 `java.net.http.HttpClient` + Minecraft's bundled Gson). Declares `displayTest="IGNORE_ALL_VERSION"`, so it runs cleanly **server-only** (clients don't need the mod installed), standalone in a debug world, or alongside the full modpack.

---

## 1. Commands

All commands run server-side and never block the Minecraft server tick thread (HTTP calls execute on a bounded background daemon pool and dispatch replies back via `server.execute(...)`).

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/ask <question>` | All players (`permissionLevel = 0` default) | Captures a live server-side world/multiblock/NBT/progression snapshot and queries either the direct OpenAI-compatible endpoint or the Milestone 2 Proxmox RAG sidecar (`POST /v1/ask`). |
| `/oracle ask <question>` | All players | Explicit alias for `/ask <question>`. |
| `/oracle inspect` | All players | Prints your live world context snapshot, target blockstate/BlockEntity capabilities, nearby scan summary, and deterministic diagnostics locally (**0 AI tokens spent**). |
| `/oracle clear` | All players | Clears your per-player sliding conversation memory. |
| `/oracle status` | All players | Displays active mode (`direct` / `sidecar`), endpoint host, model, API key source (`env:` / `config:` / `not set` — never prints the key), cooldown, and memory turns. |
| `/oracle help` | All players | Prints quick in-game command usage. |

---

## 2. Keybinds (Note for Agent 4)

- **Milestone 1 & 2:** **None** — `synota_oracle` currently uses formatted server-side chat with clickable `[Inspect]` and `[Clear Memory]` buttons so **server-only** deployments remain 100% frictionless. No edits to `pack/config/defaultoptions/keybindings.txt` are needed yet.
- If an optional Client Oracle GUI panel is added later (Milestone 2b), Agent 6 will document a verified non-conflicting keybind here for Agent 4 while preserving `displayTest="IGNORE_ALL_VERSION"`.

---

## 3. Live World Context & Expanded Milestone 2 Diagnostics (`DiagnosticEngine`)

When a player runs `/ask` or `/oracle inspect`, `WorldContextCollector` captures an immutable server-thread snapshot before spawning any async HTTP work:

- **Player State & Progression (Zero Hard Dependencies):** Dimension, biome, coordinates, gamemode, health/food, held mainhand/offhand items + capped NBT, and unlocked tiers/stages read safely from `synota_core_progress` persistent NBT + cached reflection into AStages (`AStagesUtil`) / KubeJS (`Stages`) + entity tags.
- **Expanded Non-X-Ray Disguised Ore Masking:** Any ore in `#synota:tier_1_ores` .. `#synota:tier_4_ores` OR the built-in fallback table above the player's current Party Tier is masked in both raycasts and 3D scans as `aether:holystone`, `minecraft:deepslate`, `minecraft:netherrack`, `minecraft:end_stone`, or `minecraft:stone`:
  - **Tier 1–3 Core & Phase 3:** Iron, Tin, Silver, Lead, Diamond, Emerald, Nickel, Aether (`ambrosium`, `zanite`, `gravitite`), Ancient Debris, Cobalt, Occultism `iesnium_ore`, Malum (`soulstone`, `brilliant`, `cthonic_gold`, `blazing_quartz`, `natural_quartz`), Forbidden & Arcanus (`arcane_crystal`, `xpetrified`, `stella_arcanum`).
  - **Wave 2 Terramity (all 18 JAR-verified ores):** Overworld (`sapphire`, `topaz`, `dimlite`, `iridescent`, `iridium`, `gaianite_cluster`), Nether (`nether_ruby`, `igneo_ruby`, `nether_iridium`, `daemonium`), End/Apex (`end_onyx`, `end_iridium`, `cosmic`, `profaned`, `bedrock_black_matter`, `decayed_black_matter`).
  - **Wave 2 Skarrier Mobs (all 8 JAR-verified ores):** `skarrier_mobs:{,tangled_}wrong_deepslate_ore_{gold,diamond,emerald,invulnerite}`.
  - **Phase 4 Mekanism Preview:** Osmium, Uranium, Fluorite (stone + deepslate).
- **Deterministic Multiblock & Setup Pre-Checks (`DiagnosticEngine`):**
  - **Tinkers' Construct (Smeltery / Foundry / Seared Melter):** `in_structure=false`, controller blocked behind or placed on a corner/open edge, invalid floor blocks (glass/tanks/non-seared in floor), mixed seared vs. scorched blocks, missing or empty fuel tank, missing drain, Seared Melter heat source check, Foundry 4-corner reminder.
  - **Botania:**
    - *Terrestrial Agglomeration Plate:* Exact 3×3 Livingrock/Lapis checkerboard check directly beneath `botania:terra_plate`.
    - *Runic Altar:* Checks within 7 blocks for a Mana Spreader + non-empty Mana Pool, reads `mana` / `manaToGet` NBT, and explicitly flags when fully charged and ready for Livingrock + Wand of the Forest.
    - *Portal to Alfheim:* Verifies the 5×5 Livingwood ring (either XY or ZY plane) around `botania:alfheim_portal`, ≥3 Glimmering Livingwood blocks, clear 3×3 interior, ≥2 `botania:natura_pylon` sitting directly on Mana Pools within 11 blocks, and ~150,000+ total Mana across the pylon pools.
  - **Occultism:** Scans around `occultism:golden_sacrificial_bowl` (or finds it from chalk/bowls) for chalk glyph counts by color on the pentacle plane, regular `occultism:sacrificial_bowl` presence & item fill count, candles, skulls, and `spirit_attuned_crystal`; also reports `storage_stabilizer` counts near `occultism:storage_controller`.
  - **Malum:** Checks `malum:spirit_altar` for overhead obstructions and scans within 4 blocks (±2 Y) for Runewood/Soulwood Item Pedestals & Stands (with item occupancy), Runewood/Brilliant Obelisk accelerators, and Spirit Jars.
  - **Forbidden & Arcanus (Hephaestus Forge):** Works on both `forbidden_arcanus:hephaestus_forge`, `darkstone_pedestal`, AND pre-transformation `minecraft:smithing_table` (when over darkstone or holding `mundabitur_dust`)! Verifies center block underneath (`arcane_chiseled_polished_darkstone` / `gilded_chiseled_polished_darkstone`), counts the 9×9 floor (`48` Polished Darkstone / `9` Arcane Chiseled / `4` Chiseled Arcane) + inner non-darkstone errors, and reports Darkstone Pedestals & Arcane Crystal Obelisks.
  - **Refined Storage (+ ExtraStorage / Cable Tiers / RS Addons):** Checks immediate 6-neighbor connectivity to RS blocks/cables/Ender IO RS Conduits, verifies Controller FE power (`0 FE` error), warns on **multiple Controllers** in one cluster, and flags empty `refinedstorage:disk_drive` with 0 Storage Disks.
  - **Ender IO:** Checks powered Ender IO machines (`alloy_smelter`, `sag_mill`, `slice_and_splice`, `soul_binder`, `powered_spawner`, `stirling_generator`, etc.) for a **missing Capacitor** (via inventory/NBT + `0` FE capacity detection), plus unbound `enderio:powered_spawner` soul check.
  - **Ars Nouveau & Generic Machines:** `enchanting_apparatus` missing `arcane_core` below, `imbuement_chamber` nearby `source_jar`, generic `0 FE` receivers, and empty fluid tanks.
  - **Synota Stage Locks:** Flags held items (`#synota:tier_1_locked` .. `#synota:tier_4_locked` + fallback list) or sealed portals/stations (Aether, Nether, End, Tier 1–4 stations) with exact canonical stage IDs from `docs/stages_and_tiers.md`.

---

## 4. Milestone 2 Proxmox / Pelican RAG Sidecar (`oracle-service/`)

A lightweight, zero-GPU Python/FastAPI + Docker Compose service lives in `oracle-service/`:

- **Live Auto-Indexing (`oracle-service/app/indexer.py`):** Indexes **162 live files → 415 chunks** across:
  - `docs/` & `docs/handoffs/from_*.md` (167 chunks)
  - `pack/config/ftbquests/quests/chapters/*.snbt` including `frontier_guild_market.snbt` (154 chunks, SNBT `&` unescaped & Terraria coins labeled)
  - `pack/kubejs/startup_scripts/*.js` & `pack/kubejs/server_scripts/*.js` (83 chunks)
  - `pack/kubejs/data/shippingbin/trades/*.json` (11 grouped economy tables covering all trade payouts)
- **Hybrid Retrieval (`oracle-service/app/retriever.py`):** Pure-Python BM25 + TF-IDF cosine + exact Minecraft ID (`mod:item`) boost + recipe/economy intent weighting + live `world_context` query enrichment (<5ms latency, zero GPU RAM).
- **Endpoints (`oracle-service/app/main.py`):**
  - `GET /health` — Docker health check + index/backend stats.
  - `POST /v1/ask` — Exact contract expected by `OracleHttpClient.java` (`{ player, question, world_context, history, model?, max_tokens?, temperature? }` → `{ answer, model, sources, retrieved_chunks, latency_ms }`).
  - `POST /v1/search` — Local RAG search debug endpoint (0 AI tokens).
  - `POST /v1/reindex` — Hot-reloads the index after `git pull` on Proxmox with zero downtime.
  - `GET /` — Optional dark Frontier web chat & RAG chunk inspector UI (`ENABLE_WEB_UI=true`).
- **Deployment Files:** `oracle-service/Dockerfile`, `oracle-service/docker-compose.yml`, `oracle-service/.env.example`, `oracle-service/README.md`, and `oracle-service/tests/test_oracle_service.py` (6/6 passing).

---

## 5. Security Architecture & Proxmox / Pelican Setup

### Secret Handling (Zero Client Leakage)
- Config file path: `config/synota_oracle-server.toml` (generated on first launch with `apiKey = ""`).
- Registered as `ModConfig.Type.COMMON` (NOT `ModConfig.Type.SERVER`) so Forge's `ConfigSync` **never transmits** `apiKey` or endpoint URLs to connecting clients.
- **Never commit or ship** `synota_oracle-server.toml` inside `pack/config/` or `.env` inside `oracle-service/`.

### Pelican Minecraft Container Environment Variables

| Env Var | Overrides TOML Key | Description |
| :--- | :--- | :--- |
| `SYNOTA_ORACLE_SIDECAR_URL` | `backend.sidecarUrl` | **Recommended (Milestone 2):** Base URL of `oracle-service/` on Proxmox (e.g., `http://10.0.0.50:8787`). Routes `/ask` to `<sidecarUrl>/v1/ask`. |
| `SYNOTA_ORACLE_API_KEY` | `backend.apiKey` | In Sidecar mode: optional shared `SIDECAR_AUTH_TOKEN` (keep your real Gemini/OpenAI key inside `oracle-service/.env` only!). In Direct mode: your Gemini/Groq/OpenAI key (optional for local Ollama). |
| `SYNOTA_ORACLE_BASE_URL` | `backend.baseUrl` | Direct-mode OpenAI-compatible base URL (default: `https://generativelanguage.googleapis.com/v1beta/openai`). |
| `SYNOTA_ORACLE_MODEL` | `backend.model` | Model ID (default: `gemini-2.5-flash`). |

### Copy-Paste Presets

#### Preset A — Milestone 2 Proxmox RAG Sidecar (Recommended)
On Proxmox (`oracle-service/.env`):
```bash
UPSTREAM_BASE_URL=https://generativelanguage.googleapis.com/v1beta/openai
UPSTREAM_MODEL=gemini-2.5-flash
UPSTREAM_API_KEY=<your-google-ai-studio-key>
SIDECAR_AUTH_TOKEN=<optional-random-shared-secret>
```
On Pelican Minecraft container:
```bash
SYNOTA_ORACLE_SIDECAR_URL=http://<proxmox-sidecar-ip>:8787
SYNOTA_ORACLE_API_KEY=<same-as-SIDECAR_AUTH_TOKEN-or-blank>
```

#### Preset B — Direct Gemini OpenAI-Compatible API (No Sidecar)
```bash
SYNOTA_ORACLE_BASE_URL=https://generativelanguage.googleapis.com/v1beta/openai
SYNOTA_ORACLE_MODEL=gemini-2.5-flash
SYNOTA_ORACLE_API_KEY=<your-google-ai-studio-key>
```

#### Preset C — Local Ollama on Proxmox (Direct or Sidecar Upstream)
```bash
# Direct from Pelican:
SYNOTA_ORACLE_BASE_URL=http://<proxmox-ollama-lan-ip>:11434/v1
SYNOTA_ORACLE_MODEL=qwen2.5:7b
# Or inside oracle-service/.env (reaches host Ollama via extra_hosts):
# UPSTREAM_BASE_URL=http://host.docker.internal:11434/v1
```
