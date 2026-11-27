# Handoff from Agent 1 (`synota_core` · `feat/synota-core`)

> **Mod Version:** `1.0.0` (`pack/mods/synota_core-1.0.0.jar`, Wave 3 HUD polish + Terramity/Skarrier Mobs/Phase 4 tag sync)
> **Compatibility:** 100% backwards-compatible with all existing `/synota` commands in [`docs/PROGRESSION_CONTRACT.md`](../PROGRESSION_CONTRACT.md). Zero hard mod dependencies (optional Lightman's Currency, Curios & PlayerRevive hooks use cached fail-safe reflection + NBT fallback).

---

## 1. Wave 3 Playtest HUD Polish Summary

1. **Held-Item Lock Pill Clearance (`SynotaHudOverlays.renderLockedItemPill`):**
   - Dynamically anchors above BOTH `Math.max(gui.leftHeight, gui.rightHeight)` (vanilla/AStages `"Unfamiliar Item"` held-item name + armor/extra hearts/oxygen bars) AND the actionbar overlay (`screenH - 74`), eliminating overlap across GUI scales `2`, `3`, and `4`.
2. **Continuous Closed-Perimeter Border Shimmer (`FrontierTheme.drawPerimeterShimmer`):**
   - Rewrote the panel border highlight into a smooth tapered modulo-perimeter loop traversing the entire closed 1px bezel (`top-left → top-right → bottom-right → bottom-left → top-left`) with zero cutoff or abrupt corner reset across all Frontier HUD panels, toasts, pills, and drawers.
3. **Inline Miniature Terraria Coin Sprites (`SynotaHudOverlays.drawInlineCoinLine`):**
   - Replaced `c`/`s`/`g`/`p` text units in **Death Stakes Toasts**, **Live Coin HUD +/- delta badges**, and the **Guild Drawer Unbanked Risk readout** with crisp inline miniature 1:1 Terraria coin sprites (`coin_copper`, `coin_iron` Silver, `coin_gold`, `coin_emerald` Platinum), with automatic token-aware multi-line wrapping so numbers and sprites never split across lines.

---

## 2. `/synota` Command Bridge (All Backwards-Compatible)

All subcommands provide Brigadier tab-completion suggestions for branch, banner style, toast kind, and preview mode.

| Command | Status | Description |
| :--- | :--- | :--- |
| `/synota sync <players> <partyTier 0..5> [techTier 0..4] [magicTier 0..4]` | Existing | Syncs Party / Tech / Magic HUD tiers & server biome overrides (tier increases trigger a celebratory Tier Crest flash). |
| `/synota branch <players> <tech\|magic> <tier 0..4>` | Existing | Updates personal Tech or Magic branch pips (`I`–`IV`) and Magitech Synergy indicator on the Tier Crest & Guild Summary Drawer. |
| `/synota banner <players> <milestone\|boss\|warning\|biome> <tier 0..5> <Title \| Subtitle>` | Upgraded | `biome` routes cleanly through the Valheim Biome Banner renderer (feathered veil, Title Case, subtle audio); `milestone`, `boss`, and `warning` play staggered animations & rhythmic multi-note chords. |
| `/synota toast <players> <info\|unlock\|locked\|death> <Title \| Subtitle>` | Upgraded | Multi-line auto-wrapped subtitles, inline Terraria coin icons for `death` toasts, smooth vertical spring glide, and active deduplication for `locked`/`info` toasts. |
| `/synota convergence <player> [Title \| Subtitle]` | Ready (Phase 4) | Triggers the **Tier V Magitech Convergence in-world spectacle** at `<player>` (3s counter-rotating Tech gold/spark + Magic violet/soulfire helixes, visual-only harmless lightning bolt, prismatic burst ring, harmonic swell, and server-wide Tier V Convergence Banner). Ready for Agent 2's `synota:convergence_catalyst` ritual hook! |
| `/synota preview [all\|biome\|milestone\|boss\|danger\|toast\|locked\|death\|convergence]` | Extended | No-arg `/synota preview` still works; optional `mode` previews any HUD element or the in-world Convergence spectacle locally. |
| `/synota status [player]` | Available | Prints player's Party/Tech/Magic tiers, Synergy state, current biome ID + resolved Frontier Tier/Region/Theme + `[SAFE]`/`[DANGER]`, total unbanked carried Terraria coins (loose + wallets), and equipped wallet slot status. |
| `/synota resync [players]` | Available | Force-pushes server progression & `customBiomeTierOverrides` to target players (or all online players if omitted). Also triggers automatically on server config reload. |

---

## 3. JAR-Verified Data-Driven Tags (Wave 2 Terramity, Skarrier Mobs & Phase 3–4 Aligned)

All tags use `"required": false` entries and can be extended via KubeJS/datapacks without recompiling `synota_core`:

### Soulbound Preservation (`DeathStakesHandler`)
- `#synota:soulbound` (`data/synota/tags/items/soulbound.json`)
  - Aligned with all Phase 1–4 reserved trophies & relics: `synota:guild_charter`, `synota:convergence_catalyst`, `synota:guild_initiation_seal`, `synota:frontier_boss_trophy`, `synota:sun_spirit_trophy`, `synota:nether_lord_trophy`, `synota:void_guardian_trophy`, `synota:apex_guild_trophy`.
  - Also preserves any item with NBT `{synota_soulbound: 1b}`, any enchantment whose path contains `soulbound`, and all **Lightman's Currency Wallets (`lightmanscurrency:wallet_*`)** (carried or equipped, re-equipped directly on respawn while unbanked coins inside still respect death stakes with exact 100:1 change-making).

### Proactive Held-Item Lock HUD Pill & Tooltips (`LockedContentHandler` / `LockedFeedbackClientHandler`)
- `#synota:tier_1_locked` (`data/synota/tags/items/tier_1_locked.json`) — Iron tools/armor, `wom:iron_*` & `golden_*` weapons, Tinkers Melter/Smeltery, Iron's Spells T1, Ars Novice/stations, Waystones.
- `#synota:tier_2_locked` (`data/synota/tags/items/tier_2_locked.json`) — Diamond gear, **The Aether** (stations + Zanite/Gravitite/Valkyrie/Neptune/Phoenix gear), **Thermal Expansion/Dynamics**, **Mob Grinding Utils**, **Pipez** T2, Ars Apprentice, Iron's Gold/Diamond books, **Botania** (stations + Manasteel/Terrasteel/Terra tools), `wom:diamond_*`/`emerald_*`, **Terramity** T2 (`dimlite`/`virentium` alloys & templates, `slot_machine`), **Skarrier Mobs** T2 (`resisteel`, `deep_alloy`, `totem_of_{freezing,repulsion}`).
- `#synota:tier_3_locked` (`data/synota/tags/items/tier_3_locked.json`) — Netherite gear, **Refined Storage** + Addons + `rsinfinitybooster:infinity_card`, **Ender IO**, **Industrial Foregoing**, **LaserIO**, **HNN**, **Productive Bees**, **Occultism**, **Malum**, **Forbidden & Arcanus** (Clibano/Hephaestus/Draco Arcanus/Tyr/Mortem/Reinforced Deorum), **Botania** Alfheim/Elementium, **Cataclysm** Ignitium/Nether boss gear, **Enigmatic Legacy** curated T3 rings/axe, `wom:netherite_*` & legendary weapons, **Terramity** T3 (`cosmilite`/`hellspec`/`conductite`, `advanced_pistol`, `warp_whistle`, `ocarina_of_power`), **Skarrier Mobs** T3 (`decayerite`, `invulnerite`, `semi_living_flesh_armor_*`, `totem_of_{extinction,seething}`).
- `#synota:tier_4_locked` (`data/synota/tags/items/tier_4_locked.json`) — **Mekanism** core/MekaSuit, **IF** Supreme frame & Infinity gear, `rsinfinitybooster:dimension_card`, `enderio:end_steel_ingot`, **Botania** Gaia Pylon/Ingot, **F&A** Eternal Stella/Dark Nether Star, Iron's Netherite/Dragonskin books, **Cataclysm** T4 Cursium & Guardian weapons, **Terramity** T4–5 (`void_alloy`, `nyxium`, `reverium`, `exodium_superalloy`, `profanum`, `black_matter`, `prismatic_jewel`, `antiprism`, `anti_material_rifle`, `antimatter_rifle`, `antimatter_bomb`, `black_hole_bomb`), **Skarrier Mobs** T4 (`tyrant_armor_*`, `ascendant`/`contagium`/`pristinium` ingots).
- **AStages Chat Bridge (for Agent 2):** Any AStages system/actionbar message starting with `✖ Locked:` or containing `Portal is sealed` is automatically promoted into an animated `LOCKED` Toast or `DANGER_WARNING` Portal Sealed Banner (with optional raw-chat deduplication).

### Non-X-Ray Disguised Locked-Ore Break Hints (`LockedContentHandler`)
- `#synota:tier_1_ores` (`data/synota/tags/blocks/tier_1_ores.json`) — Iron, Tin, Silver, Lead (stone + deepslate).
- `#synota:tier_2_ores` (`data/synota/tags/blocks/tier_2_ores.json`) — Diamond, Emerald, Nickel, Aether (`ambrosium_ore`, `zanite_ore`, `gravitite_ore`), **Terramity** Overworld (`sapphire_ore`, `deepslate_sapphire_ore`, `topaz_ore`, `deepslate_topaz_ore`, `deepslate_dimlite_ore`, `deepslate_iridescent_ore`, `gaianite_cluster_ore`), **Skarrier Mobs** (`wrong_deepslate_ore_{diamond,emerald,gold}` & `tangled_` variants).
- `#synota:tier_3_ores` (`data/synota/tags/blocks/tier_3_ores.json`) — `ancient_debris`, `tconstruct:cobalt_ore`, `occultism:iesnium_ore`, **Malum** (all 8 ores), **F&A** (all 4 ores), **Terramity** Nether/Iridium (`deepslate_iridium_ore`, `nether_ruby_ore`, `igneo_ruby_ore`, `nether_iridium_ore`, `daemonium_ore`), **Skarrier Mobs** (`wrong_deepslate_ore_invulnerite`, `tangled_wrong_deepslate_ore_invulnerite`).
- `#synota:tier_4_ores` (`data/synota/tags/blocks/tier_4_ores.json`) — Mekanism Osmium, Uranium, Fluorite + **Terramity** End/Apex (`end_onyx_ore`, `end_iridium_ore`, `cosmic_ore`, `profaned_ore`, `bedrock_black_matter_ore`, `decayed_black_matter_ore`).
- Purely observational (`EventPriority.LOWEST` on `BlockEvent.BreakEvent`, never alters AStages cobblestone drops).

---

## 4. Structure Discovery, Co-op, Economy & Config Overview

- **Structure Discovery Banners (`StructureDiscoveryHandler`):** Now includes **12 signature Terramity dungeons/citadels** (`court_of_gnomes`, `trial_spire`, `chthonic_cathedral`, `chthonic_dungeon`, `chthonian_breach`, `infested_laboratory`, `overgrown_facility`, `mausoleum`, `subterranean_shrine`, `sword_shrine`, `prismatic_pond`, `fairy_fountain`) and **2 Skarrier Mobs boss lairs** (`tunnel_gore_lair_x`, `stone_golem_circle`), alongside Aether Dungeons, all 8 Cataclysm Citadels, Mowzie's/BoMD Boss Lairs, Incendium Fortresses, and Vanilla/YUNG's landmarks.
- **Global Biome `en_us.json` Translations:** Ships complete `assets/{terralith,tectonic,incendium,nullscape}/lang/en_us.json` biome names.
- **Built-in 1:1 Terraria Coin Resource Pack (`builtin/synota_core_terraria_coins`):** Fixed `TOP`-priority client resource pack shipping 1:1 Terraria Copper/Silver/Gold/Platinum sprites + Silver/Platinum `en_us.json`.
- **Automatic Wallet Coin Condensing & Live Coin HUD (`WalletCoinCondenser`, `SyncCoinBalancePacket`):** Condenses 100:1 Copper → Silver → Gold → Platinum inside all carried & equipped Lightman's Currency wallets and syncs live carried balances to the client HUD & Pause/Inventory Guild Drawer.
- **Co-op Teammate Downed Alerts (`CoopDownedAlertHandler`):** Zero-dependency `PlayerReviveServer` hook firing directional HUD alerts (`42m NE · Revive before bleedout!`).
- **Config Keys (`synota_core-client.toml` & `synota_core-server.toml`):** Unchanged from Wave 2 — all keys backwards-compatible.
