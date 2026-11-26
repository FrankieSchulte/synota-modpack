# Canonical Stage IDs & Tier Registry

This file is the **Single Source of Truth** for all `AStages` / `KubeJS` / `FTB Quests` / `synota_core` stage identifiers. Every script and quest must use these exact lowercase `snake_case` IDs.

---

## 1. Party-Wide World & Tier Stages (`scope: team`)
Unlocked for the entire FTB Team when the tier gate is cleared (with Guild Catch-Up Tokens available in the Market for late joiners).

| Stage ID | Display Name | Unlock Requirement | Unlocks |
| :--- | :--- | :--- | :--- |
| `tier_0_homestead` | Tier 0: Primitive Homestead | Granted on first join | Starting Overworld survival, basic Shipping Bin, Frontier Guild ledger |
| `tier_1_frontier` | Tier 1: The Frontier & Forges | Guild Initiation Bounty + Copper/Bronze milestone | Iron/Tin/Silver/Lead harvesting, Market Tier 1, Tinkers' Smeltery, Apprentice Magic, Mowzie's / Overworld Tier 1 Boss hunts |
| `tier_2_sky_and_steel` | Tier 2: Sky & Steel | Defeat Tier 1 Frontier Boss | **The Aether** portal, +1 Curios slot (via quest reward), Steel/Aether/Harsh-biome ores, Market Tier 2, Thermal/Ars/Botania automation |
| `tier_3_scorched_depths` | Tier 3: Scorched Depths | Defeat **Aether Sun Spirit** | **Sealed Nether Portal** (*Incendium*), Netherite/Deep ores, Market Tier 3, Ender IO / Industrial Foregoing / Refined Storage / Occultism / Malum |
| `tier_4_void_mastery` | Tier 4: Void & Mastery | Defeat **Netherite Monstrosity** or **Ignis** (+ Tech or Magic T3 Proof) | **The End Portal** (*Nullscape*), +1 Curios slot, End/Cataclysm guardian materials, Market Tier 4, Mekanism / Gaia / Hephaestus Forge |
| `tier_5_convergence` | Tier 5: Magitech Convergence | Defeat Tier 4 Cataclysm Guardians (+ Tech or Magic T4 Mastery Proof) | Magitech Convergence recipes (requires Tech + Magic solo or co-op), Apex Boss Finale summons, Mastery Relics |

---

## 2. Personal Specialization Stages (`scope: player`)
Tracked individually per player so friends can specialize in Tech, Magic, or Both while sharing world/dimension unlocks.

### Tech Branch
| Stage ID | Display Name | Tier |
| :--- | :--- | :--- |
| `tech_t1_foundry` | Tech I: Foundry & Flux | Tier 1 |
| `tech_t2_industrial` | Tech II: Thermal Automation | Tier 2 |
| `tech_t3_logistics` | Tech III: Conduits & Digital Storage | Tier 3 |
| `tech_t4_quantum` | Tech IV: Mekanism & Autocrafting | Tier 4 |

### Magic Branch
| Stage ID | Display Name | Tier |
| :--- | :--- | :--- |
| `magic_t1_initiate` | Magic I: Apprentice Arcana | Tier 1 |
| `magic_t2_botanical` | Magic II: Source & Mana Automation | Tier 2 |
| `magic_t3_occult` | Magic III: Spirits & Soul Alchemy | Tier 3 |
| `magic_t4_archmage` | Magic IV: Gaia & Hephaestus Mastery | Tier 4 |

### Optional Hybrid Synergy Stages
| Stage ID | Display Name | Unlock Requirement |
| :--- | :--- | :--- |
| `magitech_synergy_early` | Early Magitech Synergy | Hold both `tech_t2_industrial` and `magic_t2_botanical` |
| `magitech_synergy_apex` | Apex Magitech Convergence | Hold both `tech_t4_quantum` and `magic_t4_archmage` OR craft with a teammate in `tier_5_convergence` |

---

## 3. Boss & Curios Milestone Stages (`scope: player` or `team`)
| Stage ID | Scope | Purpose |
| :--- | :--- | :--- |
| `boss_t1_frontier_slain` | `team` | Gates `tier_2_sky_and_steel` & Aether portal |
| `boss_t2_sun_spirit_slain` | `team` | Gates `tier_3_scorched_depths` & Nether portal |
| `boss_t3_nether_lord_slain` | `team` | Gates `tier_4_void_mastery` & End portal |
| `boss_t4_guardians_slain` | `team` | Gates `tier_5_convergence` |
| `boss_t5_apex_conquered` | `team` | Pack completion & Frontier Guild Hall of Fame |
| `curios_slot_t1` | `player` | Grants +1 extra Curios accessory slot (Tier 1 boss) |
| `curios_slot_t2` | `player` | Grants +1 extra Curios accessory slot (Tier 2 boss) |
| `curios_slot_t4` | `player` | Grants +1 extra Curios accessory slot (Tier 4 boss) |

---

## 4. Hard Constraints
- **Minecraft Version / Loader:** `1.20.1` / `Forge`
- **Primary Digital Tech Storage:** `Refined Storage` (no AE2)
- **Explicitly Excluded:** `Create` and all Create addons
