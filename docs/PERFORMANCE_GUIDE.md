# Performance & Visual Tuning Guide (NeoForge 1.21.1)

*ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods* (**Minecraft `1.21.1` · NeoForge `21.1.268` · Java 21**) pairs native **Sodium 0.8 + Iris 1.8 + Voxy (via Roxy)** with **Bliss Shaders (Voxy Dev Build)**, **Lithium**, **C2ME**, and **ScalableLux** — delivering ultra-smooth high-distance vistas on flagship hardware (**RTX 3090 24 GB**) while staying fast and stable on mid/low-end friend PCs via automatic hardware presets.

---

## 1. Hardware Presets (Low / Medium / High)

On first boot, `synota_core` auto-detects your GPU, OpenGL capabilities (`4.5+`/`4.6`), CPU threads, and JVM heap to pick **Low / Medium / High** — and players can switch live anytime via **Options → Video Settings → Synota (`Graphics & Tweaks`)**.

| Setting / Mod | **Low** (iGPU / Older GPU / 6 GB RAM) | **Medium** (RTX 2060–3060 / RX 6600 / 8 GB) | **High — RTX 3090 Baseline** (RTX 3070+ / RX 6800+ / 8–10 GB) | Config Path |
| :--- | :--- | :--- | :--- | :--- |
| **Vanilla Render / Sim Distance** | `8` render · `6` sim | `8–10` render · `8` sim | **`10` render** (`160` blocks) · `8–10` sim | `options.txt` |
| **Iris Shaders** | **OFF** *(or MakeUp 9.6b if Voxy OFF)* | **Solas Shader V3.9** *(native Voxy, fast)* | **Bliss Shaders (`Unstable 5609760a`, native Voxy)** *(pre-tuned **Photon v1.4** also bundled for A/B comparison)* | `config/iris.properties` |
| **Iris Shadow Distance** | N/A (`maxShadowRenderDistance=8`) | `maxShadowRenderDistance=8` (`128` blocks) | **`maxShadowRenderDistance=10`** (`shadowDistance=160.0` in Bliss `.txt`) | `config/iris.properties` + shader `.txt` |
| **Voxy LODs (`Roxy + Voxy`)** | `enabled=true`, `sectionRenderDistance=16` (`512` blocks), `subDivisionSize=96`, `ssaoMode="basic"`, `serviceThreads=2` *(or OFF on pre-GL 4.5)* | `sectionRenderDistance=24` (`768` blocks), `subDivisionSize=64`, `ssaoMode="auto"`, `serviceThreads=3` | **`sectionRenderDistance=32`** (`1,024` blocks; RTX 3090 handles `48–64` easily!), `subDivisionSize=64`, `ssaoMode="auto"`, `serviceThreads=4` | `config/voxy-config.json` |
| **Voxy Environmental Fog** | `true` *(when shaders OFF)* | `false` *(shader handles volumetric fog)* | **`false`** *(Bliss volumetric fog + atmospheric scattering)* | `config/voxy-config.json` |
| **Sodium Staging Buffers** | `false` *(safe default)* | `true` *(Windows/Linux discrete GPU)* | **`true`** *(Windows/Linux RTX 3090; always `false` on macOS)* | `config/sodium-options.json` |
| **Particular / Subtle Effects / Weather Glass** | Trimmed ambient effects (`fireflies`/`fallingLeaves`/`rainRipples` OFF) | Full deduplicated effects ON + Particle Culling | Full deduplicated effects ON + Particle Culling | `config/particular-common.toml` + `config/subtle_effects/*.toml` |
| **Sound Physics Remastered** | Tuned (`16` rays × `2` bounces, `96` block cap) or OFF | Tuned (`16` rays × `2` bounces) | Tuned (`16`–`32` rays) | `config/sound_physics_remastered/soundphysics.properties` |
| **ATMOSPHERICS** | **ON** *(307-biome 5-dim preset + Story Mode Clouds when shaders OFF)* | Auto-paused behind shaders by `synota_core` | Auto-paused behind Bliss Shaders by `synota_core` | `config/ambientfog/biome_fog.json` |
| **16×16 Default Resource Pack Stack** | **All 4 default `16×16` packs ON** | **All 4 default `16×16` packs ON** *(optional: enable bundled *SPBR* LabPBR below *Reimagined*)* | **All 4 default `16×16` packs ON** *(optional: enable bundled *SPBR* LabPBR below *Reimagined*; keep `POM=false` in Bliss)* | `config/defaultoptions/options.txt` |

### Default `16×16` Resource Pack Stack & Optional LabPBR Notes
- All four default enabled resource packs (`Reimagined_v1.63.7.zip`, `Aether_Regenerated_v1.3.1.zip`, `FreshAnimations_v1.11.2_1.20.zip`, `Reimagined_FA_Patch_v1.10a.zip`) are lightweight **`16×16`** packs with minimal overhead across Low, Medium, and High presets (and `Continuity`, `Motschen's Better Leaves`, and `Crops 3D Reforged` are intentionally omitted to keep `Sodium 0.8.13 + Roxy/Voxy + Iris` chunk-mesh and shadow-pass geometry fast).
- **Do NOT reload resource packs automatically inside preset switching** (reloading triggers a 10–15s freeze). Instead:
  - **Medium/High shader players (Bliss/Solas):** Optionally toggle ON the bundled **`SPBR_Legacy-261030.zip`** LabPBR pack and drag it **BELOW `Reimagined_v1.63.7.zip`** in **Options → Resource Packs** to A/B test wet/metallic surface reflections without overwriting Reimagined's diffuse textures (`POM=false` is pre-pinned in Bliss).

### RTX 3090 (24 GB VRAM) & OpenGL 4.6 Tuning Notes (`VM 115`)
- **Hardware Mesh Shaders:** Voxy `0.2.16-beta` automatically detects `GL_NV_mesh_shader`, `GL_NV_representative_fragment_test`, and `GL_NVX_gpu_memory_info` on NVIDIA RTX GPUs, rendering 1,000–2,000+ block vistas at a tiny fraction of Distant Horizons' CPU/GPU cost.
- **Why Vanilla Render Distance `8–10` + High Voxy Distance Wins:** Keeping vanilla chunk render distance at **`8–10`** (and matching Bliss `shadowDistance=160.0` + `maxShadowRenderDistance=10`) eliminates shadow-pass pop-in and keeps client chunk meshing ultra-fast, while Voxy seamlessly fills everything from `160` blocks out to `1,024–2,048` blocks (`sectionRenderDistance = 32` to `64`).
- **Bliss Halation & Distant Canopy Tuning (v6):** Our pre-tuned `shaderpacks/Bliss-Shader-Unstable-5609760a.zip.txt` ships `shadowDistance=160.0`, `indirect_effect=GTAO`, `VL_RENDERING_RESOLUTION_SCALE=1.00`, `BLOOMY_FOG=0.0`, `BLOOM_STRENGTH=0.5`, `SHARPENING_AMOUNT=10`, `DH_OVERDRAW_PREVENTION=true`, `OVERDRAW_MAX_DISTANCE=48`, `BorderFog=false`, and `VOXY_SCREENSPACE_REFLECTIONS=true` to eliminate half-res cloud/fog silhouette outlines, bloom ringing, and 7-chunk shadow pop-in. Pre-tuned **`photon_v1.4.zip`** (`SHADOW_SSRT_STEPS=14`, `GTAO`, `VL_RENDER_SCALE=1.00`, `shadowDistance=160.0`) is also bundled for direct A/B comparison in Iris Shader Packs.
- **VRAM Headroom:** On a 24 GB RTX 3090 you can comfortably raise Voxy `sectionRenderDistance` to `48`–`64` (`1,536`–`2,048` blocks) and lower `subDivisionSize` from `64` to `32` for razor-sharp distant mountain silhouettes with plenty of VRAM to spare. On 6–8 GB mid-range GPUs, keep `sectionRenderDistance <= 24` and `subDivisionSize = 64`.

---

## 2. Java 21 Generational ZGC & Hardware Allocation

Java 21's **Generational ZGC** (`-XX:+UseZGC -XX:+ZGenerational`) delivers sub-millisecond GC pauses (virtually eliminating micro-stutter on both high-FPS RTX clients and multi-threaded C2ME servers).

### Dedicated Co-op Server (`Proxmox LXC 133` — 12 GB RAM, i5-14400 Cores 8–15, NVMe)
Allocate **10 GB** to the JVM (leaving **2 GB** for Linux page cache, NVMe I/O, C2ME native buffers, and RocksDB/LMDB overhead):

```text
-Xms10G -Xmx10G -XX:+UseZGC -XX:+ZGenerational -XX:+AlwaysPreTouch -XX:+DisableExplicitGC -XX:+UnlockExperimentalVMOptions -XX:+PerfDisableSharedMem
```

- **`server.properties` Recommendations:** `view-distance=10`, `simulation-distance=8`, `network-compression-threshold=256`.
- **Pelican Panel / Firewall Ports:** Expose **TCP `25565`** for Minecraft gameplay AND **UDP `24454`** for **Simple Voice Chat** (`voicechat-server.properties` default port — must be mapped as a UDP allocation in Pelican + Proxmox firewall so proximity voice works cleanly!).
- **Fallback G1GC Flags (if a host restricts ZGC or allocates `< 8 GB`):**
  ```text
  -Xms8G -Xmx8G -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=50 -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:+AlwaysPreTouch -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20 -XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 -XX:InitiatingHeapOccupancyPercent=15 -XX:G1MixedGCLiveThresholdPercent=90 -XX:G1RSetUpdatingPauseTimePercent=5 -XX:SurvivorRatio=32 -XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1
  ```

### Gaming Client (`Windows 11 VM 115` — 8–10 GB MC RAM, i5-14400 Cores 0–11, RTX 3090 24 GB)
Allocate **8–10 GB** in Prism Launcher / CurseForge profile settings (Java 21):

```text
-Xms8G -Xmx10G -XX:+UseZGC -XX:+ZGenerational -XX:+AlwaysPreTouch -XX:+DisableExplicitGC -XX:+PerfDisableSharedMem
```

- **Friend PCs with 6–8 GB RAM allocated:** Use `-Xms6G -Xmx8G -XX:+UseZGC -XX:+ZGenerational -XX:+DisableExplicitGC` (or the fallback G1GC flags above on 6 GB laptops where ZGC's ~15% memory overhead is tighter).
- **Low-RAM Opt-In (6 GB Systems Only):** In `config/modernfix-mixins.properties`, flipping `mixin.perf.dynamic_resources=true` saves ~1–2 GB RAM at the cost of occasional dynamic model quirks with complex modded tools.

---

## 3. Server Chunky Pre-Gen → Voxy Client World-Import Workflow

Because **Voxy is client-side** (storing its compressed LMDB/ZSTD voxel octree locally under `.minecraft/.voxy/saves/<server_id>/`), friends joining a freshly pre-generated multiplayer server will normally only see Voxy LODs for chunks they visit — **unless** you pre-generate once on `LXC 133` and import that world snapshot into Voxy!

> [!NOTE]
> The 1.20.1 Forge startup crash between **Chunky + Distant Horizons** (`IllegalStateException: Chunky is not loaded`) does **not** affect NeoForge 1.21.1 — 1.21.1 drops Distant Horizons completely and uses server-side **Chunky** + client-side **Voxy (Roxy)** with zero cross-mod dependency between them.

### Mandatory Pre-Flight Bloat Check (`CorgiLib 5.0.0.10 + OTYG 5.3.6`)
Before launching a multi-hour full pre-gen, **always run a small 500-block Overworld smoke test first** to verify that `CorgiLib` / `Oh The Trees You'll Grow` (`ohthetreesyoullgrow`) is **not** exhibiting the 1.20.1 `scheduled_random_ticks_v2` exponential duplication bug (which bloated `c.-150.50.mcc` to **`314.67 MB` decompressed** across 54 chunks on our 1.20.1 LXC 133 world!):

1. Start the fresh 1.21.1 world and run a short smoke pre-gen:
   ```text
   /chunky world minecraft:overworld
   /chunky center 0 0
   /chunky radius 500
   /chunky start
   ```
2. Wait for the `r = 500` pass to finish, run `/save-all flush`, then inspect `world/region/` on `LXC 133`:
   ```bash
   ls -lhS world/region/ | head -n 20
   find world/region/ -name "*.mcc" -ls
   ```
   - **Pass criteria:** Zero oversized `.mcc` overflow files and all `.mca` region files remain normal size (typically `2–12 MB` each). Optionally sample 1–2 chunks with an NBT inspector to confirm `scheduled_random_ticks_v2` has no duplicated entries.
   - **If `.mcc` bloat appears:** Pause full pre-gen immediately and check for a newer CorgiLib / OTYG hotfix before generating `r = 5,000–6,000`.

### Recommended Pre-Gen Radii (Tectonic `temperature_scale: 0.25`)
Keeping Tectonic's **`temperature_scale: 0.25`** (with TerraBlender `overworld_region_size = 5`) preserves geographically cohesive climate belts across long Voxy horizons (no deserts bordering glaciers), which means players travel further to experience every biome zone. On 1.20.1, `LXC 133` only pre-generated the Overworld — on 1.21.1, pre-generate **all five primary exploration dimensions** before season launch so Nether/End/Aether/Starlight exploration never stalls TPS:

| Dimension | World ID | Recommended Radius | Notes |
| :--- | :--- | :---: | :--- |
| **Overworld** | `minecraft:overworld` | **`5,000–6,000`** | Covers full `temperature_scale: 0.25` climate arcs + wide Voxy mountain vistas. |
| **The Nether** | `minecraft:the_nether` | **`1,000–1,500`** | Equivalent to `8,000–12,000` Overworld blocks via portal linking. |
| **The End** | `minecraft:the_end` | **`1,500–2,000`** | Covers outer End islands, End cities, and boss structures. |
| **The Aether** | `aether:the_aether` | **`1,000`** | Pre-generates floating islands + Deep Aether dungeons without sky-island lag. |
| **Eternal Starlight** | `eternal_starlight:starlight` | **`1,000`** | Prevents first-entry dimension chunk-gen freezes. |

### Step-by-Step Workflow (Recommended Before Season Launch)
1. **Pre-generate on Proxmox Server (`LXC 133`) with Chunky + C2ME + ScalableLux** *(after passing the `r = 500` CorgiLib/OTYG check above)*:
   ```text
   /chunky world minecraft:overworld
   /chunky center 0 0
   /chunky radius 5500
   /chunky start
   ```
   *(With C2ME + ScalableLux + NVMe on i5-14400 cores 8–15, chunk generation runs dramatically faster than 1.20.1 Forge. Queue the remaining dimensions afterwards using the table radii above: `minecraft:the_nether` `1000–1500`, `minecraft:the_end` `1500–2000`, `aether:the_aether` `1000`, `eternal_starlight:starlight` `1000`.)*
2. **Export a lightweight region snapshot for clients:**
   - Stop the server briefly (or run `/save-off` + `/save-all flush` → copy → `/save-on`).
   - Archive ONLY `world/region/` (and optionally `world/level.dat` + `world/dimensions/aether/the_aether/region/`) into e.g. `synota-overworld-regions.zip` (skipping `entities/`, `poi/`, and `playerdata/` keeps the archive lean).
3. **Import into Voxy on the Client (1-Time Per World):**
   - Join the multiplayer server (so Voxy creates the server's `.voxy/saves/<server_id>/` storage folder) and verify Voxy is enabled in **Video Settings → Voxy**.
   - Run one of Voxy's built-in client import commands:
     - **From a `.zip` archive:** `/voxy import zip <path_to_zip>`
     - **From an extracted `region/` folder:** `/voxy import raw <path_to_region_dir>`
     - **From a local singleplayer world copy in `saves/`:** `/voxy import world <world_name>`
     - **From an existing Distant Horizons SQLite DB:** `/voxy import dh <path_to_dh_sqlite>`
   - Voxy ingests thousands of chunks per second in the background using `serviceThreads`. Once complete, every mountain range, Tectonic `y640` cliff, and landmark out to 1,000–2,000+ blocks is immediately visible!
4. **Even Easier Distribution for Friends:** After importing once on `VM 115`, you can zip your generated `.minecraft/.voxy/saves/<server_id>/` folder (Voxy's ZSTD-compressed LMDB database is *much* smaller than raw `.mca` region files!) and share it so friends simply drop it into `.minecraft/.voxy/saves/` with zero import wait time.
   - *(Optional Future Enhancement: Roxy `0.4.2.1` also supports optional server-side LOD streaming addons like `voxy-server-side` or `voxy-worldgen` if you ever want live server-to-client LOD streaming without manual imports.)*

---

## 4. Distant Horizons Policy & macOS / Pre-OpenGL 4.5 Friends

- **Distant Horizons is dropped from the default pack** in favor of **Roxy `0.4.2.1` + Voxy `0.2.16-beta`** because Voxy is dramatically faster, uses far less CPU/RAM on multiplayer clients, has native Iris + Bliss Unstable support, and avoids DH's SQLite/chunk-gen stutter.
- **OpenGL Requirement:** Voxy requires **OpenGL 4.5+ / 4.6** (`GL45C` Direct State Access + `GL_ARB_sparse_buffer` + `GL_KHR_shader_subgroup` + indirect multi-draw). All modern Windows/Linux NVIDIA (GTX 900+/RTX), AMD (RX 400+), and Intel Arc GPUs support OpenGL 4.6 natively.
- **For Friends on macOS (OpenGL 4.1) or Very Old GPUs:**
  1. **Graceful Safe Fallback (Zero Action Needed):** If Voxy detects an unsupported OpenGL context, it cleanly marks itself unavailable (`Not saving config since voxy is unavalible`) and the client still runs smoothly at vanilla Render Distance `10–12` via Sodium `0.8.13`.
  2. **Apple Silicon macOS (M1/M2/M3/M4) Voxy Option:** Roxy `0.4.1+` supports Apple Silicon via **Zink + KosmicKrisp** — see [Roxy's macOS setup guide](https://github.com/RasaNovum/Roxy/blob/main/Roxy-macOS-compat/setup-guide.md) and always keep `use_advanced_staging_buffers: false` in `config/sodium-options.json`.
  3. **Optional Client Swap to Distant Horizons:** Friends on older pre-OpenGL 4.5 GPUs who still want distant LODs can locally disable/remove `roxy` + `voxy` in their launcher and drop in **Distant Horizons** (NeoForge 1.21.1) — both **Bliss Unstable** and **Solas V3.9** retain Distant Horizons shader passes, and since both Voxy and DH are strictly `side = "client"`, swapping them never affects server compatibility!

---

## 5. Installed NeoForge 1.21.1 Performance & Visual Stack

### Client Rendering, LODs & Shaders (`side = "client"`)
- **Sodium `0.8.13+mc1.21.1`** + **Sodium Extra `0.9.5`** + **Reese's Sodium Options `2.2.6`**: Native NeoForge 1.21.1 rendering engine with granular particle/animation/detail toggles and official Sodium 0.8 Config API.
- **Iris `1.8.14-beta.1+mc1.21.1`**: Native shader pipeline compatible with Sodium 0.8 and Voxy.
- **Roxy `0.4.2.1`** + **Voxy `0.2.16-beta`** (`voxy-0.2.16-beta+1.21.11.jar`) *(+ `Forgified Fabric API 0.116.15+2.3.6+1.21.1`)*: High-speed GPU octree LOD renderer.
- **Bliss Shaders (`Unstable 5609760a` Voxy Dev Build)** + **Solas Shader `V3.9`** *(mid-range Voxy fallback)* + **MakeUp - Ultra Fast `9.6b`** *(budget fallback with Voxy OFF)*.
- **MoreCulling `1.0.11`**: Native Sodium 0.8 leaf, sign, item frame, and block-state face culling (replaces `CullLessLeaves Reforged`).
- **LambDynamicLights `4.8.11+1.21.1`**: Self-contained (runtime JiJ) shader-free dynamic lighting.
- **ImmediatelyFast `1.6.15+1.21.1`**: Batched HUD, text, and map rendering (`experimental_screen_batching=false`, `experimental_sign_text_buffering=false`).
- **EntityCulling `1.12.2`**: Async raytraced entity/BE culling with full boss whitelists + **Mekanism, Productive Metalworks, Oritech, Modern Industrialization, Powah!, Compact Machines, Functional Storage, and FramedBlocks** multiblock/rendered-content BlockEntities whitelisted.
- **BadOptimizations `3.0.1`**: Lightweight client CPU micro-optimizations (`enable_lightmap_caching`, `enable_sky_color_caching`, `enable_sky_angle_caching_in_worldrenderer`, and `enable_entity_flag_caching` all pinned `false`).
- **Dynamic FPS `3.11.4`** + **Model Gap Fix `1.21-1.10`**.

### Worldgen, Chunk Threading, Lighting, RAM & Co-op TPS (`side = "both"`)
- **Lithium `0.15.4+mc1.21.1`**: Official CaffeineMC server & client tick/AI/physics optimizer (replaces Radium).
- **C2ME `0.4.0-alpha.0.124+1.21.1`**: Multi-threaded chunk I/O, chunk generation, and density function compilation (`opts-dfc`, replacing `Noisiumed` to avoid `NoiseChunk` mixin clashes).
- **ScalableLux `0.3.0-alpha.0.8`**: Starlight-derived high-speed lighting engine (C2ME automatically yields its lighting threader to ScalableLux).
- **ModernFix `5.28.0+mc1.21.1`** + **FerriteCore `7.0.3`** + **AllTheLeaks `1.1.16`**: Memory footprint, deduplication, and leak fixes (`ingredientDedupe: false` in `alltheleaks.json` so ModernFix handles ingredient deduplication cleanly).
- **ServerCore `1.5.19+1.21.1`**: Dynamic MSPT scaling (`target-mspt: 35`), spawn-chunk disabling, villager lobotomization, and boss-safe entity activation ranges.
- **Chunky `1.4.23`** + **Structure Layout Optimizer `1.0.13`** *(+ `Resourceful Config 3.0.11`; BoxOctree spatial Jigsaw collision + deduplicated template pools in `config/structure_layout_optimizer.jsonc` — zero mixin conflicts verified across all 336+ JARs)* + **Chunk Sending `4.1`** *(+ `Cupboard 4.2`)* + **Packet Fixer `3.3.1`**.
- **FastSuite `6.0.7`** + **FastWorkbench `9.1.3`** + **FastFurnace `9.0.1`**.
- **Alternate Current `1.9.0`**, **Let Me Despawn `1.26.11.1`** *(+ `Almanac Lib 1.26.11.1` + `Dungeon Config 1.26.11.2`)*, **Naturalist Lag Fix `1.0.1`** *(prunes leaked `naturalist$mobParts` whale/shark parts on chunk unload)*, **Clumps `19.0.0.1`**, and **spark `1.10.124`**.

### Visual, Audio, UI & Resource Packs (`side = "client"` except `Celestia: Shooting Stars` `side = "both"`)
- **Audio:** **AmbientSounds 6** (`6.3.11`, 5-dimension Aether/Starlight/Incendium/Nullscape/Overworld audio pack + Cool Rain harmony), **Cool Rain Reforged** (`1.0.2`), **Sound Physics Remastered** (`1.5.2`, `155` JAR-verified modded material acoustics in `reflectivity.properties` & `occlusion.properties`), **Presence Footsteps (NeoForge)** (`1.12.0-beta.1`), **Bad Wither No Cookie - Reloaded** (`3.20.4`), **Ding** (`1.5.0` + `iChunUtil 1.0.3`).
- **Atmosphere & Deduplicated 4-Mod Particle Stack:** **ATMOSPHERICS** (`2.6.5`, 307-biome 5-dimension preset + Story Mode Clouds via `sodium-mixins.properties`), **Celestia: Shooting Stars** (`1.2.4`, `side = "both"` due to multiplayer sync payload), **Particular Reforged** (`1.6.1`), **Subtle Effects** (`1.15.3`, `side = "client"` + Particle Culling enabled, via `Fzzy Config 0.7.7+fix1`), **Cave Dust Rethinking** (`3.4.0`), **Make Bubbles Pop** (`0.4.0-beta.2`), **Explosive Enhancement: Reforged** (`1.2.0`, NeoForge optional payload → `side = "client"` safe!), **Weather Glass** (`0.6.2`, 26 modded glass mods pre-enabled). *(Removed `Visuality: Reforged` — cleanly superseded by the deduplicated Particular + Subtle Effects stack.)*
- **Entities, Camera, Menus, Loot & HUD/UI:** **FancyMenu `3.11.0`** *(+ `Konkrete 1.9.9` + `Melody 1.0.10`; clean native title screen, 1-click `Join Synota's Server`, FileExists-guarded panorama drop-in)*, **Tips `21.1.3`** *(`115` curated Synota 2.0 tips, vanilla tips disabled)*, **Catalogue `1.11.2`** *(wired with `Configured`)*, **Better Advancements `0.4.3.21`**, **YUNG's Menu Tweaks `2.1.2`** *(custom background override disabled)*, **Screenshot Viewer `1.3.4`**, **Seamless `2.3.3`** *(connected double-block outlines)*, **`[ETF]` `7.2.8`** + **`[EMF]` `3.3.15`** + **Fresh Animations `1.11.2`** *(vanilla mobs only)*, **Loot Beams: Refork `3.4.7`** *(+ `Nirvana Library 2.2.0` + `Common Network 1.0.18`; native `#synota:tier_1..5` color beams)*, **Overflowing Bars `21.1.1`**, **Status Effect Bars Reforged `1.0.2`**, **Equipment Compare `1.3.13`** *(Shift-toggle `default_on=false`, `max_comparisons=1`)*, **Item Descriptions `2.8.0`** *(Ctrl-toggle `displayAlways=false`, 42-char wrap)*, **Food Effect Tooltips `1.6.0`**, **Item Highlighter `1.1.11`**, **Immersive UI `0.3.3`** *(reuses `OctoLib 0.6.3.3` via `shatterbyte-lib.pw.toml`)*, **Tiny Item Animations `1.2.1`**, **Smooth Scrolling Reforged `1.1.0`** *(+ `YetAnotherConfigLib 3.8.2`)*, **Cursors Extended (`Minecraft Cursor`) `3.11.3`**, **InvMove `0.9.3`** *(pre-blacklisted across all typing/search screens)*, **Attack Through Grass `2.0.3`**, **Yeetus Experimentus `87.0.0`**, **Beautified Chat `4.0`** *(`overwriteServerChatStyle=false` — preserves Verity & FTB Teams)*, **Chat Animation `1.3.5`**, **Suggestion Tweaker `1.5.2`**, **Mouse Tweaks `2.26.1`**, **More Overlays Updated `1.24.2`**, **Blur+ `6.3.1`** *(bundles MidnightLib JiJ; excludes Iris/ATMOSPHERICS/Celestia screens in `config/blur.json`)*, **Diorama `0.12.0`**, **Improved Inventory Tabs `1.5.0`**, **Undertale Death Screen `1.3.3`**, **Cinematic Zoom `1.3.8`**, **Absolute Afk Cinema `1.8.6`**, **Legendary Tooltips `1.5.5`** *(+ `Iceberg 1.3.2` & `Prism 1.0.11`)*, **Chat Heads `0.15.7`**.
- **Resource Packs (Default Pinned `16×16` Stack + Optional LabPBR):** **Reimagined `v1.63.7`**, **Aether: Regenerated `v1.3.1`**, **Fresh Animations `1.11.2`**, **Reimagined | Fresh Animations Patch `v1.10a`** · *Bundled DISABLED by default:* **SPBR (`SPBR_Legacy-261030.zip`, `16×16` LabPBR)**.

---

## 6. Live Diagnostic Commands
- Server TPS/MSPT: `/spark tps` & `/spark profiler start --timeout 60`
- Client FPS flamegraph: `/sparkc profiler start --timeout 60`
- Heap / Generational ZGC health: `/spark health --memory`
- ServerCore dynamic scaling: `/servercore status` & `/mobcaps`
- Voxy LOD reload / status: `/voxy reload`
