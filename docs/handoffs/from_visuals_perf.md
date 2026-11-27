# Handoff From Agent 5 (Visual Overhaul & Performance — `feat/visuals-and-perf`)

This file documents cross-agent requests, keybind/config adjustments, and compatibility notes produced on branch `feat/visuals-and-perf`.

---

## 1. Requests for Agent 4 (`feat/mod-integration`)

### A. Gameplay / Both-Side Mods Requested by User (Outside Agent 5 Ownership)
Per `docs/AGENT_OWNERSHIP.md`, these two mods run on `side = "both"` and affect world/gameplay systems, so they belong on `feat/mod-integration`:

1. **Serene Seasons** (`serene-seasons` + dependency `GlitchCore`, `side = "both"`):
   - **User preference:** Visual/atmospheric seasons **without** breaking Farmer's Delight / Tier 0–2 farming progression.
   - **Recommended config:** Set `seasonal_crops = false` in `sereneseasons-server.toml` (disables out-of-season crop fertility penalties while keeping seasonal foliage tints, snow/rain shifts, and atmosphere).
   - **Compat check:** Add/verify a Terralith biome-tag compatibility patch so Terralith's ~95 Overworld biomes transition cleanly across seasons, and monitor chunk-tick impact via `/spark`.
2. **Naturalist** (`naturalist`, `side = "both"`, uses already-installed `geckolib`):
   - **User preference:** Add wildlife variety to the Overworld.
   - **Compat check:** Verify Epic Fight 20.15.2 hitboxes/combat interaction with Naturalist predators/mobs (consider community Epic Fight mob compat if needed), check Spice of Life / Farmer's Delight meat/food overlap, and watch ambient entity spawn weights for 4–6 player co-op TPS.

### B. Zero-Conflict Keybinds (`pack/config/defaultoptions/keybindings.txt`)
Three newly added client visual mods introduce hotkeys that should be pinned in `pack/config/defaultoptions/keybindings.txt` to avoid conflicts:
- **Spatial GUI (Forge)** (`spatial-gui-forge`): Default editor keybind (`F8`) **conflicts directly** with Oculus `key_iris.keybind.toggleShaders` (`F8`). Recommend rebinding Spatial GUI's editor hotkey to **`F6`** (or `right.bracket`).
- **Cinematic Zoom** (`cinematic-zoom`): Avoid `C` (Ars Nouveau spellbook) and `Z` (Tinkers' Construct helmet). Recommend binding zoom to **`U`** or **`right.control`** (unassigned in current `keybindings.txt`).
- **Diorama** (`diorama`): Check fullscreen world map / minimap toggle keybind against **FTB Chunks** (`M`) so opening the map cleanly opens one intentional map screen.

### C. FTB Chunks Minimap Overlap (`pack/defaultconfigs/ftbchunks/client-config.snbt`)
- **Diorama** (`diorama-0.11.0-forge-1.20.1.jar`) natively displays **FTB Chunks** team claims on its 3D tabletop minimap & world map.
- Currently `pack/defaultconfigs/ftbchunks/client-config.snbt` is `{ }`, which leaves FTB Chunks' corner minimap enabled alongside Diorama (producing **two overlapping minimaps**).
- **Request:** Set FTB Chunks' default client minimap to disabled (keeping FTB Chunks chunk-claiming UI fully active) once merged with `feat/visuals-and-perf`.

### D. Phase 3–4 Boss IDs for `pack/config/entityculling.json`
- Current `pack/config/entityculling.json` whitelists Tier 1 bosses (`mowziesmobs:*`, `bosses_of_mass_destruction:*`) and vanilla bosses so oversized models never cull behind dungeon pillars.
- When **The Aether** (Slider, Valkyrie Queen, Sun Spirit) and **L_Ender's Cataclysm** (Netherite Monstrosity, Ignis, Ender Guardian, Harbinger, Leviathan, Ancient Remnant, Maledictus) are added in Phase 3–4, please list their exact verified entity IDs in `docs/handoffs/from_mod_integration.md` so Agent 5 can append them to `entityculling.json`.

---

## 2. Requests for Main / Integrator (`main`)

### A. `scripts/sync_curseforge.py` Support for `.pw.toml` Resourcepacks & Shaderpacks
- All bundled third-party resource packs and shader packs are tracked cleanly as CurseForge `.pw.toml` files (respecting ARR redistribution rules for `packwiz cf export`):
  - `pack/resourcepacks/crops-3d-reforged.pw.toml` (`crops3d1.20.1.zip`, `side = "client"`)
  - `pack/resourcepacks/motschens-better-leaves.pw.toml` (`Better-Leaves-9.6.zip`, `side = "client"`)
  - `pack/shaderpacks/complementary-unbound.pw.toml` (`ComplementaryUnbound_r5.10.zip`, `side = "client"`)
  - `pack/shaderpacks/makeup-ultra-fast-shader.pw.toml` (`MakeUp-UltraFast-9.6a.zip`, `side = "client"`)
- Currently `scripts/sync_curseforge.py` downloads `.pw.toml` manifests only in `pack/mods/`, and symlinks raw entries in `pack/resourcepacks/` and `pack/shaderpacks/`.
- **Request:** Teach `sync_curseforge.py` to also download `*.pw.toml` entries inside `pack/resourcepacks/` and `pack/shaderpacks/` into the CurseForge instance's `resourcepacks/` and `shaderpacks/` directories (skipping symlinking `.pw.toml` files themselves), so Option A local dev sync mirrors `packwiz cf export`.

### B. Post-Merge Launch & Compatibility Verification Checklist
After merging `feat/visuals-and-perf` into `main` and running `./scripts/sync.sh` + `python3 scripts/audit_jars.py`:
1. **Dependency & JAR Audit:** Confirm `Placebo` (`fastsuite`), `Almanac Lib` (`let-me-despawn`), `Sodium/Embeddium Options API` (`dynamiclights-reforged`), and `CreativeCore` (`ambientsounds`) resolve with 0 missing/mismatched Forge dependencies.
2. **Core Render Pipeline Smoke Test:** Boot with defaults (shaders OFF via `oculus.properties`, Distant Horizons OFF via `DistantHorizons.toml`) and verify zero mixin crashes across `Embeddium 0.3.31` + `Oculus 1.8.0` + `Rubidium Extra` + `Sodium Dynamic Lights` + `ImmediatelyFast 1.5.5` + `DistantHorizons 3.3.3` + `Epic Fight 20.15.2`.
3. **Shader & DH Toggle Test:** Press `F8` to verify `MakeUp-UltraFast-9.6a.zip` compiles cleanly; press `F10` to test `ComplementaryUnbound_r5.10.zip`; toggle Distant Horizons ON via Options to confirm Oculus 1.8.0 + DH 3.3.3 LOD blending works.
4. **Spatial GUI + Epic Fight / Modded Container Test:** Open Player Inventory, Curios tab, Sophisticated Backpack, Tinkers Station, FTB Quests, and Lightman's ATM while both out of and inside Epic Fight combat mode (`R`). If any screen stretches or jitters, capture the screen class name so Agent 5 can commit a default `spatial-gui` exclusion profile.
5. **Radium Re-Reforged + Noisiumed Test:** Fly across new Terralith + Tectonic chunks and run a quick `/spark tps` + melee combat test against Mowzie's / BoMD mobs to confirm zero entity-ticking or chunk-gen anomalies.

---

## 3. Note for Agent 2 (`feat/quests-and-gating`)

- **Custom `synota:` Item Textures:** Currently `pack/kubejs/assets/synota/textures/item/` contains all 9 Phase 1 items. Whenever Phase 3–4 reserved items (`tech_proof_t2..4`, `magic_proof_t2..4`, `sun_spirit_trophy`, `nether_lord_trophy`, `void_guardian_trophy`, `apex_guild_trophy`, `skill_tome_major`, `guild_catchup_t2..4`) are registered in `00_synota_items.js`, post them in `docs/handoffs/from_quests_gating.md` and Agent 5 will author matching 16×16 pixel textures.

---

## 4. Skipped / Replaced Wishlist Items (Reference)
- **Weskerson's Nature:** Skipped (1.21.4+ only, Modrinth-only, ARR license). Replaced with 1.20.1 CurseForge **Motschen's Better Leaves** alongside **Crops 3D Reforged**.
- **Inventory Tabs:** Intentionally excluded because external GUI side-tabs conflict with **Spatial GUI (Forge)**'s 3D screen projection plane.
- **Cool Rain:** Installed via its 1.20.1 Forge port **Cool Rain Reforged** (`cool-rain-reforged`, flagged `side = "client"`).
- **Noisium:** Installed via its maintained 1.20.1 Forge CurseForge fork **Noisiumed** (`noisiumed`, `side = "both"`).
