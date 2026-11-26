# ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods — Design Blueprint

> [!NOTE]
> **Official Pack Name:** *ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods*
> **Project Slug / Mod ID:** `scrubnub-synota-suite` / `synota_core`
> **Target Platform:** Minecraft **1.20.1 Forge** · CurseForge Export (via `packwiz`) · 4–6 Players Co-op · ~160–220 Mods (6–8 GB RAM) · ~60–120 Hour Playthrough
> **Hard Constraints:** **Refined Storage** for digital tech storage · **No Create** (zero Create or Create addons)

---

## 1. Core Identity & Design Pillars

This pack blends six classic modded experiences into one cohesive progression game:

| Pillar | Inspiration | How It Works Here |
| :--- | :--- | :--- |
| **World & Exploration** | *Valheim*, *Terraria*, *Prominence II* | Gorgeous **Terralith + Tectonic** Overworld, **Incendium** Nether, **Nullscape** End, and **The Aether**. You can wander into deadlier biomes early, but biome-specific ores, resources, and gear require tier/boss unlocks to harvest or wield. |
| **Zero-to-Hero Survival** | *Crash Landing*, *Blightfall*, *Valheim* | Humble primitive start (flint/wood -> copper -> bronze/iron), food variety drives real max HP & buffs (**Farmer's Delight** + Valheim-style food buffs), co-op downed/revive (**PlayerRevive**), and selective death stakes (unbanked coins & non-soulbound loot at risk). |
| **Parallel Mastery + Convergence** | *Skyfactory*, *Blightfall* | Players advance every tier via **Pure Tech**, **Pure Magic**, or **Both** (gaining optional Magitech synergies along the way). At **Tier 5 Endgame**, Tech and Magic must unite—either solo or across teammates. |
| **Hybrid Hard Gating** | *Linggango* | **Shared Party Tier Gates** (beating a tier boss unlocks the next world/biome/dimension & Market tier for the group) + **Personal Specialization Gates** (branch unlocks, Skill Tree, Epic Fight skills, and high-tier accessories tracked per player). |
| **Souls-Like Combat & Accessories** | *Linggango*, *Prominence II* | **Epic Fight** stamina/dodge/parry/weapon arts paired with boss-gated **Curios** accessories (*Relics*, *Artifacts*, *Enigmatic Legacy*, boss drops + extra accessory slots unlocked per boss tier) and modular forging (*Tinkers' Construct*) without runaway Apotheosis RNG bloat. |
| **Multi-Playstyle Economy** | *Society: Sunlit Valley* | Earn currency through **Shipping Bins** (food/artisan/factory/magic outputs), **Bounties**, and **Boss/Quest rewards**. Spend coins in a tier-gated **Frontier Guild Market** for permits, Epic Fight skill books, rare accessories, cross-branch materials, respecs, and player shops. |

---

## 2. Progression Architecture (6 Tiers)

```mermaid
flowchart TD
    T0["Tier 0: Primitive Homestead (Safe Overworld Biomes)"]
    G0{"Guild Initiation & First Guardian"}
    T1["Tier 1: The Frontier & Forges (Overworld Core Biomes)"]
    G1{"Tier 1 Boss Gate -> Unlocks Aether & +1 Curios Slot"}

    T2_T["Tier 2 Tech: Thermal Machines & Early Mob Farms"]
    T2_M["Tier 2 Magic: Ars Nouveau & Botania Automation"]
    T2_E["Tier 2 Exploration: The Aether & Harsh Overworld"]
    G2{"Tier 2 Boss Gate: Sun Spirit -> Unlocks Sealed Nether"}

    T3_T["Tier 3 Tech: Ender IO, Industrial Foregoing & Digital Storage"]
    T3_M["Tier 3 Magic: Occultism Storage/Miners & Soul Alchemy"]
    T3_E["Tier 3 Exploration: Incendium Nether & Cataclysm Depths"]
    G3{"Tier 3 Boss Gate: Netherite Monstrosity / Ignis -> Unlocks The End"}

    T4_T["Tier 4 Tech: Mekanism Processing, Power & Refined Storage Autocrafting"]
    T4_M["Tier 4 Magic: Gaia Guardian, Archmage Spells & Hephaestus Forge"]
    T4_E["Tier 4 Exploration: Nullscape End & Cataclysm Guardians"]
    G4{"Tier 4 Gate: High-Tier Bosses + Tech OR Magic Mastery"}

    T5["Tier 5: Magitech Convergence (Tech + Magic United Solo or Co-op)"]
    WIN["Apex Boss Finale & Frontier Guild Mastery Relics"]

    T0 --> G0 --> T1 --> G1
    G1 --> T2_T & T2_M & T2_E
    T2_T & T2_M & T2_E --> G2
    G2 --> T3_T & T3_M & T3_E
    T3_T & T3_M & T3_E --> G3
    G3 --> T4_T & T4_M & T4_E
    T4_T & T4_M & T4_E --> G4
    G4 --> T5 --> WIN
```

### Tier-by-Tier Breakdown

| Tier | World & Biomes | Tech Lane | Magic Lane | Economy, Combat & Unlocks |
| :--- | :--- | :--- | :--- | :--- |
| **Tier 0: Primitive Homestead** | Starting Overworld valleys & forests | Flint/wood/copper tools, basic camp & storage | Gathering arcane reagents, basic scrolls | First Farmer's Delight meals, basic Shipping Bin, Frontier Guild ledger, starter Skill Tree nodes |
| **Tier 1: The Frontier & Forges** | Expanded Overworld biomes & caves (Iron, Tin, Silver, Lead) | **Tinkers' Construct** Smeltery, cobblegen, early RF generators & pipes | **Iron's Spells** (apprentice tier), **Ars Nouveau** (Novice Spellbook & Source) | Bountiful board, Market Tier 1 (basic Epic Fight dodge/parry skill books, permits). **Boss Gate** (e.g., *Mowzie's* Ferrous Wroughtnaut / Frostmaw) unlocks **The Aether** & **+1 Curios Slot** |
| **Tier 2: Sky & Steel** | **The Aether** + harsh Overworld biomes (frozen peaks, volcanic zones) | **Thermal Series** ore doubling & machines, early mob farming (**Mob Grinding Utils**), early storage | **Ars Nouveau** automation (Starbuncles, Drygmy farms, Storage Lectern), **Botania** mana & baubles | Tier 2 Shipping Bin artisan/processed goods, Aether Relics, optional early Magitech synergies. **Boss Gate** (*Aether Sun Spirit*) unlocks the **Sealed Nether Portal** & **+1 Curios Slot** |
| **Tier 3: Scorched Depths** | **Incendium** Nether + deep Overworld structures | **Ender IO** conduits/spawners, **Industrial Foregoing**, **Refined Storage** startup, **Productive Bees / HNN** | **Occultism** dimensional storage & spirit miners/crushers, **Malum / Forbidden & Arcanus**, Botania Elven tier | Tier 3 Market (advanced Epic Fight weapon arts, cross-branch catalysts, player vending shops). **Boss Gate** (*Cataclysm* Netherite Monstrosity or Ignis) unlocks **The End** |
| **Tier 4: Void & Mastery** | **Nullscape** End + *Cataclysm* boss citadels (Harbinger, Leviathan, Ancient Remnant, Maledictus) | **Mekanism** advanced ore processing, nuclear/fusion power, MekaSuit, full **Refined Storage** (+ ExtraStorage/Addons) autocrafting | **Botania** Gaia Guardian I & II, Legendary **Iron's Spells**, maxed **Hephaestus Forge**, **Occultism** Marid tier | Tier 4 Market apex blueprints & rare Relics, **+1 Curios Slot**. **Boss Gate** (Tier 4 Cataclysm Guardians + Tech OR Magic Mastery Proof) unlocks **Tier 5** |
| **Tier 5: Magitech Convergence** | Endgame Arena / Apex Cataclysm Rematches | Mekanism Antimatter / Endgame Tech Assemblies | Hephaestus Forge / Gaia / Archmage Catalysts | **Tech + Magic converge** (solo or teammates pooling mastery) to forge the **Convergence Artifact**, defeat the **Apex Boss Finale**, and unlock Creative-tier Mastery Relics & Guild Trophy |

---

## 3. Core Systems Specification

### Hybrid Hard-Gating (`AStages` + `FTB Quests` + `FTB Teams` + `KubeJS`)
- **Party-Wide World Stages:** Unlocking a tier boss grants the next biome harvest level, dimension portal access, and Market tier to the entire FTB Team (with craftable/buyable boss trophy catch-up tokens if a friend joins mid-season).
- **Personal Mastery Stages:** Tech milestones, Magic milestones, Epic Fight combat skills, Skill Tree perks, and boss-gated personal Curios accessories remain tracked per player.
- **Biome/Resource Gating:** High-tier ores and materials spawn naturally in dangerous biomes (Valheim/Terraria feel), but attempting to mine or equip them before unlocking the required stage gives crisp HUD feedback telling you which boss/tier gate is needed.

### Combat, Survival & Co-op Death Stakes
- **Combat:** **Epic Fight** as the melee/dodge/parry backbone, supported by compatibility addons/datapacks for *Iron's Spells*, *Cataclysm* bosses, *Tinkers' Construct* / modded weapons, and *Weapons of Miracles*. Epic Fight Skill Books are deliberately placed in boss loot, quests, and Market tiers rather than random village chests.
- **Food & Survival:** **Farmer's Delight** (+ curated addons) + Valheim-style food buffs (eating diverse high-tier meals raises max HP/stamina/regen rather than tedious thirst micromanagement).
- **Co-op Revive & Death Rules:** **PlayerRevive** lets friends rescue downed teammates mid-fight. On full death, core soulbound gear is protected (or cleanly retrievable), while **unbanked carried coins** and select unprotected expedition loot are dropped—giving real stakes to dungeon runs and rewarding banking at home.

### Economy & Frontier Guild Market
- **Currency & Player Trading:** **Lightman's Currency** (physical coins, bank accounts, ATMs, player vending machines, admin/guild trader terminals).
- **Anti-Exploit Shipping Bins:** Players can ship gourmet meals, processed tech items, ritual magic crafts, and monster trophies. Early raw blocks (like cobblestone or dirt) are not sellable for infinite money—higher-tier crafted/automated/artisan products scale profitably with your unlocked Market tier.
- **Cross-Branch Bridge:** Specialists can buy curated off-branch materials (at a fair premium) in the Market if they're playing solo or waiting on a teammate, keeping single-lane progression smooth while rewarding co-op trading.

### 5-Wing Skill Tree (`Pufferfish's Skills`)
- **Wings:**
  1. **Vanguard** — Epic Fight stamina, parry/dodge bonuses, melee & bow mastery.
  2. **Arcanist** — Spell power, mana pool/regen, cooldown reduction, ritual affinity.
  3. **Artificer** — Mining/forging efficiency, tool durability, tech armor & gadget synergies.
  4. **Pathfinder** — Movement speed, max HP, biome hazard resistance, dungeon loot luck.
  5. **Homestead & Commerce** — Food buff potency, crop/bee yields, bounty & shipping payout bonuses.
- **Progression & Balance:** Skill points come from a capped mix of activity XP + Quest/Boss Milestone Tomes (preventing AFK-farm cheese). A **Guild Respec Scroll** is always purchasable in the Market so players can experiment freely.

---

## 4. Curated Tech Stack & Mod Roster (1.20.1 Forge)

> [!IMPORTANT]
> Exact mod versions and compatibility patches will be verified during Phase 0 (`packwiz` initialization) before locking the manifest.

- **Pack Infrastructure & Gating:** `packwiz`, KubeJS + ProbeJS + LootJS, AStages, FTB Quests, FTB Teams, FTB Chunks, Almost Unified, JEI/EMI + Jade, Polymer/CraftTweaker avoided to keep all scripting unified in KubeJS.
- **Worldgen & Visuals:** Terralith, Tectonic, Incendium, Nullscape, The Aether, YUNG's Better Structures suite, Dungeons & Taverns, Embeddium, Oculus (shader support), ModernFix, FerriteCore, Entity Culling, Distant Horizons (optional client-side).
- **Tech Branch (No Create):** Tinkers' Construct, Thermal Series (Foundation/Expansion/Dynamics/Cultivation), Ender IO, Industrial Foregoing, Mekanism (+ Generators), Refined Storage (+ Refined Storage Addons / ExtraStorage / Cable Tiers), Mob Grinding Utils, Hostile Neural Networks / Productive Bees, Pipez / LaserIO.
- **Magic Branch:** Iron's Spells 'n Spellbooks, Ars Nouveau, Botania, Occultism, Malum, Forbidden & Arcanus.
- **Combat, Bosses & Accessories:** Epic Fight (+ Weapons of Miracles & compat datapacks), L_Ender's Cataclysm, Mowzie's Mobs, Bosses of Mass Destruction, Curios API, Relics, Artifacts, Enigmatic Legacy (tuned).
- **Survival, Economy & RPG:** Farmer's Delight (+ Aether/Nether/End addons), Spice of Life: Valheim Edition (or Apple Pie), PlayerRevive, Lightman's Currency, Shipping Bin / Admin Shop integration, Bountiful, Pufferfish's Skills, Waystones (stage/coin balanced).

---

## 5. Custom Companion Mod Scope (`synota_core`)

We will follow a **KubeJS-first** rule so 85–90% of recipes, loot tables, stage hooks, and custom items stay fast to edit without recompiling. We will write one lean custom **1.20.1 Forge Java companion mod** specifically for mechanics where scripting feels clunky:
1. **Biome & Tier Lock Feedback HUD:** Clean Valheim-style on-screen toast/banner when entering a higher-tier biome or attempting to mine/equip a stage-locked resource (showing the exact boss/milestone needed).
2. **Selective Death Stakes Handler:** Fine-grained death event rules (dropping a configurable % of unbanked carried coins / non-soulbound items while keeping soulbound core gear intact, cleanly synced with PlayerRevive).
3. **Magitech Convergence Mechanics:** Any bespoke endgame catalyst rituals, Guild reputation tracking, or custom multi-block/HUD hooks that KubeJS alone can't polish cleanly.

---

## 6. Vertical-Slice Implementation Roadmap

Instead of building 200 mods in the dark before launching once, we will build in **playable vertical slices**:

1. **Phase 0 — Project Scaffold & Core World Test**
   - Create project repo in `/Users/frankieschulte/.gemini/antigravity/scratch/scrubnub-synota-suite`.
   - Initialize `packwiz` (1.20.1 Forge), performance/visuals, worldgen (*Terralith + Tectonic + Incendium + Nullscape + YUNG's*), and export a baseline CurseForge zip to verify fast, crash-free launches.
2. **Phase 1 — Playable Slice: Tiers 0 & 1 (First Friend Playtest!)**
   - Add core survival/combat/economy/skill mods (*Epic Fight*, *PlayerRevive*, *Farmer's Delight*, *Lightman's Currency*, *Bountiful*, *Pufferfish's Skills*, *AStages*, *FTB Quests*, *Curios/Relics*).
   - Add Tier 1 Tech (*Tinkers' Construct*, early *Thermal*) & Magic (*Iron's Spells*, *Ars Nouveau*) + *Mowzie's Mobs*.
   - Write KubeJS unification, Tier 0–1 gating, Market Tier 1, Skill Tree v1, and Quest Chapters 0–1.
   - **Playtest with friends** to dial in Epic Fight feel, food scaling, and early pacing!
3. **Phase 2 — Custom Companion Mod (`synota_core`)**
   - Scaffold Gradle Forge 1.20.1 mod inside the repo for Biome/Tier HUD feedback, selective death-stakes rules, and custom progression items.
4. **Phase 3 — Mid-Game Slice: Tiers 2 & 3**
   - Integrate *The Aether*, *Thermal Expansion*, *Ender IO*, *Industrial Foregoing*, *Botania*, *Occultism*, *Malum / Forbidden & Arcanus*, *Refined Storage* (+ addons), and *Cataclysm* Nether bosses.
   - Wire Tier 2–3 quests, Shipping Bin tiers, cross-branch Market catalog, and optional Magitech synergy recipes.
5. **Phase 4 — Late-Game & Magitech Convergence: Tiers 4 & 5**
   - Integrate *Mekanism*, *Cataclysm* Endgame guardians, *Hephaestus Forge* & *Mekanism* Convergence recipes, Apex Boss Finale, and Mastery Relics.
6. **Phase 5 — Co-op Server Packaging, Balance Tuning & CurseForge Release**
   - Dedicated server config tuning (chunk loading, entity caps, PlayerRevive timers, FTB Teams defaults), final playthrough QA, and CurseForge client + server pack export.
