# Tier 0–5 Master Progression & Mod Contract

> **Status:** Locked Baseline Contract for Parallel Development
> **Canonical Stage IDs:** Always verify against [`docs/stages_and_tiers.md`](stages_and_tiers.md) (enforced automatically by `scripts/validate_pack.py`).
> **Hard Pack Constraints:** Minecraft `1.20.1` · Forge `47.4.x` · Digital Tech Storage = **Refined Storage** (no AE2) · **Zero `Create`** (no Create, Flywheel, or Create addons).

This contract defines **what happens in every tier**, **which mods live where**, **what prevents progression skips**, and **what custom IDs and commands are reserved** so multiple agents can build in parallel without inventing conflicting items, stages, or balance curves.

---

## 1. Core Progression Rules (Apply Across All Tiers)

1. **Hybrid Gating Philosophy (`AStages` + `FTB Teams` + `FTB Quests`):**
   - **Party-wide (`scope: team`):** Tier stages (`tier_0`–`tier_5`) and Boss kills (`boss_t1`–`boss_t5`) unlock for the entire FTB Team, with offline catch-up synced automatically on login.
   - **Personal (`scope: player`):** Tech branch (`tech_t1`–`tech_t4`), Magic branch (`magic_t1`–`magic_t4`), Hybrid synergies, Curios slot bonuses (`curios_slot_t1`, `t2`, `t4`), Skill Tree points, and Epic Fight combat skills.
2. **Disguised Ores Drop Cobblestone/Deepslate (Intentional):**
   - Use `AStages.addRestrictionForOre(...).matchAllBlockStates().affectPlayerActions()` so locked ores disguise as stone/deepslate and drop cobblestone/cobbled deepslate if mined early rather than hard-blocking block breaking.
3. **Soft-Loot Gear Gating:**
   - Use `allowPickup()`, `allowInventoryStorage()`, `allowContainerStorage()`, `showInRecipeViewer()`, `showName()`, `showTooltip()` on locked tools/armor/stations so players can bring dungeon loot home and stash it until unlocked.
4. **No Duplicate Boss Rewards:**
   - Boss death hooks (`EntityEvents.death`) **only** broadcast the kill, play the `synota_core` Boss Triumph banner, and drop the Boss Trophy + coins + signature loot.
   - Actual tier unlock, Mastery Tomes, Gold/Platinum payout, and **idempotent Curios slot grant** happen **once** via Questbook turn-in *or* right-clicking the Boss Trophy (guarded by persistent player tags like `synota_curios_t1_granted`).
5. **Dual-Lane Parity + Optional Hybrid Synergy:**
   - Every tier from Tier 1 through Tier 4 must be clearable via **Pure Tech**, **Pure Magic**, or **Both**.
   - **Tier 5 (Magitech Convergence)** is the one tier that intentionally requires **both** Tech Mastery and Magic Mastery—achievable solo or by teammates pooling crafts.

---

## 2. Tier-by-Tier Specification

### Tier 0: Primitive Homestead (`tier_0_homestead`) — *Implemented*
- **Access:** Granted on first join.
- **World & Resources:** Safe Overworld biomes; wood, flint, stone, coal, copper, Farmer's Delight cooking.
- **Core Goals:** Craft flint/copper tools, cook diverse meals (Spice of Life: Apple Pie), place Shipping Bin, earn first coins, craft/claim **Guild Initiation Seal** (`synota:guild_initiation_seal`).
- **Clear Reward:** Unlocks `tier_1_frontier` for the party.

---

### Tier 1: The Frontier & Forges (`tier_1_frontier`) — *Implemented*
- **World & Resources:** Core Overworld biomes & caves; Iron, Tin, Silver, Lead ores revealed; Waystones usable.
- **Tech Lane (`tech_t1_foundry`):** Tinkers' Construct Smeltery, Thermal Foundation metallurgy, Sophisticated Backpacks/Storage → craft `synota:tech_proof_t1`.
- **Magic Lane (`magic_t1_initiate`):** Iron's Spells (Copper/Iron Spell Books, Scroll Forge, Inscription Table, Arcane Anvil) & Ars Nouveau (Novice Spellbook, Source/Imbuement) → craft `synota:magic_proof_t1`.
- **Boss Gate (`boss_t1_frontier_slain`):** Defeat any Tier 1 Frontier Guardian (*Mowzie's* Ferrous Wroughtnaut, Frostmaw, Umvuthi, or *BoMD* Void Blossom) → drops `synota:frontier_boss_trophy`.
- **Clear Reward:** Unlocks `tier_2_sky_and_steel` (party), **The Aether** portal, Market Tier 2, and `+1 Curios Charm Slot` (`curios_slot_t1`, personal/idempotent).

---

### Tier 2: Sky & Steel (`tier_2_sky_and_steel`) — *Phase 3 Target*
- **World & Dimensions Unlocked:**
  - **The Aether** (`aether:the_aether`) — portal gated behind `tier_2_sky_and_steel`!
  - Harsh Overworld biomes (frozen peaks, volcanic zones, deep caves).
  - Newly revealed ores: Diamond, Emerald, Nickel, Aether Zanite / Gravitite / Ambrosium (gated inside Aether or by `tier_2_sky_and_steel`).
- **Tech Lane (`tech_t2_industrial`):**
  - **Mods:** *Thermal Expansion*, *Thermal Dynamics*, *Thermal Cultivation*, *Mob Grinding Utils*, *Pipez* (basic/improved tiers).
  - **Core Goals:** RF power generation, Thermal ore doubling (Pulverizer + Redstone Furnace / Induction Smelter), Invar/Steel/Electrum alloys, automated mob drop farm.
  - **Branch Proof:** Craft `synota:tech_proof_t2` (*Industrial Alloy Seal*) using Induction Smelter + Signalum/Invar/RF components.
- **Magic Lane (`magic_t2_botanical`):**
  - **Mods:** *Ars Nouveau* (Apprentice Spellbook, Starbuncles, Drygmy farms, Storage Lectern), *Botania* (Mana Pool, Terrasteel pre-Elven, Functional Flora, Baubles), *Iron's Spells* (Gold/Diamond Spell Books).
  - **Core Goals:** Automated Source or Mana generation, Botania Runic Altar, Ars Nouveau creature automation or storage lectern.
  - **Branch Proof:** Craft `synota:magic_proof_t2` (*Verdant Mana Seal*) using Runic Altar / Terrasteel / Apprentice Ars components.
- **Optional Early Hybrid Synergy (`magitech_synergy_early`):**
  - Automatically unlocked when a player holds **both** `tech_t2_industrial` and `magic_t2_botanical`.
  - Unlocks QoL/efficiency cross-branch recipes (e.g., Source-to-RF / RF-to-Mana conversion bridge, hybrid alloy recipes, bonus Frontier Market discount/items).
- **Gear & Anti-Skip Gates (Locked until `tier_2_sky_and_steel` or branch stage):**
  - Diamond tools/armor (already gated), Thermal machine frames & machines, Botania Terrasteel / Runic Altar, Ars Apprentice Spellbook, Aether portal entry.
  - **Anti-Skip:** Nether Portal remains strictly sealed (`tier_3_scorched_depths`); *Ender IO*, *Industrial Foregoing*, *Refined Storage*, *Occultism*, *Malum*, and *Forbidden & Arcanus* core stations remain locked until `tier_3_scorched_depths`.
- **Boss Gate (`boss_t2_sun_spirit_slain`):**
  - Defeat the **Aether Sun Spirit** (Gold Dungeon) → drops `synota:sun_spirit_trophy` (+ Silver/Gold coins + Tier 2 Epic Fight Skill Book).
  - *(Optional co-op alt/side bosses in Tier 2: Aether Slider, Valkyrie Queen, BoMD Night Lich — drop extra Relics, Mastery Tomes, and coins.)*
- **Clear Reward:** Unlocks `tier_3_scorched_depths` (party), **Sealed Nether Portal** (*Incendium*), Market Tier 3, and `+1 Curios Charm Slot` (`curios_slot_t2`, personal/idempotent).

---

### Tier 3: Scorched Depths (`tier_3_scorched_depths`) — *Phase 3 Target*
- **World & Dimensions Unlocked:**
  - **The Nether** (`minecraft:the_nether`, overhauled by *Incendium*) — unsealed!
  - Newly revealed resources: Ancient Debris / Netherite, Cobalt (Tinkers), Quartz/Blaze/Soul logistics, Nether Cataclysm Citadels.
- **Tech Lane (`tech_t3_logistics`):**
  - **Mods:** *Ender IO* (Conduits, Alloy Smelter, Powered Spawner), *Industrial Foregoing* (Plastic, Dissolution Chamber, Laser Drill/Mob Crusher), *Refined Storage* (+ *Refined Storage Addons* / *ExtraStorage*), *LaserIO*, *Hostile Neural Networks* and/or *Productive Bees*.
  - **Core Goals:** Digital storage grid (Refined Storage Controller + Disk Drive), high-throughput conduits, automated resource production (HNN/Bees/Laser), Enderium/Dark Steel fabrication.
  - **Branch Proof:** Craft `synota:tech_proof_t3` (*Logistics Core Seal*) combining Refined Storage processor + Ender IO Dark Steel/Vibrant Alloy + Industrial Foregoing Pink Slime/Plastic.
- **Magic Lane (`magic_t3_occult`):**
  - **Mods:** *Occultism* (Dimensional Storage Actuator, Foliot/Djinni crushers & miners), *Malum* (Spirit Altar, Soul Stained Steel, Spirit Alchemy), *Forbidden & Arcanus* (Arcane Crystal, Mundabitur, pre-max Hephaestus setup), *Botania* Elven Gateway (Alfheim).
  - **Core Goals:** Magical dimensional storage (Occultism), Spirit infusion (Malum) or Elven trade (Botania), Soul/Iesnium metallurgy.
  - **Branch Proof:** Craft `synota:magic_proof_t3` (*Spirit Conduit Seal*) combining Occultism Iesnium + Malum Soul Stained Steel / Botania Elementium.
- **Accessories Expansion:** *Enigmatic Legacy* (curated; Ring of the Seven Curses opt-in only; overpowered creative/cheese rings disabled or gated to Tier 4–5).
- **Gear & Anti-Skip Gates (Locked until `tier_3_scorched_depths`):**
  - Netherite tools/armor (already gated), Refined Storage Controller/Grid, Ender IO Alloy Smelter/Powered Spawner, Industrial Foregoing Machine Frames, Occultism Storage Actuator/Dimensional Mineshaft, Malum Spirit Altar, Forbidden & Arcanus Arcane Crystal gear.
  - **Anti-Skip:** End Portal remains strictly sealed (`tier_4_void_mastery`); *Mekanism* core machines & *Hephaestus Forge* endgame rituals stay locked until `tier_4_void_mastery`.
- **Boss Gate (`boss_t3_nether_lord_slain`):**
  - Defeat *L_Ender's Cataclysm* **Netherite Monstrosity** OR **Ignis** (Ignis can also be an elevated challenge for bonus loot) → drops `synota:nether_lord_trophy`.
  - *(Note: Requiring either Monstrosity or Ignis—or both for a bonus mastery reward—keeps pacing tight for 4–6 friends.)*
- **Clear Reward:** Unlocks `tier_4_void_mastery` (party), **The End Portal** (*Nullscape*), and Market Tier 4.

---

### Tier 4: Void & Mastery (`tier_4_void_mastery`) — *Phase 4 Target*
- **World & Dimensions Unlocked:**
  - **The End** (`minecraft:the_end`, overhauled by *Nullscape*) + *Cataclysm* Guardian Citadels (Harbinger, Leviathan, Ancient Remnant, Maledictus, Ender Guardian).
- **Tech Lane (`tech_t4_quantum`):**
  - **Mods:** *Mekanism* (+ *Mekanism Generators*, *Mekanism Tools*), full *Refined Storage* autocrafting + high-capacity disks.
  - **Core Goals:** Mekanism 3x–5x ore processing, Fission/Fusion reactor, Polonium/Antimatter prep, MekaSuit / Atomic Disassembler, automated pattern crafting.
  - **Branch Proof:** Craft `synota:tech_proof_t4` (*Quantum Singularity Seal*).
- **Magic Lane (`magic_t4_archmage`):**
  - **Mods:** *Botania* Gaia Guardian I & II, Legendary *Iron's Spells* (Netherite/Dragonskin Spell Books, Eldritch spells), maxed *Forbidden & Arcanus* Hephaestus Forge, *Occultism* Marid tier.
  - **Core Goals:** Defeat Gaia Guardian II, forge top-tier Hephaestus artifacts, master Archmage spellcraft.
  - **Branch Proof:** Craft `synota:magic_proof_t4` (*Archmage Astral Seal*).
- **Boss Gate (`boss_t4_guardians_slain`):**
  - Defeat **at least 2** Tier 4 *Cataclysm* Guardians (Ender Guardian, Harbinger, Leviathan, Ancient Remnant, or Maledictus) + hold either `tech_t4_quantum` or `magic_t4_archmage` → drops `synota:void_guardian_trophy`.
- **Clear Reward:** Unlocks `tier_5_convergence` (party) and `+1 Curios Charm Slot` (`curios_slot_t4`, personal/idempotent).

---

### Tier 5: Magitech Convergence (`tier_5_convergence`) — *Phase 4 Target*
- **Convergence Requirement (`magitech_synergy_apex`):**
  - Combine `synota:tech_proof_t4` (Mekanism Antimatter / Quantum components) + `synota:magic_proof_t4` (Gaia Spirit / Hephaestus / Eldritch Arcane components) in a multi-step ritual/craft to forge **`synota:convergence_catalyst`** (already registered!).
  - Can be completed **solo** (dual-mastery player) or **co-op** (Tech specialist + Magic specialist pooling their proofs).
- **Apex Finale (`boss_t5_apex_conquered`):**
  - Use `synota:convergence_catalyst` to summon/conquer the Apex Cataclysm Finale (or multi-boss Gauntlet) → unlocks Frontier Guild Hall of Fame Trophy & Creative-tier Mastery Relics.

---

## 3. Terraria 100:1 Coin Economy Curve

Canonical Lightman's Currency item IDs (`pack/config/lightmanscurrency/MasterCoinList.json`):
- **Copper Coin:** `lightmanscurrency:coin_copper` (1 C)
- **Silver Coin:** `lightmanscurrency:coin_iron` (100 C = 1 S)
- **Gold Coin:** `lightmanscurrency:coin_gold` (100 S = 10,000 C = 1 G)
- **Platinum Coin:** `lightmanscurrency:coin_emerald` (100 G = 1,000,000 C = 1 P)

| Tier | Typical Shipping Bin Payout (per batch) | Typical Bounty Payout | Market Item Price Band | Boss Quest Reward |
| :--- | :--- | :--- | :--- | :--- |
| **Tier 0** | 15–50 Copper | 30–80 Copper | 25 C – 2 S | 1 Silver |
| **Tier 1** | 1–5 Silver | 2–8 Silver | 2 S – 35 S | 1 Gold |
| **Tier 2** | 5–25 Silver | 10–40 Silver | 20 S – 3 G | 5 Gold |
| **Tier 3** | 25 Silver – 2 Gold | 50 S – 3 G | 1 G – 25 G | 20 Gold |
| **Tier 4** | 2–15 Gold | 5–25 Gold | 10 G – 1 P | 1 Platinum |
| **Tier 5** | 15–50 Gold | 25–75 Gold | 1 P – 10 P | 5 Platinum + Relics |

*Rule:* Raw infinite blocks (cobblestone, dirt, sand, raw logs) must **never** be sellable in the Shipping Bin. Profit scales with culinary complexity, processed metals/alloys, magical reagents, and boss drops.

---

## 4. Reserved `synota:` Custom Item Registry

Agents adding new items to `pack/kubejs/startup_scripts/00_synota_items.js` must use these exact IDs (and add soulbound keys/charters to `companion-mod/.../data/synota/tags/items/soulbound.json` via handoff):

### Existing (Phase 1 — Live)
- `synota:guild_charter` *(soulbound)*
- `synota:guild_initiation_seal` *(soulbound)*
- `synota:guild_respec_scroll`
- `synota:skill_tome_minor`
- `synota:guild_catchup_t1`
- `synota:tech_proof_t1`
- `synota:magic_proof_t1`
- `synota:frontier_boss_trophy` *(soulbound)*
- `synota:convergence_catalyst` *(soulbound)*

### Reserved for Phase 3 (Tiers 2 & 3)
- `synota:guild_catchup_t2` / `synota:guild_catchup_t3`
- `synota:tech_proof_t2` / `synota:magic_proof_t2`
- `synota:tech_proof_t3` / `synota:magic_proof_t3`
- `synota:sun_spirit_trophy` *(Tier 2 boss drop, soulbound)*
- `synota:nether_lord_trophy` *(Tier 3 boss drop, soulbound)*
- `synota:skill_tome_major` *(+2 Skill Points, Tier 3+ milestones)*

### Reserved for Phase 4 (Tiers 4 & 5)
- `synota:guild_catchup_t4`
- `synota:tech_proof_t4` / `synota:magic_proof_t4`
- `synota:void_guardian_trophy` *(Tier 4 boss drop, soulbound)*
- `synota:apex_guild_trophy` *(Tier 5 completion relic, soulbound)*

---

## 5. `synota_core` Integration Bridge Contract

KubeJS and FTB Quests talk to `synota_core` strictly through these commands (no direct Java reflection needed from KubeJS):

- `/synota sync <player> <partyTier 0..5> [techTier 0..4] [magicTier 0..4]`
- `/synota branch <player> <tech|magic> <tier 0..4>`
- `/synota banner <players> <milestone|boss|warning|biome> <tier 0..5> <Title | Subtitle>`
- `/synota toast <players> <info|unlock|locked|death> <Title | Subtitle>`
- `/synota preview` *(client HUD showcase for testing)*

When Agent 1 (`synota_core`) adds new commands or packet hooks, document them here and keep existing command signatures backwards-compatible.
