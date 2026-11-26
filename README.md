# ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods

A curated **Minecraft 1.20.1 (Forge)** progression modpack built for 4–6 friends co-op and CurseForge distribution.

> **Hard Constraints:** Minecraft `1.20.1` · Loader `Forge` · Digital Storage: **Refined Storage** · **Zero Create** (no Create or Create addons).

## Design Highlights
- **Valheim / Terraria Biome Progression:** Gorgeous *Terralith + Tectonic* Overworld, *Incendium* Nether, *Nullscape* End, and *The Aether* (Phase 3). Explore freely early, but clear tier & boss gates (`AStages`) to harvest higher ores, wield gated gear, or enter sealed dimensions.
- **Parallel Tech & Magic → Magitech Convergence:** Advance through **Pure Tech** (*Tinkers' Construct*, *Thermal*, *Ender IO*, *Industrial Foregoing*, *Refined Storage*, *Mekanism*), **Pure Magic** (*Ars Nouveau*, *Iron's Spells*, *Botania*, *Occultism*, *Malum*, *Forbidden & Arcanus*), or **Both**. At Tier 5 Endgame, Tech and Magic unite solo or across teammates.
- **Hybrid Multiplayer Hard Gating:** Major tier & boss gates sync across your **FTB Team** (including offline teammates on next login), while personal specialization, the **5-Wing Skill Tree** (*Pufferfish's Skills*), *Epic Fight* manuals, and high-tier *Curios* remain per-player.
- **Souls-Like Combat & Co-op Stakes:** *Epic Fight* (+ *Weapons of Miracles*) + *Mowzie's Mobs* + *Bosses of Mass Destruction* + *PlayerRevive* downed rescue + *Lootr* instanced co-op dungeon chests.
- **Multi-Playstyle Economy:** *Lightman's Currency* coins, *Shipping Bin* overnight payouts for gourmet *Farmer's Delight* meals / tech / magic / trophies, *Bountiful* Frontier Guild contracts, and a tier-gated **Frontier Guild Market**.

## Repository Layout
- `pack/` — `packwiz` modpack root (mods manifest, configs, `kubejs/` scripts/datapacks/assets, `config/ftbquests/`, `config/puffish_skills/`, `config/almostunified/`).
- `companion-mod/` — Custom Forge 1.20.1 companion mod (`synota_core` — Valheim-style Biome & Tier HUD banners, Elden Ring-style Milestone & Boss fanfares, Frontier Tier Crest, Selective Death Stakes, and Title Screen identity).
- `docs/` — [DESIGN_BLUEPRINT.md](docs/DESIGN_BLUEPRINT.md), [stages_and_tiers.md](docs/stages_and_tiers.md), [mod_manifest_plan.md](docs/mod_manifest_plan.md), and phase mod slug lists.
- `scripts/` — Option A CurseForge live-link & sync (`sync.sh`), companion mod builder (`build_companion_mod.sh`), JAR dependency auditor (`audit_jars.py`), pack validator (`validate_pack.py`), and CurseForge `.zip` exporter (`export_curseforge.sh`).
- `dist/` — Exported CurseForge `.zip` builds (git-ignored).

## Fast Local Testing Workflow (Option A: CurseForge App + Live Dev Link)
1. **Sync mods & activate live symlinks** (takes ~5 seconds; skips unchanged `.jar`s via SHA-1):
   ```bash
   ./scripts/sync.sh
   ```
   *(Auto-detects your CurseForge instance or pass `--instance "/path/to/Instance"` once.)*
2. **Instant script / quest / skill / datapack edits:**
   Because `kubejs/`, `defaultconfigs/`, `config/ftbquests/`, `config/puffish_skills/`, and `config/almostunified/` are live-symlinked directly to `pack/`, just type **`/reload`** in-game—no zip re-import or restart required!
3. **When mods are added or updated:**
   Run `./scripts/sync.sh` and restart Minecraft.

## Exporting for Friends (CurseForge `.zip`)
```bash
./scripts/export_curseforge.sh
```
Share `dist/scrubnub-synota-suite.zip` and import directly inside the **CurseForge App** (`Create Custom Profile` → `Import`).
