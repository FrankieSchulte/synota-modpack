# Handoff From Agent 5 (Visual Overhaul & Performance — `feat/visuals-and-perf`)

> **Status:** Wave 5 Polish Triage Complete (`main` @ `72b1ac8`) — Reverted main menu to default vanilla Minecraft title screen (`cumulus_menus-client.toml` + `aether-client.toml`), silenced Wave 4b + BWG Weather Glass first-join chat nags (`19` glass mods pre-enabled in `weatherglass.properties`), whitelisted all 5 Wave 4b bosses/elites + 2 ritual stations in `entityculling.json`, and preserved all 5 stability hotfixes intact (without touching `pack/index.toml`, `supplementaries-client.toml`, `pack/mods/*.pw.toml`, `pack/kubejs/**`, or `companion-mod/**`).

---

## 0. Completed Wave 5 Polish Triage Deliverables (`wave5_polish_triage.md` & `from_mod_integration.md` §19)

1. **[P0] Restored Normal Default Minecraft Title Screen (`pack/config/cumulus_menus-client.toml` + `pack/config/aether-client.toml`):**
   - Created `pack/config/cumulus_menus-client.toml` under `[Menu]` with `"Enable Menu API" = false`, `"Active Menu" = "cumulus_menus:minecraft"`, and `"Enables menu selection button" = false`.
   - Updated `pack/config/aether-client.toml`: kept `"Enables Aether menu button" = false` and `"Enables world preview" = false`, and set `"Enables toggle world button" = false`, `"Enables quick load button" = false`, and `"Disable Cumulus button" = true` so no Aether/Cumulus corner buttons or Aether Redux title screen override appear on launch.
2. **[P0] Silenced Weather Glass First-Join Chat Nag (`pack/config/weatherglass.properties`):**
   - Appended `chipped`, `deeperdarker`, `hexerei`, `supplementaries`, and `biomeswevegone` into `glass_mods_auto` (**19** total pre-enabled glass mods, sorted cleanly) with `glass_mods_off=` empty.
3. **[P1] Updated Entity Culling Whitelists for Wave 4b Bosses & Ritual Stations (`pack/config/entityculling.json`):**
   - Appended `deep_aether:eots_controller`, `deep_aether:eots_segment`, `deeperdarker:stalker`, `deeperdarker:shriek_worm`, and `deeperdarker:shattered` to both `entityWhitelist` and `tickCullingWhitelist`.
   - Appended `bloodmagic:altar` and `hexerei:mixing_cauldron` to `blockEntityWhitelist`.
4. **[P1] All 5 Stability Hotfixes Verified 100% Intact:**
   - `pack/config/badoptimizations.txt`: `enable_entity_flag_caching: false`, `enable_sky_angle_caching_in_worldrenderer: false`, `enable_sky_color_caching: false`.
   - `pack/config/DistantHorizons.toml`: `_version = 5`, `rendererMode = "DISABLED"`, `generatorPlan = "DISABLED"`.
   - `pack/config/embeddium-options.json`: `"use_advanced_staging_buffers": false`.
   - `pack/config/embeddium-mixins.properties`: `mixin.features.render.world.clouds=false`.
   - `pack/config/fml.toml`: `earlyWindowControl = false`.
5. **Notes for Integrator / Future Polish:**
   - Intentionally did **not** touch `pack/index.toml` (owned by Agent 4 in Wave 5; Integrator will run `packwiz refresh` on `main` post-merge to index `config/cumulus_menus-client.toml`).
   - Note: `Chipped` (`Athena` CTM) glass & `Supplementaries` dynamic models (`sconce`, `globe`, `sign_post`) should be spot-checked with shaders ON/OFF during boot testing (per `from_mod_integration.md` §19). Also ready in a future pass to add the 21 Wave 4b biomes (`deep_aether`, `aether_redux`, `deeperdarker`, `ars_elemental`, `hexerei:willow_swamp`) to `pack/config/ambientfog/biome_fog.json` if custom per-biome fog tuning is desired there.

---

## 1. Completed Wave 5 Visual Deliverables (Merged in `72b1ac8`)

1. **Replaced `Better Clouds Reforged` with `ATMOSPHERICS` (`2.6.8.1`, CurseForge `1493725`, `side = "client"`):**
   - Removed `pack/mods/better-clouds-reforged.pw.toml` and `pack/config/better_cloud.toml`.
   - Added `pack/mods/atmospherics.pw.toml` (`atmospherics-2.6.8.1-mc-1.20.1.jar`, `side = "client"`, zero dependencies, zero server networking).
   - **Embeddium Story Mode Clouds Bridge (`pack/config/embeddium-mixins.properties`):** Direct JAR audit of `embeddium-0.3.31+mc1.20.1.jar` confirmed Embeddium reads `embeddium-mixins.properties` (ignoring `sodium-mixins.properties` which Atmospherics tries to patch). Shipping `mixin.features.render.world.clouds=false` lets **ATMOSPHERICS Story Mode Clouds** render cleanly on first launch without requiring a restart, while preserving Embeddium's `use_fog_occlusion: true` and `use_advanced_staging_buffers: false`.
   - **Curated 261-Biome Preset (`pack/config/ambientfog/biome_fog.json` & backup preset `pack/config/ambientfog/presets/Synota Frontier.json`):**
     - Schema-verified against ATMOSPHERICS `2.6.8` (`version: 54`), silencing the first-join `"Press B"` hint (`firstWorldHintShown: true`) and preventing dummy `sodium-options.json` writes (`sodiumFogOcclusionAutoDisabled: true`, `sodiumCloudDistanceAutoSet: true`).
     - Global `airHazeEnabled: false` by default for low-end FPS headroom (toggleable in-game in one click).
     - Hand-mapped **all 261 biomes**: `67` Vanilla + `99` Terralith (including all 14 `terralith:cave/*` biomes) + `26` Tectonic + `8` Incendium Nether + `3` Nullscape End + `4` Aether + **`54` Oh The Biomes We've Gone (`biomeswevegone:*`)** pre-configured so the moment Agent 4 adds BWG, every BWG biome already has bespoke fog/sky/haze transitions!
2. **Added `Wakes Reforged` (`1.4.1`, CurseForge `1223529`, `side = "both"` — User-Approved One-Off Exception):**
   - Bytecode audit confirmed `wakes-1.20.1-Forge-1.4.1.jar` registers `SimpleChannel("wakes:main")` with `PROTOCOL_VERSION::equals` on both client & server (no `ACCEPTVANILLA`), so it must be `side = "both"` to allow dedicated co-op server joins. Client rendering is safely guarded behind `DistExecutor.safeRunWhenOn(Dist.CLIENT, ...)`, has built-in Oculus/Iris shader water-height hooks, and low-end clients can disable rendering via `Wakes` config (`disableMod = true`).
3. **Added `[ETF]` + `[EMF]` + `Fresh Animations` (`side = "client"` — Epic Fight 20.15.2 Safe):**
   - `pack/mods/entity-texture-features-fabric.pw.toml` (`entity_texture_features-7.2.7-1.20.1-forge.jar`, `side = "client"`).
   - `pack/mods/entity-model-features.pw.toml` (`entity_model_features-3.3.12-1.20.1-forge.jar`, `side = "client"`).
   - `pack/resourcepacks/fresh-animations.pw.toml` (`FreshAnimations_v1.11.2_1.20.zip`, CurseForge `453763`, `side = "client"`). Verified **0 player model/animation files** inside the ZIP (vanilla mobs only — zero conflict with Epic Fight `20.15.2`).
4. **Added `Visuality: Reforged`, `Explosive Enhancement: Reforged` (Client Build), and `Blur (Forge)` (`side = "client"`):**
   - `pack/mods/visuality-reforged.pw.toml` (`visuality-forge-2.2.0.jar`, `side = "client"`): verified dedicated-server skip (`Dist.CLIENT` guard) and zero network channel.
   - `pack/mods/explosive-enhancement-reforged.pw.toml` (`explosiveenhancement-forge-1.20.1-1.1.0-client.jar`, pinned `file-id = 5959611`, `side = "client"`): **IMPORTANT — do NOT auto-bump to `1.2.0`** unless changing to `side = "both"`, because `1.2.0` added a server-enforced `ExplosiveNetwork` channel while `1.1.0-client` is 100% pure client-side!
   - `pack/mods/blur-forge.pw.toml` (`blur-forge-3.1.1.jar`, `side = "client"`): bundles `satin-forge-1.20.1+1.15.0-SNAPSHOT.jar` via Jar-in-Jar (`0` external deps) and declares `displayTest = "IGNORE_SERVER_VERSION"`. Shipped `pack/config/blur-client.toml` (`radius = 7`, `fadeTimeMillis = 180`) with `blurExclusions` covering Chat, Oculus `net.irisshaders.iris.gui.screen.ShaderPackScreen`, and **`com.beash.atmospherics.screen.`** so live-preview fog/sky/shader editing is never blurred!

---

## 2. Keybind Handoff for Agent 4 (`pack/config/defaultoptions/keybindings.txt`)

- **Wave 5 (`ATMOSPHERICS`):**
  - Exact JAR-verified keybind translation key: **`key_key.atmospherics.open`** (category: `key.categories.misc`, default **`B`** — **CONFLICTS with `Sophisticated Backpacks` `B`!**).
  - **Action for Agent 4:** Add `key_key.atmospherics.open:key.keyboard.unknown` (or an unused key such as `key.keyboard.p` if you want a live shortcut) to `pack/config/defaultoptions/keybindings.txt` so `B` stays cleanly owned by Sophisticated Backpacks.
  - All other 6 Wave 5 visual mods (`Wakes Reforged`, `ETF`, `EMF`, `Visuality: Reforged`, `Explosive Enhancement`, `Blur (Forge)`) were JAR-audited and register **0 keybinds**.
- **Wave 4 (Carryover Reminder):**
  - `Improved Inventory Tabs`: `key_inventorytabs.key.next_tab` (default `key.keyboard.tab`, `KeyConflictContext.GUI`).
  - `Undertale Death Screen`: **0 keybinds**.

---

## 3. Worldgen Overhaul Handoff for Agent 4 (`feat/mod-integration`)

Per user approval, please implement the following `side = "both"` terrain & biome overhaul on `feat/mod-integration` (requires generating a **new world** to preview):

### 3.1 Ship Tuned `pack/config/tectonic.json` (Verified Against `tectonic-3.0.17` `ConfigState` Codec)
Default Tectonic 3.0.17 uses `continents_scale: 0.13`, `erosion_scale: 0.25`, `temperature/vegetation_scale: 0.25`, `flat_terrain_skew: +0.1`, `vertical_scale: 1.125`, and `elevation_boost: 0.0` — causing 1,000–2,000 block flat stretches near spawn. Ship the tuned `pack/config/tectonic.json` below to bring dramatic height variety & faster biome transitions while still preserving occasional flat valleys/meadows for base-building:

```json
{
  "minor_version": 1,
  "general": {
    "mod_enabled": true,
    "snow_start_offset": 128
  },
  "global_terrain": {
    "vertical_scale": 1.35,
    "elevation_boost": 0.35,
    "min_y": -64,
    "max_y": 320,
    "lava_tunnels": true,
    "ultrasmooth": false
  },
  "continents": {
    "ocean_offset": -0.8,
    "continents_scale": 0.35,
    "erosion_scale": 0.55,
    "ridge_scale": 0.5,
    "underground_rivers": true,
    "river_lanterns": true,
    "flat_terrain_skew": -0.2,
    "rolling_hills": true,
    "jungle_pillars": true
  },
  "biomes": {
    "temperature_scale": 0.55,
    "temperature_multiplier": 1.0,
    "temperature_offset": 0.0,
    "vegetation_scale": 0.55,
    "vegetation_multiplier": 1.0,
    "vegetation_offset": 0.0
  }
}
```

### 3.2 Add **Oh The Biomes We've Gone (BWG)** + **Geophilic** + **Terraphilic** (`side = "both"`)
All verified on CurseForge for `1.20.1 Forge` (Zero Create compliant; `geckolib` is already installed):
- **Oh The Biomes We've Gone** (`--addon-id 1070751`, `Oh-The-Biomes-Weve-Gone-Forge-1.8.2.jar`) — mandatory deps verified from `META-INF/mods.toml`:
  - **TerraBlender (Forge)** (`--addon-id 563928`, `>= 3.0.1.7`)
  - **CorgiLib** (`--addon-id 693313`, `>= 4.0.3.2`)
  - **Oh The Trees You'll Grow** (`--addon-id 962544`, `>= 1.7.3`)
  - *(Already installed: `geckolib >= 4.4`)*
- **Geophilic – Vanilla Biome Overhauls** (`--addon-id 711216`, `Geophilic v3.7.mod.jar`) — enriches vanilla forests/plains/beaches with fallen logs, boulders, moss, and wildflowers.
- **Terraphilic** (`--addon-id 1098706`, `Terraphilic v1.1.0.jar`) — Geophilic × Terralith compatibility bridge.
- **Agent 4 Integration Checklist:**
  1. Verify `Serene Seasons` biome tags in `pack/kubejs/server_scripts/05_compat_wave2_additions.js` (BWG already ships `tropical_biomes` / `infertile_biomes` tags — verify no broken seasonal colors).
  2. Note for Agent 5 if BWG adds modded glass blocks (so we can append `biomeswevegone` to `pack/config/weatherglass.properties` if Weather Glass detects it!).
  3. All **54 `biomeswevegone:*` biomes** are **already pre-mapped** in Agent 5's `pack/config/ambientfog/biome_fog.json`, and `synota_core`'s `BiomeTierResolver` dynamically classifies them by keywords!

---

## 4. Preserved Stability Hotfixes & Wave 4 Summary (All Intact)

- **All 4 Remaining Stability Hotfixes + New Embeddium Cloud Bridge Verified Intact:**
  - `pack/config/badoptimizations.txt`: `enable_entity_flag_caching: false`, `enable_sky_angle_caching_in_worldrenderer: false`, `enable_sky_color_caching: false`.
  - `pack/config/DistantHorizons.toml`: `_version = 5`, `rendererMode = "DISABLED"`, `generatorPlan = "DISABLED"`.
  - `pack/config/embeddium-options.json`: `use_advanced_staging_buffers: false`, `use_fog_occlusion: true`.
  - `pack/config/embeddium-mixins.properties`: `mixin.features.render.world.clouds=false` (enables ATMOSPHERICS Story Mode Clouds on first launch).
  - `pack/config/fml.toml`: `earlyWindowControl = false`.
- **Wave 4 Deliverables Intact:** `lightmanscurrency-client.txt` (`[wallet_hud] enabled=false`), all **23/23** `synota:` 16×16 item textures & `en_us.json` names, `weatherglass.properties` (14 glass mods pre-enabled), `entityculling.json` (all Phase 1–4 bosses + 5 Mekanism multiblock tile entities), `terralith/functions/toast.mcfunction`, `Undertale Death Screen`, and `Improved Inventory Tabs`.

---

## 5. Post-Merge Verification Checklist for Main / Integrator (`main`)

1. Run `./scripts/sync.sh` + `python3 scripts/audit_jars.py` and confirm `wakes-1.20.1-Forge-1.4.1.jar`, `atmospherics-2.6.8.1-mc-1.20.1.jar`, `entity_texture_features-7.2.7-1.20.1-forge.jar`, `entity_model_features-3.3.12-1.20.1-forge.jar`, `visuality-forge-2.2.0.jar`, `explosiveenhancement-forge-1.20.1-1.1.0-client.jar`, and `blur-forge-3.1.1.jar` resolve with `0` missing dependencies (`satin` is Jar-in-Jar inside `blur-forge`).
2. **ATMOSPHERICS + Embeddium + Serene Seasons Check:** Join a world with shaders OFF and verify Story Mode Clouds render cleanly on first launch, no `"Press B"` hint pops up, and fog/sky transitions smoothly across Vanilla, Terralith, Tectonic, BWG, Aether, Incendium, and Nullscape biomes. Open the ATMOSPHERICS menu and verify Blur does **not** blur the live background preview.
3. **Fresh Animations + Epic Fight Check:** Enable `Fresh Animations` in Options → Resource Packs; verify vanilla mobs animate expressively while Epic Fight 20.15.2 player combat animations remain 100% unaffected.
4. **Wakes + Particular + Explosive Enhancement Check:** Boat/swim in water to confirm Wakes + Particular harmonize cleanly (and test with Oculus shaders ON/OFF), and trigger a TNT/Creeper explosion to verify client-only Explosive Enhancement `1.1.0` renders cleanly.
