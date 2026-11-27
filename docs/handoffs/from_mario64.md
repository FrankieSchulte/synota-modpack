# Handoff from Agent 7 (`mario64_dimension` · `feat/mario64-dimension`)

> **Mod Version:** `1.0.0` (`pack/mods/mario64_dimension-1.0.0.jar`)
> **Mod ID / Package:** `mario64_dimension` / `com.synota.mario64`
> **Dimension ID:** `mario64_dimension:mushroom_kingdom`
> **Build Setup:** Standalone Forge 1.20.1 (`47.4.0`) + Java 17 Gradle 8.8 (`mario64-mod/`), compiled with **0 errors and 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`.
> **Compatibility:** Zero external mod dependencies and **zero mixins** (no hooks on `LevelRenderer` or Epic Fight's player renderer). 100% compatible with Embeddium, Oculus shaders, Epic Fight, Apple Silicon macOS, and Windows/Linux multiplayer.

---

## 1. Secret Entrances & How to Hide/Trigger Them (Prank Guide)

Hide either of the two secret entrance blocks anywhere in the Overworld (a friend's basement, a guild hall alcove, a mossy cavern, or behind a waterfall):

| Block ID | How to Hide It | How Friends Trigger It |
| :--- | :--- | :--- |
| `mario64_dimension:green_warp_pipe` | Place this glossy 3D stepped-rim **Suspicious Green Warp Pipe** on any floor/courtyard. | Stand on top of the pipe and hold **Sneak** (`Shift`). Triggers the retro pipe-descend chime + iris screen-wipe and warps them into **Peach's Castle Courtyard**! |
| `mario64_dimension:castle_painting_portal` | Place this single block on any 3×3 wall space (faces the player on placement). It automatically renders a **3×3 framed, liquid undulating Peach's Castle painting** using a zero-mixin `BlockEntityRenderer`! | Walk or jump straight into the shimmering liquid painting! The painting physically **splashes & ripples in 3D** outward from their exact entry point, sprays water/sparkle droplets, plays the SM64 liquid splash + shimmer arpeggio, and warps them into **Peach's Castle Courtyard**! |

### Safe Overworld Return (Zero Lost Gear)
- Entering `mario64_dimension:mushroom_kingdom` automatically saves the player's **exact Overworld dimension, X/Y/Z, and facing angle** into persistent NBT (`mario64_return`, preserved across `PlayerEvent.Clone`).
- Stepping onto the gold-rimmed **Return Warp Pipe** (`mario64_dimension:return_warp_pipe`) next to the Courtyard arrival pad (`-6, 65, -34`) and holding **Sneak** sends them safely right back to the exact Overworld block they left!
- Inside **Course 1: Bob-omb Battlefield**, sneaking on the starting Return Pipe (`-5, 65, 560`) returns cleanly to Peach's Castle Grand Lobby right near the Bob-omb painting.
- **No Fall Damage + Lakitu Void Rescue:** Fall damage is disabled inside `mushroom_kingdom`. Falling below `Y = 10` safely rescues the player back to their current area's warp pad with a Lakitu whistle & toast — zero death penalties or lost gear!

---

## 2. All `/sm64` Admin & Prank Commands

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/sm64 warp <targets> courtyard` | OP (`level 2`) | Secretly warps `<targets>` (e.g. a friend or `@a`) straight to **Peach's Castle Courtyard** with iris wipe + warp pipe chime (saves their Overworld return spot first!). |
| `/sm64 warp <targets> lobby` | OP (`level 2`) | Warps `<targets>` directly inside **Peach's Castle Grand Lobby** (sun carpet & giant liquid Bob-omb painting!). |
| `/sm64 warp <targets> bobomb` | OP (`level 2`) | Warps `<targets>` directly onto the starting pad of **Course 1: Bob-omb Battlefield** with painting-splash transition! |
| `/sm64 warp <targets> return` | OP (`level 2`) | Safely warps `<targets>` right back to their saved Overworld return location. |
| `/sm64 stars [target]` | All players | Displays `★ X/6` Power Stars, Course Coins, Red Coins (`X/8`), and a full checklist of collected vs. missing Stars (defaults to self if `[target]` omitted). |
| `/sm64 reset_course` | OP (`level 2`) | Cleanly resets **Bob-omb Battlefield** for replay: restores Chain Chomp's 3-block wooden stake & iron-bar star gate, reactivates all `!` Blocks, clears old course entities, and respawns King Bob-omb, Chain Chomp, Launch Cannon, Floating Sky Island Star, all 8 Red Coins, Yellow Coins, Goombas, and Bob-ombs! |
| `/sm64 rebuild` | OP (`level 2`) | Re-places all three `.nbt` structure templates (`courtyard`, `lobby`, `bobomb_battlefield`) from `data/mario64_dimension/structures/` and resets course entities — ideal right after swapping in custom `.obj`/`.schem` structures! |

---

## 3. Authentic Pure-Java SM64 Movement (Active Only in `mushroom_kingdom`)

Implemented cleanly with client-responsive physics + server-synced validation (`Sm64MovePacket`), **zero mixins**, and a compact top-right N64 HUD (`★ X/6`, `● X`, `♦ X/8`, and spring-animated Move Combo badge — positioned top-right so it **never overlaps `synota_core`'s top-left Tier Crest**).

- **Triple Jump:** Jump 3 times consecutively within ~7 ticks of landing while moving → height escalates `1.0× → 1.35× → 1.85×` with ascending pitch chimes & golden sparkle spirals!
- **Long Jump:** Hold **Sneak** + press **Jump** while sprinting/moving → fast, low forward arc!
- **Backflip:** Hold **Sneak** + press **Jump** while standing still → high vertical backwards leap (great for reaching Peach's Castle upper balcony!).
- **Ground Pound:** Press **Sneak** while airborne → crisp 6-tick mid-air stall → rapid downward slam with shockwave ring! Cancels fall damage, activates `!` Blocks, drives down Chain Chomp's wooden stake, squashes Goombas, and deals **2.5× bonus damage + 45-tick dizzy stun** to King Bob-omb!
- **Wall Kick:** Press **Jump** while airborne next to a wall → kicks away & upward cleanly (chainable between opposite walls!).
- **Config (`config/mario64_dimension-common.toml`):**
  - `enableMovementWithCapInOverworld = false` (default `false` so core progression stays balanced; server owners can enable it to let King Bob-omb's keepsake **Red Plumber's Cap** unlock SM64 physics in the Overworld!).
  - `protectDimensionFromGriefing = true` (protects terrain from breaking/placing/explosions unless OP in Creative).
  - `showN64HudInDimension = true`.

---

## 4. All 6 Obtainable Power Stars & Playable Zones

All Power Stars persist in multiplayer co-op (each friend can collect every Star and receive their keepsake **`mario64_dimension:power_star_trophy`**; already-collected Stars render as authentic translucent ghost-blue Stars!).

| # | Star ID | Star Title | Zone & How to Obtain |
| :---: | :--- | :--- | :--- |
| **1** | `king_bobomb_summit` | **Big Bob-omb on the Summit** | Climb Bob-omb Mountain's spiraling path (dodging rolling boulders!) to the circular summit arena `(0, 96, 622)` and defeat **King Bob-omb** (Ground Pounds deal 2.5× bonus damage & dizzy stun!). Spawns the Summit Star & drops the wearable **Red Plumber's Cap** (`mario64_dimension:plumbers_cap`). |
| **2** | `chain_chomp_freed` | **Behind Chain Chomp's Gate** | Enter Chain Chomp's yard `(-20, 65, 595)` in Bob-omb Battlefield and **Ground Pound** its wooden stake **3 times**! Chain Chomp snaps free, smashes open the iron-barred gate, and spawns the Star! |
| **3** | `eight_red_coins` | **Find the 8 Red Coins** | Collect all **8 Red Coins** scattered across Bob-omb Battlefield (twin stone ruin pillars, bridge gate, atop Chain Chomp's stake, Floating Sky Island, seesaw bridge, east hillside bluff, mountain shortcut tunnel, and mid-mountain spiral overlook). Plays the 1→8 ascending pitch chime and spawns the Star at the Central Pedestal `(0, 68, 594)`! |
| **4** | `floating_sky_island` | **Mario Wings to the Sky** | Right-click the **Launch Cannon** at `(22, 65, 578)`, aim up toward the Floating Sky Island `(31, 90, 605)`, and press **Jump (`Space`)** to blast off! Also features a **Red `!` Block** granting a Wing-Cap glide boost. |
| **5** | `castle_sun_carpet` | **Tower of the Sun Carpet** | Walk through Peach's Castle front doorway into the **Grand Lobby**, stand on the glowing center **Sun Carpet** `(0, 64, 240)`, and **look straight up** into the bright tower skylight for ~1.5 seconds! |
| **6** | `courtyard_moat_secret` | **Secret of the Castle Moat** | Explore Peach's Castle Courtyard moat `(23, 62, -13)` — follow the stepping stones behind the east waterfall curtain into the hidden sunlit grotto! |

### Seamless Zone Navigation
- **Courtyard `(0, 64, 0)` ↔ Grand Lobby `(0, 64, 240)`:** Walk straight through Peach's Castle's front doorway (and back out the Lobby's south exit doorway).
- **Grand Lobby `(0, 64, 240)` → Bob-omb Battlefield `(0, 64, 600)`:** Walk down the red carpet into the left alcove and **jump into the giant 5×5 rippling liquid Bob-omb Battlefield Painting** (`-17, 68, 240`)!

---

## 5. Swapping In Custom `.obj` / `.schem` 3D Models (`tools/import_sm64_model.py`)

`mario64-mod/tools/` includes two deterministic zero-external-dependency Python 3 tools (optional `Pillow` enables automatic UV texture sampling from `.mtl` `map_Kd` files!):

### A. Convert Any Local `.obj` (+ `.mtl` + textures) or `.schem` Into a Drop-In Zone Structure
```bash
# Swap Peach's Castle Courtyard with a custom .obj exported from an SM64 decomp:
python3 mario64-mod/tools/import_sm64_model.py path/to/castle_grounds.obj \
  --for-zone courtyard \
  --target-size 96

# Swap Peach's Castle Grand Lobby with exact uniform scale & rotation:
python3 mario64-mod/tools/import_sm64_model.py path/to/castle_inside.obj \
  --for-zone lobby \
  --scale 0.015 \
  --rotate-y 180

# Swap Course 1 (Bob-omb Battlefield) from a WorldEdit / Sponge .schem schematic:
python3 mario64-mod/tools/import_sm64_model.py path/to/bobomb_battlefield.schem \
  --for-zone bobomb

# Convert any standalone prop/model to a custom .nbt file:
python3 mario64-mod/tools/import_sm64_model.py path/to/prop.obj --target-size 24 -o prop.nbt
```

**Supported flags in `import_sm64_model.py`:**
- `--for-zone courtyard|lobby|bobomb`: Writes directly to `mario64-mod/src/main/resources/data/mario64_dimension/structures/<zone>.nbt` and automatically updates `layout.json` placement origins!
- `--scale <float>` or `--target-size <blocks>`: Uniform scale or auto-fit longest axis.
- `--axis-up Y|Z`, `--rotate-y <deg>`, `--flip-z`: Fix Blender / N64 Z-up or mirrored export axes cleanly.
- `--origin X Y Z`: Pin an exact world origin in `layout.json`.
- Automatic material-name hints (`stained_glass`, `sun_carpet`, `checkered`, `star_door`, `bobomb_painting`, `warp_pipe`, `water`) map directly to custom `mario64_dimension:*` blocks (disable with `--no-material-hints`).

### B. Regenerate Default Built-In Structures / Rebuild JAR
```bash
# Regenerate built-in procedural Courtyard, Lobby, and Bob-omb Battlefield .nbt templates:
python3 mario64-mod/tools/generate_sm64_structures.py

# Regenerate all procedural textures, blockstates, models, and N64 .ogg sounds:
python3 mario64-mod/tools/generate_assets.py

# Rebuild the Forge 1.20.1 JAR and update pack/mods/:
cd mario64-mod && ./gradlew --no-daemon build
cp build/libs/mario64_dimension-1.0.0.jar ../pack/mods/mario64_dimension-1.0.0.jar
```
Then hop in-game and run `/sm64 rebuild` to place your new templates live!

---

## 6. Ownership & Integrator Note
- Files touched strictly within Agent 7 scope:
  1. `mario64-mod/**`
  2. `pack/mods/mario64_dimension-1.0.0.jar`
  3. `docs/handoffs/from_mario64.md`
- `pack/index.toml`, `pack/config/**`, `pack/kubejs/**`, `companion-mod/**`, and `oracle-mod/**` were **not touched**; Main/Integrator should run packwiz refresh on merge so `mario64_dimension-1.0.0.jar` is indexed.
