# Curated Mod Manifest Plan (1.20.1 Forge)

> **Hard Constraints:** Minecraft `1.20.1` · Loader `Forge` · Primary Digital Storage: `Refined Storage` · **NO `Create` or Create addons.**

All mods are sourced via CurseForge (`packwiz cf add`) so `packwiz cf export` writes clean CurseForge `manifest.json` entries.

---

## Phase 0 — Core Infrastructure, Performance & Worldgen Baseline
Verified first as a fast, crash-free launchable CurseForge profile.

### Scripting, Gating & Pack Utilities
- `kubejs` — Unified JavaScript scripting for recipes, items, stages, and events
- `lootjs-kubejs-addon` — Clean loot table editing via KubeJS
- `astages` — Modern Forge 1.20.1 hard-gating engine (items, ores, blocks, dimensions, mobs, structures)
- `ftb-quests-forge` — Questbook & progression chapters
- `ftb-teams-forge` — Shared co-op team progression & party stages
- `ftb-chunks-forge` — Chunk claiming & force-loading for co-op bases
- `almost-unified` — Automatic ore/ingot/tag unification across mods
- `jei` — Recipe & item viewer
- `jade` — Block/entity HUD info
- `configured` / `catalogue` — Clean in-game mod config inspection

### Worldgen & Visuals (Gorgeous Overworld + Matching Nether/End)
- `terralith` — ~95 stunning vanilla-block Overworld biomes
- `tectonic` — Dramatic mountain ranges, sweeping valleys & underground rivers
- `incendium` — Overhauled Nether matching Terralith's aesthetic
- `nullscape` — Overhauled End matching Terralith's aesthetic
- `yungs-better-dungeons`, `yungs-better-mineshafts`, `yungs-better-strongholds`, `yungs-better-nether-fortresses`, `yungs-better-desert-temples`, `yungs-better-ocean-monuments`, `yungs-better-jungle-temples`, `yungs-better-witch-huts`, `yungs-bridges`, `yungs-extras`
- `dungeons-and-taverns` — Curated adventure structures across biomes

### Client Performance & Shaders (Client-side where applicable)
- `embeddium` — Modern Sodium port for Forge 1.20.1
- `oculus` — Shader support (Iris port for Forge 1.20.1)
- `modernfix` — Massive load-time & memory optimization
- `ferritecore` — RAM reduction
- `entityculling` — Client FPS boost
- `immediatelyfast` — Rendering optimization
- `spark` — Server/client profiler for lag debugging
- `clumps` — XP orb merging

---

## Phase 1 — Playable Vertical Slice (Tiers 0 & 1)
Playtest target for 4–6 friends!

### Survival, Food & Co-op Stakes
- `farmers-delight` (+ `nethers-delight`, `ends-delight`)
- `spice-of-life-valheim-edition` (or `sol-apple-pie-edition` — verify 1.20.1 Forge build)
- `playerrevive` — Downed teammate revive system
- `corpse` (or `gravestone-mod`, tuned alongside `synota_core` death stakes)
- `waystones` — Fast travel balanced with coin/stage costs

### Combat, Bosses & Accessories (Tier 1)
- `epic-fight-mod` — Souls-like stamina, dodge, parry, weapon arts
- `weapons-of-miracles-epicfight` — Expanded Epic Fight movesets & weapons
- `mowzies-mobs` — Tier 1 Frontier bosses (Ferrous Wroughtnaut, Frostmaw, Umvuthi)
- `bosses-of-mass-destruction-forge` — Liches, Void Blossom, Gauntlet, Obsidilith
- `curios` — Accessory slot API
- `relics-mod` & `artifacts` — Boss-gated & exploration Curios trinkets

### Economy & Skill Tree
- `lightmans-currency` — Physical coins, bank accounts, ATMs, Market terminals & player vending
- `bountiful` — Guild bounty boards
- `puffish-skills` (Pufferfish's Skills) — 5-wing custom skill tree

### Tier 1 Tech & Magic
- **Tech T1:** `tinkers-construct` (early Smeltery + modular forging), `thermal-foundation` (early metals/gears/basics), `sophisticated-backpacks`, `sophisticated-storage`
- **Magic T1:** `irons-spells-n-spellbooks`, `ars-nouveau`

---

## Phase 3 — Mid-Game Slice (Tiers 2 & 3)
- **Exploration:** `aether` (+ `aether-delight` if available), `l_ender-s-cataclysm`
- **Tech T2–T3 (No Create):** `thermal-expansion`, `thermal-dynamics`, `thermal-cultivation`, `mob-grinding-utils`, `ender-io`, `industrial-foregoing`, `refined-storage`, `refined-storage-addons`, `extrastorage`, `productivebees` / `hostile-neural-networks`, `pipez` / `laserio`
- **Magic T2–T3:** `botania`, `occultism`, `malum`, `forbidden-arcanus`
- **Accessories Expansion:** `enigmatic-legacy` (curated & balanced)

---

## Phase 4 — Late-Game & Magitech Convergence (Tiers 4 & 5)
- **Tech T4:** `mekanism`, `mekanism-generators`, `mekanism-tools`
- **Endgame Convergence:** Custom KubeJS + `synota_core` recipes uniting Mekanism + Hephaestus Forge + Botania Gaia + Iron's Spells into the **Magitech Convergence Catalyst** & Apex Boss Finale.
