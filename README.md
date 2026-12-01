<p align="center">
  <img src="pack/icon.png" alt="ScrubNub Synota's Suite Icon" width="140" />
</p>

# ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods

A curated **Minecraft 1.20.1 (Forge `47.4.29`)** co-op progression modpack built for 4–6 friends — combining Valheim-style tier & biome gating, parallel Tech & Magic trees that converge at endgame, 7 Distant-Horizons-ready landmark & dungeon mods, souls-like combat + roguelike skill mastery, a playable Super Mario 64 Mushroom Kingdom dimension, and **Verity**, a voiced 3D AI companion backed by live modpack RAG.

---

## Quick Start for Friends (CurseForge)

1. **Download the latest release `.zip`:**
   - **[Download Latest Release (`scrubnub-synota-suite-v*.zip`)](https://github.com/FrankieSchulte/synota-modpack/releases/latest)**
2. **Import into CurseForge:**
   - Open **CurseForge** → **Minecraft** → **Create Custom Profile** → **Import** → select the downloaded `.zip`.
   - Allocate **8–10 GB RAM** in CurseForge profile settings.
3. **Optional — Authentic Mario 64 Physics & Textures:**
   - Drop your own legally owned US Super Mario 64 ROM at `mods/baserom.us.z64` inside the instance folder *(not required to join; zero ROM data is on the server)*.
4. **Launch & Join:**
   - **`synota.frankieschulte.com`** is already pre-added to your Multiplayer server list!
   - On first launch, **`synota_core`** automatically detects your GPU/CPU/RAM to pick **Low / Medium / High** settings across Shaders, Distant Horizons, Embeddium, and Particular — and you can switch presets live anytime via **Options → Video Settings → `Synota: Low / Medium / High`**.
5. **1-Click Updates (No Re-Importing Zips!):**
   - Whenever a new version ships, close Minecraft and double-click **`Update-Synota.bat`** (Windows) or **`Update-Synota.command`** (macOS) inside your CurseForge instance folder. It syncs only changed mods/scripts/configs while protecting all your personal keybinds, video settings, and `synota-keep.txt` entries.

## Quick Start for Friends (Prism Launcher — Windows, macOS & Linux)

1. **Download the latest Prism Launcher `.zip`:**
   - **[Download Latest Release (`scrubnub-synota-suite-prism-v*.zip`)](https://github.com/FrankieSchulte/synota-modpack/releases/latest)**
2. **Import into Prism Launcher:**
   - Open **Prism Launcher** → **Add Instance** → **Import** → select the downloaded `scrubnub-synota-suite-prism-v*.zip` *(Forge `47.4.29`, 8 GB RAM, custom icon, and auto-updater are pre-configured automatically)*.
   - Make sure **Java 17** is selected in Prism's Java settings (Prism can auto-download Java 17 if you don't have it yet).
3. **Click Launch (Automatic First-Run Sync & Zero Opt-Out Popups):**
   - On first launch, the built-in **`synota-prism-updater.jar`** Pre-Launch updater downloads all 229 CurseForge/Modrinth mods, resource packs, and shaders in parallel directly from verified CDN URLs — **no CurseForge third-party opt-out browser popups**, and every future launch automatically stays up to date while protecting your personal video settings, keybinds, and `synota-keep.txt` entries.
   - *(Optional: drop your own legally owned US Super Mario 64 ROM at `mods/baserom.us.z64` inside the instance's `.minecraft` folder.)*

---

## What Makes This Pack Different

### 1. Six-Tier Valheim / Terraria Progression (`AStages` + FTB Teams + 544 FTB Quests)
Explore freely from Day 1, while major tier & boss gates sync across your entire **FTB Team** (including offline teammates on next login):
- **Tier 0 — Homestead:** Primitive tools, *Farmer's Delight* cooking, *Shipping Bin*, *Chipped*, *Supplementaries*. Craft the **Guild Initiation Seal** for Tier 1.
- **Tier 1 — Frontier:** Iron/Tin/Silver/Lead, *Waystones*, *Tinkers' Smeltery*, *Iron's Spells*, *Ars Nouveau*, *Hexerei*. Defeat a Frontier Guardian (*Ferrous Wroughtnaut*, *Frostmaw*, *Umvuthi*, or *Void Blossom*) for Tier 2.
- **Tier 2 — Sky & Steel:** **The Aether** (*Aether + Deep Aether + Aether Redux*), *Thermal Series*, *Pipez*, *Botania*, *Ars Elemental*, *Mob Grinding Utils*. Defeat the **Aether Sun Spirit** for Tier 3.
- **Tier 3 — Scorched Depths:** **Sealed Nether** (*Incendium*), **Eternal Starlight**, **The Otherside** (*Deeper & Darker*), *Tinkers' Foundry*, *Ender IO*, *Industrial Foregoing*, *Refined Storage* (no AE2, zero Create!), *LaserIO*, *Occultism*, *Malum*, *Forbidden & Arcanus*, *Blood Magic*, *Born in Chaos*. Defeat *Netherite Monstrosity* or *Ignis* + Tech/Magic III Proof for Tier 4.
- **Tier 4 — Void & Mastery:** **The End** (*Nullscape*, *YUNG's Better End Island*, *End's Delight*), *Mekanism*, *Orbital Arsenal*, Gaia Guardian I/II, Archmage spells. Defeat 2+ Tier 4 Cataclysm Guardians + Tech/Magic IV Proof for Tier 5.
- **Tier 5 — Magitech Convergence:** Unite Tech IV and Magic IV mastery (solo or across teammates) into the **Convergence Catalyst**.

### 2. Panoramic Worldgen, Distant Horizons & Bliss Shaders
- **Terrain & Biomes:** *Tectonic + Terralith + Oh The Biomes We've Gone + Geophilic + Streams Reflowing* across 294 tiered biomes (`#synota:biome_tier_0..4`).
- **Distant Horizons `3.3.3` + Bliss Shaders `v2.1.2`:** Server-side pre-generated inner Chunky chunks + outer DH LOD horizon streamed directly to clients on first login, paired with a pre-tuned **Bliss Shaders** valley-fog & DH preset (plus *MakeUp - Ultra Fast* for mid/lower-end GPUs, *Auroras*, *Celestia Sky*, *Cool Rain*, *Particular*, and *Weather Glass*).
- **Hardware Auto-Tuner & Video Settings Button:** `synota_core` auto-tunes visual presets on first boot and injects a live **`Synota: Low / Medium / High`** preset cycler into **Options → Video Settings**.

### 3. Wave 14 Landmarks, Dungeons, Structure-Aware Scaling & Balanced Co-op Loot
- **7 Landmark & Dungeon Mods** integrated with 42 unique-salt `structure_set` overrides: *Towers of the Wild Modded*, *Structory*, *Structory: Towers*, *When Dungeons Arise*, *When Dungeons Arise: Seven Seas*, *Explorify*, and *Valhelsia Structures* — plus *YUNG's* suite, *Nova Structures*, *Cataclysm*, *Terramity*, and *Bosses of Mass Destruction*.
- **Structure-Aware Hostile Mob Scaling:** Hostile mobs scale to `Math.max(biomeTier, structureTier)` (up to `+300% HP` / `+150% DMG` at Tier 5; curated bosses stay hand-balanced).
- **Instanced Loot & Anti-Skip Balance:** *Lootr* per-player chests, spawn-locked tiered mob coin/XP drops, Fateweaver Reroll Tokens, and surgical anti-skip loot rules so massive dungeons stay exciting without breaking progression.

### 4. Souls-Like Combat, Roguelike Mastery, Economy & Mario 64 Dimension
- **Combat & Skills:** *Epic Fight* (+ *Weapons of Miracles*), *Pufferfish's 5-Wing Skill Tree*, custom **Roguelike Combat Mastery** (hooked into *Iron's Spells* & *Ars Nouveau*), *PlayerRevive* downed co-op rescues, and Selective Death Stakes.
- **Co-op Economy:** Terraria 100:1 *Lightman's Currency* coins (with Wallet Auto Pick-Up & Break Down UI), *Shipping Bin* overnight payouts, Tier 1–5 *Bountiful* Guild decrees, and a tier-gated **Frontier Guild Market**.
- **Super Mario 64 Dimension (`mario64_dimension` + `retro64`):** Full Peach's Castle Courtyard, Grand Lobby, Tower of the Wing Cap, and Bob-omb Battlefield with 10 Power Stars — `synota_core` automatically steps aside from Epic Fight inside Mario 64 dimensions.

### 5. Verity — Voiced 3D AI Companion (`synota_oracle` + `oracle-service`)
- Floating 3D companion (`/verity`, `/ask`, `/oracle`) with live world/inventory/block/stage diagnostics, Mushroom Kingdom immersion mode, optional server-side TTS streaming, and a lightweight Python BM25 + TF-IDF hybrid RAG sidecar (`oracle-service`) indexing live docs, quests, KubeJS scripts, and Shipping Bin trades.

---

## Repository Layout

- [`pack/`](pack/) — `packwiz` modpack root (225 CurseForge + 3 custom mods, configs, `kubejs/`, `config/ftbquests/`, `config/puffish_skills/`, `shaderpacks/`, `icon.png`, `Update-Synota.bat` / `.command`, and `synota-manifest.json`).
- [`companion-mod/`](companion-mod/) — Custom Forge 1.20.1 mod (`synota_core`): Biome/Structure Tier HUD banners, `StructureTierRegistry`, `BiomeMobScalingHandler`, Roguelike Combat Mastery, Wallet UI, Hardware Graphics Auto-Tuner & Video Settings button, `ClientModListDisplayTestFix`, and Auroras compat.
- [`oracle-mod/`](oracle-mod/) & [`oracle-service/`](oracle-service/) — Verity 3D AI Companion Forge mod (`synota_oracle`) and Proxmox/Docker hybrid RAG + TTS sidecar.
- [`mario64-mod/`](mario64-mod/) — Custom Super Mario 64 Mushroom Kingdom dimension mod (`mario64_dimension`).
- [`docs/`](docs/) — Authoritative design & Verity RAG knowledge base:
  - [`MODPACK_GUIDE_AND_VERITY_KB.md`](docs/MODPACK_GUIDE_AND_VERITY_KB.md) *(Master Player & Verity Reference)*
  - [`PROGRESSION_CONTRACT.md`](docs/PROGRESSION_CONTRACT.md) · [`stages_and_tiers.md`](docs/stages_and_tiers.md) · [`GEAR_TIER_BALANCE.md`](docs/GEAR_TIER_BALANCE.md)
  - [`DESIGN_BLUEPRINT.md`](docs/DESIGN_BLUEPRINT.md) · [`PERFORMANCE_GUIDE.md`](docs/PERFORMANCE_GUIDE.md)
- [`prism-updater/`](prism-updater/) — Zero-dependency Java 17 Pre-Launch auto-updater (`SynotaPrismUpdater.java` → `pack/synota-prism-updater.jar`) for Prism Launcher instances across Windows, macOS, and Linux.
- [`scripts/`](scripts/) — Local live-link sync (`sync.sh`), mod & updater builders (`build_companion_mod.sh`, `build_oracle_mod.sh`, `build_prism_updater.sh`), pack validator (`validate_pack.py`), updater manifest generator (`build_updater_manifest.py`), CurseForge exporter (`export_curseforge.sh`), Prism Launcher exporter (`export_prism.py`), and dedicated server bundler (`export_server.py`).
- [`dist/`](dist/) — Local versioned `.zip` exports (git-ignored; published via GitHub Releases).

---

## Maintainer Workflows

```bash
# 1. Sync mods & live-link kubejs/configs to your local CurseForge instance
./scripts/sync.sh

# 2. Rebuild custom Forge mods after Java changes
./scripts/build_companion_mod.sh
./scripts/build_oracle_mod.sh

# 3. Validate pack, refresh index + updater manifest, and export versioned CurseForge & Prism .zips
./scripts/export_curseforge.sh
python3 ./scripts/export_prism.py --verify-urls

# 4. Build dedicated server archive (strips client-only mods)
python3 ./scripts/export_server.py
```

Pushing `pack/**` to `main` automatically deploys `synota-manifest.json` and pack files to **GitHub Pages** (`.github/workflows/publish-pack.yml`) so all players' 1-click updaters receive updates immediately.
