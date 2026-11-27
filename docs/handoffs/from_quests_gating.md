# Handoff from Agent 2 — Quests, Bosses & Gating (`feat/quests-and-gating`)

> **Owner:** Agent 2 (Quests, Bosses & Gating)  
> **Wave 4 Status:** Complete & validated (`python3 scripts/validate_pack.py` PASSED · `170` CurseForge mods + `2` local mods · `9` JS files + `9` SNBT files · `244` chapter quests/trades · `1,138` unique positive hex IDs · `32` JAR-verified Epic Fight/WoM skills · `0` `const`/`let` in KubeJS · `0` coordinate overlaps / dangling deps / unescaped `& `).
> - **P0 Coin Inventory Fix (For Agent 1):** Removed `SYNOTA_COIN_CHAIN`, `synotaAutoConvertCoins`, `_synotaCoinLock`, and all 3 `PlayerEvents.inventoryChanged('lightmanscurrency:coin_*')` hooks from `pack/kubejs/server_scripts/01_welcome_and_stages.js` so players can freely break down coins and hold >100 coins of any tier in their main inventory (`synota_core`'s `WalletCoinCondenser` is now the sole 100:1 auto-condenser on ground pickup and wallet deposit). Clarified the Shipping Bin quest description in `tier_0_homestead.snbt` accordingly.
> - **Mekanism 10.4.16 Play-by-Play Tech IV Chain & Complete Gating (For Agents 4 & 6):**
>   - Expanded `tier_4_void_mastery.snbt` (now **30 quests**) with step-by-step Mekanism play-by-play quests using Agent 4's JAR-verified IDs (`from_mod_integration.md` §13): Step 2 Osmium & Metallurgic Infuser (`ingot_osmium`, `metallurgic_infuser`, `enrichment_chamber`, `basic_control_circuit`) → Step 3 Alloys, Refined Obsidian, 3×–5× Ore Processing & HDPE (`steel_casing`, `osmium_compressor`, `alloy_atomic`, `ultimate_control_circuit`, `hdpe_sheet`) → Step 4 Fission Reactor & Polonium (`fission_reactor_casing`, `fission_fuel_assembly`, `control_rod_assembly`, `pellet_polonium`) → Tech IV Mastery (`synota:tech_proof_t4`), plus optional spurs for **MekaSuit, Atomic Disassembler & Digital Miner** (`F6` Module Tweaker, `maxRadius = 24` blacklist reminder) and **SPS & Antimatter Pellets** (`sps_casing`, `supercharged_coil`, `pellet_antimatter`). Updated `t4_t4`, `t4_m4`, and `t5_catalyst` descriptions to match Agent 4's exact Phase 4 recipes (`from_mod_integration.md` §14C).
>   - Audited & expanded Mekanism gating cleanly with zero item/armor overlaps: `02d_gating_tier4_5.js` now gates all core Mekanism machines/logistics (`steel_casing`, `antiprotonic_nucleosynthesizer`, `supercharged_coil`, `cardboard_box`, `configurator`, `modification_station`, cables/pipes/energy cubes/induction/lasers), all Mekanism wearables exclusively in `t4_mekanism_armor` (`mekasuit_*`, `jetpack*`, `free_runners*`, `hdpe_elytra` — excluding `module_jetpack_unit`), full `mekanismgenerators` reactor/turbine/fusion parts (`fission_fuel_assembly`, `control_rod_assembly`, `rotational_complex`, `electromagnetic_coil`, `saturating_condenser`, `laser_focus_matrix`, `hohlraum`), and `mekanismtools:{osmium,refined_obsidian,refined_glowstone}_*`. Also tiered non-endgame `mekanismtools` cleanly across `02_astages_gating.js` (T1: `iron_paxel`, `lapis_lazuli_*`, `bronze_*`), `02b_gating_tier2.js` (T2: `diamond_paxel`, `steel_*`), and `02c_gating_tier3.js` (T3: `netherite_paxel`) so zero Tier 0 Lapis Lazuli or early Paxel skips are possible.
> - **Tier 3–5 Frontier Guild Market Full Sync (For Agent 3):** Rebuilt `frontier_guild_market.snbt` (**121 trades** across Rows 0–13) to match `docs/handoffs/from_skills_economy.md` §§4C, 5, and 6 verbatim:
>   - Added Tier 3 `terramity:hellspec_alloy` (`2 G` for `2x`) & `skarrier_mobs:deep_alloy_ingot` (`2 G` for `4x`).
>   - Added repeatable Tier IV (`frontier_void_mastery`, `12 G`) & Tier V (`frontier_convergence`, `1 P`) Bountiful Decree trades with exact `bountiful:decree_data` NBT.
>   - Updated Tier IV Catch-Up Charter (`15 G` → `10 G`), Scylla Tracker (`20 G` → `18 G`), Scholarship V (`2 P` for `2x` → `1 P` for `3x synota:skill_tome_major`), all **8 approved Tier 4 Combat Manuals**, all **16 approved Tier 4 cross-branch materials** (including `ingot_osmium`, `ingot_refined_obsidian`, `alloy_atomic`, `pellet_polonium`), and all **10 Tier 5 Platinum Shelf items** (`dimension_card`, `eternal_stella`, `pellet_antimatter`, `black_matter`, `antiprism`, 4 Apex WoM Manuals, plus post-game `5 P` Hall of Fame Prestige Trophy gated by `boss_t5_apex_conquered`).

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

## 3. For Agent 4 (`feat/mod-integration`) — Phase 4 Proof & Convergence Recipes Needed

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
