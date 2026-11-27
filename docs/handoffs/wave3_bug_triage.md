# Wave 3 Bug Triage & Priority Assignments (`0.5.0-wave2` → Wave 3)

> **Source:** Full Wave 1 in-game playtest (M2 Pro macOS client, ~100 FPS baseline / 30–40 FPS shaded) + Wave 2 JAR/dependency audit (`167` CurseForge mods + `2` local mods = `169` JARs, `182` modIds).
> **Already Resolved in Wave 2 Integration (`0.5.0-wave2`):**
> - **Coin Sprites:** Agent 5 deleted legacy `pack/kubejs/assets/lightmanscurrency/textures/item/coin_*.png`, unblocking `synota_core`'s builtin 1:1 Terraria coin pack.
> - **Double Minimap Overlap:** Agent 4 disabled FTB Chunks' corner minimap in `pack/defaultconfigs/ftbchunks/client-config.snbt` so Diorama renders solo.
> - **Spatial GUI Removed (User Decision):** Removed `pack/mods/spatial-gui-forge.pw.toml` and cleaned its lines from `keybindings.txt` due to unfixable 3D-projection bugs with Curios/Backpacks hit-testing, JEI 2D/3D tooltip slicing, tooltip z-order behind drop-shadows, and floating FTB Library buttons. **This clears the way for `Inventory Tabs` in Wave 3 (Agent 5).**
> - **Combat Punchy Trilogy Quarantined (`audit_jars.py` Catch):** `combat-punchy-1.3.6-forge-1.20.1.jar` hard-pins `epicfight = [20.14.17]` while the pack runs `epicfight = 20.15.2` (guaranteed Forge mod-loading crash). Quarantined `combat-punchy`, `punchy-moves`, `punchy`, and `fluid-foolish.pw.toml` so Wave 2 boots cleanly; see Agent 5 Wave 3 notes below.
> - **All 4 Wave 1 Stability Hotfixes Preserved:** `badoptimizations.txt` (`enable_entity_flag_caching: false`), `DistantHorizons.toml` (`_version = 5`, `rendererMode = "DISABLED"`, `generatorPlan = "DISABLED"`), `embeddium-options.json` (`use_advanced_staging_buffers: false`), `fml.toml` (`earlyWindowControl = false`).

---

## Agent 1 — `synota_core` Mod Dev (`feat/synota-core`)

### P0 Playtest UI / Polish Bugs (from Wave 1 Playtest)
1. **Unfamiliar Item Text Overlapping the Locked Banner/Pill:**
   - When holding a locked item (e.g., Iron Pickaxe in Tier 0), AStages/vanilla held-item tooltip text (`Unfamiliar Item`) overlaps `synota_core`'s held-item Locked banner/pill above the hotbar.
   - **Fix:** Raise the vertical Y-offset of `LockedFeedbackClientHandler` / `SynotaHudOverlays`'s held-item lock pill cleanly above Minecraft's held-item tooltip + actionbar text line (or anchor cleanly with extra upward margin whenever the held-item highlight timer is active) so the two elements never collide at any GUI scale (`2`, `3`, or `4`).
2. **Border Shimmer Animation Cuts Off at Top-Right Corner:**
   - On the Locked banner and all similar themed HUD banners/toasts (`FrontierTheme`), the border highlight glint travels across the top edge, cuts short at the top-right corner, and snaps abruptly back to the top-left corner.
   - **Fix:** Rewrite the perimeter glint animation in `FrontierTheme` so it traverses the **entire closed perimeter continuously** (`top left → top right → bottom right → bottom left → top left`) as a single smooth modulo-perimeter loop with zero abrupt stops or resets.
3. **Inline Coin Icons in Death Stakes Toast (and Coin Readouts):**
   - On death, the Death Stakes toast in the top-left currently prints `c`, `s`, `g`, `p` text letters for coin amounts.
   - **Fix:** Render miniature Terraria coin sprites (`coin_copper`, `coin_iron`, `coin_gold`, `coin_emerald` — reusing the 1:1 coin textures already used by Wave 2's Live Coin HUD counter!) inline next to each coin number in the Death Stakes toast (and optionally anywhere else coin amounts appear in HUD toasts).

### Wave 3 Feature & Cross-Mod Sync
4. **Add Wave 2 `terramity` & `skarrier_mobs` IDs to `synota_core` Tags & Discovery Banners:**
   - Reference verified IDs in `docs/handoffs/from_mod_integration.md` §9 (`18` Terramity ores, `10` Terramity bosses, `17` Terramity structures, `8` Skarrier Mobs ores, `9` Skarrier Mobs bosses/elites, `5` Skarrier Mobs structures).
   - Add Tier 2–4 locked ores/items to `tier_2_ores.json` .. `tier_4_ores.json` and `tier_2_locked.json` .. `tier_4_locked.json`, and add signature Terramity/Skarrier boss structures (e.g., `terramity:trial_spire`, `terramity:chthonic_cathedral`, `terramity:court_of_gnomes`, `skarrier_mobs:tunnel_gore_lair_x`) to `StructureDiscoveryHandler`.
5. **Phase 4 Preparation:** Ensure `#synota:soulbound` and `/synota` tags stay aligned with Agent 2's upcoming Phase 4 (Tier 4–5 End & Apex) items/trophies (`void_guardian_trophy`, `apex_guild_trophy`, `convergence_catalyst`). Rebuild `pack/mods/synota_core-1.0.0.jar` via `./scripts/build_companion_mod.sh`.

---

## Agent 2 — Quests, Bosses & Gating (`feat/quests-and-gating`)

### P0 Playtest Bug (from Wave 1 Playtest)
1. **Silence `⚠ Warning: stage tier_0_homestead not recognized!` on First Join:**
   - Screenshot 1 showed the orange AStages warning `⚠ Warning: stage tier_0_homestead not recognized!` above the welcome message because [`01_welcome_and_stages.js`](../pack/kubejs/server_scripts/01_welcome_and_stages.js#L267) calls `AStages.addStageToPlayer(player, 'tier_0_homestead')`, and AStages warns whenever a stage name has zero AStages restrictions registered against it.
   - **Fix:** Either skip calling `AStages.addStageToPlayer` for `tier_0_homestead` (tracking `tier_0_homestead` on KubeJS `player.stages` + `synotaComputeAndSyncHud` defaulting to Tier `0`, and verifying no FTB Quest/AStages check breaks!) OR register a benign/hidden AStages placeholder restriction for `tier_0_homestead` so AStages recognizes the stage cleanly with zero login warning. Also verify `synota.welcome.title` and `synota.welcome.subtitle` display cleanly with no raw translation keys.

### Wave 3 Feature & Progression Scope (Tier 4–5 + Wave 2 Mod Gating)
2. **Gate Wave 2 `terramity` & `skarrier_mobs` Ores, Gear & Bosses (`02b`/`02c`/`02d`):**
   - Use the exact JAR-verified IDs in `docs/handoffs/from_mod_integration.md` §9!
   - Disguise Terramity's **18 ores** and Skarrier Mobs' **8 custom deep ores** (`wrong_deepslate_ore_*`) across Tiers 2–5 so Overworld mining/chest loot cannot skip progression.
   - Soft-loot gate Terramity firearms, bombs (`antimatter_bomb`, `black_hole_bomb`), `terramity:warp_whistle`, `terramity:ocarina_of_power`, `terramity:slot_machine`, Terramity alloy/boss gear, and Skarrier Mobs (`resisteel`, `deep_alloy`, `decayerite`, `invulnerite`, `semi_living_flesh`, `tyrant_armor`) into appropriate Tiers 2–5.
3. **Phase 4 — Tier 4 (`Void & Mastery`) & Tier 5 (`Magitech Convergence`) Implementation:**
   - Register the 5 reserved Phase 4 items from `docs/PROGRESSION_CONTRACT.md` in `00_synota_items.js`: `guild_catchup_t4`, `tech_proof_t4`, `magic_proof_t4`, `void_guardian_trophy`, `apex_guild_trophy` (and document them in `docs/handoffs/from_quests_gating.md` for Agent 5 to paint 16×16 textures!).
   - Author `02d_gating_tier4_5.js`, `04c_bosses_tier4_5.js` (wire `synota:convergence_catalyst` to Agent 1's `/synota convergence <player>` ritual spectacle!), `tier_4_void_mastery.snbt`, `tier_5_magitech_convergence.snbt`, and Tier 4–5 entries in `frontier_guild_market.snbt` (coordinate prices with Agent 3).
   - Keep `var`-only KubeJS syntax and `\\& ` FTB Quests SNBT escaping!

---

## Agent 3 — Skill Tree, Economy & Loot (`feat/skills-and-economy`)

### P0 Playtest Bug (CRITICAL — Empty `K` Skill Tree!)
1. **Fix Pufferfish's Skills `0.19.2` Schema Errors (`K` shows `"There doesn't seem to be anything here... :("`):**
   - Exact `latest.log` errors from Wave 1 playtest:
     ```text
     [puffish_skills] Mod configuration could not be loaded:
     Unused field `anti_farming` at `data` at index 0 at `sources` at `categories/mining/experience.json`
     Unused field `anti_farming` at `data` at index 1 at `sources` at `categories/mining/experience.json`
     Unused field `anti_farming` at `data` at index 0 at `sources` at `categories/farming/experience.json`
     Expected a valid source type at `type` at index 1 at `sources` at `categories/farming/experience.json`
     ```
   - **Verified directly from `puffish_skills-0.19.2-1.20.1-forge.jar`:**
     - `MineBlockExperienceSource` (`puffish_skills:mine_block`) and `BreakBlockExperienceSource` (`puffish_skills:break_block`) do **NOT** accept `anti_farming` in `data` (`combat/experience.json`'s `kill_entity` DOES accept it and loaded with zero errors!). Remove the `anti_farming` blocks from `categories/mining/experience.json` (indices `0` & `1`) and `categories/farming/experience.json` (index `0`).
     - **`puffish_skills:breed_animal` does NOT exist in `0.19.2`!** The complete list of built-in source classes in the installed JAR is:
       `break_block`, `craft_item`, `criterion`, `deal_damage`, `eat_food`, `enchant_item`, `fish_item`, `heal`, `increase_stat`, `kill_entity`, `mine_block`, `shared_kill_entity`, `smelt_item`, `take_damage`.
     - **Fix:** Replace `farming/experience.json` index `1` (`breed_animal`) with `puffish_skills:increase_stat` checking `"stat": "minecraft.custom:minecraft.animals_bred"` (matching the exact working syntax in `exploration/experience.json`!) or `puffish_skills:criterion`.
     - Double-check ALL 4 categories (`combat`, `mining`, `farming`, `exploration`) — `definitions.json`, `skills.json`, `experience.json`, `category.json` — so Pufferfish's Skills loads cleanly with **0 errors and 0 warnings**!

### Wave 3 Economy & Loot Scope
2. **Wave 2 Mod Economy Integration (`terramity`, `skarrier_mobs`, `naturalist`, `animalweights`, `hands-on-delight`):**
   - Add curated Shipping Bin trades for `naturalist` cooked meats (`cooked_venison`, `cooked_mammoth_meat`, `cooked_crab_meat`, `cooked_duck`), `terramity` Tier 2–5 alloys/gems, and `skarrier_mobs` Tier 2–4 drops (maintaining Terraria 100:1 curve & ≥ 2.5× anti-arbitrage margin).
   - Add `terramity` & `skarrier_mobs` boss coin drops / loot-balance rules in `06_loot_balance.js` (and ensure Terramity Overworld chest loot doesn't drop uncurated coins or bypass progression).
3. **Phase 4 Tier 4–5 Economy & Market Pricing Table:**
   - Publish approved Tier 4–5 Frontier Guild Market pricing table (`void_guardian_trophy`, `apex_guild_trophy`, `guild_catchup_t4`, Mekanism / Tier 4–5 cross-branch materials, Cataclysm T4 boss eyes, Tier 4–5 Skill Scholarship) in `docs/handoffs/from_skills_economy.md` for Agent 2.
   - Add Tier 4–5 Shipping Bin trades + Tier 4–5 Bountiful Decree (`frontier_void_mastery`) once Phase 4 tech/magic mods land.

---

## Agent 4 — Mod Integration & Cross-Mod Polish (`feat/mod-integration`)

### P0 Playtest Bug — Eliminate All Remaining Real Keybind Conflicts
All exact keybind translation keys below were verified from the installed Wave 2 JARs. Update `pack/config/defaultoptions/keybindings.txt`:
1. **`key_key.dungeonconfig.open` (`Ctrl + K` → collides with `K` Skill Tree):** Bind to `key.keyboard.unknown` (or `keypad.9`) — players don't need a hotbar shortcut to edit Dungeon Configs.
2. **Sophisticated Core `[` / `]` vs Cataclysm Helmet `[` / Chestplate `]`:**
   - `key_key.sophisticatedcore.transfer_to_storage` (default `[`) and `key_key.sophisticatedcore.transfer_to_inventory` (default `]`) collide directly with `key_key.cataclysm.helmet_ability` (`[`) and `key_key.cataclysm.chestplate_ability` (`]`). Rebind one pair cleanly (e.g., keep `[` / `]` for Sophisticated Storage GUI transfers and move Cataclysm Helmet/Chestplate/Boots/Ability to clean non-colliding keys, OR rebind Sophisticated transfer keys).
3. **Sophisticated Backpacks Upgrade Toggles (`Alt + Z` / `Alt + X` → flagged against `Z` Tinkers Helmet / `X` Iron's Spells Wheel):**
   - Pin `key_key.sophisticatedbackpacks.toggle_upgrade_1` .. `_5` to `key.keyboard.unknown` (or clean `keypad.*` / unused keys) so Forge's Conflicts tab doesn't flag `Z` and `X`.
4. **Botania `Page Up` & Ender IO `Page Down` vs JEI Recipe Pages:**
   - `key_key.botania_corporea_request` (`page.up`) and `key_keybinding.enderio.probe_mode` (`page.down`) conflict with JEI `Previous/Next Recipe Page`. Move Botania Corporea Request & Ender IO Probe Mode to unused keys (e.g., `keypad.7` / `keypad.8` or `slash` / `unknown`).
5. **Refined Storage `Tab` (`focusSearchBar`) vs Vanilla `List Players` (`Tab`):**
   - Check if keeping `Tab` (GUI-only) still shows red in Forge's Conflicts screen; consider moving `key_key.refinedstorage.focusSearchBar` to `key.keyboard.unknown` (since clicking/Ctrl+F works or `backslash`/`grave`) if we want the Conflicts tab squeaky clean.
6. **New Wave 2 Client Mod Keybinds (Verify & Pin Non-Conflicting):**
   - `key_key.presencefootsteps.settings` (Presence Footsteps)
   - `key_key.absoluteafkcinema.toggle`, `key_key.absoluteafkcinema.settings`, `key_key.absoluteafkcinema.nextTrack` (Absolute AFK Cinema)
   - Check `key_key.betterclouds.*` (if any) and verify **0 unintended conflicts** across the entire `keybindings.txt`.

### Wave 3 Feature Scope (Phase 4 Endgame Mods + Recipe Bridges)
7. **Phase 4 Endgame Tech/Magic Mods (Zero Create, Zero AE2!):**
   - Add **Mekanism** + **Mekanism Generators** + **Mekanism Tools** (verify 1.20.1 Forge deps, unify Osmium/Uranium/Fluorite/Tin/Lead/Copper/Steel cleanly in `almostunified/unify.json`, add `mekanism` compat & Tier 4–5 gating IDs to `docs/handoffs/from_mod_integration.md` for Agents 1–3 & 5).
   - Add Phase 4 Branch Proof recipes (`synota:tech_proof_t4`, `synota:magic_proof_t4`, and `synota:convergence_catalyst`) once Agent 2 registers them, and ensure `guild_catchup_t4` stays uncraftable / Market-only.
   - Audit `Terramity` & `Skarrier Mobs` for any ore/ingot/dust unification overlaps with `thermal`/`enderio`/`mekanism` and verify `streams-reflowing` + `terralith` + `tectonic` chunk generation stability.

---

## Agent 5 — Visual Overhaul & Performance (`feat/visuals-and-perf`)

### P0 Playtest Fixes & User Requests (Wave 3)
1. **Add `Inventory Tabs` (Now That `Spatial GUI` Is Removed!):**
   - User approved removing `spatial-gui-forge.pw.toml` (already removed in `0.5.0-wave2`) specifically so we can add **`Inventory Tabs`** (`1.20.1` Forge, `side = "client"`). Add it, verify compatibility with `Curios`, `Sophisticated Backpacks`, `Sophisticated Storage`, `FTB Quests`, `FTB Library`, and `JEI`, and document any keybind for Agent 4.
2. **Pre-Enable Weather Glass Support for All Modded Glass & Silence First-Join Chat Prompt:**
   - Create `pack/config/weatherglass.properties` (exact schema verified from Wave 1 instance):
     - Move all 8 detected mods from `glass_mods_off=` into **`glass_mods_auto=aether,botania,enderio,forbidden_arcanus,malum,mob_grinding_utils,tconstruct,thermal`** (plus check if Wave 2 mods `terramity`, `dustydecorations`, `naturalist`, `sereneseasons` add glass blocks and include their modIds in `glass_mods_auto` too!).
     - Set `glass_mods=true` and `glass_mods_off=` so players immediately get rain/frost on modded glass with zero chat spam.
3. **Silence Terralith's Bisect Hosting Welcome Banner:**
   - Verified directly from `Terralith_1.20.x_v2.5.4.jar`: the welcome ad runs from `data/terralith/functions/toast.mcfunction`.
   - Create `pack/kubejs/data/terralith/functions/toast.mcfunction` containing only a comment (`# Silenced by ScrubNub Synota's Suite`) so first-join chat stays clean and immersive!
4. **Update `pack/config/entityculling.json` With Wave 2 Terramity (10) & Skarrier Mobs (9) Bosses:**
   - Exact IDs are listed in `docs/handoffs/from_mod_integration.md` §11.2 (`terramity:gob`, `super_sniffer`, `ultra_sniffer`, `trial_guardian`, `virtue`, `enchanter_merlin`, `sorceress_circe`, `gundalf`, `duskrok`, `hellrok`; `skarrier_mobs:endorah_*`, `grave_construct*`, `slither_matriarch`, `colossadon`, `tunnel_gore`).
5. **Evaluate `BadOptimizations` + `Epic Fight` Warning & `Dynamic FPS` + `Absolute AFK Cinema`:**
   - `latest.log` logged: `FakeLevel.refLevel is null, so Epic Fight can't override getBiomeManager(). This issue may happens when some mods are installed, such as BadOptimizations (issue #108).` Check `pack/config/badoptimizations.txt` (keep `enable_entity_flag_caching: false` ALWAYS! Evaluate whether `enable_sky_color_caching` or `enable_lightmap_caching` affects Epic Fight shaders/biomes).
   - Verify `dynamic_fps.json` does not throttle `absolute-afk-cinema` to 1 FPS when idle.
6. **Quarantined `Combat Punchy!` / `Punchy!` / `Punchy! Moves` / `Fluid-Foolish` Follow-Up:**
   - `combat-punchy-1.3.6-forge-1.20.1.jar` has a hard exact-version constraint `epicfight = [20.14.17]` while the pack runs `epicfight = 20.15.2`, which blocks Forge from booting.
   - Check CurseForge in Wave 3 for an `epicfight 20.15.2`-compatible Punchy bridge (e.g., `Epic Fight x Punchy!` if it supports 20.15.2) — or leave them out to stay safely on `epicfight 20.15.2` (document recommendation in `from_visuals_perf.md` and ask before downgrading Epic Fight!).
7. **User's Remaining Client Visual Wishlist (Check `from_mod_integration.md` §11.4):**
   - Evaluate `3D Maps` (`maps-3d`) and `Undertale Death Screen` (verify compatibility with `PlayerRevive` downed screen & `Corpse`) if desired.
   - Author 16×16 textures & `en_us.json` entries for Agent 2's 5 Phase 4 `synota:` items as soon as Agent 2 posts them in `from_quests_gating.md` (`guild_catchup_t4`, `tech_proof_t4`, `magic_proof_t4`, `void_guardian_trophy`, `apex_guild_trophy`).

---

## Agent 6 — `synota_oracle` Standalone AI Helper (`feat/synota-oracle`)

### Milestone 2 Scope (Now That Milestone 1 Is Merged & Synced!)
1. **Expand `DiagnosticEngine` for Wave 2 & Phase 3–4 Mods:**
   - Add deterministic multiblock & setup pre-checks for **Botania** (Runic Altar / Alfheim Portal), **Occultism** (Pentacle / Chalk / Sacrificial Bowls), **Malum** (Spirit Altar / Runewood Pedestals), **Forbidden & Arcanus** (Hephaestus Forge pedestals & darkstone pattern), **Refined Storage** (Controller FE / Disk Drive / Cable connectivity), and **Ender IO** (Capacitor missing in Alloy Smelter / SAG Mill).
   - Add Wave 2 `terramity` and `skarrier_mobs` gated ores to the non-X-ray ore masking fallback list (in addition to `#synota:tier_*_ores`).
2. **Build Milestone 2 Proxmox RAG Sidecar (`oracle-service/`):**
   - FastAPI + Docker Compose (`Dockerfile`, `docker-compose.yml`, `.env.example`, README for Proxmox/Pelican deployment) implementing the `POST /v1/ask` contract already wired into `OracleHttpClient.java`.
   - Index our live modpack knowledge base (`docs/PROGRESSION_CONTRACT.md`, `docs/stages_and_tiers.md`, `pack/config/ftbquests/quests/chapters/*.snbt`, `pack/kubejs/server_scripts/*.js`, `pack/kubejs/data/shippingbin/trades/*.json`, `docs/handoffs/from_mod_integration.md`) into a lightweight local vector/BM25 hybrid index so answers cite exact Synota recipes, market prices, and tier gates with near-zero hallucination!
3. **Optional Client Oracle Panel (Milestone 2b):**
   - If adding an optional client-side Oracle chat/inspector keybind GUI while preserving `displayTest="IGNORE_ALL_VERSION"` (server-only compatibility!), document the exact keybind in `docs/handoffs/from_oracle.md` for Agent 4.
