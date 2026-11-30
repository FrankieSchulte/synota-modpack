# Handoff from Agent 7 (`mario64_dimension` · `feat/mario64-dimension`)

> **Mod Version:** `1.0.0` — **Hybrid A Authentic 1:1 SM64 Edition (v8 Complete 1:1 Visual, Physics, Cutscene & ROM Particle Polish)** (`pack/mods/mario64_dimension-1.0.0.jar`)
> **Mod ID / Package:** `mario64_dimension` / `com.synota.mario64`
> **Dimension ID:** `mario64_dimension:mushroom_kingdom`
> **Build Setup:** Standalone Forge 1.20.1 (`47.4.0`) + Java 17 Gradle 8.8 (`mario64-mod/`), compiled with **0 errors and 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`.
> **Compatibility:** Zero hard mod dependencies and **zero mixins** (no hooks on `LevelRenderer` or Epic Fight's player renderer). Verified 100% compatible with **Retro64 1.2.4**, **Embeddium**, **Oculus shaders**, **Epic Fight 20.15.2**, **Mantle**, **Dynamic FPS**, **Diorama**, **Absolute AFK Cinema**, **Jade**, **Distant Horizons**, **CinematicZoom**, **AppleSkin**, **SolApplePie**, **AmbientSounds**, **Waystones**, **Weapons of Miracles**, **player-animation-lib**, **Apple Silicon macOS (ARM64)**, and **Windows/Linux multiplayer**.

---

## 1. Hybrid A Architecture: True 1:1 1996 SM64 + Multi-Course 2D Stage Engine

`mario64_dimension` runs standalone out of the box (with pure-Java fallback physics & colors) AND automatically unlocks the **full authentic 1:1 1996 Super Mario 64 experience** when paired with **Retro64 1.2.4** (`retro64-1.2.4-forge-1.20.1.jar`) and each player's legally owned local **`mods/baserom.us.z64`**:

1. **Zero Copyrighted Assets in JAR or Git:**
   - Every 1996 N64 level/actor texture (`RGBA16`, `IA16`, `IA8`, `I8`, `RGBA32`, `IA4`, `I4`), **all 14 Castle paintings** (`bob`, `ccm`, `ddd`, `hmc`, `jrb`, `lll`, `sl`, `ssl`, `thi_huge`, `thi_tiny`, `ttc`, `ttm`, `wdw`, `wf`), **all 10 360° N64 skyboxes** (`bbh`, `bidw`, `bitfs`, `bits`, `ccm`, `cloud_floor`, `clouds`, `ssl`, `water`, `wdw`), **all 7 original particle spritesheets** (`sparkle`, `walk_smoke`, `stomp_smoke`, `explosion`, `flame`, `water_splash`, `water_bubble`), `segment2` 16×16 colorful HUD font (`38` glyphs), crisp **`8×16` IA4** dialog/menu font (`80` glyphs), Peach's Letter parchment (`left`, `right`, cursive pink `signature`), 8-wedge **Power Meter**, and 4-frame spinning **Coins** (Yellow, Red, Blue) are extracted **at runtime** directly from each player's local `mods/baserom.us.z64` via `Sm64RomTextureLoader`.
   - Zero Nintendo texture, audio, or ROM bytes are ever committed to git or bundled in the JAR.
2. **Multi-Course 2D Grid Architecture (Built for All 30+ SM64 Stages):**
   - **Data-Driven 2D Grid Stage Registry (`Sm64StageRegistry`):** Replaces 1D Z-band slicing with 2D stage cells (`courtyard`, `lobby`, `bob`, `totwc` at `(512, 80, 0)`, expandable to all 15 main courses + Bowser/Cap/Secret stages) with an expanded `6000×6000` world border, per-stage skybox, BGM, death plane, and Grand Lobby return coordinates.
   - **Lazy On-Demand Placement + LRU Mesh Cache (`Sm64StructurePlacer` + `Sm64BinaryMesh`):** Stages place their invisible proxy `.nbt` & entities only on first visit (`placedStages`), and client level geometry stays bounded with a 4-stage LRU `LEVEL_CACHE`.
   - **Generalized Paintings, Parameterized Star Select & Act-Specific Spawning:** `PaintingPortalBlockEntity` / `PaintingPortalRenderer` support all 14 Castle paintings; `Sm64StarSelectScreen(courseId)` shows live 3D rotating stars + real per-course `MY SCORE` Coin High Score; Course 1 spawns **King Bob-omb on Act 1** and **Koopa the Quick + Finish Flag on Act 2** (just like 1996 SM64!).
   - **Native Water/Gas & Surface Types (`Retro64Bridge`):** Syncs stage `WaterBox` volumes via native `sm64_mChar_set_water_level` / `sm64_mChar_set_gas_level` and preserves lava (`0x0001`), quicksand (`0x0021..0x0027`), ice/hard slippery (`0x0035..0x0037`), hangable (`0x0005`), and vertical wind (`0x0038`) surface types.
   - **Dedicated-Server-Safe N64 Floor Grounding (`Sm64ServerCollision`):** Pure-Java 4×4 spatial hash floor sampler reads `.sm64mesh` collision triangles on the server so Goombas, Bob-ombs, King Bob-omb, Bob-omb Buddies & Toads glide smoothly on curved N64 slopes.
3. **v7 Co-op Fixes, Tower of the Wing Cap & 1:1 Polish:**
   - **Course-Shared Red Coins (`Sm64SavedData`):** Fixes co-op multiplayer Red Coin split softlocks across all courses (`bob`, `totwc`, and future courses!).
   - **Synchronous Launch Cannon Firing + 1st-Person Barrel Camera + Hatch Lids (`LaunchCannonEntity` + `Retro64Bridge.fireFromCannon` + `Sm64CameraController`):** Cannons start sealed with 3D `cannon_lid.sm64actor` lids until talking to the Pink Cannon Bob-omb Buddy (`DIALOG_004`), aim in 1st-person barrel view, and launch synchronously with `ACT_SHOT_FROM_CANNON` (`0x00880898`).
   - **Live Run Coin Reset + `MY SCORE` + Exact 146+ Course 1 Coins:** Live coins reset cleanly to `0` on course entry/exit while preserving per-course `MY SCORE`; Course 1 spawns all 28 `macro.inc.c` coins, 4 spin-around 5-coin **Wooden Posts** (`WoodenPostEntity`), 3 falling **Water Bomb** spawners (`WaterBombEntity`), 8-coin **Sky Rings**, 8 Red Coins, and 5 Blue Coins.
   - **40-Second Wing Cap Timer & Cap Switch Framework (`CapSwitchEntity` + `totwc`):** Looking straight up on the Grand Lobby Sun Carpet warps Mario soaring (`ACT_FLYING`) straight into **Tower of the Wing Cap (`totwc`)**! Stepping on the Giant Red `!` Switch unlocks Red `!` Cap Blocks across every course, and Wing Cap expires cleanly after 40 seconds with a 5-second flashing warning!
   - **Authentic 1996 Pause Menu (`Sm64PauseScreen`), ROM Font Dialogs, Multiplayer Anim Sync & Lobby Toads:** Press **`[P]`** (or click `"★ SM64 Pause / Exit Course"` on Esc) for the 1996 Pause Menu with `CONTINUE` / `EXIT COURSE`; all Signpost/Buddy/Toad/Door dialog boxes render in 100% ROM bitmap font; `Sm64AnimSyncPacket` syncs tree-climbing, handstands & King Bob-omb/Bob-omb carry/throw animations to all multiplayer friends; and all 3 Grand Lobby **Toads** (`ToadEntity` / `toad.sm64skel`) greet Mario (Toad #2 gifts **Star #10** once you have ≥ 3 Stars!).
   - **Auto-Migration:** Existing v1–v6 worlds automatically upgrade to v7 (`Sm64SavedData.CURRENT_SCHEMA_VERSION = 7`).
4. **v8 1:1 Accuracy & Bug-Fix Pass (19 Fixes + Authentic 1996 ROM Particles):**
   - **Crisp `8×16` IA4 ROM Font Everywhere:** Fixed `menu_font` dimensions (`8×16` instead of `16×8`) so Peach's Letter, Signpost dialogs, Star Select, and Pause Menu text render razor-sharp 1:1.
   - **Full Authentic Opening Intro Cutscene:** Applied exact `camera.c` `180°` XZ reflection + warp-pipe offset (`-1328, 260, 4664`) and `move_point_along_spline` frame-accurate stepping across the full 23-point Lakitu castle flyover, with upright 3D Princess Peach framed over Peach's Castle stained glass.
   - **Courtyard Bridge, Skybox Dome, Doors, Bob-ombs & Koopa Shading:** Separated Courtyard wooden bridge planks (`outside_0900B400`) from tree shadow decals (`outside_0900BC00`); upgraded skybox to a seamless curved multi-ring hemisphere dome extending smoothly to zenith; baked symmetric bright lighting + unrotated world-up normals for doors, flipping platforms, and skeletal actors; compiled `GEO_BILLBOARD` bones at scale `1.0` (matching `mtxf_billboard`) restoring full-size Bob-omb, Bob-omb Buddy, King Bob-omb, and Goomba spheres.
   - **Doors, Star Select & Painting Entry:** Locked Mario's doorway facing angle per-frame (zero sideways door walk); gated auto-open on active movement toward doors + per-player arrival immunity + `stepOut` server spawn (zero Courtyard ↔ Lobby bounce loops); required jumping into course paintings + added a 24-tick painting dive-in splash & ivory fade before Star Select + `C2S_CANCEL_STAR_SELECT` step-away on `Esc`.
   - **Physics, Moving Platforms, Trees, Goombas & Blue Coin Switch:** Fixed `SURFACE_NOISE_DEFAULT` (`0x0029`) & `SURFACE_NOISE_SLIPPERY` (`0x002A`) slope friction; locked tree climbing per render frame (zero `libsm64` gravity fight); ported exact 1996 `seesaw_platform.inc.c` gentle torque (`±0.41°/tick`, thickened deck underside) and full `360°` semicircular `checkerboard_platform.inc.c` conveyor loop synced at exact `partialTick` right before `mCharTick()` (zero standing jitter!); scaled `BlueCoinSwitch` to exact `3.0×` with live top+side N64 collision; added `GROUND_POUND_GRACE_UNTIL` in `Sm64MovementPhysics` + `GoombaEntity.doHurtTarget` so ground-pounding Goombas never hurts Mario.
   - **100% Authentic 1996 SM64 ROM Particle Engine (`Sm64ParticleManager` + `Sm64ParticlePacket`):** Replaced all vanilla Minecraft particles inside Mushroom Kingdom with camera-facing N64 ROM spritesheets decoded at runtime (`sparkle`, `walk_smoke`, `stomp_smoke`, `explosion`, `flame`, `water_splash`, `water_bubble`).
5. **Wave 8 Playtest Readiness Polish:**
   - **Zero Boot Attribute Error Spam (`ModEntities`):** Audited all 24 registered `EntityType`s; switched non-`LivingEntity` ambient/NPC entities (`BLUE_FISH`, `BOBOMB_BUDDY`, `TOAD`) to `MobCategory.MISC` while verifying all 5 `LivingEntity`/`Mob` subclasses (`GOOMBA`, `BOB_OMB`, `CHAIN_CHOMP`, `KING_BOB_OMB`, `KOOPA_QUICK`) register attributes in `EntityAttributeCreationEvent`.
   - **Live Minecraft Master & Music Volume Sync (`Retro64Bridge.syncAudioVolume`):** Fixed two upstream Retro64 audio bugs (`SM64EnvManager.lastVol` starting at `0.0f` while `libsm64` defaulted to `1.0f`, and `updateVol()` ignoring `SoundSource.MUSIC` & pausing on Options screens). SM64 music and SFX now respond immediately to Minecraft's **Master** and **Music** sliders (and silence completely when muted, even while paused on the Options screen).

### Player & Server Setup (For Full Authentic Hybrid A Mode)
1. Place **`mario64_dimension-1.0.0.jar`** in `mods/` (server + all clients).
2. Place **`retro64-1.2.4-forge-1.20.1.jar`** in `mods/` (server + all clients — native ARM64/x86_64 macOS, Windows & Linux `libsm64`).
3. Each client places their legally owned SM64 US ROM (`SHA-1: 9bef1128717f958171a4afac3ed78ee2bb4e86ce`) at **`mods/baserom.us.z64`**.

---

## 2. Secret Entrances & Safe Overworld Return

| Block ID | How to Hide It | How Friends Trigger It |
| :--- | :--- | :--- |
| `mario64_dimension:green_warp_pipe` | Place this glossy 3D stepped-rim **Suspicious Green Warp Pipe** on any floor/courtyard. | Stand on top of the pipe and hold **Sneak** (`Shift`) to warp into **Peach's Castle Courtyard**! |
| `mario64_dimension:castle_painting_portal` | Place this single block on any 3×3 wall space (faces the player on placement). Renders a **3×3 framed, liquid undulating painting**! | Walk or jump straight into the shimmering liquid painting to splash through in 3D and warp into **Peach's Castle Courtyard**! |

- Entering `mario64_dimension:mushroom_kingdom` saves exact Overworld coordinates into persistent NBT (`mario64_return`, preserved across `PlayerEvent.Clone`).
- **No Fall Damage + Per-Stage Death Plane Rescue:** Falling below `Y = 42` in Courtyard/Lobby/BoB safely fishes you out with Lakitu (zero lost gear); falling below `Y = 48` in **Tower of the Wing Cap (`totwc`)** drifts you cleanly back onto Peach's Castle Grand Lobby Sun Carpet!

---

## 3. All `/sm64` Admin & Prank Commands

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/sm64 warp <targets> courtyard` | OP (`level 2`) | Secretly warps `<targets>` to **Peach's Castle Courtyard** (`-12.1, 82.6, 42.4`). |
| `/sm64 warp <targets> lobby` | OP (`level 2`) | Warps `<targets>` inside **Peach's Castle Grand Lobby** (`-9.3, 80.3, 310.5`). |
| `/sm64 warp <targets> bobomb` | OP (`level 2`) | Warps `<targets>` onto **Course 1: Bob-omb Battlefield** (`-59.6, 80.4, 708.8`). |
| `/sm64 warp <targets> totwc` | OP (`level 2`) | Warps `<targets>` soaring into **Tower of the Wing Cap** (`474.8, 106.7, 0.0`) with Wing Cap active! |
| `/sm64 warp <targets> return` | OP (`level 2`) | Safely warps `<targets>` back to their saved Overworld return location. |
| `/sm64 stars [target]` | All players | Displays `★ X/10` Power Stars, live Run Coins, Red Coins (`X/8`), and full Star checklist. |
| `/sm64 reset_course` | OP (`level 2`) | Cleanly resets **Bob-omb Battlefield** for the active Act (respawns Act boss/Koopa, Chain Chomp, Cannons, 8 Red Coins, 28 macro coins, 4 Wooden Posts, 3 Water Bombs, Goombas, Bob-ombs). |
| `/sm64 rebuild` | OP (`level 2`) | Rebuilds all 1:1 proxy templates (`courtyard`, `lobby`, `bobomb_battlefield`, `totwc`) and respawns all entities. |
| `/sm64 intro` | All players | Replays the opening **Peach's Letter + Lakitu** Courtyard arrival cutscene on the client. |

---

## 4. All 10 Obtainable Power Stars & Exact 1:1 Playable Stages

All 4 stages use exact 1996 SM64 geometry (`110 SM64 units = 1.0 MC block`) on the 2D Stage Grid:
- **Peach's Castle Courtyard** (`origin = 0, 80, 0`): Full Peach's Castle with 4 animated turret flags, swim-enabled moat with 15 Blue Fish, climbable bubbly trees, signposts, intro cutscene, and double front doors.
- **Peach's Castle Grand Lobby** (`origin = 0, 80, 300`): Checkered foyer, center Sun Carpet gaze-up warp into `totwc`, **3 animated Grand Lobby Toads** (`toad.sm64skel`), 11 interactive doors, and the liquid Bob-omb Battlefield painting.
- **Course 1: Bob-omb Battlefield** (`origin = 0, 80, 650`): Full Act-specific Course 1 with King Bob-omb (Act 1), Koopa the Quick + Finish Flag (Act 2), Chain Chomp + Gate, Checkerboard Elevators, Seesaw Bridge, 3 hatch-sealed Launch Cannons, 3 Pink Bob-omb Buddies, 4 spin-around Wooden Posts, 3 Water Bomb spawners, 5 Sky Coin Rings, Blue Coin Switch, Rolling Iron Bowling Balls, Secret Teleporters, Goombas, Bob-ombs, and 146+ authentic coins.
- **Tower of the Wing Cap (`totwc`)** (`origin = 512, 80, 0`): Full 1996 Wing Cap sky stage with `cloud_floor` skybox, Giant **Red Wing Cap `!` Switch** (`cap_switch_red.sm64actor`), Red `!` Box, 47 sky yellow coins, and 8 floating Red Coins!

| # | Star ID | Star Title | Exits Course? | How to Obtain |
| :---: | :--- | :--- | :---: | :--- |
| **1** | `king_bobomb_summit` | **Big Bob-omb on the Summit** | Yes | Select **Act 1**, climb to `(14.9, 119.5, 599.4)`, grab **King Bob-omb** from behind (`Left Click`), and throw him 3 times inside the summit arena! |
| **2** | `footrace_with_koopa` | **Footrace with Koopa the Quick** | Yes | Select **Act 2**, talk to **Koopa the Quick** `(-36.4, 80.3, 697.5)` and beat him up all 36 mountain waypoints to the waving Summit Flag! |
| **3** | `floating_sky_island` | **Shoot to the Island in the Sky** | Yes | Talk to the Pink Cannon Bob-omb Buddy to open the Cannon Hatch Lids, hop into the hill **Launch Cannon**, aim at the Floating Sky Island, and press **Jump (`Space`)** to blast up! |
| **4** | `eight_red_coins` | **Find the 8 Red Coins** | Yes | Collect all **8 Red Coins** across Course 1 (shared in co-op!) to spawn the Star at `(-54.5, 89.1, 671.8)`! |
| **5** | `mario_wings_to_sky` | **Mario Wings to the Sky** | Yes | Unlock the Red Wing Cap Switch in `totwc`, hit the Floating Sky Island Red `!` Box, and fly through all **5 Floating Sky Coin Rings**! |
| **6** | `chain_chomp_freed` | **Behind Chain Chomp's Gate** | Yes | Ground-Pound Chain Chomp's 3D wooden post **3 times** so Chain Chomp smashes the Iron Cage Gate! |
| **7** | `one_hundred_coins` | **100-Coin Power Star** | **No** | Collect **100 Coins** in a single Course 1 run (146+ coins available!) — spawns right above Mario without exiting the course! |
| **8** | `castle_sun_carpet` | **Tower of the Wing Cap** | Yes | Look straight up on the Grand Lobby Sun Carpet to fly into **`totwc`**, press the Red Wing Cap Switch, and soar through all **8 floating Red Coins**! |
| **9** | `courtyard_moat_secret` | **Secret of the Castle Moat** | **No** | Dive into Peach's Castle Courtyard moat `(-30.7, 77.4, -18.4)` to claim the hidden underwater Power Star! |
| **10** | `toad_lobby_secret` | **Toad's Castle Secret Star** | **No** | Talk to **Lobby Toad #2** near the right alcove (`13.9, 82.8, 304.2`) once you have recovered at least **3 Power Stars**! |

---

## 5. Recompiling 1:1 Decomp Meshes or Building

```bash
# Recompile all 1:1 1996 SM64 level meshes (.sm64mesh), actor meshes (.sm64actor / .sm64skel),
# rom_manifest.json (10 skyboxes + 14 paintings), level_objects.json, and proxy .nbt templates:
/opt/homebrew/bin/python3 mario64-mod/tools/compile_sm64_decomp.py

# Rebuild Forge 1.20.1 JAR & copy to pack/mods/:
cd mario64-mod && ./gradlew --no-daemon build
cp build/libs/mario64_dimension-1.0.0.jar ../pack/mods/mario64_dimension-1.0.0.jar
```

---

## 6. Ownership & Integrator Note
- Files touched strictly within Agent 7 scope:
  1. `mario64-mod/**`
  2. `pack/mods/mario64_dimension-1.0.0.jar`
  3. `docs/handoffs/from_mario64.md`
- `pack/index.toml`, `pack/config/**`, `pack/kubejs/**`, `companion-mod/**`, and `oracle-mod/**` were **not touched**; Main/Integrator should run packwiz refresh on merge. Neither `sm64-master/` nor `baserom.us.z64` is tracked or committed to git.
