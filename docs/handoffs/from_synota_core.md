# Handoff from Agent 1 (`synota_core` · `feat/synota-core`)

> **Mod Version:** `1.0.0` (`pack/mods/synota_core-1.0.0.jar`, Wave 2 polish & Phase 3 verified tags)
> **Compatibility:** 100% backwards-compatible with all existing `/synota` commands in [`docs/PROGRESSION_CONTRACT.md`](../PROGRESSION_CONTRACT.md). Zero hard mod dependencies (optional Lightman's Currency, Curios & PlayerRevive hooks use cached fail-safe reflection + NBT fallback).

---

## 1. `/synota` Command Bridge (All Backwards-Compatible + Wave 2 Extensions)

All subcommands provide Brigadier tab-completion suggestions for branch, banner style, toast kind, and preview mode.

| Command | Status | Description |
| :--- | :--- | :--- |
| `/synota sync <players> <partyTier 0..5> [techTier 0..4] [magicTier 0..4]` | Existing | Syncs Party / Tech / Magic HUD tiers & server biome overrides (tier increases trigger a celebratory Tier Crest flash). |
| `/synota branch <players> <tech\|magic> <tier 0..4>` | Existing | Updates personal Tech or Magic branch pips (`I`–`IV`) and Magitech Synergy indicator on the Tier Crest & Guild Summary Drawer. |
| `/synota banner <players> <milestone\|boss\|warning\|biome> <tier 0..5> <Title \| Subtitle>` | Upgraded | `biome` routes cleanly through the Valheim Biome Banner renderer (feathered veil, Title Case, subtle audio); `milestone`, `boss`, and `warning` play staggered animations & rhythmic multi-note chords. |
| `/synota toast <players> <info\|unlock\|locked\|death> <Title \| Subtitle>` | Upgraded | Multi-line auto-wrapped subtitles (no overflow), smooth vertical spring glide, and active deduplication for `locked`/`info` toasts. |
| `/synota convergence <player> [Title \| Subtitle]` | **New (Wave 2)** | Triggers the **Tier V Magitech Convergence in-world spectacle** at `<player>` (3s counter-rotating Tech gold/spark + Magic violet/soulfire helixes, visual-only harmless lightning bolt, prismatic burst ring, harmonic swell, and server-wide Tier V Convergence Banner). Ready for Agent 2's Phase 4 `synota:convergence_catalyst` ritual hook! |
| `/synota preview [all\|biome\|milestone\|boss\|danger\|toast\|locked\|death\|convergence]` | Extended | No-arg `/synota preview` still works; optional `mode` previews any HUD element or the in-world Convergence spectacle locally. |
| `/synota status [player]` | New | Prints player's Party/Tech/Magic tiers, Synergy state, current biome ID + resolved Frontier Tier/Region/Theme + `[SAFE]`/`[DANGER]`, total unbanked carried Terraria coins (loose + wallets), and equipped wallet slot status. |
| `/synota resync [players]` | New | Force-pushes server progression & `customBiomeTierOverrides` to target players (or all online players if omitted). Also triggers automatically on server config reload. |

---

## 2. Phase 3 JAR-Verified Data-Driven Tags (Cross-Checked Against `from_mod_integration.md` & `from_integrator.md`)

All tags use `"required": false` entries and can be extended via KubeJS/datapacks without recompiling `synota_core`:

### Soulbound Preservation (`DeathStakesHandler`)
- `#synota:soulbound` (`data/synota/tags/items/soulbound.json`)
  - Includes all existing + Phase 3–4 reserved trophies: `synota:guild_charter`, `synota:convergence_catalyst`, `synota:guild_initiation_seal`, `synota:frontier_boss_trophy`, `synota:sun_spirit_trophy`, `synota:nether_lord_trophy`, `synota:void_guardian_trophy`, `synota:apex_guild_trophy`.
  - Any item with NBT `{synota_soulbound: 1b}` or any enchantment whose path contains `soulbound` is also preserved.
  - **Lightman's Currency Wallets (`lightmanscurrency:wallet_*`)** remain soulbound by default (`keepWalletsSoulbound = true`) whether carried in inventory OR equipped in the wallet/Curios slot (re-equipped directly back into the wallet slot on respawn!). Unbanked coins inside wallets still respect `unbankedCoinLossPercent` with exact Terraria 100:1 change-making.

### Proactive Held-Item Lock HUD Pill & Tooltips (`LockedContentHandler` / `LockedFeedbackClientHandler`)
- `#synota:tier_1_locked` (`data/synota/tags/items/tier_1_locked.json`) — Iron tools/armor, `wom:iron_*` & `golden_*` weapons, Tinkers Melter/Smeltery, Iron's Spells T1, Ars Novice/stations, Waystones.
- `#synota:tier_2_locked` (`data/synota/tags/items/tier_2_locked.json`) — Diamond tools/armor, **The Aether** stations & Zanite/Gravitite/Valkyrie gear, **Thermal Expansion/Dynamics** machines/dynamos/ducts, **Mob Grinding Utils**, **Pipez** T2, Ars Apprentice, Iron's Gold/Diamond books, **Botania** Apothecary/Pool/Spreader/Runic Altar/Terra Plate/Terrasteel, `wom:diamond_*` & `emerald_*`.
- `#synota:tier_3_locked` (`data/synota/tags/items/tier_3_locked.json`) — Netherite tools/armor, **Refined Storage** + Addons + `rsinfinitybooster:infinity_card`, **Ender IO** machines/conduits, **Industrial Foregoing** frames/machines, **LaserIO**, **HNN**, **Productive Bees**, **Occultism**, **Malum**, **Forbidden & Arcanus** (Hephaestus Forge/Pedestal/Flight Orb), **Botania** Alfheim Portal, **Enigmatic Legacy** curated T3 rings/axe, `wom:netherite_*` & legendary weapons.
- `#synota:tier_4_locked` (`data/synota/tags/items/tier_4_locked.json`) — **Mekanism** core/MekaSuit, **IF** Supreme frame & Infinity gear, `rsinfinitybooster:dimension_card`, `enderio:end_steel_ingot`, **Botania** Gaia Pylon/Ingot, **F&A** Eternal Stella/Dark Nether Star, Iron's Netherite/Dragonskin books.
- **AStages Chat Bridge (for Agent 2):** Any AStages system/actionbar message starting with `✖ Locked:` or containing `Portal is sealed` is automatically promoted into an animated `LOCKED` Toast or `DANGER_WARNING` Portal Sealed Banner (with optional raw-chat deduplication).

### Non-X-Ray Disguised Locked-Ore Break Hints (`LockedContentHandler`)
- `#synota:tier_1_ores` (`data/synota/tags/blocks/tier_1_ores.json`) — Iron, Tin, Silver, Lead (stone + deepslate).
- `#synota:tier_2_ores` (`data/synota/tags/blocks/tier_2_ores.json`) — Diamond, Emerald, Nickel, Aether `ambrosium_ore` / `zanite_ore` / `gravitite_ore`.
- `#synota:tier_3_ores` (`data/synota/tags/blocks/tier_3_ores.json`) — `ancient_debris`, `tconstruct:cobalt_ore`, `occultism:iesnium_ore`, **Malum** (`soulstone_ore`, `deepslate_soulstone_ore`, `brilliant_stone`, `brilliant_deepslate`, `cthonic_gold_ore`, `blazing_quartz_ore`, `natural_quartz_ore`, `deepslate_quartz_ore`), **F&A** (`arcane_crystal_ore`, `deepslate_arcane_crystal_ore`, `xpetrified_ore`, `stella_arcanum`).
- `#synota:tier_4_ores` (`data/synota/tags/blocks/tier_4_ores.json`) — Mekanism Osmium, Uranium, Fluorite.
- Purely observational (`EventPriority.LOWEST` on `BlockEvent.BreakEvent`, never alters AStages cobblestone drops). Fires a rate-limited (default `45s`) toast *only after* an under-tiered miner actually breaks a disguised ore vein.

---

## 3. Wave 2 Polish, Economy, Co-op & Exploration Systems

- **Global Biome `en_us.json` Translations (Fixes `biome.terralith.*` on Minimap & F3!):**
  - `synota_core` now ships complete client `en_us.json` biome names under `assets/{terralith,tectonic,incendium,nullscape}/lang/en_us.json` (~100 Terralith 2.5 biomes incl. `cave.*` & `cave/*` keys, 26 Tectonic biomes, 8 Incendium biomes, 3 Nullscape biomes), fixing raw translation keys across FTB Chunks, Diorama, F3, Jade, and Waystones.
- **Built-in 1:1 Terraria Coin Resource Pack (`builtin/synota_core_terraria_coins`, Note for Agent 5):**
  - Fixed `TOP`-priority client resource pack shipping pixel-exact 1:1 Terraria coin sprites (`6×6` Copper, `6×7` Silver on `coin_iron`, `6×8` Gold, `7×8` Platinum on `coin_emerald`) plus Silver/Platinum `en_us.json` overrides.
- **Automatic Wallet Coin Condensing & Live Terraria Coin HUD (`WalletCoinCondenser` + `SyncCoinBalancePacket`):**
  - Condenses 100:1 Copper -> Silver -> Gold -> Platinum inside all carried & equipped Lightman's Currency wallets (skipping while `WalletMenu` is open, firing on close/pickup/ticks).
  - Live Coin HUD counter renders actual 1:1 coin icons beneath the Tier Crest: auto-fades in for `5.5s` with `+`/`-` delta on coin changes (`coinHudMode = AUTO`, or `ALWAYS`/`OFF`), and stays visible in Inventory/Container/Market/ATM screens.
- **Expandable Frontier Guild Summary Drawer (`GuildDrawerScreenOverlay`, Zero Extra Keybinds):**
  - Displays on `PauseScreen` and expands cleanly when hovering the top-left Tier Crest on Inventory/Container screens, showing **Next Tier Gate**, **Tech & Magic branch titles + 4-pip bars**, **Synergy status**, **Current Region & Tier safety**, and **Unbanked Risk (`35%` ATM reminder)**.
- **Co-op Teammate Downed Alerts (`CoopDownedAlertHandler`):**
  - Safe zero-dependency PlayerRevive integration alerting nearby teammates in the same dimension with a crisp directional toast (`Teammate Downed: <Name> · 42m NE — Revive before bleedout!`).
- **One-Time Structure & Boss Citadel Discovery Banners (`StructureDiscoveryHandler`):**
  - Valheim-style discovery banners (persisted per-player in NBT) on first entering signature landmarks: Aether Bronze/Silver/Gold Dungeons, all 8 Cataclysm Citadels, Mowzie's/BoMD Boss Lairs, Incendium Fortresses, Ancient Cities, Strongholds, Ocean Monuments, Woodland Mansions, Nether Fortresses, Bastions, and End Cities.

---

## 4. Config Reference (`synota_core-client.toml` & `synota_core-server.toml`)

- **Client Config Keys:** `enableBiomeBanners`, `enableMilestoneFanfare`, `enableTierCrestHud`, `enableGuildSummaryDrawer`, `coinHudMode` (`AUTO` / `ALWAYS` / `OFF`), `enableToasts`, `enableLockedItemHud`, `suppressDuplicateLockChat`, `enableTitleWatermark`, `enableHudSounds`, `enableDangerBiomeSound`, `hudSoundVolume`, `biomeBannerDurationSeconds`, `biomeBannerYOffset`, `biomeReannounceCooldownSeconds`, `suppressMinorRiverBanners`, `tierCrestPosition` (`TOP_LEFT` / `BOTTOM_LEFT` / `TOP_RIGHT` / `BOTTOM_RIGHT`), `tierCrestXOffset`, `tierCrestYOffset`, `maxVisibleToasts`.
- **Server Config Keys:** `enableSelectiveDeathStakes`, `unbankedCoinLossPercent`, `guildRecoveryFeePercent`, `dropLostCoinsPhysically`, `glowScatteredCoins`, `riskWalletCoins`, `keepWalletsSoulbound`, `protectSoulboundItems`, `sendRespawnStakesReport`, `enableWalletAutoCondense`, `enableLockedOreBreakFeedback`, `lockedOreHintCooldownSeconds`, `enableStructureDiscoveryBanners`, `enableCoopDownedAlerts`, `coopDownedAlertRadius`, `customBiomeTierOverrides` (supports exact `ns:path=tier` and wildcard `ns:*=tier`).
