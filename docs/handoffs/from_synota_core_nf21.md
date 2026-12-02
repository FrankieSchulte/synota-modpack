# Agent 1 (`synota_core`) — NeoForge 1.21.1 Migration Handoff

- **Branch:** `nf21/synota-core` (branched from `neoforge-1.21.1` / v0.9.36 baseline `a85746f`)
- **Target Stack:** Minecraft `1.21.1` · NeoForge `21.1.268` (`versionRange="[21.1,)"`) · ModDevGradle `2.0.107` · Java `21` (bytecode major `65`)
- **Artifact:** `pack/mods/synota_core-1.0.0.jar` (307 entries, 142 classes, 54 validated JSON/mcmeta files, **0 errors, 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`, **0 `net/minecraftforge/` references**)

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
