# Handoff from Agent 3 (Skill Tree, Economy & Loot) — NeoForge 1.21.1 Port

> **Branch:** `nf21/skills-and-economy` (rebased onto `neoforge-1.21.1` Wave 1)
> **Platform:** Minecraft `1.21.1` · NeoForge `21.1.268` · Java 21 · KubeJS `2101.7.2` · LootJS `3.7.0`
> **Canonical Coin Curve (Terraria 100:1):** `100` Copper (`lightmanscurrency:coin_copper`) = `1` Silver (`lightmanscurrency:coin_iron`) · `100` Silver = `1` Gold (`lightmanscurrency:coin_gold`) · `100` Gold = `1` Platinum (`lightmanscurrency:coin_emerald`).
> **Anti-Arbitrage Law:** Every Frontier Guild Market buy price below is verified **≥ 2.5×** its base Shipping Bin payout, and every Bountiful objective `unitWorth` stays **≤ 1.7×** Shipping Bin base (zero buy-and-resell or Market→Bounty arbitrage even at maxed Mining + Farming Shipping Bin multipliers `< 2.25×`).

---

## 1. Bytecode-Verified 1.21.1 Schema Migrations Completed

All schemas & item/block/entity IDs were verified directly against **74 cached NeoForge 1.21.1 JARs** (including `synota_core` and nested `jarjar`s):

| System | Path | 1.21.1 Migration & Verification |
| :--- | :--- | :--- |
| **Shipping Bin** | `pack/kubejs/data/shippingbin/trades/` | Migrated all **215** trades from 1.20.1 `output.item` → 1.21.1 **`output.id`** (`ItemStack.CODEC`). Deleted 66 dropped-mod trades, fixed 2 renames (`malum:refined_soulstone`, `forbidden_arcanus:obsidiansteel_ingot`), fixed 8 out-of-bounds counts (`tier1_hexerei_dried_*`, `tier4_mek_*`) so **100%** of trades satisfy `2 <= output.count <= 42`, added **64** verified 1.21.1 flagship trades, and kept all **49/49** upstream JAR default trades overridden (`0` leaks, `0` duplicates, `0` broken IDs). |
| **Lightman's Currency** | `pack/kubejs/data/lightmanscurrency/loot_table/` + `pack/config/lightmanscurrency/MasterCoinList.json` | Renamed `loot_tables/` → **`loot_table/`** (all 18 `loot_addons/{boss,chest,entity}/tier1..6.json` empty overrides). Verified `MasterCoinList.json` 100% compatible with Lightman's Currency `2.3.0.6` (`100:1` Terraria CoreChain, `SideChains: []`). |
| **Bountiful 8.0** | `pack/kubejs/data/bountiful/` | **5 Decrees & 12 Pools** (`10 unitWorth = 1 Copper`). Enabled Bountiful 8.0 gating (`"canSpawn": false, "canReveal": false, "canWanderBuy": false`) on all 4 Tier 2–5 decrees so blank decrees, village boards, and Wandering Traders cannot bypass Quest/Market unlocks. Replaced all 29 dropped 1.20.1 pool entries with verified 1.21.1 flagships + Trial Chambers (`minecraft:breeze_rod`, `minecraft:breeze`), and replaced the farmable Tier 4 Enderman hunt with `born_in_chaos_v1:fallen_chaos_knight` (`0` broken IDs). |
| **Pufferfish's Skills** | `pack/config/puffish_skills/` | Active 3 utility trees (`mining`, `farming`, `exploration` — 57 skills total; Combat Mastery is owned by `synota_core`'s Fateweaver system). Replaced all 5 dropped Thermal/Tinkers icons in `mining/definitions.json` (`mekanism:ingot_bronze`, `productivemetalworks:fire_brick`, `productivemetalworks:gear_cast`, `oritech:motor`, `mekanism:ingot_tin`). Verified `0` broken icons, `0` bridging keystones, and all 16 `puffish_attributes:*` + `minecraft:generic.*` + `shippingbin:*` attributes exist in 1.21.1. |
| **Synota XP & Biome Tags** | `pack/kubejs/data/synota/tags/{block,item,worldgen/biome}/` | Migrated `tags/{blocks,items}/` → singular **`tags/{block,item}/`** and switched `#forge:*` → **`#c:*`**. Updated `mining_xp_ores` (21), `farming_xp_crops` (47), `mining_xp_smeltables` (38), and `hearty_meals` (117). Cleaned dropped biomes from `biome_tier_{1..4}.json` and registered `evilcraft:degraded` + all **23 `eternal_starlight:*`** biomes in `biome_tier_3.json`. |
| **LootJS 3.7.0 Balance** | `pack/kubejs/server_scripts/06_loot_balance.js` | Full rewrite to **LootJS 3.7.0** (`removeGlobalModifiers`, `addTypeModifier`, `addTableModifier`, `addEntityModifier`, `matchBiome`, `matchDimension`, `.pool(...)`, `.customAction(context, loot)`). Added Vanilla 1.21 **Trial Chambers & Ominous Vaults** (`LootType.VAULT`), Bogged & Breeze mob coins, 1.21.1 Tier 1–4 bonus ore/alloy pools, Aether's Delight / Reforging dungeon buffs, and 18 non-overlapping curated boss coin payouts. |
| **Hardening & Subcategory Tags** | `07_balance_hardening.js`, `08_perk_subcategory_tags.js` | Removed dropped `terramity:deepslate_iridescent_ore` block tag block from `07_balance_hardening.js` (keeping `orbital_railgun` Tier 4 & Relics/Artifacts gating intact). Updated `08_perk_subcategory_tags.js` for KubeJS 2101.7 (`Item.getTypeList`) + synced with `WeaponClassifier.java` (adds Vanilla **Mace**, Silent Gear, Oritech, JDT, MI, EvilCraft, Eternal Starlight, Born in Chaos, Enigmatic Legacy+, Aether's Delight, while skipping Silent Gear parts & non-weapon spikes). |

---

## 2. Approved Tier 1–5 Frontier Guild Market Price Table (For Agent 2)

> All item IDs below are **100% JAR-verified** against NeoForge 1.21.1 and verified **≥ 2.5×** live Shipping Bin base payouts. Use this table when updating `pack/config/ftbquests/quests/chapters/frontier_guild_market.snbt` to replace dropped Thermal, Tinkers, Botania, Blood Magic, Terramity, Skarrier Mobs, Deeper & Darker, and Aether Delight entries.

### A. Tier 1 Market (`tier_1_frontier`, Copper – Low Silver Band)
| Market Entry | Price | Reward Item & Qty | Live Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :---: | :---: |
| Tech T1: Fire Bricks (x16) | `6 Silver` | `16x productivemetalworks:fire_brick` | `2 S` | `3.0×` |
| Tech T1: Tin Ingots (x16) | `6 Silver` | `16x mekanism:ingot_tin` | `2 S` | `3.0×` |
| Tech T1: Lead Ingots (x16) | `9 Silver` | `16x mekanism:ingot_lead` | `3 S` | `3.0×` |
| Tech T1: Silver Ingots (x16) | `9 Silver` | `16x occultism:silver_ingot` | `3 S` | `3.0×` |
| Tech T1: Bronze Ingots (x8) | `12 Silver` | `8x mekanism:ingot_bronze` | `4 S` | `3.0×` |
| Mining T1: Spinel Gems (x8) | `12 Silver` | `8x caverns_and_chasms:spinel` | `4 S` | `3.0×` |
| Gear T1: Silent Gear Bort (x8) | `15 Silver` | `8x silentgear:bort` | `5 S` | `3.0×` |

### B. Tier 2 Market (`tier_2_sky_and_steel`, Silver – Low Gold Band)
| Market Entry | Price | Reward Item & Qty | Live Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :---: | :---: |
| Tier II Bounty Decree | `25 Silver` | `bountiful:decree` component `bountiful:decree_data:{ids:["frontier_sky_and_steel"]}` | — | `10–40 S` bounties |
| Trial T2: Breeze Rods (x8) | `35 Silver` | `8x minecraft:breeze_rod` | `12 S` | `2.9×` |
| Trial T2: Trial Keys (x2) | `30 Silver` | `2x minecraft:trial_key` | `10 S` | `3.0×` |
| Trial T2: Ominous Trial Keys (x2) | `75 Silver` | `2x minecraft:ominous_trial_key` | `24 S` | `3.1×` |
| Tech T2: Oritech Nickel (x8) | `30 Silver` | `8x oritech:nickel_ingot` | `10 S` | `3.0×` |
| Tech T2: Oritech Electrum (x4) | `30 Silver` | `4x oritech:electrum_ingot` | `10 S` | `3.0×` |
| Tech T2: Oritech Biosteel (x4) | `42 Silver` | `4x oritech:biosteel_ingot` | `14 S` | `3.0×` |
| Tech T2: Oritech Motors (x4) | `50 Silver` | `4x oritech:motor` | `16 S` | `3.1×` |
| Tech T2: JDT Ferricore (x8) | `36 Silver` | `8x justdirethings:ferricore_ingot` | `12 S` | `3.0×` |
| Tech T2: JDT Blazegold (x4) | `48 Silver` | `4x justdirethings:blazegold_ingot` | `16 S` | `3.0×` |
| Tech T2: MI Aluminum (x8) | `36 Silver` | `8x modern_industrialization:aluminum_ingot` | `12 S` | `3.0×` |
| Tech T2: MI Analog Circuits (x2) | `55 Silver` | `2x modern_industrialization:analog_circuit` | `18 S` | `3.1×` |
| Gear T2: Silent Gear Blaze Gold (x4) | `42 Silver` | `4x silentgear:blaze_gold_ingot` | `14 S` | `3.0×` |
| Magic T2: Infused Iron (x8) | `36 Silver` | `8x naturesaura:infused_iron` | `12 S` | `3.0×` |
| Magic T2: Ingot of the Skies (x4) | `55 Silver` | `4x naturesaura:sky_ingot` | `18 S` | `3.1×` |
| Aether T2: Arkenium Ingots (x4) | `36 Silver` | `4x aethersdelight:arkenium_ingot` | `12 S` | `3.0×` |
| Aether T2: Valkyrum Ingots (x2) | `60 Silver` | `2x aether_treasure_reforging:valkyrum_ingot` | `20 S` | `3.0×` |
| Aether T2: Flying Beef Stew (x4) | `22 Silver` | `4x aethersdelight:flying_beef_stew` | `7 S` | `3.1×` |

### C. Tier 3 Market (`tier_3_scorched_depths`, `1–8 Gold` Band)
| Market Entry | Price | Reward Item & Qty | Live Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :---: | :---: |
| Tier III Bounty Decree | `3 Gold` | `bountiful:decree` component `bountiful:decree_data:{ids:["frontier_scorched_depths"]}` | — | `40 S – 3 G` bounties |
| Tech T3: Oritech Adamant (x4) | `1 Gold` | `4x oritech:adamant_ingot` | `32 S` | `3.1×` |
| Tech T3: Oritech Duratium (x4) | `110 Silver` *(or `1.2 G`)* | `4x oritech:duratium_ingot` | `36 S` | `3.1×` |
| Tech T3: Oritech Energite (x4) | `125 Silver` *(or `2 G` for x6)* | `4x oritech:energite_ingot` | `40 S` | `3.1×` |
| Tech T3: Oritech Processing Units (x2) | `110 Silver` *(or `2 G` for x4)* | `2x oritech:processing_unit` | `36 S` | `3.1×` |
| Tech T3: JDT Celestigem (x4) | `2 Gold` *(or `125 S`)* | `4x justdirethings:celestigem` | `40 S` | `5.0×` |
| Tech T3: MI Chromium (x4) | `1 Gold` | `4x modern_industrialization:chromium_ingot` | `30 S` | `3.3×` |
| Tech T3: MI Electronic Circuits (x2) | `120 Silver` *(or `2 G` for x4)* | `2x modern_industrialization:electronic_circuit` | `38 S` | `3.2×` |
| Tech T3: RS2 Quartz Enriched Copper (x16) | `60 Silver` | `16x refinedstorage:quartz_enriched_copper` | `18 S` | `3.3×` |
| Gear T3: Crimson Steel (x4) | `110 Silver` *(or `2 G` for x8)* | `4x silentgear:crimson_steel_ingot` | `34 S` | `3.2×` |
| Magic T3: Dark Power Gems (x4) | `1 Gold` | `4x evilcraft:dark_power_gem` | `30 S` | `3.3×` |
| Magic T3: Blood Infusion Cores (x2) | `120 Silver` | `2x evilcraft:blood_infusion_core` | `36 S` | `3.3×` |
| Magic T3: Tainted Gold (x4) | `90 Silver` | `4x naturesaura:tainted_gold` | `28 S` | `3.2×` |
| Magic T3: Ingot of the Depths (x2) | `125 Silver` *(or `2 G` for x4)* | `2x naturesaura:depth_ingot` | `40 S` | `3.1×` |
| Magic T3: Refined Soulstone (x16) | `90 Silver` | `16x malum:refined_soulstone` *(renamed from `processed_soulstone`)* | `24 S` | `3.8×` |
| Magic T3: Obsidiansteel Ingots (x8) | `1 Gold` | `8x forbidden_arcanus:obsidiansteel_ingot` *(renamed from `obsidian_ingot`)* | `28 S` | `3.6×` |
| Dim T3: Starlight Golem Steel (x4) | `120 Silver` | `4x eternal_starlight:golem_steel_ingot` | `36 S` | `3.3×` |
| Dim T3: Necromium Ingots (x2) | `110 Silver` | `2x caverns_and_chasms:necromium_ingot` | `34 S` | `3.2×` |
| Combat T3: Dark Metal Ingots (x4) | `1 Gold` | `4x born_in_chaos_v1:dark_metal_ingot` | `32 S` | `3.1×` |

### D. Tier 4 Market (`tier_4_void_mastery`, `10 Gold – 1 Platinum` Band)
| Market Entry | Price | Reward Item & Qty | Live Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :---: | :---: |
| Tier IV Catch-Up Charter | `10–15 Gold` | `1x synota:guild_catchup_t4` | — | Market-only |
| Tier IV Guild Mastery Scholarship *(1×)* | `40 Gold` | `2x synota:skill_tome_major` | — | Non-repeatable |
| Tier IV Bounty Decree | `12 Gold` | `bountiful:decree` component `bountiful:decree_data:{ids:["frontier_void_mastery"]}` | — | `5–25 G` bounties |
| Tech T4: Mekanism Osmium (x16) | `8 Gold` | `16x mekanism:ingot_osmium` | `2 G` | `4.0×` |
| Tech T4: Mekanism Refined Obsidian (x8) | `8 Gold` | `8x mekanism:ingot_refined_obsidian` | `2 G` | `4.0×` |
| Tech T4: Mekanism Atomic Alloys (x4) | `24 Gold` | `4x mekanism:alloy_atomic` | `6 G` | `4.0×` |
| Tech T4: Mekanism Polonium Pellets (x2) | `40 Gold` | `2x mekanism:pellet_polonium` | `12 G` | `3.3×` |
| Tech T4: Oritech Platinum (x4) | `12 Gold` | `4x oritech:platinum_ingot` | `3 G` | `4.0×` |
| Tech T4: Oritech Prometheum (x2) | `18 Gold` | `2x oritech:prometheum_ingot` | `5 G` | `3.6×` |
| Tech T4: Oritech Enderic Lenses (x2) | `15 Gold` | `2x oritech:enderic_lens` | `4 G` | `3.8×` |
| Tech T4: JDT Eclipse Alloy (x2) | `18 Gold` | `2x justdirethings:eclipsealloy_ingot` | `5 G` | `3.6×` |
| Tech T4: MI Titanium (x4) | `15 Gold` | `4x modern_industrialization:titanium_ingot` | `4 G` | `3.8×` |
| Tech T4: MI Tungsten (x4) | `15 Gold` | `4x modern_industrialization:tungsten_ingot` | `4 G` | `3.8×` |
| Tech T4: MI Digital Circuits (x2) | `18 Gold` | `2x modern_industrialization:digital_circuit` | `5 G` | `3.6×` |
| Tech T4: Ender IO End Steel (x4) | `12 Gold` | `4x enderio:end_steel_ingot` | `40 S` | `30.0×` |
| Gear T4: Tyrian Steel (x2) | `18 Gold` | `2x silentgear:tyrian_steel_ingot` | `5 G` | `3.6×` |
| Magic T4: Bowl of Promises T3 (x2) | `15 Gold` | `2x evilcraft:bowl_of_promises_tier3` | `4 G` | `3.8×` |
| Magic T4: Stellarite Pieces (x2) | `12 Gold` | `2x forbidden_arcanus:stellarite_piece` | `3 G` | `4.0×` |
| Magic T4: Dark Matter (x2) | `20 Gold` | `2x forbidden_arcanus:dark_matter` | `5 G` | `4.0×` |
| Magic T4: Dark Nether Star (x1) | `40 Gold` | `1x forbidden_arcanus:dark_nether_star` | `8 G` | `5.0×` |
| Dim T4: Aethersent Ingots (x2) | `15 Gold` | `2x eternal_starlight:aethersent_ingot` | `4 G` | `3.8×` |
| Void T4: Etherium Ingots (x2) | `18 Gold` | `2x enigmaticlegacyplus:etherium_ingot` | `5 G` | `3.6×` |
| Cataclysm T4 Boss Eyes *(6 eyes)* | `15–20 Gold` | `cataclysm:{void,mech,abyss,desert,cursed,storm}_eye` | — | Live in Market |

### E. Tier 5 Market (`tier_5_convergence`, `25 Gold – 5 Platinum` Band)
| Market Entry | Price | Reward Item & Qty | Live Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :---: | :---: |
| Tier V Apex Guild Scholarship *(1×)* | `1–2 Platinum` | `2–3x synota:skill_tome_major` | — | Non-repeatable |
| Tier V Bounty Decree | `50 Gold` | `bountiful:decree` component `bountiful:decree_data:{ids:["frontier_convergence"]}` | — | `25–64 G` & `1 P` bounties |
| Tech T5: Mekanism Antimatter Pellet (x1) | `2 Platinum` | `1x mekanism:pellet_antimatter` | `25 G` | `8.0×` |
| Tech T5: MI Iridium Ingots (x2) | `30 Gold` | `2x modern_industrialization:iridium_ingot` | `8 G` | `3.8×` |
| Tech T5: MI Quantum Circuits (x2) | `60 Gold` *(or `1 P`)* | `2x modern_industrialization:quantum_circuit` | `18 G` | `3.3×–5.6×` |
| Endgame Magic: Eternal Stella | `2 Platinum` | `1x forbidden_arcanus:eternal_stella` | — | Single-use |
| Trial / Combat Utility: Heavy Core (x1) | `8 Gold` *(T2–3 optional)* | `1x minecraft:heavy_core` | `2 G` | `4.0×` |

---

## 3. Live Boss Trophy Shipping Bin Scale (Tiers 1–5)

| Trophy Item | Shipping Bin File | Repeat Shipping Bin Payout |
| :--- | :--- | :---: |
| `synota:frontier_boss_trophy` | `synota_adv_boss_trophy.json` | **`40 Silver`** |
| `synota:sun_spirit_trophy` | `tier2_boss_sun_spirit_trophy.json` | **`3 Gold`** |
| `synota:nether_lord_trophy` | `tier3_boss_nether_lord_trophy.json` | **`10 Gold`** |
| `synota:void_guardian_trophy` | `tier4_boss_void_guardian_trophy.json` | **`40 Gold`** |
| `synota:apex_guild_trophy` | `tier5_boss_apex_guild_trophy.json` | **`2 Platinum`** |

---

## 4. Critical Handoff Notes for Agent 2 (Quests & Progression Wave 2)

1. **Bountiful 8.0 Decree Data Component (MC 1.21.1):**
   - Replace legacy 1.20.1 NBT `{"bountiful:decree_data":"{\"ids\":[\"...\"]}"}` in FTB Quests Market rewards with the native 1.21.1 Data Component **`bountiful:decree_data`**: `{ids: ["frontier_sky_and_steel"]}` (same for `frontier_scorched_depths`, `frontier_void_mastery`, `frontier_convergence`).
   - Because all 4 Tier 2–5 decrees now set `"canSpawn": false, "canReveal": false, "canWanderBuy": false`, FTB Quests / Market rewards are the **sole** progression path to obtain them!
2. **LootJS 3.7.0 Migration Required in `04_loot_and_bosses.js`, `04b_bosses_tier2_3.js`, and `04c_bosses_tier4_5.js`:**
   - LootJS 3.7.0 removed `addLootTypeModifier` → use **`addTypeModifier`**, and removed `addEntityLootModifier` → use **`addEntityModifier`**.
   - Remove dropped 1.20.1 boss IDs from `04b` / `04c` (`terramity:gob`, `terramity:super_sniffer`, `terramity:trial_guardian`, `terramity:gundalf`, `terramity:ultra_sniffer`, `terramity:virtue`, `skarrier_mobs:grave_construct`, `skarrier_mobs:endorah_*`, `botania:doppleganger`).
   - **Zero Boss Coin Overlap Guarantee:** `06_loot_balance.js` ALREADY pays curated player-kill coins for these 18 non-`04*` bosses — do **NOT** duplicate coin payouts on them in `04*.js`:
     - **Tier 1–2:** `mowziesmobs:sculptor` (`30 S`), `block_factorys_bosses:yeti` (`40 S`), `block_factorys_bosses:sandworm` (`55 S`), `irons_spellbooks:dead_king` (`60 S`), `eternal_starlight:the_gatekeeper` (`65 S`), `deep_aether:eots_controller` (`75 S`).
     - **Tier 3:** `block_factorys_bosses:kraken` (`2 G`), `minecraft:wither` (`3 G`), `bosses_of_mass_destruction:gauntlet` (`3 G`), `block_factorys_bosses:underworld_knight` (`3 G`), `eternal_starlight:starlight_golem` (`3 G`), `eternal_starlight:lunar_monstrosity` (`3 G`), `eternal_starlight:permafrost` (`3 G`), `born_in_chaos_v1:lord_pumpkinhead_head` (`3 G`), `irons_spellbooks:fire_boss` (`4 G`).
     - **Tier 4:** `block_factorys_bosses:infernal_dragon` (`8 G`), `minecraft:ender_dragon` (`10 G`), `bosses_of_mass_destruction:obsidilith` (`12 G`).
     - *(Note: If Agent 2 elevates any Eternal Starlight / Bosses' Rise / Iron's Spellbooks boss into a primary Tier 4–5 gate boss with a Trophy in `04c_bosses_tier4_5.js`, coordinate removal of its duplicate coin line in `06_loot_balance.js`.)*
3. **Vanilla 1.21 Trial Chambers & Ominous Vaults (`LootType.VAULT`):**
   - `06_loot_balance.js` classifies `minecraft:chests/trial_chambers/*` as **Tier 2**, downgrades Trial Chamber Diamond/Emerald blocks to individual gems, strips `minecraft:heavy_core` and `minecraft:mace` from Tier 0–1 Overworld chests, awards Tier 2 coin pouches on Normal Vaults (`12–28 C`, `18%` `1–2 S`, `1%` Reroll Token), and awards `2–5 S` + `4%` Reroll Token on Ominous Vaults while keeping the Heavy Core / Mace crafting loop intact.
4. **Biome Tier Tags (`pack/kubejs/data/synota/tags/worldgen/biome/`):**
   - `biome_tier_0.json` (`92` entries) · `biome_tier_1.json` (`101` entries) · `biome_tier_2.json` (`56` entries) · `biome_tier_3.json` (`44` entries, now includes `evilcraft:degraded` + all `23` `eternal_starlight:*` biomes) · `biome_tier_4.json` (`10` entries). All dropped 1.20.1 mod namespaces removed.


---

## 5. Wave 4B Update — World Audit Loot Rebalance, Not Enough Trials & Wave 4 Economy Expansion

- **Baseline:** Rebased onto `neoforge-1.21.1` @ `9e1fde3` · Verified against **85 cached NeoForge 1.21.1 JARs** (74 Wave 1–3 JARs + 11 Wave 4 JARs: `NotEnoughTrials v6.4`, `Simply Swords 1.70.2`, `Scorched Guns 1.5`, `Cataclysm: Spellbooks 1.1.15`, `Iron's Gems 'n Jewelry 2.0.2`, `Powah 6.2.10`, `Reliquary 2.0.87`, `Reliquified Artifacts 1.0.13`, `Apothic Enchanting 1.6.4`, `Ars Additions 21.3.0`, `Ars Ocultas 2.6.2`).
- **Live Anti-Arbitrage Audit:** All **53/53** overlapping live Market ↔ Shipping Bin trades pass `>= 2.5×` with **0 violations**; all **259** Shipping Bin trades use 1.21.1 `output.id` with `2 <= output.count <= 42`; all **22** new Wave 4 Bountiful objectives stay `<= 1.35×` Shipping Bin base.

### 5.1 Part A — World Audit Underground Trim & Structure Coverage (`06_loot_balance.js`)
- **Post-Trim Underground Uplift:** Because World Audit Priority 3 trims ~80% of underground clutter (`~74/km²` → `~12–15/km²`, including `caverns_and_chasms:forge`, `betterdungeons:small_dungeon`, `terralith:underground`, `mowziesmobs:wrought_chamber`, `nova_structures:underground_house`, `valhelsia` spawner rooms, and disabling duplicate `caverns_and_chasms:mineshaft_lush`), Tier 0–2 chest coin chances were gently uplifted (`t0`: `45%` `3–8 C` / `0.15%` Reroll; `t1`: `55%` `6–16 C` / `0.6%` Reroll + `50%` Frontier ore pool; `t2`: `55%` `12–26 C` + `14%` `1–2 S`), and trimmed underground dungeon/vault tables (`simple_dungeon`, `abandoned_mineshaft`, `caverns_and_chasms:chests/vault`, `terralith:underground/*`, `nova_structures:chests/dungeon_*`) now receive an additive **Underground Delve Bonus** roll (`10 Copper` / raw iron / Spinel / Anthralite / Jeweler gem).
- **Newly Active 1.21.1 Landmark Coverage:**
  - **`cataclysm:chests/acropolis_treasure` (Scylla — Tier 4):** Classified as Tier 4 in `synotaGetStructureLootTier` (and Tier 5 in `synotaIsTier5Chest`) so warm/lukewarm oceans never cap Acropolis loot to Tier 0–1; added `12 Silver` + `1x irons_spellbooks:epic_ink` treasure bonus. Tightened `synotaIsTier5Chest` so `amethyst_nest_chest` and `abandoned*` stay Tier 2.
  - **`hexerei:chests/{dark_coven,nature_coven}_*`:** Classified as Tier 1–2; downgraded Day-1 `minecraft:gold_block` in `*_coffer` tables to `3x gold_ingot` and added `12 Copper` + `4x arcane_essence` to `dark_coven_basic`.
  - **`block_factorys_bosses:chests/*`:** Confirmed `dragon_tower*` (Tier 4) and `underworld_arena*` (Tier 3) route through `synotaGetStructureLootTier` while `*_common` / `*_trash` chests are cleanly skipped by `synotaChestHasRealLoot`.
  - **`scguns:chests/*` & `ars_additions:chests/*`:** Mapped `trench_supply`/`village_gunsmith`/`arcane_library` → Tier 1 and `asgharian_*`/`cog_chamber_*`/`osgood_lab_*`/`nexus_tower` → Tier 2.

### 5.2 Part B — Not Enough Trials Vaults, Boss Guards, Hardening & Perk Tags
- **Not Enough Trials (`NotEnoughTrials v6.4` — 100% JAR-verified):**
  - All 9 NET split vault tables declare `"type": "minecraft:vault"` (`LootType.VAULT` — zero overlap with `LootType.CHEST`!):
    - `vault/{armor,weapons,valuables}` & vanilla `reward`: `12–28 Copper` + `18%` `1–2 Silver` + `1.0%` Reroll Token.
    - `vault/ominous` & vanilla `reward_ominous*`: `2–5 Silver` + `4.0%` Reroll Token.
    - `vault/luck_potion*` (Secret Vaults): `1–3 Silver` + `2.0%` Reroll Token.
    - `vault/tutorial/*` & `vault/error`: capped to `4–8 Copper` (no Silver/Reroll farming on tutorial vaults!).
  - **`minecraft:chests/trial_chambers/end_chest`:** Downgrades `enchanted_golden_apple` → `golden_apple` + `1 Silver`.
  - **Boss Spawner Economy Guards (`synotaChestHasRealLoot` also excludes `spawners/` tables):**
    - `minecraft:spawners/ominous/trial_chamber/boss` (NET drops `100%` Heavy Core): capped to **`25%`** `minecraft:heavy_core` (+ `2 S`); `75%` fallback pays `2–4 Silver` + `2–3x breeze_rod` + `1x ominous_trial_key` + `10%` Reroll Token — protecting the `2 G` bin / `8 G` market Heavy Core economy!
    - `minecraft:spawners/trial_chamber/boss` (NET drops `100%` Trident): capped to **`35%`** `minecraft:trident` (+ `18–30 C`); `65%` fallback pays `1–2 Silver` + `2x breeze_rod` + `1x trial_key`.
- **Reliquified Artifacts, Reliquary, Simply Swords & Scorched Guns Hardening (`06_loot_balance.js` + `07_balance_hardening.js`):**
  - Verified **`reliquified_artifacts 1.0.13`** preserves every `artifacts:*` and `relics:*` item ID identically — existing `W10_T3_CURIOS` (`relics:infinity_ham`) and `W10_T4_CURIOS` (`artifacts:helium_flamingo`, `relics:elytra_booster`, `relics:space_dissector`) remain 100% matched!
  - Stripped from Tier 0–1 Overworld chests (`06_loot_balance.js`) AND soft-loot gated (`07_balance_hardening.js` + `#synota:tier_{3,4}_locked`):
    - **Simply Swords (Tier 3):** All 40 `#simplyswords:lootable_uniques` + `runic_tablet`, `empowered_remnant`, `contained_remnant`.
    - **Scorched Guns (Tier 3–4):** Tier 3 blueprints (`diamond_steel`, `scorched`, `piglin`, `ocean`) & mid-high guns (`super_shotgun`, `greaser_smg`, `boomstick`, `grandle_og`, `m3_carabine`, `llr_director`) → Tier 3; endgame blueprints (`deep_dark`, `end`, `exo_suit`), `advanced_exo_suit_core`, and apex guns (`gauss_rifle`, `raygun`, `plasgun`, `cr4k_mining_laser`, `flayed_god`, `dark_matter`, `dozier_rl`, `sculk_resonator`, `rocket_rifle`, `pulsar`) → Tier 4.
    - **Reliquary (Tier 3–4):** Utility/immunity curios (`angelic_feather`, `phoenix_down`, `angelheart_vial`, `fortune_coin`, `emperor_chalice`, `infernal_chalice`, `ender_staff`, `hero_medallion`, `void_tear`, `interdiction_torch`, `witherless_rose`) → Tier 3; flight/duplication/3×3 demolition artifacts (`alkahestry_tome`, `rending_gale`, `destruction_catalyst`, `midas_touchstone`) → Tier 4.
- **Perk Subcategory & Mining XP Tags (`08_perk_subcategory_tags.js`, `mining_xp_ores.json`, `mining_xp_smeltables.json`):**
  - `08_perk_subcategory_tags.js` synced with Agent 1's NeoForge 1.21.1 `WeaponClassifier.java`, plus explicit classification for all 15 Simply Swords weapon families & uniques, all **141** verified `scguns` firearms (`data/scguns/guns/*.json`), `cataclysm_spellbooks` weapons/staves/gauntlets, and `reliquary` (`handgun`, `magicbane`, `mercy_cross`).
  - Added optional (`required: false`) Wave 4 entries to `mining_xp_ores.json` (`scguns` Anthralite/Sulfur/Phosphorite/Vehement Coal + `powah` Uraninite/Dry Ice) and `mining_xp_smeltables.json` (`powah` Uraninite/Energized Steel/crystals + `scguns` alloys + `irons_jewelry` cut gems).

### 5.3 Continental Travel & Tracker Market Pricing Recommendations (For Agent 2)

> With Tectonic `temperature_scale: 0.25` on a `r = 5,000–6,000b` continental Overworld and wild Waystones spaced to `512` blocks (`chunksBetweenWildWaystones = 32`), long-distance biome & boss travel tools should feel accessible and rewarding rather than grind-locked. None of these travel/tracker items are sellable in the Shipping Bin (zero arbitrage risk).

| Market Entry | Tier | Current Market Price | Recommended Price | Verified Item ID | Rationale |
| :--- | :---: | :---: | :---: | :--- | :--- |
| **Nature's Compass** *(NEW Market card)* | T1 | *(Not in Market)* | **`12 Silver`** | `naturescompass:naturescompass` | Essential biome locator on `temperature_scale: 0.25` continents (deserts, swamps, snowy peaks). |
| **Permit: Waystone** | T1 | `20 Silver` | **`12 Silver`** | `waystones:waystone` | Wild Waystones are now `512b` apart; lower permit cost encourages continental outpost networks. |
| **Warp Stone** *(NEW optional)* | T1–T2 | *(Not in Market)* | **`25 Silver`** | `waystones:warp_stone` | Reusable home-link for long continental expeditions. |
| **Explorer's Compass** *(NEW Market card)* | T2 | *(Not in Market)* | **`25 Silver`** | `explorerscompass:explorerscompass` | Structure locator for Trial Chambers, Aether/Overworld dungeons, and sparse landmarks. |
| **Boss Tracker: Void Lily** | T1 | `15 Silver` | **`12 Silver`** *(keep/trim)* | `bosses_of_mass_destruction:void_lily` | Friendly early Tier 1 boss pacing. |
| **Boss Tracker: Night Lich** | T2 | `50 Silver` | **`35 Silver`** | `bosses_of_mass_destruction:soul_star` | Lich Tower requires snowy biomes that may be 2,500+ blocks away. |
| **Cataclysm T3 Boss Eyes** (`monstrous_eye`, `flame_eye`) | T3 | `6 Gold` | **`4 Gold`** | `cataclysm:{monstrous,flame}_eye` | Meaningful Nether sink without punishing Incendium traversal. |
| **Cataclysm T4 Boss Eyes** (`void`, `mech`, `abyss`, `desert`, `cursed`) | T4 | `15 Gold` | **`8 Gold`** | `cataclysm:{void,mech,abyss,desert,cursed}_eye` | Locators shouldn't cost 50%+ of a boss's gold payout on 5,000b continents. |
| **Cataclysm T4 Boss Eye: Scylla** (`storm_eye`) | T4 | `18 Gold` | **`10 Gold`** | `cataclysm:storm_eye` | Warm/lukewarm ocean Acropolis locator (`+2 G` premium matches Scylla's `18 G` kill payout). |

### 5.4 Approved Wave 4 Market Price Table (For Agent 2 — All Verified `>= 2.5×` Live Shipping Bin Base)

| Market Entry | Tier | Approved Price | Reward Item & Qty | Live Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :---: | :--- | :--- | :---: | :---: |
| Jewelry T1: Cut Garnet / Peridot / Topaz (x4) | T1 | `12 Silver` | `4x irons_jewelry:{garnet,peridot,topaz}` | `4 S` | `3.0×` |
| Ordnance T1: Anthralite Ingots (x8) | T1 | `12 Silver` | `8x scguns:anthralite_ingot` | `4 S` | `3.0×` |
| Ordnance T1: Treated Iron Ingots (x8) | T1 | `15 Silver` | `8x scguns:treated_iron_ingot` | `5 S` | `3.0×` |
| Ordnance T1: Standard Copper Rounds (x32) | T1 | `12 Silver` | `32x scguns:standard_copper_round` | `4 S` | `3.0×` |
| Jewelry T2: Cut Ruby / Sapphire (x4) | T2 | `24 Silver` | `4x irons_jewelry:{ruby,sapphire}` | `8 S` | `3.0×` |
| Jewelry T2: Cut Moonstone (x4) | T2 | `30 Silver` | `4x irons_jewelry:moonstone` | `10 S` | `3.0×` |
| Ordnance T2: Treated Brass Ingots (x8) | T2 | `30 Silver` | `8x scguns:treated_brass_ingot` | `10 S` | `3.0×` |
| Ordnance T2: Ancient Brass (x4) | T2 | `36 Silver` | `4x scguns:ancient_brass` | `12 S` | `3.0×` |
| Ordnance T2: Advanced Rounds (x32) | T2 | `36 Silver` | `32x scguns:advanced_round` | `12 S` | `3.0×` |
| Tech T2: Powah Energized Steel (x8) | T2 | `15 Silver` | `8x powah:steel_energized` | `4 S` | `3.8×` |
| Tech T2: Powah Blazing Crystals (x8) | T2 | `25 Silver` | `8x powah:crystal_blazing` | `8 S` | `3.1×` |
| Magic T2: Apothic Hellshelves (x4) | T2 | `45 Silver` | `4x apothic_enchanting:hellshelf` | `14 S` | `3.2×` |
| Magic T2: Apothic Seashelves (x4) | T2 | `36 Silver` | `4x apothic_enchanting:seashelf` | `12 S` | `3.0×` |
| Trophy T2: Guardian Spikes (x8) | T2 | `30 Silver` | `8x reliquary:guardian_spike` | `10 S` | `3.0×` |
| Trophy T2: Nebulous Hearts (x8) | T2 | `36 Silver` | `8x reliquary:nebulous_heart` | `12 S` | `3.0×` |
| Jewelry T3: Cut Onyx (x4) | T3 | `45 Silver` | `4x irons_jewelry:onyx` | `14 S` | `3.2×` |
| Ordnance T3: Diamond Steel Ingots (x4) | T3 | `90 Silver` | `4x scguns:diamond_steel_ingot` | `28 S` | `3.2×` |
| Ordnance T3: Scorched Ingots (x4) | T3 | `110 Silver` *(or `2 G` for x8)* | `4x scguns:scorched_ingot` | `34 S` | `3.2×` |
| Ordnance T3: Energy Cells (x8) | T3 | `75 Silver` | `8x scguns:energy_cell` | `24 S` | `3.1×` |
| Tech T3: Powah Niotic Crystals (x4) | T3 | `45 Silver` | `4x powah:crystal_niotic` | `14 S` | `3.2×` |
| Tech T3: Powah Spirited Crystals (x8) | T3 | `30 Silver` | `8x powah:crystal_spirited` | `8 S` | `3.8×` |
| Magic T3: Apothic Deepshelves (x2) | T3 | `75 Silver` | `2x apothic_enchanting:deepshelf` | `24 S` | `3.1×` |
| Magic T3: Apothic Extraction Tomes (x2) | T3 | `55 Silver` | `2x apothic_enchanting:extraction_tome` | `18 S` | `3.1×` |
| Trophy T3: Molten Cores (x8) | T3 | `50 Silver` | `8x reliquary:molten_core` | `16 S` | `3.1×` |
| Trophy T3: Withered Ribs (x8) | T3 | `65 Silver` | `8x reliquary:withered_rib` | `20 S` | `3.3×` |
| Trophy T3: Eyes of the Storm (x2) | T3 | `75 Silver` | `2x reliquary:eye_of_the_storm` | `24 S` | `3.1×` |
| Tech T4: Powah Uraninite (x16) | T4 | `8 Gold` | `16x powah:uraninite` | `2 G` | `4.0×` |
| Tech T4: Powah Nitro Crystals (x8) | T4 | `8 Gold` | `8x powah:crystal_nitro` | `2 G` | `4.0×` |
| Ordnance T4: Sculk Cells (x4) | T4 | `7 Gold` | `4x scguns:sculk_cell` | `2 G` | `3.5×` |
| Ordnance T4: Plasma Cores (x2) | T4 | `10 Gold` | `2x scguns:plasma_core` | `3 G` | `3.3×` |
| Magic T4: Apothic Infused Breath (x4) | T4 | `7 Gold` | `4x apothic_enchanting:infused_breath` | `2 G` | `3.5×` |
| Magic T4: Apothic Endshelves (x4) | T4 | `7 Gold` | `4x apothic_enchanting:endshelf` | `2 G` | `3.5×` |

---

## 6. Wave 5 Update — Brewin' and Chewin' Culinary, Economy, Bountiful & Loot Sanity Check

All Wave 5 additions use **100% JAR-verified** `brewinandchewin` 4.5.0 item IDs from `docs/handoffs/from_mod_integration_nf21.md` §8.5 and preserve the Terraria `100:1` coin curve, Shipping Bin `2 <= output.count <= 42` (`output.id` 1.21.1 schema), and Anti-Arbitrage Law (Bountiful `<= 1.7×` bin; Market `>= 2.5×` bin).

### 6.1 Culinary Progression & Farming Skill Tree XP
- **`pack/kubejs/data/synota/tags/item/hearty_meals.json`** (`117` → **`147`** entries):
  - Added **14** aged cheeses & tavern dishes (`flaxen_cheese_wedge`, `scarlet_cheese_wedge`, `cheesy_pasta`, `creamy_onion_soup`, `fiery_fondue`, `ham_and_cheese_sandwich`, `horror_lasagna`, `pizza_slice`, `quiche_slice`, `scarlet_pierogi`, `vegetable_omelet`, `kimchi`, `kippers`, `cocoa_fudge`) and all **16** fermented beverages (`beer`, `vodka`, `mead`, `rice_wine`, `egg_grog`, `strongroot_ale`, `saccharine_rum`, `pale_jane`, `salty_folly`, `steel_toe_stout`, `glittering_grenadine`, `bloody_mary`, `red_rum`, `withering_dross`, `kombucha`, `dread_nog`).
  - Feeds both **Spice of Life: Onion** heart diversity and **Pufferfish's Skills** Farming Tree XP (`#synota:hearty_meals`).

### 6.2 Curated Tier 1–2 Shipping Bin Trades (`+17` → `276` total)
- **Tier 1 (`tier1_brewin_*.json`, 8 trades — Basic Keg Ales, Flaxen Cheese & Tavern Staples):**
  - `beer` (`4x → 2 S`, `0.5 S`/ea), `mead` (`4x → 3 S`), `rice_wine` (`4x → 3 S`), `kombucha` (`4x → 3 S`), `flaxen_cheese_wheel` (`4x → 4 S`, `1.0 S`/wheel), `ham_and_cheese_sandwich` (`4x → 3 S`, meat), `cheesy_pasta` (`4x → 3 S`), `creamy_onion_soup` (`4x → 3 S`).
- **Tier 2 (`tier2_brewin_*.json`, 9 trades — Double-Fermented Specialty Brews, Scarlet Cheese & Banquet Dishes):**
  - `strongroot_ale` (`4x → 6 S`), `bloody_mary` (`4x → 6 S`), `steel_toe_stout` (`4x → 8 S`), `red_rum` (`4x → 8 S`), `dread_nog` (`4x → 8 S`), `scarlet_cheese_wheel` (`4x → 10 S`, `2.5 S`/wheel), `fiery_fondue` (`4x → 8 S`, meat), `scarlet_pierogi` (`4x → 8 S`, meat), `horror_lasagna` (`4x → 8 S`, meat).
- **Zero Cut/Re-sell Arbitrage:** Only ripe whole cheese wheels (`flaxen_cheese_wheel`, `scarlet_cheese_wheel`) are sellable in the Shipping Bin; cut wedges are excluded from Shipping Bin trades so slicing wheels cannot create coin disparity.

### 6.3 Bountiful Tavern & Brewing Objectives (`+4`)
- **`frontier_guild_objs.json` (Tier 1, `18` → `20` entries):**
  - `guild_obj_brewin_mead`: `2–6x brewinandchewin:mead`, `unitWorth: 950` (`1.27×` bin base `750`).
  - `guild_obj_brewin_flaxen_cheese`: `2–4x brewinandchewin:flaxen_cheese_wheel`, `unitWorth: 1300` (`1.30×` bin base `1000`).
- **`synota_t2_objs.json` (Tier 2, `26` → `28` entries):**
  - `t2_obj_brewin_steel_toe_stout`: `3–8x brewinandchewin:steel_toe_stout`, `unitWorth: 2600` (`1.30×` bin base `2000`).
  - `t2_obj_brewin_fiery_fondue`: `3–8x brewinandchewin:fiery_fondue`, `unitWorth: 2600` (`1.30×` bin base `2000`).

### 6.4 LootJS 3.7.0 Sanity Check (`06_loot_balance.js`)
- Audited all 8 Wave 5 mods (`brewinandchewin`, `easyanvils`, `universalbonemeal`, `animal_feeding_trough`, `voice_to_sculk`, `bettersafebed`, `noanimaltemptdelay`, `comfortable_campfires`) against `pack/kubejs/server_scripts/06_loot_balance.js`.
- **Result:** Zero conflicts and zero edits required. None of the Wave 5 mods add structure chest tables, boss/mob drop overrides, or conflicting GLMs, and none of `brewinandchewin:*`'s item IDs match `SYNOTA_JUNK_CHEST_EXACT` or `SYNOTA_JUNK_CHEST_SUFFIXES`. `node --check pack/kubejs/server_scripts/06_loot_balance.js` passes cleanly.

### 6.5 Approved Wave 5 Market Price Table (For Agent 2 — All Verified `>= 2.5×` Live Shipping Bin Base)

| Market Entry | Tier | Approved Price | Reward Item & Qty | Live Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :---: | :--- | :--- | :---: | :---: |
| Tavern T1: Keg Workstation *(optional)* | T1 | `15 Silver` | `1x brewinandchewin:keg` | *(Not sellable)* | N/A |
| Tavern T1: Beer Tankards (x4) | T1 | `6 Silver` | `4x brewinandchewin:beer` | `2 S` | `3.0×` |
| Tavern T1: Honey Mead (x4) | T1 | `9 Silver` | `4x brewinandchewin:mead` | `3 S` | `3.0×` |
| Tavern T1: Flaxen Cheese Wheels (x4) | T1 | `12 Silver` | `4x brewinandchewin:flaxen_cheese_wheel` | `4 S` | `3.0×` |
| Tavern T1: Ham & Cheese Sandwiches (x4) | T1 | `9 Silver` | `4x brewinandchewin:ham_and_cheese_sandwich` | `3 S` | `3.0×` |
| Tavern T2: Strongroot Ale (x4) | T2 | `18 Silver` | `4x brewinandchewin:strongroot_ale` | `6 S` | `3.0×` |
| Tavern T2: Steel Toe Stout (x4) | T2 | `24 Silver` | `4x brewinandchewin:steel_toe_stout` | `8 S` | `3.0×` |
| Tavern T2: Red Rum (x4) | T2 | `24 Silver` | `4x brewinandchewin:red_rum` | `8 S` | `3.0×` |
| Tavern T2: Scarlet Cheese Wheels (x4) | T2 | `30 Silver` | `4x brewinandchewin:scarlet_cheese_wheel` | `10 S` | `3.0×` |
| Tavern T2: Fiery Fondue (x4) | T2 | `24 Silver` | `4x brewinandchewin:fiery_fondue` | `8 S` | `3.0×` |

---

## 7. Wave 6 Update — Full-Pack QA Audit Fixes, 100% Culinary Tagging, Loot/Mob Hardening & Perk Tag Parity

Executed against `docs/handoffs/wave6_qa_audit.md` (`neoforge-1.21.1` @ `0611ae8`, 318 JARs audited).

### 7.1 Critical Tag Fix & Biome Tier Completeness (`pack/kubejs/data/synota/tags/**`)
- **[CRITICAL FIXED] `pack/kubejs/data/synota/tags/block/mining_xp_ores.json`:** Removed invalid bare-string IDs `caverns_and_chasms:copper_ore` and `caverns_and_chasms:deepslate_copper_ore` (§6.2A) that caused `#synota:mining_xp_ores` to fail loading at boot.
- **Biome Tier Mapping (§3.3 — 6/6 missing biomes mapped):**
  - `biome_tier_0.json`: added `terralith:deep_warm_ocean`, `compactmachines:machine`.
  - `biome_tier_1.json`: added `ars_elemental:vexing_caves`, `biomeswevegone:pale_bog`.
  - `biome_tier_2.json`: added `deep_aether:overgrown_cloud`, `deep_aether:sacred_lands`.
- **Dead Biome ID Cleanup (§6.2B):** Pruned `41` stale optional dead biome IDs (`tectonic:*`, `terralith:mountain_steppe`, `terralith:skylands`, `terralith:cave/crystal_caves`, `terralith:cave/ice_caves`) across `biome_tier_{0,1,2}.json` and `geophilic_*.json` inside `pack/kubejs/data/synota/tags/worldgen/biome/`.

### 7.2 100% Culinary `#synota:hearty_meals` Unification (§5.1)
- **`pack/kubejs/data/synota/tags/item/hearty_meals.json`** (`147` → **`227`** entries, **0** missing prepared meals):
  - Added all **80** missing prepared meals, pies/slices, stews, sandwiches, jams, cheeses, sausages, cakes, and fermented drinks from §5.1 across `18` mods (`aether`, `aethersdelight`, `ars_nouveau`, `artifacts`, `born_in_chaos_v1`, `brewinandchewin`, `dustydecorations`, `ends_delight`, `enigmaticlegacyplus`, `eternal_starlight`, `farmersdelight`, `forbidden_arcanus`, `malum`, `minecraft`, `mowziesmobs`, `mynethersdelight`, `relics`, `supplementaries`).
  - All optional modded additions use `{"id": "...", "required": false}` (vanilla `minecraft:*` remain bare strings); single-ingredient roasted meats/produce and raw crops/snacks remain cleanly excluded.

### 7.3 Structure Loot Mapping, Leak Sanitization & Mob/Boss Anti-Exploit Hardening (`06_loot_balance.js` & `07_balance_hardening.js`)
- **All 15 Standalone Structure Chest Namespaces Mapped (`synotaGetStructureLootTier` — `16` → `31` namespaces):**
  - Added `aether` (T2), `deep_aether` (T2), `artifacts` (T1), `betterdeserttemples` (T1), `betterdungeons` (T1 / Nether T3), `betterfortresses` (T3), `betterjungletemples` (T1), `betterstrongholds` (T2), `biomeswevegone` (T1), `bosses_of_mass_destruction` (T2–T4), `incendium` (T3), `irons_spellbooks` (T1–T3: `citadel`/`battleground` T3, `catacombs`/`evoker_fort`/`pyromancer_tower`/`mountain_tower`/`impaled_icebreaker` T2, others T1), `supplementaries` (T1), `terralith` (T1 / `spire` T2), `yungsextras` (T1), plus complete `nova_structures` (`end_*` T4, `nether_*`/`piglin_*`/`hamlet` T3, `lone_citadel`/`trident_trial_monument`/`creeping_crypt`/`illager_hideout`/`combat_treasure_4..5` T2, remaining `chests/*` T1) and vanilla `minecraft` dungeon/temple/mineshaft/ruined_portal/mansion/stronghold/trial tables (leaving `minecraft:chests/village/*` at `0` so Tier 0 villages remain Tier 0).
- **Full Runtime Leak Sanitization (closes all 43 un-sanitized early tables in §4.2):**
  - Expanded `synotaSanitizeWave14StructureLoot` from 7 namespaces to ALL `LootType.CHEST` tables plus `minecraft:pots/trial_chambers/*` and `nova_structures:(pots|spawners)/*`, and added Tier 2 `minecraft:gold_block` → `3–5x gold_ingot` downgrade.
  - Expanded `earlyBlockedHighTierLoot` (Tier 0–1 Overworld chests) with Tier 3–4 Iron's Spellbooks (`legendary_spell_book`, `ice_spell_book`, `cursed_doll_spell_book`, `hellrazor`, `misery`, `magehunter`, `obsidian_katana`, `spellbreaker`, `twilight_gale`), Cataclysm: Spellbooks weapons/staves, and Simply Swords relics (`decaying_relic`, `righteous_relic`, `tainted_relic`, `magic_estoc`, `twilight`), mirrored in `07_balance_hardening.js` soft-loot gating & `#synota:tier_3_locked`.
- **Canonical Boss Coin Coverage (§4 — 0 uncovered `#c:bosses`):**
  - Added `eternal_starlight:solar_creeper` (`4 Gold` on player kill in `curatedExtraBossCoins`, plus exclusion in `SYNOTA_CURATED_BOSS_EXCLUSIONS` — matches Eternal Starlight T3 side bosses with zero overlap with `04*`).
- **Anti-AFK & Anti-Grinder Mob Coin Hardening:**
  - Added a `LootType.ENTITY` FakePlayer coin-strip modifier so automated grinders (`Mob Masher`, `Mob Crusher`, `JDT Clicker`) never print Lightman's Currency coins.
  - Added a per-player **6-second (`120` tick)** spawn-tier coin-pouch cooldown (`synota_last_tier_coin_tick`) and tuned Tier 1–4 pouch averages (`T1`: `40%` `6–12 C`, `T2`: `40%` `35–65 C`, `T3`: `35%` `1–2 S`, `T4`: `40%` `2–4 S`) on `EntityEvents.death`, shutting down sweeping-sword Enderman/Blaze coin-printing farms while preserving full bonus XP and rewarding real exploration.

### 7.4 Economy & Duplication Audit + Cross-Agent Coordination (§2 & §1.6)
- **Full Economy Audit:** `276` Shipping Bin trades (`0` duplicates, `100%` `2 <= output.count <= 42`), `88/88` Market trades `>= 2.5×` bin (`0` violations), and `113/113` overlapping Bountiful objectives across all 5 tiers `<= 1.7×` bin (`0` violations).
- **For Agent 4 (`Reliquary` Alkahestry Tome Duplication Guard):** `minecraft:diamond` (`2 → 5 S`), `gold_ingot`, `iron_ingot`, and `copper_ingot` are sellable in the Shipping Bin. Agent 3 keeps `reliquary:alkahestry_tome` Tier 4 soft-loot gated (`07_balance_hardening.js`) and stripped from early chests (`06_loot_balance.js`); Agent 4's `event.remove({ type: 'reliquary:alkahestry_crafting' })` in `05_compat_wave4_additions.js` completes the zero-dupe economy guarantee.
- **For Agent 1 (`WeaponClassifier.java` 1:1 Parity with `08_perk_subcategory_tags.js`):**
  - `08_perk_subcategory_tags.js` now aligns 1:1 with `WeaponClassifier.java` (Simply Swords Reach/Heavy/Fast sets, `cataclysm_spellbooks:spirit_sunderer` → Reach, `targe` in shields, `sword_on_a_stick`/`soul_brazier`/`bayonet`/`glove`/`fist`) AND explicitly maps all **28** §1.6 unclassified weapons via `SYNOTA_EXACT_WEAPON_PERKS`:
    - **Reach:** `born_in_chaos_v1:birch_branches`, `malum:edge_of_deliverance`, `wom:blackstar`
    - **Heavy:** `born_in_chaos_v1:{icy_sweetness,supreme_measure}`, `cataclysm:meat_shredder`, `enigmaticlegacyplus:ender_slayer`, `eternal_starlight:glistering_morning_star`, `irons_spellbooks:{hellrazor,spellbreaker}`, `malum:{sundering_anchor,unwinding_chaos,weight_of_worlds}`, `reliquary:mercy_cross`, `simplyswords:{decaying_relic,dormant_relic,righteous_relic,tainted_relic}` *(plus `malum:sundering_anchor` in Thrown)*
    - **Fast:** `aether:pig_slayer`, `born_in_chaos_v1:soulbane`, `cataclysm:khopesh`, `epicfight:bokken`, `eternal_starlight:rage_of_stars`, `irons_spellbooks:{magehunter,misery,twilight_gale}`
    - **Archery:** `cataclysm:wrath_of_the_desert` · **Shield:** `cataclysm:black_steel_targe` (`targe`).
