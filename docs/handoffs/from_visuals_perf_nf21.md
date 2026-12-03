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
    - *(Completed in Wave 5 §5.5 below!)*

---

## 5. Wave 5 Update — 14 Client UI/Polish Mods, `InvMove` Blacklist, `Item Descriptions` Schema & Post-Wave-4A Perf Configs

### 5.1 Wave 5 Added Mods & JAR-Verified Transitive Dependencies (16 `.pw.toml` Entries)

Every JAR below was directly downloaded and bytecode-audited (`META-INF/neoforge.mods.toml`, `.mixins.json`, and network payload hooks):

| Slug | Display Name | Verified 1.21.1 JAR Filename | Source / IDs | Side | Compatibility & Audit Notes |
| :--- | :--- | :--- | :---: | :---: | :--- |
| `attack-through-grass` | Attack Through Grass | `atg-2.0.3+1.21.3.jar` | MR `OKM2WWl3` / `4I1fYbSs` | `client` | `v2.0.3` (`>= 2.0.2+`, `minecraft [1.20.5,)`). Uses client `GameRendererMixin` to raycast entities behind non-colliding blocks. **Watchpoint:** Test melee swing through tall grass while in **Epic Fight `21.17` Battle Mode** (Epic Fight's own combat raycast is independent, so standard mining/vanilla attack mode benefits directly without interfering with Battle Mode). |
| `yeetus-experimentus` | Yeetus Experimentus | `yeetusexperimentus-neoforge-87.0.0.jar` | CF `635427` / `5444189` | `client` | Client-only world-creation/open mixins (`CreateWorldScreenMixin`, `WorldOpenFlowsMixin`, `PrimaryLevelDataMixinNeo`). Zero server payloads. |
| `food-effect-tooltips` | Food Effect Tooltips | `foodeffecttooltips+neoforge-1.21.1-1.6.0.jar` | CF `776426` / `8328486` | `client` | Client `ItemStackMixin`. Natively blacklists `farmersdelight` (and Delight addons) so food effect lines never duplicate Farmer's Delight or AppleSkin/Legendary Tooltips. |
| `status-effect-bars-reforged` | Status Effect Bars Reforged | `statuseffectbars-1.21.1-NeoForge-1.0.2.jar` | CF `1284599` / `6707544` | `client` | Zero network payloads. Renders subtle duration bars inside vanilla top-right status effect boxes — completely separate HUD area from `Overflowing Bars` (bottom-center health/armor). |
| `item-highlighter` | Item Highlighter | `Highlighter-1.21-neoforge-1.1.11.jar` | CF `521590` / `5591015` | `client` | Reuses installed `iceberg 1.3.2` (`>= 1.2.0`). Client mixins only. |
| `chat-animation` | Chat Animation | `chatanimation-neoforge-1.3.5+mc1.21.jar` | CF `892086` / `9206398` | `client` | Client `ChatComponentMixin`/`ChatScreenMixin`/`GuiMessageLineMixin`. Zero server payloads; slides chat rows cleanly with `Chat Heads` icons intact. |
| `beautified-chat` | Beautified Chat `[Client]` | `beautifiedchatclient-1.21.1-4.0.jar` | CF `514797` / `9411898` | `client` | Reuses installed `collective 8.88` (`>= 8.74`). Client `ClientChatReceivedEvent` only. **See §5.2 for Verity & FTB Teams protection config.** |
| `suggestion-tweaker` | Suggestion Tweaker | `suggestion-tweaker-1.20.6-1.5.2-neoforge.jar` | CF `615242` / `5341789` | `client` | Reuses installed `cloth_config 15.0.140` (`>= 14.0.126`); `neoforge [20.5.0-beta,)`, `minecraft [1.20.5,)`. Audited mixins (`ChatInputSuggestorMixin`, `ClientCommandSourceMixin`, `CommandSourceMixin`) — pure Brigadier/EditBox filtering, zero 1.20.6→1.21.1 breaking calls. |
| `tiny-item-animations` | Tiny Item Animations | `tia-neoforge-1.21-1.2.1.jar` | MR `wMkevcSR` / `mSJPeo1D` | `client` | Zero deps, client-only container/slot mixins. |
| `smooth-scrolling-reforged` | Smooth Scrolling Reforged | `smoothscrolling-1.21.1-NeoForge-1.1.0.jar` | CF `1364975` / `9052663` | `client` | Reuses installed `baguettelib 2.0.7` (`>= 2.0.7`); **requires `yet_another_config_lib_v3 >= 3.8.1` (`CLIENT`)**. Client-only mixins. |
| `yet-another-config-lib` *(Dep)* | YetAnotherConfigLib | `yet_another_config_lib_v3-3.8.2+1.21.1-neoforge.jar` | CF `667299` / `7437845` | `client` | Mandatory client dep of `smooth-scrolling-reforged 1.1.0` (also unlocks YACL config UI for `Make Bubbles Pop` & `Item Descriptions`). Audited zero network payloads. |
| `minecraft-cursor` | Cursors Extended (`Minecraft Cursor`) | `minecraft-cursor-neoforge-3.11.3+1.21.1.jar` | CF `1184736` / `7963827` | `client` | `clientSideOnly = true`, bundles common API JiJ, built-in compat mixins for `ftblibrary` & `owo`. |
| `immersive-ui` | Immersive UI | `ImmersiveUI-NEOFORGE-0.3.3+1.21.1.jar` | CF `1021685` / `6886575` | `client` | **Requires `octolib >= 0.6.0.3`**. Client-only mixins (`AbstractContainerScreenMixin`, `ScreenMixin`, `InGameHudMixin`, `StorageScreenBaseMixin`); pairs cleanly with `Improved Inventory Tabs` & `Blur+` (non-overlapping render layers). |
| `octolib` *(Dep)* | OctoLib | `OctoLib-NEOFORGE-0.6.3.3-1.21.jar` | CF `916747` / `9809320` | **`both`** | Mandatory dep of `immersive-ui 0.3.3` (reuses `architectury 13.0.12 >= 13.0.2`). **Flagged `side = "both"`** because `OctolibNetwork` registers 4 S2C `CustomPacketPayload` channels via Architectury (`config_sync`, `chromatic_aberration`, `test_screen`, `no_just_no`); all mixins in `octolib-common.mixins.json` are strictly `"client"`, making server loading completely safe while preventing multiplayer handshake rejection. |
| `invmove` | InvMove | `InvMove-0.9.3+1.21.1-NeoForge.jar` | MR `REfW2AEX` / `C7ePwvWW` | `client` | Reuses installed `cloth_config 15.0.140` (`>= 15`). `IGNORE_ALL_VERSION`, client-only mixins. **See §5.3 for full JAR-verified blacklist.** |
| `item-descriptions` | Item Descriptions | `item_descriptions-2.8.0+1.21.1-neoforge.jar` | CF `1101501` / `8228839` | `client` | Bundles `kaleido-config 0.3.3` JiJ; client-only mixins & Jade plugins. **See §5.4 for exact Wave 5B lang-key schema & config.** |

### 5.2 `Beautified Chat` Verity & FTB Teams Protection (`pack/config/beautifiedchatclient.json`)
- Bytecode audit of `Collective 8.88` (`DuskConfigMod.class`) confirmed NeoForge 1.21.1 reads standard JSON at **`pack/config/beautifiedchatclient.json`**.
- Shipped **`pack/config/beautifiedchatclient.json`** with **`"overwriteServerChatStyle": false`** (explicitly pinned):
  - `BeautifulChatEvent.onClientChat` only reformats vanilla `<PlayerName> message` player chat (adding subtle `HH:mm` dark-gray timestamps and bright-green/aqua usernames).
  - **Verity (`OracleChatFormatter`)** sends `Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW).append(...)` as a non-`<player>` system/formatted component, and **FTB Teams** sends prefixed team chat — with `overwriteServerChatStyle: false`, **neither is ever touched, stripped, or recolored**.

### 5.3 `InvMove` Pre-Configured Typing/Search Screen Blacklist (`pack/config/invmove*`)
- Bytecode audit of `InvMoveConfig.readUnrecognizedConfig` confirmed `pack/config/invmove/unrecognized.json` resolves every key via `Class.forName(key, false, ...)` + `Screen.class.isAssignableFrom(cls)` — every class name in our blacklist was extracted directly from the installed 1.21.1 JARs:
  - **`pack/config/invmove.json`:** Global **`"textFieldDisables": true`** (automatically halts `WASD` whenever any `EditBox` / JEI search bar / Sophisticated Backpack or Storage search box is focused!), `sneak: "Maintain"`, `dismount: false`, `background.hideOnPause: "Show"`.
  - **`pack/config/invmove/vanilla.json`:** Disables movement in `anvil`, `book`, `advancements`, and `recipeBook` (`Chat` & `SignEdit` are hardcoded disabled inside `VanillaModule`), while keeping chests, inventory, crafting, furnace, smithing, and brewing smoothly movable.
  - **`pack/config/invmove/unrecognized.json` (97 JAR-verified `Screen` classes set to `false`):**
    - **JEI:** `mezz.jei.gui.recipes.RecipesGui` *(+ `textFieldDisables: true` protects JEI's `GuiTextFieldFilter` on all container screens)*.
    - **FTB Quests / FTB Teams / FTB Chunks:** `dev.ftb.mods.ftblibrary.ui.ScreenWrapper` *(wraps every FTB `BaseScreen`, including `QuestScreen` & `MultilineTextEditorScreen`)*.
    - **Refined Storage 2 (17 screens):** `GridScreen`, `CraftingGridScreen`, `PatternGridScreen`, `PortableGridScreen`, `AutocrafterScreen`, `AutocrafterManagerScreen`, `AutocraftingMonitorScreen`, `AutocraftingPreviewScreen`, `FullscreenTreePreviewScreen`, `AlternativesScreen`, `DetectorScreen`, `PriorityScreen`, `ResourceAmountScreen`, `RegulatorUpgradeScreen`, `SecurityCardScreen`, `FallbackSecurityCardScreen`, `SecurityManagerScreen`.
    - **Trading Post:** `fuzs.tradingpost.client.gui.screens.inventory.TradingPostScreen`.
    - **Waystones (8 screens):** `WaystoneSelectionScreen`, `SharestoneSelectionScreen`, `ManageWaystonesScreen`, `ManageWaystoneGroupsScreen`, `WaystoneEditScreen`, `WaystoneGroupEditScreen`, `PersonalWaystoneSettingsScreen`, `AdminSelectionScreen`.
    - **Compact Machines (2 screens):** `MachineRoomScreen`, `RoomUpgradeScreen`.
    - **Flux Networks (10 screens):** `GuiFluxAdminHome`, `GuiFluxDeviceHome`, `GuiTabConnections`, `GuiTabCreate`, `GuiTabDetailedSelection`, `GuiTabMembers`, `GuiTabSelection`, `GuiTabSettings`, `GuiTabStatistics`, `GuiTabWireless`.
    - **Lightman's Currency (20 screens):** `NetworkTerminalScreen`, `TeamManagerScreen`, `ATMCardScreen`, `NotificationScreen`, `ATMScreen`, `TraderScreen`, `TraderStorageScreen`, `TraderInterfaceScreen`, `ItemFilterScreen`, `PlayerTradeScreen`, `TaxCollectorScreen`, `TicketStationScreen`, `TransactionRegisterScreen`, `WalletScreen`, `WalletBankScreen`, `MintScreen`, `CoinChestScreen`, `GachaMachineScreen`, `SlotMachineScreen`, `EjectionRecoveryScreen`.
    - **Sophisticated Backpacks & Storage (3 settings screens):** `BackpackSettingsScreen`, `StorageSettingsScreen`, `LimitedBarrelSettingsScreen` *(keeping main `BackpackScreen`/`StorageScreen` movable while walking, with `textFieldDisables: true` stopping `WASD` the instant the search box is focused)*.
    - **ATMOSPHERICS (17 screens):** `FogConfigScreen`, `BiomeListScreen`, `PresetLibraryScreen`, `SkyConfigScreen`, `HazeConfigScreen`, `AirHazeScreen`, `NightFogScreen`, `NightHazeScreen`, `StarsConfigScreen`, `CometsConfigScreen`, `WeatherConfigScreen`, `AdditionalMenuScreen`, `CelestialMenuScreen`, `ExtraSettingsScreen`, `TwilightColorsScreen`, `SandstormWeatherScreen`, `WindStreaksScreen`.
    - **Diorama (17 screens):** `MapScreen`, `MapsScreen`, `MapNameScreen`, `SettingsScreen`, `NewWaypointsScreen`, `DimensionsScreen`, `ExportScreen`, `TeleportCommandScreen`, `MinimapPositionScreen`, `RadarCategoriesScreen`, `RadarCategoryScreen`, `RadarMobsScreen`, `WaypointEditScreen`, `WaypointFolderScreen`, `WaypointIconScreen`, `WaypointListScreen`, `XaeroWorldScreen`.

### 5.4 CRITICAL Handoff for Wave 5B — `Item Descriptions 2.8.0` Exact Lang-Key Schema & Config
Shipped **`pack/config/item_descriptions.toml`** (Kaleido Config TOML) tuned for clean multi-tooltip stacking:
- **Modifier Separation:** `displayAlways = false`, `[keybinds] displayWhenCtrlIsHeld = true`, `displayWhenShiftIsHeld = false`, `displayWhenAltIsHeld = false` — **`Ctrl`** expands Item Descriptions, **`Shift`** toggles `Equipment Compare`, and normal hover stays crisp with `Legendary Tooltips`, `AppleSkin`, `Food Effect Tooltips`, and Synota Tier badges!
- **Compact Wrapping & De-Duplication:** `[style] length = 42`, `showModName = false` (JEI already shows mod name), `[hint] enabled = true, showKeybinds = true`, `addToRecipeViewers = false`, `[effectDescriptions] displayAlways = false` (yields to `JEED` & `Food Effect Tooltips` until `Ctrl` is held).

**Exact 1.21.1 Lang-Key Formats (Bytecode-Verified in `DescriptionKey.class` & `assets/item_descriptions/lang/en_us.json`):**
Put generated descriptions in a standard resource pack under `assets/<namespace>/lang/en_us.json` (or `assets/item_descriptions/lang/en_us.json` / `assets/synota_item_descriptions/lang/en_us.json` — any loaded client resource pack `assets/*/lang/en_us.json` merges into Minecraft's `Language` map!):

| Content Type | Primary Preferred Lang Key | Supported Alternate / Fallback Keys | Built-In 2.8.0 Coverage (`1,572` total keys) |
| :--- | :--- | :--- | :--- |
| **Items & Blocks** | **`lore.<namespace>.<path>`** *(e.g. `lore.oritech.atomic_forge`, `lore.synota.convergence_catalyst`)* | `item.<namespace>.<path>.description`, `block.<namespace>.<path>.description`, `item.<namespace>.<path>.desc`, `block.<namespace>.<path>.desc` | **`866`** vanilla `lore.minecraft.*` entries (**0** third-party modded item lore entries bundled — Wave 5B covers modded items!). |
| **Item / Block Tags** *(fallback when no exact item key exists)* | **`tag.<namespace>.<tag_path>.description`** *(replace `/` in nested tags with `.`, e.g. `tag.c.ingots.steel.description`)* | `tag.<namespace>.<tag_path>.desc` | **`236`** `tag.c.*`, **`66`** `tag.minecraft.*`, **`48`** `tag.forge.*` generic fallbacks already bundled! |
| **Enchantments** | **`enchantment.<namespace>.<path>.description`** | `enchantment.<namespace>.<path>.desc`, `lore.<namespace>.<path>` | **`44`** vanilla `enchantment.minecraft.*` entries. |
| **Status Effects** | **`effect.<namespace>.<path>.description`** | `effect.<namespace>.<path>.desc` | **`40`** vanilla `effect.minecraft.*` entries. |
| **Entities & Spawn Eggs** | **`entity.<namespace>.<path>.description`** *(also shown on spawn eggs when `spawnEggsShowEntity = true`)* | `entity.<namespace>.<path>.desc`, `lore.<namespace>.<path>` | **`157`** vanilla `entity.minecraft.*` entries. |
| **CustomModelData / Player Profiles** *(optional)* | `lore.<namespace>.<path>.custommodeldata.<int>` | `entity.minecraft.player.<name>.description` | Supported natively by `ItemDescriptions.class`. |

> [!TIP]
> **Tip for Wave 5B Item Descriptions Audit Agent:**
> - Use **`lore.<namespace>.<path>`** for items/blocks (shortest, matches cassiancc's canonical 2.8.0 convention and avoids colliding with mods that define their own `.desc` keys!), **`enchantment.<ns>.<path>.description`** for modded enchantments (`apothic_enchanting`, `ars_nouveau`, `irons_spellbooks`, `malum`, etc.), **`effect.<ns>.<path>.description`** for modded effects, and **`entity.<ns>.<path>.description`** for modded mobs/bosses (also covers Jade entity tooltips & spawn eggs!).
> - Keep descriptions concise (**1–2 short sentences, ~80–130 chars** — wraps cleanly into 2–3 lines at `style.length = 42`!).
> - `Item Descriptions` already bundles 350 generic `tag.c.*` / `tag.minecraft.*` / `tag.forge.*` fallbacks, so Wave 5B can prioritize unique machines, weapons, artifacts, bosses, enchantments, and custom `synota:*` progression items without needing repetitive boilerplate for every wood slab/ingot variant!

### 5.5 Task 2 — Post-Wave-4A Performance Config Updates (`entityculling.json` & `weatherglass.properties`)
- **`pack/config/entityculling.json` (`blockEntityWhitelist`):** Appended **29 JAR-verified Wave 4A BlockEntity IDs**:
  - **Powah! (`7`):** `powah:reactor`, `powah:reactor_part`, `powah:energizing_orb`, `powah:energizing_rod`, `powah:ender_cell`, `powah:ender_gate`, `powah:player_transmitter`.
  - **Compact Machines (`2`):** `compactmachines:machine`, `compactmachines:new_machine`.
  - **Functional Storage (`15`):** `functionalstorage:storage_controller`, `framed_storage_controller`, `controller_extension`, `framed_controller_extension`, `compacting_drawer`, `compacting_framed_drawer`, `simple_compacting_drawer`, `framed_simple_compacting_drawer`, `ender_drawer`, `fluid_1`, `fluid_2`, `fluid_4`, `framed_fluid_1`, `framed_fluid_2`, `framed_fluid_4`.
  - **FramedBlocks (`5`):** `framedblocks:framed_tile`, `framed_double_tile`, `framed_chest`, `framed_double_chest`, `powered_framing_saw`.
- **`pack/config/weatherglass.properties` (`glass_mods_auto`):** Appended `compactmachines,framedblocks,functionalstorage,powah` (`26` mods pre-enabled, `glass_mods_off=` empty) to prevent first-join Weather Glass chat nags.

### 5.6 New Keybinds Note (For Agent 4 `keybindings.txt`)
- **`InvMove` (`0.9.3`):** Registers `keybind.invmove.toggleMove` (unbound by default; zero conflict).
- **`Item Descriptions` (`2.8.0`):** Uses modifier key **`Ctrl`** (not a registered `KeyMapping`; zero conflict with `Equipment Compare`'s `Shift`).
- None of the other 12 Wave 5 mods register conflicting gameplay keybinds.

---

## 6. Wave 6 Update — 5-Dimension Fog & Acoustics, FancyMenu + 115 Synota Tips, `16×16` Resource Pack Stack & 7 Polish Mods

### 6.1 Duplicate Manifest Cleanup (`wave6_qa_audit.md §6.4`)
- Removed duplicate `pack/mods/octolib.pw.toml` — `pack/mods/shatterbyte-lib.pw.toml` already pins the exact same `OctoLib-NEOFORGE-0.6.3.3-1.21.jar` (`CF 916747 / 9809320`, `side = "both"`). *(Main/Integrator will refresh `pack/index.toml` on merge.)*

### 6.2 Task 1 — Complete 5-Dimension `ATMOSPHERICS` Fog, `Sound Physics` Acoustics & `AmbientSounds 6` Polish
- **`pack/config/ambientfog/biome_fog.json` + `pack/config/ambientfog/presets/Synota Frontier.json` (`261 → 307` biomes, `0` gaps):**
  - Added bespoke, Voxy-harmonized entries for all **45 missing biomes** flagged in `wave6_qa_audit.md §3.4` (`ars_elemental` [5], `ars_nouveau:archwood_forest`, `biomeswevegone:pale_bog`, `deep_aether` [11], `eternal_starlight` [23], `evilcraft:degraded`, `hexerei:willow_swamp`, `streamsreflowing:stream`, `terralith:deep_warm_ocean`) plus `compactmachines:machine` (`46` new entries total), pulling native biome fog/sky palettes directly from the installed 1.21.1 JARs.
- **`pack/config/sound_physics_remastered/reflectivity.properties` & `occlusion.properties`:**
  - Bytecode-verified `BlockSoundConfigBase.class` escaping (`\#namespace\:tag=val` and `namespace\:block_id=val`) and mapped **`155` JAR-verified modded material tags & block IDs** across **The Aether + Deep Aether** (Holystone, Dungeon Stones, Skyroot/Roseroot/Yagroot/Conberry/Sunroot woods, soft Aerclouds, Aether Moss), **Eternal Starlight** (Grimstone, Voidstone, Abysslate, Starlight Crystals, Glacite/Eternal Ice, Dusk Glass, Yeti Fur absorption, Starlight woods), **L_Ender's Cataclysm** (Blackstone Pillars, Obsidian Bricks, Purpur, Azure Seastone, Ancient Metal/Cursium/Ignitium/Witherite), **OTBWG** (Dacite, colored sandstones, Black/Borealis Ice, 24 modded wood log tags), **Chipped** (36 stone/crystal/metal/wood/wool/carpet/glass tags), **FramedBlocks** (`#framedblocks:group/full`, `framed_cube`, `framed_chest`), **Another Furniture** (wooden furniture vs plush sofas & curtains), and **Caverns & Chasms** (Cassiterite/Cylindrite bricks, Silver/Spinel/Tin/Necromium/Turquoise storage blocks, Azalea wood, Copper Chains).
- **`AmbientSounds 6` (`pack/config/ambientsounds-client.json` + `pack/kubejs/assets/ambientsounds/basic/`):**
  - Added dedicated 5-dimension & biome audio definitions (100% verified against `AmbientSounds_NEOFORGE_v6.3.11_mc1.21.1.jar`'s `sounds.json`):
    - `dimensions/aether.json` (Aether + Deep Aether high-altitude breezes, meadow birds, and `yagroot_swamp` night ambience)
    - `dimensions/eternal_starlight.json` (all 23 Eternal Starlight biomes: starlit crickets/owls, permafrost howling winds, dark swamp/abyss suspense, crystallized desert cicadas, starlit shores)
    - `dimensions/nether.json` (Incendium volcanic ash winds & toxic/withered underworld hum)
    - `dimensions/end.json` (Nullscape crystalline high-altitude wind & void suspense)
    - `regions/rain.json` (**Cool Rain Reforged Harmony:** keeps `mute: 0.8` to hush sunny birds during storms while dropping AmbientSounds' duplicate rain audio volume to `0.0` so `Cool Rain Reforged` owns rain acoustics cleanly; `soundphysics.properties` keeps `evaluate_ambient_sounds=false`)
    - `regions/synota_overworld_biomes.json` (OTBWG, Terralith, Hexerei, Ars Nouveau/Elemental, and EvilCraft Overworld biome ambience).

### 6.3 Task 2 — `FancyMenu` Clean Native Title Screen, Panorama Drop-In & `115` Real Synota Tips
- **FancyMenu Configs (`pack/config/fancymenu/`, ZERO AI Art):**
  - `options.txt`: `show_customization_overlay = 'false'`, `advanced_customization_mode = 'false'`, `modpack_mode = 'true'` (hides layout editor for normal players).
  - `customization/synota_title_screen.txt`: Native Minecraft title screen with a prominent `200×20` **`Join Synota's Server`** button anchored cleanly right above Singleplayer (`anchor_point_element = mc_titlescreen_singleplayer_button`, `y = -24`) wired via `joinserver` → **`synota.frankieschulte.com`**, plus hides Realms notification icons so there are zero clashes with `Blur+`, `Catalogue`, `Configured`, or NeoForge's `Mods` button.
  - **Custom Panorama Drop-In Path (`pack/config/fancymenu/panoramas/synota_vista/`):**
    - Drop your 6 square in-game cubemap screenshots (`panorama_0.png` through `panorama_5.png`) captured during Boot Test #1 directly into:
      **`pack/config/fancymenu/panoramas/synota_vista/panorama/`** (or live in `.minecraft/config/fancymenu/panoramas/synota_vista/panorama/`).
    - `customization/synota_title_panorama.txt` uses FancyMenu's native **`fancymenu_loading_requirement_file_exists`** checking `config/fancymenu/panoramas/synota_vista/panorama/panorama_0.png` — so it falls back 100% gracefully to vanilla panorama until your screenshots exist (zero purple/black checkerboard!), and activates **`synota_vista`** automatically the moment you drop them in!
- **Darkhax `Tips` (`21.1.3`) — `115` Curated Synota 2.0 Loading Tips:**
  - `pack/config/tipsmod.json`: Disables all 80 vanilla generic tips (`"ignored_namespaces": ["tipsmod"]`), `default_cycle_time: 6000`, `tip_render_width_percentage: 0.48`.
  - `pack/kubejs/assets/tipsmod/lang/en_us.json`: Titles banner `"Synota Frontier Tip"`.
  - `pack/kubejs/assets/synota/tips/*.json` (`115` JSON tip files) + `pack/kubejs/assets/synota/lang/en_us.json` (`115` `tip.synota.*.text` entries) teaching real bound keybinds verified from `keybindings.txt`, all Synota custom systems, and modded tech/magic/combat/QoL pro tips.

### 6.4 Task 3 — Pinned Default `16×16` Resource Pack Stack & Optional Disabled LabPBR
All 4 newly added `pack/resourcepacks/*.pw.toml` entries are `side = "client"` (Modrinth CDN with clean ASCII filenames so `options.txt` and cross-OS sync never hit Unicode `§` issues; `Continuity` intentionally skipped to keep `Sodium 0.8.13 + Roxy/Voxy` rock-solid):

| Priority (Bottom → Top in `options.txt`) | Resource Pack | `.pw.toml` Filename | Modrinth / CF ID | Default State |
| :---: | :--- | :--- | :---: | :---: |
| 1–2 | `vanilla`, `mod_resources` | *(built-in)* | — | Enabled |
| 3 | **Reimagined (`16×16`)** by Reijvi | `Reimagined_v1.63.7.zip` | MR `ta5dy0aA` / `3tFrhmJ5` | **Enabled** |
| 4 | **Aether: Regenerated (`16×16`)** | `Aether_Regenerated_v1.3.1.zip` | MR `uudmIrRl` / `recdanwG` | **Enabled** |
| 5 | **Fresh Animations `1.11.2`** | `FreshAnimations_v1.11.2_1.20.zip` | CF `453763` / `9394023` | **Enabled** |
| 6 | **Reimagined \| Fresh Animations Patch `v1.10a`** *(by Reijvi & FreshXL)* | `Reimagined_FA_Patch_v1.10a.zip` | MR `Lf5l2Z41` / `AQeeSHj5` | **Enabled** *(required above both Reimagined & Fresh Animations because Reimagined ships `85` `.jem` mob models)* |
| 7 | **Crops 3D Reforged** | `crops3d1.21.1.zip` | CF `1153593` / `7215691` | **Enabled** |
| 8 | **Motschen's Better Leaves `9.6`** | `Better-Leaves-9.6.zip` | CF `380969` / `8882877` | **Enabled** *(above Reimagined so bushy leaves win)* |
| *(Opt-in)* | **SPBR (`16×16` LabPBR)** | `SPBR_Legacy-261030.zip` | MR `aNcOVoD7` / `nrXIQFze` | **DISABLED by default** *(omitted from `options.txt`; players on Medium/High Bliss/Solas shaders toggle ON **below** `Reimagined_v1.63.7.zip` to A/B test wet/metallic reflections with `POM=false` pinned in Bliss!)* |

- **Farmer's Delight `16×16` Compat Pack:** Audited Modrinth for MC `1.21.1` — no clean Reimagined / Vanilla+ `16×16` Farmer's Delight compat pack exists (only stylized packs like Excalibur, Mizuno's, Bare Bones, Ashen, and Pixel Perfection). Skipped cleanly; Farmer's Delight's native JAPPA-style `16×16` textures already pair harmoniously with Reimagined.
- **Boot Test #1 Spot-Checks (Reimagined GUI Audit):**
  - `Reimagined_v1.63.7.zip` ships **`0` cursor overrides** (zero clash with `Minecraft Cursor` / Cursors Extended) and **`367` HUD/widget/container textures** (`assets/minecraft/textures/gui/`). During Boot Test #1, spot-check:
    1. `Immersive UI` hover animations on Reimagined's container/widget borders.
    2. `Status Effect Bars Reforged` bar alignment inside Reimagined's top-right status effect boxes.
    3. `FancyMenu`'s native `Join Synota's Server` button rendering with Reimagined's `widget/button` sprites (looks cohesive out-of-the-box!).

### 6.5 Task 4 — Wave 6 Client Polish & Audio Mods (`12` New `side = "client"` `.pw.toml` Files)
Every JAR below was downloaded and bytecode-audited (`neoforge.mods.toml`, mixins, network payloads, keybinds). **`Remove Reloading Screen` was explicitly SKIPPED** due to its hard incompatibility with `FancyMenu`.

| Slug | Display Name | Verified 1.21.1 JAR | CF IDs | Side | Audit & Config Notes |
| :--- | :--- | :--- | :---: | :---: | :--- |
| `fancymenu` | FancyMenu | `fancymenu_neoforge_3.11.0_MC_1.21.1.jar` | `367706` / `9764735` | `client` | `PacketsNeoForge` uses `.optional()` (`OptionalPayloadSender`); requires `konkrete >= 1.9.4` & `melody >= 1.0.6`. |
| `konkrete` | Konkrete | `konkrete_neoforge_1.9.9_MC_1.21.jar` | `410295` / `5453385` | `client` | Mandatory dep of `fancymenu`. Client-only mixins, zero payloads. |
| `melody` | Melody | `melody_neoforge_1.0.10_MC_1.21.jar` | `938643` / `5453382` | `client` | Mandatory dep of `fancymenu`. Client-only mixins, zero payloads. |
| `tips` | Tips | `tipsmod-neoforge-1.21.1-21.1.3.jar` | `306549` / `7126358` | `client` | Reuses installed `bookshelf 21.1.81` & `prickle`. Client-only mixins, zero payloads. |
| `bad-wither-no-cookie-reloaded` | Bad Wither No Cookie - Reloaded | `bwncr-neoforge-1.21.1-3.20.4.jar` | `261251` / `8135209` | `client` | Zero extra deps, zero payloads. Localizes Wither/Dragon/thunder sounds. |
| `catalogue` | Catalogue | `catalogue-neoforge-1.21.1-1.11.2.jar` | `459701` / `6926815` | `client` | MrCrayfish's searchable Mods menu wired into installed `Configured`. Zero payloads. |
| `better-advancements` | Better Advancements | `BetterAdvancements-NeoForge-1.21.1-0.4.3.21.jar` | `272515` / `5850587` | `client` | Zero extra deps, zero payloads. |
| `ding` | Ding | `Ding-1.21-NeoForge-1.5.0.jar` | `231275` / `5478493` | `client` | Requires `ichunutil >= 1.0.0`. Configured in `pack/config/ding.toml` (`volume = 0.35` on load & world join, reload OFF). |
| `ichunutil` *(Dep)* | iChunUtil | `iChunUtil-1.21-NeoForge-1.0.3.jar` | `229060` / `6000439` | `client` | Mandatory dep of `ding 1.5.0`. Audited: registers zero network payloads on its own. |
| `yungs-menu-tweaks` | YUNG's Menu Tweaks | `YungsMenuTweaks-1.21.1-NeoForge-2.1.2.jar` | `1015152` / `6158374` | `client` | Reuses installed `yungsapi 5.1.9`. Shipped `pack/config/yungsmenutweaks-neoforge-1_21.toml` with `"Enable Custom Background Texture" = false` so it never fights with FancyMenu or Blur+. |
| `screenshot-viewer` | Screenshot Viewer | `screenshot_viewer-1.3.4-neoforge-mc1.21.1.jar` | `693961` / `6743822` | `client` | Zero extra deps, zero payloads. Shipped `pack/config/screenshot_viewer-client.toml` (`showButtonOnTitleScreen = false`, `showButtonInGamePauseMenu = true`, `redirectScreenshotChatLinks = true`). |
| `seamless` | Seamless | `seamless-2.3.3-neoforge-1.21.1.jar` | `855593` / `8154926` | `client` | Verified connected double-block outlines mod (by LarsMans — **NOT** Serverless Multiplayer!). Reuses installed `architectury 13.0.12`; zero payloads. |

### 6.6 New Keybinds Note (For Agent 4 `keybindings.txt`)
- **`Screenshot Viewer` (`1.3.4`):** Registers `key.screenshot_viewer.open_screenshots_screen` (`key.categories.misc`, unbound by default; zero conflict — players can also open it via Pause Menu or clicking `F2` chat links).
- None of the other 11 Wave 6 mods register any gameplay keybinds.
