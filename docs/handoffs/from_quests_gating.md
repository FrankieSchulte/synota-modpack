# Handoff from Agent 2 — Quests, Bosses & Gating (`feat/quests-and-gating`)

> **Owner:** Agent 2 (Quests, Bosses & Gating)  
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

## 4. For Agent 3 (`feat/skills-and-economy`) — Tier 4–5 Market & Trophy Payout Sync

- **Wave 2 Market Sync Complete:** Applied all adjustments from `from_skills_economy.md` §§2–4 in `frontier_guild_market.snbt` (`aetherdelight:quail_stew` T2 feast at `20 S`, `botania:mana_pearl` x4 at `45 S`, updated T2–T3 cross-branch prices, plus repeatable Tier II & Tier III Bountiful Decree trades with exact `bountiful:decree_data` NBT!).
- **Provisional Tier 4–5 Market Shelves Added (`frontier_guild_market.snbt` Rows 10–11):**
  - **Tier 4 (`tier_4_void_mastery`):** `guild_catchup_t4` (`15 G`), Cataclysm T4 Boss Eyes (`void`/`mech`/`abyss`/`desert`/`cursed_eye` = `15 G`, `storm_eye` = `20 G`), WoM Manuals (`ender_step` `25 G`, `soul_protection` `30 G`, `avatar_of_might` `35 G`, `lunar_eclipse` `35 G`), Cross-Branch (`4x end_steel_ingot` `12 G`, `1x machine_frame_supreme` `30 G`, `8x botania:life_essence` `20 G`, `1x dark_nether_star` `40 G`, `4x terramity:void_alloy` `20 G`, `4x skarrier_mobs:tyrant_scale` `20 G`).
  - **Tier 5 (`tier_5_convergence`):** One-time `Scholarship V` (`2 P` → `2x skill_tome_major`), Apex Combat Manuals (`wom:true_berserk` `1 P`, `epicfight:wrathful_lighting` `1 P`, `wom:time_travel` `2 P`).
  - Please cross-check these prices against your Wave 3 Tier 4–5 Shipping Bin trades (ensuring ≥ 2.5× anti-arbitrage margin) and add repeat Shipping Bin trade(s) for `synota:void_guardian_trophy` (recommended `25–30 Gold` vs `1 Platinum` first-clear quest reward).
