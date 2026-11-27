# Handoff from Agent 1 (`synota_core` · `feat/synota-core`)

> **Mod Version:** `1.0.0` (`pack/mods/synota_core-1.0.0.jar`, Wave 6 — complete canonical Tier 1–5 armor & weapon lock tags from `docs/GEAR_TIER_BALANCE.md` + Epic Fight Battle Mode-safe server-side combat, use, and armor-slot hard enforcement)
> **Compatibility:** 100% backwards-compatible with all existing `/synota` commands in [`docs/PROGRESSION_CONTRACT.md`](../PROGRESSION_CONTRACT.md). Zero hard mod dependencies (optional Lightman's Currency, Curios & PlayerRevive hooks use cached fail-safe reflection + NBT fallback).

---

## Wave 6 — Complete Gear Tier Lock Tags & Epic Fight-Safe Hard Enforcement

1. **[P0] Canonical Tier 1–5 Item Lock Tags (`data/synota/tags/items/tier_{1..5}_locked.json`):**
   - Populated all 5 canonical item tags directly from [`docs/GEAR_TIER_BALANCE.md`](../GEAR_TIER_BALANCE.md) (**1,061 unique entries** across Tiers 1–5, all with `"required": false`, zero duplicates across tiers, zero Tier 0 starter gear, and zero excluded cosmetics):
     - `#synota:tier_1_locked`: `149` entries (`132` canonical Tier 1 armor/weapons + stations/tools)
     - `#synota:tier_2_locked`: `343` entries (`269` canonical Tier 2 armor/weapons + stations/machines/tools)
     - `#synota:tier_3_locked`: `313` entries (`203` canonical Tier 3 armor/weapons/tools + stations/machines)
     - `#synota:tier_4_locked`: `249` entries (`146` canonical Tier 4 armor/weapons + Mekanism/endgame stations)
     - `#synota:tier_5_locked` *(NEW!)*: `7` explicit Terramity Pinnacle/Prismatic entries (`prismatic_gauntlet`, `divergency_gauntlet`, `black_hole_bomb`, `profanum`, `black_matter`, `prismatic_jewel`, `antiprism`) plus a runtime fallback in `LockedContentHandler` catching any `terramity:*` non-ore item matching `profan` / `black_matter` / `black_hole` / `antiprism` / `prismatic`.
   - Added `TIER_5_LOCKED_ITEMS` (`synota:tier_5_locked`) in `LockedContentHandler.java` and updated `getRequiredTierForItem(ItemStack)` to resolve Tiers `5 → 4 → 3 → 2 → 1` (automatically driving `SynotaHudOverlays.renderLockedItemPill` and `LockedFeedbackClientHandler` tooltips for Tiers 1–5 while staying silent in Creative/Spectator).
2. **[P0] Hard Server-Side Combat, Use & Armor-Slot Enforcement (`LockedContentHandler.java`):**
   - Applies strictly to non-Creative, non-Spectator `ServerPlayer`s whose `ProgressionSyncHandler.getPartyTier(player) < requiredTier`:
     - **Vanilla + Epic Fight Battle Mode Combat Lock (`AttackEntityEvent` & `LivingAttackEvent` at `EventPriority.HIGHEST`):** Cancels direct melee swings, Epic Fight Battle Mode attacks/skills, offhand dual-wield weapon strikes, and projectiles fired while holding a locked weapon (`0` damage dealt; passive indirect DoTs/Thorns unaffected) + throttled `1.5s` `ShowToastPacket.Kind.LOCKED` toast & lock pulse sound.
     - **Item Use / Firearm / Bow / Staff / Right-Click Equip Lock (`PlayerInteractEvent.RightClickItem`, `RightClickBlock`, `EntityInteract` at `EventPriority.HIGHEST`):** Cancels locked item activation and right-click armor equipping while preserving non-sneaking container/chest/table/door/waystone opening (`setUseItem(DENY)` only on interactive blocks) so players can safely stash locked loot.
     - **Lossless Armor Slot Hard Lock (`LivingEquipmentChangeEvent` at `HIGHEST`, plus `PlayerLoggedInEvent` & `PlayerRespawnEvent` at `LOWEST`):** Immediately bounces any locked armor out of `HEAD`/`CHEST`/`LEGS`/`FEET` back into the player's inventory (or drops at feet if full — **never deletes items**), syncs container slots via `broadcastChanges()`, and sends a throttled `1.5s` lock toast.
   - Added client-side `AttackEntityEvent` pill pulse in `LockedFeedbackClientHandler.java` for instant hotbar visual feedback.

---

## 0. Wave 5 Polish & Expansion Awareness Summary

1. **[P0] Eliminated Duplicate Top-Left Tier Crest on Inventory, Chests & Pause (`SynotaHudOverlays.java`):**
   - Added `isNonChatScreenOpen(mc)` guard (`mc.screen != null && !(mc.screen instanceof ChatScreen)`) to `renderTierCrest`, `renderCoinHud`, and `renderLockedItemPill`.
   - `GuildDrawerScreenOverlay` is now the **sole** renderer on `PauseScreen` and `AbstractContainerScreen<?>` (Inventory, Creative Inventory, Chests, Crafting Tables, Wallets, Market), keeping the top-left cleanly below FTB Library's sidebar buttons (`y >= 66`) and strictly clear of Pause buttons with zero duplicate crests. Live HUD elements remain visible when `ChatScreen` is open.
2. **[P1] Wave 4b Dimension & Biome Classification (`BiomeTierResolver.java`):**
   - **Dimensions:** `deeperdarker:otherside` → **Tier III** (dedicated Sculk cyan/teal/slate palettes for `echoing_forest`, `blooming_caverns`, `overcast_columns`, `deeplands` + `ABYSSAL_VOID` / `CRYSTAL_VOID` audio cues); `bloodmagic:dungeon` → **Tier IV** (Demon Realm crimson palette + `SOUL_NETHER` audio cue).
   - **Namespaces & Overworld Expansion Biomes:** Explicit tier & presentation support for `deeperdarker:*` (Tier III), `bloodmagic:*` (Tier IV), `ars_elemental:*` (`blazing/cascading/flashing/flourishing_forest`, Tier I with element-matched palettes), `hexerei:willow_swamp` (Tier I Witchwood Marsh palette), plus enriched Aether themes (`frosted_forests`, `yagroot_swamp`, `luminescent_forest`, `aerglow_forest`, `cloudcaps`) and expanded Tier I/II keywords (`glacier`, `howling_peaks`, `dead_sea`, `wetland`, `outback`, `chaparral`, `rainforest`, `ridge`, `witch`, `enchanted`, `black_forest`) so `biomeswevegone:*` biomes map smoothly while keeping peaceful Homestead meadows/groves/prairies in Tier 0.
   - **Clean Region Tags (`formatRegionSource`):** Maps `biomeswevegone` → `Overworld`, `deeperdarker` → `The Otherside`, `bloodmagic` → `Demon Realm`, `ars_elemental` → `Arcane Wilds`, `hexerei` → `Witchwood`, and `deep_aether`/`aether_redux` → `The Aether`.
3. **[P1] Wave 4b Structure Discovery Banners & Expansion Ores (`StructureDiscoveryHandler.java`, `tier_2_ores.json`, `tier_4_ores.json`):**
   - Added 13 verified Wave 4b landmarks: `deep_aether:brass_dungeon` (T2), `deeperdarker:ancient_temple` (T3), `hexerei:{baba_yaga_hut,dark_coven,nature_coven}` (T1–T2), `ars_elemental:starbuncle_shrine` (T1), and 7 major `nova_structures:*` dungeons (`illager_manor`, `undead_crypt`, `witch_villa`, `stray_fort`, `ruin_town`, `donjon`, `conduit_ruin`, T1–T2).
   - Added `deep_aether:skyjade_ore` and `aether_redux:veridium_ore` to `tier_2_ores.json` and `bloodmagic:dungeon_ore` to `tier_4_ores.json`.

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
- **Locked Items (`#synota:tier_1_locked` .. `#synota:tier_5_locked`):** **1,061 unique items** aligned 1:1 with `docs/GEAR_TIER_BALANCE.md` covering every Tier 1–5 armor piece & weapon (Vanilla, Epic Fight, WoM, Tinkers, Farmer's/Aether/My Nether's/End's Delight, Aether, Deep Aether, Aether Redux, Ars Nouveau, Ars Elemental, Iron's Spells, Hexerei, Mowzie's Mobs, BoMD, Botania, Malum, Occultism, Forbidden & Arcanus, Blood Magic, Deeper & Darker, Cataclysm, Enigmatic Legacy, Terramity, Skarrier Mobs, Mekanism + Tools, Ender IO, Industrial Foregoing) plus tier-gated stations/machines, enforced server-side in `LockedContentHandler` (Epic Fight Battle Mode safe).
- **Locked Ores (`#synota:tier_1_ores` .. `#synota:tier_4_ores`):** Non-X-ray post-break hints covering Vanilla, Thermal, Aether, Deep Aether (`skyjade_ore`), Aether Redux (`veridium_ore`), Tinkers Cobalt, Occultism, Malum (8), F&A (4), Terramity (18), Skarrier Mobs (8), Mekanism (6), and Blood Magic (`dungeon_ore`).
- **Structure Discovery (`StructureDiscoveryHandler`):** One-time Valheim-style discovery banners for Aether & Deep Aether Dungeons (`brass_dungeon`), Deeper & Darker (`ancient_temple`), Hexerei (`baba_yaga_hut`, `dark_coven`, `nature_coven`), Ars Elemental (`starbuncle_shrine`), 7 Dungeons & Taverns landmarks (`nova_structures:*`), all 8 Cataclysm Citadels, Mowzie's/BoMD Boss Lairs, Incendium Fortresses, 12 Terramity dungeons/citadels, 2 Skarrier Mobs boss lairs, and Vanilla/YUNG's landmarks.
- **Global Biome `en_us.json` Translations:** Ships complete `assets/{terralith,tectonic,incendium,nullscape}/lang/en_us.json` biome names.
