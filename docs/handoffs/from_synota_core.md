# Handoff from Agent 1 (`synota_core` · `feat/synota-core`)

> **Mod Version:** `1.0.0` (`pack/mods/synota_core-1.0.0.jar`)
> **Compatibility:** 100% backwards-compatible with all existing `/synota` commands in [`docs/PROGRESSION_CONTRACT.md`](../PROGRESSION_CONTRACT.md). Zero hard mod dependencies (optional Lightman's Currency & Curios integration uses safe runtime reflection + NBT fallback).

---

## 1. `/synota` Command Bridge (All Backwards-Compatible + New Extensions)

All subcommands now provide Brigadier tab-completion suggestions for branch, banner style, toast kind, and preview mode.

| Command | Status | Description |
| :--- | :--- | :--- |
| `/synota sync <players> <partyTier 0..5> [techTier 0..4] [magicTier 0..4]` | Existing | Syncs Party / Tech / Magic HUD tiers & server biome overrides (tier increases trigger a celebratory Tier Crest flash). |
| `/synota branch <players> <tech\|magic> <tier 0..4>` | Existing | Updates personal Tech or Magic branch pips (`I`–`IV`) and Magitech Synergy indicator on the Tier Crest. |
| `/synota banner <players> <milestone\|boss\|warning\|biome> <tier 0..5> <Title \| Subtitle>` | Upgraded | `biome` now routes cleanly through the Valheim Biome Banner renderer (feathered veil + biome audio); `milestone`, `boss`, and `warning` play staggered animations & rhythmic multi-note audio chords. |
| `/synota toast <players> <info\|unlock\|locked\|death> <Title \| Subtitle>` | Upgraded | Multi-line auto-wrapped subtitles (no box overflow), smooth vertical spring glide, and active deduplication for `locked`/`info` toasts. |
| `/synota preview [all\|biome\|milestone\|boss\|danger\|toast\|locked\|death]` | Extended | No-arg `/synota preview` still works; optional `mode` argument lets devs test any banner, biome style, or toast individually. |
| `/synota status [player]` | **New** | Prints player's Party/Tech/Magic tiers, Synergy state, current biome ID + resolved Frontier Tier/Region/Theme + `[SAFE]`/`[DANGER]`, total unbanked carried Terraria coins (loose + wallets), and equipped wallet slot status. |
| `/synota resync [players]` | **New** | Force-pushes server progression & `customBiomeTierOverrides` to target players (or all online players if omitted). Also triggers automatically on server config reload. |

---

## 2. Data-Driven Tags Available to Agents 2 & 4

All tags use `"required": false` entries and can be extended cleanly via KubeJS/datapacks without recompiling `synota_core`:

### Soulbound Preservation (`DeathStakesHandler`)
- `#synota:soulbound` (`data/synota/tags/items/soulbound.json`)
  - Includes all existing + Phase 3–4 reserved trophies: `synota:guild_charter`, `synota:convergence_catalyst`, `synota:guild_initiation_seal`, `synota:frontier_boss_trophy`, `synota:sun_spirit_trophy`, `synota:nether_lord_trophy`, `synota:void_guardian_trophy`, `synota:apex_guild_trophy`.
  - Any item with NBT `{synota_soulbound: 1b}` or any enchantment whose path contains `soulbound` is also preserved.
  - **Lightman's Currency Wallets (`lightmanscurrency:wallet_*`)** are now soulbound by default (`keepWalletsSoulbound = true`) whether carried in inventory OR equipped in the wallet/Curios slot (re-equipped directly back into the wallet slot on respawn!). Unbanked coins inside wallets still respect `unbankedCoinLossPercent` with exact Terraria 100:1 change-making.

### Proactive Held-Item Lock HUD Pill & Tooltips (`LockedContentHandler` / `LockedFeedbackClientHandler`)
- `#synota:tier_1_locked` (`data/synota/tags/items/tier_1_locked.json`)
- `#synota:tier_2_locked` (`data/synota/tags/items/tier_2_locked.json`)
- `#synota:tier_3_locked` (`data/synota/tags/items/tier_3_locked.json`)
- `#synota:tier_4_locked` (`data/synota/tags/items/tier_4_locked.json`)
  - Holding any tagged item while below that Party Tier displays a compact crimson-and-obsidian lock pill above the hotbar (and a Frontier lock tooltip line if AStages hasn't already added one).
  - **AStages Chat Bridge (for Agent 2):** Any AStages system/actionbar message starting with `✖ Locked:` or containing `Portal is sealed` is automatically promoted to an animated `LOCKED` Toast or `DANGER_WARNING` Portal Sealed Banner (with optional duplicate-chat suppression), so newly gated Phase 3–4 items & portals get full HUD feedback even before adding them to tags.

### Non-X-Ray Disguised Locked-Ore Break Hints (`LockedContentHandler`)
- `#synota:tier_1_ores` (`data/synota/tags/blocks/tier_1_ores.json`) — Iron, Tin, Silver, Lead (stone + deepslate)
- `#synota:tier_2_ores` (`data/synota/tags/blocks/tier_2_ores.json`) — Diamond, Emerald, Nickel, Aether Ambrosium/Zanite/Gravitite
- `#synota:tier_3_ores` (`data/synota/tags/blocks/tier_3_ores.json`) — Ancient Debris, Cobalt, Iesnium, Arcane Crystal, Soulstone
- `#synota:tier_4_ores` (`data/synota/tags/blocks/tier_4_ores.json`) — Mekanism Osmium, Uranium, Fluorite
  - Purely observational (`EventPriority.LOWEST` on `BlockEvent.BreakEvent`, never alters AStages cobblestone drops). Fires a rate-limited (default `45s`) toast *only after* an under-tiered miner actually breaks a disguised ore vein.

---

## 3. Economy, Wallet Auto-Condenser & 1:1 Terraria Coin Sprites (Notes for Agents 3 & 5)

- **Automatic Wallet Coin Condensing (`WalletCoinCondenser`):**
  - Automatically condenses the 4-tier Terraria 100:1 chain (`coin_copper` -> `coin_iron` [Silver] -> `coin_gold` [Gold] -> `coin_emerald` [Platinum]) inside **all carried & equipped Lightman's Currency wallets** (including Leather & Copper starter wallets that lack Lightman's built-in auto-convert toggle).
  - Safely pauses while a `WalletMenu` GUI is open and triggers immediately upon `PlayerContainerEvent.Close`, coin pickup, and periodic server ticks (`enableWalletAutoCondense = true`).
- **Built-in 1:1 Terraria Coin Resource Pack (`builtin/synota_core_terraria_coins`, Note for Agent 5):**
  - `synota_core` registers an always-on, fixed `TOP`-priority client built-in resource pack (`resourcepacks/synota_terraria_coins`) shipping pixel-exact 1:1 Terraria coin sprites (`6×6` Copper, `6×7` Silver on `coin_iron`, `6×8` Gold, `7×8` Platinum on `coin_emerald`) plus Silver/Platinum `en_us.json` overrides.
  - Because it loads at fixed TOP priority, it automatically supersedes legacy `pack/kubejs/assets/lightmanscurrency/textures/item/coin_*.png` without requiring `synota_core` to touch `pack/kubejs/**`. Agent 5 / Integrator may optionally clean up those legacy duplicate PNGs later.

---

## 4. Tier 2–4 Biome Classification & Config Options

- **Expanded `BiomeTierResolver`:** Dedicated palettes, region labels, lore flavors, and sound profiles for **The Aether** (Tier II + addon biomes), **Incendium** (all 8 Nether biomes + vanilla Nether, Tier III), **Nullscape** (all 3 End biomes + vanilla End, Tier IV), and **Terralith / Tectonic** Overworld (fixing `thermal_caves`, `mantle_caves`, `icy_cliff`, etc.).
- **Wildcard Server Overrides:** `customBiomeTierOverrides` now supports both exact (`terralith:volcanic_crater=2`) and wildcard (`some_mod:*=3`) rules, live-reloaded to online clients on config reload.
- **New Client Config Keys (`synota_core-client.toml`):** `enableToasts`, `enableLockedItemHud`, `suppressDuplicateLockChat`, `enableDangerBiomeSound`, `hudSoundVolume`, `biomeReannounceCooldownSeconds`, `suppressMinorRiverBanners`, `tierCrestPosition` (`TOP_LEFT` / `BOTTOM_LEFT` / `TOP_RIGHT` / `BOTTOM_RIGHT`), `tierCrestXOffset`, `tierCrestYOffset`, `maxVisibleToasts`.
- **New Server Config Keys (`synota_core-server.toml`):** `glowScatteredCoins`, `riskWalletCoins`, `keepWalletsSoulbound`, `enableWalletAutoCondense`, `enableLockedOreBreakFeedback`, `lockedOreHintCooldownSeconds`.
