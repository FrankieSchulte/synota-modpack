# Handoff From Agent 5 (NeoForge 1.21.1 Visual Overhaul & Performance — `nf21/visuals-and-perf`)

> **Target Platform:** Minecraft `1.21.1` · **NeoForge `21.1.268`** *(hard floor `>= 21.1.262` for Agent 5 mods; `21.1.268` pinned on `neoforge-1.21.1` @ `9e1fde3`)* · **Java 21 (Generational ZGC)**
> **Prepared For:** **Agent 1 (`synota_core`)**, **Agent 4 (`nf21/mod-integration`)**, and **Main / Integrator (`neoforge-1.21.1`)**
> **Boundary Compliance:** Strictly touched Agent 5 visual/audio/perf `.pw.toml` files, shaderpacks, resourcepacks, rendering/perf configs, and `docs/PERFORMANCE_GUIDE.md`. Did **not** touch `pack/pack.toml`, `pack/index.toml`, gameplay mods, `companion-mod/**`, `oracle-mod/**`, `kubejs/server_scripts/**`, `ftbquests/**`, or `puffish_skills/**`. Did **not** run `./scripts/sync.sh`.

---

## 1. Exact Verified Rendering, Shader & Voxy Version Matrix

All versions below were **JAR-audited directly** (`META-INF/neoforge.mods.toml`, `fabric.mod.json`, and class bytecode) to verify exact cross-mod dependency ranges with zero mismatch crashes:

| Mod / Pack | Exact Version & Filename | Source / IDs | Side | Exact Verified Requirements / Notes |
| :--- | :--- | :--- | :---: | :--- |
| **Sodium** | `0.8.13+mc1.21.1` (`sodium-neoforge-0.8.13+mc1.21.1.jar`) | CF `394468` / fid `8756580` | `client` | Satisfies Roxy (`[0.8.12,)`), Iris 1.8.14 (`Sodium 0.8`), Sodium Extra `0.9.5` (exact `[0.8.13+mc1.21.1]`), Reese's `2.2.6` (exact `[0.8.13+mc1.21.1]`), and MoreCulling `1.0.11` (`>= 0.8.0`). |
| **Iris Shaders** | `1.8.14-beta.1+mc1.21.1` (`iris-neoforge-1.8.14-beta.1+mc1.21.1.jar`) | CF `455508` / fid `8242804` | `client` | Native Sodium 0.8 + Voxy shader pipeline. Registers its own Sodium tab via `"sodium:config_api_user"`. |
| **Sodium Extra** | `0.9.5+mc1.21.1` (`sodium-extra-neoforge-0.9.5+mc1.21.1.jar`) | CF `447673` / fid `9324102` | `client` | **Hard-pins `sodium = [0.8.13+mc1.21.1]`** — keep locked with Sodium `0.8.13`! |
| **Reese's Sodium Options** | `2.2.6+mc1.21.1` (`reeses-sodium-options-neoforge-2.2.6-mc1.21.1.jar`) | CF `511319` / fid `9739754` | `client` | **Hard-pins `sodium = [0.8.13+mc1.21.1]`**; incompatible with old `sodiumoptionsapi` (removed). |
| **Roxy** *(Voxy NeoForge Bridge)* | `0.4.2.1` (`roxy-1.21.1-NeoForge-0.4.2.1.jar`) | CF `1626949` / fid `9739751` (MR `Ap78bKTp`) | `client` | Requires `neoforge >= 21.1.224`, `sodium >= 0.8.12`, `forgified_fabric_api`, and exact `voxy-0.2.16-beta+1.21.11.jar`. Translates unmodified Fabric Voxy JAR + Iris Voxy pipeline at runtime. |
| **Voxy** *(Fabric JAR loaded by Roxy)* | `0.2.16-beta` (`voxy-0.2.16-beta+1.21.11.jar`) | MR `fxxUqruK` / ver `H3w2nVdU` | `client` | **ONLY version verified by Roxy `0.4.2.1`!** Do NOT auto-bump to `0.2.17+` until Roxy explicitly certifies it. Requires OpenGL 4.5+/4.6 (`GL45C`, `GL_ARB_sparse_buffer`, `GL_KHR_shader_subgroup`; auto-uses `GL_NV_mesh_shader` on RTX 3090). |
| **Forgified Fabric API** | `0.116.15+2.3.6+1.21.1` (`forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar`) | CF `889079` / fid `9195559` | `both` | Required by Roxy client-side; flagged `both` so any server/gameplay mod using FFAPI also works seamlessly. |
| **Bliss Shaders (Voxy Dev)** | `Unstable @ 5609760a` (`Bliss-Shader-Unstable-5609760a.zip`) | GitHub immutable archive `X0nk/Bliss-Shader@5609760a...` | `client` | Ships full `shaders/dimensions/voxy.json`, `voxy_opaque.glsl`, `voxy_translucent.glsl`, plus Overworld, Nether, End, and `world0_with_aether_flag/voxy.json`. Pre-tuned in `pack/shaderpacks/Bliss-Shader-Unstable-5609760a.zip.txt`. |
| **Solas Shader** *(Mid Voxy Fallback)* | `V3.9` (`Solas-Shader-V3.9.zip`) | CF `678384` / fid `9404497` | `client` | Lightweight shader with native Voxy support — ideal for **Medium** preset! |
| **MakeUp - Ultra Fast** *(Low Fallback)* | `9.6b` (`MakeUp-UltraFast-9.6b.zip`) | CF `431203` / fid `9878238` | `client` | Ultra-fast fallback shader for friends running with Voxy disabled or on weaker GPUs (note: lacks native Voxy passes). |

---

## 2. Exact Config Paths, Keys & Live APIs for Agent 1 (`synota_core` Auto-Tuner & Video Settings Tab)

### 2.1 Replacing `EmbeddiumSynotaTab` → `SodiumSynotaTab` (Sodium `0.8.13` Official Config API)
Sodium `0.8.x` replaces Embeddium's `OptionGUIConstructionEvent` with a clean built-in Config API (verified inside `sodium-neoforge-0.8.13+mc1.21.1.jar` and `IrisConfig.class`):
1. **Register in `META-INF/neoforge.mods.toml`:**
   ```toml
   [modproperties.synota_core]
   "sodium:config_api_user" = "com.synota.core.client.SodiumSynotaTab"
   ```
2. **Implement `net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint`:**
   - Entrypoint method: `void registerConfigLate(ConfigBuilder builder)`
   - Builder hierarchy (verified in `net/caffeinemc/mods/sodium/api/config/structure/`):
     - `ConfigBuilder` → `ModOptionsBuilder` (`createModOptions(...)`) → `OptionPageBuilder` (`createOptionPage()`) → `OptionGroupBuilder` (`createOptionGroup()`)
     - Option builders: `EnumOptionBuilder` (ideal for `LOW` / `MEDIUM` / `HIGH` preset cycling!), `BooleanOptionBuilder`, `IntegerOptionBuilder`, `ExternalButtonOptionBuilder`, `ColorThemeBuilder`
     - Storage hook: `net.caffeinemc.mods.sodium.api.config.StorageEventHandler`
   - Keep `GraphicsPresetScreenButton.java` as a safe fallback on vanilla `VideoSettingsScreen` (migrated to NeoForge `ScreenEvent.Init.Post`).

### 2.2 `HardwareGraphicsPresetManager.java` — Exact Config File & Live-Reload Mapping (1.20.1 → 1.21.1)

| Old 1.20.1 Forge Target | New 1.21.1 NeoForge Target | Exact File Path & Keys | Live In-Memory Reload API (Verified in JAR Bytecode) |
| :--- | :--- | :--- | :--- |
| `config/oculus.properties` | **`config/iris.properties`** | `shaderPack=<filename>`<br>`enableShaders=true\|false`<br>`maxShadowRenderDistance=8\|10`<br>`colorSpace=SRGB` | `net.irisshaders.iris.Iris.getIrisConfig()` → `setShaderPackName(String)`, `setShadersEnabled(boolean)`, `setMaxShadowRenderDistance(int)`, `save()`, then `Iris.reload()` (defer via `mc.execute(...)` when user-triggered from Video Settings). |
| `config/DistantHorizons.toml` | **`config/voxy-config.json`** | `enabled` (`boolean`)<br>`enableRendering` (`boolean`)<br>`ingestEnabled` (`boolean`)<br>`sectionRenderDistance` (`float`, e.g. `16.0` / `24.0` / `32.0`)<br>`serviceThreads` (`int`, e.g. `2` / `3` / `4`)<br>`subDivisionSize` (`float`, e.g. `96.0` / `64.0` / `64.0`)<br>`useEnvironmentalFog` (`boolean`, `true` when shaders OFF, `false` when shaders ON)<br>`dontUseSodiumBuilderThreads` (`boolean`, `false`)<br>`ssaoMode` (`string`: `"auto"`, `"basic"`, `"better"`, `"best"`) | Singleton: `me.cortex.voxy.client.config.VoxyConfig.CONFIG`<br>Availability guard: **`me.cortex.voxy.commonImpl.VoxyCommon.isAvailable()`** *(CRITICAL: always check before mutating or saving Voxy config so macOS/pre-GL 4.5 clients never throw!)*<br>Live update methods (from `VoxyConfigMenu.class`):<br>• `VoxyConfig.CONFIG.setSSAOMode(SSAO.SSAOMode)` + `.save()`<br>• `((IGetVoxyRenderSystem) mc.levelRenderer).voxy$getRenderSystem().setRenderDistance(float)`<br>• `((IGetVoxyRenderSystem) mc.levelRenderer).voxy$createRenderer()` / `voxy$shutdownRenderer()`<br>• `VoxyCommon.getInstance().updateDedicatedThreads(...)` |
| `config/embeddium-options.json` | **`config/sodium-options.json`** | `"advanced": { "use_advanced_staging_buffers": true\|false }` *(always force `false` on macOS!)*<br>`"performance": { "use_fog_occlusion": true, "use_block_face_culling": true, "use_entity_culling": true, "animate_only_visible_textures": true, "always_defer_chunk_updates_v2": true }` | Writes directly to `config/sodium-options.json`; keep `config/sodium-mixins.properties` (`mixin.features.render.world.clouds=false`) untouched! |
| `config/particular-common.toml` | **`config/particular-common.toml`** *(unchanged schema!)* | `fireflies`, `fallingLeaves`, `rainRipples`, `cascadeMist`, `footstepDust` (`true` / `false`) | Same TOML replace helper as 1.20.1. |

### 2.3 Recommended `HardwareGraphicsPresetManager.Preset` Values for 1.21.1
- **`LOW`:** `enableShaders = false`, `shaderPack = "MakeUp-UltraFast-9.6b.zip"`, `maxShadowRenderDistance = 8`, Voxy `sectionRenderDistance = 16.0f`, `subDivisionSize = 96.0f`, `serviceThreads = 2`, `useEnvironmentalFog = true`, `ssaoMode = "basic"`, `sodiumStagingBuffers = false`, `particularExtraEffects = false`.
- **`MEDIUM`:** `enableShaders = true`, `shaderPack = "Solas-Shader-V3.9.zip"`, `maxShadowRenderDistance = 8`, Voxy `sectionRenderDistance = 24.0f`, `subDivisionSize = 64.0f`, `serviceThreads = 3`, `useEnvironmentalFog = false`, `ssaoMode = "auto"`, `sodiumStagingBuffers = !isMacOs()`, `particularExtraEffects = true`.
- **`HIGH`:** `enableShaders = true`, `shaderPack = "Bliss-Shader-Unstable-5609760a.zip"`, `maxShadowRenderDistance = 10`, Voxy `sectionRenderDistance = 32.0f`, `subDivisionSize = 64.0f`, `serviceThreads = 4`, `useEnvironmentalFog = false`, `ssaoMode = "auto"`, `sodiumStagingBuffers = !isMacOs()`, `particularExtraEffects = true`.
- **OpenGL 4.5+ / macOS Detection Tip for Agent 1:** Check `GL11.glGetString(GL11.GL_VERSION)` or `VoxyCommon.isAvailable()`. If Voxy is unavailable (e.g., macOS OpenGL 4.1 without Zink), gracefully skip Voxy live/file mutations and display `"Shaders OFF · Vanilla 10 chunks"` (or `"Solas / MakeUp"`) in the toast subtitle instead of Voxy distance.
- **Note on `DistantHorizonsBiomeColorHandler.java` & `OrbitalRailgunOculusCompat.java`:** DH is removed, so `DistantHorizonsBiomeColorHandler` can be dropped on 1.21.1. Check if `AtmosphericsShaderCompatHandler.java` is still needed under `atmospherics-2.6.5-mc-1.21.1.jar` + Iris `1.8.14` — **recommended to keep it ported** to NeoForge `ClientTickEvent.Post` so Atmospherics' sky/star/comet/haze passes always pause cleanly when Bliss or Solas is active!

---

## 3. Complete Visual, Shader & Performance Audit Notes (Conflicts & Watchpoints)

1. **Roxy Declared Incompatibilities (`roxy-1.21.1-NeoForge-0.4.2.1.jar`):**
   - Incompatible with `acedium-sodiumized`, `gputape` (GPUBooster), and `vivecraft`. None are in our pack.
   - `Roxy` also ships optional configs `config/roxy-compat.json` and `config/roxy-fog.json` (defaults work cleanly out of the box with Bliss + Iris).
2. **Bliss Shaders Unstable (`5609760a`) Key Changes vs `v2.1.2`:**
   - `WATER_ON_CAMERA_EFFECT=false` was renamed to integer **`WATER_ON_CAMERA_EFFECT_AMOUNT=0`** in `settings.glsl`.
   - `DH_AMBIENT_OCCLUSION=false` disables the shared LOD ambient-occlusion darkening pass (eliminating dark distant Voxy trees), while `DH_OVERDRAW_PREVENTION=true`, `OVERDRAW_MAX_DISTANCE=0`, `BorderFog=false`, and `VOXY_SCREENSPACE_REFLECTIONS=true` provide seamless Voxy terrain + water reflections.
   - Ships native `shaders/world0_with_aether_flag/voxy.json` for Aether Voxy compatibility! If The Aether custom skybox ever double-draws with Bliss/Solas, players can flip `"Disables Aether custom skybox" = true` in `config/aether-client.toml`.
   - **Packaging Note for `export_prism.py` / `sync_curseforge.py`:** `pack/shaderpacks/bliss-shader.pw.toml` uses an immutable GitHub commit archive URL (`mode` omitted → `download.url` + `sha1`, filename `Bliss-Shader-Unstable-5609760a.zip`). Verified `build_updater_manifest.py` reads `download.url` directly, and Iris 1.8 natively unwraps single-top-folder GitHub archive ZIPs (`Bliss-Shader-5609760a.../shaders/`). *(Note: CurseForge `export_curseforge.sh` bundles non-CF URL files into `overrides/shaderpacks/` via packwiz — confirm during Integrator export!)*
3. **ATMOSPHERICS `2.6.5` (`mc-1.21.1`) vs `2.6.8.1` (`mc-1.20.1`):**
   - Latest NeoForge 1.21.1 build is `2.6.5` (`source_biome_fog.json` schema `version: 43`). Our `pack/config/ambientfog/biome_fog.json` (`261` biomes) uses forward-compatible Gson parsing (unknown fields ignored), AND `pack/config/sodium-mixins.properties` sets `mixin.features.render.world.clouds=false` so Story Mode Clouds render cleanly on first launch when shaders are OFF.
   - Spot-check `pack/config/ambientfog/biome_fog.json` on first 1.21.1 launch to confirm `FogConfigManager` loads all 261 biomes cleanly without resetting to `version: 43`.
4. **C2ME + ScalableLux + Lithium + ModernFix + AllTheLeaks + Noisiumed:**
   - **Removed `noisiumed.pw.toml`:** C2ME `0.4.0` already bundles `c2me-neoforge-opts-dfc` + `c2me-neoforge-opts-worldgen-general/vanilla` (multi-threaded density function & worldgen optimizations). Removing Noisiumed avoids `NoiseChunk` mixin conflicts.
   - **C2ME + ScalableLux:** C2ME automatically detects `ScalableLux` and yields its lighting module to ScalableLux's Starlight-derived engine.
   - **AllTheLeaks + ModernFix:** Preserved `"ingredientDedupe": false` in `pack/config/alltheleaks.json` so ModernFix handles ingredient deduplication cleanly.
   - **C2ME Discouraged Mods:** C2ME flags `dynview` and `betterchunkloading` as discouraged (neither is in our pack).
5. **BadOptimizations `3.0.1` Safety Guards (Preserved):**
   - All 4 critical disables remain pinned `false` in `pack/config/badoptimizations.txt`: `enable_lightmap_caching: false` (Iris + Bliss + Voxy framebuffer/lightmap stability), `enable_sky_color_caching: false` (Epic Fight + ATMOSPHERICS + Iris), `enable_sky_angle_caching_in_worldrenderer: false` (Citadel / custom sky renderers), and `enable_entity_flag_caching: false` (Lithium + Epic Fight null-hand safety).
6. **Client vs. Server Side Audit (Verified From NeoForge 1.21.1 JARs):**
   - **40 pure `side = "client"` files** (including `explosiveenhancement-neoforge-1.21.1-1.2.0.jar` [verified `PayloadRegistrar.optional()`!], `diorama-0.12.0` [verified `optional = true`], `lambdynamiclights-4.8.11` [runtime JiJ], `blur-neoforge-6.3.1` [MidnightLib JiJ], `roxy`, `voxy`, `sodium`, `iris`, `sodium-extra`, `reeses-sodium-options`, `moreculling`, `visuality`, `particular`, `coolrain`, `weatherglass`, `etf`, `emf`, `ambientsounds`, `sound-physics-remastered`, `presence-footsteps-neoforge`, `chat-heads`, `legendary-tooltips`, `iceberg`, `prism-lib`, `cinematic-zoom`, `absolute-afk-cinema`, `improved-inventory-tabs`, `undertale-death-screen`, `immediatelyfast`, `entityculling`, `badoptimizations`, `dynamic-fps`, `model-gap-fix`, plus all 3 shaders & 3 resourcepacks).
   - **1 visual `side = "both"` exception:** `celestia-sky` (`celestia-neoforge-1.21.1-1.2.4.jar`) registers a non-optional `CelestiaForgeNetwork` payload (`playToClient` + `playToServer`) to sync shooting stars across multiplayer — kept `side = "both"` so clients never fail server handshake.
   - **`chunky-pregenerator-forge`:** Changed `server` → `both` so clients can also run Chunky in singleplayer for Voxy world-imports.
   - **`forgified-fabric-api`:** Flagged `side = "both"` (required by Roxy client-side; server-safe if any gameplay mod also uses FFAPI).
7. **EntityCulling & Weather Glass Expansion (Oritech, Modern Industrialization, Productive Metalworks):**
   - Added **33 verified multiblock controller BlockEntity IDs** directly from the 1.21.1 JARs (`productivemetalworks:foundry_*` [4], `oritech:*_entity` [13], `modern_industrialization:*` [16]) to `pack/config/entityculling.json`.
   - Added `modern_industrialization,oritech,productivemetalworks` to `glass_mods_auto` in `pack/config/weatherglass.properties` (`23` mods pre-enabled, `glass_mods_off=` empty).
   - Removed skipped `mario64_dimension:*` entries from `pack/config/servercore/config.yml`.
8. **Epic Fight, Malum/Lodestone & Shared Lib Watchpoints (For Agent 4 & Integrator):**
   - **Shared libraries NOT touched by Agent 5 (owned by Agent 4):** `creativecore` (needed by `ambientsounds` `6.3.11` — needs `CreativeCore_NEOFORGE_v2.13.57_mc1.21.1.jar`), `cloth-config` (needed by `moreculling` `1.0.11` & `improved-inventory-tabs` `1.5.0` — needs `cloth-config-15.0.140-neoforge.jar`), and `placebo` (needed by `fastsuite`/`fastworkbench`/`fastfurnace` — needs NeoForge 1.21.1 Placebo!).
   - **Epic Fight + Fresh Animations:** `FreshAnimations_v1.11.2_1.20.zip` contains **0 player model files** (vanilla mobs only) — safe alongside Epic Fight on 1.21.1; keep `immediatelyfast.json` `experimental_screen_batching=false` and `badoptimizations.txt` `enable_entity_flag_caching: false`.
   - **Malum / Lodestone + Iris + Voxy:** Test Lodestone translucent particles/totems under Iris `1.8.14` + Bliss Unstable during the first 1.21.1 boot test (if Lodestone particles clip behind Voxy depth, toggle `PARTICLE_RENDERING_FIX` or check Iris translucent sorting).
   - **Keybinds:** `key_key.atmospherics.open` (default `B`) and Iris (`F8`/`F9`/`F10`) should stay mapped in Agent 4's `pack/config/defaultoptions/keybindings.txt`; `Blur+`, `MoreCulling`, `LambDynamicLights`, `Roxy`, and `Voxy` introduce no conflicting gameplay hotkeys.
   - **Main / Integrator Checklist:** Set `pack/pack.toml` to `minecraft = "1.21.1"` and `neoforge = "21.1.268"`, run `packwiz refresh` after merging all `nf21/*` branches, and run `audit_jars.py` + `export_prism.py --verify-urls`.

---

## 4. Wave 4 Update — World Audit Polish, Approved Visual/HUD/Perf Mods & 4-Mod Particle Deduplication

### 4.1 World Audit Voxy/Fog Verification & Agent 4 Recommendations
- **Pre-Gen Runbook & CorgiLib/OTYG Guardrail (`docs/PERFORMANCE_GUIDE.md` §3):**
  - Updated with empirical 1.20.1→1.21.1 pre-gen radii for Tectonic `temperature_scale: 0.25` (**Overworld `5,000–6,000`**, **Nether `1,000–1,500`**, **End `1,500–2,000`**, **The Aether `1,000`**, **Eternal Starlight `1,000`**), a mandatory **`r = 500` pre-flight `.mca`/`.mcc` bloat check** for `CorgiLib 5.0.0.10 + OTYG 5.3.6` (`scheduled_random_ticks_v2` duplication), confirmation that 1.20.1 Chunky+DH startup crashes do not apply to 1.21.1, and the **Pelican UDP `24454`** firewall/allocation note for Simple Voice Chat.
- **ATMOSPHERICS `biome_fog.json` Verification (`y640` / `vertical_scale: 1.5` / `overworld_region_size = 5`):**
  - Audited all 7 dominant OTBWG/Terralith biomes in `pack/config/ambientfog/biome_fog.json` — all 7 have clean, non-claustrophobic fog distances (`endDistance` `245–360` blocks, well beyond `10`-chunk vanilla render distance) and clean sky/haze palettes:
    - `biomeswevegone:coconino_meadow` (`start: 24`, `end: 355`, `#7FD5FF`)
    - `biomeswevegone:allium_shrubland` (`start: 16`, `end: 340`, `#C2A6FF`)
    - `biomeswevegone:aspen_boreal` (`start: 22`, `end: 345`, `#82C1FF`)
    - `biomeswevegone:skyris_vale` (`start: 22`, `end: 360`, `#9CD6FF`)
    - `terralith:forested_highlands` (`start: 24`, `end: 355`, `#7FD5FF`)
    - `terralith:yellowstone` (`start: 5`, `end: 245`, geothermal mist `#9EDFD6`)
    - `terralith:alpine_highlands` (`start: 18`, `end: 345`, `#7FBFFF`)
  - `pack/config/voxy-config.json` (`sectionRenderDistance: 32.0` = 1,024-block radius, `useEnvironmentalFog: false`) and `pack/config/streamsreflowing-client.properties` (`partnerParticles=true`, `waterfallFoam=1`, `particlesOnVanillaWater=false`) already align cleanly with Tectonic `y640` + Particular cascades.
- **Recommendations for Agent 4 (`nf21/mod-integration`):**
  1. **Disable Visually Jarring OTBWG Outliers (`biomeswevegone:rainbow_beach`, `biomeswevegone:pumpkin_valley`):** **Strongly recommend setting weight `0` / disabling both** in OTBWG's biome config. Under TerraBlender `overworld_region_size = 5` and wide Voxy vistas, `rainbow_beach`'s neon multi-colored terracotta bands clash harshly with Tectonic `y640` coastal cliffs and Bliss atmospheric scattering, and `pumpkin_valley`'s saturated Halloween orange breaks visual cohesion across adjacent temperate regions.
  2. **`pack/config/streamsreflowing.properties` → `terrainAccuracyLevel=MEDIUM`:** **Recommend bumping from `LOW` → `MEDIUM`** for Tectonic `y640` / `vertical_scale: 1.5` banks. On steep 1.5× slopes, `LOW` can produce blocky step-cuts along riverbanks; because `LXC 133` pre-generates Overworld `r = 5,000–6,000` ahead of time with `C2ME` + `fastChunkLoading=true` + `adaptiveGridRead=true`, the one-time region-planning overhead of `MEDIUM` is fully amortized during pre-gen with zero live-gameplay TPS cost and noticeably smoother stream banks in Voxy vistas.

### 4.2 Wave 4 Approved Mods, Transitive Deps & Side Audit (All JAR-Verified)

| Action | Slug | Verified 1.21.1 JAR Filename | CF Project / File ID | Side | Audit Notes |
| :--- | :--- | :--- | :---: | :---: | :--- |
| **ADD** | `overflowing-bars` | `OverflowingBars-v21.1.1-1.21.1-NeoForge.jar` | `852662` / `5770623` | `client` | Reuses installed `puzzles-lib 21.1.66` (`>= 21.1.15`); `IGNORE_ALL_VERSION`, zero server payloads. |
| **ADD** | `equipment-compare` | `EquipmentCompare-1.21.1-neoforge-1.3.13.jar` | `502561` / `6375501` | `client` | Reuses `iceberg 1.3.2` (`>= 1.3.0`), optional `legendarytooltips` & `curios`. Shipped `config/equipmentcompare-client.toml` (`default_on = false`, `max_comparisons = 1`, `strict = true`) for clean Shift-toggle alongside Legendary Tooltips & Better Advanced Tooltips. |
| **ADD** | `loot-beams-refork` | `Loot Beams Refork-neoforge-1.21.1-3.4.7.jar` | `1150640` / `8358509` | `client` | Reuses `fzzy-config 0.7.7+fix1`; **requires `nirvana_lib >= 2.1.6` (`CLIENT`)**. Ships built-in `IrisCompatModule` + `SubtleEffectItemRarityDisabler` mixin. |
| **ADD (Dep)** | `nirvana-library` | `Nirvana Lib-neoforge-1.21.1-2.2.0.jar` | `1164411` / `7986004` | `client` | Mandatory client dep of `loot-beams-refork 3.4.7`; requires `fzzy_config >= 0.7.6` + `commonnetworking 1.0.18-1.21.1`. Zero payloads of its own. |
| **ADD (Dep)** | `common-network` | `common-networking-neoforge-1.0.18-1.21.1.jar` | `806044` / `6056553` | `client` | Mandatory dep of `nirvana-library 2.2.0`. Audited `NeoForgeNetworkHandler`: calls `PayloadRegistrar.optional()` and only registers caller-provided channels. |
| **ADD** | `mouse-tweaks` | `MouseTweaks-neoforge-mc1.21-2.26.1.jar` | `60089` / `5637846` | `client` | Zero deps, client-only mixins. |
| **ADD** | `more-overlays-updated` | `moreoverlays-1.24.2-mc1.21.1-neoforge.jar` | `391382` / `6981252` | `client` | Client-only `MixinDebugRenderer`, zero server payloads. **See §4.5 for `F7`/`F9` keybind rebind request!** |
| **ADD** | `naturalist-lag-fix` | `naturalistfix-1.0.1.jar` | `1741174` / `9282225` | `both` | Bytecode-verified against installed `naturalist-2.0.7-neoforge-1.21.1.jar`: reflects `LevelMixin.naturalist$mobParts` and `MobPart.getParent()` (exact match!) on `EntityLeaveLevelEvent` + `LevelTickEvent.Post` on **both** server & client levels; zero network payloads. |
| **SIDE→CLIENT** | `subtle-effects` | `SubtleEffects-neoforge-1.21.1-1.15.3.jar` | `1023913` / `9671909` | `client` | Bytecode-audited `ModPayloads`: all 20 S2C payloads use `NetworkApi.registerLenientS2C` → `PayloadRegistrar.optional()`. Safe client-only! |
| **SIDE→CLIENT** | `fzzy-config` | `fzzy_config-0.7.7+fix1+1.21+neoforge.jar` | `1005914` / `9326327` | `client` | Bytecode-audited `NetworkEvents` & `NetworkApiImpl`: both call `PayloadRegistrar.optional()`, and zero `side = "both"` mods depend on `fzzy_config`. |
| **REMOVE** | `visuality-reforged` | *(removed `pack/mods/visuality-reforged.pw.toml`)* | — | — | Removed per Wave 4 decision; cleanly superseded by deduplicated `Particular` + `Subtle Effects`. |

### 4.3 Loot Beams: Refork (`3.4.7`) — Native `#synota:tier_1..5` Support + Optional Agent 1 Hook
- **NATIVE TAG COLOR OVERRIDES CONFIRMED IN BYTECODE (`ConfigColorOverride.class` + `LightConfig$CustomColorSetting.class`)!**
  - Loot Beams Refork natively evaluates `ItemStack.getTags()` against `color_override_by_tag` (`ValidatedMap<ValidatedString, ValidatedColor>`), and `pack/config/lootbeams/light_config.toml` is already pre-tuned and shipped using Fzzy Config's exact `ValidatedMap` array-of-pairs + `{ r, g, b, a }` `ColorHolder` schema:
    - `#synota:tier_1` → `#55FF55` (`{ r = 85, g = 255, b = 85, a = 255 }`)
    - `#synota:tier_2` → `#55CCFF` (`{ r = 85, g = 204, b = 255, a = 255 }`)
    - `#synota:tier_3` → `#FF6B2B` (`{ r = 255, g = 107, b = 43, a = 255 }`)
    - `#synota:tier_4` → `#B855FF` (`{ r = 184, g = 85, b = 255, a = 255 }`)
    - `#synota:tier_5` → `#FFD700` (`{ r = 255, g = 215, b = 0, a = 255 }`)
  - `[lightEffectFilter]` sets `all_item = false`, `only_rare = true`, `only_equipment = true`, and `whitelist_by_tag = ["#synota:tier_1" .. "#synota:tier_5"]` (+ vanilla valuable items), disabling noisy beams on common blocks/junk while guaranteeing beams on all Synota progression-tiered items.
  - Bliss-friendly beam sizing (`beam_radius = 0.45`, `beam_height = 1.35`, `beam_alpha = 0.7`, `require_on_ground = true`) + `pack/config/lootbeams/loot_information_config.toml` (`render_name_tag_on_look = true`, `render_tooltips_on_crouch = true`).
- **Optional Client Hook for Agent 1 (`synota_core`) — Wave 4B Reference:**
  - Because native `color_override_by_tag` already handles all static `#synota:tier_1..5` items without mutating NBT, Agent 1 does **not** need custom Java code for basic tier coloring.
  - If Agent 1 ever wants dynamic tier-name labels (`"Tier 3"`, etc.) or runtime-computed items (e.g., via `LockedContentHandler.getDisplayTierForItem(ItemStack)`), Loot Beams Refork exposes a dedicated client event bus at **`me.clefal.lootbeams.LootBeamsConstants.EVENT_BUS`** (Nirvana relocated NeoForge bus):
    - `me.clefal.lootbeams.events.RegisterLBRarityEvent.Pre.register(ILBRarityApplier)` — returns custom `LBRarity.of(Component name, LBColor.of(argb), int absoluteOrdinal)` per `ItemEntity` / `ItemStack`.
    - `me.clefal.lootbeams.events.RegisterConfigConditionEvent.RegisterWhitelistEvent` — adds dynamic `Predicate<LBItemEntity>` whitelist conditions.
    - `me.clefal.lootbeams.events.EntityRenderDispatcherHookEvent.RenderLootBeamEvent` — cancellable pre-render hook (also carries `isShaderOn` set by `IrisCompatModule`).

### 4.4 4-Mod Particle Ownership & Deduplication Matrix (Strictly 1 Owner Per Effect)

Subtle Effects Particle Culling remains **ON** (`enableParticleCulling = true`, `cullParticlesInUnloadedChunks = true` in `pack/config/subtle_effects/general.toml`), and every overlapping visual effect has **strictly one owner**:

| Effect Category | Sole Owner | Exact Config Enforcement |
| :--- | :--- | :--- |
| **`caveDust`** | **Cave Dust Rethinking** (`3.4.0`) | `particular-common.toml`: `caveDust = false` |
| **`poppingBubbles` / `chestBubbles` / `barrelBubbles`** | **Make Bubbles Pop** (`0.4.0-beta.2`) | `particular-common.toml`: `poppingBubbles = false`, `chestBubbles = false`, `barrelBubbles = false` · `subtle_effects/general.toml`: `poppingBubbles = false` · `subtle_effects/blocks.toml`: `openingChestsSpawnsBubbles = false`, `openingBarrelsSpawnsBubbles = false` |
| **`fallingLeaves`** | **Particular Reforged** (`1.6.1`) | `particular-common.toml`: `fallingLeaves = true` · `subtle_effects/general.toml`: `leavesLandOnGround = false`, `leavesLandOnWater = false` |
| **`coldBreath`** | **Particular Reforged** (`1.6.1`) | `particular-common.toml`: `coldBreath = true` · `subtle_effects/entities.toml`: `[humanoids.frostyBreath] displayType = "OFF"` |
| **`waterSplash` / `lavaSplash` (`splashes`)** | **Particular Reforged** (`1.6.1`) | `particular-common.toml`: `waterSplash = true`, `lavaSplash = true` · `subtle_effects/entities.toml`: `[splashes] splashEffects = false` |
| **`waterfalls` (`cascades` / `cascadeMist`)** | **Particular Reforged** (`1.6.1`) *(+ Streams `partnerParticles=true`)* | `particular-common.toml`: `cascades = true`, `cascadeMist = true` · `subtle_effects/environment.toml`: `[waterfalls] waterfallsEnabled = false` |
| **`fireflies`** | **Particular Reforged** (`1.6.1`) | `particular-common.toml`: `fireflies = true` · `subtle_effects/environment.toml`: `[fireflies] firefliesEnabled = false` |
| **`spores` & `pollen`** | **Particular Reforged** (`1.6.1`) | `particular-common.toml`: `spores = true`, `pollen = true` · `subtle_effects/environment.toml`: `[biomes] mushroomSporeDensity = 0.0`, `pollenDensity = 0.0` |
| **`rainRipples` & `waterDripRipples`** | **Particular Reforged** (`1.6.1`) | `particular-common.toml`: `rainRipples = true`, `waterDripRipples = true` · `subtle_effects/blocks.toml`: `rainWaterRipples = false` · `subtle_effects/general.toml`: `dropLandInFluidRipples = false` |
| **`emissiveLavaDrips`** | **Particular Reforged** (`1.6.1`) | `particular-common.toml`: `emissiveLavaDrips = true` · `subtle_effects/general.toml`: `glowingLavaDrops = false` |
| **`footstepDust`** | **Particular Reforged** (`1.6.1`) | `particular-common.toml`: `footstepDust = true` · `subtle_effects/entities.toml`: `[dustClouds] playerRunning/mobRunning/playerFell/mobFell = false` |
| **`embers` / heat-source `sparks`** | **Subtle Effects** (`1.15.3`) | `particular-common.toml`: `embers = false` · `subtle_effects/blocks.toml`: `[sparks] campfireSparks = true`, `furnaceSparks = true` *(unified with torch/candle/fire/lantern sparks)* |
| **`cakeEatingParticles`** | **Subtle Effects** (`1.15.3`) | `particular-common.toml`: `cakeEatingParticles = false` · `subtle_effects/blocks.toml`: `cakeEatParticles = true`, `cakeEatSounds = true` |
| **Ground item rarity highlights** | **Loot Beams: Refork** (`3.4.7`) | `subtle_effects/items.toml`: `[itemRarity] particlesDisplayType = "OFF"` *(+ Loot Beams' `SubtleEffectItemRarityDisabler` mixin)* |

### 4.5 Keybind & Tooltip Notes (For Agent 4 `keybindings.txt`)
- **`More Overlays Updated` (`moreoverlays-1.24.2`):**
  - `key.moreoverlays.lightoverlay.desc` defaults to **`F7`**, which collides with **Corpse's `F7`** death-history screen! **Action for Agent 4:** Rebind `key_key.moreoverlays.lightoverlay.desc` off `F7` (e.g., to `key.keyboard.f12` or `key.keyboard.unknown`) in `pack/config/defaultoptions/keybindings.txt`.
  - Also review `key_key.moreoverlays.chunkbounds.desc` (defaults to `F9`, which can clash with Iris/debug keys — recommend rebinding or setting `key.keyboard.unknown` since vanilla `F3+G` already shows chunk borders).
- **`Equipment Compare` (`equipmentcompare-1.3.13`):**
  - Registers `equipmentcompare.key.showTooltips` (inventory-context only, default `Left Shift`). Pre-configured with `default_on = false` & `max_comparisons = 1` in `pack/config/equipmentcompare-client.toml` so holding Shift compares cleanly without overflowing `Legendary Tooltips` + `Better Advanced Tooltips`.
- **`Cave Dust Rethinking` (`cavedust 3.4.0`):** Registers `key.cavedust.toggle` and `key.cavedust.reload` (unbound by default; no conflict).

### 4.6 Performance Config Hygiene & Post-Wave-4A Follow-Ups
- **Cleaned Dropped 1.20.1 IDs:**
  - Stripped all 10 `terramity:*` and 9 `skarrier_mobs:*` entries from `pack/config/entityculling.json` (`entityWhitelist` + `tickCullingWhitelist`) and `pack/config/servercore/config.yml` (`excluded-entity-types`), and stripped `terramity` from `pack/config/weatherglass.properties` (`deeperdarker` was already clean).
- **Post-Wave-4A Checklist (Once Agent 4 Installs Wave 4A Gameplay Mods):**
  - **`Not Enough Trials`:** Append verified boss/miniboss entity IDs to `entityWhitelist` & `tickCullingWhitelist` in `pack/config/entityculling.json` and `excluded-entity-types` in `pack/config/servercore/config.yml`.
  - **`Powah!` / `Compact Machines` / `Functional Storage` / `FramedBlocks`:**
    - Append verified large multiblock / rendered-content BlockEntity IDs (e.g., `powah:reactor`, `powah:energizing_orb`, `compactmachines:machine`, `functionalstorage:*` drawer controllers/drawers if culling flickers item labels, `framedblocks:framed_tile`) to `blockEntityWhitelist` in `pack/config/entityculling.json`.
    - Append glass-bearing mod IDs (`powah`, `compactmachines`, `framedblocks` — and verify `functionalstorage` if glass blocks exist) to `glass_mods_auto` in `pack/config/weatherglass.properties` (keeping `glass_mods_off=` empty) to prevent first-join Weather Glass chat nags.
