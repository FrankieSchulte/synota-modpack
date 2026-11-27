# Performance & Visual Tuning Guide

*ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods* (`1.20.1 Forge` · 4–6 Player Co-op) is built to look rich and atmospheric **even with shaders OFF**, while giving low-end hardware smooth frame rates and high-end PCs 1-click access to Distant Horizons LODs and shaders.

---

## 1. Hardware Profiles & Easy In-Game Toggles

Every heavy visual/audio feature is **client-side (`side = "client"`)** and ships with **low-end-safe defaults** so nobody lags out on first launch.

| Feature / Mod | Default Setting | Low-End PC (iGPU / 6 GB RAM) | Mid-Range PC (GTX 1660 / RTX 2060 / 8 GB) | High-End PC (RTX 3070+ / 8–10 GB) | Where to Toggle In-Game |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Oculus Shaders** | **OFF** (`MakeUp` pre-selected) | Keep **OFF** | Press **F8** for *MakeUp - Ultra Fast* | Press **F10** → *Complementary Unbound* | `F8` (Quick Toggle) / `F10` (Shader Menu) |
| **Distant Horizons** | **OFF** (`rendererMode = "DISABLED"`, `generatorPlan = "DISABLED"`) | Keep **OFF** | Enable in DH Options (`128` chunks, Minimal CPU) | Enable in DH Options (`256` chunks, Balanced CPU) | Options → **DH Button** (next to FOV) |
| **Sodium/Embeddium Dynamic Lights** | **Fast / Fancy** | Set to **OFF** or **Fast** | **Fast** (or OFF when shaders handle lighting) | **Fancy** (or OFF with Complementary) | Video Settings → **Dynamic Lights** |
| **Sound Physics Remastered** | **ON** | Disable or lower ray count if CPU-bound | **ON** | **ON** | Mod Config (`Configured`) → `Sound Physics` |
| **ATMOSPHERICS** | **ON** *(261-biome `Synota Frontier` preset + Story Mode Clouds via `embeddium-mixins.properties`; `airHaze` particles OFF by default)* | Set Clouds to **Fast / Off** or toggle master switch in ATMOSPHERICS GUI | **ON** (Story Mode Clouds + smooth biome fog/sky/stars/comets) | Auto-yields to Shaders (or **ON** with shaders OFF) | ATMOSPHERICS menu (rebound from `B` to avoid Backpack clash) |
| **Wakes Reforged** | **ON** *(one-off `side = "both"` visual exception due to Forge SimpleChannel; client-toggleable)* | Set `disableMod = true` or `8x8` resolution in Wakes config | **ON** (`16x16` wakes behind boats & swimmers) | **ON** (built-in Oculus shader water-height hooks) | Mod Config (`Configured`) → `Wakes` |
| **Visuality: Reforged** & **Explosive Enhancement** | **ON** *(client-only `1.1.0` Explosive Enhancement + Visuality `2.2.0`)* | Toggle individual particle types OFF if needed | **ON** | **ON** | Mod Config (`Configured`) → `Visuality` / `Explosive Enhancement` |
| **Blur (Forge)** | **ON** *(subtle `radius = 7` GUI blur; Chat, Oculus, & ATMOSPHERICS editor excluded in `blur-client.toml`)* | Set `radius = 0` or remove on very weak iGPUs | **ON** | **ON** | Mod Config (`Configured`) → `Blur` |
| **ETF + EMF + Fresh Animations** | **ON** *(vanilla mobs only — zero player files so Epic Fight 20.15.2 stays untouched)* | Disable *Fresh Animations* in Resource Packs if CPU-bound near big farms | Enable *Fresh Animations* | Enable *Fresh Animations* | Options → **Resource Packs** / `ETF`/`EMF` config |
| **Particular Reforged** | **ON** | Disable heavier effects (cascades/leaves/fireflies) individually | **ON** | **ON** | Mod Config (`Configured`) → `Particular` |
| **Biome Particle Weather** | **ON** (moderate) | Lower density or toggle **OFF** | Default | Default / Higher density | Mod Config (`Configured`) → `Biome Particle Weather` |
| **Weather Glass** | **ON** *(all 19 modded glass packs pre-enabled in `weatherglass.properties`)* | Toggle **OFF** if GPU-bound in rain | **ON** | **ON** *(disable if shader translucency conflicts)* | Mod Config (`Configured`) → `Weather Glass` |
| **Absolute Afk Cinema** | **ON** *(Dynamic FPS idle throttling disabled so AFK pans stay 60 FPS)* | Keep **ON** (only triggers while AFK) | **ON** | **ON** | Mod Config (`Configured`) → `Absolute Afk Cinema` |
| **Diorama (3D Minimap)** | **ON** *(sole minimap; FTB Chunks corner minimap disabled)* | Lower map resolution or hide minimap | **ON** | **ON** | Diorama settings / hotkey (`M` world map) |
| **Improved Inventory Tabs** | **ON** *(pure client, built-in Curios panel awareness)* | Keep **ON** (0 FPS cost) | **ON** | **ON** | Click nearby container tabs / `Tab` in GUIs |
| **Undertale Death Screen** | **ON** *(triggers cleanly after `PlayerRevive` bleedout/Give Up)* | Keep **ON** (0 FPS cost) | **ON** | **ON** | Cloth Config (`Undertale Death Screen`) |
| **3D & Animation Resource Packs** (*Fresh Animations*, *Crops 3D Reforged*, *Better Leaves*) | Bundled (toggleable in Resource Packs) | Keep optional or use *Crops 3D* only | Enable all three | Enable all three | Options → **Resource Packs** |
| **Render / Simulation Distance** | Vanilla default | Render `8–10` · Sim `6–8` · Graphics `Fast` | Render `12` · Sim `8` · Graphics `Fancy` | Render `12–16` (+ DH) · Sim `10` | Options → **Video Settings** |

### Extra Low-End Boosts (Via Embeddium Extra)
Open **Options → Video Settings** and use the **Embeddium Extra** tabs to trim lag without changing the pack's identity:
- **Particles:** Disable `Rain Splash`, `Portal`, or `Explosion` particles if boss fights or Ars Nouveau / Iron's Spells / Malum / Terramity effects cause frame dips.
- **Animations:** Keep `Animate Only Visible Textures` **ON** (already enabled in `config/embeddium-options.json`); toggle off heavy fluid/fire animations if needed.
- **Details:** Set `Clouds` to **Fast** or **Off**, and `Weather` to **Fast**.
- **CullLessLeaves Reforged:** Lower visible leaf depth (`1–2` layers) for a large FPS jump inside dense **Terralith** forests.

---

## 2. Installed Performance & Visual Stack

### Client Rendering & FPS (`side = "client"` — Never Installed on Dedicated Servers)
- **Embeddium** (`0.3.31`) + **Embeddium (Rubidium) Extra** (`0.5.4.4`): Core chunk renderer + granular particle/animation/fog/detail toggles. `use_advanced_staging_buffers: false` is pinned in `embeddium-options.json` for macOS/Apple Silicon & iGPU stability.
- **Oculus** (`1.8.0`): Shader pipeline compatible with Embeddium and Distant Horizons 2.2+/3.x (`enableShaders=false` by default).
- **ImmediatelyFast** (`1.5.5`): Batches HUD, text, and map rendering (`experimental_screen_batching=false` and `experimental_sign_text_buffering=false` for Epic Fight + Oculus stability).
- **EntityCulling** (`1.12.2`): Async raytraced culling for hidden mobs & tile entities, with **Mowzie's Mobs, BoMD, The Aether, Deep Aether (Eye of the Storm), Deeper and Darker (Stalker/Shriek Worm/Shattered), L_Ender's Cataclysm, Botania Gaia, Terramity (10 bosses), Skarrier Mobs (9 bosses/elites), and Vanilla bosses** plus key ritual/smeltery/Blood Magic Altar/Hexerei Mixing Cauldron/Mekanism multiblock tile entities whitelisted so nothing pops out behind pillars.
- **BadOptimizations** (`3.0.0`): Lightweight non-rendering client CPU optimizations. **`enable_entity_flag_caching: false`** (prevents Epic Fight `Invalid hand null` crashes), **`enable_sky_angle_caching_in_worldrenderer: false`** (prevents Citadel 2.6.3 `@Redirect` mixin crash), and **`enable_sky_color_caching: false`** (prevents Epic Fight `FakeLevel.refLevel is null` warnings / Serene Seasons sky tint clash) are pinned in `badoptimizations.txt`.
- **Dynamic FPS** (`3.11.4`): Caps FPS to `30` hovered, `15` unfocused, and `1` minimized, with `idle.timeout = 0` and `abandoned = 60` so focused **Absolute Afk Cinema** camera pans never drop to a slideshow.
- **Smooth Boot (Reloaded)** (`0.0.4`): Throttles bootstrap thread priority during startup so weaker laptops don't lock up at 100% CPU while loading.
- **CullLessLeaves Reforged** (`1.0.5`): Culls interior leaf faces in dense Terralith forests without turning leaves into ugly solid blocks.
- **Sodium/Embeddium Dynamic Lights** (`1.0.10` + `Sodium/Embeddium Options API`): Shader-free handheld/entity lighting for great visuals with shaders OFF.
- **Model Gap Fix** (`1.15`): Eliminates translucent pixel seams on 3D held items (keeps `synota:` seals/trophies, Terraria coins, Relics, and Tinkers tools crisp).
- **Forge Early Window Disabled (`config/fml.toml`):** `earlyWindowControl = false` prevents macOS / iGPU OpenGL font-init popups and `SimpleBufferBuilder: Already building` startup crashes.

### Worldgen, RAM & Co-op TPS (`side = "both"` — Active on Client & Dedicated Server)
- **ModernFix** (`5.28.8`): Memory, load-time, item-rendering, search-tree, and worldgen-allocation optimizations.
- **FerriteCore** (`6.0.1`): Cuts BlockState/model RAM usage dramatically.
- **Noisiumed** (`3.0.6`): Speeds up terrain noise & chunk generation for **Terralith + Tectonic + Streams Reflowing + Incendium + Nullscape + The Aether**.
- **Radium Re-Reforged** (`0.15.0`): Forge Lithium port optimizing mob AI, chunk ticking, and block/physics lookups.
- **ServerCore** (`1.5.2`): Dynamic view/simulation distance scaling and entity activation range tuning for 4–6 player co-op servers.
- **FastSuite** (`5.1.2`) + **FastWorkbench** (`8.0.4`) + **FastFurnace** (`8.0.2`) *(sharing `Placebo`)*: Indexed JSON recipe matching plus cached crafting-grid and furnace recipe lookups.
- **Chunk Sending** (`4.1` + `Cupboard`): Spreads out chunk-packet bursts on login, Waystones teleports, and dimension transfers.
- **Packet Fixer** (`3.3.2`): Prevents oversized NBT/recipe/quest packet kicks (`DecoderException`) on 150–220 mod co-op servers.
- **Let Me Despawn** (`1.26.11.1` + `Almanac Lib` + `DungeonConfig`): Lets mobs holding picked-up items despawn properly instead of leaking entity ticks.
- **Alternate Current** (`1.7.0`): Fast, lag-free redstone dust updates.
- **AllTheLeaks** (`1.1.6`): Patches vanilla/Forge/modded memory leaks across long sessions and dimension hops.
- **Clumps** (`12.0.0.4`): Merges XP orbs near mob farms and bosses.
- **spark** (`1.10.53`): Live TPS/FPS profiler (`/spark profiler --timeout 30`, `/sparkc profiler --timeout 30`).

### Client Visual, Audio, UI & Optional Packs (`side = "client"` unless noted)
- **Audio:** **AmbientSounds 6** (reuses `CreativeCore`), **Cool Rain Reforged**, **Sound Physics Remastered** (cave reverb & wall occlusion), and **Presence Footsteps** (material-aware footsteps).
- **Atmosphere, Sky & Particles:** **ATMOSPHERICS** (`2.6.8.1`, replaces Better Clouds Reforged; Story Mode Clouds enabled cleanly via `embeddium-mixins.properties` + custom 261-biome `Synota Frontier` fog/sky/haze preset in `config/ambientfog/biome_fog.json`), **Particular Reforged** (`1.6.1`), **Visuality: Reforged** (`2.2.0`), **Explosive Enhancement: Reforged** (`1.1.0` official client-only JAR), **Wakes Reforged** (`1.4.1`, user-approved one-off `side = "both"` exception for Forge SimpleChannel handshake; client-toggleable), **Weather Glass** (`0.6.2`, pre-configured in `weatherglass.properties`), **Biome Particle Weather** (`4.1.0`), and **Distant Horizons** *(OFF by default)*.
- **Entities, Camera & UI:** **`[ETF]` Entity Texture Features** (`7.2.7`) + **`[EMF]` Entity Model Features** (`3.3.12`), **Blur (Forge)** (`3.1.1`, bundles Satin Forge via Jar-in-Jar; excludes Chat, Oculus, and ATMOSPHERICS editor screens in `config/blur-client.toml`), **Improved Inventory Tabs** (`1.5.0`, pure client, Curios-aware), **Undertale Death Screen** (`1.3.3`, client-only `DeathScreen` mixin), **Diorama** (`0.11.0`, 3D tabletop minimap + FTB Chunks claim overlay), **Cinematic Zoom** (`1.3.8`), **Absolute Afk Cinema** (`1.8.6`), **Legendary Tooltips** *(+ `Iceberg` & `Prism`)*, and **Chat Heads** (`0.15.7`). *(Lightman's duplicate bottom-left wallet HUD is hidden via `config/lightmanscurrency-client.txt`.)*
- **Resource Packs:** **Fresh Animations** (`1.11.2`, vanilla mobs only — no Player extension so Epic Fight stays untouched), **Crops 3D Reforged**, **Motschen's Better Leaves** *(toggle freely in Options → Resource Packs)*.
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
- **Server Safety:** All visual, audio, shader, HUD, and client-rendering mods are flagged `side = "client"` and must **never** be copied to a dedicated server's `mods/` folder — with **one explicit exception**: `wakes-reforged` (`wakes-1.20.1-Forge-1.4.1.jar`, `side = "both"`) is server-safe and required on dedicated servers because its Forge `SimpleChannel` handshake validates both sides (rendering remains guarded behind `Dist.CLIENT`).
- **Server Distances (`server.properties`):** `view-distance=10`, `simulation-distance=8` (gives players smooth exploration alongside Terralith + Tectonic + ServerCore while keeping TPS locked at 20).
- **Profiling Lag:** Run `/spark tps` and `/spark profiler --timeout 30` in server console to pinpoint entity/chunk hotspots.

---

## 4. Known Compatibility Notes & Quick Fixes

1. **Preserved Stability Hotfixes (Do Not Revert):**
   - `config/badoptimizations.txt`: Keep `enable_entity_flag_caching: false`, `enable_sky_angle_caching_in_worldrenderer: false`, and `enable_sky_color_caching: false` for **Epic Fight 20.15.2**, **Citadel 2.6.3**, **Serene Seasons**, and **ATMOSPHERICS** sky stability.
   - `config/embeddium-options.json`: Keep `use_advanced_staging_buffers: false` (prevents Apple Silicon / iGPU buffer corruption).
   - `config/embeddium-mixins.properties`: Keep `mixin.features.render.world.clouds=false` so **ATMOSPHERICS Story Mode Clouds** render cleanly on first launch without fighting Embeddium's cloud override.
   - `config/DistantHorizons.toml`: Keep `_version = 5`, `rendererMode = "DISABLED"`, `generatorPlan = "DISABLED"` so low-end PCs and macOS clients boot safely with zero LOD overhead.
   - `config/fml.toml`: Keep `earlyWindowControl = false` (prevents macOS OpenGL early-window crashes).
2. **Distant Horizons + Shaders (Oculus 1.8.0):**
   - Both bundled shaders (**MakeUp - Ultra Fast** and **Complementary Unbound**) support Distant Horizons. If distant terrain looks washed out or foggy when shaders are ON, open **Shader Pack Settings → Distant Horizons** inside Oculus and verify DH compatibility is enabled.
   - Keep **Distant Generation = OFF** on multiplayer co-op servers (or low-end single-player PCs) so DH only caches chunks you actually explore rather than maxing out your CPU.
3. **Phase 3–Wave 2 Visual Watchpoints (Aether, Malum/Lodestone, Diegesis, Weather Glass):**
   - **The Aether Skybox + Shaders:** If a shader pack clashes with The Aether's custom skybox, toggle `"Disables Aether custom skybox"` in `config/aether-client.toml`.
   - **Malum + Lodestone + Shaders:** Lodestone uses custom translucent particle/lighting passes around Spirit Altars & Totems; runs cleanly with shaders OFF, and check Complementary's translucent/particle shader settings if anything looks dim with shaders ON.
   - **Hands-On Delight (`Diegesis`) + Shaders:** `Diegesis` renders in-world 3D cooking overlays on Farmer's Delight stations; verify lighting/depth alongside Oculus shaders during Wave 2/3 playtesting.
   - **Weather Glass + Shaders:** All 19 modded glass packs are pre-enabled in `config/weatherglass.properties` (`glass_mods_off=` empty so no chat prompt appears on join). Certain shader translucency pipelines can draw glass rain/frost dimly; toggle Weather Glass off in config if artifacts appear with shaders active.
4. **Audio Layer Balance (AmbientSounds 6 + Cool Rain Reforged + Sound Physics Remastered + Presence Footsteps):**
   - If rain sounds too loud indoors/outdoors, dial down AmbientSounds' weather layer or Cool Rain's volume slider in-game.
   - On older dual/quad-core CPUs, lowering Sound Physics' ray count (or toggling acoustic reverb off) recovers CPU headroom in huge caves.
5. **FastWorkbench + Polymorph & ServerCore + Radium:**
   - `Polymorph 0.49.11` natively supports `FastWorkbench 8.0.4`; if a recipe-conflict switch button ever fails to appear on a crafting table, report the recipe ID so we can test `fastworkbench.cfg` settings.
   - `ServerCore` and `Radium Re-Reforged` complement each other; check `logs/latest.log` for any forced mixin disable notice and run `/spark tps` if late-game factories spike tick times.
