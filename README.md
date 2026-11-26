# ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods

A curated **Minecraft 1.20.1 (Forge)** progression modpack built for 4–6 friends co-op and CurseForge distribution.

## Design Highlights
- **Valheim / Terraria Biome Progression:** Gorgeous *Terralith + Tectonic* Overworld, *Incendium* Nether, *Nullscape* End, and *The Aether*. Visit tougher zones early, but earn tier/boss unlocks to mine, process, or wield higher-tier resources.
- **Parallel Tech & Magic → Magitech Convergence:** Progress Tiers 0–4 via **Pure Tech** (classic RF automation, Refined Storage, **no Create**), **Pure Magic** (spellcasting + magical automation), or **Both**. At Tier 5 Endgame, Tech and Magic unite (solo or across teammates) to forge the Convergence Artifact and conquer the Apex Boss Finale.
- **Hybrid Multiplayer Hard Gating:** Major tier bosses unlock world/biome/dimension & Market tiers for the whole party (`FTB Teams` + `AStages`), while personal specialization, Skill Tree perks, Epic Fight skills, and high-tier Curios accessories remain per-player.
- **Souls-Like Combat & Co-op Stakes:** *Epic Fight* combat + *PlayerRevive* downed rescue + selective death stakes (unbanked coins & unprotected expedition loot).
- **Multi-Playstyle Economy:** *Lightman's Currency*, tiered Shipping Bins, Guild Bounties, and a progression Market that rewards farming, cooking, factories, magic, and adventuring alike.

## Repository Layout
- `pack/` — `packwiz` modpack root (mods manifest, configs, `kubejs/` scripts, datapacks, quests, skill trees).
- `companion-mod/` — Custom Forge 1.20.1 companion mod (`synota_core`, Phase 2+) for bespoke HUD feedback, selective death stakes, and convergence mechanics.
- `docs/` — Canonical Stage ID registry, progression tables, and mod manifest roadmap.
- `scripts/` — Pack validation and CurseForge export helper scripts.
- `dist/` — Exported CurseForge `.zip` builds (git-ignored).

## Exporting for CurseForge
```bash
cd pack
packwiz refresh
packwiz cf export -o ../dist/scrubnub-synota-suite.zip
```
Import the generated `.zip` directly inside the **CurseForge App** (`Create Custom Profile` → `Import`).
