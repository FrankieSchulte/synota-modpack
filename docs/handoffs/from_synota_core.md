# Handoff from Agent 1 (`synota_core` · `feat/synota-core`)

> **Mod Version:** `1.0.0` (`pack/mods/synota_core-1.0.0.jar`, Wave 4 final polish — even-width 6×8 Platinum & 6×6 Silver coins, Terramity-style art overhaul for all 23 `synota:*` items, Wallet Auto Pick-Up / Break Down / Live In-Wallet Condensing, Pause & Inventory UI clearance, Phase 4 Mekanism tag sync)
> **Compatibility:** 100% backwards-compatible with all existing `/synota` commands in [`docs/PROGRESSION_CONTRACT.md`](../PROGRESSION_CONTRACT.md). Zero hard mod dependencies (optional Lightman's Currency, Curios & PlayerRevive hooks use cached fail-safe reflection + NBT fallback).

---

## 1. Wave 4 Final Polish Summary

1. **Coin, Wallet & Custom Item Art Overhaul (`resourcepacks/synota_terraria_coins/` & `assets/synota_core/textures/item/`):**
   - **Coins & Empty Slot (`assets/lightmanscurrency/textures/item/`):**
     - Shrunk `coin_iron.png` (Silver Coin) from `6×7` to **`6×6`** (`x=5..10, y=5..10`) to match `coin_copper.png`.
     - Thinned `coin_emerald.png` (Platinum Coin) from odd `7×8` to even **`6×8`** (`x=5..10, y=4..11`) so all 4 coins + `empty_coin_slot.png` share identical even horizontal centering (`x=5..10`) with zero inventory offset.
     - Added **`empty_coin_slot.png`**: subtle muted-gray `6×6` circular coin silhouette (`x=5..10, y=5..10`) replacing Lightman's square `¢` placeholder inside empty wallet/coin slots.
   - **Terramity-Style Overhaul for All 23 `synota:*` Progression Items:**
     - **6 Medieval Tavern Rolled Scrolls** (`guild_charter`, `guild_respec_scroll`, `guild_catchup_t1..t4`): diagonal rolled parchment cylinders with curled scroll ends, fluttering ribbon tails, gleaming wax/gem clasps, and distinct center bindings (Royal Crimson, Emerald-Teal, Forge Amber, Aether Sky-Blue, Blazing Scarlet-Orange, Void Amethyst).
     - **2 Gilded Mastery Tomes** (`skill_tome_minor`, `skill_tome_major`): centered emerald-teal and royal-amethyst gold-trimmed grimoires.
     - **9 Guild & Branch Seals** (`guild_initiation_seal`, `tech_proof_t1..t4`, `magic_proof_t1..t4`): symmetric crests, gears, circuits, and astral star sigils.
     - **6 Boss Trophies & Apex Relic** (`frontier_boss_trophy`, `sun_spirit_trophy`, `nether_lord_trophy`, `void_guardian_trophy`, `apex_guild_trophy`, `convergence_catalyst`): Winged Guardian Helm, Solar Crown, Ignitium Horned Crown, Levitating Void Monolith, Twin-Handled Victory Cup, and Gear-Cradled Magitech Catalyst.
     - **KubeJS Override Architecture (Zero `pack/kubejs/**` Edits):** Ships `assets/synota/models/item/<id>.json` in `synota_core`'s fixed-TOP built-in pack (`builtin/synota_core_terraria_coins`) pointing `layer0` to `synota_core:item/custom_<id>` (in `synota_core`'s own namespace, unshadowable by KubeJS's high-priority disk `kubejs/assets/synota/textures/item/`), plus matching PNGs in `assets/synota/textures/item/<id>.png`. Covers all 23 items including the 5 Phase 4 items that previously had no PNGs in `pack/kubejs/assets/`. Agent 5 may optionally prune the 18 legacy PNGs in `pack/kubejs/assets/synota/textures/item/` in a future cleanup pass.
2. **Unified Wallet Auto-Convert, Auto Pick-Up Toggle & Lossless Break Down (`WalletCoinCondenser`, `LightmansWalletBridge`, `WalletScreenButtons`, `WalletActionPacket`, `SyncWalletUiPacket`):**
   - **Live In-Wallet 100:1 Auto-Convert:** Condenses `Copper → Silver → Gold → Platinum` inside all wallet tiers (starting from Basic Leather Wallet) immediately on deposit/pickup — **including live while `WalletMenu` is open**, syncing slots via `broadcastChanges()`.
   - **Pickup-Only Loose Coin Condensation:** Ground coin pickups (`EntityItemPickupEvent`) route straight into the equipped wallet when **`Auto Pick-Up: ON`** (default `true`, stored on wallet NBT `synota_auto_pickup`) and condense 100:1 on arrival. When `Auto Pick-Up` is `OFF` (or no wallet is equipped), ground pickups condense 100:1 once on pickup — **never re-converting coins sitting in main player inventory** (so players can freely hold >100 coins in inventory after breaking down or withdrawing).
   - **Injected `WalletScreen` Buttons (`WalletScreenButtons`):**
     - **`Auto Pick-Up: ON` / `OFF`:** Persists `synota_auto_pickup` on the wallet NBT via C2S `WalletActionPacket` + S2C `SyncWalletUiPacket` across all wallet tiers.
     - **`Break Down`:** Losslessly splits `1` coin into exact `100` (`64 + 36`) lower-tier coins inside the wallet (overflowing safely into player inventory if full). Click splits the lowest breakable tier (`1 Silver → 100 Copper`, else Gold, else Platinum); **Shift+Click** splits the highest breakable tier. Automatically suppresses re-condensation for that wallet until fresh coins are deposited!
3. **Pause & Inventory Screen Clearance (`GuildDrawerScreenOverlay` & `SynotaHudOverlays`):**
   - **`PauseScreen`:** Dynamically measures `(screen.width - 208) / 2 - 14` left of centered Pause buttons — clamps width or collapses to compact hover-only mode whenever `availW < 160` so `"Back to Game"` and Pause buttons are never clipped at any window width or GUI scale.
   - **`AbstractContainerScreen` (Inventory / Market / Chest / Wallet):** Scans top-left widgets with a safe baseline floor (`y >= 66`) cleanly below FTB Library's top-left sidebar buttons (`y = 0..60`), and clamps/scales header & hover drawer strictly left of `getGuiLeft() - 6` (skipping cleanly if `availW < 76`).
   - **Inline Terraria Coin Sprites Everywhere:** Live Coin Pill, +/- delta float, Death Stakes Toast, and Guild Drawer Unbanked Risk readout all render crisp miniature 1:1 coin sprites with **zero redundant `c`/`s`/`g`/`p` suffix letters**.
4. **Phase 4 Mekanism Tag Sync (`tier_4_locked.json` & `tier_4_ores.json`):**
   - Synced all JAR-verified Mekanism machines, QIO logistics, endgame gear, Mekanism Generators/Reactors, and Tier 4 Mekanism Tools (`osmium`, `refined_obsidian`, `refined_glowstone`) from `from_mod_integration.md` §13 into `tier_4_locked.json` (and confirmed all 6 Mekanism ores in `tier_4_ores.json`).

---

## 2. `/synota` Command Bridge (All Backwards-Compatible)

| Command | Status | Description |
| :--- | :--- | :--- |
| `/synota sync <players> <partyTier 0..5> [techTier 0..4] [magicTier 0..4]` | Existing | Syncs Party / Tech / Magic HUD tiers & server biome overrides. |
| `/synota branch <players> <tech\|magic> <tier 0..4>` | Existing | Updates personal Tech or Magic branch pips (`I`–`IV`) and Magitech Synergy indicator. |
| `/synota banner <players> <milestone\|boss\|warning\|biome> <tier 0..5> <Title \| Subtitle>` | Upgraded | `biome` routes through the Valheim Biome Banner; `milestone`/`boss`/`warning` play staggered animations & rhythmic chords. |
| `/synota toast <players> <info\|unlock\|locked\|death> <Title \| Subtitle>` | Upgraded | Multi-line auto-wrapped subtitles, inline Terraria coin sprites for `death` toasts, continuous closed-perimeter border shimmer, spring glide, and active deduplication. |
| `/synota convergence <player> [Title \| Subtitle]` | Ready (Phase 4) | Triggers the Tier V Magitech Convergence in-world spectacle (3s twin Tech/Magic helixes, visual-only lightning climax, prismatic burst, harmonic swell, server-wide Tier V banner). |
| `/synota preview [all\|biome\|milestone\|boss\|danger\|toast\|locked\|death\|convergence]` | Extended | Previews any HUD banner, toast, or the Convergence spectacle locally. |
| `/synota status [player]` | Available | Prints Party/Tech/Magic tiers, Synergy, current biome classification, total carried unbanked coins, and equipped wallet status. |
| `/synota resync [players]` | Available | Force-pushes server progression & `customBiomeTierOverrides` to target/all online players. |

---

## 3. Data-Driven Tags & Network Protocol

- **Network Protocol:** `SynotaNetwork` protocol version bumped to `"3"` (added `WalletActionPacket` C2S and `SyncWalletUiPacket` S2C).
- **Soulbound (`#synota:soulbound`):** Includes all Phase 1–4 reserved trophies/relics (`guild_charter`, `convergence_catalyst`, `guild_initiation_seal`, `frontier_boss_trophy`, `sun_spirit_trophy`, `nether_lord_trophy`, `void_guardian_trophy`, `apex_guild_trophy`), `{synota_soulbound: 1b}` NBT, Soulbound enchants, and all `lightmanscurrency:wallet_*` (carried & equipped).
- **Locked Items (`#synota:tier_1_locked` .. `#synota:tier_4_locked`):** Covers Vanilla, Tinkers, Iron's Spells, Ars Nouveau, Waystones, Aether, Thermal, Mob Grinding Utils, Pipez, Botania, Refined Storage + Addons, Ender IO, Industrial Foregoing, LaserIO, HNN, Productive Bees, Occultism, Malum, Forbidden & Arcanus, Cataclysm, Enigmatic Legacy, Weapons of Miracles, Terramity, Skarrier Mobs, and full Phase 4 Mekanism + Generators + Tools.
- **Locked Ores (`#synota:tier_1_ores` .. `#synota:tier_4_ores`):** Non-X-ray post-break hints covering Vanilla, Thermal, Aether, Tinkers Cobalt, Occultism, Malum (8), F&A (4), Terramity (18), Skarrier Mobs (8), and Mekanism (6).
- **Structure Discovery (`StructureDiscoveryHandler`):** One-time Valheim-style discovery banners for Aether Dungeons, all 8 Cataclysm Citadels, Mowzie's/BoMD Boss Lairs, Incendium Fortresses, 12 Terramity dungeons/citadels, 2 Skarrier Mobs boss lairs, and Vanilla/YUNG's landmarks.
- **Global Biome `en_us.json` Translations:** Ships complete `assets/{terralith,tectonic,incendium,nullscape}/lang/en_us.json` biome names.
