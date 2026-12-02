# Handoff From Agent 5 (NeoForge 1.21.1 Visual Overhaul & Performance — `nf21/visuals-and-perf`)

> **Target Platform:** Minecraft `1.21.1` · **NeoForge `>= 21.1.262`** *(hard floor required by `letmedespawn 1.26.11.1`; `atmospherics 2.6.5` requires `>= 21.1.233`; `roxy 0.4.2.1` requires `>= 21.1.224`)* · **Java 21 (Generational ZGC)**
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
   - **Main / Integrator Checklist:** Set `pack/pack.toml` to `minecraft = "1.21.1"` and `neoforge = "21.1.262"` (or latest `21.1.x >= 21.1.262`), update `scripts/validate_pack.py` to check `minecraft = "1.21.1"` + `neoforge =`, run `packwiz refresh` after merging all `nf21/*` branches, and run `audit_jars.py` + `export_prism.py --verify-urls`.
