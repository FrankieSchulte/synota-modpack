# Performance & Visual Tuning Guide

*ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods* (`1.20.1 Forge` · 4–6 Player Co-op) is built to look rich and atmospheric **even with shaders OFF**, while giving low-end hardware smooth frame rates and high-end PCs 1-click access to Distant Horizons LODs and shaders.

---

## 1. Hardware Profiles & Easy In-Game Toggles

Every heavy visual feature is **client-side (`side = "client"`)** and ships with **low-end-safe defaults** so nobody lags out on first launch.

| Feature / Mod | Default Setting | Low-End PC (iGPU / 6 GB RAM) | Mid-Range PC (GTX 1660 / RTX 2060 / 8 GB) | High-End PC (RTX 3070+ / 8–10 GB) | Where to Toggle In-Game |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Oculus Shaders** | **OFF** (`MakeUp` pre-selected) | Keep **OFF** | Press **F8** for *MakeUp - Ultra Fast* | Press **F10** → *Complementary Unbound* | `F8` (Quick Toggle) / `F10` (Shader Menu) |
| **Distant Horizons** | **OFF** (`128` chunks when enabled) | Keep **OFF** | **ON** (`128` chunks, Distant Gen OFF or Minimal) | **ON** (`256` chunks, Balanced CPU preset) | Options → **DH Button** (next to FOV) |
| **Sodium/Embeddium Dynamic Lights** | **Fast / Fancy** | Set to **OFF** or **Fast** | **Fast** (or OFF when shaders handle lighting) | **Fancy** (or OFF with Complementary) | Video Settings → **Dynamic Lights** |
| **Biome Particle Weather** | **ON** (moderate) | Lower density or toggle **OFF** | Default | Default / Higher density | Mod Config (`Configured`) → `Biome Particle Weather` |
| **Weather Glass** | **ON** | Toggle **OFF** if GPU-bound in rain | **ON** | **ON** *(disable if shader translucency conflicts)* | Mod Config (`Configured`) → `Weather Glass` |
| **Diorama (3D Minimap)** | **ON** | Lower map resolution or hide minimap | **ON** | **ON** | Diorama settings / hotkey |
| **Spatial GUI (3D Screens)** | **ON** | Keep **ON** or disable per-screen if desired | **ON** | **ON** | Spatial GUI editor / `config/spatial-gui/` |
| **3D Resource Packs** (*Crops 3D Reforged*, *Better Leaves*) | Bundled (optional in Resource Packs) | Keep disabled or use *Crops 3D* only | Enable both | Enable both | Options → **Resource Packs** |
| **Render / Simulation Distance** | Vanilla default | Render `8–10` · Sim `6–8` · Graphics `Fast` | Render `12` · Sim `8` · Graphics `Fancy` | Render `12–16` (+ DH) · Sim `10` | Options → **Video Settings** |

### Extra Low-End Boosts (Via Embeddium Extra)
Open **Options → Video Settings** and use the **Embeddium Extra** tabs to trim lag without changing the pack's identity:
- **Particles:** Disable `Rain Splash`, `Portal`, or `Explosion` particles if boss fights or Ars Nouveau / Iron's Spells cause frame dips.
- **Animations:** Keep `Animate Only Visible Textures` **ON** (already enabled in `config/embeddium-options.json`); toggle off heavy fluid/fire animations if needed.
- **Details:** Set `Clouds` to **Fast** or **Off**, and `Weather` to **Fast**.
- **CullLessLeaves Reforged:** Lower visible leaf depth (`1–2` layers) for a large FPS jump inside dense **Terralith** forests.

---

## 2. Installed Performance & Visual Stack

### Client Rendering & FPS (`side = "client"` — Never Installed on Dedicated Servers)
- **Embeddium** (`0.3.31`) + **Embeddium (Rubidium) Extra**: Core chunk renderer + granular particle/animation/fog/detail toggles.
- **Oculus** (`1.8.0`): Shader pipeline compatible with Embeddium and Distant Horizons 2.2+/3.x (`enableShaders=false` by default).
- **ImmediatelyFast** (`1.5.5`): Batches HUD, text, and map rendering (`experimental_screen_batching=false` and `experimental_sign_text_buffering=false` for Epic Fight + Spatial GUI + Oculus stability).
- **EntityCulling** (`1.12.2`): Async raytraced culling for hidden mobs & tile entities, with Mowzie's / BoMD / Vanilla bosses and key blocks whitelisted so nothing pops out behind pillars.
- **BadOptimizations** (`3.0.0`): Lightweight non-rendering client CPU optimizations (lightmap/sky/telemetry caching).
- **Dynamic FPS** (`3.11.4`): Caps FPS to `15` when unfocused and `1` when minimized—big thermal/CPU relief when alt-tabbing to Discord or wikis.
- **CullLessLeaves Reforged** (`1.0.5`): Culls interior leaf faces in dense Terralith forests without turning leaves into ugly solid blocks.
- **Sodium/Embeddium Dynamic Lights** (`1.0.10` + `Sodium/Embeddium Options API`): Shader-free handheld/entity lighting for great visuals with shaders OFF.

### Worldgen, RAM & Co-op TPS (`side = "both"` — Active on Client & Dedicated Server)
- **ModernFix** (`5.28.8`): Memory, load-time, item-rendering, search-tree, and worldgen-allocation optimizations.
- **FerriteCore** (`6.0.1`): Cuts BlockState/model RAM usage dramatically.
- **Noisiumed** (`3.0.6`): Speeds up terrain noise & chunk generation for **Terralith + Tectonic + Incendium + Nullscape**.
- **Radium Re-Reforged** (`0.15.0`): Forge Lithium port optimizing mob AI, chunk ticking, and block/physics lookups.
- **FastSuite** (`5.1.2` + `Placebo`): Indexed JSON recipe lookup caching (eliminates crafting/autocrafting TPS spikes as mod count scales to 160–220).
- **Let Me Despawn** (`1.26.11.1` + `Almanac Lib`): Lets mobs holding picked-up items despawn properly instead of leaking entity ticks.
- **Alternate Current** (`1.7.0`): Fast, lag-free redstone dust updates.
- **AllTheLeaks** (`1.1.6`): Patches vanilla/Forge/modded memory leaks across long sessions and dimension hops.
- **Clumps** (`12.0.0.4`): Merges XP orbs near mob farms and bosses.
- **spark** (`1.10.53`): Live TPS/FPS profiler (`/spark profiler --timeout 30`, `/sparkc profiler --timeout 30`).

### Client Visual, Audio & Optional Packs (`side = "client"`)
- **Audio:** **AmbientSounds 6** (reuses installed `CreativeCore`) + **Cool Rain Reforged** (surface-aware rain splashes on glass, metal, wood, leaves).
- **Atmosphere & Camera:** **Weather Glass**, **Biome Particle Weather**, **Distant Horizons** *(OFF by default)*, **Cinematic Zoom**, **Diorama** (3D tabletop minimap + FTB Chunks claim overlay), **Spatial GUI (Forge)** (3D container screens).
- **Resource Packs:** **Crops 3D Reforged**, **Motschen's Better Leaves** *(toggle freely in Options → Resource Packs)*.
- **Shader Packs:** **MakeUp - Ultra Fast** *(budget/mid GPUs)*, **Complementary Shaders - Unbound** *(mid/high GPUs, DH-compatible)*.

---

## 3. Recommended RAM Allocation & Java 17 JVM Flags

### Client Allocation (CurseForge Launcher → Profile Options)
- **Minimum playable (shaders OFF, DH OFF):** `6 GB` (`-Xmx6G`)
- **Recommended sweet spot (4–6 player co-op / shaders / DH):** `8 GB` (`-Xmx8G`)
- **Avoid allocating >10–12 GB** on Java 17 G1GC unless running high-distance Distant Horizons + high-res shaders, as oversized heaps can lengthen GC pauses.

#### Low-RAM Opt-In (4–6 GB Systems Only)
In `config/modernfix-mixins.properties`, `mixin.perf.dynamic_resources` is shipped as `false` to prevent occasional composite-model glitches with **Tinkers' Construct**, **KubeJS**, or **Epic Fight**. If a player is hitting RAM limits on a 4–6 GB machine, they can flip it to `true` for a substantial RAM & startup-time reduction (revert to `false` if any Tinkers tool part renders purple/black).

#### Recommended Client JVM Arguments (Java 17)
```text
-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=50 -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:+AlwaysPreTouch -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20 -XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 -XX:InitiatingHeapOccupancyPercent=15 -XX:G1MixedGCLiveThresholdPercent=90 -XX:G1RSetUpdatingPauseTimePercent=5 -XX:SurvivorRatio=32 -XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1
```

### Dedicated Co-op Server (4–6 Players)
- **RAM:** `6–8 GB` (`-Xms6G -Xmx8G`) with Aikar's G1GC flags above.
- **Server Safety:** All visual, audio, shader, HUD, and client-rendering mods are flagged `side = "client"` and must **never** be copied to a dedicated server's `mods/` folder.
- **Server Distances (`server.properties`):** `view-distance=10`, `simulation-distance=8` (gives players smooth exploration alongside Terralith + Tectonic while keeping TPS locked at 20).
- **Profiling Lag:** Run `/spark tps` and `/spark profiler --timeout 30` in server console to pinpoint entity/chunk hotspots.

---

## 4. Known Compatibility Notes & Quick Fixes

1. **Spatial GUI + Epic Fight 20.15.2 / Modded Screens:**
   - Spatial GUI swings the camera into 3rd-person when opening inventories, which can feel jittery if you open containers while locked into Epic Fight's combat mode. Switch out of combat mode (`R`) before managing gear, or add specific screens (Curios / Sophisticated Backpacks / Lightman's terminals) to Spatial GUI's per-screen exclusion list via its in-game editor.
   - If you prefer classic flat inventories, disable Spatial GUI in its config without uninstalling the mod.
2. **Distant Horizons + Shaders (Oculus 1.8.0):**
   - Both bundled shaders (**MakeUp - Ultra Fast** and **Complementary Unbound**) support Distant Horizons. If distant terrain looks washed out or foggy when shaders are ON, open **Shader Pack Settings → Distant Horizons** inside Oculus and verify DH compatibility is enabled.
   - Keep **Distant Generation = OFF** on multiplayer co-op servers (or low-end single-player PCs) so DH only caches chunks you actually explore rather than maxing out your CPU.
3. **Weather Glass + Oculus Shaders:**
   - Certain shader translucency pipelines can draw glass rain/frost slightly dim or flickery. Toggle Weather Glass off in config (or adjust shader translucency settings) if you notice artifacts while shaders are active.
4. **AmbientSounds 6 + Cool Rain Reforged Audio Balance:**
   - Both add rich rain audio. If rain sounds too loud indoors or outdoors, dial down either AmbientSounds' weather volume or Cool Rain's volume slider in-game.
5. **Radium Re-Reforged Verification:**
   - Radium Re-Reforged is generally clean with Forge 1.20.1, but if any future Phase 3–4 tech mod (e.g., Mekanism pipes/ticking) or Epic Fight combat hit-registration shows an anomaly, test disabling the relevant mixin rule in `config/radium.properties` or check `latest.log` for mixin warnings.
