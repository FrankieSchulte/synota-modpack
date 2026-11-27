# Handoff from Agent 6 (`synota_oracle` · `feat/synota-oracle`)

> **Mod Version:** `1.0.0` (`pack/mods/synota_oracle-1.0.0.jar`) — **Wave 4 Final Polish Complete**
> **Sidecar Service:** `oracle-service/` (FastAPI + Docker Compose + pure-Python hybrid BM25/TF-IDF RAG indexer)
> **Build Command:** `./scripts/build_oracle_mod.sh` (Gradle 8.8 + ForgeGradle 6.0 / Forge `1.20.1-47.4.0` / JDK 17, compiles with 0 errors and 0 warnings under `-Xlint:deprecation -Xlint:unchecked`).
> **Compatibility:** Zero hard mod dependencies and zero shaded libraries (Java 17 `java.net.http.HttpClient` + Minecraft's bundled Gson). Declares `displayTest="IGNORE_ALL_VERSION"`, so it runs cleanly **server-only** (clients don't need the mod installed), standalone in a debug world, or alongside the full modpack.

---

## 1. Commands

All commands run server-side and never block the Minecraft server tick thread (HTTP calls execute on a bounded background daemon pool and dispatch replies back via `server.execute(...)`).

### Player Commands
| Command | Permission | Description |
| :--- | :--- | :--- |
| `/ask <question>` | All players (`permissionLevel = 0` default) | Captures a live server-side world/multiblock/NBT/progression snapshot and queries either the direct OpenAI-compatible endpoint or the Proxmox RAG sidecar (`POST /v1/ask`). |
| `/oracle ask <question>` | All players | Explicit alias for `/ask <question>`. |
| `/oracle inspect` | All players | Prints your live world/entity/gear/recipe snapshot, target blockstate/BlockEntity capabilities (including probed face), nearby entities & blocks, and deterministic diagnostics locally (**0 AI tokens spent**). |
| `/oracle more` | All players | Prints the next page of lines if a longer Oracle answer was paginated (also triggered via the clickable `[Show More (+N)]` chat pill). |
| `/oracle clear` | All players | Clears your per-player sliding conversation memory and any pending overflow pages. |
| `/oracle status` | All players | Displays active mode (`direct` / `sidecar`), endpoint host, model, masked API key source (`env:` / `config:` / `runtime-override` / `not set` — never prints the full key), cooldown, and memory turns. |
| `/oracle help` | All players | Prints quick in-game command usage (shows OP subcommands only to level ≥ 2). |

### OP Live-Testing Commands (Wave 4 — Zero-Restart API Setup)
Works immediately in singleplayer with cheats enabled, for server OPs (`permissionLevel = 2`), or directly from the dedicated server console. **Security:** Replies privately to the command sender only via `sendSystemMessage` (NEVER broadcasts to other players/ops, NEVER logs the raw key, and only displays a masked preview like `AIza...xxxx`).

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/oracle setkey <apiKey>` | OP (`level 2`) | Saves `<apiKey>` into local runtime `config/synota_oracle-server.toml` (`OracleConfig.COMMON.apiKey.set(...)` + `.save()`) and activates it immediately for `/ask` without restarting Minecraft. If `SYNOTA_ORACLE_API_KEY` env var is also set, activates a live runtime override until restart (or `/oracle clearkey`) and notifies the caller. |
| `/oracle clearkey` | OP (`level 2`) | Clears the saved API key from `config/synota_oracle-server.toml` and removes any live runtime key override. |
| `/oracle setmodel <model>` | OP (`level 2`) | Switches and saves the active model live (e.g., `gemini-2.5-flash`, `qwen2.5:7b`, `llama-3.3-70b-versatile`, `gpt-4o-mini`). |
| `/oracle seturl <baseUrl\|preset>` | OP (`level 2`) | Switches and saves the OpenAI-compatible base URL live. Accepts any `http(s)://...` URL or shorthand presets: `gemini`, `ollama`, `groq`, `openai`, `openrouter`. |

---

## 2. Keybinds (Note for Agent 4)

- **Wave 1–4:** **None** — `synota_oracle` uses formatted server-side chat with clickable `[Inspect]` and `[Clear Memory]` buttons so **server-only** deployments remain 100% frictionless. No edits to `pack/config/defaultoptions/keybindings.txt` are needed.

---

## 3. Live World Context & Deterministic Diagnostics (`DiagnosticEngine`)

When a player runs `/ask` or `/oracle inspect`, `WorldContextCollector` captures an immutable server-thread snapshot before spawning any async HTTP work:

- **Player State, Gear, Curios & Status Effects (Zero Hard Dependencies):** Dimension, biome, coordinates, gamemode, health/food, held mainhand/offhand items + capped NBT, **equipped armor (4 slots)**, **equipped Curios accessories** (via safe cached reflection into Curios 5.x), **active status effects** (with duration & level, including Mekanism radiation detection), **compact hotbar + key `synota:` progression items** (trophies/seals), and unlocked tiers/stages read safely from `synota_core_progress` persistent NBT + cached reflection into AStages (`AStagesUtil`) / KubeJS (`Stages`) + entity tags.
- **Entity / Boss Raycast & Nearby Living Entities:** Server-side entity raycast (`entityRaycastDistance = 16.0` default) captures looked-at bosses, mobs, or dropped items (entity ID, name, HP/maxHP, armor, status effects, `[BOSS]` flag) plus up to 10 nearby notable living entities (bosses prioritized) so players can aim at any boss and ask `/ask how do I beat this?`.
- **Sided BlockEntity Capabilities & Live `RecipeManager` Grounding:** `NbtSanitizer` probes `ForgeCapabilities.ENERGY`, `FLUID_HANDLER`, and `ITEM_HANDLER` with sided fallback (`null` → `hitFace` → all 6 cardinal directions) so directional machines (Thermal, Mekanism, Ender IO, Industrial Foregoing) report accurate FE/tanks/slots plus the hit/probed face. `RecipeLookupHelper` attaches up to 4 live server `RecipeManager` entries for the held item and looked-at block so the AI sees exact 1.20.1 recipes.
- **Player Gear & Status Pre-Checks:** Flags equipped `enigmaticlegacy:cursed_ring` (Ring of the Seven Curses), active Mekanism Radiation effects, and unclaimed progression seals / boss trophies sitting in inventory (`guild_initiation_seal`, `frontier_boss_trophy`, `sun_spirit_trophy`, `nether_lord_trophy`). Mekanism Fission Reactor & Industrial Turbine multiblock scans widened to `±8` horizontal (`-5..+7` Y) for large endgame reactors.
- **Non-X-Ray Disguised Ore Masking:** Any ore in `#synota:tier_1_ores` .. `#synota:tier_4_ores` OR the built-in fallback table above the player's current Party Tier is masked in both raycasts and 3D scans as `aether:holystone`, `minecraft:deepslate`, `minecraft:netherrack`, `minecraft:end_stone`, or `minecraft:stone`:
  - **Tier 1–3 Core & Phase 3:** Iron, Tin, Silver, Lead, Diamond, Emerald, Nickel, Aether (`ambrosium`, `zanite`, `gravitite`), Ancient Debris, Cobalt, Occultism `iesnium_ore`, Malum (`soulstone`, `brilliant`, `cthonic_gold`, `blazing_quartz`, `natural_quartz`), Forbidden & Arcanus (`arcane_crystal`, `xpetrified`, `stella_arcanum`).
  - **Wave 2 Terramity (all 18 JAR-verified ores, Tiers 2–5):** Overworld (`sapphire`, `topaz`, `dimlite`, `iridescent`, `iridium`, `gaianite_cluster`), Nether (`nether_ruby`, `igneo_ruby`, `nether_iridium`, `daemonium`), End Tier 4 (`end_onyx`, `end_iridium`, `cosmic`, `profaned`), Apex Tier 5 (`bedrock_black_matter_ore`, `decayed_black_matter_ore`).
  - **Wave 2 Skarrier Mobs (all 8 JAR-verified ores):** `skarrier_mobs:{,tangled_}wrong_deepslate_ore_{gold,diamond,emerald,invulnerite}`.
  - **Phase 4 Mekanism (Tier 4):** `mekanism:{,deepslate_}{osmium,uranium,fluorite}_ore`.
- **Deterministic Multiblock & Setup Pre-Checks (`DiagnosticEngine`):**
  - **Mekanism (Wave 4 — Phase 4 Tech IV):**
    - *Metallurgic Infuser & Infusing Factories:* Checks FE/J energy (`0 FE` error), inspects `InfusionTanks` NBT for missing/empty infusion chemical (flags 0 mB error and reminds about 8× Enrichment Chamber yield, or reports the exact loaded chemical & Dump button), and checks empty input slot.
    - *Fission Reactor:* Checks formed multiblock state, counts casings, **Fission Reactor Ports** (`0` error / `< 4` warning with Configurator mode tip), **Fission Fuel Assemblies**, and verifies every vertical fuel column is topped with a **Control Rod Assembly** (`uncoveredFuelColumns` error).
    - *Industrial Turbine:* Checks formed state and counts Turbine Rotors, Rotational Complex, Pressure Dispersers, Electromagnetic Coils, Turbine Valves (`< 2` warning), and Turbine Vents.
    - *Supercritical Phase Shifter (SPS):* Checks formed state, counts SPS Casings, **SPS Ports** (`< 3` error), **Supercharged Coils** (`0` error), and `0 FE` on targeted SPS Port.
    - *Digital Miner:* Checks `0 FE` power, verifies non-empty `filters` NBT (`0` filters error), reports current `radius` vs pack cap (`maxRadius = 24`), reminds that Anchor chunkloading is disabled (use FTB Chunks), and notes `mekanism:miner_blacklist` (spawners, Cataclysm altars, Terramity Black Matter ores).
    - *Cardboard Box:* Triggers when holding `mekanism:cardboard_box` or looking at one — emits an explicit `ERROR` when aiming at any blacklisted mod/block (`waystones`, `shippingbin`, `bountiful`, `lightmanscurrency`, `lootr`, `minecraft:spawner`, `aether:sun_altar`, `forbidden_arcanus:hephaestus_forge`, `malum:spirit_altar`, `occultism:golden_sacrificial_bowl`, and all 6 Cataclysm boss altars/respawners).
  - **Tinkers' Construct (Smeltery / Foundry / Seared Melter):** `in_structure=false`, controller blocked behind or placed on a corner/open edge, invalid floor blocks (glass/tanks/non-seared in floor), mixed seared vs. scorched blocks, missing or empty fuel tank, missing drain, Seared Melter heat source check, Foundry 4-corner reminder.
  - **Botania:** Terra Plate 3×3 Livingrock/Lapis checkerboard, Runic Altar (Mana Spreader within 7 blocks, Mana Pool charge, `mana`/`manaToGet` NBT + Livingrock/Wand finish alert), Portal to Alfheim (5×5 Livingwood ring in XY/ZY plane, ≥3 Glimmering Livingwood, clear 3×3 interior, ≥2 `botania:natura_pylon` on Mana Pools within 11 blocks, ~150k total Mana).
  - **Occultism:** Golden Sacrificial Bowl pentacle scan (chalk glyph counts by color, regular Sacrificial Bowls + item occupancy, candles/skulls/crystals) and Storage Actuator stabilizer count.
  - **Malum:** Spirit Altar overhead clearance, Runewood/Soulwood Item Pedestals & Stands within 4 blocks (±2 Y), Obelisk accelerators, and Spirit Jars.
  - **Forbidden & Arcanus:** Hephaestus Forge (and pre-transformation Smithing Table over Darkstone or while holding Mundabitur Dust) — center block check, 9×9 Darkstone floor counts (`48` Polished / `9` Arcane Chiseled / `4` Chiseled Arcane), Darkstone Pedestals, and Arcane Crystal Obelisks.
  - **Refined Storage:** Immediate 6-neighbor connectivity to RS blocks/cables/Ender IO RS Conduits, Controller `0 FE` check, multiple-Controller conflict warning, empty Disk Drive check.
  - **Ender IO:** Missing Capacitor check across powered Ender IO machines (`alloy_smelter`, `sag_mill`, `slice_and_splice`, `soul_binder`, `powered_spawner`, `stirling_generator`, etc.) + unbound Powered Spawner soul check.
  - **Ars Nouveau, Generic Machines & Stage Locks:** `enchanting_apparatus` missing `arcane_core`, `imbuement_chamber` nearby `source_jar`, generic `0 FE` / empty tanks, and Tier 1–4 locked items/stations/portals (`mekanism:*`, `mekanismgenerators:*`, `mekanismtools:*` included).

---

## 4. Proxmox / Pelican RAG Sidecar (`oracle-service/`)

A lightweight, zero-GPU Python/FastAPI + Docker Compose service lives in `oracle-service/`:

- **Live Auto-Indexing (`oracle-service/app/indexer.py`):** Verified against Wave 3/4 repo (**209 live files → 534 chunks**, `10/10` unit tests passing):
  - `docs/` & `docs/handoffs/from_*.md` (**186 chunks**)
  - `pack/config/ftbquests/quests/chapters/*.snbt` including `tier_4_void_mastery.snbt`, `tier_5_magitech_convergence.snbt`, and `frontier_guild_market.snbt` (**214 chunks**, SNBT `&` unescaped & Terraria coins labeled)
  - `pack/kubejs/startup_scripts/*.js` & `pack/kubejs/server_scripts/*.js` including `05_compat_mekanism.js` and `02d_gating_tier4_5.js` (**120 chunks**)
  - `pack/kubejs/data/shippingbin/trades/*.json` with dedicated Tier 0, Tier 1, Tier 2, Tier 3, Tier 4, and Tier 5 payout tables (**14 chunks**)
- **Hybrid Retrieval (`oracle-service/app/retriever.py`):** Pure-Python BM25 + TF-IDF cosine + exact Minecraft ID (`mod:item`) boost + recipe/economy intent weighting + live `world_context` query enrichment (<5ms latency, zero GPU RAM).
- **Endpoints (`oracle-service/app/main.py`):** `GET /health`, `POST /v1/ask`, `POST /v1/search`, `POST /v1/reindex`, and optional `GET /` dark Frontier web chat/search UI (`ENABLE_WEB_UI=true`).

---

## 5. Security Architecture & Proxmox / Pelican Setup

### Secret Handling (Zero Client Leakage)
- Config file path: `config/synota_oracle-server.toml` (generated on first launch with `apiKey = ""`).
- Registered as `ModConfig.Type.COMMON` (NOT `ModConfig.Type.SERVER`) so Forge's `ConfigSync` **never transmits** `apiKey` or endpoint URLs to connecting clients.
- **Never commit or ship** `synota_oracle-server.toml` inside `pack/config/` or `.env` inside `oracle-service/`.

### Quick Singleplayer / Admin Testing (Zero Restart)
1. Launch a singleplayer world with cheats (or join as OP level ≥ 2).
2. Run `/oracle setkey <your-google-ai-studio-gemini-key>` in chat (saved privately to local `config/synota_oracle-server.toml`, masked confirmation only).
3. Test immediately with `/ask why isn't my smeltery forming?` or `/oracle inspect`.
4. Optionally switch models/endpoints live with `/oracle setmodel qwen2.5:7b` + `/oracle seturl ollama` (or `/oracle clearkey` when done).

### Pelican Minecraft Container Environment Variables (Dedicated Server)
| Env Var | Overrides TOML Key | Description |
| :--- | :--- | :--- |
| `SYNOTA_ORACLE_SIDECAR_URL` | `backend.sidecarUrl` | **Recommended:** Base URL of `oracle-service/` on Proxmox (e.g., `http://10.0.0.50:8787`). Routes `/ask` to `<sidecarUrl>/v1/ask`. |
| `SYNOTA_ORACLE_API_KEY` | `backend.apiKey` | In Sidecar mode: optional shared `SIDECAR_AUTH_TOKEN` (keep your real Gemini/OpenAI key inside `oracle-service/.env` only!). In Direct mode: your Gemini/Groq/OpenAI key (optional for local Ollama). |
| `SYNOTA_ORACLE_BASE_URL` | `backend.baseUrl` | Direct-mode OpenAI-compatible base URL (default: `https://generativelanguage.googleapis.com/v1beta/openai`). |
| `SYNOTA_ORACLE_MODEL` | `backend.model` | Model ID (default: `gemini-2.5-flash`). |
