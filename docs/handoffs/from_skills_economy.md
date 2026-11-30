# Handoff from Agent 3 (Skill Tree, Economy & Loot) — Wave 4 + Biome-Tier Loot Overhaul

> **Branch:** `feat/skills-and-economy`
> **Canonical Coin Curve (Terraria 100:1):** `100` Copper (`lightmanscurrency:coin_copper`) = `1` Silver (`lightmanscurrency:coin_iron`) · `100` Silver = `1` Gold (`lightmanscurrency:coin_gold`) · `100` Gold = `1` Platinum (`lightmanscurrency:coin_emerald`).
> **Anti-Arbitrage Law:** Every Frontier Guild Market buy price is verified **≥ 2.5×** the item's base Shipping Bin sell value (zero buy-and-resell or Market→Bounty arbitrage even at maxed Farming + Mining sell multipliers). Raw infinite blocks (`logs`, `planks`, stone/cobble) and `minecraft:emerald` are strictly excluded from the Shipping Bin.

---

## 1. Final Status Across All Agent 3 Systems (Tiers 0–5 Complete)

- **4-Tab Skill Tree (`pack/config/puffish_skills/`):** Live & schema-clean for Pufferfish's Skills `0.19.2` (`combat`, `mining`, `farming`, `exploration`, 77 nodes total, mutually exclusive Tier 4 Apexes, 0 invalid sources, 0 unsupported `anti_farming` fields).
- **Shipping Bin (`pack/kubejs/data/shippingbin/trades/`):** **185 live trades** across Tiers 0–5:
  - All **49/49** built-in `ShippingBin-forge-1.20.1-5.jar` vanilla defaults overridden (0 vanilla Emerald leaks, `logs.json`/`planks.json` shadowed with Farmer's Delight feasts, all storage blocks priced `≤ 9×` unpacked items, `golden_carrot` anti-villager-loop capped).
  - Wave 4 activated **11 Phase 4 trades**: Mekanism (`ingot_osmium`, `ingot_uranium`, `ingot_refined_glowstone`, `ingot_refined_obsidian`, `hdpe_sheet`, `alloy_atomic`, `pellet_polonium`, `pellet_plutonium`, `pellet_antimatter`) + Phase 4 Boss Trophies (`synota:void_guardian_trophy` → `40 Gold`, `synota:apex_guild_trophy` → `2 Platinum`).
  - **Boss-Drop Audit Rebalance (5 trades adjusted to match verified JAR boss drop quantities):**
    - `tier5_terramity_antiprism.json`: `4x terramity:antiprism` → **`6 Gold`** (`1.5 G`/ea; Gundalf drops `18–24` per kill → `27–36 G`, down from `324–432 G`!)
    - `tier5_terramity_black_matter.json`: `2x terramity:black_matter` → **`6 Gold`** (`3 G`/ea; Ultra Sniffer drops ~4–5/kill)
    - `tier4_terramity_prismatic_jewel.json`: `2x terramity:prismatic_jewel` → **`4 Gold`** (`2 G`/ea; Ultra Sniffer drops ~4–5/kill)
    - `tier4_cataclysm_witherite.json`: `2x cataclysm:witherite_ingot` → **`4 Gold`** (`2 G`/ea; Harbinger drops `1x witherite_block` = 9 ingots → `18 G`/kill!)
    - `tier4_terramity_onyx.json`: `8x terramity:onyx` → **`2 Gold`** (`25 S`/ea; safe alongside Gob/Super Sniffer drops)
- **Bountiful Decrees & Pools (`pack/kubejs/data/bountiful/`):** **5 Decrees & 12 Pools** strictly locked to **`10 unitWorth = 1 Copper`** (`1,000 = 1 Silver`, `100,000 = 1 Gold`, `10,000,000 = 1 Platinum`) with `"replace": true` on every pool:
  - Tier 0–1 (`frontier_guild`), Tier 2 (`frontier_sky_and_steel`), Tier 3 (`frontier_scorched_depths`), Tier 4 (`frontier_void_mastery`, +6 Mekanism objectives, synced `onyx`/`witherite`), Tier 5 (`frontier_convergence`, 14 endgame objectives synced with the boss-drop rebalance → `25–64 Gold`, rare `1 Platinum`, `1–2x synota:skill_tome_major`).
- **Canonical Biome Tier Tags (`pack/kubejs/data/synota/tags/worldgen/biome/biome_tier_{0,1,2,3,4}.json`):**
  - Exhaustive, mutually exclusive biome classification across Vanilla (64), Terralith (96), Tectonic (26), Aether, Incendium, Nullscape, Terramity (`scorched_caves`), Ars Nouveau, Skarrier Mobs, and Streams Reflowing (**zero overlaps, 100% coverage**).
  - Expands Tier 0 to ~45–50% of the Overworld, narrows Tier 1 to ~30%, keeps Tier 2 at ~12–15% (+ The Aether), and designates 6 rare extreme Overworld pockets (`deep_dark`, `terramity:scorched_caves`, `terralith:volcanic_crater`, `volcanic_peaks`, `caldera`, `cave/mantle_caves`) + The Nether as Tier 3, with The End / Nullscape as Tier 4.
- **Lightman's Currency Native Loot Neutralization:**
  - `pack/kubejs/data/lightmanscurrency/loot_tables/loot_addons/{chest,entity,boss}/tier{1..6}.json` (18 empty datapack overrides) + `event.removeGlobalModifier('lightmanscurrency:coins_in_chests')` in `06_loot_balance.js` immediately eliminate the **6 Platinum Coins in Buried Treasure** bug and all native Lightman's mob/boss/chest coin injections!
  - *(Note: `pack/config/lightmanscurrency/MasterCoinList.json` remains intentionally untouched by Agent 3 so Agent 4's Wave 4 SideChains/emeralds cleanup merges with zero conflict.)*
- **Biome-Tier Loot Balance (`pack/kubejs/server_scripts/06_loot_balance.js`):**
  - Strictly `var`-only; removes `lightmanscurrency:coins_in_chests` & `epicfight:skillbook_modifier` GLMs globally; strips all 33 unused Lightman's coin/pile/block items + Lightman's village archaeology Platinum/Gold leaks + Terramity grief/skip gadgets + Overworld `artifacts:helium_flamingo`.
  - Surgical P0 Overworld anti-skip nerfs (Terramity Desert `ancient_outcrop_loot` Ancient Debris/Netherite/Iridium, Overworld Terramity Onyx/Daemonium/Wither Skulls/early flight curios, Tier 5 Black Matter in Tier 3 Nether, Ender IO Tier 3 alloys & Dark Steel Sword in Tier 0–1 Overworld chests, Terralith Day-1 Village Emerald Blocks/Diamond Ore/Enchanted Golden Apples & Spire Trident) while preserving every mod's unique structure loot tables!
  - **Additive Biome-Tier Chest Caches (`#synota:biome_tier_0..4`):** Layers scaled Terraria Coins + tier-appropriate bonus ores/supplies on top of ANY vanilla or modded chest.
  - **Spawn-Locked Tiered Mob Bonus (`EntityEvents.death`):** Reads `synota_biome_tier` stamped on spawn by Agent 1 (no biome-edge kiting cheese, real players only, excludes all curated bosses) to drop tier-scaled Coins + bonus XP.
  - **Dungeon & Boss Buffs:** Restores vanilla `minecraft:sculk_catalyst` on Warden (+ `80 S`), adds missing Vanilla/Modded boss coin payouts (`elder_guardian` `15 S`, `sculptor` `30 S`, `dead_king` `60 S`, `wither` `3 G`, `gauntlet` `3 G`, `ender_dragon` `10 G`, `obsidilith` `12 G`), retains 7 non-overlapping Wave 2 side encounters, and buffs barren dungeon chests (Aether Bronze/Silver/Gold, Mowzie's Monastery/Grove, YUNG's Ocean Monument & Witch Hut, BOMD Lich Tower & Gauntlet).

---

## 2. Final Tier 0–5 Anti-Arbitrage Audit Results

Verified programmatically across all **96 live Market quests** in `pack/config/ftbquests/quests/chapters/frontier_guild_market.snbt` against all **185 live Shipping Bin trades** and all **5 Bountiful Decrees**:
- **Market ↔ Shipping Bin:** `39` overlapping items audited — **0 violations**, minimum buy/sell ratio = **`2.50×`**, median = **`3.75×`**.
- **Market → Bountiful:** **0 arbitrage paths** across all 12 pools (every item objective worth stays `< 65%` of Market buy price and inside `1.1×–1.75×` Shipping Bin base).
- **Storage Blocks:** All 7 vanilla storage block overrides strictly `≤ 9×` unpacked item rate.
- **Boss Coin Overlap:** **0 overlapping entities** between `06_loot_balance.js` and `04_loot_and_bosses.js` / `04b_bosses_tier2_3.js` / `04c_bosses_tier4_5.js`.

---

## 3. Approved Tier 4–5 Market Reference for Agent 2

> All IDs below are **100% JAR-verified** (`from_mod_integration.md` §13 & `from_integrator.md` §2) and verified **≥ 2.5×** live Shipping Bin base.

### A. Tier 4 Market (`tier_4_void_mastery`, `10 Gold – 1 Platinum` Band)
| Market Entry | Price | Reward Item & Qty | Live Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :---: | :---: |
| Tier IV Catch-Up Charter | `10–15 Gold` | `1x synota:guild_catchup_t4` | — | Market-only |
| Tier IV Guild Mastery Scholarship *(1×)* | `40 Gold` | `2x synota:skill_tome_major` | — | Non-repeatable |
| Tier IV Bounty Decree | `12 Gold` | `bountiful:decree` NBT `{"bountiful:decree_data":"{\"ids\":[\"frontier_void_mastery\"]}"}` | — | `5–25 G` bounties |
| Tech T4: Osmium Ingots (x8) | `12 Gold` | `8x mekanism:ingot_osmium` | `3 G` | `4.0×` |
| Tech T4: Refined Obsidian (x4) | `18 Gold` | `4x mekanism:ingot_refined_obsidian` | `5 G` | `3.6×` |
| Tech T4: Atomic Alloys (x4) | `24 Gold` | `4x mekanism:alloy_atomic` | `6 G` | `4.0×` |
| Tech T4: Polonium Pellets (x2) | `40 Gold` | `2x mekanism:pellet_polonium` | `12 G` | `3.3×` |
| Tech T4: End Steel Ingots (x4) | `12 Gold` | `4x enderio:end_steel_ingot` | `2 G` | `6.0×` |
| Magic T4: Gaia Spirits (x8) | `20 Gold` | `8x botania:life_essence` | `6 G` | `3.3×` |
| Magic T4: Gaia Spirit Ingot (x1) | `16 Gold` | `1x botania:gaia_ingot` | `4 G` | `4.0×` |
| Magic T4: Stellarite Pieces (x2) | `12 Gold` | `2x forbidden_arcanus:stellarite_piece` | `3 G` | `4.0×` |
| Magic T4: Dark Matter (x2) | `20 Gold` | `2x forbidden_arcanus:dark_matter` | `5 G` | `4.0×` |
| Magic T4: Dark Nether Star (x1) | `40 Gold` | `1x forbidden_arcanus:dark_nether_star` | `8 G` | `5.0×` |
| Void T4: Terramity Void Alloy (x4) | `20 Gold` | `4x terramity:void_alloy` | `8 G` | `2.5×` |
| Void T4: Tyrant Scales (x4) | `20 Gold` | `4x skarrier_mobs:tyrant_scale` | `8 G` | `2.5×` |
| Cataclysm T4 Boss Eyes *(6 eyes)* | `15–20 Gold` | `cataclysm:{void,mech,abyss,desert,cursed,storm}_eye` | — | Live in Market |

### B. Tier 5 Market (`tier_5_convergence`, `25 Gold – 5 Platinum` Band)
| Market Entry | Price | Reward Item & Qty | Live Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :---: | :---: |
| Tier V Apex Guild Scholarship *(1×)* | `1–2 Platinum` | `2–3x synota:skill_tome_major` | — | Non-repeatable |
| Tier V Bounty Decree | `50 Gold` | `bountiful:decree` NBT `{"bountiful:decree_data":"{\"ids\":[\"frontier_convergence\"]}"}` | — | `25–64 G` & `1 P` bounties |
| Tech T5: Antimatter Pellet (x1) | `2 Platinum` | `1x mekanism:pellet_antimatter` | `25 G` | `8.0×` |
| Endgame RS: Dimension Card | `2 Platinum` | `1x rsinfinitybooster:dimension_card` | — | Cross-dim RS |
| Endgame Magic: Eternal Stella | `2 Platinum` | `1x forbidden_arcanus:eternal_stella` | — | Single-use |
| Terramity T5: Black Matter (x2) | `25–40 Gold` *(or `1 P`)* | `2x terramity:black_matter` | `6 G` *(rebalanced)* | `4.2×–16.7×` |
| Terramity T5: Antiprism (x4) | `25–30 Gold` *(or `1x = 1 P`)* | `4x terramity:antiprism` | `6 G` *(rebalanced)* | `4.2×–5.0×` |
| Apex Combat Manuals | `1–2 Platinum` | `wom:{true_berserk,time_travel,lunar_eclipse,solar_arcano,demonic_ascension}`, `epicfight:wrathful_lighting` | — | Verified IDs |

---

## 4. Complete Live Boss Trophy Shipping Bin Scale (Tiers 1–5)

| Trophy Item | Shipping Bin File | First-Clear Quest Reward | Repeat Shipping Bin Payout |
| :--- | :--- | :---: | :---: |
| `synota:frontier_boss_trophy` | `synota_adv_boss_trophy.json` | `1 Gold` | **`40 Silver`** |
| `synota:sun_spirit_trophy` | `tier2_boss_sun_spirit_trophy.json` | `5 Gold` | **`3 Gold`** |
| `synota:nether_lord_trophy` | `tier3_boss_nether_lord_trophy.json` | `20 Gold` | **`10 Gold`** |
| `synota:void_guardian_trophy` | `tier4_boss_void_guardian_trophy.json` | `1 Platinum` (`100 G`) | **`40 Gold`** |
| `synota:apex_guild_trophy` | `tier5_boss_apex_guild_trophy.json` | `5 Platinum` | **`2 Platinum`** |

---

## 5. Canonical Biome Difficulty & Progression Spec (Handoffs for Agents 1, 2 & 4)

### Single Source of Truth: Biome Tags
All agents read the 5 mutually exclusive tags in `pack/kubejs/data/synota/tags/worldgen/biome/`:
- **`#synota:biome_tier_0`** (`69` entries — ~45–50% Overworld safe Homestead biomes)
- **`#synota:biome_tier_1`** (`75` entries — ~30% Overworld Frontier Wilds)
- **`#synota:biome_tier_2`** (`38` entries — ~12–15% Harsh Overworld Peaks/Caves + all `#aether:is_aether`)
- **`#synota:biome_tier_3`** (`21` entries — 6 rare extreme Overworld pockets: `minecraft:deep_dark`, `terramity:scorched_caves`, `terralith:volcanic_crater`, `volcanic_peaks`, `caldera`, `cave/mantle_caves` + all `#minecraft:is_nether` & `#incendium:all_incendium_biomes`)
- **`#synota:biome_tier_4`** (`10` entries — all `#minecraft:is_end` & `#nullscape:all_nullscape_biomes`)

> **Important Validation Note:** Tag names intentionally use `biome_tier_0..4` (NOT `tier_0..4_*`) so `scripts/validate_pack.py`'s `stage_ref_re` never confuses them with canonical AStages IDs.

### Shared Spawn-Locked Mob Tier Contract (Agent 1 ↔ Agent 3)
- **Persistent NBT Key:** `synota_biome_tier` (`int`, `0..4`) written onto `mob.getPersistentData()` at spawn time (`FinalizeSpawn` / first `EntityJoinLevelEvent` when `!mob.getPersistentData().contains("synota_biome_tier")`) **and synced to clients** (e.g., via lightweight sync packet or entity tracking sync so client target UI can render stars!).
- **Recommended Non-Boss Hostile Scaling Curve (exclude `#forge:bosses` & passive/tamed mobs):**
  - **Tier 0 (`synota_biome_tier = 0`):** `1.0×` HP · `1.0×` Attack · `+0` Armor · *(no stars)*
  - **Tier 1 (`synota_biome_tier = 1`):** `1.35×` HP · `1.20×` Attack · `+2` Armor · **`★`**
  - **Tier 2 (`synota_biome_tier = 2`):** `1.80×` HP · `1.45×` Attack · `+4` Armor · **`★★`**
  - **Tier 3 (`synota_biome_tier = 3`):** `2.35×` HP · `1.75×` Attack · `+8` Armor · **`★★★`**
  - **Tier 4 (`synota_biome_tier = 4`):** `2.80×` HP · `2.00×` Attack · `+10` Armor · **`★★★★`**
- **Agent 3 (`06_loot_balance.js`) is ALREADY wired** to read `entity.persistentData.getInt('synota_biome_tier')` on `EntityEvents.death` and grant scaled Coin pouches + bonus XP (anti-kiting, anti-fake-player).

### Handoff Checklist — Agent 1 (`synota_core`)
1. **Sync `BiomeTierResolver.java`** to read `#synota:biome_tier_0..4` biome tags first (with fallback keyword rules matching the new expanded Tier 0 / rare Tier 3 Overworld split!).
2. **Safe Tier 0 World Spawn Guarantee:** On Overworld spawn initialization (`LevelEvent.CreateSpawnPosition` / first player join fallback), spiral-search outward until world spawn lands on a safe surface inside `#synota:biome_tier_0` so players never spawn inside a Tier 2–3 biome.
3. **Spawn-Locked Hostile Mob Scaling:** On non-boss hostile spawn, resolve the spawn biome's tier (`0..4`), stamp `synota_biome_tier` in `persistentData`, apply persistent attribute modifiers (HP, Attack Damage, Armor) using fixed UUIDs (idempotent on chunk reload!), and sync `synota_biome_tier` to tracking clients.
4. **Target Mob Tier Stars UI:** Render `1–4` crisp tier-colored stars (`★`..`★★★★`) above a targeted/locked-on/looked-at scaled mob (integrating cleanly with Epic Fight's red lock-on arrow/highlight AND standard crosshair look-at so players immediately recognize mob tier before engaging!).

### Handoff Checklist — Agent 4 (`mod-integration`)
1. **Hybrid Ore Motherlodes (Forge Biome Modifiers):** Keep baseline ores spawning lightly everywhere (AStages-gated), and add Forge `biome_modifier` bonus ore veins (`forge:add_features`) targeting:
   - `#synota:biome_tier_1`: rich Iron, Tin, Silver, Lead, Gold veins
   - `#synota:biome_tier_2`: rich Diamond, Emerald, Nickel, Sapphire, Topaz, Dimlite, Gaianite veins
   - `#synota:biome_tier_3` (Overworld pockets): rich Malum Soulstone/Cthonic Gold, F&A Arcane Crystal/Stella Arcanum, Terramity Iridium/Iridescent, Skarrier Invulnerite veins
2. **Tier-Gated Scary Mob Spawns (`forge/biome_modifier` overrides):** Override `skarrier_mobs`'s `{"type": "forge:any"}` Overworld spawn modifiers (`bowlder`, `breacher`, `colossadon`, `dragger`, `eater`, `freeze`, `frost`, `gadlisk`, `glowin`, `gorger`, `slither_matriarch`, `slither_spawner_dummy`, `vicemaw`, `viruleon`, `voidrake`, `wretch`, `wrought`) and `terramity:uvogre` (`uvogre_biome_modifier.json`) so scarier horrors only spawn in `#synota:biome_tier_1` / `#synota:biome_tier_2` / `#synota:biome_tier_3` (never wandering into cozy Tier 0 Homesteads!).
3. **Upstream Config Fixes From Full-Pack Loot Audit:**
   - `pack/config/lightmanscurrency-common.txt`: set `[loot.chests] enabled=false`, `[loot.entities] enabled=false`, `allowFakePlayerDrops=false`, `[events] chocolate=false`, `startingRewards=false`, `lootReplacements=false`, `[villagers] piglinsBarterCoins=false`, `addCashier=false`.
   - `pack/defaultconfigs/sophisticatedbackpacks-server.toml`: remove `minecraft:enderman|minecraft:chests/end_city_treasure` and `minecraft:witch|minecraft:chests/buried_treasure` from `entityLootTableList` (replace with `stronghold_corridor` / `betterwitchhuts:chests/hut_0`) and cap Day-1 mob backpack tiers.
   - `pack/config/artifacts/common.json5`: raise `artifactRarity` from `1.0` → `2.0` and set `campsite.count` from `4` → `2` (prevents curio spam across 5 stacked curio mods).
   - `pack/config/epicfight-common.toml`: set `skill_book_mob_drop_chance_modifier = -100` and `skill_book_chest_drop_chance_modifier = -100`.

### Handoff Checklist — Agent 2 (`quests-and-gating`)
1. Add soft-loot AStages gates for the 4 ungated Overworld drops caught in the JAR audit:
   - `enderio:dark_steel_sword` → `tier_3_scorched_depths`
   - Cataclysm Overworld `black_steel` / `ancient_metal` weapons & accessories (`ring_of_grudged`, `berserker_soul_amulet`, `unbreakable_skull`, `vitality_ankh`, `sturdy_boots`) → `tier_2_sky_and_steel` / `tier_3_scorched_depths`
   - `terramity:duskrok_greatsword` & `terramity:overclocked_microwave` → `tier_2_sky_and_steel`
   - `relics:magic_mirror` → `tier_1_frontier` (matching Waystones)
2. Optionally align `frontier_guild_market.snbt` Row 11 Black Matter / Antiprism buy prices with §3B above (existing `1 P` prices remain safely `> 16×` above bin base with zero arbitrage!).

---

## 6. Wave 5 Expansion — Deepened Skill Trees & Wave 4b Economy / Loot

### 6A. Expanded Pufferfish's Skills 0.19.2 Trees (`122` Total Skills, Zero Bridging Keystones)
All 4 categories under `pack/config/puffish_skills/categories/{combat,mining,farming,exploration}/` have been expanded with deeper intermediate stepping-stones, **strictly dead-end unidirectional Keystones**, and steeper Combat multi-classing XP curves:

| Category | Skills | Structure | Keystone Wiring (Non-Bridging) | `level_limit` | XP Expression (`experience_per_level`) |
| :--- | :---: | :--- | :--- | :---: | :--- |
| **`combat`** | **65** | `origin` + 4 branches × `16` (`1 → 2a..7a → apex_a`, `1 → 2b..7b → apex_b`, dead-end `key`) | `normal.unidirectional`: `[<branch>_4a, <branch>_key]` & `[<branch>_4b, <branch>_key]` (**0 outgoing edges!**) | **30** *(+1 start)* | `min(level ^ 2.6 * 3.5 + level * 28 + 75, 22000)` |
| **`mining`** | **19** | `origin → 1 → 2a..8a → apex_a` / `2b..8b → apex_b` + dead-end `mining_key` | `normal.unidirectional`: `[mining_5a, mining_key]` & `[mining_5b, mining_key]` | **18** | `min(level ^ 1.8 * 20 + level * 16 + 55, 5000)` |
| **`farming`** | **19** | `origin → 1 → 2a..8a → apex_a` / `2b..8b → apex_b` + dead-end `farming_key` | `normal.unidirectional`: `[farming_5a, farming_key]` & `[farming_5b, farming_key]` | **18** | `min(level ^ 1.8 * 18 + level * 18 + 55, 5000)` |
| **`exploration`** | **19** | `origin → 1 → 2a..8a → apex_a` / `2b..8b → apex_b` + dead-end `explore_key` | `normal.unidirectional`: `[explore_5a, explore_key]` & `[explore_5b, explore_key]` | **18** | `min(level ^ 1.8 * 14000 + level * 12000 + 50000, 2800000)` |

- **Combat Point Budget & Curve:**
  - One sub-branch (`1` + `2a..7a` + `key` + `apex` [cost 2]) = **10 points** (achievable across Tiers 0–2).
  - Full class branch (both halves + `key` + chosen `apex`) = **16 points** (comfortably achieved across Tier 2–4 play).
  - Multi-classing into a 2nd/3rd/4th combat class (Levels 19–30) requires steep endgame grinding (`level ^ 2.6` scaling up to `22,000` XP/level).
- **Mutually Exclusive Apex Ultimates:** All 7 Apex pairs remain wired via `exclusive.bidirectional` (`melee_apex_a ↔ b`, `arcane_apex_a ↔ b`, `ranged_apex_a ↔ b`, `bulwark_apex_a ↔ b`, `mining_apex_a ↔ b`, `farming_apex_a ↔ b`, `explore_apex_a ↔ b`).
- **Structural & Anti-Arbitrage Verification:**
  - Minimum inter-node grid spacing: **`72.0px`** across all 4 tabs (zero overlaps, zero crossing lines, zero orphan nodes, zero paths bridging side A ↔ side B through any keystone).
  - Max Shipping Bin multipliers across max-spec Mining + Farming remain strictly `< 2.50×` Market floor:
    - Global + Crop: **`1.95×`** (`+0.57` global + `+0.38` crop)
    - Global + Meat: **`1.99×`** (`+0.57` global + `+0.42` meat)
    - Global + Gem: **`2.15×`** (`+0.57` global + `+0.58` gem)

### 6B. Wave 4b Shipping Bin Expansion (`+37` JAR-Verified Trades → `222` Total)
All 37 new trades live in `pack/kubejs/data/shippingbin/trades/`, strictly use JAR-verified item IDs, obey `2 <= output.count <= 42` for smooth multiplier scaling, and exclude exploit-prone raw/stone/redundant items (`bloodmagic:blankslate`, `aether_redux:gravitite_ingot`, `aether_redux:refined_sentrite`):

- **Hexerei (Tier 1–2 Magic, 8 trades):**
  - `8x hexerei:dried_{belladonna,mandrake,mugwort,yellow_dock}_flowers` → `4 Silver` (`crop`)
  - `4x hexerei:dried_sage_bundle` → `6 Silver` (`crop`)
  - `16x hexerei:selenite_shard` → `2 Silver` (`gem` — priced conservatively like Amethyst due to budding selenite growth)
  - `4x hexerei:infused_fabric` → `8 Silver` (`general`) · `4x hexerei:quicksilver_bottle` → `10 Silver` (`general`)
- **Deep Aether & The Aether: Redux (Tier 2 Aether, 8 trades):**
  - `8x deep_aether:skyjade` → `14 Silver` (`gem`) · `2x deep_aether:stratus_ingot` → `20 Silver` (`gem`)
  - `8x deep_aether:cooked_quail` → `4 Silver` (`meat`) · `8x deep_aether:cooked_aerglow_fish` → `5 Silver` (`meat`)
  - `4x aether_redux:veridium_ingot` → `10 Silver` (`gem`) · `8x aether_redux:blueberry_bagel` → `6 Silver` (`crop`)
  - `4x aether_redux:mouse_ear_soup` → `6 Silver` (`crop`) · `4x aether_redux:enchanted_blueberry_pie` → `8 Silver` (`crop`)
- **Blood Magic (Tier 3–4 Sanguine Alchemy, 5 trades):**
  - `4x bloodmagic:reinforcedslate` → `14 Silver` (`general`) · `4x bloodmagic:infusedslate` → `32 Silver` (`general`)
  - `2x bloodmagic:demonslate` → `40 Silver` (`general`) · `2x bloodmagic:etherealslate` → `2 Gold` (`general`)
  - `2x bloodmagic:ingot_hellforged` → `4 Gold` (`gem`)
- **Deeper and Darker (Tier 3–4 Otherside, 5 trades):**
  - `4x deeperdarker:resonarium` → `24 Silver` (`gem`) · `2x deeperdarker:soul_crystal` → `24 Silver` (`gem`)
  - `2x deeperdarker:warden_carapace` → `2 Gold` (`general`) · `2x deeperdarker:reinforced_echo_shard` → `3 Gold` (`gem`)
  - `1x deeperdarker:heart_of_the_deep` → `3 Gold` (`general`)
- **End's Delight (Tier 4 End Culinary, 11 trades):**
  - `4x ends_delight:chorus_flower_tea` → `22 Silver` (`crop`) · `4x ends_delight:end_mixed_salad` → `24 Silver` (`crop`)
  - `4x ends_delight:bubble_tea` → `26 Silver` (`crop`) · `4x ends_delight:ender_noodle` → `28 Silver` (`crop`)
  - `4x ends_delight:ender_bamboo_rice` → `28 Silver` (`crop`) · `4x ends_delight:dragon_breath_soda` → `34 Silver` (`crop`)
  - `2x ends_delight:shulker_soup` → `24 Silver` (`meat`) · `2x ends_delight:grilled_shulker` → `30 Silver` (`meat`)
  - `2x ends_delight:roasted_dragon_steak` → `36 Silver` (`meat`) · `2x ends_delight:dragon_meat_stew` → `2 Gold` (`meat`)
  - `2x ends_delight:dragon_leg_with_sauce` → `2 Gold` (`meat`)

### 6C. Wave 4b Boss & Elite Coin Drops (`pack/kubejs/server_scripts/06_loot_balance.js`)
Added curated player-kill coin drops + added all 4 entities to `SYNOTA_CURATED_BOSS_EXCLUSIONS` (preventing spawn-tier mob bonus double-dropping; zero overlap with `04*.js`):
- `deep_aether:eots_controller` (Tier 2 Brass Dungeon Boss — Eye of the Storm): **`75 Silver`**
- `deeperdarker:shattered` (Tier 3 Otherside Elite): `80%` chance for **`6–12 Silver`**
- `deeperdarker:shriek_worm` (Tier 3 Otherside Ambush Mini-Boss): **`45 Silver`**
- `deeperdarker:stalker` (Tier 3–4 Otherside Apex Hunter): **`2 Gold`**

---

## 7. Wave 8 Playtest Readiness — Runtime Boot Fixes, 204-JAR Audit & Skill XP Parity

### 7A. Three P0 Runtime Boot Fixes Caught From `latest.log` & Mod Bytecode
1. **Shipping Bin (`pack/kubejs/data/shippingbin/trades/tier3_malum_refined_soulstone.json`):**
   - Fixed `Unknown item 'malum:refined_soulstone'` → **`malum:processed_soulstone`** (verified in Malum JAR).
   - Full 204-JAR (+ nested `jarjar` `thermal_core`) audit of all **222** Shipping Bin trades confirmed **0** remaining unknown item IDs, **0** un-overridden default Shipping Bin trades from the upstream JAR, **0** Market anti-arbitrage violations across all 56 Market↔Shipping Bin pairs (`>= 2.5×` floor), and **0** craft/compression exploits.
2. **Bountiful 6.0.4 Decrees & Tier 4 Enderman Bounty Exploit (`pack/kubejs/data/bountiful/**`):**
   - Bytecode inspection of `io.ejekta.bountiful.data.Decree` proved only `{id, objectives, rewards, requires, replace, name}` are valid fields; removed unsupported `"canSpawn"` and `"canReveal"` keys from all 4 Tier 2–5 decrees (`frontier_sky_and_steel.json`, `frontier_scorched_depths.json`, `frontier_void_mastery.json`, `frontier_convergence.json`), eliminating all **4** `JsonDecodingException` parse failures on server boot.
   - Replaced `t4_obj_hunt_enderman` (`minecraft:enderman`, `amt: 16..36`, `unitWorth: 35000` — up to `12.6 Gold` from Overworld or Enderman farms!) in `synota_t4_objs.json` with **`t4_obj_hunt_shattered`** (`deeperdarker:shattered`, `amt: 8..16`, `unitWorth: 45000`) and tuned `t4_obj_hunt_shulker` to `unitWorth: 50000`.
   - Verified all **12** Bountiful pools (**111** entries) have **0** unknown JSON keys and **0** broken item/entity IDs.
3. **LootJS Runtime Crash Fix (`pack/kubejs/server_scripts/06_loot_balance.js`):**
   - Live `latest.log` caught `06_loot_balance.js#185: TypeError: Cannot find function weight in object 6 coin_copper`, which aborted all biome-tier chest caches, barren dungeon buffs, Warden Sculk Catalyst restoration, and curated boss coin drops below line 185!
   - Bytecode inspection of `LootEntry.class`, `LootEntryWrapper.class`, and `LootActionsContainer.class` (`lootjs-forge-1.20.1-2.13.1.jar`) confirmed `addWeightedLoot(NumberProvider, LootEntry[])` requires `LootEntry.of(item, count).withWeight(int)`. Replaced all 61 `Item.of(...).weight(...)` entries with **`LootEntry.of(...).withWeight(...)`**.
   - Added defensive `replaceLoot('minecraft:ancient_debris', 'minecraft:gold_ingot')` and `replaceLoot('minecraft:netherite_ingot', 'minecraft:diamond')` to Tier 0–1 Overworld chests (`#synota:biome_tier_0`, `#synota:biome_tier_1`) after auditing all Wave 4b/5 structure mod chest loot tables (`dungeons-and-taverns`, `ctov`, `bloodmagic`, `deeperdarker`, `hexerei`, `deep_aether`, `aether_redux`, `biomeswevegone`, `supplementaries`).

### 7B. Mining & Farming Skill Tree XP Parity (`#synota:*` XP Tags + `experience.json`)
Created 4 strictly JAR-verified datapack tags (`"replace": false`, zero `tier_*.json` item tags so zero overlap with Agent 1):
- [**`pack/kubejs/data/synota/tags/blocks/mining_xp_ores.json`**](../pack/kubejs/data/synota/tags/blocks/mining_xp_ores.json) (**36** entries): wraps `#forge:ores` + **35** missing real ores (`minecraft:ancient_debris`, `irons_spellbooks:arcane_debris`, `deep_aether:skyjade_ore`, `aether_redux:veridium_ore`, `bloodmagic:dungeon_ore`, `occultism:iesnium_ore_natural`, `occultism:copper_ore`, 5 `forbidden_arcanus` arcane crystal & runic stone ores, 4 `skarrier_mobs` tangled deepslate ores, and all 19 `terramity` ores).
- [**`pack/kubejs/data/synota/tags/items/mining_xp_smeltables.json`**](../pack/kubejs/data/synota/tags/items/mining_xp_smeltables.json) (**47** entries): wraps `#forge:ingots` & `#forge:gems` + **45** missing smeltable scraps, minerals, alloys & gems across Vanilla, Aether, Deeper & Darker, Thermal, Enigmatic Legacy, Forbidden & Arcanus, Iron's Spells, Malum, Skarrier Mobs (7), and Terramity (21).
- [**`pack/kubejs/data/synota/tags/blocks/farming_xp_crops.json`**](../pack/kubejs/data/synota/tags/blocks/farming_xp_crops.json) (**44** entries): wraps `#minecraft:crops` + **43** missing harvestables across Vanilla (`pumpkin`, `melon`, `cocoa`, `nether_wart`, `sweet_berry_bush`, `chorus_flower`), Farmer's Delight (wild crops, rice, mushroom colonies), My Nether's Delight (bullet pepper, powdery cane/cannon, fungus colonies), End's Delight (`chorus_succulent`), Aether / Deep Aether / Aether Redux (`berry_bush`, squashes, `wyndoats`, `zanberry_bush`, `aevyrn_bush`), Oh The Biomes We've Gone (`blueberry_bush`, `aloe_vera`, `white_puffball`, fruit blocks), Hexerei (4 herb plants/bushes), Thermal (`frost_melon`), and Ars Nouveau (`sourceberry_bush`).
- [**`pack/kubejs/data/synota/tags/items/hearty_meals.json`**](../pack/kubejs/data/synota/tags/items/hearty_meals.json) (**117** entries): expands `#synota:hearty_meals` (merging cleanly with KubeJS tag additions) across Vanilla, Farmer's Delight, Aether Delight, Aether Redux, My Nether's Delight, End's Delight, and Oh The Biomes We've Gone crafted meals/pies/soups/salads/feasts.
- Wired `pack/config/puffish_skills/categories/mining/experience.json` to `#synota:mining_xp_ores` (`12 XP`) & `#synota:mining_xp_smeltables` (`5 XP`), and `pack/config/puffish_skills/categories/farming/experience.json` to `#synota:farming_xp_crops` (`2 XP`) & `#synota:hearty_meals` (`12 XP`, removing the duplicate `is_pie` check that would double-count `farmersdelight:apple_pie`).
