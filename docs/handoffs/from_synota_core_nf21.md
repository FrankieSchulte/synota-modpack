# Agent 1 (`synota_core`) — NeoForge 1.21.1 Migration Handoff

- **Branch:** `nf21/synota-core` (rebased onto `neoforge-1.21.1` / `9e1fde3`)
- **Target Stack:** Minecraft `1.21.1` · NeoForge `21.1.268` (`versionRange="[21.1,)"`) · ModDevGradle `2.0.107` · Java `21` (bytecode major `65`)
- **Artifact:** `pack/mods/synota_core-1.0.0.jar` (309 entries, 144 classes, 54 validated JSON/mcmeta files, **0 errors, 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`, **0 `net/minecraftforge/` references**)

---

## 1. Build System, Metadata & Resource Pack Migration

- **Gradle / ModDevGradle:**
  - Migrated `companion-mod/build.gradle` from ForgeGradle 6 (`reobfJar`) to `net.neoforged.moddev` `2.0.107` with `java.toolchain.languageVersion = JavaLanguageVersion.of(21)`.
  - Updated `companion-mod/settings.gradle` to NeoForge Maven (`https://maven.neoforged.net/releases`) + `foojay-resolver-convention` `0.8.0` (auto-provisions Temurin JDK 21).
  - Updated `companion-mod/gradle.properties` to `minecraft_version=1.21.1`, `neo_version=21.1.268`, `loader_version_range=[4,)`.
- **Metadata & Pack Formats:**
  - Replaced `META-INF/mods.toml` with `META-INF/neoforge.mods.toml` (`modId="neoforge"`, `type="required"`, `versionRange="[21.1,)"`, `minecraft="[1.21.1,1.22)"`).
  - Updated `companion-mod/src/main/resources/pack.mcmeta` and `resourcepacks/synota_terraria_coins/pack.mcmeta` to `"pack_format": 34`.
  - Ported `BuiltinPackRegistrar` to MC 1.21.1 `PackLocationInfo` + `PackSelectionConfig` + `PathPackResources.PathResourcesSupplier` + `Pack.readMetaAndCreate(...)` at fixed `TOP` priority.
- **Entrypoints:**
  - `SynotaCore(IEventBus modBus, ModContainer modContainer)` registers attachments, configs (`ModConfigSpec`), payload handlers, and server/game listeners on `NeoForge.EVENT_BUS`.
  - Dedicated `@Mod(value = SynotaCore.MOD_ID, dist = Dist.CLIENT)` entrypoint `SynotaCoreClient` replaces Forge 1.20.1 `DistExecutor`.

---

## 2. NeoForge 1.21.1 Data Attachments (`com.synota.core.attachment.SynotaAttachments`)

All persistent player state was migrated from raw `Player.getPersistentData()` to typed NeoForge Data Attachments with `.copyOnDeath()` (eliminating manual `PlayerEvent.Clone` copying) AND one-time transparent migration from legacy Forge 1.20.1 NBT keys on first read:

| Attachment ID | Java Type | Legacy Key Migrated | Purpose |
|---|---|---|---|
| `synota_core:progression` | `SynotaAttachments.ProgressionData` | `synota_core_progress` | Party Tier (`0..5`), Tech Tier (`0..4`), Magic Tier (`0..4`) |
| `synota_core:skill_data` | `PlayerSkillData` | `synota_roguelike_skills` | Roguelike Combat Mastery levels, XP, perk ranks, level history, pending drafts, reroll points, Undying Resolve cooldown |
| `synota_core:discovered_structures` | `CompoundTag` | `synota_core_discovered_structures` | Per-player one-time landmark discovery set |
| `synota_core:death_stakes` | `CompoundTag` | `synota_core_death_stakes` | Transient soulbound items + equipped wallet + respawn report (serialized via 1.21.1 `ItemStack.save(HolderLookup.Provider)` / `ItemStack.parseOptional`) |

---

## 3. Networking (`CustomPacketPayload` + `StreamCodec`, Protocol `v2`)

Replaced Forge `SimpleChannel` with NeoForge `RegisterPayloadHandlersEvent` + `PacketDistributor` (`SynotaNetwork.PROTOCOL_VERSION = "2"`):

- **S2C (`playToClient`):**
  - `synota_core:sync_player_progress` (`SyncPlayerProgressPacket`)
  - `synota_core:show_banner` (`ShowBannerPacket`)
  - `synota_core:show_toast` (`ShowToastPacket`)
  - `synota_core:sync_coin_balance` (`SyncCoinBalancePacket`)
  - `synota_core:sync_wallet_ui` (`SyncWalletUiPacket`)
  - `synota_core:sync_skill_state` (`SyncSkillStatePacket`)
- **C2S (`playToServer`):**
  - `synota_core:wallet_action` (`WalletActionPacket`)
  - `synota_core:pick_skill_offer` (`PickSkillOfferPacket`)
  - `synota_core:reroll_level` (`RerollLevelPacket`)

---

## 4. `/synota` Command Contract (100% Preserved for KubeJS & FTB Quests)

All existing `/synota` commands (permission level 2) remain intact with identical syntax:

- `/synota sync <players> <partyTier> [techTier] [magicTier]`
- `/synota branch <players> <tech|magic> <tier>`
- `/synota tier set [players] <0..5>` / `/synota tier get [player]`
- `/synota banner <players> <milestone|boss|warning|biome> <tier> <Title | Subtitle>`
- `/synota toast <players> <info|unlock|locked|death> <Title | Subtitle>`
- `/synota convergence <player> [Title | Subtitle]`
- `/synota preview [all|biome|milestone|boss|danger|toast|locked|death|convergence]`
- `/synota status [player]`
- `/synota resync [players]`
- `/synota skills <status|levelup|addxp|addreroll|respec|reset> ...`

---

## 5. Datapack Tags & Vanilla 1.21 Trial Chambers Support

All datapack tag directories were renamed to MC 1.21.1 singular conventions:

- **Item Tags (`data/synota/tags/item/`):**
  - `soulbound.json`
  - `tier_0.json` .. `tier_5.json` (JEI-searchable tier tooltip tags)
  - `tier_1_locked.json` .. `tier_5_locked.json` (hard server-side combat/use/armor lock tags)
- **Block Tags (`data/synota/tags/block/`):**
  - `tier_1_ores.json` .. `tier_4_ores.json`
- **NEW Data-Driven Structure Tier Tags (`data/synota/tags/worldgen/structure/`):**
  - `tier_1.json`, `tier_2.json`, `tier_3.json`, `tier_4.json`
  - Includes **`minecraft:trial_chambers`** in **`tier_2.json`** (Tier 2 scaling in `StructureTierRegistry` + `BiomeMobScalingHandler`, and one-time `"Trial Chambers · Overworld · Copper Vaults"` discovery banner in `StructureDiscoveryHandler`).
  - Datapacks / KubeJS scripts can append any 1.21.1 modded structure into `#synota:tier_1..4` (`data/synota/tags/worldgen/structure/tier_*.json`) without recompiling Java.
- **Conventional Boss Tags:**
  - `BiomeMobScalingHandler` and `CoopBossLootHandler` now check **`#c:bosses`** (NeoForge 1.21.1 conventional tag) in addition to `#forge:bosses` and curated boss IDs.
- **Item Data Components:**
  - Soulbound marker (`synota_soulbound`), wallet `synota_auto_pickup` toggle, enchantments (`DataComponents.ENCHANTMENTS`), and item attribute modifiers (`ItemAttributeModifierEvent` + `ResourceLocation`-keyed `AttributeModifier`s with `ADD_VALUE` / `ADD_MULTIPLIED_BASE` / `ADD_MULTIPLIED_TOTAL`) are fully migrated to 1.21.1 Data Components.

---

## 6. Graphics Auto-Tuner & Video Settings (`Sodium 0.6+ / Iris / Voxy + Bliss`)

`docs/handoffs/from_visuals_perf_nf21.md` was not yet present during Wave 1, so the Hardware Graphics Auto-Tuner (`HardwareGraphicsPresetManager`) was refactored behind a clean **`GraphicsBackendAdapter`** interface (`com.synota.core.client.graphics.*`):

- `SodiumConfigAdapter` → `config/sodium-options.json` (Sodium 0.6+ JSON, macOS/Apple Silicon safe render-ahead settings)
- `IrisConfigAdapter` → `config/iris.properties` + live `net.irisshaders.iris.Iris` reflection reload (auto-detects installed `Bliss*.zip` / `MakeUp*.zip` in `shaderpacks/`)
- `VoxyConfigAdapter` → `config/voxy-config.json` (**1-file drop-in** for Agent 5's finalized Voxy LOD distance/thread keys once `from_visuals_perf_nf21.md` lands!)
- `ParticularConfigAdapter` → optional `config/particular-common.toml`
- `VideoSettingsSynotaTab` + `GraphicsPresetScreenButton` (replaces `EmbeddiumSynotaTab`) → injects a clean one-click `Synota: Low/Medium/High` preset cycle button on both Sodium 0.6+ (`SodiumOptionsGUI`) and Vanilla `VideoSettingsScreen`.
- `SynotaSettingsMigration` → one-time `synota_nf21_migration_v1.marker` for 1.21.1 defaults.

---

## 7. Optional Mod Compatibility & Disabled/Guarded Hooks

All third-party mod bridges remain 100% reflection-based and fail-safe when a mod is absent:

- **Active & 1.21.1-Adapted:** Iron's Spells (`SpellOnCastEvent`, `SpellDamageEvent`, `SpellHealEvent`, `SpellSummonEvent`, `MagicData`), Ars Nouveau (`SpellCostCalcEvent`, `SpellDamageEvent`, `CapabilityRegistry.getMana` supporting both direct and `Optional` return), Lightman's Currency (`WalletHandler.get`, `WalletItem.getDataWrapper`, `DataComponents.CONTAINER`/`CUSTOM_DATA` fallback), Curios (`Optional<ICuriosItemHandler>`), Epic Fight (`EpicFightCapabilities.getEntityPatch`, `ClientConfig`, direct Mojang-mapped `Entity.setSharedFlag` without SRG), Orbital Railgun + Iris (`DeltaTracker`, direct Mojang-mapped `PostChain.passes`), PlayerRevive (`RenderGuiLayerEvent.Post`), Pufferfish Skills, Eternal Starlight, Atmospherics, Distant Horizons (dormant unless installed), Undertale Death Screen (`DeferredHolder` guard), Productive Bees, FastWorkbench leak guard.
- **Disabled / Cleanly Dormant:**
  - **Retro64 / Mario 64:** `Retro64CameraFix`, `Retro64HeadlessCrashFix`, and SM64 guards in `EpicFightModeEnforcer` / `EpicFightClientTweaks` are gated behind `ModList.get().isLoaded("retro64")` so they have zero runtime cost and zero missing-class risk while remaining trivial to re-enable later.
  - **`ClientModListDisplayTestFix`:** Documented no-op (`IExtensionPoint.DisplayTest` was removed in NeoForge 1.21.1).

---

## 8. Integrator Note — `scripts/build_companion_mod.sh` (Not Edited by Agent 1)

Because `scripts/**` is owned by the Integrator, `scripts/build_companion_mod.sh` was NOT modified on this branch. Please update its JDK detection block from JDK 17 to **JDK 21** (or allow JDK 17/21 launcher JVM while letting Foojay provision JDK 21):

```bash
# Suggested update for scripts/build_companion_mod.sh (NeoForge 1.21.1 requires JDK 21)
for candidate in \
  "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
  "/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
  "$HOME"/.gradle/jdks/*-21-*/Contents/Home \
  "$HOME/Documents/curseforge/minecraft/Install/runtime/java-runtime-delta/mac-os-arm64/java-runtime-delta/jre.bundle/Contents/Home" \
  "$HOME/Documents/curseforge/minecraft/Install/runtime/java-runtime-gamma/mac-os-arm64/java-runtime-gamma/jre.bundle/Contents/Home"; do
  if [[ -x "$candidate/bin/javac" ]]; then
    export JAVA_HOME="$candidate"
    break
  fi
done
```

---

## 9. Wave 4 Update — World Audit Structure Alignment & Full Wave 4 Mod Integration

All Wave 4 mod item/block/structure/gun/accessory IDs and event hooks were audited directly against the exact NeoForge 1.21.1 JARs before editing. Every mod datapack tag entry uses `{"id": "...", "required": false}` with **0 ghost IDs**, **0 cross-tier duplicates**, and **0 stale `nyfsspiders` / Alex's `citadel` / `incendium:reactor` references**.

### Part A — World Audit Structure Tiers, Discovery Banners & Biome Alignment (`world_audit_1201_to_1211.md`)

- **Fixed broken Incendium structure ID:** Replaced `"incendium:reactor"` → **`"incendium:nether_reactor"`** across `data/synota/tags/worldgen/structure/tier_3.json`, `StructureTierRegistry.java`, and `StructureDiscoveryHandler.java`.
- **Resolved `minecraft:ancient_city` Tier Alignment:** Moved `"minecraft:ancient_city"` from `tier_2.json` → **`tier_3.json`** so Ancient Cities match `pack/kubejs/data/synota/tags/worldgen/biome/biome_tier_3.json` (`minecraft:deep_dark`). Updated `BiomeTierResolver.java` accordingly (`deep_dark`, `cave/mantle_caves`, `volcanic_crater`, `volcanic_peaks`, `caldera`, `evilcraft:degraded`, and `eternal_starlight:*` all resolve cleanly to Tier 3 with bespoke Eternal Starlight atmospheric HUD palettes).
- **Added missing progression boss & dungeon structures** across `data/synota/tags/worldgen/structure/tier_1..4.json` (total `14 / 24 / 19 / 11` entries), mirrored 1:1 in `StructureTierRegistry.java` and given Valheim-style discovery banners in `StructureDiscoveryHandler.java` (stripping dropped 1.20.1 `terramity:*` & `skarrier_mobs:*` structures):
  - **Tier 1 (`14`):** `mowziesmobs:wrought_chamber`, `hexerei:dark_coven`, `hexerei:nature_coven`, `irons_spellbooks:evoker_fort`, `irons_spellbooks:pyromancer_tower`, `bosses_of_mass_destruction:void_blossom`, plus existing early frontier structures.
  - **Tier 2 (`24`):** `notenoughtrials:vertical_trial_chambers` (alongside `minecraft:trial_chambers`), `mowziesmobs:{frostmaw_spawn,umvuthana_grove,monastery}`, `hexerei:baba_yaga_hut`, `irons_spellbooks:{catacombs,impaled_icebreaker,mountain_tower}`, `bosses_of_mass_destruction:lich_tower`, `block_factorys_bosses:{yeti_hideout,sandworm_nest}`, `eternal_starlight:{golem_forge,starlight_ruins}`, `scguns:{osgood_lab,trench}`, `ars_additions:ruined_warp_portal`, plus Aether & Deep Aether dungeons.
  - **Tier 3 (`19`):** `minecraft:ancient_city`, `incendium:nether_reactor`, `bosses_of_mass_destruction:gauntlet_arena`, `block_factorys_bosses:{underworld_arena,kraken_arena}`, `eternal_starlight:{cursed_garden,ice_island}`, `irons_spellbooks:citadel`, `scguns:{asgharian_citadel,cog_knight_camp}`, `ars_additions:arcane_library`, plus Cataclysm & Incendium Nether landmarks.
  - **Tier 4 (`11`):** `bosses_of_mass_destruction:obsidilith_arena`, `block_factorys_bosses:dragon_tower`, `cataclysm:acropolis` (verified present), plus Cataclysm & End citadels.

### Part B.1 — Wave 4 Item & Block Ore Tags (1,864 Unique Locked Items, 0 Ghost IDs)

- **Ore Block Tags (`data/synota/tags/block/tier_{1..4}_ores.json`):**
  - `tier_1_ores.json` (`22`): `+4` (`scguns:sulfur_ore`, `deepslate_sulfur_ore`, `phosphorite`, `rich_phosphorite`).
  - `tier_2_ores.json` (`23`): `+2` (`scguns:anthralite_ore`, `deepslate_anthralite_ore`).
  - `tier_3_ores.json` (`27`): `+2` (`scguns:nether_sulfur_ore`, `vehement_coal_ore`).
  - `tier_4_ores.json` (`21`): `+6` (`powah:uraninite_ore{_poor,,_dense}` & `deepslate_uraninite_ore{_poor,,_dense}` defensive fallback).
- **Gear & Tech Lock Tags (`data/synota/tags/item/tier_{1..5}_locked.json`):**
  - `tier_1_locked.json` (`330`, `+154`), `tier_2_locked.json` (`542`, `+202`), `tier_3_locked.json` (`573`, `+260`), `tier_4_locked.json` (`411`, `+153`), `tier_5_locked.json` (`8`).
  - Covers all Wave 4 mods aligned 1:1 with Agent 4's KubeJS wave (`05_compat_wave4_additions.js`):
    - **Scorched Guns Neoforged (`scguns`):** All 141 firearms (`T1` scrap/flintlock/copper → `T2` iron/anthralite/treated brass → `T3` diamond-steel/nether/brass-heavy/Scorched → `T4` plasma/energy/boss firearms), ExoSuit + specialty armor, and gunsmithing stations.
    - **Simply Swords (`simplyswords`):** Iron/Gold/Bronze/Copper archetypes (`T1`), Diamond/Steel/Relic tier (`T2`), Netherite/Runic/Tier-3 Uniques (`T3`), Osmium/Prometheum/Tier-4 Uniques (`T4`).
    - **Powah! (`powah`):** Starter/Basic/Hardened (`T2`), Blazing/Niotic (`T3`), Spirited/Nitro (`T4`) across all 14 machine/battery/cable families.
    - **Cataclysm: Spellbooks (`cataclysm_spellbooks`):** Tier 3 Nether/Ignis/Monstrosity & Tier 4 Void/Abyss/Desert/Harbinger/Scylla spellbooks, weapons, staves & armor.
    - **Iron's Gems 'n Jewelry (`irons_jewelry`):** Tier 1 crafting stations + ring/necklace (raw gems tagged in `tier_1.json` for Tier 1 badges/Loot Beams without locking pickup).
    - **Reliquary Reincarnations (`reliquary`):** Tier 1–3 relics & Hunter's Handgun.
    - **Ars Additions (`ars_additions`) & Ars Ocultas (`ars_ocultas:altar`):** Tier 1–4 magical utilities/altars.
    - **Apothic Enchanting (`apothic_enchanting`), Flux Networks (`fluxnetworks`), Compact Machines (`compactmachines`), Functional Storage (`functionalstorage`), Torchmaster (`torchmaster`):** Tiered across T1–T4.
    - **Not Enough Trials (`notenoughtrials`):** Secret keys tagged in `tier_2.json`.

### Part B.2 — Weapon Classification, Combat Balance, & Firearm Locks

- **`WeaponClassifier.java`:** Added cached reflection check `isScorchedGun(Item/ItemStack)` (`top.ribs.scguns.item.GunItem`) so all 141 Scorched Guns classify as `PerkSubcategory.RANGED_FIREARMS`; mapped all Simply Swords archetypes & uniques (`MELEE_REACH`, `MELEE_HEAVY`, `MELEE_FAST`, preventing `simplyswords:*` chakrams/spears from misclassifying as `RANGED_THROWN`) and all Cataclysm: Spellbooks weapons/staves/spellbooks.
- **`SkillCombatHandler.java` & `SkillModCompatBridge.java`:** Recognized `scguns` projectiles & beam weapons as `RANGED_FIREARMS` (grenades/bombs → `RANGED_THROWN`) so Roguelike Ranged/Firearms XP and Fateweaver perks apply cleanly; added `cataclysm_spellbooks:disc_driver` to magic implements without intercepting melee spellblades.
- **`CombatBalanceTable.java`, `WeaponDpsCalculator.java`, & `GearBalanceHandler.java`:**
  - Audited all 141 `ScorchedGuns-1.5.jar` gun JSONs & `ProjectileEntity` (which resets `invulnerableTime = 0` and divides `damage` by `projectileAmount`): added cached reflection `resolveScorchedGunProfile(ItemStack)` reading live `GunItem.getModifiedGun(stack)` stats + dynamic per-tier DPS/alpha ceiling scaling (`computeScorchedGunScale`: `T1 12 DPS / 18 alpha`, `T2 16 / 24`, `T3 21.5 / 32`, `T4 28 / 42`), applied live in `GearBalanceHandler.onRangedDamageRebalance` for both projectile and beam hits (leaving balanced guns untouched at `1.0x` and excluding bayonet melee swings).
  - Audited Simply Swords (`ModToolMaterial.RUNIC`/`UNIQUE`): added targeted T3 DPS ceiling trims for the 6 fastest T3 uniques (`bramblethorn`, `molten_edge`, `wickpiercer`, `dreadtide`, `whisperwind`, `magiblade`) and added `MELEE_ABILITIES` entries for iconic Simply Swords uniques & Cataclysm: Spellbooks weapons, plus `reliquary:handgun` ranged profile.
- **`LockedContentHandler.java` & `LockedFeedbackClientHandler.java` (registered in `SynotaCore` / `SynotaCoreClient`):**
  - Because `GunItem.use()` returns `PASS` and firing runs through `C2SMessageShoot`, added reflection-safe `EventPriority.HIGHEST` hooks on **`top.ribs.scguns.event.GunFireEvent$Pre`**: server cancels firing & sends locked toast BEFORE ammo consumption or projectile spawn; client cancels local recoil/sound desync & pulses the hotbar Lock Pill.

### Part B.3 — Loot Beams: Refork (`3.4.7`) Verification

- Verified against Agent 5's Wave 4 handoff (`from_visuals_perf_nf21.md` §4.3) and `pack/config/lootbeams/light_config.toml`: **Loot Beams: Refork natively evaluates `#synota:tier_1..5`** via `color_override_by_tag` and `whitelist_by_tag` with the exact progression RGB hexes (`#55FF55`, `#55CCFF`, `#FF6B2B`, `#B855FF`, `#FFD700`) and **zero `ItemStack` NBT / DataComponent mutation** (preserving chest & Refined Storage 2 stacking). No redundant client bridge in `synota_core` is needed; our updated `#synota:tier_1..5` tags feed Loot Beams automatically.

### Part B.4 — Death Protection Completeness (`DeathStakesHandler.java`)

- **Verified via bytecode (`accessories-neoforge-1.1.0-beta.48+1.21.1.jar`, `corpse-neoforge-1.21.1-1.1.22.jar`, `ScorchedGuns-1.5.jar`):**
  - **Scorched Guns ExoSuit:** All ExoSuit upgrades, cores, and pouch inventories live inside `DataComponents.CUSTOM_DATA` directly on the 4 worn armor `ItemStack`s → 100% preserved by both `Corpse` (normal death) and `DeathStakesHandler` (if Soulbound).
  - **The Aether 1.5.10 Embedded `Accessories` + `Corpse`:** `AccessoriesForge.onEntityDeath` runs at `EventPriority.NORMAL` and appends dropped Aether accessories (gloves, pendants, capes, rings, misc) into `LivingDropsEvent.getDrops()` (while `DropRule.KEEP` / `keepAccessoryInventory` accessories stay equipped via `HOLDER_ATTACHMENT_TYPE` `.copyOnDeath()`). `Corpse` runs at `EventPriority.LOWEST` and sweeps all remaining `getDrops()` into `Death.additionalItems`.
- **Gap Fixed in `DeathStakesHandler.java`:** Added **`onPlayerDropsLate(LivingDropsEvent)` at `EventPriority.LOW`** (strictly AFTER `Accessories`/`Curios` at `NORMAL`, strictly BEFORE `Corpse` at `LOWEST`). Any Soulbound Aether accessory/Curio or late-dropped Lightman's wallet is rescued into `SynotaAttachments.DEATH_STAKES` via `appendLateSoulboundItems` (preserving `HIGH`-pass coin scatter/toll report counters), while non-soulbound Aether accessories flow untouched into `Corpse`'s `additionalItems`. Also cleared `equippedWalletBeforeDeath` on `PlayerLoggedOutEvent`.

---

## 10. Wave 5 Verification Update — HUD/Event Audit & Brewing Workstation Tag Polish

### 10.1 Client HUD & Event Compatibility Audit
- **HUD Anchor Audit vs. `Status Effect Bars Reforged` (`1.0.2`) & `Immersive UI` (`0.3.3`):**
  - `Status Effect Bars Reforged` renders duration bars strictly inside vanilla's **top-right** status effect boxes. All `synota_core` HUD layers occupy disjoint regions: Tier Crest & Coin HUD (`TOP_LEFT`, `x = 8`), Toasts (left edge below Crest/Coin), Lock Pill (bottom-center above hotbar, dynamically clearing `max(mc.gui.leftHeight, mc.gui.rightHeight) + 16`), Roguelike Skills Draft Pill (bottom-right of hotbar, `screenW/2 + 98, screenH - 22`), and Biome/Milestone Banners (top-center). **Zero screen-anchor overlap.**
  - `Immersive UI`: `SynotaHudOverlays` registers cleanly above `VanillaGuiLayers.HOTBAR` and suppresses Crest/Coin/Lock/Skills layers whenever a non-chat `Screen` is open; `GuildDrawerScreenOverlay` draws in `ScreenEvent.Render.Post` at `x = 8, y >= 66` clamped strictly left of `getGuiLeft() - 14` with isolated `pushPose()/popPose()`; `WalletScreenButtons` registers standard `Button` widgets via `ScreenEvent.Init.Post` above `guiTop - 22`. **Zero mixin or render-layer conflict.**
- **Server Event Audit (`LockedContentHandler` & `DeathStakesHandler`) vs. Wave 5 Gameplay Mods:**
  - **`Easy Anvils` (`21.1.0`):** `LockedContentHandler.isInteractiveBlock` allows `AnvilBlock`, `getBlockEntity != null`, and `getMenuProvider != null`, so right-clicking Easy Anvils while holding locked loot opens the anvil cleanly while still blocking locked item use. Zero conflict with `DeathStakesHandler`.
  - **`Better Safe Bed` (`16`):** `isInteractiveBlock` explicitly permits `BedBlock`, and `DeathStakesHandler` restores soulbound items on `PlayerRespawnEvent` independent of spawn point. Zero conflict.
  - **`Comfortable Campfires` (`2.0.1`):** Campfires have a `BlockEntity` (`isInteractiveBlock == true`) and passive regeneration ticks do not interact with lock or death-stakes listeners. Zero conflict.
  - **`Brewin' and Chewin'` (`4.5.0`):** `KegBlock` (`KegBlockEntity` + menu provider) passes `isInteractiveBlock` cleanly; fermented drinks and status effects (`tipsy`, `intoxication`, `raging`, `sweet_heart`) have zero conflicts with `LockedContentHandler` or `DeathStakesHandler`.

### 10.2 Tier 1 JEI & Loot Beams Tag Polish
- Added 6 JAR-verified `Brewin' and Chewin'` workstations & vessel entries (`"required": false`) to `companion-mod/src/main/resources/data/synota/tags/item/tier_1.json` (total `20` entries) for JEI `"tier 1"` searchability and `#55FF55` Tier 1 Loot Beams without hard-locking early brewing:
  - `brewinandchewin:keg`, `brewinandchewin:heating_cask`, `brewinandchewin:ice_crate`, `brewinandchewin:coaster`, `brewinandchewin:fiery_fondue_pot`, `brewinandchewin:tankard`.
- Rebuilt `pack/mods/synota_core-1.0.0.jar` via `./scripts/build_companion_mod.sh` (**0 errors, 0 warnings**) and passed `python3 scripts/validate_pack.py` (`317` CurseForge mods + `2` local mods, `24` canonical stages).
