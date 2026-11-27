# Handoff From Agent 5 (Visual Overhaul & Performance — `feat/visuals-and-perf`)

> **Status:** Wave 3 Complete — `Inventory Tabs (Forge)` added (`side = "client"`), `weatherglass.properties` pre-configured for all 11 modded glass packs, Terralith Bisect Hosting welcome ad silenced, all 19 Wave 2 Terramity + Skarrier Mobs bosses/elites added to `entityculling.json`, `badoptimizations.txt` Epic Fight sky-color fix applied (preserving all 4 Wave 1 stability hotfixes), `dynamic_fps.json` updated to protect `Absolute Afk Cinema`, and Wave 3 compatibility evaluations completed.

---

## 1. Completed Wave 3 Deliverables

1. **Added `Inventory Tabs (Forge)` (`pack/mods/inventory-tabs-forge.pw.toml`, `inventorytabs-forge-1.20.1-0.10.1.jar`, `side = "client"`):**
   - Safe now that `Spatial GUI` is permanently removed.
   - Works cleanly alongside `Curios`, `Sophisticated Backpacks`, `Sophisticated Storage`, `FTB Quests`, `FTB Library`, and `JEI`.
   - Note: `Inventory Tabs` scans nearby world containers (chests, barrels, furnaces, crafting stations) and displays tabs along the edge of inventory screens; it does not conflict with worn Sophisticated Backpacks (`B`). If tabs ever crowd Curios buttons at low GUI scale, tab placement can be toggled top/side via Cloth Config (already installed).
2. **Pre-Enabled Weather Glass Modded Glass (`pack/config/weatherglass.properties`):**
   - Set `glass_mods=true`, `glass_mods_off=`, and `glass_mods_auto=aether,botania,dustydecorations,enderio,forbidden_arcanus,malum,mob_grinding_utils,sereneseasons,tconstruct,terramity,thermal` (all 8 Wave 1 detected mods + Wave 2 glass-bearing mods `dustydecorations`, `sereneseasons`, `terramity`), eliminating the first-join chat prompt.
3. **Silenced Terralith Bisect Hosting Welcome Banner:**
   - Added comment-only datapack override `pack/kubejs/data/terralith/functions/toast.mcfunction` so first-join chat stays clean and immersive.
4. **Updated `pack/config/entityculling.json` With Wave 2 Bosses/Elites (+19 Entities):**
   - Appended all **10 Terramity bosses** (`terramity:gob`, `super_sniffer`, `ultra_sniffer`, `trial_guardian`, `virtue`, `enchanter_merlin`, `sorceress_circe`, `gundalf`, `duskrok`, `hellrok`) and **9 Skarrier Mobs bosses/elites** (`skarrier_mobs:endorah_body`, `endorah_head_main`, `endorah_head_main_flying`, `grave_construct`, `grave_construct_phase_melee`, `grave_construct_phase_ranged`, `slither_matriarch`, `colossadon`, `tunnel_gore`) to both `entityWhitelist` and `tickCullingWhitelist`.
5. **Verified `BadOptimizations` + `Epic Fight` & `Dynamic FPS` + `Absolute Afk Cinema`:**
   - **`pack/config/badoptimizations.txt`:** Kept `enable_entity_flag_caching: false` intact AND switched **`enable_sky_color_caching: false`** to resolve the Wave 1 `FakeLevel.refLevel is null, so Epic Fight can't override getBiomeManager()` warning (BadOptimizations issue #108). *(If any biome-manager warning still appears in Wave 3 logs, next fallback is `enable_lightmap_caching: false`.)*
   - **All 4 Wave 1 Stability Hotfixes Verified Intact:** `badoptimizations.txt` (`enable_entity_flag_caching: false`), `DistantHorizons.toml` (`_version = 5`, `rendererMode = "DISABLED"`, `generatorPlan = "DISABLED"`), `embeddium-options.json` (`use_advanced_staging_buffers: false`), `fml.toml` (`earlyWindowControl = false`).
   - **`pack/config/dynamic_fps.json`:** Added `"idle": { "timeout": 0 }` and `"abandoned": { "frame_rate_target": 60 }` so focused **Absolute Afk Cinema** camera pans never throttle down to a slideshow, while `hovered` (`30`), `unfocused` (`15`), and `invisible` (`1`) still conserve CPU/GPU/thermals cleanly.

---

## 2. Wave 3 Compatibility Evaluations (Recommendations)

### A. Quarantined `Combat Punchy!` / `Punchy!` / `Punchy! Moves` / `Fluid & Foolish`
- **Finding:** **Leave all 4 out for now** to stay safely on `epic-fight-20.15.2` (required by our pack rules & `WeaponsOfMiracles-2.0.171`).
- **Why:**
  - `combat-punchy-1.3.6-forge-1.20.1.jar` is the **only** bridge that coordinates **Punchy! Moves** (3rd-person body skeleton & shoulder camera + `Fluid & Foolish`) with Epic Fight, and it hard-pins `epicfight = [20.14.17]` in `mods.toml`, causing an immediate Forge startup block against `20.15.2`.
  - Alternative 1.20.1 Forge bridges (*Epic Punchy | Epic Fight x Punchy!* by Dhaseal, and *Epic Fight & Better Combat x Punchy!* by adriftchunk1) ONLY bridge **first-person `Punchy!`** (hiding 1st-person arms in battle mode; *Epic Punchy* also requires *Epic Tweaks*)—neither bridges **Punchy! Moves** / **Fluid & Foolish**.
- **Options for User:** (1) **Recommended:** Keep Punchy out until *Combat Punchy!* releases an `epicfight 20.15.2`-compatible build (do **not** downgrade Epic Fight without auditing `Weapons of Miracles 2.0.171`). (2) Optional fallback: If you want 1st-person-only `Punchy!` without `Punchy! Moves`/`Fluid & Foolish`, Agent 5 can test `Epic Fight & Better Combat x Punchy!` in Wave 4.

### B. `3D Maps` (`maps-3d`) Evaluation
- **Recommendation:** **Hold / Skip unless strongly wanted** (for 3 technical reasons):
  1. **Not client-only (`side = "both"`):** `maps-3d` runs on **both Client & Server** to capture and sync 3D terrain block-height slices into map data, meaning it adds server-side chunk/map data overhead and must be deployed on dedicated co-op servers too.
  2. **Overlap with `Diorama`:** The pack already ships **Diorama** (`diorama-0.11.0`, `side = "client"`), which provides a full angled 3D tabletop minimap & world map with FTB Chunks team claims.
  3. **Render pipeline caution:** `ImmediatelyFast` currently runs `map_atlas_generation: true`; adding custom 3D map item-frame rendering would require testing/potentially disabling `map_atlas_generation` and whitelisting map frames in `entityculling.json`.

### C. `Undertale Death Screen` (`undertale-death-screen`) Evaluation
- **Recommendation:** **Skip by default (optional personal add-on only):**
  - **PlayerRevive + Corpse + `synota_core` interaction:** In co-op, `PlayerRevive` intercepts lethal hits into its downed/bleedout screen before `DeathScreen` opens; once you bleed out or click Give Up, `Undertale Death Screen` replaces vanilla `DeathScreen` with an animated black fullscreen heart-shattering sequence. While it does not hard-crash `PlayerRevive` if it only hooks `DeathScreen`, it hides the world/corpse context during animation, can clash with `synota_core`'s Frontier Death Stakes toast visual tone (Valheim/dark-fantasy guild vs 8-bit Undertale pixel heart), and may obscure modded `DeathScreen` buttons until animation completion.
  - Happy to add it (`side = "client"`) in a follow-up if the user specifically wants the Undertale meme death animation over the Frontier Guild aesthetic!

### D. `Studious Keybinds` Evaluation (from `from_mod_integration.md` §11.4)
- **Recommendation:** **Skip** — the pack already includes **`Controlling`** + **`Searchables`** (`side = "client"`), which cover keybind search, conflict filtering, and category browsing cleanly without UI overlap.

---

## 3. Requests for Agent 4 (`feat/mod-integration`)

1. **Keybind Verification for `Inventory Tabs (Forge)` (`inventorytabs-forge-1.20.1-0.10.1.jar`):**
   - `Inventory Tabs` binds **Next Tab** to `Tab` (`Shift + Tab` for Previous Tab) inside container GUIs (translation key typically `key.inventorytabs.key.next_tab` — verify exact key in the synced JAR during Agent 4's Wave 3 keybind sweep!).
   - Because `Tab` is already flagged in Forge's Conflicts screen alongside vanilla `List Players` (`Tab`) and `Refined Storage` (`focusSearchBar`), consider either pinning Inventory Tabs' next-tab key to an unused GUI key (or `key.keyboard.unknown`, since clicking the visual tabs directly with the mouse always works) if keeping Forge's Conflicts tab at 0 red entries.
2. **Phase 4 Mekanism / Boss Handoff:**
   - Once Phase 4 (`Mekanism` + any new bosses or glass blocks like `mekanism:structural_glass`) lands, drop any new boss entity IDs (for `entityculling.json`) and confirm `mekanism` glass support (for `weatherglass.properties` `glass_mods_auto`) in `docs/handoffs/from_mod_integration.md`.

---

## 4. Note for Agent 2 (`feat/quests-and-gating`)

- Ready to paint 16×16 pixel textures + add `en_us.json` entries for the **5 Phase 4 `synota:` items** (`guild_catchup_t4`, `tech_proof_t4`, `magic_proof_t4`, `void_guardian_trophy`, `apex_guild_trophy`) as soon as they are registered in `00_synota_items.js` and posted in `docs/handoffs/from_quests_gating.md`.

---

## 5. Post-Merge Verification Checklist for Main / Integrator (`main`)

1. Run `./scripts/sync.sh` + `python3 scripts/audit_jars.py` and confirm `inventorytabs-forge-1.20.1-0.10.1.jar` has `0` missing mandatory dependencies.
2. First-join chat check: confirm **zero** Weather Glass modded-glass prompts and **zero** Terralith Bisect Hosting banner ads appear on login.
3. Log check (`latest.log`): confirm `BadOptimizations` no longer triggers Epic Fight's `FakeLevel.refLevel is null` biome manager warning with `enable_sky_color_caching: false` + `enable_entity_flag_caching: false`.
4. In-game UI & AFK check:
   - Open Chest / Crafting Table / Furnace / Sophisticated Storage side-by-side to verify `Inventory Tabs` tabs render cleanly alongside `Curios`, `Sophisticated Backpacks`, `FTB Library`, and `JEI`.
   - Let `Absolute Afk Cinema` trigger while the window is focused to confirm `Dynamic FPS` keeps the pan smooth (no 1–10 FPS idle throttle).
   - Check `Hands-On Delight` (`Diegesis`) 3D cooking overlays with shaders OFF and ON (`F8` MakeUp / `F10` Complementary Unbound).
