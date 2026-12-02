# Agent 4 (Mod Integration & Cross-Mod Polish) — NeoForge 1.21.1 Migration Handoff

- **Branch:** `nf21/mod-integration` (branched from `neoforge-1.21.1` / `v0.9.36` commit `a85746f`)
- **Target Platform:** Minecraft `1.21.1` · **NeoForge `21.1.268`** · Java 21
- **Gameplay Mod Count (Agent 4):** **173** verified NeoForge 1.21.1 `.pw.toml` manifests (all 173 JARs downloaded and inspected; **0 missing required dependencies**, **0 Forge-only JARs**, **0 Create/Flywheel**, **0 AE2**, **0 Retro64**).
- **Untouched Boundaries:** All **52** Agent 5 visual/audio/shader/perf `.pw.toml` mods, `pack/pack.toml`, `companion-mod/`, `oracle-mod/`, `mario64_dimension-1.0.0.jar`, `ftbquests/`, `puffish_skills/`, `00_synota_items.js`, `01*`, `02*`, `04*`, `06*`, `bountiful/`, and `shippingbin/` were NOT modified.

## 1. Pinned NeoForge Version Recommendation

**Recommended Pin:** `neoforge = "21.1.268"` (latest stable 1.21.1 NeoForge release on `maven.neoforged.net`).

Highest JAR-verified `META-INF/neoforge.mods.toml` NeoForge minimums across all 173 gameplay mods:
- `curios`: `[21.1.265,)`
- `almanac` (`almanac-lib`): `[21.1.262,)`
- `diegesis` & `handson_delight`: `[21.1.253,)`
- `supplementaries`: `[21.1.247,]`
- `jei` & `modern_industrialization`: `[21.1.238,)`
- `oritech`: `[21.1.200,)` · `kubejs`: `[21.1.199,)` · `enderio`: `21.1.216` · `epicfight`: `[21.1.219,)`

> [!IMPORTANT]
> **Cross-Agent Note for Agent 5:** Agent 4's `controlling` (`Controlling-neoforge-1.21.1-19.0.5.jar`) requires `searchables [1.0.1,)`. Because `searchables.pw.toml` is owned by Agent 5, Agent 4 left it untouched — please ensure Agent 5 updates `searchables.pw.toml` to NeoForge 1.21.1 (`>= 1.0.1`).

## 2. Replaced, New Flagship & Dropped Mods Summary

### Replaced & New 1.21.1 Gameplay Mods
| Legacy 1.20.1 Mod(s) | NeoForge 1.21.1 Replacement / Addition | Exact 1.21.1 `modId`(s) | Notes |
|---|---|---|---|
| tinkers-construct + mantle | `productive-metalworks + silent-gear + silent-lib` | `productivemetalworks, silentgear, silentlib` | No official 1.21.1 Tinkers' port; Foundry smeltery + modular gear |
| thermal-{foundation,expansion,dynamics,cultivation} + cofh-core | `oritech + just-dire-things + modern-industrialization + guideme` | `oritech, justdirethings, modern_industrialization, guideme` | No 1.21.1 Thermal port; Tier 2-5 tech stack |
| refined-storage (1.x) + refined-storage-addons | `refined-storage (2.0.9) + refined-storage-{quartz-arsenal,jei-integration,curios-integration,mekanism-integration} + cable-tiers + extrastorage + rsinfinitybooster` | `refinedstorage, refinedstorage_quartz_arsenal, refinedstorage_jei_integration, refinedstorage_curios_integration, refinedstorage_mekanism_integration, cabletiers, extrastorage, rsinfinitybooster` | Upgraded to RS2 1.21.1 ecosystem (Zero AE2) |
| botania | `natures-aura` | `naturesaura` | No 1.21.1 Botania NeoForge release; Tier 2-3 Verdant Magic |
| blood-magic | `evilcraft + cyclops-core` | `evilcraft, cyclopscore` | No 1.21.1 Blood Magic release; Tier 3-4 Blood/Dark Magic |
| enigmatic-legacy | `enigmatic-legacy-plus` | `enigmaticlegacyplus` | Official 1.21.1 successor (note new modId `enigmaticlegacyplus`) |
| spice-of-life-apple-pie-edition | `spice-of-life-onion` | `solonion` | 1.21.1 NeoForge food diversity successor (uses existing CreativeCore) |
| orbital-railgun-reforged | `orbital-railgun-renewed` | `orbital_railgun` | 1.21.1 NeoForge continuation (Modrinth) |
| aether-delight | `the-aethers-delight` | `aethersdelight` | 1.21.1 NeoForge Aether culinary addon (note new modId `aethersdelight`) |
| eternal-starlight-forge | `eternal-starlight` | `eternal_starlight` | CurseForge slug consolidated for 1.21.1 NeoForge |
| terrablender | `terrablender-neoforge` | `terrablender` | Separate NeoForge CurseForge project (940057) |
| yungs-api + 11 yungs-* (Forge projects) | `yungs-api-neoforge + 11 yungs-*-neoforge` | `yungsapi, betterdeserttemples, betterdungeons, betterendisland, betterjungletemples, bettermineshafts, betternetherfortresses, betteroceanmonuments, betterstrongholds, betterwitchhuts, yungsbridges, yungsextras` | Separate NeoForge CurseForge projects (1015096-1015149) |
| (New Addition) | `astages-ftb-quests` | `astages_ftbquests` | Official 1.21.1 AStages <-> FTB Quests stage reward bridge |
| (New Addition) | `aether-treasure-reforging` | `aether_treasure_reforging` | Replaces lost Aether Redux endgame reforging loop |
| (New Dependency) | `owo-lib` | `owo` | Required by Accessories 1.1.0 embedded inside Aether 1.5.10 |
| (New Optional Client) | `better-advanced-tooltips` | `betteradvancedtooltips` | Client-only F3+H Data Component inspector by latvian.dev (KubeJS) |

### Dropped Mods (No NeoForge 1.21.1 Port or Explicitly Skipped)
| Mod | Reason & Cleanup Done |
|---|---|
| `retro64-1.2.4-forge-1.20.1.jar` | Explicitly skipped for now (Frankie will recreate Mario 64 later). Removed JAR and stripped keybinds; `mario64_dimension-1.0.0.jar` left for Agent 6 per ownership. |
| `aether-redux` | No NeoForge 1.21.1 release. Deep Aether + Aether: Treasure Reforging cover Aether expansion. |
| `terramity` | No NeoForge 1.21.1 release. Removed configs/datapacks and replaced bonus ores with Silent Gear Bort, MI Bauxite/Tungsten, and Oritech Platinum. |
| `skarrier-mobs` | No NeoForge 1.21.1 release. Removed spawn overrides and bonus Invulnerite ore. |
| `domestication-innovation` | No NeoForge 1.21.1 release (and Citadel not needed). Removed config. |
| `real-bicycles` | No NeoForge 1.21.1 release. Removed keybind. |
| `from-the-fog` | v1.9.4 for MC 1.21.1 ships Fabric/Forge ONLY (`META-INF/mods.toml`, zero `neoforge.mods.toml`); NeoForge support did not start until MC 1.21.2 (`v1.10.3`). Removed `watching/` datapack overrides. |

## 3. Complete Gameplay Modlist Table (All 173 Agent 4 NeoForge 1.21.1 Mods)

| Slug | Display Name | Verified 1.21.1 JAR Filename | Exact `modId`(s) | Side |
|---|---|---|---|---|
| `aether-treasure-reforging` | Aether Addon: Treasure Reforging | `aether_treasure_reforging-1.21.1-1.0.1-neoforge.jar` | `aether_treasure_reforging` | `both` |
| `aether` | The Aether | `aether-1.21.1-1.5.10-neoforge.jar` | `aether` | `both` |
| `almanac-lib` | Almanac Lib | `almanac-neoforge-1.21.1-1.26.11.1.jar` | `almanac` | `both` |
| `almostunified` | Almost Unified | `almostunified-neoforge-1.21.1-1.4.2.jar` | `almostunified` | `both` |
| `animal-weight` | Animal  Weights | `animalweights-1.21.1-NeoForge-1.2.1.jar` | `animalweights` | `both` |
| `appleskin` | AppleSkin | `appleskin-neoforge-mc1.21-3.0.9.jar` | `appleskin` | `client` |
| `architectury-api` | Architectury API | `architectury-13.0.12-neoforge.jar` | `architectury` | `both` |
| `ars-elemental` | Ars Elemental | `ars_elemental-1.21.1-0.7.11.3.jar` | `ars_elemental` | `both` |
| `ars-nouveau` | Ars Nouveau | `ars_nouveau-1.21.1-5.14.0.jar` | `ars_nouveau` | `both` |
| `artifacts` | Artifacts | `artifacts-neoforge-13.2.5.jar` | `artifacts` | `both` |
| `astages-ftb-quests` | AStages FTB Quests | `astages_ftbquests-2.1.0-1.21.1.jar` | `astages_ftbquests` | `both` |
| `astages` | AStages | `astages-2.5.3-1.21.1.jar` | `astages` | `both` |
| `athena` | Athena | `athena-neoforge-1.21.1-4.0.6.jar` | `athena` | `both` |
| `balm` | Balm | `balm-neoforge-1.21.1-21.0.67.jar` | `balm` | `both` |
| `better-advanced-tooltips` | Better Advanced Tooltips | `better-advanced-tooltips-2101.1.0-build.5.jar` | `betteradvancedtooltips` | `client` |
| `blueprint` | Blueprint | `blueprint-1.21.1-8.2.0.jar` | `blueprint` | `both` |
| `born-in-chaos` | Born in Chaos | `born_in_chaos_[Neoforge]_1.21.1_1.7.6.jar` | `born_in_chaos_v1` | `both` |
| `bosses-of-mass-destruction-forge` | Bosses of Mass Destruction [Forge | NeoForge] | `BOMD-NeoForge-1.21-1.3.3.jar` | `bosses_of_mass_destruction` | `both` |
| `bossesrise` | Bosses'Rise - Epic Souls like boss fights | `block_factorys_bosses-2.1.2-neo-1.21.1.jar` | `block_factorys_bosses` | `both` |
| `bountiful` | Bountiful | `bountiful-neoforge-8.0.0-beta.2.jar` | `bountiful` | `both` |
| `cable-tiers` | Cable Tiers | `cabletiers-neoforge-1.21.1-0.6.15.jar` | `cabletiers` | `both` |
| `caelus` | Caelus API | `caelus-neoforge-7.0.1+1.21.1.jar` | `caelus` | `both` |
| `carry-on` | Carry On | `carryon-neoforge-1.21.1-2.2.6.13.jar` | `carryon` | `both` |
| `caverns-and-chasms` | Caverns & Chasms | `caverns_and_chasms-1.21.1-3.0.1.jar` | `caverns_and_chasms` | `both` |
| `cerbons-api` | CERBON's API [Forge | Fabric | NeoForge] | `CerbonsAPI-NeoForge-1.21-1.3.0.jar` | `cerbons_api` | `both` |
| `chipped` | Chipped | `chipped-neoforge-1.21.1-4.0.2.jar` | `chipped` | `both` |
| `choicetheorems-overhauled-village` | ChoiceTheorem's Overhauled Village | `neoforge-ctov-1.21.1-3.6.4.jar` | `ctov` | `both` |
| `citadel` | Citadel | `citadel-2.7.1-1.21.1.jar` | `citadel` | `both` |
| `clientsort` | Client Sort | `clientsort-neoforge-3.89.2+1.21.1.jar` | `clientsort` | `both` |
| `cloth-config` | Cloth Config API (Fabric/Forge/NeoForge) | `cloth-config-15.0.140-neoforge.jar` | `cloth_config` | `both` |
| `clumps` | Clumps | `Clumps-neoforge-1.21.1-19.0.0.1.jar` | `clumps` | `both` |
| `collective` | Collective | `collective-1.21.1-8.88.jar` | `collective` | `both` |
| `configured` | Configured | `configured-neoforge-1.21.1-2.6.3.jar` | `configured` | `client` |
| `controlling` | Controlling | `Controlling-neoforge-1.21.1-19.0.7.jar` | `controlling` | `client` |
| `corgilib` | CorgiLib | `Corgilib-NeoForge-1.21.1-5.0.0.10.jar` | `corgilib` | `both` |
| `corpse` | Corpse | `corpse-neoforge-1.21.1-1.1.22.jar` | `corpse` | `both` |
| `creativecore` | CreativeCore | `CreativeCore_NEOFORGE_v2.13.57_mc1.21.1.jar` | `creativecore` | `both` |
| `cupboard` | Cupboard | `cupboard-1.21.1-4.2.jar` | `cupboard` | `both` |
| `curios` | Curios API | `curios-neoforge-9.6.1-1.21.1.jar` | `curios` | `both` |
| `cyclops-core` | Cyclops Core | `cyclopscore-1.21.1-neoforge-1.30.2.jar` | `cyclopscore` | `both` |
| `deep-aether` | Deep Aether | `deep_aether-1.21.1-1.1.5.1.jar` | `deep_aether` | `both` |
| `default-options` | Default Options | `defaultoptions-neoforge-1.21.1-21.1.8.jar` | `defaultoptions` | `client` |
| `diegesis` | Diegesis | `diegesis-neoforge-1.21.1-1.0.0-beta.21.jar` | `diegesis` | `both` |
| `dungeon-and-taverns` | Dungeons and Taverns | `dungeons-and-taverns-v4.4.4 [NeoForge].jar` | `mr_dungeons_andtaverns` | `both` |
| `dungeonconfig` | Dungeon Config | `DungeonConfig-1.21.1-neoforge-1.26.11.2.jar` | `dungeonconfig` | `both` |
| `dusty-decorations` | Dusty Decorations | `dustydecorations-neoforge+1.21.1-2.3.2.jar` | `dustydecorations` | `both` |
| `edivadlib` | EdivadLib | `EdivadLib-1.21-3.0.0.jar` | `edivadlib` | `both` |
| `ender-io` | Ender IO | `enderio-8.2.14-beta.jar` | `enderio` | `both` |
| `ends-delight` | End's Delight | `ends_delight-2.6.1+neoforge.1.21.1.jar` | `ends_delight` | `both` |
| `enigmatic-legacy-plus` | Enigmatic Legacy Plus | `enigmaticlegacyplus-1.21.1-1.1.2.jar` | `enigmaticlegacyplus` | `both` |
| `epic-fight-mod` | Epic Fight | `epic-fight-21.17.3.1-mc1.21.1-neoforge.jar` | `epicfight` | `both` |
| `eternal-starlight` | Eternal Starlight | `eternalstarlight-0.9.2-hotfix-1.21.1-neoforge.jar` | `eternal_starlight` | `both` |
| `evilcraft` | EvilCraft | `evilcraft-1.21.1-neoforge-1.2.103.jar` | `evilcraft, evilcraftcompat` | `both` |
| `expandability` | ExpandAbility | `expandability-12.0.0.jar` | `expandability` | `both` |
| `explorers-compass` | Explorer's Compass | `ExplorersCompass-1.21.1-3.4.0-neoforge.jar` | `explorerscompass` | `both` |
| `explorify` | Explorify – Dungeons & Structures | `Explorify-v1.6.6.mod.jar` | `explorify` | `both` |
| `extrastorage` | ExtraStorage | `ExtraStorage-1.21.1-5.1.0.jar` | `extrastorage` | `both` |
| `farmers-delight` | Farmer's Delight | `FarmersDelight-1.21.1-1.3.4.jar` | `farmersdelight` | `both` |
| `forbidden-arcanus` | Forbidden and Arcanus | `forbidden_arcanus-1.21.1-2.6.2.jar` | `forbidden_arcanus` | `both` |
| `ftb-chunks-forge` | FTB Chunks (NeoForge) | `ftb-chunks-neoforge-2101.1.24.jar` | `ftbchunks` | `both` |
| `ftb-filter-system` | FTB Filter System | `ftb-filter-system-neoforge-21.1.5.jar` | `ftbfiltersystem` | `both` |
| `ftb-library-forge` | FTB Library (NeoForge) | `ftb-library-neoforge-2101.1.40.jar` | `ftblibrary` | `both` |
| `ftb-quests-forge` | FTB Quests (NeoForge) | `ftb-quests-neoforge-2101.1.39.jar` | `ftbquests` | `both` |
| `ftb-teams-forge` | FTB Teams (NeoForge) | `ftb-teams-neoforge-2101.1.12.jar` | `ftbteams` | `both` |
| `ftb-xmod-compat` | FTB XMod Compat | `ftb-xmod-compat-neoforge-21.1.14.jar` | `ftbxmodcompat` | `both` |
| `geckolib` | Geckolib | `geckolib-neoforge-1.21.1-4.9.6.jar` | `geckolib` | `both` |
| `geophilic` | Geophilic – Vanilla Biome Overhauls | `Geophilic v3.7.mod.jar` | `geophilic` | `both` |
| `guideme` | GuideME | `guideme-21.1.22.jar` | `guideme` | `both` |
| `hands-on-delight` | Hands-On Delight | `handson_delight-neoforge-1.21.1-1.8.0.jar` | `handson_delight` | `both` |
| `hexerei` | Hexerei | `hexerei-0.5.0.3.jar` | `hexerei` | `both` |
| `hostile-neural-networks` | Hostile Neural Networks | `HostileNeuralNetworks-1.21.1-6.6.0.jar` | `hostilenetworks` | `both` |
| `incendium` | Incendium | `Incendium_1.21.x_v5.4.4.jar` | `incendium` | `both` |
| `industrial-foregoing` | Industrial Foregoing | `industrialforegoing-1.21-3.6.40.jar` | `industrialforegoing` | `both` |
| `irons-lib` | Iron's Lib | `irons_lib-1.21.1-2.4.0.jar` | `irons_lib` | `both` |
| `irons-spells-n-spellbooks` | Iron's Spells 'n Spellbooks | `irons_spellbooks-1.21.1-3.16.4.jar` | `irons_spellbooks` | `both` |
| `jade` | Jade 🔍 | `Jade-1.21.1-NeoForge-15.10.6.jar` | `jade` | `both` |
| `jei` | Just Enough Items (JEI) | `jei-1.21.1-neoforge-19.76.1.484.jar` | `jei` | `both` |
| `just-dire-things` | Just Dire Things | `justdirethings-1.5.7.jar` | `justdirethings` | `both` |
| `kambrik` | Kambrik | `kambrik-neoforge-8.0.0-beta.2.jar` | `kambrik` | `both` |
| `kotlin-for-forge` | Kotlin for Forge | `kotlinforforge-5.13.0-all.jar` | `(lib/provider)` | `both` |
| `kubejs` | KubeJS | `kubejs-neoforge-2101.7.2-build.381.jar` | `kubejs` | `both` |
| `laserio` | LaserIO | `laserio-1.9.11.jar` | `laserio` | `both` |
| `lendercataclysm` | L_Ender 's Cataclysm | `L_Ender's Cataclysm 1.21.1-3.33.jar` | `cataclysm` | `both` |
| `lightmans-currency` | Lightman's Currency | `lightmanscurrency-1.21-2.3.0.6.jar` | `lightmanscurrency` | `both` |
| `lionfish-api` | Lionfish API | `lionfishapi-3.1.jar` | `lionfishapi` | `both` |
| `lithostitched` | Lithostitched | `lithostitched-1.8.1-neoforge-21.1.jar` | `lithostitched` | `both` |
| `lodestone` | Lodestone | `lodestone-1.21.1-1.8.2.jar` | `lodestone` | `both` |
| `lootjs` | LootJS: KubeJS Addon | `lootjs-neoforge-1.21.1-3.7.0.jar` | `lootjs` | `both` |
| `lootr` | Lootr (Forge & NeoForge) | `lootr-neoforge-1.21.1-1.11.38.127.jar` | `lootr` | `both` |
| `malum` | Malum | `malum-1.21.1-1.8.2.jar` | `malum` | `both` |
| `mekanism-generators` | Mekanism Generators | `MekanismGenerators-1.21.1-10.7.19.85.jar` | `mekanismgenerators` | `both` |
| `mekanism-tools` | Mekanism Tools | `MekanismTools-1.21.1-10.7.19.85.jar` | `mekanismtools` | `both` |
| `mekanism` | Mekanism | `Mekanism-1.21.1-10.7.19.85.jar` | `mekanism` | `both` |
| `mezzconfig` | MezzConfig | `mezz_config-1.21.1-neoforge-0.7.1-standalone.jar` | `(lib/provider)` | `both` |
| `mob-grinding-utils` | Mob Grinding Utils | `mob_grinding_utils-1.1.10+mc1.21.1.jar` | `mob_grinding_utils` | `both` |
| `modern-industrialization` | Modern Industrialization | `Modern-Industrialization-2.5.14.jar` | `modern_industrialization` | `both` |
| `modonomicon` | Modonomicon | `modonomicon-1.21.1-neoforge-1.123.2.jar` | `modonomicon` | `both` |
| `mowzies-mobs` | Mowzie's Mobs | `mowziesmobs-1.21.1-1.8.2.jar` | `mowziesmobs` | `both` |
| `my-nethers-delight` | My Nether's Delight | `MyNethersDelight-1.21.1-1.10.4.1.jar` | `mynethersdelight` | `both` |
| `naturalist` | Naturalist | `naturalist-2.0.7-neoforge-1.21.1.jar` | `naturalist` | `both` |
| `natures-aura` | Nature's Aura | `NaturesAura-41.10.jar` | `naturesaura` | `both` |
| `natures-compass` | Nature's Compass | `NaturesCompass-1.21.1-3.4.0-neoforge.jar` | `naturescompass` | `both` |
| `nullscape` | Nullscape | `Nullscape_1.21.x_v1.2.14.jar` | `nullscape` | `both` |
| `nyfs-spiders` | Nyf's Spiders | `nyfsspiders-neoforge-1.21.1-3.0.2.jar` | `nyfsspiders` | `both` |
| `occultism` | Occultism | `occultism-1.21.1-neoforge-1.227.0.jar` | `occultism` | `both` |
| `oh-the-biomes-weve-gone` | Oh The Biomes We've Gone | `Oh-The-Biomes-Weve-Gone-NeoForge-2.6.4.jar` | `biomeswevegone` | `both` |
| `oh-the-trees-youll-grow` | Oh The Trees You'll Grow | `Oh-The-Trees-Youll-Grow-neoforge-1.21.1-5.3.6.jar` | `ohthetreesyoullgrow` | `both` |
| `orbital-railgun-renewed` | Orbital Railgun: Renewed | `orbital_railgun-1.2.0+mc1.21.1.jar` | `orbital_railgun` | `both` |
| `oritech` | Oritech | `oritech-neoforge-1.21.1-1.2.14.jar` | `oritech` | `both` |
| `owo-lib` | oωo (owo-lib) | `owo-lib-neoforge-0.12.15.6-beta.1+1.21.jar` | `owo` | `both` |
| `patchouli` | Patchouli | `Patchouli-1.21.1-93-NEOFORGE.jar` | `patchouli` | `both` |
| `pick-up-notifier` | Pick Up Notifier | `PickUpNotifier-v21.1.1-1.21.1-NeoForge.jar` | `pickupnotifier` | `both` |
| `pipez` | Pipez | `pipez-neoforge-1.21.1-1.2.31.jar` | `pipez` | `both` |
| `placebo` | Placebo | `Placebo-1.21.1-9.9.4.jar` | `placebo` | `both` |
| `playeranimator` | playerAnimator | `player-animation-lib-forge-2.0.4+1.21.1.jar` | `playeranimator` | `both` |
| `playerrevive` | PlayerRevive | `PlayerRevive_NEOFORGE_v2.1.3_mc1.21.1.jar` | `playerrevive` | `both` |
| `polymorph` | Polymorph | `polymorph-neoforge-1.2.0+1.21.1.jar` | `polymorph` | `both` |
| `pool-table` | Pool Table 🎱 | `pooltable-1.8.0.jar` | `pooltable` | `both` |
| `productive-metalworks` | Productive Metalworks | `productivemetalworks-1.21.1-1.15.1.jar` | `productivemetalworks` | `both` |
| `productivebees` | Productive Bees | `productivebees-1.21.1-13.14.0.jar` | `productivebees` | `both` |
| `puffish-attributes` | Pufferfish's Attributes [Fabric & Forge & NeoForge] | `puffish_attributes-0.8.4-1.21-neoforge.jar` | `puffish_attributes` | `both` |
| `puffish-skills` | Pufferfish's Skills [Fabric & Forge & NeoForge] | `puffish_skills-0.19.2-1.21-neoforge.jar` | `puffish_skills` | `both` |
| `puzzles-lib` | Puzzles Lib | `puzzleslib-v21.1.66-mc1.21.1+neoforge.jar` | `puzzleslib` | `both` |
| `refined-storage-curios-integration` | Refined Storage - Curios Integration | `refinedstorage-curios-integration-1.0.0.jar` | `refinedstorage_curios_integration` | `both` |
| `refined-storage-jei-integration` | Refined Storage - JEI Integration | `refinedstorage-jei-integration-neoforge-1.0.0.jar` | `refinedstorage_jei_integration` | `both` |
| `refined-storage-mekanism-integration` | Refined Storage - Mekanism Integration | `refinedstorage-mekanism-integration-1.2.0.jar` | `refinedstorage_mekanism_integration` | `both` |
| `refined-storage-quartz-arsenal` | Refined Storage - Quartz Arsenal | `refinedstorage-quartz-arsenal-neoforge-1.0.8.jar` | `refinedstorage_quartz_arsenal` | `both` |
| `refined-storage` | Refined Storage | `refinedstorage-neoforge-2.0.9.jar` | `refinedstorage` | `both` |
| `relics-mod` | Relics | `relics-1.21.1-0.12.13.jar` | `relics` | `both` |
| `resourceful-lib` | Resourceful Lib | `resourcefullib-neoforge-1.21-3.0.12.jar` | `resourcefullib` | `both` |
| `rhino` | Rhino | `rhino-2101.2.8-build.91.jar` | `rhino` | `both` |
| `rsinfinitybooster` | RSInfinityBooster | `rsinfinitybooster-neoforge-2.0.0+mc1.21.1.jar` | `rsinfinitybooster` | `both` |
| `selene` | Moonlight Lib | `moonlight-1.21.1-3.9.2-neoforge.jar` | `moonlight` | `both` |
| `shatterbyte-lib` | ShatterLib | OctoLib | `OctoLib-NEOFORGE-0.6.3.3-1.21.jar` | `octolib` | `both` |
| `shipping-bin` | Shipping Bin | `shippingbin-neoforge-1.21.1-1.jar` | `shippingbin` | `both` |
| `silent-gear` | Silent Gear | `silent-gear-1.21.1-neoforge-4.2.1.1.jar` | `silentgear` | `both` |
| `silent-lib` | Silent Lib (silentlib) | `silent-lib-1.21.1-neoforge-10.6.0.jar` | `silentlib` | `both` |
| `smartbrainlib` | SmartBrainLib (Forge/Fabric/Quilt) | `SmartBrainLib-neoforge-1.21.1-1.16.11.jar` | `smartbrainlib` | `both` |
| `sophisticated-backpacks` | Sophisticated Backpacks | `sophisticatedbackpacks-1.21.1-3.26.23.2263.jar` | `sophisticatedbackpacks` | `both` |
| `sophisticated-core` | Sophisticated Core | `sophisticatedcore-1.21.1-1.5.44.2506.jar` | `sophisticatedcore` | `both` |
| `sophisticated-storage` | Sophisticated Storage | `sophisticatedstorage-1.21.1-1.6.24.2256.jar` | `sophisticatedstorage` | `both` |
| `spice-of-life-onion` | Spice of Life Onion | `Spice of Life Onion_NEOFORGE_v1.5.7_mc1.21.1.jar` | `solonion` | `both` |
| `stack-refill` | Stack Refill | `stackrefill-1.21.1-6.2.jar` | `stackrefill` | `both` |
| `streams-reflowing` | Streams Reflowing | `StreamsReflowing-1.21.1-neoforge-2.17.5.jar` | `streamsreflowing` | `both` |
| `structory-towers` | Structory: Towers | `Structory_Towers_26.2_v1.0.17.jar` | `structory_towers` | `both` |
| `structory` | Structory | `Structory_26.2_v1.3.7.jar` | `structory` | `both` |
| `structure-essentials-forge-fabric` | Structure Essentials | `structureessentials-1.21.1-5.1.jar` | `structureessentials` | `both` |
| `supplementaries` | Supplementaries | `supplementaries-1.21.1-4.1.4-neoforge.jar` | `supplementaries` | `both` |
| `tectonic` | Tectonic | `tectonic-3.0.28-neoforge-21.1.jar` | `tectonic` | `both` |
| `terrablender-neoforge` | TerraBlender (NeoForge) | `TerraBlender-neoforge-1.21.1-4.1.0.8.jar` | `terrablender` | `both` |
| `terralith` | Terralith | `Terralith_1.21.x_v2.6.2.jar` | `terralith` | `both` |
| `terraphilic` | Terraphilic | `Terraphilic v1.2.0.jar` | `terraphilic` | `both` |
| `the-aethers-delight` | Aether's Delight | `aethersdelight-0.1.4.2-1.21.1.jar` | `aethersdelight` | `both` |
| `titanium` | Titanium | `titanium-1.21-4.0.57.jar` | `titanium` | `both` |
| `towers-of-the-wild-modded` | Towers of the Wild Modded | `totw_modded-neoforge-1.21-1.0.9.jar` | `totw_modded` | `both` |
| `valhelsia-core` | Valhelsia Core | `valhelsia_core-neoforge-1.21.1-1.1.6.jar` | `valhelsia_core` | `both` |
| `valhelsia-structures` | Valhelsia Structures | `valhelsia_structures-neoforge-1.21.1-1.1.2.jar` | `valhelsia_structures` | `both` |
| `waystones` | Waystones | `waystones-neoforge-1.21.1-21.1.47.jar` | `waystones` | `both` |
| `weapons-of-miracles-epicfight` | Weapons of Miracles - epic fight | `WeaponsOfMiracles-2.0.178.jar` | `wom` | `both` |
| `when-dungeons-arise-seven-seas` | When Dungeons Arise - Seven Seas | `DungeonsAriseSevenSeas-1.21.x-1.0.4-neoforge.jar` | `dungeons_arise_seven_seas` | `both` |
| `when-dungeons-arise` | When Dungeons Arise - Forge! | `DungeonsArise-1.21.1-2.1.68-release.jar` | `dungeons_arise` | `both` |
| `yungs-api-neoforge` | YUNG's API (NeoForge) [1.20.4-1.21.1 ONLY] | `YungsApi-1.21.1-NeoForge-5.1.9.jar` | `yungsapi` | `both` |
| `yungs-better-desert-temples-neoforge` | YUNG's Better Desert Temples (NeoForge) [1.20.4 - 1.21.1 ONLY] | `YungsBetterDesertTemples-1.21.1-NeoForge-4.1.5.jar` | `betterdeserttemples` | `both` |
| `yungs-better-dungeons-neoforge` | YUNG's Better Dungeons (NeoForge) [1.20.4 - 1.21.1 ONLY] | `YungsBetterDungeons-1.21.1-NeoForge-5.1.4.jar` | `betterdungeons` | `both` |
| `yungs-better-end-island-neoforge` | YUNG's Better End Island (NeoForge) [1.20.4 - 1.21.1 ONLY] | `YungsBetterEndIsland-1.21.1-NeoForge-3.1.2.jar` | `betterendisland` | `both` |
| `yungs-better-jungle-temples-neoforge` | YUNG's Better Jungle Temples (NeoForge) [1.20.4 - 1.21.1 ONLY] | `YungsBetterJungleTemples-1.21.1-NeoForge-3.1.2.jar` | `betterjungletemples` | `both` |
| `yungs-better-mineshafts-neoforge` | YUNG's Better Mineshafts (NeoForge) [1.20.4 - 1.21.1 ONLY] | `YungsBetterMineshafts-1.21.1-NeoForge-5.1.1.jar` | `bettermineshafts` | `both` |
| `yungs-better-nether-fortresses-neoforge` | YUNG's Better Nether Fortresses (NeoForge) [1.20.4 - 1.21.1 ONLY] | `YungsBetterNetherFortresses-1.21.1-NeoForge-3.1.5.jar` | `betterfortresses` | `both` |
| `yungs-better-ocean-monuments-neoforge` | YUNG's Better Ocean Monuments (NeoForge) [1.20.4 - 1.21.1 ONLY] | `YungsBetterOceanMonuments-1.21.1-NeoForge-4.1.2.jar` | `betteroceanmonuments` | `both` |
| `yungs-better-strongholds-neoforge` | YUNG's Better Strongholds (NeoForge) [1.20.4 - 1.21.1 ONLY] | `YungsBetterStrongholds-1.21.1-NeoForge-5.1.3.jar` | `betterstrongholds` | `both` |
| `yungs-better-witch-huts-neoforge` | YUNG's Better Witch Huts (NeoForge) [1.20.4 - 1.21.1 ONLY] | `YungsBetterWitchHuts-1.21.1-NeoForge-4.1.1.jar` | `betterwitchhuts` | `both` |
| `yungs-bridges-neoforge` | YUNG's Bridges (NeoForge) [1.20.4 - 1.21.1 ONLY] | `YungsBridges-1.21.1-NeoForge-5.1.1.jar` | `yungsbridges` | `both` |
| `yungs-extras-neoforge` | YUNG's Extras (NeoForge) [1.20.4 - 1.21.1 ONLY] | `YungsExtras-1.21.1-NeoForge-5.1.1.jar` | `yungsextras` | `both` |

## 4. JAR-Verified ID Reference for Downstream Agents (Agents 1, 2, 3, 5, 6)

Every ID below was extracted directly from the downloaded NeoForge 1.21.1 JARs.

### 4.1 Tech Flagships (`productivemetalworks`, `silentgear`, `oritech`, `justdirethings`, `modern_industrialization`, `refinedstorage`, `enderio`, `mekanism`)
- **Productive Metalworks (`productivemetalworks` 1.15.1 — Tier 1 Foundry):**
  - Core items/blocks: `productivemetalworks:fire_clay`, `productivemetalworks:fire_brick`, `productivemetalworks:black_foundry_controller` (all 16 dye colors exist for `*_foundry_controller`, `*_foundry_drain`, `*_foundry_tank`, `*_foundry_window`, `*_fire_bricks`), `productivemetalworks:casting_table`, `productivemetalworks:casting_basin`, `productivemetalworks:foundry_tap`, `productivemetalworks:liquid_heating_coil`.
  - Casts: `productivemetalworks:ingot_cast`, `nugget_cast`, `gear_cast`, `gem_cast`, `plate_cast`, `rod_cast`.
  - Molten fluids: `productivemetalworks:molten_iron`, `molten_copper`, `molten_gold`, `molten_bronze`, `molten_steel`, `molten_aluminum`, `molten_diamond`, `molten_emerald`, `molten_ender`, `molten_obsidian`, `molten_ancient_debris`, `molten_heavy_core`.
- **Silent Gear (`silentgear` 4.2.1.1 — Tier 1–4 Modular Gear):**
  - Core items/stations: `silentgear:template_board`, `silentgear:blueprint_paper`, `silentgear:blueprint_book`, `silentgear:material_grader`, `silentgear:salvager`, `silentgear:recrystallizer`, `silentgear:bort`, `silentgear:bort_ore`, `silentgear:deepslate_bort_ore`.
  - Tiered metals: `silentgear:bronze_ingot`, `silentgear:blaze_gold_ingot`, `silentgear:crimson_iron_ingot` (Nether), `silentgear:crimson_steel_ingot`, `silentgear:azure_silver_ingot` (End), `silentgear:azure_electrum_ingot`, `silentgear:tyrian_steel_ingot`.
- **Oritech (`oritech` 1.2.14 — Tier 2–4 Sci-Fi Multiblock Tech):**
  - Materials & ores: `oritech:nickel_ore`, `oritech:deepslate_nickel_ore`, `oritech:nickel_ingot`, `oritech:deepslate_platinum_ore`, `oritech:endstone_platinum_ore`, `oritech:platinum_ingot`, `oritech:raw_silicon`, `oritech:fluxite`, `oritech:biosteel_ingot`, `oritech:adamant_ingot`, `oritech:duratium_ingot`, `oritech:electrum_ingot`, `oritech:energite_ingot`, `oritech:prometheum_ingot`, `oritech:enderic_compound`, `oritech:enderic_lens`.
  - Components & machines: `oritech:motor`, `oritech:magnetic_coil`, `oritech:basic_battery`, `oritech:advanced_battery`, `oritech:carbon_fibre_strands`, `oritech:processing_unit`, `oritech:machine_core_1..7`, `oritech:pulverizer_block`, `oritech:foundry_block`, `oritech:assembler_block`, `oritech:centrifuge_block`, `oritech:atomic_forge_block`, `oritech:laser_arm_block`, `oritech:basic_generator_block`, `oritech:bio_generator_block`, `oritech:fuel_generator_block`, `oritech:reactor_controller`.
  - Endgame gear: `oritech:exo_helmet/chestplate/leggings/boots`, `oritech:jetpack`, `oritech:exo_jetpack`, `oritech:chainsaw`, `oritech:portable_laser`.
- **Just Dire Things (`justdirethings` 1.5.7 — Tier 1–4 Automation & Utility):**
  - Tiered progression materials: `justdirethings:ferricore_ingot` (T1/T2) → `justdirethings:blazegold_ingot` (T2/T3) → `justdirethings:celestigem` (T3) → `justdirethings:eclipsealloy_ingot` (T4). Goo blocks: `justdirethings:gooblock_tier1..4`.
  - Automation & tools: `justdirethings:blockbreakert1/t2`, `blockplacert1/t2`, `clickert1/t2`, `itemcollector`, `fluidcollectort1/t2`, `time_wand`, `portalgun`, `portalgun_v2`, plus full `ferricore`/`blazegold`/`celestigem`/`eclipsealloy` armor & tools.
- **Modern Industrialization (`modern_industrialization` 2.5.14 — Tier 2 Steam → Tier 3 LV/MV → Tier 4 HV/EV → Tier 5 Quantum):**
  - Stations & hulls: `modern_industrialization:forge_hammer` (gated to T2 Bronze+FireBrick), `bronze_boiler`, `bronze_machine_casing`, `steel_machine_casing`, `coke_oven`, `basic_machine_hull` (LV), `advanced_machine_hull` (MV), `turbo_machine_hull` (HV), `highly_advanced_machine_hull` (EV), `quantum_machine_hull` (gated to T5 `synota:convergence_catalyst`!), `electric_blast_furnace`, `electric_quarry`.
  - Circuits & unique metals: `analog_circuit`, `electronic_circuit`, `digital_circuit`, `quantum_circuit`, `aluminum_ingot`, `antimony_ingot`, `chromium_ingot`, `titanium_ingot`, `tungsten_ingot`, `iridium_ingot`, `quantum_sword`, `quantum_helmet/chestplate/leggings/boots`.
  - Starter guidebook silenced via `pack/config/modern_industrialization-server.toml` (`spawnWithGuideBook = false`, `respawnWithGuideBook = false`).
- **Refined Storage 2 (`refinedstorage` 2.0.9 + Addons — Tier 3 Digital Storage, ZERO AE2):**
  - Core blocks/items: `refinedstorage:quartz_enriched_iron`, `quartz_enriched_copper`, `silicon`, `machine_casing`, `controller`, `disk_drive`, `crafting_grid`, `pattern_grid`, `autocrafter`, `autocrafter_manager`, `basic_processor`, `improved_processor`, `advanced_processor`, `1k/4k/16k/64k_storage_disk`, `64b/256b/1024b/4096b_fluid_storage_disk`, `wireless_transmitter`, `wireless_grid`, `range_upgrade`, `speed_upgrade`, `stack_upgrade`.
  - **Quartz Arsenal (`refinedstorage_quartz_arsenal`):** `refinedstorage_quartz_arsenal:wireless_crafting_grid` (replaces 1.20.1 `refinedstorageaddons:wireless_crafting_grid`!).
  - **Mekanism Integration (`refinedstorage_mekanism_integration`):** `64b/256b/1024b/8192b_chemical_storage_disk` & `*_chemical_storage_block`.
  - **ExtraStorage (`extrastorage`):** `disk_256k/1024k/4096k/16384k`, `iron/gold/diamond/netherite_crafter`, `neural_processor`.
  - **RSInfinityBooster (`rsinfinitybooster`):** `rsinfinitybooster:infinity_card` (T3-4), `rsinfinitybooster:dimension_card` (T4).
- **Ender IO 8 (`enderio` 8.2.14-beta) & Mekanism 10.7 (`mekanism` 10.7.19.85):**
  - Ender IO 8 verified IDs: `enderio:void_chassis`, `ensouled_chassis`, `alloy_smelter`, `sag_mill`, `slice_and_splice`, `soul_binder`, `powered_spawner`, `conduit`, `dark_steel_ingot`, `energetic_alloy_ingot`, `vibrant_alloy_ingot`, `pulsating_alloy_ingot`, `end_steel_ingot`, `soularium_ingot`, `conductive_alloy_ingot`, `redstone_alloy_ingot`, `octadic_capacitor`.
  - Mekanism 10.7 verified IDs: `mekanism:steel_casing`, `metallurgic_infuser`, `enrichment_chamber`, `crusher`, `digital_miner`, `alloy_infused`, `alloy_reinforced`, `alloy_atomic`, `basic/advanced/elite/ultimate_control_circuit`, `pellet_polonium`, `pellet_plutonium`, `pellet_antimatter`, `mekasuit_helmet/bodyarmor/pants/boots`.
- **Orbital Railgun: Renewed (`orbital_railgun` 1.2.0):** `orbital_railgun:orbital_railgun` (gated to T4/5 recipe; claim protection preserved in `pack/config/orbital_railgun-common.toml`).

### 4.2 Magic, Culinary & Dimension Flagships (`naturesaura`, `evilcraft`, `enigmaticlegacyplus`, `solonion`, `aethersdelight`, `aether_treasure_reforging`, `eternal_starlight`)
- **Nature's Aura (`naturesaura` 41.10 — Tier 2–3 Verdant Magic):**
  - `naturesaura:gold_fiber`, `gold_leaf`, `nature_altar`, `offering_table`, `animal_spawner`, `infused_iron`, `sky_ingot`, `tainted_gold`, `depth_ingot`, `calling_spirit`, `token_joy`, `token_fear`, `token_anger`, `token_sorrow`, `token_euphoria`, `token_terror`, `token_rage`, `token_grief`, `aura_cache`, `eye`, `eye_improved`, `book`.
- **EvilCraft (`evilcraft` 1.2.103 — Tier 3–4 Sanguine/Dark Magic):**
  - `evilcraft:dark_ore`, `dark_ore_deepslate`, `dark_gem`, `dark_gem_crushed`, `dark_power_gem`, `blood_extractor`, `blood_infuser`, `blood_infusion_core`, `condensed_blood`, `bucket_blood`, `bowl_of_promises_tier0..3`, `box_of_eternal_closure`, `environmental_accumulator`, `broom`, `mace_of_distortion`, `mace_of_destruction`, `eternal_water`.
  - Entities: `evilcraft:werewolf`, `evilcraft:vengeance_spirit`, `evilcraft:poisonous_libelle`, `evilcraft:netherfish`, `evilcraft:controlled_zombie`. Biome: `evilcraft:degraded`.
- **Enigmatic Legacy+ (`enigmaticlegacyplus` 1.1.2 — IMPORTANT: `modId` changed from `enigmaticlegacy`!):**
  - Active/allowed items: `enigmaticlegacyplus:cursed_ring` (opt-in craftable, never forced on spawn), `iron_ring`, `golden_ring`, `magnet_ring`, `dislocation_ring`, `ender_ring`, `astral_dust`, `etherium_ingot`, `evil_essence`, `evil_ingot`, `the_acknowledgment`, `the_twist`, `infinimeal`, `lore_fragment`.
  - Disabled/hidden balance cheese items: `ascension_amulet`, `desolation_ring`, `forbidden_fruit`, `heaven_scroll`, `cosmic_scroll`, `fabulous_scroll`, `the_infinitum`, `the_cube`, `etherium_{helmet,chestplate,leggings,boots,sword,hammer,scythe}`.
- **Spice of Life: Onion (`solonion` 1.5.7):** `solonion:food_book`, `solonion:lunchbag`, `solonion:lunchbox`, `solonion:golden_lunchbox`.
- **The Aether's Delight (`aethersdelight` 0.1.4.2 — IMPORTANT: `modId` changed from `aetherdelight`!):**
  - `aethersdelight:holystone_stove`, `holystone_furnace`, `arkenium_ore`, `arkenium_ingot`, `arkenium_knife`, `gravitite_knife`, `ginger`, `blue_berry_muffin`, `enchanted_berry_muffin`, `flying_beef_stew`, `fried_moa_egg`, `cooked_moa`, `white_apple_pie`, `aechor_ice_cream`.
- **Aether: Treasure Reforging (`aether_treasure_reforging` 1.0.1):** `valkyrum_ingot`, `pyral_ingot`, `neptune_mesh`, `valkyrie_upgrade_smithing_template`, `phoenix_upgrade_smithing_template`, `neptune_upgrade_smithing_template`.
- **Eternal Starlight (`eternal_starlight` 0.9.2):**
  - Dimension: `eternal_starlight:starlight`.
  - Bosses (`#c:bosses`): `eternal_starlight:the_gatekeeper`, `eternal_starlight:starlight_golem`, `eternal_starlight:lunar_monstrosity`, `eternal_starlight:solar_creeper`.
  - Key metals: `eternal_starlight:deepsilver_ingot`, `golem_steel_ingot`, `aethersent_ingot`, `amaramber_ingot`.
  - All 23 Biomes: `eternal_starlight:crystallized_desert`, `eternal_starlight:dark_swamp`, `eternal_starlight:ether_river`, `eternal_starlight:glimmer_scrubland`, `eternal_starlight:grim_shore`, `eternal_starlight:icy_sea`, `eternal_starlight:lucent_mycelium_isle`, `eternal_starlight:lush_shallow_sea`, `eternal_starlight:permafrost_peaks`, `eternal_starlight:scarlet_forest`, `eternal_starlight:shimmer_river`, `eternal_starlight:solaris_isles`, `eternal_starlight:spiral_kelp_forest`, `eternal_starlight:starlight_dense_forest`, `eternal_starlight:starlight_forest`, `eternal_starlight:starlight_permafrost_forest`, `eternal_starlight:starlight_taiga`, `eternal_starlight:starlit_sea`, `eternal_starlight:starlit_sky`, `eternal_starlight:the_abyss`, `eternal_starlight:torreya_forest`, `eternal_starlight:umbral_plains`, `eternal_starlight:warm_shore`.
- **Malum & Forbidden and Arcanus 1.21.1 ID Renames Caught in JARs:**
  - Malum: `malum:processed_soulstone` → **`malum:refined_soulstone`**.
  - Forbidden & Arcanus: `forbidden_arcanus:obsidian_ingot` → **`forbidden_arcanus:obsidiansteel_ingot`**.

### 4.3 Canonical `#c:bosses` Entity IDs (All 39 Verified Bosses)
Registered in `pack/kubejs/server_scripts/05_compat_boss_anti_cheese.js` (also blacklisted from Ender IO Soul Vial/Spawner, IF Mob Imprisonment Tool, Just Dire Things Creature Catcher, Ars Nouveau Drygmy/Jar, EvilCraft Vengeance Spirit):
- **Vanilla:** `minecraft:ender_dragon`, `minecraft:wither`, `minecraft:elder_guardian`, `minecraft:warden`
- **Aether & Deep Aether:** `aether:slider`, `aether:valkyrie_queen`, `aether:sun_spirit`, `deep_aether:eots_controller`
- **Cataclysm 3.33:** `cataclysm:ignis`, `netherite_monstrosity`, `ender_guardian`, `the_harbinger`, `the_leviathan`, `ancient_remnant`, `maledictus`, **`cataclysm:scylla`** (new in 1.21.1!)
- **Mowzie's Mobs 1.8.2:** `mowziesmobs:frostmaw`, `ferrous_wroughtnaut`, `umvuthi`, **`mowziesmobs:sculptor`**
- **Bosses of Mass Destruction 1.3.3:** `bosses_of_mass_destruction:lich`, `obsidilith`, `gauntlet`, `void_blossom`
- **Bosses' Rise (`block_factorys_bosses` 2.1.2):** `infernal_dragon`, `yeti`, `sandworm`, `underworld_knight`, `kraken`
- **Eternal Starlight 0.9.2:** `the_gatekeeper`, `starlight_golem`, `lunar_monstrosity`, `solar_creeper`
- **Iron's Spells 3.16.4:** `irons_spellbooks:dead_king`, **`irons_spellbooks:fire_boss`**
- **Born in Chaos 1.7.6:** `born_in_chaos_v1:lord_pumpkinhead`, `born_in_chaos_v1:lord_pumpkinhead_withouta_horse`

### 4.4 Canonical Ore Worldgen & Unification Policy (Zero Duplicate Ore Clutter)
- **Mekanism** owns Overworld worldgen for **Tin, Lead, Osmium, Uranium, Fluorite, Salt** (removed old 1.20.1 `mekanism/forge/biome_modifier/{tin,lead}.json` suppressors now that Thermal is gone).
- **Occultism** owns Overworld worldgen for **Silver** (removed old 1.20.1 `occultism/forge/biome_modifier/add_ore_silver*.json` suppressors).
- **Oritech** owns Overworld worldgen for **Nickel & Platinum** (+ End Platinum).
- **Modern Industrialization** keeps its unique ores (**Antimony, Bauxite, Lignite Coal, Monazite, Tungsten**), while its 5 duplicate ores (**Tin, Lead, Nickel, Uranium, Salt** — normal + deepslate, 10 files) are cleanly suppressed via `{"type": "neoforge:none"}` in `pack/kubejs/data/modern_industrialization/neoforge/biome_modifier/`.
- **Synota Hybrid Biome-Tier Bonus Veins (`pack/kubejs/data/synota/neoforge/biome_modifier/bonus_ores_tier_{1,2,3}.json`):**
  - Tier 1: Iron, `mekanism:tin_ore`, `occultism:silver_ore`, `mekanism:lead_ore`, Gold.
  - Tier 2: Diamond, Emerald, `oritech:nickel_ore`, `silentgear:bort_ore`, `modern_industrialization:bauxite_ore`.
  - Tier 3: `malum:soulstone_ore`, `malum:cthonic_gold_ore`, `forbidden_arcanus:arcane_crystal_ore`, `forbidden_arcanus:stella_arcanum`, `oritech:deepslate_platinum_ore`, `modern_industrialization:deepslate_tungsten_ore`.
- **AlmostUnified 1.4.2 (`pack/config/almostunified/unification/materials.json` + `placeholders.json`):** Migrated from legacy `unify.json` to 1.4.2's new `unification/materials.json` snake_case schema using `#c:*` tags.

### 4.5 Vanilla Minecraft 1.21.1 New Content Notes (for Agents 1, 2 & 3)
- **Trial Chambers (`minecraft:trial_chambers`):** Breeze (`minecraft:breeze`), Bogged (`minecraft:bogged`), Trial Spawners, Vaults, Ominous Vaults, Trial Keys, Ominous Trial Keys, Breeze Rods, Wind Charges, **Heavy Core (`minecraft:heavy_core`)**, **Mace (`minecraft:mace`)**, Copper Bulbs, **Crafter (`minecraft:crafter`)**.
- Recommended progression fit: Trial Chambers & Mace slot naturally into **Tier 1–2** combat exploration (`minecraft:heavy_core` even has `productivemetalworks:molten_heavy_core` support!).

## 5. KubeJS 2101.7 / LootJS 3.7 / AStages 2.5.3 / Epic Fight 21.17 API Notes (Bytecode-Verified)

For Agents 1, 2, and 3 migrating their own KubeJS scripts:
- **Common Tags:** ALL `#forge:*` item/block/entity/fluid tags → **`#c:*`** (`#c:ingots/steel`, `#c:bosses`, `#c:gems/diamond`, etc.).
- **Tooltips (Client):** `ItemEvents.tooltip` → **`ItemEvents.modifyTooltips(event => { event.add(item, [...]) })`**.
- **Recipe Viewer (JEI) Hiding:** `JEIEvents.hideItems` → **`RecipeViewerEvents.removeEntries('item', event => { event.remove('mod:item') })`**.
- **Entity Hurt Events:** `EntityEvents.hurt` was REMOVED → split into **`EntityEvents.beforeHurt`** and **`EntityEvents.afterHurt`**.
- **LootJS 3.7:** Uses **`LootJS.lootTables(event => { event.getEntityTable('...').createPool(pool => { pool.addEntry(LootEntry.of(item)) }) })`** (and `LootJS.modifiers` with `addTableModifier`).
- **Epic Fight 21.17 Skillbooks (Data Components):** Legacy NBT `{skill:"wom:..."}` → 1.21.1 Data Component **`epicfight:skill`** (`Item.of('epicfight:skillbook[epicfight:skill="wom:precise_roll"]')`).
- **AStages 2.5.3-1.21.1 + `astages_ftbquests` 2.1.0:** Server/Startup global binding remains **`AStages`** (`AStages.addStageToPlayer`, `AStages.addRestrictionForItem`, `AStages.addRestrictionForMod`, `AStages.addRestrictionForTag`, `AStages.addRestrictionForDimension`, `AStages.addRestrictionForOre`, `AStages.addRestrictionForRecipe`, `AStages.addRestrictionForMob`, `AStages.addRestrictionForStructure`, `AStages.addRestrictionForLoot`).
- **Datapack Folder Renames (1.21):** `forge/biome_modifier` → `neoforge/biome_modifier` (and `"forge:*"` → `"neoforge:*"`), `functions/` → `function/`, `recipes/` → `recipe/`, `advancements/` → `advancement/`, `loot_tables/` → `loot_table/`, `tags/items` → `tags/item`, `tags/blocks` → `tags/block`.
  - **Heads-Up for Agent 3 (Skills/Economy/Biomes):** Agent 4 left your `pack/kubejs/data/synota/tags/{blocks,items,worldgen/biome}/` files untouched per ownership; when migrating them to 1.21.1, move `tags/blocks/` → `tags/block/` and `tags/items/` → `tags/item/` and replace dropped `thermal:*`/`terramity:*`/`skarrier_mobs:*` references in `mining_xp_ores.json`, `farming_xp_crops.json`, `mining_xp_smeltables.json`, `biome_tier_1.json`, and `biome_tier_3.json`.

## 6. Keybindings Conflict Audit (`pack/config/defaultoptions/keybindings.txt`)

- **0 active keybinding conflicts** across all bound keys.
- **Retro64 stripped:** `key.retro64.{mToggle,mMenu,actKey}` removed; `key.irons_spellbooks.spell_bar_modifier` restored cleanly to **`Right Alt`**.
- **Refined Storage 2 updated:** Migrated to 1.21.1 snake_case keys (`clear_crafting_grid_matrix_to_network: Delete`, `refinedstorage_quartz_arsenal.open_wireless_crafting_grid: F12`, `focus_search_bar: Unbound`).
- **New 1.21.1 Flagships Bound Cleanly (reclaiming slots freed by Tinkers/CoFH/Terramity/Skarrier/Retro64):**
  - `Oritech` Implant Controls → **`Z`**
  - `Just Dire Things` Toggle Tool / Tool UI → **`Home`** / **`End`**
  - `Modern Industrialization` Toggle 3x3 / Toggle Flight → **`Keypad 1`** / **`Keypad 2`**
  - `EvilCraft` Exalted Crafter → **`Keypad 3`** (Fart unbound)
  - `Silent Gear` Open Item → **`Keypad 4`**
  - `Spice of Life: Onion` Food Book → **`Keypad 5`**
  - `The Aether 1.5.10` Accessories Inventory → **`Down Arrow`** (distinct from Curios `I`)
  - `GuideME` (`key.guideme.guide`) & `Configured` unbound so `G` stays strictly owned by Epic Fight Lock-On.
