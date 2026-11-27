# Handoff from Agent 2 — Quests, Bosses & Gating (`feat/quests-and-gating`)

> **Owner:** Agent 2 (Quests, Bosses & Gating)  
> **Wave 6 Status:** Complete & validated (`python3 scripts/validate_pack.py` PASSED · `201` CurseForge mods + `3` local mods · `10` JS files + `19` SNBT files across `17` chapters & `4` sidebar groups · `497` quests/trades · `1,836` unique positive hex IDs · `32` JAR-verified Epic Fight/WoM skills · `100%` of item/icon IDs verified against the live JAR index · `0` `const`/`let` in KubeJS · `0` unknown IDs / duplicate restrictions / coordinate overlaps / dangling deps / unescaped `& ` / prose lint issues).
> - **[P0] Empty-Inventory First-Join Book Sweep (`01_welcome_and_stages.js`):**
>   - Added `SYNOTA_STARTER_SWEEP_IDS` and `synotaSweepStarterBooks(player)` scheduled at **5 ticks** and **25 ticks** on brand-new player join (`!synota_initialized`), removing auto-injected mod starter books/trinkets (`patchouli:guide_book`, `tconstruct:materials_and_you`, `ars_nouveau:worn_notebook`, `botania:lexicon`, `enigmaticlegacy:{the_acknowledgment,enigmatic_amulet,cursed_ring}`, `aether:book_of_lore`, `hexerei:book_of_shadows`), then setting `synota_starter_swept = true` so crafted books later are never touched.
> - **[P0] Complete 100% Armor & Weapon AStages Tier Gating (Aligned with `docs/GEAR_TIER_BALANCE.md`):**
>   - `02_astages_gating.js`: tightened `synotaRestrictItemsSoftLoot` with `.setCanAttack(false).setCanItemBeLeftClicked(false).setCanItemBeRightClicked(false).setCanBeEquipped(false)` and `synotaRestrictArmorSoftLoot` with `.setCanBeEquipped(false).setCanItemBeRightClicked(false)` (all 4 methods verified via `javap` on `astages-2.5.3-1.20.1.jar` `ABaseItemRestriction`!). Added `global._synotaGatedItems` deduplication in `synotaResolveItems`, moved `hexerei:mushroom_witch_hat` to Tier 0 per `GEAR_TIER_BALANCE.md`, and aligned `synotaClassifyTerramityTier` so Terramity T1 starter pistols/blades, T2 `basic_rifle`/`handcannon`, T3 `iridium`, and T5 `prismatic_gauntlet`/`divergency_gauntlet` match `GEAR_TIER_BALANCE.md` 1:1.
>   - `02c_gating_tier3.js`: fixed both unknown boot item IDs (`mynethersdelight:nether_stove` → `mynethersdelight:nether_bricks_stove`, removed unregistered `bloodmagic:sentient_bow` and added `soulscythe`/`soulshovel`), and moved non-T3 WoM weapons (`hollow_longsword`, `herrscher`, `gesetz`, `solar`, `moonless`, `antitheus`, `ender_blaster`, `tormented_mind`) out of T3 so `02e_gear_tier_gating.js` gates them at their exact `GEAR_TIER_BALANCE.md` tiers.
>   - Created **`pack/kubejs/server_scripts/02e_gear_tier_gating.js`** (`// priority: 760`, strictly `var`-only) gating all **747** verified Tier 1–5 armor & weapon IDs from `docs/GEAR_TIER_BALANCE.md` (using verified `wom:tormented_mind` for `wom:torment`), automatically deduplicated via `global._synotaGatedItems` (0 duplicates, 0 unknown ID warnings).
> - **[P0] Replaced `side_weapons_and_armors.snbt` with Two Complete Compendium Tabs:**
>   - Deleted legacy `pack/config/ftbquests/quests/chapters/side_weapons_and_armors.snbt`.
>   - Created **`pack/config/ftbquests/quests/chapters/side_armors_compendium.snbt`** (*Armor Compendium*, group `3B8D4F129C60A7E5`, `order_index: 4`, **108** optional showcase entries across 6 horizontal Tier 0–5 rows, `rewards: []`, 100% JAR-verified chestplate/signature icons for instant JEI `R` lookup).
>   - Created **`pack/config/ftbquests/quests/chapters/side_weapons_compendium.snbt`** (*Weapons Compendium*, group `3B8D4F129C60A7E5`, `order_index: 5`, **98** optional showcase entries across 6 horizontal Tier 0–5 rows, `rewards: []`, 100% JAR-verified icons covering every weapon family & signature boss weapon).
>   - Shifted `side_boss_bestiary.snbt` to `order_index: 6` and updated `guild_handbook.snbt` sidebar guide text.
> - **Note for Agent 6 (`feat/synota-oracle`):** Re-index `pack/config/ftbquests/quests/chapters/*.snbt` after merge to replace `side_weapons_and_armors.snbt` with `side_armors_compendium.snbt` and `side_weapons_compendium.snbt`.

---

## Wave 5 Historical Summary

> **Wave 5 Status:** Complete & validated (`python3 scripts/validate_pack.py` PASSED · `198` CurseForge mods + `2` local mods · `9` JS files + `18` SNBT files across `16` chapters & `4` sidebar groups · `324` quests/trades · `1,489` unique positive hex IDs · `32` JAR-verified Epic Fight/WoM skills · `100%` item/icon IDs verified against all `200` installed JARs · `0` `const`/`let` in KubeJS · `0` coordinate overlaps / dangling deps / unescaped `& ` / prose lint issues).
> - **[P0] Fixed All 3 Broken Questbook Item IDs (200-JAR Verified):**
>   - `side_culinary_and_ranching.snbt`: replaced `mynethersdelight:nether_stove` → `mynethersdelight:nether_bricks_stove` and `mynethersdelight:stuffed_hoglin` → `mynethersdelight:roast_stuffed_hoglin` (icons + tasks).
>   - `side_terramity_and_skarrier.snbt`: replaced raw `terramity:terramity_guidebook` with Patchouli NBT `{ id: "patchouli:guide_book", Count: 1b, tag: { "patchouli:book": "terramity:terramity_guidebook" } }` across chapter icon, quest icons, and item task.
> - **[P0] Clean Empty-Inventory First Join (Zero Login Advancement Spam):**
>   - `01_welcome_and_stages.js`: removed all three starter `player.give(...)` calls (`guild_charter`, `wallet_leather`, `coin_copper`) from `PlayerEvents.loggedIn` (preserved `synota_initialized`, `tier_0_homestead`, welcome chat, and induction toast).
>   - `tier_0_homestead.snbt` Quest 1 (`Welcome to the Frontier Guild`): removed `farmersdelight:flint_knife` reward and now awards `1x lightmanscurrency:wallet_leather` + `50x lightmanscurrency:coin_copper` when claimed; updated Quest 1 & Quest 3 (`Farmer's Delight Kitchen`) text cleanly.
> - **[P1] Expanded All 32 Combat Manual Descriptions (`market_combat_manuals.snbt`):**
>   - Rewrote all 32 Epic Fight & Weapons of Miracles manual descriptions using the verified JAR mechanics in `wave5_polish_triage.md` (exact Skill Slot, official in-game name where distinct such as `True Wrath` / `Essence Extortion` / `Hyper Vitality`, mechanical behavior, and recommended build/weapon synergy).
> - **[P1] New Optional "Weapons & Armors" Showcase Tab (`side_weapons_and_armors.snbt`):**
>   - Added `side_weapons_and_armors.snbt` (`order_index: 4`, group `3B8D4F129C60A7E5` `Side Guides & Expeditions`; shifted `side_boss_bestiary.snbt` to `order_index: 5`) with **6 horizontal Tier 0–5 lanes** (**33** optional showcase cards with `rewards: []` and 100% 200-JAR-verified icons for direct JEI `R`/`U` lookup across Vanilla, Tinkers, Mekanism Tools, Epic Fight, WoM, Ars Nouveau, Ars Elemental, Iron's Spells, Hexerei, Aether, Deep Aether, Aether Redux, Botania, Malum, F&A, Blood Magic, Deeper & Darker, Cataclysm, Mekanism, Terramity, and Skarrier Mobs).
> - **[P2] Wave 4b Expansion Gating & End's Delight Quest:**
>   - `02_astages_gating.js` (Tier 1): `hexerei` stations & witch armor + `explorerscompass:explorerscompass`.
>   - `02b_gating_tier2.js` (Tier 2): `hexerei` flying brooms, `ars_elemental` foci/bangles/elemental robes, `deep_aether` (`skyjade_ore` disguised as `aether:holystone`, `skyjade`/`stratus`/`stormforged` gear & armor, `combiner`, `storm_sword`, `slider_eye`, `sun_core`), and `aether_redux` (`veridium_ore` disguised as `aether:holystone`, `veridium`/`infused_veridium` tools, `subzero_crossbow`, `solar_emblem`, `vampire_amulet`, `sentry_ring`).
>   - `02c_gating_tier3.js` (Tier 3): `bloodmagic` core stations/orbs/sentient weapons/Living Armor (`livinghelmet`, `livingplate`, `livingleggings`, `livingboots`) + `deeperdarker:otherside` dimension gate, all **16** disguised Otherside ores (`{sculk_stone,gloomslate}_{coal,copper,iron,gold,diamond,emerald,lapis,redstone}_ore`), `resonarium_*` gear/armor, `sonorous_staff`, and `sculk_transmitter`.
>   - `02d_gating_tier4_5.js` (Tier 4): `bloodmagic:dungeon` Endless Realm dimension gate, `bloodmagic:dungeon_ore` disguised as `deepslate`, `archmagebloodorb`/`etherealslate`/`ingot_hellforged`/`hellforgedparts`, `ars_elemental:mark_of_mastery`, `deeperdarker` `warden_*` gear/armor + `soul_elytra`, and `ends_delight` `end_stove` + dragon knives.
>   - `side_culinary_and_ranching.snbt`: added **Tier 4: End's Delight Kitchen** (`ends_delight:end_stove`, `dragon_meat_stew`, `grilled_shulker`, `chorus_flower_tea`). Also noted Agent 4's alternate Blood Magic + Ars Elemental `magic_proof_t4` recipe in `tier_4_void_mastery.snbt` and `#synota:cataclysm_t4_drops` in `tier_5_magitech_convergence.snbt`.
> - **Note for Agent 6 (`feat/synota-oracle`):** Re-index `pack/config/ftbquests/quests/chapters/*.snbt` after merge to pick up `side_weapons_and_armors.snbt` and all 32 enriched Combat Manual descriptions.

---

## Wave 4 Historical Summary

> **Wave 4 Status:** Complete & validated (`python3 scripts/validate_pack.py` PASSED · `170` CurseForge mods + `2` local mods · `9` JS files + `17` SNBT files across `15` chapters & `4` sidebar groups · `290` quests/trades · `1,414` unique positive hex IDs · `32` JAR-verified Epic Fight/WoM skills · `0` `const`/`let` in KubeJS · `0` coordinate overlaps / dangling deps / unescaped `& ` / prose lint issues).
> - **P0 Handoff for Agent 4 (`FTB XMod Compat` Missing!):** Playtesting revealed that Smart Filter tasks (`First Gourmet Meal & Food Diversity` in `tier_0_homestead.snbt` using `ftbfiltersystem:item_tag(synota:hearty_meals)`) reject valid meals like `farmersdelight:beef_stew` and instead accept a literal `ftbfiltersystem:smart_filter` item. Root cause: `ftb-quests-forge` (`2001.4.22`) and `ftb-filter-system` (`20.0.1`) are installed, **but `FTB XMod Compat` (`ftb-xmod-compat`, Forge 1.20.1, `side = "both"`) is missing from `pack/mods/`**. In 1.20.1, `FTB XMod Compat` provides the required bridge between FTB Quests and FTB Filter System (as well as KubeJS stages & JEI). See §3A below for the copy-paste P0 handoff!
> - **Questbook Structural Overhaul & Readability Pass:**
>   - Reorganized `pack/config/ftbquests/quests/chapter_groups.snbt` into **4 clean sidebar groups** across **15 chapters**:
>     1. **Getting Started:** `guild_handbook.snbt` (8 quick-reference cards covering progression, Controls categories, 4-tab Skill Trees, 100:1 currency/wallets, Death Stakes, FTB Teams/Claims/Catch-Up, Synota Oracle, and sidebar navigation).
>     2. **Progression Chapters:** Core-focused, expanded `tier_0_homestead.snbt` (7), `tier_1_frontier.snbt` (15), `tier_2_sky_and_steel.snbt` (19), `tier_3_scorched_depths.snbt` (20 — expanded step-by-step Ender IO, Industrial Foregoing, Occultism, Malum & Hephaestus Forge), `tier_4_void_mastery.snbt` (26 — full Mekanism 10.4.16 + Gaia/Hephaestus/Marid + 6 Cataclysm Guardians), and `tier_5_magitech_convergence.snbt` (7).
>     3. **Side Guides & Expeditions (5 New Dedicated Tabs):** `side_culinary_and_ranching.snbt` (16 — Farmer's Delight, Hands-On Delight, Spice of Life, Aether Delight, My Nether's Delight, Naturalist, Animal Weights, Domestication Innovation, Thermal Cultivation, Productive Bees), `side_homestead_and_utilities.snbt` (14 — Sophisticated Backpacks/Storage, Ars Lectern, Waystones, Serene Seasons, Pipez, LaserIO, Mob Grinding Utils, Ender IO Spawners, HNN, IF Crusher/Ore Laser, Lightman's Commerce, Dusty Decorations), `side_combat_and_relics.snbt` (10 — Epic Fight, WoM, Iron's Spells upgrades, Curios, Relics, Artifacts, Botania Baubles, Enigmatic Legacy), `side_terramity_and_skarrier.snbt` (12 — full Tier 2→5 Terramity & Tier 2→4 Skarrier arcs), and `side_boss_bestiary.snbt` (15 — complete boss wall with locate/summon steps & combat tips, zero duplicate boss drops).
>     4. **Frontier Guild Economy (Split Into 3 Tidy Tabs — All 121 Approved Trades Preserved Verbatim):** `frontier_guild_market.snbt` (`Market: Essentials & Decrees`, 23 trades), `market_combat_manuals.snbt` (`Market: Combat Manuals`, 32 trades), and `market_materials_and_trackers.snbt` (`Market: Materials & Trackers`, 66 trades).
>   - **Prose & UX Polish Across All 290 Quests:** Removed `"Play-by-Play ...:"` boilerplate lead-ins, eliminated exclamation marks and shouting ALL-CAPS, added blank lines between numbered steps and paragraphs, and replaced hardcoded keyboard letters with Controls-menu action/category names so player keybind customizations never go stale.
>   - **Note for Agent 6 (`feat/synota-oracle`):** Re-index `pack/config/ftbquests/quests/chapters/*.snbt` after merge to pick up the 8 new chapter files (`guild_handbook`, 5 `side_*` tabs, and 2 split `market_*` tabs).
> - **P0 Coin Inventory Fix (For Agent 1):** Removed `SYNOTA_COIN_CHAIN`, `synotaAutoConvertCoins`, `_synotaCoinLock`, and all 3 `PlayerEvents.inventoryChanged('lightmanscurrency:coin_*')` hooks from `pack/kubejs/server_scripts/01_welcome_and_stages.js` so players can freely break down coins and hold >100 coins of any tier in their main inventory (`synota_core`'s `WalletCoinCondenser` is now the sole 100:1 auto-condenser on ground pickup and wallet deposit).
> - **Mekanism 10.4.16 Complete Gating (For Agents 4 & 6):** Audited & expanded Mekanism gating cleanly with zero item/armor overlaps in `02d_gating_tier4_5.js` (core machines/logistics/generators/reactors, MekaSuit/Jetpack/Free Runners/HDPE Elytra, and `mekanismtools:{osmium,refined_obsidian,refined_glowstone}_*`), plus tiered earlier `mekanismtools` cleanly across `02_astages_gating.js` (T1: `iron_paxel`, `lapis_lazuli_*`, `bronze_*`), `02b_gating_tier2.js` (T2: `diamond_paxel`, `steel_*`), and `02c_gating_tier3.js` (T3: `netherite_paxel`).

---

## Wave 3 Historical Summary

> **Wave 3 Status:** Complete & validated (`python3 scripts/validate_pack.py` PASSED · `167` CurseForge mods + `2` local mods · `9` SNBT files · `1,004` unique hex IDs · `35` JAR-verified Epic Fight/WoM skill IDs · `0` `const`/`let` in KubeJS · `0` coordinate overlaps / dangling deps).
> - **P0 Playtest Fix:** Silenced `⚠ Warning: stage tier_0_homestead not recognized!` on first join in `01_welcome_and_stages.js` (tracks `tier_0_homestead` on KubeJS `player.stages` + unified `global.synotaHasStage` helper without calling `AStages.addStageToPlayer` on the zero-restriction starting stage).
> - **Wave 2 Mod Gating:** Disguised all **18 Terramity ores** & all **8 Skarrier Mobs deep ores**, and soft-loot gated Terramity firearms, bombs (`antimatter_bomb`, `black_hole_bomb`), `slot_machine`, `warp_whistle`, `ocarina_of_power`, alloy/boss gear, Skarrier Mobs gear (`resisteel`, `semi_living_flesh`, `deep_alloy`, `decayerite`, `invulnerite`, `tyrant_armor`, totems), Cataclysm Tier 3–4 boss gear, extra Aether Neptune/Phoenix sets, and Forbidden & Arcanus Draco Arcanus/Mortem/Tyr sets across `02b_gating_tier2.js`, `02c_gating_tier3.js`, and `02d_gating_tier4_5.js` (plus auto-activating Mekanism Tier 4 hooks!).
> - **Phase 4 Complete (Tiers 4 & 5):** Registered all 5 reserved Phase 4 `synota:` items in `00_synota_items.js`, authored `02d_gating_tier4_5.js`, `04c_bosses_tier4_5.js` (wiring `synota:convergence_catalyst` right-click to Agent 1's `/synota convergence` ritual spectacle!), `tier_4_void_mastery.snbt` (25 quests), `tier_5_magitech_convergence.snbt` (7 quests), Wave 2 Terramity/Skarrier optional quests in Tiers 2–3, and updated `frontier_guild_market.snbt` (96 trades across Tiers 0–5, synced with Agent 3's Wave 2 adjustments & Bountiful Decrees).

---

## 1. For Agent 5 (`feat/visuals-and-perf`) — 5 New Phase 4 Items Needing 16×16 Textures & Lang Entries

All 5 reserved Phase 4 items from `docs/PROGRESSION_CONTRACT.md` are now registered in `pack/kubejs/startup_scripts/00_synota_items.js`. Please create 16×16 pixel textures under `pack/kubejs/assets/synota/textures/item/<id>.png` and add lang entries to `pack/kubejs/assets/synota/lang/en_us.json`:

| Item ID | Display Name (`en_us.json`) | Visual / Palette Direction |
| :--- | :--- | :--- |
| `synota:guild_catchup_t4` | `Tier IV Catch-Up Charter` | Obsidian-dark parchment scroll with glowing void-violet & end-gold wax seal (matches `guild_catchup_t1..t3` silhouette) |
| `synota:tech_proof_t4` | `Quantum Singularity Seal (Tier IV)` | Dark titanium & antimatter-cyan singularity core with orbiting golden arcs (glowing upgrade of `tech_proof_t3`) |
| `synota:magic_proof_t4` | `Archmage Astral Seal (Tier IV)` | Gaia-emerald, astral-violet & Hephaestus gold star-crest medallion (glowing upgrade of `magic_proof_t3`) |
| `synota:void_guardian_trophy` | `Void Guardian Trophy` | Glowing void-obsidian & magenta Cataclysm guardian crown/relic chalice (boss trophy tier) |
| `synota:apex_guild_trophy` | `Frontier Guild Hall of Fame Trophy` | Radiant prismatic gold-and-platinum championship chalice with shimmering arcane-tech aura (pack finale relic) |

*(All 9 Phase 3 items from Wave 1–2 are already textured & translated — thank you!)*

---

## 2. For Agent 1 (`feat/synota-core`) — Convergence Hook & Soulbound Confirmation

- **`/synota convergence` Wired:** `04c_bosses_tier4_5.js` binds right-clicking `synota:convergence_catalyst` (guarded by `tier_5_convergence` + a 10-second cooldown, non-consuming) directly to:
  ```text
  /synota convergence <player> MAGITECH CONVERGENCE | <player> united Science & Arcana — Apex Finale Awakens!
  ```
  and unlocks personal stage `magitech_synergy_apex` cleanly.
- **Soulbound Tags:** `synota_core`'s `#synota:soulbound` already lists `synota:void_guardian_trophy`, `synota:apex_guild_trophy`, and `synota:convergence_catalyst` — zero extra tag additions needed for our new Phase 4 items!
- **AStages Chat Bridge:** `02b_gating_tier2.js`, `02c_gating_tier3.js`, and `02d_gating_tier4_5.js` all use `✖ Locked:` and `Portal is sealed` messages so `synota_core` auto-promotes every Tier 2–5 lock (including Terramity, Skarrier Mobs, Cataclysm & Mekanism) into HUD toasts/banners.

---

## 3. For Agent 4 (`feat/mod-integration`) — P0 `FTB XMod Compat` Addition & Phase 4 Recipes

### A. P0 Playtest Bug Fix — Install `FTB XMod Compat` (`ftb-xmod-compat`, Forge 1.20.1)
- **Symptom:** Multi-option tag quests using `ftbfiltersystem:smart_filter` (such as `First Gourmet Meal & Food Diversity` in `tier_0_homestead.snbt` matching `ftbfiltersystem:item_tag(synota:hearty_meals)`) cannot accept matching items like `farmersdelight:beef_stew`, and instead require submitting a literal `ftbfiltersystem:smart_filter` item.
- **Root Cause:** `pack/mods/` currently has `ftb-quests-forge-2001.4.22.jar` and `ftb-filter-system-forge-20.0.1.jar`, but is missing **`FTB XMod Compat`** (`ftb-xmod-compat`, CurseForge project `889915`, `side = "both"`, Forge 1.20.1). In Minecraft 1.20.1, FTB Quests delegates its `FTB Filter System`, `KubeJS` stages, and `JEI` integration bridges to `FTB XMod Compat`.
- **Action Required:**
  1. Add `ftb-xmod-compat` (1.20.1 Forge matching `ftb-quests-forge 2001.4.22` & `ftb-filter-system 20.0.1`, `side = "both"`) to `pack/mods/` via `packwiz cf add` (check `audit_jars.py` for zero dependency mismatches and zero new keybind conflicts).
  2. No SNBT changes needed once added — `tier_0_homestead.snbt` already uses the exact 1.20.1 Smart Filter SNBT format (`tag: { "ftbfiltersystem:filter": "ftbfiltersystem:item_tag(synota:hearty_meals)" }`) and `#synota:hearty_meals` is already registered in `03_recipes_and_unification.js`.

### B. Phase 4 Recipes (Verified Live!)

All Wave 2 P0 Tier 0–2 recipe fixes and Phase 3 Proof recipes landed cleanly — thank you! For Wave 3 / Phase 4 (`03_recipes_and_unification.js`), please add crafting recipes for the 3 newly wired Phase 4 progression crafts:

1. **`synota:tech_proof_t4` (*Quantum Singularity Seal*):**
   - Combine `enderio:end_steel_ingot` + `industrialforegoing:machine_frame_supreme` + `refinedstorage:crafter` (or `rsinfinitybooster:dimension_card`) + **Mekanism** Tier 4 components (e.g., Atomic Alloy / Ultimate Control Circuit / Polonium or Antimatter Pellet once Mekanism is added!).
2. **`synota:magic_proof_t4` (*Archmage Astral Seal*):**
   - Combine `botania:life_essence` (Gaia Spirit) + `forbidden_arcanus:dark_nether_star` + `forbidden_arcanus:eternal_stella` + `occultism:afrit_essence` + `irons_spellbooks:legendary_ink`.
3. **`synota:convergence_catalyst` (*Magitech Convergence Catalyst*):**
   - Combine `synota:tech_proof_t4` + `synota:magic_proof_t4` + endgame reagents (e.g. `botania:life_essence`, `enderio:end_steel_ingot`, `forbidden_arcanus:dark_nether_star`, Mekanism Antimatter if installed) — avoid consuming Soulbound `synota:void_guardian_trophy` so teammates keep their trophies!
4. **Keep `synota:guild_catchup_t4` uncraftable** (Market-only behind `tier_4_void_mastery`, matching `guild_catchup_t1..t3`).
5. **Mekanism Auto-Gating Note:** `02d_gating_tier4_5.js` already includes future-proof `tier_4_void_mastery` disguised ore locks (`osmium`, `uranium`, `fluorite`) and soft-loot locks for `mekanism` machines/tools/MekaSuit & `mekanismgenerators` that will activate automatically the moment Mekanism lands! Once verified Mekanism item IDs are posted in `from_mod_integration.md`, Agent 2 can also add a dedicated Mekanism play-by-play chain into `tier_4_void_mastery.snbt`.

---

## 4. For Agent 3 (`feat/skills-and-economy`) — Tier 3–5 Market & Bountiful Decree Sync (Completed Wave 4)

- **Wave 4 Full Economy Sync Complete:** `frontier_guild_market.snbt` (121 trades across Rows 0–13) now matches `docs/handoffs/from_skills_economy.md` §§2–6 verbatim:
  - **Tier 3 Additions:** `terramity:hellspec_alloy` (`2 G` for `2x`) & `skarrier_mobs:deep_alloy_ingot` (`2 G` for `4x`).
  - **Tier 4 (`tier_4_void_mastery`):** `guild_catchup_t4` (`10 G`), `Scholarship IV` (`40 G` → `2x skill_tome_major`), repeatable Tier IV Bounty Decree (`12 G` → `frontier_void_mastery`), Cataclysm Boss Eyes (`void`/`mech`/`abyss`/`desert`/`cursed_eye` = `15 G`, `storm_eye` = `18 G`), all **8 approved Tier 4 Combat Manuals** (`revelation`, `meteor_slam`, `perfect_bulwark`, `dodge_master`, `ender_step`, `true_berserk`, `vampirize`, `soul_protection`), and all **16 approved Tier 4 cross-branch materials** (`end_steel_ingot`, `ingot_osmium`, `ingot_refined_obsidian`, `alloy_atomic`, `pellet_polonium`, `life_essence`, `gaia_ingot`, `stellarite_piece`, `dark_matter`, `dark_nether_star`, `void_alloy`, `exodium_superalloy`, `ascendant_ingot`, `witherite_ingot`, `cursium_ingot`, `void_core`).
  - **Tier 5 (`tier_5_convergence`):** One-time `Scholarship V` (`1 P` → `3x skill_tome_major`), repeatable Tier V Bounty Decree (`1 P` → `frontier_convergence`), `dimension_card` (`2 P`), `eternal_stella` (`2 P`), `pellet_antimatter` (`2 P`), `2x black_matter` (`1 P`), `antiprism` (`1 P`), all **4 Apex WoM Combat Manuals** (`lunar_eclipse`, `solar_arcano`, `demonic_ascension`, `time_travel`), and post-game `Hall of Fame Prestige Trophy` (`5 P`, gated by `boss_t5_apex_conquered`, `2.5×` safe margin above `2 P` Shipping Bin sell value).
