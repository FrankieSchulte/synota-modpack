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
