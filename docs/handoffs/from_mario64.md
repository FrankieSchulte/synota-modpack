# Handoff from Agent 7 (`mario64_dimension` · `feat/mario64-dimension`)

> **Mod Version:** `1.0.0` — **Hybrid A Authentic 1:1 SM64 Edition (v5 Exact 1996 Doors, Platforms, Cutscenes & Visual Polish Pass)** (`pack/mods/mario64_dimension-1.0.0.jar`)
> **Mod ID / Package:** `mario64_dimension` / `com.synota.mario64`
> **Dimension ID:** `mario64_dimension:mushroom_kingdom`
> **Build Setup:** Standalone Forge 1.20.1 (`47.4.0`) + Java 17 Gradle 8.8 (`mario64-mod/`), compiled with **0 errors and 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`.
> **Compatibility:** Zero hard mod dependencies and **zero mixins** (no hooks on `LevelRenderer` or Epic Fight's player renderer). Verified 100% compatible with **Retro64 1.2.4**, **Embeddium**, **Oculus shaders**, **Epic Fight 20.15.2**, **Mantle**, **Dynamic FPS**, **Diorama**, **Absolute AFK Cinema**, **Weapons of Miracles**, **player-animation-lib**, **Apple Silicon macOS (ARM64)**, and **Windows/Linux multiplayer**.

---

## 1. Hybrid A Architecture: True 1:1 1996 SM64 + Dimension-Locked Retro64

`mario64_dimension` runs standalone out of the box (with pure-Java fallback physics & colors) AND automatically unlocks the **full authentic 1:1 1996 Super Mario 64 experience** when paired with **Retro64 1.2.4** (`retro64-1.2.4-forge-1.20.1.jar`) and each player's legally owned local **`mods/baserom.us.z64`**:

1. **Zero Copyrighted Assets in JAR or Git:**
   - Every 1996 N64 level/actor texture (`RGBA16`, `IA16`, `IA8`, `I8`, `RGBA32`, `IA4`, `I4`), the 64×64 Bob-omb Battlefield painting, the 360° **`water` sunny skybox**, `segment2` 16×16 HUD glyphs/icons, 8-wedge **Power Meter**, and 4-frame spinning **Coins** (Yellow, Red, Blue) are extracted **at runtime** directly from each player's local `mods/baserom.us.z64` via `Sm64RomTextureLoader` (pure-Java N64 MIO0 decompressor + OpenGL uploader).
   - Zero Nintendo texture, audio, or ROM bytes are ever committed to git or bundled in the JAR.
2. **True Smooth-Sloped 1:1 1996 N64 Maps, Hardware Decals, Doors, Platforms, Cutscenes & Lakitu Camera:**
   - `Sm64LevelMeshRenderer` renders the compiled 1:1 N64 meshes (`castle_grounds.sm64mesh` with real `texture_waterbox_water` moat water, `castle_inside.sm64mesh` with true `alpha=100` translucent `G_CC_SHADEFADEA` glass windows & dark indoor stone backdrop, `bob.sm64mesh`), hardware `glPolygonOffset` (`LAYER_OPAQUE_DECAL` / `LAYER_TRANSPARENT_DECAL`) matching N64 `ZMODE_DEC` to eliminate bridge/carpet/shadow Z-fighting, N64 `+0.5` texel alignment + edge clamping, 360° 1996 sunny skybox (`AFTER_SKY`), camera-facing billboard bubbly trees (`GEO_BILLBOARD`), grounded wooden signposts, and the opening-cutscene retracting Green Warp Pipe — 100% Embeddium & Oculus shader safe!
   - **No Minecraft Clouds & No Underwater Fog (`Sm64DimensionEffects`):** Custom `DimensionSpecialEffects` (`mario64_dimension:mushroom_kingdom`) suppresses Minecraft blocky clouds, murky underwater fog, and underwater tint overlay, while Mario emits rising underwater bubbles (`ACT_GROUP_SUBMERGED`) and 15 schooling **Blue Fish** (`blue_fish.sm64skel`) swim through Peach's Castle moat!
   - **Dynamic Moving N64 Collision & Course 1 Platforms (`Sm64DynamicCollision`):** Live moving/tilting/sinking `libsm64` surface objects power the alternating **Checkerboard Elevators** (`checkerboard_platform.sm64actor`), tilting **Seesaw Bridge** (`seesaw_platform.sm64actor`), Chain Chomp's 3D ground-poundable **Wooden Post** (`poundable_pole.sm64actor`), and Chain Chomp's **Iron Cage Gate** (`chain_chomp_gate.sm64actor`)!
   - **Real 1996 Interactive Castle Doors & Star Doors (`Sm64DoorEntity` + `Sm64DoorRenderer`):** All 13 authentic Courtyard & Lobby doors (`castle_door`, `castle_door_0_star`, `castle_door_1_star`, `castle_door_3_star`, `wooden_door`, `star_door`) block with live N64 collision, swing on true outer-jamb hinges (or slide sideways for Star Doors), enforce server Star counts with authentic rejection dialog & permanent Star Door unlock animations, lock player/camera during walk-through, and own Courtyard <-> Lobby transitions!
   - **Authentic 1996 Cutscenes & Locked Cutscene Camera (`Sm64CutsceneController` + `Sm64CameraController`):**
     * **Opening Intro:** Click-to-start -> Peach's Letter (`DIALOG_020` + `SOUND_PEACH_DEAR_MCHAR`) -> exact N64 cubic B-Spline camera flyover (`intro_splines.json`) -> Mario pops out of Green Warp Pipe (`ACT_EMERGE_FROM_PIPE`) -> pipe retracts completely underground!
     * **Star Get & Painting Exit Cutscenes:** Locks camera in front of Mario and turns Mario to face the camera during Star Dance; Course 1 exits spawn Mario leaping out of the Bob-omb Painting (`ACT_EXIT_AIRBORNE` -> landing -> `ACT_EXIT_LAND_SAVE_DIALOG` hat adjust -> `ACT_IDLE`) so Mario never gets stuck in the Star Get pose!
     * **Chain Chomp Freed Cutscene:** Locks camera as Chain Chomp snaps free, lunges through and blasts away the Iron Cage Gate, revealing Star #2!
   - **True Hierarchical Skeletal Animations (`Sm64SkeletalActor` + `.sm64skel`):** All 7 animated actors (`goomba`, `bobomb`, `chain_chomp`, `king_bobomb`, `koopa`, `koopa_flag`, `blue_fish`) evaluate real `sm64-master` `struct Animation` keyframe tables!
   - **Lakitu Scroll-to-Zoom Camera & Block Outline Suppression (`Sm64CameraController`):** Auto-enters 3rd-person Lakitu view, scroll wheel zooms `0.0..8.5` blocks without F5, 5-ray frustum sweeps against Minecraft blocks + N64 `collision.inc.c` triangles + entities, and hides block outlines!
   - **Auto-Migration:** Existing v1–v4 worlds automatically upgrade to v5 (`Sm64SavedData.CURRENT_SCHEMA_VERSION = 5`), clearing legacy bootleg warp pipes, Courtyard coins, and oak-log stakes, and spawning all 13 Castle Doors, Moat Blue Fish, Course 1 Moving Platforms, and Chain Chomp's Iron Gate!
3. **Authentic 1996 Controls, HUD, Coin Healing/Audio, Signposts & Mod Compat Bridges:**
   - **HUD & Boss Bar Cleanliness (`Sm64HudOverlay` + `rom_manifest.json`):** Fixes US `segment2` Coin/Star/Multiply sprite offsets (`17408`/`18432`/`16896`), hides Synota's top-left Tier 0 Homestead HUD (`synota_core`) and ALL boss health bars inside `mushroom_kingdom`, and renders exact 4-heart (= 8 SM64 wedges from `2176` max / `<256` fatal) + sliding circular SM64 Power Meter!
   - **Left-Click Punch (`[B]`), Dynamic Keybind Signs & Real ROM Coin Audio (`Retro64Bridge` + `CoinEntity` + `Sm64HealthPacket`):** Mirrors the player's Attack/Destroy keybind (`Left Click`) directly into Mario's `[B]` Punch/Kick/Dive/Grab/Throw, dynamically substitutes `[A]`/`[B]`/`[Z]`/`[C]` in all signposts with the player's real bound keys, advances/closes signs strictly via Attack/Destroy (no Space progression), heals exact SM64 amounts (`wedges * 4` = `+256/+512 HP` at `+64/frame`), and plays real `libsm64` ROM coin sounds (`SOUND_GENERAL_COIN`, `SOUND_GENERAL_COIN_WATER`, `SOUND_MENU_COLLECT_RED_COIN`)!
   - **Silent Dynamic FPS & Pack Bridges (`ModCompatBridges`):** Disables Dynamic FPS unfocused throttling silently via `DynamicFPSConfig.INSTANCE.setEnabled(false)` (zero `"Dynamic FPS Disabled"` banner!), hides Diorama minimap, switches Epic Fight to Vanilla Mode inside `mushroom_kingdom`, and syncs Absolute AFK Cinema with Mario curling up to sleep!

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

## 4. All 8 Obtainable Power Stars & Exact 1:1 Playable Zones

All 3 zones use exact 1996 SM64 geometry (`110 SM64 units = 1.0 MC block`):
- **Peach's Castle Courtyard** (`origin = 0, 80, 0`): Full Peach's Castle with upper tower & 4 waving flags, wooden bridge over the swim-enabled water moat, climbable billboard bubbly trees, readable signposts, 3D arrival warp pipe, and walk-through front doors `(0, 87.3, -28.7)` into the Grand Lobby!
- **Peach's Castle Grand Lobby** (`origin = 0, 80, 300`): Checkered marble foyer, iconic center Sun Carpet `(-9.3, 80.0, 306.5)`, twin grand staircases, decorative Whomp/JRB/CCM side paintings, south exit door `(-9.3, 80.0, 320.0)` back to Courtyard, and the left alcove housing the **real 1996 64×64 liquid proximity-wobbling Bob-omb Battlefield Painting** `(-48, 86, 295)`!
- **Course 1: Bob-omb Battlefield** (`origin = 0, 80, 650`): Full 1:1 battlefield with skeletal-animated **Goombas**, **Bob-ombs**, **Chain Chomp**, **King Bob-omb** (grab from behind & throw 3 times!), **Koopa the Quick** + waving **Summit Finish Flag**, **Blue Coin Switch** + 5 timed Blue Coins, 3 interactive 3D Launch Cannons, rolling mountain boulders, Floating Sky Island, and 8 Red Coins!

| # | Star ID | Star Title | Exits Course? | How to Obtain |
| :---: | :--- | :--- | :---: | :--- |
| **1** | `king_bobomb_summit` | **Big Bob-omb on the Summit** | Yes | Climb to `(14.9, 119.5, 599.4)`, run behind **King Bob-omb**, Right-Click/Punch to grab him overhead, and throw him 3 times inside the summit arena! |
| **2** | `footrace_with_koopa` | **Footrace with Koopa the Quick** | Yes | Talk to **Koopa the Quick** near the starting meadow `(-36.4, 80.3, 697.5)` and beat him up all 36 mountain waypoints to the waving Summit Flag! |
| **3** | `floating_sky_island` | **Shoot to the Island in the Sky** | Yes | Right-click the meadow hill **Launch Cannon** `(48.9, 92.2, 691.9)`, aim at the Floating Sky Island, and press **Jump (`Space`)** to blast up (`50.4, 109.5, 660.9`)! |
| **4** | `eight_red_coins` | **Find the 8 Red Coins** | Yes | Collect all **8 Red Coins** at their exact 1996 `bob/areas/1/macro.inc.c` landmarks! Spawns the Star at `(-54.5, 89.1, 671.8)`! |
| **5** | `chain_chomp_freed` | **Behind Chain Chomp's Gate** | Yes | Ground-Pound Chain Chomp's wooden stake `(2, 87, 667)` **3 times**! Chain Chomp snaps free and spawns the Star at `(14.1, 88.7, 652.7)`! |
| **6** | `one_hundred_coins` | **100-Coin Power Star** | **No** | Collect **100 Coins** in Course 1 (Yellow + Red + Blue Coin Switch + enemy drops)! Spawns right above Mario and does **not** kick you out of the course! |
| **7** | `castle_sun_carpet` | **Tower of the Sun Carpet** | **No** | Stand on the glowing **Sun Carpet** in Peach's Castle Grand Lobby `(-9.3, 80.0, 306.5)` and **look straight up** into the bright ceiling light! |
| **8** | `courtyard_moat_secret` | **Secret of the Castle Moat** | **No** | Dive and swim into Peach's Castle Courtyard moat `(-30.7, 77.4, -18.4)` to claim the hidden underwater Power Star! |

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
