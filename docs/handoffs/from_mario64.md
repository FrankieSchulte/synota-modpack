# Handoff from Agent 7 (`mario64_dimension` · `feat/mario64-dimension`)

> **Mod Version:** `1.0.0` — **Hybrid A Authentic 1:1 SM64 Edition (v3 Polish Pass)** (`pack/mods/mario64_dimension-1.0.0.jar`, 629 KB)
> **Mod ID / Package:** `mario64_dimension` / `com.synota.mario64`
> **Dimension ID:** `mario64_dimension:mushroom_kingdom`
> **Build Setup:** Standalone Forge 1.20.1 (`47.4.0`) + Java 17 Gradle 8.8 (`mario64-mod/`), compiled with **0 errors and 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`.
> **Compatibility:** Zero hard mod dependencies and **zero mixins** (no hooks on `LevelRenderer` or Epic Fight's player renderer). Verified 100% compatible with **Retro64 1.2.4**, **Embeddium**, **Oculus shaders**, **Epic Fight 20.15.2**, **Mantle**, **Dynamic FPS**, **Diorama**, **Absolute AFK Cinema**, **Weapons of Miracles**, **player-animation-lib**, **Apple Silicon macOS (ARM64)**, and **Windows/Linux multiplayer**.

---

## 1. Hybrid A Architecture: True 1:1 1996 SM64 + Dimension-Locked Retro64

`mario64_dimension` runs standalone out of the box (with pure-Java fallback physics & colors) AND automatically unlocks the **full authentic 1:1 1996 Super Mario 64 experience** when paired with **Retro64 1.2.4** (`retro64-1.2.4-forge-1.20.1.jar`) and each player's legally owned local **`mods/baserom.us.z64`**:

1. **Zero Copyrighted Assets in JAR or Git:**
   - Every 1996 N64 level/actor texture (`RGBA16`, `IA16`, `IA8`, `I8`, `RGBA32`, `IA4`, `I4`), the 64×64 Bob-omb Battlefield painting, the 360° **`water` sunny skybox**, `segment2` 16×16 HUD glyphs/icons, 8-wedge **Power Meter**, and 4-frame spinning **Coins** are extracted **at runtime** directly from each player's local `mods/baserom.us.z64` via `Sm64RomTextureLoader` (pure-Java N64 MIO0 decompressor + OpenGL uploader).
   - Zero Nintendo texture, audio, or ROM bytes are ever committed to git or bundled in the JAR.
2. **True Smooth-Sloped 1:1 1996 N64 Maps, Full Castle Tower, Skybox, Billboard Trees & Z-Fighting Fixes:**
   - `Sm64LevelMeshRenderer` renders the compiled 1:1 N64 meshes (`castle_grounds.sm64mesh` including the complete `SPECIAL_OBJECT` upper castle tower + moat/cannon grills + 4 waving flags, `castle_inside.sm64mesh`, `bob.sm64mesh`), the 360° 1996 sunny skybox (`AFTER_SKY`), camera-facing billboard bubbly trees (`GEO_BILLBOARD`), 3D readable wooden signposts, and 3D Courtyard arrival warp pipe using degenerate quads — 100% Embeddium & Oculus shader safe!
   - Coplanar N64 decals (`LAYER_OPAQUE_DECAL` / `LAYER_TRANSPARENT_DECAL` such as the castle entrance carpet and Lobby Sun Carpet) are lifted along face normals (`+0.020` / `+0.026` blocks), and hillside tree shadows (`outside_0900BC00` / `outside_0900B400`) are subdivided and draped onto exact `collision.inc.c` terrain triangles (`+0.045` blocks) to eliminate Z-fighting and floating slope shadows.
   - `Sm64MarioRendererFix` cleanly fixes Retro64's corrupted Mario face/cap/buttons under Embeddium/Oculus (caused by Retro64's `RenType` using `sortOnUpload = true` on `VertexFormat.Mode.TRIANGLES` with no `TextureStateShard`) by rendering live `MChar` geometry buffers as degenerate quads into standard `RenderType.entityCutoutNoCull` / `entityTranslucent` while preserving Retro64's `mCharTick()` / `RemoteMCharHandler.tickAll()`.
   - `Retro64Bridge` feeds exact `collision.inc.c` sloped triangles into `libsm64` (`LibSM64.MovingSurfacesLoad`), while invisible `#minecraft:water`-tagged `mario64_dimension:sm64_water_proxy` (`ModFluids.SM64_WATER`) enables native `libsm64` swimming in Peach's Castle Moat without rendering blocky vanilla water!
   - **Auto-Migration:** Existing v1/v2 worlds automatically upgrade to v3 (including invisible moat water proxies) on first entry (`Sm64SavedData.CURRENT_SCHEMA_VERSION = 3`).
3. **Authentic 1996 HUD, 2176 HP Health System, Cutscenes & Server-Wide Shared Stars:**
   - **Health & Power Meter (`Sm64HudOverlay` + `Sm64HealthPacket`):** Cancels Mantle/vanilla 10-heart overlays and Retro64's half-overlapping overlay inside `mushroom_kingdom`; mirrors SM64's exact `0x0880 (2176)` max / `< 256` fatal / `±64 HP/frame` pie-wedge model as both a clean 4-heart (= 8 half-heart) bar and the sliding 1996 circular SM64 Power Meter. Enemy hits (`-1`/`-2` wedges) and coin pickups (`+1`/`+2` wedges) route cleanly through `MChar.damage`/`heal` with zero vanilla HP desync.
   - **1996 Gameplay & Cutscenes:** Interactive climbable bubbly trees (`W/S` climb, `A/D` spin, top balance, `Space` -> `ACT_BACKFLIP`), readable wooden signposts with authentic US dialogs (`Right-Click` or punch), Course 1 **Star Select** screen on painting entry (`Sm64StarSelectScreen`), **Peach's Letter + Lakitu opening cutscene** (`/sm64 intro` or first Courtyard arrival), Cannon crosshair reticle, 4-frame spinning ROM coins, and **Star Victory Dance -> automatic Course exit** (`Sm64CutsceneController`).
   - **Server-Wide Shared Stars:** `Sm64SavedData` (schema v3) tracks collected Power Stars globally on the server so when any player grabs a Star, it marks collected and updates the HUD Star total for everyone in the dimension.
4. **Strict Dimension-Locking & Modpack Compat Bridges (`Retro64Bridge`, `EpicFightBridge`, `ModCompatBridges`):**
   - **Inside `mario64_dimension:mushroom_kingdom`:** Switches **Epic Fight** to Vanilla Mode, auto-enables **Retro64 Mario**, temporarily disables **Dynamic FPS** unfocused throttling (prevents Mario jittering when alt-tabbed; restores exact user toggle on exit), hides **Diorama** minimap (`mapOffDimensions`), and syncs **Absolute AFK Cinema** (`IdleTracker`) so cinema mode triggers the moment Mario curls up into `ACT_START_SLEEPING` / `ACT_SLEEPING`!
   - **Outside `mario64_dimension:mushroom_kingdom`:** Strictly forces Retro64 Mario **OFF**, suppresses Retro64's toggle/menu keybinds, unloads N64 collision surfaces, stops SM64 BGM, restores Dynamic FPS, and leaves **Epic Fight** 100% untouched!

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

## 4. All 6 Obtainable Power Stars & Exact 1:1 Playable Zones

All 3 zones use exact 1996 SM64 geometry (`110 SM64 units = 1.0 MC block`):
- **Peach's Castle Courtyard** (`origin = 0, 80, 0`): Walk across the wooden bridge over the swim-enabled water moat, explore the bubbly trees & waterfall, and walk straight through Peach's Castle front doors `(0, 87.3, -28.7)` into the Grand Lobby!
- **Peach's Castle Grand Lobby** (`origin = 0, 80, 300`): Checkered marble foyer, iconic center Sun Carpet `(-9.3, 80.0, 306.5)`, twin grand staircases, decorative Whomp/JRB/CCM side paintings, south exit door `(-9.3, 80.0, 320.0)` back to Courtyard, and the left alcove housing the **real 1996 64×64 liquid rippling Bob-omb Battlefield Painting** `(-48, 86, 295)`!
- **Course 1: Bob-omb Battlefield** (`origin = 0, 80, 650`): Full 1:1 battlefield with 3 interactive 3D Launch Cannons, Chain Chomp & wooden stake, seesaw bridge, spiraling Bob-omb Mountain with rolling boulders, Floating Sky Island, authentic `macro.inc.c` Goombas/Bob-ombs/Coins, and King Bob-omb's circular summit arena!

| # | Star ID | Star Title | How to Obtain |
| :---: | :--- | :--- | :--- |
| **1** | `king_bobomb_summit` | **Big Bob-omb on the Summit** | Climb Bob-omb Mountain to the summit `(14.9, 119.5, 599.4)` and defeat **King Bob-omb** (Ground Pounds deal 2.5× bonus damage & dizzy stun!). Spawns the Summit Star & drops the wearable **Red Plumber's Cap** (`mario64_dimension:plumbers_cap`). |
| **2** | `chain_chomp_freed` | **Behind Chain Chomp's Gate** | Ground-Pound Chain Chomp's wooden stake `(2, 87, 667)` **3 times**! Chain Chomp snaps free and spawns Star #2 at `(14.1, 88.7, 652.7)`! |
| **3** | `eight_red_coins` | **Find the 8 Red Coins** | Collect all **8 Red Coins** at their exact 1996 `bob/areas/1/macro.inc.c` landmarks! Spawns Star #3 at `(-54.5, 89.1, 671.8)`! |
| **4** | `floating_sky_island` | **Mario Wings to the Sky** | Right-click the meadow hill **Launch Cannon** `(48.9, 92.2, 691.9)`, aim up at the Floating Sky Island, and press **Jump (`Space`)** to blast straight onto the island (`50.4, 109.5, 660.9`)! |
| **5** | `castle_sun_carpet` | **Tower of the Sun Carpet** | Stand on the glowing **Sun Carpet** in Peach's Castle Grand Lobby `(-9.3, 80.0, 306.5)` and **look straight up** into the bright ceiling light! |
| **6** | `courtyard_moat_secret` | **Secret of the Castle Moat** | Dive and swim into Peach's Castle Courtyard moat `(-30.7, 77.4, -18.4)` to claim the hidden underwater Power Star! |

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
