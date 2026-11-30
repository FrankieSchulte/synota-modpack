# Wave 10 — Performance, Memory & Live Log Audit (`feat/visuals-and-perf`)

> **Scope:** Client/server performance configs, RAM deduplication, Wave 9 boss arena safety (`EntityCulling` + `ServerCore`), and full triage of the live playtest log summary (`latest_log_summary.txt`).
> **Boundary Compliance:** Zero changes to `companion-mod/**`, `pack/mods/**`, `pack/kubejs/**`, `pack/config/ftbquests/**`, or `pack/config/bountiful/**`. All 5 stability hotfixes verified 100% intact.

---

## 1. Config Changes Applied & Rationale

### 1.1 `pack/config/alltheleaks.json` *(Created)*
Enabled AllTheLeaks (`1.1.6`) RAM deduplication and live F3 leak diagnostics:
- `"ingredientDedupe": true` — deduplicates vanilla/modded recipe `Ingredient` objects in memory.
- `"resourceLocationDedupe": true` — deduplicates `ResourceLocation` instances across the 200+ mod registry.
- `"showSummaryOnDebugScreen": true`, `"logIntervalInMinutes": 10`, `"memoryUsageWarningPercentage": 90` — surfaces leak/memory telemetry on F3 and logs periodic health summaries without spam.
- `"preventSearchIgnoredItems": false`, `"debugItemStackModifications": false`, `"debugThreadsStuck": false`, `"skipMods": []` — zero runtime overhead from debug hooks.
- *Watchpoint:* AllTheLeaks is ModernFix-aware (`modernfix-mixins.properties` also runs `deduplicate_location=true` and `ingredient_item_deduplication=true`). If any mod ever throws an `ATLUnsupportedOperation` exception from mutating a cached recipe `ItemStack`, flip `"ingredientDedupe": false` while keeping `"resourceLocationDedupe": true` and all leak patches active.

### 1.2 `pack/config/entityculling.json` *(Updated)*
Appended **25 verified entities** to both `entityWhitelist` and `tickCullingWhitelist` so tall arena bosses, burrowing/multi-part encounters, and Verity never vanish or stall animations when partially occluded behind arena pillars, waves, or terrain:
- **Bosses' Rise (`block_factorys_bosses`):** `yeti`, `sandworm`, `kraken`, `kraken_tentacle`, `infernal_dragon`, `underworld_knight`
- **Eternal Starlight (`eternal_starlight`):** `the_gatekeeper`, `starlight_golem`, `lunar_monstrosity`, `permafrost`, `solar_creeper`
- **Born in Chaos (`born_in_chaos_v1`):** `lord_pumpkinhead`, `lord_pumpkinhead_withouta_horse`, `lord_the_headless`, `sir_pumpkinhead`, `sir_pumpkinhead_without_horse`, `sir_the_headless`, `supreme_bonescaller`, `supreme_bonescaller_stage_2`, `krampus`, `missioner`, `nightmare_stalker`, `lifestealer_true_form`
- **Previously Missed Boss / Companion:** `irons_spellbooks:dead_king` (pillar-heavy Catacombs arena), `synota_oracle:verity` (player companion)
- *Caverns & Chasms (`caverns_and_chasms`):* Audited — contains only regular underground mobs (`deeper`, `evendeeper`, `peeper`, `mime`, etc.), no arena bosses; intentionally left culled for cave FPS.

### 1.3 `pack/config/servercore/config.yml` *(Updated)*
Appended **46 verified boss & multi-phase entities** to `activation-range.excluded-entity-types` so ServerCore's 32-block `monster` activation range **never** freezes boss AI mid-fight when players kite, fly, or respawn across large arenas:
- **Wave 9 Bosses (23 entities):** All `block_factorys_bosses`, `eternal_starlight`, and `born_in_chaos_v1` bosses & phase forms listed in §1.2.
- **Earlier-Wave Parity Fix (23 entities previously in `entityculling.json` / `carryon-common.toml` but missing from ServerCore):** `irons_spellbooks:dead_king`, all 10 `terramity` bosses (`gob`, `super_sniffer`, `ultra_sniffer`, `trial_guardian`, `virtue`, `enchanter_merlin`, `sorceress_circe`, `gundalf`, `duskrok`, `hellrok`), all 9 `skarrier_mobs` bosses/parts (`endorah_body`, `endorah_head_main`, `endorah_head_main_flying`, `grave_construct`, `grave_construct_phase_melee`, `grave_construct_phase_ranged`, `slither_matriarch`, `colossadon`, `tunnel_gore`), and 3 `deeperdarker` bosses/elites (`stalker`, `shriek_worm`, `shattered`).

### 1.4 `pack/config/streamsreflowing-client.properties` *(Updated)*
- `maxStreamParticlesPerTick`: `500` → **`250`** — halves worst-case waterfall spray burst near dense cascades while keeping streams lush.
- `streamParticleScanRadius`: `256` → **`96`** (6 chunks) — cuts background waterfall scan area by **>7×** (`π × 256²` → `π × 96²`) while still exceeding vanilla particle visibility distance.
- `partnerParticles=true`, `waterfallFoam=1`, `streamBubbles=1`, and `particlesOnVanillaWater=false` remain cleanly paired with `particular-common.toml` (`waterfallSpray = false`).

### 1.5 `pack/config/weatherglass.properties` *(Updated)*
- Appended Wave 9 glass-bearing mods `caverns_and_chasms` (Float/Frosted/Ornate Glass) and `eternal_starlight` (Dusk Glass) to `glass_mods_auto` (**21** pre-enabled mods total, `glass_mods_off=` empty) so Wave 9 glass renders weather effects cleanly without popping a first-join chat prompt.

---

## 2. Audited Configs Verified Optimal & Preserved Intact

| Config File | Audit Result |
| :--- | :--- |
| `pack/config/modernfix-mixins.properties` | **Optimal — kept intact.** `deduplicate_location=true`, `faster_item_rendering=true`, `remove_spawn_chunks=true`, plus all GA defaults active. Deliberately kept `dynamic_resources=false` (Tinkers/KubeJS/Epic Fight composite models), `deduplicate_climate_parameters=false` (known TerraBlender conflict), `clear_mixin_classinfo=false` (late Mixin reflection safety), and `packet_leak=false` (experimental; Packet Fixer 3.3.2 + AllTheLeaks handle networking/leaks). |
| `pack/config/immediatelyfast.json` | **Optimal — kept intact.** All 5 regular batching/atlas/buffer optimizations enabled; `experimental_screen_batching=false` & `experimental_sign_text_buffering=false` preserved for Oculus + Epic Fight stability. |
| `pack/config/servercore/optimizations.yml` | **Optimal — kept intact.** All 4 flags (`reduce-sync-loads`, `cache-ticking-chunks`, `fast-biome-lookups`, `cancel-duplicate-fluid-ticks`) enabled. |
| `pack/config/streamsreflowing.properties` | **Optimal — kept intact.** `terrainAccuracyLevel=LOW`, `watershedSize=BLOCKS_512`, `streamDimensions=minecraft:overworld`, `fastTerrainEstimate=true`, `fastChunkLoading=true`, `welcomeMessage=false`. |
| `pack/config/particular-common.toml` | **Optimal — kept intact.** `waterfallSpray = false` (defers to Streams Reflowing), `updateNotice = false`, well-balanced leaf/firefly/dust rates. |
| `pack/config/sound_physics_remastered/soundphysics.properties` | **Optimal — kept intact.** Already tuned to `16` rays × `2` bounces, `8` occlusion rays, `96.0` max distance, `evaluate_ambient_sounds=false`, `update_moving_sounds=false`, `unsafe_level_access=false`. |
| `pack/config/dynamic_fps.json` | **Optimal — kept intact.** `idle.timeout=0` / `abandoned=60` preserves smooth 60 FPS **Absolute Afk Cinema** pans; `hovered=30`, `unfocused=15`, `invisible=1`. |
| **Hotfix #1:** `pack/config/badoptimizations.txt` | **Verified intact:** `enable_entity_flag_caching: false`, `enable_sky_angle_caching_in_worldrenderer: false`, `enable_sky_color_caching: false`. |
| **Hotfix #2:** `pack/config/DistantHorizons.toml` | **Verified intact:** `_version = 5`, `rendererMode = "DISABLED"`, `generatorPlan = "DISABLED"`. |
| **Hotfix #3:** `pack/config/embeddium-options.json` | **Verified intact:** `use_advanced_staging_buffers: false` (all safe performance flags enabled). |
| **Hotfix #4:** `pack/config/embeddium-mixins.properties` | **Verified intact:** `mixin.features.render.world.clouds=false`. |
| **Hotfix #5:** `pack/config/fml.toml` | **Verified intact:** `earlyWindowControl = false`, `versionCheck = false`, `disableOptimizedDFU = true`. |

---

## 3. Live Playtest Log Audit (`latest_log_summary.txt`)

### 3.1 Real Actionable Pack Bugs *(Handoff to Agent 3 / Integrator — Out of Scope Here)*

> [!IMPORTANT]
> In Minecraft 1.20.1, a single missing required entry in a JSON tag file causes the **entire tag to fail to load**. Three `synota:` Skill Tree XP tags failed to load in the live playtest session:

1. **[P0 — Broken Tag] `synota:mining_xp_ores` failed to load**
   - *Log line:* `Couldn't load tag synota:mining_xp_ores as it is missing following references: occultism:copper_ore (from KubeJS Resource Pack [data])`
   - *Fix (Agent 3 — `pack/kubejs/data/synota/tags/blocks/mining_xp_ores.json`):* Remove `occultism:copper_ore` (Occultism only registers `silver_ore` and `iesnium_ore`), or mark optional mod entries with `{"id": "...", "required": false}`.
2. **[P0 — Broken Tag] `synota:farming_xp_crops` failed to load**
   - *Log line:* `Couldn't load tag synota:farming_xp_crops as it is missing following references: aether_redux:aevyrn_bush (from KubeJS Resource Pack [data])`
   - *Fix (Agent 3 — `pack/kubejs/data/synota/tags/blocks/farming_xp_crops.json`):* Fix or remove the non-existent `aether_redux:aevyrn_bush` reference against the `aether-redux-2.0.19` JAR registry.
3. **[P0 — Broken Tag] `synota:hearty_meals` failed to load**
   - *Log line:* `Couldn't load tag synota:hearty_meals as it is missing following references: mynethersdelight:magma_cake (from KubeJS Resource Pack [data])`
   - *Fix (Agent 3 — `pack/kubejs/data/synota/tags/items/hearty_meals.json`):* Replace `mynethersdelight:magma_cake` with the actual registered item ID (e.g., `mynethersdelight:magma_cake_slice` or `mynethersdelight:magma_cake_block`, verified in JAR).
4. **[P2 — Cosmetic Config Error] `Error parsing loot.lootItemT5!` & `Error parsing loot.lootItemT6!`**
   - *Source:* `pack/config/lightmanscurrency-common.txt` lines 22–23 (`lootItemT5=""` and `lootItemT6=""`). Lightman's `.txt` parser treats `""` as an invalid `ItemOption`.
   - *Impact:* **Harmless** because `[loot.entities] enabled=false` and `[loot.chests] enabled=false` already disable all native LC loot drops. Agent 3 can silence both startup ERROR lines by removing lines 21–23 or assigning valid item IDs.

### 3.2 Harmless Upstream Mod Noise *(Verified Safe to Ignore)*

- **Optional Cross-Mod Tags Missing `"required": false`:** `skarrier_mobs:*` (uninstalled `alexscaves`, `antarchy`, `composite_material`, `hedges_bestiary`), `ctov:wares/*` (uninstalled `wares`), `aether_redux:swet_jelly` (uninstalled `aether_genesis`). Standard upstream packaging noise.
- **`DistantHorizons.toml` `mapTest` Error:** `Unable to convert config value [{}] from String to HashMap for config [mapTest]` — upstream DH bug where its unused `[client.advanced.debugging.exampleConfigScreen]` writes `"{}"` and logs on re-read. Zero gameplay/rendering impact.
- **`Ignoring unknown attribute 'reach-entity-attributes:reach'` (218×):** Fabric/Architectury reach attribute key referenced in data; Forge 1.20.1 uses `forge:entity_reach` / `forge:block_reach`.
- **Dynamic/Fluid Blockstate Warnings:** `ars_nouveau:magelight_torch` (32×), `industrialforegoing` 10 fluid blockstates (16× each), `malum:weeping_well_*` (4× each). These render via fluid/custom renderers rather than static JSON block models.
- **Embeddium "Tainted" & Conditional Mixin Class Probes:** `Mod mixin into Embeddium internals detected` (expected with Oculus/Embeddium Extra/Dynamic Lights/CullLessLeaves/ImmediatelyFast); `ClassNotFoundException` for `SkyrootMimicRenderer`, `FestiveSwetRenderer`, and `net.caffeinemc.mods.sodium.*` (normal conditional mixin probes for optional mods / Sodium 0.6 vs Embeddium 0.3).
- **Upstream Asset/Recipe/Mixin Quirks:**
  - `mowziesmobs` missing `black_pink_grottol.json` / `diamond_grottol.json` (unused block models)
  - `terramity` `es_419`/`ru_ru` Patchouli credits parse errors & `nyxium_greatsword_oversized.json`
  - `tconstruct:tools/parts/fake_storage_block_casting` JEI multi-recipe warning (casting works normally)
  - `wom:valkyrie/valkyrie_idle` upstream Weapons of Miracles datapack animation constructor warning
  - `undertale_death_screen` & `satin` mixin configs missing `"minVersion"`
  - `A mod is calling registerReloadListener at the wrong time` — **ModernFix actively intercepts and prevents** the concurrency crash this warns about.
  - `Non-existent template pool reference: minecraft:` (64×) — empty fallback jigsaw pool strings in upstream structure mods.
  - `Requested creation of existing team 'Team_*'` (8× each) & Epic Fight `defineId` warnings — harmless runtime faction/entity-data registration messages.
  - `Incorrect key server.compactingUpgrade...` — Forge auto-initializing default `sophisticatedbackpacks-server.toml` / `sophisticatedstorage-server.toml` keys on first world load.
  - `GET request failed. Response Code: 301` — upstream mod update checker hitting an HTTP→HTTPS redirect.

---

## 4. In-Game Live Performance Diagnostic Commands

Run these commands in-game (singleplayer with cheats or server OP/console) to verify live TPS, MSPT, frametimes, and memory behavior after syncing:

| Goal | Exact Command | What to Check |
| :--- | :--- | :--- |
| **Server Tick Health (TPS / MSPT)** | `/spark tps` | Target **20.0 TPS** and **< 35 ms MSPT** (matches ServerCore `target-mspt: 35`). |
| **Server CPU / Tick Flamegraph (60 s)** | `/spark profiler start --timeout 60` | Generates a shareable spark viewer URL pinpointing any slow entity/tile-entity/chunk tick hotspot. |
| **Client FPS / Render Flamegraph (60 s)** | `/sparkc profiler start --timeout 60` | Profiles the client render thread (`RenderSystem`, particles, EntityCulling, shaders, HUD) for frametime spikes. |
| **RAM, GC & Memory Pressure** | `/spark health --memory` | Checks heap utilization, GC pause frequency, and system CPU load. |
| **ServerCore Dynamic Scaling Status** | `/servercore status` | Verifies active `CHUNK_TICK_DISTANCE`, `SIMULATION_DISTANCE`, `VIEW_DISTANCE`, and `MOBCAP_PERCENTAGE`. |
| **Mobcap Saturation Check** | `/mobcaps` | Confirms whether hostile/passive spawns are near cap or being throttled. |
| **AllTheLeaks Deduplication Check** | Press **`F3`** (Debug Screen) | With `"showSummaryOnDebugScreen": true`, verify AllTheLeaks active leak-fix & deduplication summary is displayed cleanly on the F3 overlay. |
