# Handoff from Agent 3 (Skill Tree, Economy & Loot) — Wave 3 Complete

> **Branch:** `feat/skills-and-economy`
> **Canonical Coin Curve (Terraria 100:1):** `100` Copper (`lightmanscurrency:coin_copper`) = `1` Silver (`lightmanscurrency:coin_iron`) · `100` Silver = `1` Gold (`lightmanscurrency:coin_gold`) · `100` Gold = `1` Platinum (`lightmanscurrency:coin_emerald`).
> **Anti-Arbitrage Law:** Every Frontier Guild Market buy price MUST be **≥ 2.5×** the item's base Shipping Bin sell value (so even maxed Farming + Mining sell multipliers can never buy-and-resell for profit). Raw infinite blocks (`logs`, `planks`, stone/cobble) and `minecraft:emerald` are strictly excluded from the Shipping Bin.

---

## 1. Status of Economy, Skill Tree & Loot Systems (Live on `feat/skills-and-economy`)

- **P0 Skill Tree Fix (`pack/config/puffish_skills/`):** Fixed all 4 Wave 1 `latest.log` schema errors in Pufferfish's Skills `0.19.2`:
  - Removed unsupported `anti_farming` from `categories/mining/experience.json` (also removed stone source to block cobblegen farming; Mining now levels cleanly from `#forge:ores` + `#forge:ingots` smelting) and `categories/farming/experience.json` (`break_block`).
  - Replaced invalid `puffish_skills:breed_animal` in `categories/farming/experience.json` with verified `puffish_skills:increase_stat` on `minecraft.custom:minecraft.animals_bred` (`amount * 16`).
  - Audited all 4 tabs (`combat`, `mining`, `farming`, `exploration`, 77 nodes total) — ready to boot with **0 errors and 0 warnings**.
- **Shipping Bin (`pack/kubejs/data/shippingbin/trades/`):** **174 live trades** — all 49 built-in `ShippingBin-forge-1.20.1-5.jar` defaults overridden (zero vanilla Emeralds, zero raw logs/planks, zero storage-block arbitrage), all Phase 3 trades active, PLUS **42 new Wave 3 trades** covering `naturalist` cooked meats, `terramity` Tiers 2–5 gems/alloys, `skarrier_mobs` Tiers 2–4 drops, and installed Tier 4–5 Endgame materials (`cataclysm`, `botania` Gaia, `forbidden_arcanus` T4, `enderio:end_steel_ingot`).
- **Bountiful Decrees & Pools (`pack/kubejs/data/bountiful/`):** Strictly locked to **`10 unitWorth = 1 Copper`** (`1,000 = 1 Silver`, `100,000 = 1 Gold`) with `"replace": true` on every pool:
  - Tier 0–1: `frontier_guild` (`frontier_guild_objs`, `frontier_guild_rews` + `_all_rews`; `30–80 C` to `2–8 S`)
  - Tier 2: `frontier_sky_and_steel` (`synota_t2_objs`, `synota_t2_rews`; `canSpawn: false, canReveal: true`; `10–40 S` + rare `synota:skill_tome_minor`)
  - Tier 3: `frontier_scorched_depths` (`synota_t3_objs`, `synota_t3_rews`; `canSpawn: false, canReveal: true`; `40 S – 3 G` + rare `synota:skill_tome_major`)
  - **NEW Tier 4:** `frontier_void_mastery` (`synota_t4_objs`, `synota_t4_rews`; `canSpawn: false, canReveal: true`; `5–25 G` + rare `synota:skill_tome_major`, 100% currently installed Tier 4 items/mobs)
- **Loot Balance (`pack/kubejs/server_scripts/06_loot_balance.js`):** Strips generic non-boss mob `epicfight:skillbook` drops and Terramity progression/economy-bypass chest items (`slot_machine`, `antimatter_bomb`, `black_hole_bomb`, `warp_whistle`, `ocarina_of_power`), and adds `killedByPlayer()` Terraria coin drops for vanilla, Aether, Terramity (10 bosses: `50 S – 25 G`), and Skarrier Mobs (elites/bosses: `40 S – 15 G`, single-part targeting on multi-phase bosses).

---

## 2. Tier 0–1 Market Baseline (For Reference — Already Applied / Verified)

| Existing Market Quest | Approved Price / Rule | Reason |
| :--- | :--- | :--- |
| `Buy: Gourmet Beef Stew (x4)` | **`6 Silver`**, repeatable | `3.75×` safe margin above `4x beef_stew` (`1.60 S` Shipping Bin base). |
| Guild Mastery Scholarships | **One-time per tier (`can_repeat: false`):**<br>• T1 (`tier_1_frontier`): `40 Silver` → `1x synota:skill_tome_minor`<br>• T2 (`tier_2_sky_and_steel`): `2 Gold` → `2x synota:skill_tome_minor`<br>• T3 (`tier_3_scorched_depths`): `10 Gold` → `1x synota:skill_tome_major`<br>• T4 (`tier_4_void_mastery`): `40 Gold` → `2x synota:skill_tome_major`<br>• T5 (`tier_5_convergence`): `1 Platinum` → `3x synota:skill_tome_major` | Protects 4-tab build identity once Tier 2–5 bosses pay `5 G – 5 P`. |
| Tier 1 Cross-Branch (`seared_bricks`, `bronze`, `source_gem`, `arcane_essence`) | `5–6 Silver` | Shipping Bin values are `12%–32%` of Market buy price — exploit-proof. |

---

## 3. Tier 2 Frontier Guild Market Pricing Table (`tier_2_sky_and_steel`)

> **Target Band:** `20 Silver – 3 Gold` · **Boss Quest Reward:** `5 Gold` · **Single-denomination coins** for clean FTB Quests tasks.

### A. Utility, Catch-Up & Boss Trackers (Tier 2)
| Market Entry | Stage Gate | Price | Reward Item & Qty | Repeatable | Notes |
| :--- | :--- | :--- | :--- | :---: | :--- |
| Guild Respec Scroll | *(Tier 0)* | `5 Silver` | `1x synota:guild_respec_scroll` | Yes | Resets all 4 tabs |
| Tier II Catch-Up Charter | `tier_2_sky_and_steel` | `35 Silver` | `1x synota:guild_catchup_t2` | Yes | Late-joining friend catch-up |
| Tier II Guild Mastery Scholarship | `tier_2_sky_and_steel` | `2 Gold` | `2x synota:skill_tome_minor` | **No** | One-time per player |
| Tier II Expedition Feast (x4) | `tier_2_sky_and_steel` | `20 Silver` | `4x aetherdelight:quail_stew` | Yes | `3.3×` Bin base (`6 S` per 4) |
| Boss Tracker: Night Lich | `tier_2_sky_and_steel` | `50 Silver` | `1x bosses_of_mass_destruction:soul_star` | Yes | Optional Tier 2 side boss |
| Aether Portal Starter Kit | `tier_2_sky_and_steel` | `40 Silver` | `10x minecraft:glowstone` + `1x minecraft:water_bucket` | Yes | Aether Portal QoL |
| Tier II Bounty Decree | `tier_2_sky_and_steel` | `25 Silver` | `bountiful:decree` NBT `{"bountiful:decree_data":"{\"ids\":[\"frontier_sky_and_steel\"]}"}` | Yes | Guaranteed Tier 2 Decree |

### B. Tier 2 Combat Manuals (`epicfight:skillbook`)
| Market Entry | Price | Skill NBT |
| :--- | :--- | :--- |
| Combat Manual: Stamina Pillager | `45 Silver` | `{skill:"epicfight:stamina_pillager"}` |
| Combat Manual: Endurance | `50 Silver` | `{skill:"epicfight:endurance"}` |
| Combat Manual: Berserker | `75 Silver` | `{skill:"epicfight:berserker"}` |
| Combat Manual: Impact Guard | `80 Silver` | `{skill:"epicfight:impact_guard"}` |
| Combat Manual: Phantom Ascent | `1 Gold` | `{skill:"epicfight:phantom_ascent"}` |
| Combat Manual: Hypervitality | `1 Gold` | `{skill:"epicfight:hypervitality"}` |

### C. Tier 2 Cross-Branch Materials (All ≥ 3.1× Live Shipping Bin Base)
| Market Entry | Price | Reward Item & Qty | Live Bin Base | Buy/Sell Ratio |
| :--- | :--- | :--- | :---: | :---: |
| Tech T2: Invar Ingots (x8) | `35 Silver` | `8x thermal:invar_ingot` | `10 S` | `3.5×` |
| Tech T2: Electrum Ingots (x8) | `40 Silver` | `8x thermal:electrum_ingot` | `12 S` | `3.3×` |
| Tech T2: Signalum Ingots (x4) | `45 Silver` | `4x thermal:signalum_ingot` | `10 S` | `4.5×` |
| Tech T2: Lumium Ingots (x4) | `50 Silver` | `4x thermal:lumium_ingot` | `12 S` | `4.2×` |
| Tech T2: Machine Frame | `1 Gold` | `1x thermal:machine_frame` | — | Safe |
| Magic T2: Uncommon Ink (x4) | `25 Silver` | `4x irons_spellbooks:uncommon_ink` | `8 S` | `3.1×` |
| Magic T2: Rare Ink (x2) | `50 Silver` | `2x irons_spellbooks:rare_ink` | `16 S` | `3.1×` |
| Magic T2: Manasteel Ingots (x8) | `35 Silver` | `8x botania:manasteel_ingot` | `10 S` | `3.5×` |
| Magic T2: Mana Pearls (x4) | `45 Silver` | `4x botania:mana_pearl` | `14 S` | `3.2×` |
| Magic T2: Mana Diamonds (x4) | `60 Silver` | `4x botania:mana_diamond` | `18 S` | `3.3×` |
| Magic T2: Terrasteel Ingots (x2) | `2 Gold` | `2x botania:terrasteel_ingot` | `50 S` | `4.0×` |
| Aether T2: Ambrosium Shards (x16) | `25 Silver` | `16x aether:ambrosium_shard` | `8 S` | `3.1×` |
| Aether T2: Zanite Gemstones (x8) | `40 Silver` | `8x aether:zanite_gemstone` | `12 S` | `3.3×` |
| Aether T2: Enchanted Gravitite (x4) | `1 Gold` | `4x aether:enchanted_gravitite` | `30 S` | `3.3×` |
| Terramity T2: Dimlite Ingots (x4) | `50 Silver` | `4x terramity:dimlite_ingot` | `14 S` | `3.6×` |
| Skarrier T2: Resisteel Ingots (x4) | `50 Silver` | `4x skarrier_mobs:resisteel_ingot` | `14 S` | `3.6×` |

---

## 4. Tier 3 Frontier Guild Market Pricing Table (`tier_3_scorched_depths`)

> **Target Band:** `1 Gold – 25 Gold` · **Boss Quest Reward:** `20 Gold`

### A. Utility, Catch-Up & Co-op Commerce (Tier 3)
| Market Entry | Price | Reward Item & Qty | Repeatable | Notes |
| :--- | :--- | :--- | :---: | :--- |
| Tier III Catch-Up Charter | `2 Gold` | `1x synota:guild_catchup_t3` | Yes | Late-joining friend catch-up |
| Tier III Guild Mastery Scholarship | `10 Gold` | `1x synota:skill_tome_major` | **No** | One-time per player |
| Player Commerce Kit (Vending Machine) | `3 Gold` | `1x lightmanscurrency:vending_machine` | Yes | Player co-op shops |
| Tier III Bounty Decree | `2 Gold` | `bountiful:decree` NBT `{"bountiful:decree_data":"{\"ids\":[\"frontier_scorched_depths\"]}"}` | Yes | Guaranteed Tier 3 Decree |
| Boss Tracker: Netherite Monstrosity | `6 Gold` | `1x cataclysm:monstrous_eye` | Yes | Soul Blacksmith locator |
| Boss Tracker: Ignis | `6 Gold` | `1x cataclysm:flame_eye` | Yes | Burning Arena locator |

### B. Tier 3 Combat Manuals (`epicfight:skillbook`)
| Market Entry | Price | Skill NBT |
| :--- | :--- | :--- |
| Combat Manual: Forbidden Strength | `3 Gold` | `{skill:"epicfight:forbidden_strength"}` |
| Combat Manual: Emergency Escape | `3 Gold` | `{skill:"epicfight:emergency_escape"}` |
| Combat Manual: Demolition Leap | `4 Gold` | `{skill:"epicfight:demolition_leap"}` |
| Combat Manual: Death Harvest | `5 Gold` | `{skill:"epicfight:death_harvest"}` |
| WoM Manual: Counter Attack | `5 Gold` | `{skill:"wom:counter_attack"}` |
| WoM Manual: Vengeful Parry | `6 Gold` | `{skill:"wom:vengeful_parry"}` |
| WoM Manual: Shadow Step | `6 Gold` | `{skill:"wom:shadow_step"}` |
| WoM Manual: Mindset | `8 Gold` | `{skill:"wom:mindset"}` |

### C. Tier 3 Cross-Branch Materials (All ≥ 2.9× Live Shipping Bin Base)
| Market Entry | Price | Reward Item & Qty | Live Bin Base | Buy/Sell Ratio |
| :--- | :--- | :--- | :---: | :---: |
| Tech T3: Enderium Ingots (x4) | `2 Gold` | `4x thermal:enderium_ingot` | `60 S` | `3.3×` |
| Tech T3: Cobalt Ingots (x8) | `1 Gold` | `8x tconstruct:cobalt_ingot` | `35 S` | `2.9×` |
| Tech T3: Dark Steel Ingots (x8) | `2 Gold` | `8x enderio:dark_steel_ingot` | `60 S` | `3.3×` |
| Tech T3: Vibrant Alloy (x4) | `2 Gold` | `4x enderio:vibrant_alloy_ingot` | `48 S` | `4.2×` |
| Tech T3: Plastic Sheets (x16) | `1 Gold` | `16x industrialforegoing:plastic` | `8 S` | `12.5×` |
| Tech T3: Pink Slime Ingots (x4) | `3 Gold` | `4x industrialforegoing:pink_slime_ingot` | `60 S` | `5.0×` |
| Tech T3: Quartz Enriched Iron (x16) | `1 Gold` | `16x refinedstorage:quartz_enriched_iron` | `24 S` | `4.2×` |
| Tech T3: Advanced Processors (x4) | `3 Gold` | `4x refinedstorage:advanced_processor` | `80 S` | `3.75×` |
| Magic T3: Epic Ink (x2) | `2 Gold` | `2x irons_spellbooks:epic_ink` | `60 S` | `3.3×` |
| Magic T3: Legendary Ink (x1) | `8 Gold` | `1x irons_spellbooks:legendary_ink` | `2 G` | `4.0×` |
| Magic T3: Iesnium Ingots (x4) | `3 Gold` | `4x occultism:iesnium_ingot` | `80 S` | `3.75×` |
| Magic T3: Soul Stained Steel (x8) | `3 Gold` | `8x malum:soul_stained_steel_ingot` | `80 S` | `3.75×` |
| Magic T3: Elementium Ingots (x4) | `2 Gold` | `4x botania:elementium_ingot` | `60 S` | `3.3×` |
| Magic T3: Arcane Crystals (x4) | `2 Gold` | `4x forbidden_arcanus:arcane_crystal` | `50 S` | `4.0×` |
| Nether T3: Netherite Ingot (x1) | `8 Gold` | `1x minecraft:netherite_ingot` | `2 G` | `4.0×` |
| Terramity T3: Hellspec Alloy (x2) | `2 Gold` | `2x terramity:hellspec_alloy` | `36 S` | `5.6×` |
| Skarrier T3: Deep Alloy Ingots (x4) | `2 Gold` | `4x skarrier_mobs:deep_alloy_ingot` | `36 S` | `5.6×` |

---

## 5. Approved Tier 4 Frontier Guild Market Pricing Table (`tier_4_void_mastery`)

> **Target Band (`PROGRESSION_CONTRACT.md`):** `10 Gold – 1 Platinum` (`100 Gold`) · **Boss Quest Reward:** `1 Platinum` (`lightmanscurrency:coin_emerald` x1).
> Items marked `[Verify w/ Agent 4 Wave 3]` belong to Mekanism (being added in Wave 3).

### A. Utility, Catch-Up, Decrees & Cataclysm T4 Boss Trackers
| Market Entry | Stage Gate | Price | Reward Item & Qty | Repeatable | Notes |
| :--- | :--- | :--- | :--- | :---: | :--- |
| Tier IV Catch-Up Charter | `tier_4_void_mastery` | `10 Gold` | `1x synota:guild_catchup_t4` | Yes | Late-joining friend catch-up (Market-only!) |
| Tier IV Guild Mastery Scholarship | `tier_4_void_mastery` | `40 Gold` | `2x synota:skill_tome_major` | **No** | One-time per player |
| Tier IV Bounty Decree | `tier_4_void_mastery` | `12 Gold` | `bountiful:decree` NBT `{"bountiful:decree_data":"{\"ids\":[\"frontier_void_mastery\"]}"}` | Yes | Guaranteed Tier 4 Decree (`5–25 G` bounties) |
| Boss Tracker: Ender Guardian | `tier_4_void_mastery` | `15 Gold` | `1x cataclysm:void_eye` | Yes | Ruined Citadel locator |
| Boss Tracker: The Harbinger | `tier_4_void_mastery` | `15 Gold` | `1x cataclysm:mech_eye` | Yes | Ancient Factory locator |
| Boss Tracker: The Leviathan | `tier_4_void_mastery` | `15 Gold` | `1x cataclysm:abyss_eye` | Yes | Sunken City locator |
| Boss Tracker: Ancient Remnant | `tier_4_void_mastery` | `15 Gold` | `1x cataclysm:desert_eye` | Yes | Cursed Pyramid locator |
| Boss Tracker: Maledictus | `tier_4_void_mastery` | `15 Gold` | `1x cataclysm:cursed_eye` | Yes | Frosted Prison locator |
| Boss Tracker: Scylla *(Bonus)* | `tier_4_void_mastery` | `18 Gold` | `1x cataclysm:storm_eye` | Yes | Acropolis locator |

### B. Tier 4 Combat Manuals (`epicfight:skillbook` — JAR-Verified in `from_integrator.md` §2)
| Market Entry | Stage Gate | Price | Skill NBT | Notes |
| :--- | :--- | :--- | :--- | :--- |
| Combat Manual: Revelation | `tier_4_void_mastery` | `20 Gold` | `{skill:"epicfight:revelation"}` | Counter-window mastery passive |
| Combat Manual: Meteor Slam | `tier_4_void_mastery` | `20 Gold` | `{skill:"epicfight:meteor_slam"}` | Aerial smash combat art |
| WoM Manual: Perfect Bulwark | `tier_4_void_mastery` | `25 Gold` | `{skill:"wom:perfect_bulwark"}` | Endgame Bulwark guard art |
| WoM Manual: Dodge Master | `tier_4_void_mastery` | `25 Gold` | `{skill:"wom:dodge_master"}` | Endgame agile evasion passive |
| WoM Manual: Ender Step | `tier_4_void_mastery` | `25 Gold` | `{skill:"wom:ender_step"}` | Void-blink dodge (thematic for The End!) |
| WoM Manual: True Berserk | `tier_4_void_mastery` | `30 Gold` | `{skill:"wom:true_berserk"}` | High-stakes endgame melee art |
| WoM Manual: Vampirize | `tier_4_void_mastery` | `30 Gold` | `{skill:"wom:vampirize"}` | Endgame sustain combat passive |
| WoM Manual: Soul Protection | `tier_4_void_mastery` | `30 Gold` | `{skill:"wom:soul_protection"}` | Endgame death-ward defensive art |

### C. Tier 4 Cross-Branch Materials (All ≥ 3.3× Live/Planned Shipping Bin Base)
| Market Entry | Stage Gate | Price | Reward Item & Qty | Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :--- | :---: | :---: |
| Tech T4: End Steel Ingots (x4) | `tier_4_void_mastery` | `10 Gold` | `4x enderio:end_steel_ingot` | `2 G` *(live)* | `5.0×` |
| Tech T4: Osmium Ingots (x8) | `tier_4_void_mastery` | `12 Gold` | `8x mekanism:ingot_osmium` `[Verify w/ Agent 4]` | `3 G` *(planned)* | `4.0×` |
| Tech T4: Refined Obsidian (x4) | `tier_4_void_mastery` | `18 Gold` | `4x mekanism:ingot_refined_obsidian` `[Verify w/ Agent 4]` | `5 G` *(planned)* | `3.6×` |
| Tech T4: Atomic Alloys (x4) | `tier_4_void_mastery` | `24 Gold` | `4x mekanism:alloy_atomic` `[Verify w/ Agent 4]` | `6 G` *(planned)* | `4.0×` |
| Tech T4: Polonium Pellets (x2) | `tier_4_void_mastery` | `40 Gold` | `2x mekanism:pellet_polonium` `[Verify w/ Agent 4]` | `12 G` *(planned)* | `3.3×` |
| Magic T4: Gaia Spirits (x4) | `tier_4_void_mastery` | `12 Gold` | `4x botania:life_essence` | `3 G` *(live)* | `4.0×` |
| Magic T4: Gaia Spirit Ingot (x1) | `tier_4_void_mastery` | `16 Gold` | `1x botania:gaia_ingot` | `4 G` *(live)* | `4.0×` |
| Magic T4: Stellarite Pieces (x2) | `tier_4_void_mastery` | `12 Gold` | `2x forbidden_arcanus:stellarite_piece` | `3 G` *(live)* | `4.0×` |
| Magic T4: Dark Matter (x2) | `tier_4_void_mastery` | `20 Gold` | `2x forbidden_arcanus:dark_matter` | `5 G` *(live)* | `4.0×` |
| Magic T4: Dark Nether Star (x1) | `tier_4_void_mastery` | `32 Gold` | `1x forbidden_arcanus:dark_nether_star` | `8 G` *(live)* | `4.0×` |
| Terramity T4: Void Alloy (x2) | `tier_4_void_mastery` | `16 Gold` | `2x terramity:void_alloy` | `4 G` *(live)* | `4.0×` |
| Terramity T4: Exodium Superalloy (x1) | `tier_4_void_mastery` | `16 Gold` | `1x terramity:exodium_superalloy` | `4 G` *(live)* | `4.0×` |
| Skarrier T4: Ascendant Ingots (x2) | `tier_4_void_mastery` | `30 Gold` | `2x skarrier_mobs:ascendant_ingot` | `8 G` *(live)* | `3.75×` |
| Cataclysm T4: Witherite Ingot (x1) | `tier_4_void_mastery` | `25 Gold` | `1x cataclysm:witherite_ingot` | `6 G` *(live)* | `4.2×` |
| Cataclysm T4: Cursium Ingot (x1) | `tier_4_void_mastery` | `25 Gold` | `1x cataclysm:cursium_ingot` | `6 G` *(live)* | `4.2×` |
| Cataclysm T4: Void Core (x1) | `tier_4_void_mastery` | `30 Gold` | `1x cataclysm:void_core` | `8 G` *(live)* | `3.75×` |

---

## 6. Approved Tier 5 Frontier Guild Market Pricing Table (`tier_5_convergence`)

> **Target Band (`PROGRESSION_CONTRACT.md`):** `1 Platinum – 10 Platinum` (`lightmanscurrency:coin_emerald`, `1 P = 100 G`) · **Boss Quest Reward:** `5 Platinum + Mastery Relics`.

| Market Entry | Stage Gate | Price | Reward Item & Qty | Repeatable | Bin Base / Ratio |
| :--- | :--- | :--- | :--- | :---: | :--- |
| Tier V Apex Guild Scholarship | `tier_5_convergence` | `1 Platinum` | `3x synota:skill_tome_major` | **No** | One-time per player |
| Endgame RS: Dimension Card | `tier_5_convergence` | `2 Platinum` | `1x rsinfinitybooster:dimension_card` | Yes | Cross-dimension wireless storage |
| Endgame Magic: Eternal Stella | `tier_5_convergence` | `2 Platinum` | `1x forbidden_arcanus:eternal_stella` | Yes | Single-use unbreakable artifact |
| Endgame Tech: Antimatter Pellet (x1) | `tier_5_convergence` | `2 Platinum` | `1x mekanism:pellet_antimatter` `[Verify w/ Agent 4]` | Yes | `25 G` planned Bin (`8.0×` safe) |
| Endgame Terramity: Black Matter (x2) | `tier_5_convergence` | `1 Platinum` | `2x terramity:black_matter` | Yes | `20 G` live Bin (`5.0×` safe) |
| Endgame Terramity: Antiprism (x1) | `tier_5_convergence` | `1 Platinum` | `1x terramity:antiprism` | Yes | `18 G` live Bin (`5.6×` safe) |
| Apex WoM Art: Lunar Eclipse | `tier_5_convergence` | `1 Platinum` | `epicfight:skillbook` `{skill:"wom:lunar_eclipse"}` | Yes | Verified WoM skill |
| Apex WoM Art: Solar Arcano | `tier_5_convergence` | `1 Platinum` | `epicfight:skillbook` `{skill:"wom:solar_arcano"}` | Yes | Verified WoM skill |
| Apex WoM Art: Demonic Ascension | `tier_5_convergence` | `2 Platinum` | `epicfight:skillbook` `{skill:"wom:demonic_ascension"}` | Yes | Verified WoM skill |
| Apex WoM Art: Time Travel | `tier_5_convergence` | `2 Platinum` | `epicfight:skillbook` `{skill:"wom:time_travel"}` | Yes | Verified WoM skill |
| Hall of Fame Prestige Relic *(Optional)* | `boss_t5_apex_conquered` | `5 Platinum` | Curated post-game Mastery Relic / Prestige Trophy replica | Yes | Post-completion Platinum sink |

---

## 7. Complete Tier 1–5 Repeat Boss Trophy Shipping Bin Scale & Wave 4 Activation Queue

### A. Boss Trophy Repeat Sell Values (40%–60% of One-Time Quest Reward)
| Trophy Item | Status | First-Clear Quest Reward | Repeat Shipping Bin Payout | Notes |
| :--- | :---: | :---: | :---: | :--- |
| `synota:frontier_boss_trophy` | **Live** | `1 Gold` | **`40 Silver`** | Scales cleanly with Commerce multipliers |
| `synota:sun_spirit_trophy` | **Live** | `5 Gold` | **`3 Gold`** | Rewards extra Aether Gold Dungeon clears |
| `synota:nether_lord_trophy` | **Live** | `20 Gold` | **`10 Gold`** | Rewards repeat Monstrosity / Ignis hunts |
| `synota:void_guardian_trophy` | *Activate post-Wave 3 merge* | `1 Platinum` (`100 G`) | **`40 Gold`** | Stays `≤ 42` for safe multiplier scaling |
| `synota:apex_guild_trophy` | *Activate post-Wave 3 merge* | `5 Platinum` | **`2 Platinum`** | `count: 2` scales smoothly |

### B. Pending Wave 4 Shipping Bin & Bountiful Activation (Awaiting Agent 4 Mekanism + Agent 2 Phase 4 Items)
Once Wave 3 merges and `mekanism:*` + Phase 4 `synota:*` items exist in the workspace, Agent 3 will activate:
- **Mekanism Shipping Bin Trades (`tier4_mek_*.json`, `tier5_mek_*.json`):**
  - `mekanism:ingot_osmium` (`8x -> 3 G`), `mekanism:ingot_refined_glowstone` (`4x -> 4 G`), `mekanism:ingot_refined_obsidian` (`4x -> 5 G`), `mekanism:alloy_atomic` (`2x -> 3 G`), `mekanism:pellet_polonium` (`1x -> 6 G`), `mekanism:pellet_plutonium` (`1x -> 6 G`), `mekanism:pellet_antimatter` (`1x -> 25 G`).
- **Phase 4 Boss Trophy Shipping Bin Trades:** `tier4_boss_void_guardian_trophy.json` (`1x -> 40 G`), `tier5_boss_apex_guild_trophy.json` (`1x -> 2 P`).
- **Bountiful Expansion:** Append verified Mekanism objectives to `synota_t4_objs.json`, and activate Tier 5 Decree `frontier_convergence` (`synota_t5_objs`, `synota_t5_rews`, `25–75 Gold` + rare `1 Platinum` & `synota:skill_tome_major` band).
