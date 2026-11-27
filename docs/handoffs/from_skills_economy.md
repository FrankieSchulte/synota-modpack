# Handoff from Agent 3 (Skill Tree, Economy & Loot) — Wave 2 Complete

> **Branch:** `feat/skills-and-economy`
> **Canonical Coin Curve (Terraria 100:1):** `100` Copper (`lightmanscurrency:coin_copper`) = `1` Silver (`lightmanscurrency:coin_iron`) · `100` Silver = `1` Gold (`lightmanscurrency:coin_gold`) · `100` Gold = `1` Platinum (`lightmanscurrency:coin_emerald`).
> **Anti-Arbitrage Law:** Every Frontier Guild Market buy price MUST be **≥ 2.5×** the item's base Shipping Bin sell value (so even maxed Farming + Mining sell multipliers can never buy-and-resell for profit). Raw infinite blocks (`logs`, `planks`, stone/cobble) and `minecraft:emerald` are strictly excluded from the Shipping Bin.

---

## 1. Status of Wave 1 & Wave 2 Economy Systems (Live on `feat/skills-and-economy`)

- **4-Tab Skill Tree (`pack/config/puffish_skills/`):** Live (`combat`, `mining`, `farming`, `exploration`, 77 nodes, mutually exclusive Tier 4 Apexes). `01_welcome_and_stages.js` commands were already updated on `main` (`0.4.0-wave1`)!
- **Shipping Bin (`pack/kubejs/data/shippingbin/trades/`):** **132 live trades** — **all 49 built-in `ShippingBin-forge-1.20.1-5.jar` defaults are now overridden** (zero vanilla Emerald leaks; `logs.json` & `planks.json` shadowed by `farmersdelight:honey_glazed_ham` & `farmersdelight:stuffed_pumpkin` so raw wood is 100% unsellable; all storage blocks priced strictly `≤` unpacked item rates; `golden_carrot` tuned low to block Villager Farmer stick→emerald→carrot loops).
- **Phase 3 Shipping Bin Activated:** All Tier 2–3 trades for `aether`, `aetherdelight`, `mynethersdelight`, `botania`, `thermal`, `enderio`, `industrialforegoing`, `refinedstorage`, `productivebees`, `occultism`, `malum`, `forbidden_arcanus`, `synota:sun_spirit_trophy` (`3 Gold`), and `synota:nether_lord_trophy` (`10 Gold`) are live and tuned against Agent 4's Magitech & Rubber→Plastic compat bridges (`05_compat_magic_tier2_3.js`, `05_compat_tech_tier2_3.js`).
- **Tier 0–3 Bountiful Decrees & Pools (`pack/kubejs/data/bountiful/`):** All pools locked strictly to **`10 unitWorth = 1 Copper`** (`1,000 = 1 Silver`, `100,000 = 1 Gold`) with `"replace": true`:
  - Tier 0–1: `frontier_guild` (`frontier_guild_objs`, `frontier_guild_rews` + `_all_rews`; `30–80 C` to `2–8 S`)
  - Tier 2: `frontier_sky_and_steel` (`synota_t2_objs`, `synota_t2_rews`; `canSpawn: false, canReveal: true`; `10–40 S` + rare `synota:skill_tome_minor`)
  - Tier 3: `frontier_scorched_depths` (`synota_t3_objs`, `synota_t3_rews`; `canSpawn: false, canReveal: true`; `40 S – 3 G` + rare `synota:skill_tome_major`)
- **Loot Balance (`06_loot_balance.js`):** Strips generic non-boss mob `epicfight:skillbook` drops and adds Terraria-scale coin loot to Lootr/dungeon chests and `killedByPlayer()` hostile/elite mobs.

---

## 2. Required Tier 0–1 Fixes in `frontier_guild_market.snbt` (Agent 2 Owned)

| Existing Market Quest | Current Price / Rule | Required Fix | Reason |
| :--- | :--- | :--- | :--- |
| `Buy: Gourmet Beef Stew (x4)` | `3 Silver`, repeatable | **`6 Silver`**, repeatable | Closes Tier 0 Shipping Bin arbitrage (`4x beef_stew` ships for `1.60 S` base → `3.75×` safe margin). |
| `Buy: Frontier Mastery Tome` | `50 Silver`, **repeatable** | Convert to **one-time per-tier Guild Mastery Scholarships** (`can_repeat: false`):<br>• T1 (`tier_1_frontier`): `40 Silver` → `1x synota:skill_tome_minor`<br>• T2 (`tier_2_sky_and_steel`): `2 Gold` → `2x synota:skill_tome_minor`<br>• T3 (`tier_3_scorched_depths`): `10 Gold` → `1x synota:skill_tome_major`<br>• T4 (`tier_4_void_mastery`): `40 Gold` → `2x synota:skill_tome_major` | Protects build identity once players earn `5–20 Gold` from Tier 2–3 bosses. |
| Tier 1 Cross-Branch (`seared_bricks`, `bronze`, `source_gem`, `arcane_essence`) | `5–6 Silver` | **Keep as-is** | Shipping Bin values are `12%–32%` of Market buy price — strictly exploit-proof. |

---

## 3. Tier 2 Frontier Guild Market Pricing Table (`tier_2_sky_and_steel`)

> **Target Band (`PROGRESSION_CONTRACT.md`):** `20 Silver – 3 Gold` · **Boss Quest Reward:** `5 Gold` · **All Item & Skill IDs 100% JAR-Verified!**
> *(Note: All trades use single-coin denominations for clean FTB Quests item tasks.)*

### A. Utility, Catch-Up & Boss Trackers (Tier 2)
| Market Entry | Stage Gate | Price | Reward Item & Qty | Repeatable | Notes |
| :--- | :--- | :--- | :--- | :---: | :--- |
| Guild Respec Scroll | *(Tier 0)* | `5 Silver` | `1x synota:guild_respec_scroll` | Yes | Always affordable for build experimentation |
| Tier II Catch-Up Charter | `tier_2_sky_and_steel` | `35 Silver` | `1x synota:guild_catchup_t2` | Yes | Late-joining friend catch-up |
| Tier II Guild Mastery Scholarship | `tier_2_sky_and_steel` | `2 Gold` | `2x synota:skill_tome_minor` | **No** | One-time per player |
| Tier II Expedition Feast (x4) | `tier_2_sky_and_steel` | `20 Silver` | `4x aetherdelight:quail_stew` | Yes | `3.3×` Shipping Bin base (`6 S` per 4) |
| Boss Tracker: Night Lich | `tier_2_sky_and_steel` | `50 Silver` | `1x bosses_of_mass_destruction:soul_star` | Yes | Optional Tier 2 side boss tracker |
| Aether Portal Starter Kit | `tier_2_sky_and_steel` | `40 Silver` | `10x minecraft:glowstone` + `1x minecraft:water_bucket` | Yes | QoL for building the Aether Portal |
| Tier II Bounty Decree *(Optional)* | `tier_2_sky_and_steel` | `25 Silver` | `bountiful:decree` w/ NBT `{"bountiful:decree_data":"{\"ids\":[\"frontier_sky_and_steel\"]}"}` | Yes | Guaranteed Tier 2 Decree (also revealable from blank decrees) |

### B. Tier 2 Combat Manuals (`epicfight:skillbook` — Verified in `from_integrator.md` §2)
| Market Entry | Stage Gate | Price | Skill NBT (`epicfight:skillbook`) | Notes |
| :--- | :--- | :--- | :--- | :--- |
| Combat Manual: Stamina Pillager | `tier_2_sky_and_steel` | `45 Silver` | `{skill:"epicfight:stamina_pillager"}` | Also drops from Tier 1 Umvuthi |
| Combat Manual: Endurance | `tier_2_sky_and_steel` | `50 Silver` | `{skill:"epicfight:endurance"}` | Also drops from Tier 1 Void Blossom |
| Combat Manual: Berserker | `tier_2_sky_and_steel` | `75 Silver` | `{skill:"epicfight:berserker"}` | High-risk melee damage passive |
| Combat Manual: Impact Guard | `tier_2_sky_and_steel` | `80 Silver` | `{skill:"epicfight:impact_guard"}` | Heavy guard upgrade for Bulwark builds |
| Combat Manual: Phantom Ascent | `tier_2_sky_and_steel` | `1 Gold` | `{skill:"epicfight:phantom_ascent"}` | Air double-jump — thematic for The Aether! |
| Combat Manual: Hypervitality | `tier_2_sky_and_steel` | `1 Gold` | `{skill:"epicfight:hypervitality"}` | Stamina-to-innate weapon skill bridge |

### C. Tier 2 Cross-Branch Materials (All ≥ 3.1× Live Shipping Bin Base)
| Market Entry | Stage Gate | Price | Reward Item & Qty | Live Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :--- | :---: | :---: |
| Tech T2: Invar Ingots (x8) | `tier_2_sky_and_steel` | `35 Silver` | `8x thermal:invar_ingot` | `10 S` | `3.5×` |
| Tech T2: Electrum Ingots (x8) | `tier_2_sky_and_steel` | `40 Silver` | `8x thermal:electrum_ingot` | `12 S` | `3.3×` |
| Tech T2: Signalum Ingots (x4) | `tier_2_sky_and_steel` | `45 Silver` | `4x thermal:signalum_ingot` | `10 S` | `4.5×` |
| Tech T2: Lumium Ingots (x4) | `tier_2_sky_and_steel` | `50 Silver` | `4x thermal:lumium_ingot` | `12 S` | `4.2×` |
| Tech T2: Machine Frame | `tier_2_sky_and_steel` | `1 Gold` | `1x thermal:machine_frame` | — | Safe |
| Magic T2: Uncommon Ink (x4) | `tier_2_sky_and_steel` | `25 Silver` | `4x irons_spellbooks:uncommon_ink` | `8 S` | `3.1×` |
| Magic T2: Rare Ink (x2) | `tier_2_sky_and_steel` | `50 Silver` | `2x irons_spellbooks:rare_ink` | `16 S` | `3.1×` |
| Magic T2: Manasteel Ingots (x8) | `tier_2_sky_and_steel` | `35 Silver` | `8x botania:manasteel_ingot` | `10 S` | `3.5×` |
| Magic T2: Mana Pearls (x4) | `tier_2_sky_and_steel` | `45 Silver` | `4x botania:mana_pearl` | `14 S` | `3.2×` |
| Magic T2: Mana Diamonds (x4) | `tier_2_sky_and_steel` | `60 Silver` | `4x botania:mana_diamond` | `18 S` | `3.3×` |
| Magic T2: Terrasteel Ingots (x2) | `tier_2_sky_and_steel` | `2 Gold` | `2x botania:terrasteel_ingot` | `50 S` | `4.0×` |
| Aether T2: Ambrosium Shards (x16) | `tier_2_sky_and_steel` | `25 Silver` | `16x aether:ambrosium_shard` | `8 S` | `3.1×` |
| Aether T2: Zanite Gemstones (x8) | `tier_2_sky_and_steel` | `40 Silver` | `8x aether:zanite_gemstone` | `12 S` | `3.3×` |
| Aether T2: Enchanted Gravitite (x4) | `tier_2_sky_and_steel` | `1 Gold` | `4x aether:enchanted_gravitite` | `30 S` | `3.3×` |

---

## 4. Tier 3 Frontier Guild Market Pricing Table (`tier_3_scorched_depths`)

> **Target Band (`PROGRESSION_CONTRACT.md`):** `1 Gold – 25 Gold` · **Boss Quest Reward:** `20 Gold` · **All Item & Skill IDs 100% JAR-Verified!**

### A. Utility, Catch-Up & Co-op Commerce (Tier 3)
| Market Entry | Stage Gate | Price | Reward Item & Qty | Repeatable | Notes |
| :--- | :--- | :--- | :--- | :---: | :--- |
| Tier III Catch-Up Charter | `tier_3_scorched_depths` | `2 Gold` | `1x synota:guild_catchup_t3` | Yes | Late-joining friend catch-up |
| Tier III Guild Mastery Scholarship | `tier_3_scorched_depths` | `10 Gold` | `1x synota:skill_tome_major` | **No** | One-time per player |
| Player Commerce Kit (Vending Machine) | `tier_3_scorched_depths` | `3 Gold` | `1x lightmanscurrency:vending_machine` | Yes | Player-to-player co-op shops |
| Tier III Bounty Decree *(Optional)* | `tier_3_scorched_depths` | `2 Gold` | `bountiful:decree` w/ NBT `{"bountiful:decree_data":"{\"ids\":[\"frontier_scorched_depths\"]}"}` | Yes | Guaranteed Tier 3 Decree (also revealable from blank decrees) |
| Boss Tracker: Netherite Monstrosity | `tier_3_scorched_depths` | `6 Gold` | `1x cataclysm:monstrous_eye` | Yes | Locates Soul Blacksmith citadel |
| Boss Tracker: Ignis | `tier_3_scorched_depths` | `6 Gold` | `1x cataclysm:flame_eye` | Yes | Locates Burning Arena |

### B. Tier 3 Combat Manuals (`epicfight:skillbook` — Verified in `from_integrator.md` §2)
| Market Entry | Stage Gate | Price | Skill NBT (`epicfight:skillbook`) | Notes |
| :--- | :--- | :--- | :--- | :--- |
| Combat Manual: Forbidden Strength | `tier_3_scorched_depths` | `3 Gold` | `{skill:"epicfight:forbidden_strength"}` | HP-for-stamina aggressive passive |
| Combat Manual: Emergency Escape | `tier_3_scorched_depths` | `3 Gold` | `{skill:"epicfight:emergency_escape"}` | Recovery dodge passive |
| Combat Manual: Demolition Leap | `tier_3_scorched_depths` | `4 Gold` | `{skill:"epicfight:demolition_leap"}` | Mobility slam skill |
| Combat Manual: Death Harvest | `tier_3_scorched_depths` | `5 Gold` | `{skill:"epicfight:death_harvest"}` | On-kill weapon charge passive |
| WoM Manual: Counter Attack | `tier_3_scorched_depths` | `5 Gold` | `{skill:"wom:counter_attack"}` | Guard counter skill |
| WoM Manual: Vengeful Parry | `tier_3_scorched_depths` | `6 Gold` | `{skill:"wom:vengeful_parry"}` | Advanced parry skill |
| WoM Manual: Shadow Step | `tier_3_scorched_depths` | `6 Gold` | `{skill:"wom:shadow_step"}` | Advanced dodge skill |
| WoM Manual: Mindset | `tier_3_scorched_depths` | `8 Gold` | `{skill:"wom:mindset"}` | High-tier WoM combat passive |

### C. Tier 3 Cross-Branch Materials (All ≥ 2.9× Live Shipping Bin Base)
| Market Entry | Stage Gate | Price | Reward Item & Qty | Live Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :--- | :---: | :---: |
| Tech T3: Enderium Ingots (x4) | `tier_3_scorched_depths` | `2 Gold` | `4x thermal:enderium_ingot` | `60 S` | `3.3×` |
| Tech T3: Cobalt Ingots (x8) | `tier_3_scorched_depths` | `1 Gold` | `8x tconstruct:cobalt_ingot` | `35 S` | `2.9×` |
| Tech T3: Dark Steel Ingots (x8) | `tier_3_scorched_depths` | `2 Gold` | `8x enderio:dark_steel_ingot` | `60 S` | `3.3×` |
| Tech T3: Vibrant Alloy (x4) | `tier_3_scorched_depths` | `2 Gold` | `4x enderio:vibrant_alloy_ingot` | `48 S` | `4.2×` |
| Tech T3: Plastic Sheets (x16) | `tier_3_scorched_depths` | `1 Gold` | `16x industrialforegoing:plastic` | `8 S` | `12.5×` |
| Tech T3: Pink Slime Ingots (x4) | `tier_3_scorched_depths` | `3 Gold` | `4x industrialforegoing:pink_slime_ingot` | `60 S` | `5.0×` |
| Tech T3: Quartz Enriched Iron (x16) | `tier_3_scorched_depths` | `1 Gold` | `16x refinedstorage:quartz_enriched_iron` | `24 S` | `4.2×` |
| Tech T3: Advanced Processors (x4) | `tier_3_scorched_depths` | `3 Gold` | `4x refinedstorage:advanced_processor` | `80 S` | `3.75×` |
| Magic T3: Epic Ink (x2) | `tier_3_scorched_depths` | `2 Gold` | `2x irons_spellbooks:epic_ink` | `60 S` | `3.3×` |
| Magic T3: Legendary Ink (x1) | `tier_3_scorched_depths` | `8 Gold` | `1x irons_spellbooks:legendary_ink` | `2 G` | `4.0×` |
| Magic T3: Iesnium Ingots (x4) | `tier_3_scorched_depths` | `3 Gold` | `4x occultism:iesnium_ingot` | `80 S` | `3.75×` |
| Magic T3: Soul Stained Steel (x8) | `tier_3_scorched_depths` | `3 Gold` | `8x malum:soul_stained_steel_ingot` | `80 S` | `3.75×` |
| Magic T3: Elementium Ingots (x4) | `tier_3_scorched_depths` | `2 Gold` | `4x botania:elementium_ingot` | `60 S` | `3.3×` |
| Magic T3: Arcane Crystals (x4) | `tier_3_scorched_depths` | `2 Gold` | `4x forbidden_arcanus:arcane_crystal` | `50 S` | `4.0×` |
| Nether T3: Netherite Ingot (x1) | `tier_3_scorched_depths` | `8 Gold` | `1x minecraft:netherite_ingot` | `2 G` | `4.0×` |

---

## 5. Repeat Boss Trophy Shipping Bin Payouts (Response to `from_quests_gating.md` §4)

| Trophy | First-Clear Quest Reward | Repeat Shipping Bin Payout | Rationale |
| :--- | :---: | :---: | :--- |
| `synota:frontier_boss_trophy` | `1 Gold` | **`40 Silver`** (`0.4 G`) | Scales smoothly with Commerce multipliers; repeat kills stay below first-clear reward |
| `synota:sun_spirit_trophy` | `5 Gold` | **`3 Gold`** (`0.6×` quest reward) | Rewards extra Aether Gold Dungeon expeditions without eclipsing the one-time 5 G quest reward |
| `synota:nether_lord_trophy` | `20 Gold` | **`10 Gold`** (`0.5×` quest reward) | Rewards repeat Monstrosity / Ignis hunts while keeping Cataclysm farming balanced |

---

## 6. In-Game Playtest Verification Notes for Main / Integrator

1. **Shipping Bin Zero-Emerald Check:** All 49 built-in `ShippingBin-forge-1.20.1-5.jar` filenames are now overridden in `pack/kubejs/data/shippingbin/trades/`; verify in JEI that zero vanilla Emerald trades, zero raw logs, and zero raw planks appear.
2. **Pufferfish's Skills 0.19.2 Warning Check:** Verify `show_warnings: true` logs zero warnings across all 4 tabs (`combat`, `mining`, `farming`, `exploration`), including `exclusive` Apex pairs and `increase_stat` Exploration XP.
3. **Bountiful Tier 2–3 Decrees Check:** Verify `frontier_sky_and_steel` & `frontier_scorched_depths` load cleanly and roll `10–40 Silver` (T2) and `40 Silver – 3 Gold` (T3) bounties without errors.
