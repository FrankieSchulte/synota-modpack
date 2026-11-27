# Handoff from Agent 3 (Skill Tree, Economy & Loot)

> **Branch:** `feat/skills-and-economy`
> **Canonical Coin Curve (Terraria 100:1):** `100` Copper (`lightmanscurrency:coin_copper`) = `1` Silver (`lightmanscurrency:coin_iron`) · `100` Silver = `1` Gold (`lightmanscurrency:coin_gold`) · `100` Gold = `1` Platinum (`lightmanscurrency:coin_emerald`).
> **Anti-Arbitrage Law:** Every Frontier Guild Market buy price MUST be **≥ 2.5×** the item's base Shipping Bin sell value (so even maxed Farming + Mining sell multipliers can never buy-and-resell for profit). Never make raw infinite blocks or `minecraft:emerald` sellable in the Shipping Bin (blocks Villager Fletcher stick→emerald→coin loops).

---

## 1. CRITICAL Handoff for Agent 2 (`01_welcome_and_stages.js`) — 4-Tab Skill Tree Restructure

The Skill Tree (`pack/config/puffish_skills/`) has been restructured from the single `synota_frontier` category into **4 Stardew / *Society: Sunlit Valley*-style activity tabs**:
- `puffish_skills:combat` — **Combat Mastery** (41 nodes: Melee [Blade Dancer / Titan Breaker], Arcane [Astral Evoker / Sovereign Summoner], Ranged [Gale Deadeye / Nightfall Arbalest], Bulwark [Unyielding Juggernaut / Immortal Vanguard]; mutually exclusive Tier 4 Apexes per path; XP cap = `22` levels + `1` starting point = `23` XP pts out of `57` achievable pts).
- `puffish_skills:mining` — **Mining & Metallurgy** (12 nodes: Grand Excavator vs Aegis Forgemaster; XP cap = `12` levels out of `18` achievable pts).
- `puffish_skills:farming` — **Farming & Homestead** (12 nodes: Immortal Hearthkeeper vs Frontier Trade Magnate; XP cap = `12` levels out of `18` achievable pts).
- `puffish_skills:exploration` — **Exploration & Pathfinding** (12 nodes: Gale Trailblazer vs Mythic Wayfarer; XP cap = `12` levels out of `18` achievable pts).

### Required Updates in `pack/kubejs/server_scripts/01_welcome_and_stages.js` (Agent 2 Owned)

1. **`synota:guild_respec_scroll` right-click handler** — reset all 4 tabs cleanly:
   ```js
   server.runCommandSilent('puffish_skills skills reset ' + player.username + ' puffish_skills:combat')
   server.runCommandSilent('puffish_skills skills reset ' + player.username + ' puffish_skills:mining')
   server.runCommandSilent('puffish_skills skills reset ' + player.username + ' puffish_skills:farming')
   server.runCommandSilent('puffish_skills skills reset ' + player.username + ' puffish_skills:exploration')
   ```
2. **`synota:skill_tome_minor` (+1 Combat Mastery Point)** — point to `puffish_skills:combat` instead of removed `synota_frontier`:
   ```js
   server.runCommandSilent('puffish_skills points add ' + player.username + ' puffish_skills:combat 1')
   ```
3. **`synota:skill_tome_major` (Reserved Phase 3 Boss/Tier Milestone Tome)** — recommended distribution so utility tabs stay below their `18`-point achievable cap while rewarding major progression milestones:
   ```js
   server.runCommandSilent('puffish_skills points add ' + player.username + ' puffish_skills:combat 2')
   server.runCommandSilent('puffish_skills points add ' + player.username + ' puffish_skills:mining 1')
   server.runCommandSilent('puffish_skills points add ' + player.username + ' puffish_skills:farming 1')
   server.runCommandSilent('puffish_skills points add ' + player.username + ' puffish_skills:exploration 1')
   ```
   *(Point math check across Tiers 0–5: ~6 Minor Tomes + ~3 Major Tomes yields ~35/57 Combat pts and ~15/18 Mining/Farming/Exploration pts — deep specialization without ever buying out a full tab.)*

---

## 2. Required Tier 0–1 Fixes in `frontier_guild_market.snbt` (Agent 2 Owned)

| Existing Market Quest | Current Price / Rule | Recommended Fix | Reason |
| :--- | :--- | :--- | :--- |
| `Buy: Gourmet Beef Stew (x4)` | `3 Silver`, repeatable | **`6 Silver`**, repeatable | Previously caused a Tier 0 infinite money loop with Shipping Bin (`4x beef_stew` sold for `4 S`). Agent 3 already lowered `beef_stew` Shipping Bin to `1x -> 40 C` (`1.60 S` per 4); raising Market to `6 S` sets a safe `3.75×` margin. |
| `Buy: Frontier Mastery Tome` | `50 Silver`, **repeatable** | Convert to **one-time per-tier Guild Mastery Scholarships** (`can_repeat: false`):<br>• T1 (`tier_1_frontier`): `40 Silver` → `1x synota:skill_tome_minor`<br>• T2 (`tier_2_sky_and_steel`): `2 Gold` → `2x synota:skill_tome_minor`<br>• T3 (`tier_3_scorched_depths`): `10 Gold` → `1x synota:skill_tome_major`<br>• T4 (`tier_4_void_mastery`): `40 Gold` → `2x synota:skill_tome_major` | In Tier 2–3 (where bosses pay `5–20 Gold` = `500–2,000 Silver`), an infinitely repeatable `50 Silver` Mastery Tome lets players buy out every skill node and erase build identity. |
| Tier 1 Cross-Branch (`seared_bricks`, `bronze`, `source_gem`, `arcane_essence`) | `5–6 Silver` | **Keep as-is** | Agent 3 rebalanced their Shipping Bin payouts to `12%–32%` of Market buy price — now strictly exploit-proof even at max Farming/Mining multipliers. |

---

## 3. Tier 2 Frontier Guild Market Pricing Table (`tier_2_sky_and_steel`)

> **Target Band (`PROGRESSION_CONTRACT.md`):** `20 Silver – 3 Gold` · **Boss Quest Reward:** `5 Gold` · **Single-denomination coin counts** for clean FTB Quests item tasks.
> Items marked `[Verify w/ Agent 4]` belong to Phase 3 mods not yet merged into `pack/mods/`.

### A. Utility, Catch-Up & Boss Trackers (Tier 2)
| Market Entry | Stage Gate | Price | Reward Item & Qty | Repeatable | Notes |
| :--- | :--- | :--- | :--- | :---: | :--- |
| Guild Respec Scroll | *(Tier 0)* | `5 Silver` | `1x synota:guild_respec_scroll` | Yes | Always affordable for build experimentation |
| Tier II Catch-Up Charter | `tier_2_sky_and_steel` | `35 Silver` | `1x synota:guild_catchup_t2` | Yes | Late-joining friend catch-up |
| Tier II Guild Mastery Scholarship | `tier_2_sky_and_steel` | `2 Gold` | `2x synota:skill_tome_minor` | **No** | One-time per player |
| Tier II Expedition Feast (x4) | `tier_2_sky_and_steel` | `15 Silver` | `4x farmersdelight:pasta_with_meatballs` | Yes | `5.0×` Shipping Bin base (`3 S` per 4) |
| Boss Tracker: Night Lich | `tier_2_sky_and_steel` | `50 Silver` | `1x bosses_of_mass_destruction:soul_star` | Yes | Optional Tier 2 side boss tracker |
| Aether Portal Starter Kit | `tier_2_sky_and_steel` | `40 Silver` | `10x minecraft:glowstone` + `1x minecraft:water_bucket` | Yes | QoL for building the Aether Portal |

### B. Tier 2 Combat Manuals (`epicfight:skillbook`)
| Market Entry | Stage Gate | Price | Skill NBT (`epicfight:skillbook`) | Notes |
| :--- | :--- | :--- | :--- | :--- |
| Combat Manual: Stamina Pillager | `tier_2_sky_and_steel` | `45 Silver` | `{skill:"epicfight:stamina_pillager"}` | Also drops from Tier 1 Umvuthi |
| Combat Manual: Endurance | `tier_2_sky_and_steel` | `50 Silver` | `{skill:"epicfight:endurance"}` | Also drops from Tier 1 Void Blossom |
| Combat Manual: Berserker | `tier_2_sky_and_steel` | `75 Silver` | `{skill:"epicfight:berserker"}` | High-risk melee damage passive |
| Combat Manual: Impact Guard | `tier_2_sky_and_steel` | `80 Silver` | `{skill:"epicfight:impact_guard"}` *(verify ID)* | Heavy guard upgrade for Bulwark builds |
| Combat Manual: Phantom Ascent | `tier_2_sky_and_steel` | `1 Gold` | `{skill:"epicfight:phantom_ascent"}` | Air double-jump — thematic for The Aether! |
| Combat Manual: Hypervitality | `tier_2_sky_and_steel` | `1 Gold` | `{skill:"epicfight:hypervitality"}` *(verify ID)* | Stamina-to-innate weapon skill bridge |

### C. Tier 2 Cross-Branch Materials (Specialist Convenience Bridge)
| Market Entry | Stage Gate | Price | Reward Item & Qty | Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :--- | :---: | :---: |
| Tech T2: Invar Ingots (x8) | `tier_2_sky_and_steel` | `35 Silver` | `8x thermal:invar_ingot` | `10 S` | `3.5×` |
| Tech T2: Electrum Ingots (x8) | `tier_2_sky_and_steel` | `40 Silver` | `8x thermal:electrum_ingot` | `12 S` | `3.3×` |
| Tech T2: Signalum Ingots (x4) | `tier_2_sky_and_steel` | `55 Silver` | `4x thermal:signalum_ingot` | `18 S` | `3.1×` |
| Tech T2: Lumium Ingots (x4) | `tier_2_sky_and_steel` | `55 Silver` | `4x thermal:lumium_ingot` | `18 S` | `3.1×` |
| Tech T2: Machine Frame | `tier_2_sky_and_steel` | `1 Gold` | `1x thermal:machine_frame` `[Verify w/ Agent 4]` | — | Safe |
| Magic T2: Uncommon Ink (x4) | `tier_2_sky_and_steel` | `25 Silver` | `4x irons_spellbooks:uncommon_ink` | `8 S` | `3.1×` |
| Magic T2: Rare Ink (x2) | `tier_2_sky_and_steel` | `50 Silver` | `2x irons_spellbooks:rare_ink` | `16 S` | `3.1×` |
| Magic T2: Manasteel Ingots (x8) | `tier_2_sky_and_steel` | `35 Silver` | `8x botania:manasteel_ingot` `[Verify w/ Agent 4]` | `10 S` *(planned)* | `3.5×` |
| Magic T2: Mana Diamonds (x4) | `tier_2_sky_and_steel` | `60 Silver` | `4x botania:mana_diamond` `[Verify w/ Agent 4]` | `18 S` *(planned)* | `3.3×` |
| Magic T2: Terrasteel Ingots (x2) | `tier_2_sky_and_steel` | `2 Gold` | `2x botania:terrasteel_ingot` `[Verify w/ Agent 4]` | `50 S` *(planned)* | `4.0×` |
| Aether T2: Ambrosium Shards (x16) | `tier_2_sky_and_steel` | `25 Silver` | `16x aether:ambrosium_shard` `[Verify w/ Agent 4]` | `8 S` *(planned)* | `3.1×` |
| Aether T2: Zanite Gemstones (x8) | `tier_2_sky_and_steel` | `40 Silver` | `8x aether:zanite_gemstone` `[Verify w/ Agent 4]` | `12 S` *(planned)* | `3.3×` |
| Aether T2: Enchanted Gravitite (x4) | `tier_2_sky_and_steel` | `1 Gold` | `4x aether:enchanted_gravitite` `[Verify w/ Agent 4]` | `30 S` *(planned)* | `3.3×` |

---

## 4. Tier 3 Frontier Guild Market Pricing Table (`tier_3_scorched_depths`)

> **Target Band (`PROGRESSION_CONTRACT.md`):** `1 Gold – 25 Gold` · **Boss Quest Reward:** `20 Gold` · All trades strictly priced in `lightmanscurrency:coin_gold` (`1 G = 100 S`).

### A. Utility, Catch-Up & Co-op Commerce (Tier 3)
| Market Entry | Stage Gate | Price | Reward Item & Qty | Repeatable | Notes |
| :--- | :--- | :--- | :--- | :---: | :--- |
| Tier III Catch-Up Charter | `tier_3_scorched_depths` | `2 Gold` | `1x synota:guild_catchup_t3` | Yes | Late-joining friend catch-up |
| Tier III Guild Mastery Scholarship | `tier_3_scorched_depths` | `10 Gold` | `1x synota:skill_tome_major` | **No** | One-time per player |
| Player Commerce Kit (Vending Machine) | `tier_3_scorched_depths` | `3 Gold` | `1x lightmanscurrency:vending_machine` | Yes | Player-to-player co-op shops |
| Boss Tracker: Netherite Monstrosity | `tier_3_scorched_depths` | `6 Gold` | `1x cataclysm:monstrous_eye` `[Verify w/ Agent 4]` | Yes | Locates Soul Blacksmith citadel |
| Boss Tracker: Ignis | `tier_3_scorched_depths` | `6 Gold` | `1x cataclysm:flame_eye` `[Verify w/ Agent 4]` | Yes | Locates Burning Arena |

### B. Tier 3 Combat Manuals (`epicfight:skillbook` — Epic Fight & Weapons of Miracles)
| Market Entry | Stage Gate | Price | Skill NBT (`epicfight:skillbook`) | Notes |
| :--- | :--- | :--- | :--- | :--- |
| Combat Manual: Forbidden Strength | `tier_3_scorched_depths` | `3 Gold` | `{skill:"epicfight:forbidden_strength"}` | HP-for-stamina aggressive passive |
| Combat Manual: Emergency Escape | `tier_3_scorched_depths` | `3 Gold` | `{skill:"epicfight:emergency_escape"}` *(verify ID)* | Recovery dodge passive |
| Combat Manual: Demolition Leap | `tier_3_scorched_depths` | `4 Gold` | `{skill:"epicfight:demolition_leap"}` | Mobility slam skill |
| Combat Manual: Death Harvest | `tier_3_scorched_depths` | `5 Gold` | `{skill:"epicfight:death_harvest"}` *(verify ID)* | On-kill weapon charge passive |
| WoM Manual: Counter Attack | `tier_3_scorched_depths` | `5 Gold` | `{skill:"wom:counter_attack"}` *(verify WoM IDs in JAR)* | Guard counter skill |
| WoM Manual: Vengeful Parry | `tier_3_scorched_depths` | `6 Gold` | `{skill:"wom:vengeful_parry"}` *(verify WoM IDs in JAR)* | Advanced parry skill |
| WoM Manual: Shadow Step | `tier_3_scorched_depths` | `6 Gold` | `{skill:"wom:shadow_step"}` *(verify WoM IDs in JAR)* | Advanced dodge skill |
| WoM Manual: Mindset | `tier_3_scorched_depths` | `8 Gold` | `{skill:"wom:mindset"}` *(verify WoM IDs in JAR)* | High-tier WoM combat passive |

### C. Tier 3 Cross-Branch Materials (All ≥ 3× Shipping Bin Base)
| Market Entry | Stage Gate | Price | Reward Item & Qty | Bin Base (same qty) | Buy/Sell Ratio |
| :--- | :--- | :--- | :--- | :---: | :---: |
| Tech T3: Enderium Ingots (x4) | `tier_3_scorched_depths` | `2 Gold` | `4x thermal:enderium_ingot` | `60 S` | `3.3×` |
| Tech T3: Cobalt Ingots (x8) | `tier_3_scorched_depths` | `1 Gold` | `8x tconstruct:cobalt_ingot` | `35 S` | `2.9×` |
| Tech T3: Dark Steel Ingots (x8) | `tier_3_scorched_depths` | `2 Gold` | `8x enderio:dark_steel_ingot` `[Verify w/ Agent 4]` | `60 S` *(planned)* | `3.3×` |
| Tech T3: Vibrant Alloy (x4) | `tier_3_scorched_depths` | `3 Gold` | `4x enderio:vibrant_alloy_ingot` `[Verify w/ Agent 4]` | `80 S` *(planned)* | `3.8×` |
| Tech T3: Plastic Sheets (x8) | `tier_3_scorched_depths` | `2 Gold` | `8x industrialforegoing:plastic` `[Verify w/ Agent 4]` | `50 S` *(planned)* | `4.0×` |
| Tech T3: Pink Slime Ingots (x4) | `tier_3_scorched_depths` | `4 Gold` | `4x industrialforegoing:pink_slime_ingot` `[Verify w/ Agent 4]` | `1.2 G` *(planned)* | `3.3×` |
| Tech T3: Quartz Enriched Iron (x16) | `tier_3_scorched_depths` | `2 Gold` | `16x refinedstorage:quartz_enriched_iron` `[Verify w/ Agent 4]` | `50 S` *(planned)* | `4.0×` |
| Tech T3: Advanced Processors (x4) | `tier_3_scorched_depths` | `4 Gold` | `4x refinedstorage:advanced_processor` `[Verify w/ Agent 4]` | `1.2 G` *(planned)* | `3.3×` |
| Magic T3: Epic Ink (x2) | `tier_3_scorched_depths` | `2 Gold` | `2x irons_spellbooks:epic_ink` | `60 S` | `3.3×` |
| Magic T3: Legendary Ink (x1) | `tier_3_scorched_depths` | `8 Gold` | `1x irons_spellbooks:legendary_ink` | `2 G` | `4.0×` |
| Magic T3: Iesnium Ingots (x4) | `tier_3_scorched_depths` | `4 Gold` | `4x occultism:iesnium_ingot` `[Verify w/ Agent 4]` | `1.2 G` *(planned)* | `3.3×` |
| Magic T3: Soul Stained Steel (x8) | `tier_3_scorched_depths` | `3 Gold` | `8x malum:soul_stained_steel_ingot` `[Verify w/ Agent 4]` | `90 S` *(planned)* | `3.3×` |
| Magic T3: Elementium Ingots (x4) | `tier_3_scorched_depths` | `3 Gold` | `4x botania:elementium_ingot` `[Verify w/ Agent 4]` | `90 S` *(planned)* | `3.3×` |
| Magic T3: Arcane Crystals (x4) | `tier_3_scorched_depths` | `3 Gold` | `4x forbidden_arcanus:arcane_crystal` `[Verify w/ Agent 4]` | `80 S` *(planned)* | `3.8×` |
| Nether T3: Netherite Ingot (x1) | `tier_3_scorched_depths` | `8 Gold` | `1x minecraft:netherite_ingot` | `2 G` | `4.0×` |

---

## 5. Phase 3 Shipping Bin & Bountiful Blueprint (Pending `from_mod_integration.md`)

Shipping Bin trades for **already-installed** Tier 2–3 mods (`thermal_foundation`, `tconstruct`, `irons_spellbooks`, vanilla Nether) are **already live** in `pack/kubejs/data/shippingbin/trades/tier2_*.json` and `tier3_*.json`.

Once Agent 4 merges Phase 3 mods and publishes verified item IDs in `docs/handoffs/from_mod_integration.md`, Agent 3 will activate these pre-balanced files:

### A. Planned Shipping Bin Additions (`tier2_*.json`, `tier3_*.json`)
*(All output counts kept in `2..40` so `floor(count * multiplier)` scales smoothly and never exceeds stack size 64.)*
- **Tier 2 (`5–25 Silver` / batch):**
  - `aether:ambrosium_shard` (`16x -> 8 S`), `aether:zanite_gemstone` (`8x -> 12 S`), `aether:enchanted_gravitite` (`2x -> 15 S`), `synota:sun_spirit_trophy` (`1x -> 2 Gold` — repeat boss sale).
  - `botania:manasteel_ingot` (`8x -> 10 S`), `botania:mana_pearl` (`4x -> 14 S`), `botania:mana_diamond` (`4x -> 18 S`), `botania:terrasteel_ingot` (`1x -> 25 S`).
- **Tier 3 (`25 Silver – 2 Gold` / batch):**
  - `enderio:dark_steel_ingot` (`4x -> 30 S`), `enderio:vibrant_alloy_ingot` (`2x -> 40 S`).
  - `industrialforegoing:plastic` (`8x -> 25 S`), `industrialforegoing:pink_slime_ingot` (`1x -> 30 S`).
  - `refinedstorage:quartz_enriched_iron` (`16x -> 25 S`), `refinedstorage:advanced_processor` (`1x -> 30 S`).
  - `occultism:iesnium_ingot` (`1x -> 30 S`), `malum:soul_stained_steel_ingot` (`2x -> 22 S`), `botania:elementium_ingot` (`2x -> 40 S`), `forbidden_arcanus:arcane_crystal` (`2x -> 40 S`), `synota:nether_lord_trophy` (`1x -> 8 Gold` — repeat boss sale).

### B. Planned Tier 2–3 Bountiful Decrees (`10 unitWorth = 1 Copper`, `1,000 = 1 Silver`, `100,000 = 1 Gold`)
- **Tier 2 Decree (`frontier_sky_and_steel`):** Payout band `10–40 Silver` (`coin_iron` @ `1000` worth, `10..40`; rare `synota:skill_tome_minor` @ `35000` worth). Objectives: Thermal alloys, Botania mana goods, Aether gems, Iron's uncommon/rare inks, Aether/harsh-biome mob hunts.
- **Tier 3 Decree (`frontier_scorched_depths`):** Payout band `50 Silver – 3 Gold` (`coin_iron` @ `1000` worth `30..64` + `coin_gold` @ `100000` worth `1..3`; rare `synota:skill_tome_major` @ `180000` worth). Objectives: Ender IO/IF/RS components, Occultism/Malum/F&A reagents, Cobalt/Netherite/Blaze/Wither Skeleton hunts.

---

## 6. Quick Verification Requests for Main / Integrator (`audit_jars.py`)

Before cutting the Phase 3 playtest build, please verify these 3 JAR details during integration:
1. **`ShippingBin-forge-1.20.1-5.jar`:** List `data/shippingbin/trades/*.json` inside the JAR to confirm our 15 vanilla override filenames cover 100% of default trades (and zero unoverridden emerald/log/stone trades remain).
2. **`WeaponsOfMiracles` & `EpicFight` JARs:** Confirm exact skill IDs for `epicfight:impact_guard`, `epicfight:hypervitality`, `epicfight:emergency_escape`, `epicfight:death_harvest`, and `wom:*` manuals listed in Sections 3–4 before Agent 2 writes them into `frontier_guild_market.snbt`.
3. **Pufferfish's Skills 0.19.2 in-game check:** Launch once and verify `show_warnings: true` logs zero warnings across all 4 new categories (`combat`, `mining`, `farming`, `exploration`), especially `exclusive` Apex connections and `increase_stat` Exploration XP.
