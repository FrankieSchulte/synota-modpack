# Wave 10 Full-Loop Balance & Anti-Exploit Audit

**Branch**: `feat/skills-and-economy`  
**Currency Baseline (`pack/config/lightmanscurrency/MasterCoinList.json`)**:  
`1 coin_copper = 1c` · `1 coin_iron (Silver) = 100c` · `1 coin_gold = 10,000c` · `1 coin_emerald (Platinum) = 1,000,000c`  
*(Verified: `coin_diamond` and `coin_netherite` are excluded from `MasterCoinList.json`, stripped from loot, and have removed recipes.)*

---

## Executive Summary

| Domain | P0 Exploits | P1 Balance Bugs | P2 Polish | Status |
|---|---:|---:|---:|---|
| Shipping Bin & Market Arbitrage | 3 direct Market→Craft→SB loops + 17 AFK/farm printers | 38 alloy/culinary/T1-flower inflations | 1 Market UX alignment | **FIXED** (58 Shipping Bin trades) |
| Bountiful Decrees & Pools | 1 Tier 2–5 decree bypass (`canSpawn`/`canReveal`/`canWanderBuy` + blank drops) | 5 pools desynced from rebalanced SB | 1 vanilla decree note | **FIXED** (4 decrees + 6 pools) |
| Loot Tables, Bosses & Gating | 2 (Overworld T3 chest skip; `orbital_arsenal` 100% ungated) | 4 (T0–1 Wave 9 leaks; Duskrok 50S; Iridescent Ore tag; Section 7 exclusions/farm guard) | 2 (`05_compat_wave9_mods.js` notes) | **FIXED** (`06_loot_balance.js`, `07_balance_hardening.js`) |
| Roguelike Combat Mastery (`companion-mod`) | 5 (Totem XP/buff spam; 7.29x Summon double-dip; Relog cheat-death reset; 25x Melee / 20x Ranged stacking; Ars/Heal cast XP spam) | 5 (Defense immortality + no shield ICD; unbounded `BLEEDS` + i-frame zeroing; villager/animal AoE; `isMagicItem` melee hijack; `spell_power` × `magic_damage` double-dip) | 0 | **DOCUMENTED FOR ORCHESTRATOR** |
| Pufferfish Life Skills (`puffish_skills`) | 0 | 3 (Silk Touch Mining XP loop; unripe crop Farming XP loop; excessive sell multipliers & defensive stat stacking) | 0 | **DOCUMENTED FOR ORCHESTRATOR** |

---

## 1. Fixes Applied Directly on `feat/skills-and-economy`

### A. Shipping Bin Anti-Arbitrage & Anti-Infinite-Farm Rebalance (58 files in `pack/kubejs/data/shippingbin/trades/`)

#### P0 — Eliminated 3 Infinite Market → Craft → Shipping Bin Money Loops
*(All new sell values remain strictly profitable-to-buy = FALSE even with a **2.0x** Pufferfish sell multiplier!)*

| File | Item | Market Input Cost | Old SB Payout | New SB Payout | Root Exploit |
|---|---|---:|---:|---:|---|
| `tier4_enderio_end_steel.json` | `enderio:end_steel_ingot` | 2,500c (`Dark Steel` x8 @ 2G) | 5,000c/ea (2.00x base / 3.4x+ w/ skill) | **1,000c/ea** (`4x -> 40S`) | Buy Dark Steel → alloy w/ free End Stone + Obsidian → sell End Steel |
| `tier3_botania_elementium.json` | `botania:elementium_ingot` | 875c (2× `Manasteel` @ 437.5c) | 1,500c/ea (1.71x base / 2.9x+ w/ skill) | **350c/ea** (`4x -> 14S`) | Buy Manasteel → toss in Alfheim Portal (2:1) → sell Elementium |
| `tier3_botania_dragonstone.json` | `botania:dragonstone` | 1,500c (`Mana Diamond` x4 @ 60S) | 1,800c/ea (1.20x base / 2.0x+ w/ skill) | **550c/ea** (`4x -> 22S`) | Buy Mana Diamonds → toss in Alfheim Portal (1:1) → sell Dragonstone |

#### P0 — Eliminated 17 Infinite AFK / Zero-Ore / Iron-Golem-Farm Printers

| File | Item | Old Value | New Value | Exploit Vector |
|---|---|---:|---:|---|
| `tier4_mek_hdpe_sheet.json` | `mekanism:hdpe_sheet` | 5,000c/ea (0.5G!) | **250c/ea** (`16x -> 40S`) | 100% infinite Water + Biofuel + FE in Mekanism PRC |
| `tier4_bloodmagic_ethereal_slate.json` | `bloodmagic:etherealslate` | 10,000c/ea (1.0G!) | **1,800c/ea** (`2x -> 36S`) | Stone + AFK Well of Suffering LP |
| `tier4_bloodmagic_demon_slate.json` | `bloodmagic:demonslate` | 2,000c/ea | **600c/ea** (`4x -> 24S`) | Stone + AFK Well of Suffering LP |
| `tier3_bloodmagic_infused_slate.json` | `bloodmagic:infusedslate` | 800c/ea | **250c/ea** (`4x -> 10S`) | Stone + AFK Well of Suffering LP |
| `tier3_bloodmagic_reinforced_slate.json` | `bloodmagic:reinforcedslate` | 350c/ea | **100c/ea** (`8x -> 8S`) | Stone + AFK Well of Suffering LP |
| `tier3_rs_quartz_enriched_iron.json` | `refinedstorage:quartz_enriched_iron` | 150c/ea (34.3x input!) | **25c/ea** (`16x -> 4S`) | 3 Iron (15c) + 1 Quartz (2.5c) = 4 ingots |
| `tier3_enderio_dark_steel.json` | `enderio:dark_steel_ingot` | 750c/ea (150x Iron!) | **200c/ea** (`8x -> 16S`) | Iron + Coal + Obsidian |
| `tier3_enderio_soularium.json` | `enderio:soularium_ingot` | 650c/ea (32.5x Gold!) | **150c/ea** (`8x -> 12S`) | Gold + Soul Sand |
| `tier3_enderio_energetic_alloy.json` | `enderio:energetic_alloy_ingot` | 600c/ea (30x Gold!) | **200c/ea** (`8x -> 16S`) | Gold + Redstone + Glowstone |
| `tier3_enderio_vibrant_alloy.json` | `enderio:vibrant_alloy_ingot` | 1,200c/ea | **400c/ea** (`4x -> 16S`) | Energetic Alloy + Ender Pearl |
| `tier3_fa_obsidian_ingot.json` | `forbidden_arcanus:obsidian_ingot` | 1,000c/ea | **200c/ea** (`4x -> 8S`) | 4 Charcoal + 4 Obsidian + 1 Iron Nugget |
| `tier3_if_pink_slime_ingot.json` | `industrialforegoing:pink_slime_ingot` | 1,500c/ea | **450c/ea** (`4x -> 18S`) | Iron + Gold + AFK Mob Slaughter Factory |
| `tier3_if_plastic.json` | `industrialforegoing:plastic` | 50c/ea | **18.75c/ea** (`16x -> 3S`) | Logs + Water (or Thermal Rubber smelting bridge) |
| `tier2_cured_rubber.json` | `thermal:cured_rubber` | 37.5c/ea | **18.75c/ea** (`16x -> 3S`) | Matched to Plastic (eliminates Thermal↔IF bridge arbitrage) |
| `tier3_blaze_rod.json` | `minecraft:blaze_rod` | 312.5c/ea | **50c/ea** (`16x -> 8S`) | Vanilla Blaze spawner / HNN (10 rods/prediction = 3,125c) |
| `tier2_botania_manasteel.json` | `botania:manasteel_ingot` | 125c/ea (25x Iron!) | **50c/ea** (`16x -> 8S`) | 1 Iron (5c) + Endoflame mana |
| `tier2_botania_mana_pearl.json` | `botania:mana_pearl` | 350c/ea (35x Pearl!) | **100c/ea** (`8x -> 8S`) | 1 Ender Pearl (10c) + Endoflame mana |

#### P1 — Alloy, Gear, Processor, T1 Flower, Mekanism 5x Ore & Culinary Rebalance (38 files)
- **Thermal Gears & Alloys**: `iron_gear` `50c → 25c` (`4x → 1S`); `copper_gear` `18c → 12c` (`4x → 48C`); `electrum` `150c → 50c`; `invar` `125c → 62.5c`; `signalum` `250c → 100c`; `lumium` `300c → 125c`; `enderium` `1,500c → 600c`.
- **Refined Storage Processors & Malum Alloys**: `improved_processor` `700c → 200c`; `advanced_processor` `2,000c → 550c`; `hallowed_gold` `800c → 300c`; `soul_stained_steel` `1,000c → 400c`.
- **Mekanism T4 Ores & Compressed Ingots**: `ingot_osmium` & `ingot_uranium` `3,750c → 1,250c` (`8x → 1G`, prevents 5x ore processing from printing 1.8G per ore block); `ingot_refined_glowstone` `10,000c → 2,000c`; `ingot_refined_obsidian` `12,500c → 2,500c`.
- **Tier 1 Hexerei Flowers**: `dried_belladonna/mandrake/mugwort/yellow_dock` `50c → 6.25c` (`16x → 1S`, was 10x Iron Ingot in Tier 1!); `dried_sage_bundle` `150c → 25c` (`8x → 2S`).
- **Common Consumables**: `aether:ambrosium_shard` `50c → 18.75c`; `productivebees:honey_treat` `50c → 18.75c`.
- **My Nether's Delight (T3 Hoglin-farmable dishes)**: `chilidog` `400c → 150c`; `fried_hoglin_chop` & `striderloaf` `450c → 175c`; `crimson_stroganoff` `500c → 200c`; `fries_ghasta` `550c → 250c`.
- **End's Delight (T4 Chorus/Dragon Breath/Shulker dishes)**: `chorus_flower_tea` `550c → 100c` (was 11x raw Chorus Fruit!); `end_mixed_salad` & `bubble_tea` `600–650c → 125c`; `ender_noodle`, `ender_bamboo_rice`, `dragon_breath_soda` (infinitely bottled!) `700–850c → 150c`; `shulker_soup` `1,200c → 300c`; `grilled_shulker` `1,500c → 350c`; `roasted_dragon_steak` `1,800c → 600c`; `dragon_meat_stew` & `dragon_leg_with_sauce` `10,000c → 2,000c`.

---

### B. Bountiful Anti-Skip & Worth Synchronization (`pack/kubejs/data/bountiful/**`)
- **[P0] Locked Tier 2–5 Decrees**: Added `"canSpawn": false, "canReveal": false, "canWanderBuy": false` to `frontier_sky_and_steel.json`, `frontier_scorched_depths.json`, `frontier_void_mastery.json`, and `frontier_convergence.json` so village Bounty Boards, blank decrees, and Wandering Traders can no longer award Tier 2–5 decrees (worth up to 1 Platinum in the Market) on Day 1.
- **[P0] Removed Blank Decree Rewards**: Removed `all_rew_decree` from `_all_rews.json` and `t2_rew_decree` from `synota_t2_rews.json` (tiered decrees are purchased stage-locked in the Frontier Guild Market).
- **[P1] Synchronized `unitWorth` across 5 pools**: Updated `synota_t2_objs.json` (7 entries), `synota_t3_objs.json` (9 entries), `synota_t3_rews.json` (`t3_rew_nether_feast`), `synota_t4_objs.json` (4 entries), and `synota_t4_rews.json` (`t4_rew_nether_feast`) to ~1.3x the rebalanced Shipping Bin values so Bountiful cannot be used to bypass Shipping Bin nerfs.

---

### C. Loot Balance & Anti-Skip Hardening (`pack/kubejs/server_scripts/06_loot_balance.js` & `07_balance_hardening.js`)
- **[P0] Fixed Overworld `#synota:biome_tier_3` Day-1 Chest Skip (`06_loot_balance.js`)**: Previously `.anyBiome('#synota:biome_tier_3')` injected `netherite_scrap`, `raw_cobalt`, `iridium_chunk`, `dark_steel_ingot`, and `1–2 Gold Coins` into Overworld Deep Dark / Volcanic / Caldera / Scorched Caves chests. Split so full Tier 3 loot requires `.anyDimension(['minecraft:the_nether', 'eternal_starlight:starlight', 'deeperdarker:otherside'])`, while Overworld `#synota:biome_tier_3` hotspots receive a capped `12–25 Silver` + Tier 2+ gem/gold cache.
- **[P0] Gated `orbital_arsenal` to Tier 4 (`07_balance_hardening.js`)**: `orbital_arsenal` (added in Wave 9) had **0 gating references** across all AStages scripts and tags. Dynamically restricted all `orbital_arsenal` armor and items to Tier 4: Void & Mastery and added them to `#synota:tier_4_locked` and `#synota:tier_4`.
- **[P0/P1] Expanded Tier 0–1 Overworld Chest Stripping & Curio Gating (`06_loot_balance.js`, `07_balance_hardening.js`)**:
  - Stripped Tier 3–5 gear/materials from Tier 0–1 Overworld chests across `born_in_chaos_v1`, `caverns_and_chasms` (Necromium), `irons_spellbooks` (Epic/Legendary ink & endgame spellbooks), `relics` (`elytra_booster`, `space_dissector`, `infinity_ham`), `cataclysm`, `terramity`, and `block_factorys_bosses`.
  - Soft-loot gated `relics:infinity_ham` (Tier 3) and `artifacts:helium_flamingo`, `relics:elytra_booster`, `relics:space_dissector` (Tier 4) with `#synota:tier_X_locked` enforcement.
- **[P1] Fixed `terramity:duskrok` Coin Inflation (`06_loot_balance.js`)**: Reduced from `50 Silver` (2× Tier 1 bosses for a 100-HP natural desert mob!) to **`12 Silver`**.
- **[P1] Reconciled `terramity:deepslate_iridescent_ore` Tag Mismatch (`07_balance_hardening.js`)**: Moved from `#synota:tier_2_ores` → `#synota:tier_3_ores` to match `02c_gating_tier3.js` and `bonus_ores_tier_3.json`.
- **[P1] Hardened Section 7 of `06_loot_balance.js`**: Added all 25 Wave 9 bosses/elites to `SYNOTA_CURATED_BOSS_EXCLUSIONS`, required `entity.monster`, and tightened Tier 3/4 mob bonus coins (`T3: 2–5S @ 45%`, `T4: 4–8S @ 50%`, down from guaranteed `12–24S` per Enderman). *Note: `synota_biome_tier` is currently never stamped onto entity `persistentData` by `synota_core`, making Section 7 inert until wired up.*

---

## 2. Recommended Orchestrator Fixes (Outside `feat/skills-and-economy` Safe Edit Scope)

### A. `companion-mod` — Roguelike Combat Mastery (`SkillCombatHandler.java`, `SkillRegistry.java`, `SkillModCompatBridge.java`)

1. **[P0] Infinite Magic XP & Party Buff Spam via Vanilla Totem of Undying**  
   - **Where**: `SkillCombatHandler.java:940-946` (`onRightClickItem`)  
   - **Bug**: `path.contains("totem_of_")` matches `minecraft:totem_of_undying` (and `born_in_chaos_v1:death_totem`), which has no right-click cooldown and is not consumed. Holding right-click prints **50+ Magic XP/sec** (Lv 1→50 in ~2 minutes in base) and permanently refreshes `Archon's Chorus` + `Warhorn Resonance` + `Lingering Blessing` + `Aegis Chant`.  
   - **Fix**: Replace substring `"totem_of_"` with explicit allowlisted active support item IDs, require a 40-tick (2s) per-player cooldown, and gate Magic XP behind actually consuming/triggering an item cooldown or being in combat.

2. **[P0] Summon Damage Double-Dip (`7.29x` / +629% Damage)**  
   - **Where**: `SkillRegistry.java:486,520,569,592` AND `SkillCombatHandler.java:625-629` (`processSummonHit`)  
   - **Bug**: `magic_summon_bond` (+30%), `magic_summon_vigor` (+32%), `magic_summon_frenzy` (+42%), and `magic_leg_sovereign_legion` (+66%) apply `+170%` via `irons_spellbooks:summon_damage` attributes, AND `processSummonHit` multiplies `out *= (1.0f + mult)` (+170%) a **second time** (`2.70 × 2.70 = 7.29x`).  
   - **Fix**: Remove the redundant `out *= (1.0f + mult)` in `processSummonHit` for Iron's Spellbooks summons (only apply a capped fallback multiplier for non-Iron's vanilla/Ars summons that ignore `irons_spellbooks:summon_damage`).

3. **[P0] Relog Cheat-Death Cooldown Reset**  
   - **Where**: `SkillCombatHandler.java:1322-1334` (`onPlayerLoggedOut`)  
   - **Bug**: `UNDYING_LAST_TICK.remove(id)` (plus `REACTIVE_AEGIS_LAST_TICK`, `VANGUARD_OATH_LAST_TICK`, `SHIELD_HEAL_LAST_TICK`) clears cooldowns on logout; relogging gives infinite `Undying Resolve` cheat-deaths.  
   - **Fix**: Persist `undyingCooldownUntil` (epoch seconds or world `gameTime`) inside `PlayerSkillData` NBT instead of volatile memory maps, or do not remove active cooldown entries on logout.

4. **[P0] Uncapped Multiplicative Damage Stacking (`25x–29x` Melee, `15x–20x` Ranged)**  
   - **Where**: `SkillCombatHandler.java:659-922` (`processMeleeHit`, `processRangedHit`) & `SkillCombatHandler.java:1166-1196` (`spawnSplitArrows`)  
   - **Bug**:
     - Melee Reach at Lv 50 multiplies 8 separate factors: Attributes (`1.675x`) × Subcategory (`1.40x`) × `Keep At Bay` (`1.36x`) × `Longarm Skewer` (`1.42x`) × `Giant Slayer` (`1.36x`) × `Executioner` (`1.40x`) × `Brutal Crit` (`1.60x`) × `Twin Echo` (`1.80x` @ 100%) × `Hunter's Mark` (`1.17x`) = **`29.0x` peak** (`11.1x` every non-crit swing) + `+48` flat missing-HP damage (`Reaper's Harvest`).
     - Ranged `Twin Volley` (r3 = 100% chance) spawns 2 bonus arrows (`72%` dmg each) that **still run `processRangedHit`** (`synota_skill_arrow` only guards `onEntityJoinLevel`, not `onLivingHurt`), giving 3× Crit/Explosive/Ordnance/Ricochet procs and 3× Ranged XP per bow draw.  
   - **Fix**: Combine situational damage multipliers **additively** into a single capped bonus (`Math.min(1.50f, bonusMult)` so total non-crit multiplier caps at ~`2.5x`), cap `Twin Echo Strike` at `25%/45%/65%` chance for `45%` echo dmg (and add a 15-tick ICD), and tag split arrows (`synota_split_arrow`) to skip secondary AoE/Ricochet/XP procs in `processRangedHit`.

5. **[P0] Out-of-Combat Magic XP Spam (`SkillModCompatBridge.java`)**  
   - **Where**: `SkillModCompatBridge.java:110-114`, `221-232`, `329-330`  
   - **Bug**: Ars Nouveau `SpellCostCalcEvent` fires during cost resolution (even on cheap Self+Light spam or insufficient-mana casts), and Iron's Spells `SpellOnCastEvent` + `SpellHealEvent` grant 14–54 Magic XP per Heal cast even at 100% HP in base.  
   - **Fix**: Switch Ars Nouveau XP to `SpellResolveEvent.Post`, only grant `SpellHealEvent` XP proportional to **actual HP restored** (`Math.min(baseHeal, missingBefore)`), and add a 3-second ICD on non-damage cast XP.

6. **[P1] Defense Immortality & Zero-ICD Shield Procs (`SkillCombatHandler.java:464-530, 955-1036`)**  
   - **Bug**: Combined with Pufferfish Life Skills, a maxed player gets **+66 Max Health (+33 hearts)**, **+24.5 flat Armor**, **+17.75 Toughness**, **+50.5% `puffish_attributes:resistance`**, **36% Ghost Step hit negation**, **34% passive Shield DR**, and **33% Last Stand DR** — before wearing armor. In addition, `Mirror Aegis` (up to 60 AoE thorns), `Shockwave Parry` (6 Absorption HP), and `Counter-Guard` have **0 cooldown** in `onShieldBlock`.  
   - **Fix**: Add a 40-tick (2s) ICD to `Mirror Aegis` and `Shockwave Parry`, lower `Ghost Step` cap from `40%` → `25%`, lower `Shield Brace + Bastion` passive DR cap from `35%` → `20%`, and reduce Defense flat armor/HP/resistance per rank by ~35%.

7. **[P1] Unbounded `BLEEDS` + i-Frame Bypass, Villager/Animal AoE Friendly Fire, `isMagicItem` Melee Hijack, and `spell_power` × `magic_damage` Double-Dip**  
   - **`BLEEDS` (`SkillCombatHandler.java:105-115, 93-103`)**: Fast weapons/beam spells append unbounded `ActiveBleed` entries per target and zero `target.invulnerableTime = 0` every 15 ticks. Cap active bleeds/scorches to 1 per `(player, target, magic)` key (refresh duration + keep max tick damage).  
   - **`isHostileTarget` (`SkillCombatHandler.java:1406-1411`) & `computeOffenseXp` (`1413-1417`)**: Currently allows AoE perks (`Sweeping Cleave`, `Chain Conduit`, `Astral Echo`, `Explosive Payload`) to kill villagers, iron golems, and farm animals, and lets players farm Combat XP on passive livestock. Restrict `isHostileTarget` and offense XP to `e instanceof Enemy || (e instanceof Mob m && m.getTarget() != null)`.  
   - **`isMagicItem` (`SkillModCompatBridge.java:465-485`)**: Classifying all `malum`, `bloodmagic`, `irons_spellbooks`, `ars_nouveau` mainhand items as `isMagic` hijacks melee scythes/swords into the Magic track. Restrict to actual spellbooks/wands/staves/scepters.  
   - **`Spell Weave` / `Archmage Focus` / `Leyline Heart` (`SkillRegistry.java:474-475, 509-510, 609-610`)**: Granting both `irons_spellbooks:spell_power` (+64%) and `puffish_attributes:magic_damage` (+64%) double-dips on Iron's Spells (`1.64 × 1.64 = 2.69x` before crits/echoes). Split them or halve each value.

---

### B. Pufferfish's Life Skills (`pack/config/puffish_skills/categories/*`)

1. **[P1] Silk Touch Ore Place-Break Infinite Mining XP (`mining/experience.json`)**  
   - `puffish_skills:mine_block` checks only `#synota:mining_xp_ores` (`12 XP`) with no Silk Touch exclusion. Placing & mining 1 ore block with Efficiency V + Silk Touch maxes Level 18 in <3 minutes.  
   - **Fix**: Add a `!has_silk_touch` tool check (`puffish_skills:get_tool` → `test` enchantment `minecraft:silk_touch`) on the `mine_block` XP source.

2. **[P1] Unripe Crop Place-Break Infinite Farming XP (`farming/experience.json`)**  
   - `puffish_skills:break_block` checks only `#synota:farming_xp_crops` (`2 XP`) with no maturity check (`age`), and `#synota:farming_xp_crops` includes placeable blocks (`minecraft:pumpkin`, `minecraft:melon`, `minecraft:chorus_flower`, wild crops, berry bushes).  
   - **Fix**: Check crop maturity (`age` property at max) for crops, and remove freely placeable/Silk-Touchable blocks (`pumpkin`, `melon`, `chorus_flower`) from `break_block` XP or guard against Silk Touch.

3. **[P1] Excessive Shipping Bin Multipliers & Defensive Stat Inflation (`mining/definitions.json`, `farming/definitions.json`, `exploration/definitions.json`)**  
   - Current totals: `shippingbin:gem_sell_multiplier` = `+0.68`, `shippingbin:sell_multiplier` = `+0.57`, `crop_sell_multiplier` = `+0.38`, `meat_sell_multiplier` = `+0.42`; plus `+32 Max Health (+16 hearts)`, `+6.5 Armor`, `+7.0 Toughness`, `+23% Resistance`, and `+9.25 Luck` across the 3 life trees.  
   - **Fix**: Halve `shippingbin:*_sell_multiplier` node bonuses (target cap `+25–30%` per specialty, `+50%` combined max) and trim Life Skill combat stats (`max_health` cap `+10` total across all 3 trees, `resistance` cap `+10%` total) so Combat Mastery & tiered armor remain the primary defensive progression.

---

### C. Other Recommended Tweaks (`05_compat_wave9_mods.js`, Market SNBTs, Bountiful Defaults)

1. **[P1] `pack/kubejs/server_scripts/05_compat_wave9_mods.js`**:
   - Add `.killedByPlayer()` to `w9BossesRiseDrops` (L720–727) so environmental/mob-grinder kills cannot farm 12 Gold Coins + Skillbooks from Bosses' Rise bosses.
   - Verify Born in Chaos multi-phase coin drops (L752–765): `sir_pumpkinhead` (45S) + `sir_the_headless` (45S), `lord_pumpkinhead` (3G) + `lord_the_headless` (3G), and `supreme_bonescaller` (40S) + `supreme_bonescaller_stage_2` (40S) risk double-paying if phase 1 triggers death loot on transition; also `krampus` (55S) and `fallen_chaos_knight` (20S) are generous for natural Tier 3 spawns (consider trimming to 25S / 10S and paying coins only on the final phase entity).
   - Verify `eternal_starlight:bosses/the_gatekeeper` (65S @ L731): if the Overworld Gatekeeper duel is repeatable, reduce coin payout to `15–20 Silver` to prevent repeatable duel farming.
2. **[P2] Market Price UX Alignment (`pack/config/ftbquests/quests/chapters/market_materials_and_trackers.snbt`)**:
   - All Market → Shipping Bin ratios are now strictly `≤ 0.40x` (zero direct or crafting arbitrage even at 2.0x sell multiplier). Optionally, you may lower Market buy prices slightly on `Quartz Enriched Iron (x16)` (currently 1G), `Plastic Sheets (x16)` (currently 1G), and `Elementium (x4)` (currently 2G) if players find them expensive relative to their nerfed Shipping Bin values — keep buy prices ≥ `3.0x` the new Shipping Bin sell values.
3. **[P2] Vanilla Bountiful Decrees**:
   - Currently no `pack/config/bountiful/bountiful.json` overrides or disables Bountiful's built-in vanilla decrees (`armorer`, `weaponsmith`, `toolsmith`, `cleric`, `librarian`, etc.). Consider adding empty/disabled overrides (`"canSpawn": false, "canReveal": false, "canWanderBuy": false`) for vanilla decrees so Frontier Guild decrees remain the sole contract progression.
