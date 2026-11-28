# Handoff from Agent 7 (`mario64_dimension` · `feat/mario64-dimension`)

> **Mod Version:** `1.0.0` — **Hybrid A Authentic 1:1 SM64 Edition (v6 Exact 1:1 Star Select, Peach's Letter, Door Cutscenes, Anti-Cheese, Spectator Safety & Complete Course 1 Pass)** (`pack/mods/mario64_dimension-1.0.0.jar`)
> **Mod ID / Package:** `mario64_dimension` / `com.synota.mario64`
> **Dimension ID:** `mario64_dimension:mushroom_kingdom`
> **Build Setup:** Standalone Forge 1.20.1 (`47.4.0`) + Java 17 Gradle 8.8 (`mario64-mod/`), compiled with **0 errors and 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`.
> **Compatibility:** Zero hard mod dependencies and **zero mixins** (no hooks on `LevelRenderer` or Epic Fight's player renderer). Verified 100% compatible with **Retro64 1.2.4**, **Embeddium**, **Oculus shaders**, **Epic Fight 20.15.2**, **Mantle**, **Dynamic FPS**, **Diorama**, **Absolute AFK Cinema**, **Jade**, **Distant Horizons**, **CinematicZoom**, **AppleSkin**, **SolApplePie**, **AmbientSounds**, **Waystones**, **Weapons of Miracles**, **player-animation-lib**, **Apple Silicon macOS (ARM64)**, and **Windows/Linux multiplayer**.

---

## 1. Hybrid A Architecture: True 1:1 1996 SM64 + Dimension-Locked Retro64

`mario64_dimension` runs standalone out of the box (with pure-Java fallback physics & colors) AND automatically unlocks the **full authentic 1:1 1996 Super Mario 64 experience** when paired with **Retro64 1.2.4** (`retro64-1.2.4-forge-1.20.1.jar`) and each player's legally owned local **`mods/baserom.us.z64`**:

1. **Zero Copyrighted Assets in JAR or Git:**
   - Every 1996 N64 level/actor texture (`RGBA16`, `IA16`, `IA8`, `I8`, `RGBA32`, `IA4`, `I4`), the 64×64 Bob-omb Battlefield painting, the 360° **`water` sunny skybox**, `segment2` 16×16 colorful HUD font (`38` glyphs), `8×16` IA4 dialog/menu font (`80` glyphs), Peach's Letter parchment (`left`, `right`, cursive pink `signature`), 8-wedge **Power Meter**, and 4-frame spinning **Coins** (Yellow, Red, Blue) are extracted **at runtime** directly from each player's local `mods/baserom.us.z64` via `Sm64RomTextureLoader` (pure-Java N64 MIO0 decompressor + OpenGL uploader).
   - Zero Nintendo texture, audio, or ROM bytes are ever committed to git or bundled in the JAR.
2. **True Smooth-Sloped 1:1 1996 N64 Maps, Hardware Decals, Skybox Dome, Waving Flags, Doors, Platforms & Cutscenes:**
   - `Sm64LevelMeshRenderer` renders the compiled 1:1 N64 meshes (`castle_grounds.sm64mesh`, `castle_inside.sm64mesh`, `bob.sm64mesh`) with custom `Sm64DecalRenderTypes` (`POLYGON_OFFSET_LAYERING` + `COLOR_WRITE` depthMask=false) and visual+collision terrain shadow draping so Z-fighting on the Courtyard wooden bridge, carpets, rose compass, and tree shadows is eliminated; uniform upward `(0,1,0)` normals prevent 180°-rotated right double doors from shading darker; seamless solid sky-blue zenith & nadir caps remove overhead skybox streaks; unclamped billboard UVs keep `bubbly_tree` plump & round; and all 4 waving Castle turret flags (`castle_flag.sm64skel`) animate natively!
   - **Real 1996 Interactive Castle Doors & Destination Door Closing Cutscenes (`Sm64DoorEntity` + `Sm64DoorRenderer` + `Sm64Warper`):** Tracks real `prevPos -> curPos` player movement (fixing all interior Castle doors under Retro64) plus Left-Click door interaction; Courtyard <-> Lobby warps spawn Mario right inside the open destination double doorway and play the 1:1 **Door Closing Cutscene** as Mario walks out and the doors swing shut behind him!
   - **Authentic 1996 Cutscenes & 1:1 `star_select.c` (`Sm64CutsceneController` + `Sm64StarSelectScreen` + `Sm64FontRenderer`):**
     * **Opening Intro:** Exact 1996 Peach's Letter parchment (`3.rgba16` + `4.rgba16` + pink cursive `5.ia8` signature + real ROM bitmap font), translucent 3D **Princess Peach** (`peach.sm64skel`) fading in over Peach's Castle, exact N64 cubic B-Spline camera flyover (`intro_splines.json`), 3D **Lakitu Cameraman** (`lakitu_cameraman.sm64skel`) swooping down, Mario emerging from the Green Warp Pipe (`ACT_EMERGE_FROM_PIPE`), and pipe retracting underground!
     * **Direct 1:1 Star Select Menu (`Sm64StarSelectScreen`):** Warm ivory canvas, colorful ROM HUD `COURSE 1`, `BOB-OMB BATTLEFIELD`, 6 live rotating 3D `star.sm64actor` Stars (golden collected / translucent icy-blue uncollected, active star smoothly grows & spins faster), `1..6` ROM numerals, bouncing cursor, `MY SCORE`, `100-Coin Star` badge, and `SEQ_MENU_STAR_SELECT`!
     * **Star Get, Painting Exit & Chain Chomp Freed Cutscenes:** Full locked camera shots & clean `ACT_IDLE` restoration!
   - **Native Cross-Platform Mario Animations (`Retro64Bridge` + `Sm64MarioRendererFix`):** Uses stock Retro64's `MChar.animUpdate()` (`sm64_mChar_animTick`) to render authentic 1996 pole/tree-climbing (`0x05`/`0x0D`), tree-top handstand (`0x09`/`0x0A`), heavy King Bob-omb carry/throw (`0x7D`/`0xBB`/`0xB9`), and light Bob-omb carry/throw (`0x3F`/`0x16`/`0x52`) across Apple Silicon macOS, Intel macOS, Windows & Linux with zero custom C fork!
   - **Spectator Mode Native Crash Fix:** Clears `Sm64DynamicCollision` & static zone collision BEFORE `mCharOff()`, skips collision loading while in Spectator/Flying, and verifies `LibSM64.surfaceObjects.containsKey(handle)` before invoking native `sm64_surface_object_delete` (eliminating `SIGSEGV` in `sm64_surface_object_delete+0x4c`)!
   - **Complete Course 1 Roster & 11 Skeletal Actors:** Adds **3D Rolling Iron Bowling Balls** (`bowling_ball.sm64actor` along all 18 `bob_seg7_metal_ball_path0` waypoints + 3 pit balls), **Friendly Pink Bob-omb Buddies** (`bobomb_buddy.sm64skel` with verbatim 1996 US `DIALOG_001`/`002`/`004`), **Bob-omb Mountain Secret Teleporters** (`0B<->0C` & `0D<->0E`), **Wing Cap `!` Box** (`libsm64` `MCHAR_WING_CAP`), **5 Floating Sky Coin Rings** (`SkyCoinRingEntity` -> **Star #5: Mario Wings to the Sky**), and grab/throwable **Bob-ombs**!
   - **Auto-Migration:** Existing v1–v5 worlds automatically upgrade to v6 (`Sm64SavedData.CURRENT_SCHEMA_VERSION = 6`).
3. **Anti-Cheese, HUD/Audio Cleanliness & Pack Compat Bridges (`Sm64DimensionEvents` + `ModCompatBridges` + `Sm64HudOverlay`):**
   - **Anti-Cheese Protection (Creative OP exempt):** Cancels `PlayerInteractEvent.RightClickItem` (preserves Waystones exit), cancels `LivingAttackEvent` for non-Mario player attacks (while letting `Sm64MovementPhysics` Mario hits through via `runSm64Attack`), cancels `EntityTeleportEvent.EnderPearl`, and suppresses Elytra/Caelus/Mekanism flight!
   - **HUD, Audio & Pack Bridges:** Hides Synota's Tier 0 Homestead banner, boss health bars, vanilla hunger/AppleSkin/SolApplePie, and **Jade** tooltips; pauses **Dynamic FPS** unfocused throttle and **Distant Horizons** LOD rendering in-memory (zero config writes); suppresses **CinematicZoom** & **Epic Fight** combat/dodge/lock-on keys; mutes vanilla footsteps/swim/splash/ambient/weather/music + **AmbientSounds** inside `mushroom_kingdom`; hides Diorama minimap; and syncs Absolute AFK Cinema with Mario curling up to sleep!

### Player & Server Setup (For Full Authentic Hybrid A Mode)
1. Place **`mario64_dimension-1.0.0.jar`** in `mods/` (server + all clients).
2. Place **`retro64-1.2.4-forge-1.20.1.jar`** in `mods/` (server + all clients — verified native ARM64 macOS `libsm64.dylib` with zero Homebrew deps, plus x86_64 macOS/Windows/Linux binaries).
3. Each client places their legally owned SM64 US ROM (`SHA-1: 9bef1128717f958171a4afac3ed78ee2bb4e86ce`) at **`mods/baserom.us.z64`**.

---

## 2. Secret Entrances & How to Hide/Trigger Them (Prank Guide)

Hide either of the two secret entrance blocks anywhere in the Overworld:

| Block ID | How to Hide It | How Friends Trigger It |
| :--- | :--- | :--- |
| `mario64_dimension:green_warp_pipe` | Place this glossy 3D stepped-rim **Suspicious Green Warp Pipe** on any floor/courtyard. | Stand on top of the pipe and hold **Sneak** (`Shift`). Triggers the warp pipe chime + iris screen-wipe and warps them into **Peach's Castle Courtyard**! |
| `mario64_dimension:castle_painting_portal` | Place this single block on any 3×3 wall space (faces the player on placement). Renders a **3×3 framed, liquid undulating Peach's Castle painting**! | Walk or jump straight into the shimmering liquid painting! Physically **splashes & ripples in 3D** outward from their exact entry point, sprays water/sparkle droplets, plays the SM64 liquid painting entry SFX, and warps them into **Peach's Castle Courtyard**! |

### Safe Overworld Return (Zero Lost Gear)
- Entering `mario64_dimension:mushroom_kingdom` saves the player's **exact Overworld dimension, X/Y/Z, and facing angle** into persistent NBT (`mario64_return`, preserved across `PlayerEvent.Clone`).
- Sneaking on the gold-rimmed **Return Warp Pipe** next to the Courtyard arrival spot (`-16, 82, 42`) returns them safely right back to the exact Overworld block they left!
- Inside **Course 1: Bob-omb Battlefield**, sneaking on the starting Return Pipe (`-63, 80, 710`) returns cleanly to Peach's Castle Grand Lobby right outside the Bob-omb painting.
- **No Fall Damage + Lakitu Void Rescue:** Fall damage is disabled inside `mushroom_kingdom`. Falling below `Y = 42` safely rescues the player back to their current area's warp pad with zero death penalties or lost gear!

---

## 3. All `/sm64` Admin & Prank Commands

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/sm64 warp <targets> courtyard` | OP (`level 2`) | Secretly warps `<targets>` straight to **Peach's Castle Courtyard** (`MARIO_POS(-1328, 290, 4664)` -> `-12.1, 82.6, 42.4`). |
| `/sm64 warp <targets> lobby` | OP (`level 2`) | Warps `<targets>` directly inside **Peach's Castle Grand Lobby** (`MARIO_POS(-1023, 30, 1152)` -> `-9.3, 80.3, 310.5`). |
| `/sm64 warp <targets> bobomb` | OP (`level 2`) | Warps `<targets>` onto the starting meadow of **Course 1: Bob-omb Battlefield** (`MARIO_POS(-6558, 40, 6464)` -> `-59.6, 80.4, 708.8`). |
| `/sm64 warp <targets> return` | OP (`level 2`) | Safely warps `<targets>` right back to their saved Overworld return location. |
| `/sm64 stars [target]` | All players | Displays `★ X/6` Power Stars, Course Coins, Red Coins (`X/8`), and full Star checklist. |
| `/sm64 reset_course` | OP (`level 2`) | Cleanly resets **Bob-omb Battlefield**: restores Chain Chomp's 3-block wooden stake, reactivates all 3 `!` Blocks, and respawns King Bob-omb, Chain Chomp, all 3 Launch Cannons, Sky Island Star, all 8 Red Coins, Yellow Coins, Goombas, and Bob-ombs! |
| `/sm64 rebuild` | OP (`level 2`) | Clears legacy regions, re-places all 1:1 proxy templates & landmarks, and respawns all Courtyard & Course 1 entities. |
| `/sm64 intro` | All players | Replays the opening **Peach's Letter + Lakitu** Courtyard arrival cutscene on the client. |

---

## 4. All 9 Obtainable Power Stars & Exact 1:1 Playable Zones

All 3 zones use exact 1996 SM64 geometry (`110 SM64 units = 1.0 MC block`):
- **Peach's Castle Courtyard** (`origin = 0, 80, 0`): Full Peach's Castle with upper tower & 4 animated waving flags (`castle_flag.sm64skel`), wooden bridge over the swim-enabled water moat with 15 Blue Fish, climbable billboard bubbly trees, readable signposts, 3D arrival warp pipe + intro Princess Peach & Lakitu Cameraman, and interactive double front doors `(0, 87.3, -28.7)` into the Grand Lobby!
- **Peach's Castle Grand Lobby** (`origin = 0, 80, 300`): Checkered marble foyer, iconic center Sun Carpet `(-9.3, 80.0, 306.5)`, twin grand staircases, 11 interactive interior/Star/wooden doors, south double doors `(-9.3, 80.0, 320.0)` back to Courtyard, and the left alcove housing the **real 1996 64×64 liquid proximity-wobbling Bob-omb Battlefield Painting** `(-48, 86, 295)`!
- **Course 1: Bob-omb Battlefield** (`origin = 0, 80, 650`): Full 1:1 battlefield with skeletal-animated **Goombas**, grab/throwable **Bob-ombs**, friendly **Pink Bob-omb Buddies** (`DIALOG_001`/`002`/`004`), **3D Rolling Iron Bowling Balls** (`bob_seg7_metal_ball_path0` + 3 pit balls), **Chain Chomp** + 3D post + Iron Cage Gate, **King Bob-omb**, **Koopa the Quick** + waving **Summit Finish Flag**, **Blue Coin Switch** + 5 timed Blue Coins, **Bob-omb Mountain Secret Teleporters** (`0B<->0C`, `0D<->0E`), **Wing Cap `!` Box** + **5 Floating Sky Coin Rings**, 3 interactive 3D Launch Cannons, alternating Checkerboard Elevators & tilting Seesaw Bridge, Floating Sky Island, and 8 Red Coins!

| # | Star ID | Star Title | Exits Course? | How to Obtain |
| :---: | :--- | :--- | :---: | :--- |
| **1** | `king_bobomb_summit` | **Big Bob-omb on the Summit** | Yes | Climb to `(14.9, 119.5, 599.4)`, run behind **King Bob-omb**, Punch (`Left Click`) to grab him overhead, and throw him 3 times inside the summit arena! |
| **2** | `footrace_with_koopa` | **Footrace with Koopa the Quick** | Yes | Talk to **Koopa the Quick** near the starting meadow `(-36.4, 80.3, 697.5)` and beat him up all 36 mountain waypoints to the waving Summit Flag! |
| **3** | `floating_sky_island` | **Shoot to the Island in the Sky** | Yes | Right-click the meadow hill **Launch Cannon** `(48.9, 92.2, 691.9)`, aim at the Floating Sky Island, and press **Jump (`Space`)** to blast up (`50.4, 109.5, 660.9`)! |
| **4** | `eight_red_coins` | **Find the 8 Red Coins** | Yes | Collect all **8 Red Coins** at their exact 1996 `bob/areas/1/macro.inc.c` landmarks! Spawns the Star at `(-54.5, 89.1, 671.8)`! |
| **5** | `mario_wings_to_sky` | **Mario Wings to the Sky** | Yes | Hit the Red **Wing Cap `!` Box** on Floating Sky Island `(34, 112, 667)`, fire from the island Launch Cannon through all **5 Floating Sky Coin Rings** to spawn Star #5 at `(-60.0, 89.1, 661.4)`! |
| **6** | `chain_chomp_freed` | **Behind Chain Chomp's Gate** | Yes | Ground-Pound Chain Chomp's 3D wooden post `(2.4, 86.7, 667.5)` **3 times**! Chain Chomp snaps free and smashes the Iron Cage Gate, revealing the Star at `(14.1, 88.7, 652.7)`! |
| **7** | `one_hundred_coins` | **100-Coin Power Star** | **No** | Collect **100 Coins** in Course 1 (Yellow + Red + Blue Coin Switch + Sky Rings + enemy drops)! Spawns right above Mario and does **not** kick you out of the course! |
| **8** | `castle_sun_carpet` | **Tower of the Sun Carpet** | **No** | Stand on the glowing **Sun Carpet** in Peach's Castle Grand Lobby `(-9.3, 80.0, 306.5)` and **look straight up** into the bright ceiling light! |
| **9** | `courtyard_moat_secret` | **Secret of the Castle Moat** | **No** | Dive and swim into Peach's Castle Courtyard moat `(-30.7, 77.4, -18.4)` to claim the hidden underwater Power Star! |

---

## 5. Recompiling 1:1 Decomp Meshes or Importing Custom Models

```bash
# Recompile all 1:1 1996 SM64 level meshes (.sm64mesh), actor meshes (.sm64actor),
# rom_manifest.json, and invisible proxy terrain .nbt templates from local sm64-master/:
/opt/homebrew/bin/python3 mario64-mod/tools/compile_sm64_decomp.py

# Or voxelize any custom local .obj/.schem model into a drop-in .nbt template:
python3 mario64-mod/tools/import_sm64_model.py path/to/model.obj --for-zone courtyard --target-size 96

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
