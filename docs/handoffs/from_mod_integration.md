# Handoff from Agent 4 — Mod Integration & Cross-Mod Polish (`feat/mod-integration`)

> **Status:** Wave 1 (33 Phase 3 mods) + Wave 2 (13 gameplay mods) + **Wave 3 (Phase 4 Mekanism suite + P0 keybind sweep + Phase 4 proof/convergence recipes)** Complete (**170 CurseForge mods + 2 local mods `synota_core` & `synota_oracle` = 172 JARs total**)  
> **Platform:** Minecraft `1.20.1` · Forge `47.4.29` · **Zero Create / Zero Flywheel / Zero AE2** · **Refined Storage** digital storage  
> **Verification:** Every Mod ID, item ID, block ID, ore ID, entity/boss ID, dimension ID, biome ID, structure ID, keybinding, and config key below was **extracted directly from the downloaded Phase 3, Wave 2 & Wave 3 JARs** and verified with zero missing mandatory dependencies (`META-INF/mods.toml` + `META-INF/jarjar/*.jar` audited).

---

## 1. Phase 3 Mod Roster (33 Newly Added Mods)

| CurseForge Slug | Display Name | Mod ID (`mods.toml`) | Project ID | File ID | JAR Filename | Side | Tier Placement |
| :--- | :--- | :--- | :---: | :---: | :--- | :---: | :--- |
| `aether` | The Aether *(JiJ: `cumulus_menus`, `nitrogen_internals`)* | `aether` | `255308` | `6134920` | `aether-1.20.1-1.5.2-neoforge.jar` | `both` | **Tier 2** |
| `aether-delight` | Aether Delight | `aetherdelight` | `961108` | `5029396` | `aether_delight_1.0.0_forge_1.20.1.jar` | `both` | **Tier 2** |
| `my-nethers-delight` | My Nether's Delight | `mynethersdelight` | `1003673` | `8636385` | `MyNethersDelight-1.20.1-1.10.4-backport.1.jar` | `both` | **Tier 3** |
| `lendercataclysm` | L_Ender's Cataclysm *(note exact slug!)* | `cataclysm` | `551586` | `8246047` | `L_Enders_Cataclysm-3.31.jar` | `both` | **Tiers 3–5** |
| `lionfish-api` | Lionfish API *(dep: Cataclysm)* | `lionfishapi` | `1001614` | `8095554` | `lionfishapi-3.0.jar` | `both` | Library |
| `thermal-expansion` | Thermal Expansion *(uses `thermal:` items)* | `thermal_expansion` | `69163` | `5372749` | `thermal_expansion-1.20.1-11.0.1.29.jar` | `both` | **Tier 2 Tech** |
| `thermal-dynamics` | Thermal Dynamics *(uses `thermal:` items)* | `thermal_dynamics` | `227443` | `5372747` | `thermal_dynamics-1.20.1-11.0.1.23.jar` | `both` | **Tier 2 Tech** |
| `thermal-cultivation` | Thermal Cultivation *(uses `thermal:` items)* | `thermal_cultivation` | `271835` | `5372746` | `thermal_cultivation-1.20.1-11.0.1.24.jar` | `both` | **Tier 2 Tech** |
| `mob-grinding-utils` | Mob Grinding Utils | `mob_grinding_utils` | `254241` | `5131447` | `mob_grinding_utils-1.20.1-1.1.0.jar` | `both` | **Tier 2 Tech** |
| `pipez` | Pipez | `pipez` | `443900` | `6945379` | `pipez-forge-1.20.1-1.2.26.jar` | `both` | **Tiers 2–3 Tech** |
| `ender-io` | Ender IO *(monolithic 6.x incl. RS Conduits)* | `enderio` | `64578` | `7726916` | `EnderIO-1.20.1-6.2.18-beta-all.jar` | `both` | **Tier 3 Tech** |
| `industrial-foregoing` | Industrial Foregoing | `industrialforegoing` | `266515` | `9664707` | `industrial-foregoing-1.20.1-3.5.28.jar` | `both` | **Tier 3 Tech** |
| `titanium` | Titanium *(dep: IF)* | `titanium` | `287342` | `9441193` | `titanium-1.20.1-3.8.37.jar` | `both` | Library |
| `refined-storage` | Refined Storage | `refinedstorage` | `243076` | `4844585` | `refinedstorage-1.12.4.jar` | `both` | **Tiers 3–4 Tech** |
| `refined-storage-addons` | Refined Storage Addons | `refinedstorageaddons` | `272302` | `4626171` | `refinedstorageaddons-0.10.0.jar` | `both` | **Tier 3 Tech** |
| `extrastorage` | ExtraStorage | `extrastorage` | `410168` | `5168999` | `ExtraStorage-1.20.1-4.0.7.jar` | `both` | **Tiers 3–4 Tech** |
| `edivadlib` | EdivadLib *(dep: ExtraStorage)* | `edivadlib` | `638508` | `4717006` | `EdivadLib-1.20.1-2.0.1.jar` | `both` | Library |
| `cable-tiers` | Cable Tiers | `cabletiers` | `454382` | `5104156` | `cabletiers-1.20.1-1.2.2.jar` | `both` | **Tiers 3–4 Tech** |
| `rsinfinitybooster` | RSInfinityBooster | `rsinfinitybooster` | `446870` | `9295459` | `rsinfinitybooster-forge-2.0.0+mc1.20.1.jar` | `both` | **Tiers 3–4 Tech** |
| `laserio` | LaserIO | `laserio` | `626839` | `5074767` | `laserio-1.6.8.jar` | `both` | **Tier 3 Tech** |
| `hostile-neural-networks` | Hostile Neural Networks | `hostilenetworks` | `552574` | `5895036` | `HostileNeuralNetworks-1.20.1-5.3.3.jar` | `both` | **Tier 3 Tech** |
| `placebo` | Placebo *(dep: HNN)* | `placebo` | `283644` | `6274231` | `Placebo-1.20.1-8.6.3.jar` | `both` | Library |
| `productivebees` | Productive Bees *(JiJ: `productivelib` 0.0.4)* | `productivebees` | `377897` | `5566102` | `productivebees-1.20.1-12.6.0.jar` | `both` | **Tier 3 Tech / Economy** |
| `botania` | Botania | `botania` | `225643` | `8901969` | `Botania-1.20.1-456-FORGE.jar` | `both` | **Tiers 2–4 Magic** |
| `occultism` | Occultism | `occultism` | `361026` | `8194681` | `occultism-1.20.1-1.158.0.jar` | `both` | **Tiers 3–4 Magic** |
| `modonomicon` | Modonomicon *(dep: Occultism)* | `modonomicon` | `538392` | `7446143` | `modonomicon-1.20.1-forge-1.79.3.jar` | `both` | Library |
| `smartbrainlib` | SmartBrainLib *(dep: Occultism)* | `smartbrainlib` | `661293` | `5654964` | `SmartBrainLib-forge-1.20.1-1.15.jar` | `both` | Library |
| `malum` | Malum | `malum` | `484064` | `6646111` | `malum-1.20.1-1.6.7.jar` | `both` | **Tier 3 Magic** |
| `lodestone` | Lodestone *(dep: Malum)* | `lodestone` | `616457` | `6213794` | `lodestone-1.20.1-1.6.4.1.jar` | `both` | Library |
| `forbidden-arcanus` | Forbidden and Arcanus | `forbidden_arcanus` | `309858` | `5198323` | `forbidden_arcanus-1.20.1-2.2.6.jar` | `both` | **Tiers 3–4 Magic** |
| `valhelsia-core` | Valhelsia Core *(dep: F&A)* | `valhelsia_core` | `416935` | `5189548` | `valhelsia_core-forge-1.20.1-1.1.2.jar` | `both` | Library |
| `enigmatic-legacy` | Enigmatic Legacy *(Curated & Strict)* | `enigmaticlegacy` | `336184` | `5600004` | `EnigmaticLegacy-2.30.1.jar` | `both` | **Tiers 3–4 Accessories** |
| `caelus` | Caelus API *(dep: Enigmatic Legacy)* | `caelus` | `308989` | `5281700` | `caelus-forge-3.2.0+1.20.1.jar` | `both` | Library |

> **Forge 1.20.1 Note on `aether-1.20.1-1.5.2-neoforge.jar`:** The Aether's 1.20.1 Forge release is distributed with `-neoforge` in the filename and works natively on Forge `47.4.x` (uses standard `curios` API; our top-level `curios-forge-5.14.1+1.20.1.jar` cleanly supersedes Aether's bundled JiJ `curios-5.6.1`).

---

## 2. Verified Dimensions, Biomes, Structures & Boss Entity IDs (For Agents 1 & 2)

### Dimensions
- **The Aether (Tier 2 gate — `tier_2_sky_and_steel`):** `aether:the_aether`
- **The Nether (Tier 3 gate — `tier_3_scorched_depths`):** `minecraft:the_nether` *(already gated in `02_astages_gating.js`)*
- **The End (Tier 4 gate — `tier_4_void_mastery`):** `minecraft:the_end` *(already gated in `02_astages_gating.js`)*

### Aether Biomes & Structures (For Agent 1 Biome Mapping / HUD Banners)
- **Biomes:** `aether:skyroot_forest`, `aether:skyroot_grove`, `aether:skyroot_meadow`, `aether:skyroot_woodland`
- **Structures:** `aether:bronze_dungeon`, `aether:silver_dungeon`, `aether:gold_dungeon`, `aether:large_aercloud`
- **Portal Block:** `aether:aether_portal`

### Cataclysm Structure Biome Tags (For Agent 1 Reference)
- Nether: `cataclysm:soul_black_smith_biomes` (Netherite Monstrosity), `cataclysm:burning_arena_biomes` (Ignis)
- End / Overworld Citadels: `cataclysm:ruined_citadel_biomes` (Ender Guardian), `cataclysm:ancient_factory_biomes` (The Harbinger), `cataclysm:sunken_city_biomes` (The Leviathan), `cataclysm:cursed_pyramid_biomes` (Ancient Remnant), `cataclysm:frosted_prison_biomes` (Maledictus), `cataclysm:acropolis_biomes` (Scylla)

### Exact Boss Entity IDs (100% JAR-Verified!)
> **CRITICAL FOR AGENT 2:** Note the `the_` prefix on `cataclysm:the_harbinger` and `cataclysm:the_leviathan`, and `botania:doppleganger` for the Guardian of Gaia! All bosses below are already protected in `05_compat_boss_anti_cheese.js` against Mob Swab, Soul Vial, Mob Imprisonment Tool, Mob Duplicator, Mob Crusher, Occultism Soul Gem, and Productive Bees amber encasing.

| Tier | Role | Exact Entity ID | Display Name | Key Boss Drops / Summon Items |
| :---: | :--- | :--- | :--- | :--- |
| **T2** | **Primary Gate Boss** (`boss_t2_sun_spirit_slain`) | `aether:sun_spirit` | Sun Spirit *(Gold Dungeon)* | `aether:gold_dungeon_key`, `aether:sun_altar` |
| **T2** | Side Boss (Bronze Dungeon) | `aether:slider` | Slider | `aether:bronze_dungeon_key` |
| **T2** | Side Boss (Silver Dungeon) | `aether:valkyrie_queen` | Valkyrie Queen | `aether:silver_dungeon_key`, `aether:valkyrie_lance`, `aether:valkyrie_cape` |
| **T3** | **Primary Gate Boss** (`boss_t3_nether_lord_slain`) | `cataclysm:netherite_monstrosity` | Netherite Monstrosity | `cataclysm:monstrous_horn`, locator: `cataclysm:monstrous_eye` |
| **T3** | **Primary Gate Boss (Alt/Bonus)** (`boss_t3_nether_lord_slain`) | `cataclysm:ignis` | Ignis | `cataclysm:ignitium_ingot`, `cataclysm:burning_ashes`, locator: `cataclysm:flame_eye` |
| **T4** | **Guardian** (`boss_t4_guardians_slain`) | `cataclysm:ender_guardian` | Ender Guardian | `cataclysm:void_core`, locator: `cataclysm:void_eye` |
| **T4** | **Guardian** (`boss_t4_guardians_slain`) | `cataclysm:the_harbinger` | The Harbinger | `cataclysm:witherite_ingot`, locator: `cataclysm:mech_eye` |
| **T4** | **Guardian** (`boss_t4_guardians_slain`) | `cataclysm:the_leviathan` | The Leviathan | `cataclysm:abyssal_egg`, locator: `cataclysm:abyss_eye` |
| **T4** | **Guardian** (`boss_t4_guardians_slain`) | `cataclysm:ancient_remnant` | Ancient Remnant | `cataclysm:remnant_skull`, locator: `cataclysm:desert_eye` |
| **T4** | **Guardian** (`boss_t4_guardians_slain`) | `cataclysm:maledictus` | Maledictus | `cataclysm:cursium_ingot`, locator: `cataclysm:cursed_eye` |
| **T4** | Bonus Cataclysm Boss (v3.31) | `cataclysm:scylla` | Scylla | `cataclysm:essence_of_the_storm`, `cataclysm:lacrima`, locator: `cataclysm:storm_eye` |
| **T4** | **Magic T4 Boss** | `botania:doppleganger` | Guardian of Gaia (I & II) | `botania:life_essence`, summon: `botania:terrasteel_ingot` / `botania:gaia_ingot` |

---

## 3. Verified Ore Block IDs & Disguise Recommendations (For Agent 2 `02b`/`02c` AStages Gating)

| Tier Stage | Ore Block ID | Recommended Disguise Block | Notes |
| :--- | :--- | :--- | :--- |
| `tier_2_sky_and_steel` | `aether:ambrosium_ore` | `aether:holystone` | Inside Aether (`aether:the_aether` is already Tier 2 gated) |
| `tier_2_sky_and_steel` | `aether:zanite_ore` | `aether:holystone` | Inside Aether |
| `tier_2_sky_and_steel` | `aether:gravitite_ore` | `aether:holystone` | Inside Aether |
| `tier_3_scorched_depths` | `occultism:iesnium_ore` | `minecraft:netherrack` | Nether ore; requires `occultism:iesnium_pickaxe` / `otherworld_goggles` |
| `tier_3_scorched_depths` | `malum:soulstone_ore` | `minecraft:stone` | Overworld soulstone ore |
| `tier_3_scorched_depths` | `malum:deepslate_soulstone_ore` | `minecraft:deepslate` | Deepslate soulstone ore |
| `tier_3_scorched_depths` | `malum:brilliant_stone` | `minecraft:stone` | Overworld brilliant ore |
| `tier_3_scorched_depths` | `malum:brilliant_deepslate` | `minecraft:deepslate` | Deepslate brilliant ore |
| `tier_3_scorched_depths` | `malum:cthonic_gold_ore` | `minecraft:deepslate` | Deep Malum gold ore |
| `tier_3_scorched_depths` | `malum:blazing_quartz_ore` | `minecraft:netherrack` | Nether Malum quartz ore |
| `tier_3_scorched_depths` | `malum:natural_quartz_ore` | `minecraft:stone` | Overworld Natural Quartz (note: tagged `#forge:gems/quartz` — gate to Tier 3 so Overworld quartz doesn't bypass Nether Quartz pacing!) |
| `tier_3_scorched_depths` | `malum:deepslate_quartz_ore` | `minecraft:deepslate` | Deepslate Natural Quartz |
| `tier_3_scorched_depths` | `forbidden_arcanus:arcane_crystal_ore` | `minecraft:stone` | Overworld F&A crystal ore |
| `tier_3_scorched_depths` | `forbidden_arcanus:deepslate_arcane_crystal_ore` | `minecraft:deepslate` | Deepslate F&A crystal ore |
| `tier_3_scorched_depths` | `forbidden_arcanus:xpetrified_ore` | `minecraft:stone` | Overworld XP ore |
| `tier_3_scorched_depths` | `forbidden_arcanus:stella_arcanum` | `minecraft:stone` | Rare explosive ore (`block_damage = false` configured!) |

> **Duplicate Silver Ore Handled:** `occultism:silver_ore` and `occultism:silver_ore_deepslate` worldgen are **disabled** via `pack/kubejs/data/occultism/forge/biome_modifier/add_ore_silver*.json` (`forge:none`) and hidden from JEI. Only `thermal:silver_ore` and `thermal:deepslate_silver_ore` (already Tier 1 gated) spawn in the Overworld.

---

## 4. Verified Key Stations, Items, Materials & Gear IDs by Tier (For Agents 2 & 3)

### Tier 2 — Sky & Steel (`tier_2_sky_and_steel`)
- **The Aether & Aether Delight:**
  - Stations: `aether:altar` (Enchanter), `aether:freezer`, `aether:incubator`, `aether:sun_altar`
  - Materials: `aether:ambrosium_shard`, `aether:zanite_gemstone`, `aether:enchanted_gravitite`, `aether:life_shard` *(capped at 5 in `aether-server.toml`)*
  - Gear: `aether:zanite_{pickaxe,axe,shovel,hoe,sword,helmet,chestplate,leggings,boots,gloves}`, `aether:gravitite_{pickaxe,axe,shovel,hoe,sword,helmet,chestplate,leggings,boots,gloves}`, `aether:valkyrie_{pickaxe,axe,shovel,hoe,lance,helmet,chestplate,leggings,boots,gloves,cape}`
  - Culinary (`aetherdelight`): `aetherdelight:quail_stew`, `aetherdelight:goldenleaf_salad`, `aetherdelight:luxbuds_salad`, `aetherdelight:cooked_aerfillet`, `aetherdelight:ambrosia_dew`, `aetherdelight:aetherflower_tea`, `aetherdelight:ambrosia_glazed_apple`, `aetherdelight:blueberry_pie_slice`, `aetherdelight:enchanted_pie_slice`
- **Tech T2 (`tech_t2_industrial`):**
  - Thermal Expansion: `thermal:machine_frame`, `thermal:rf_coil`, `thermal:dynamo_stirling`, `thermal:dynamo_magmatic`, `thermal:dynamo_compression`, `thermal:dynamo_gourmand`, `thermal:dynamo_lapidary`, `thermal:dynamo_numismatic`, `thermal:machine_pulverizer`, `thermal:machine_furnace`, `thermal:machine_smelter`, `thermal:machine_press`, `thermal:machine_centrifuge`, `thermal:machine_crucible`, `thermal:machine_chiller`, `thermal:machine_insolator`, `thermal:machine_sawmill`, `thermal:machine_crafter`, `thermal:machine_pyrolyzer`, `thermal:machine_refinery`
  - Thermal Dynamics: `thermal:energy_duct`, `thermal:fluid_duct`, `thermal:fluid_duct_windowed`, `thermal:servo_attachment`, `thermal:filter_attachment`, `thermal:turbo_servo_attachment`
  - Thermal Metals/Alloys: `thermal:invar_ingot`, `thermal:electrum_ingot`, `thermal:signalum_ingot`, `thermal:lumium_ingot`, `thermal:enderium_ingot`, `thermal:cured_rubber`, `thermal:iron_gear`, `thermal:gold_gear`, `thermal:diamond_gear`
  - Mob Grinding Utils: `mob_grinding_utils:saw` *(Mob Masher — recipe anchored in T2)*, `mob_grinding_utils:fan`, `mob_grinding_utils:absorption_hopper`, `mob_grinding_utils:dreadful_dirt`, `mob_grinding_utils:delightful_dirt`, `mob_grinding_utils:mob_swab`, `mob_grinding_utils:gm_chicken_feed`, `mob_grinding_utils:entity_spawner`
  - Pipez: `pipez:item_pipe`, `pipez:fluid_pipe`, `pipez:energy_pipe`, `pipez:universal_pipe`, `pipez:basic_upgrade`, `pipez:improved_upgrade` *(T2)*, `pipez:advanced_upgrade` *(T3)*, `pipez:ultimate_upgrade` *(T3–T4)*
- **Magic T2 (`magic_t2_botanical`):**
  - Botania: `botania:lexicon`, `botania:apothecary_default`, `botania:pure_daisy`, `botania:mana_pool`, `botania:diluted_pool`, `botania:mana_spreader`, `botania:runic_altar`, `botania:terra_plate`, `botania:manasteel_ingot`, `botania:mana_diamond`, `botania:mana_pearl`, `botania:terrasteel_ingot`, `botania:rune_{water,fire,earth,air,mana,spring,summer,autumn,winter}`

### Tier 3 — Scorched Depths (`tier_3_scorched_depths`)
- **My Nether's Delight (`mynethersdelight`):**
  - `mynethersdelight:nether_stove`, `mynethersdelight:crimson_stroganoff`, `mynethersdelight:fried_hoglin_chop`, `mynethersdelight:chilidog`, `mynethersdelight:plate_of_cold_striderloaf`, `mynethersdelight:fries_ghasta`, `mynethersdelight:stuffed_hoglin`, `mynethersdelight:bullet_pepper`
- **Tech T3 (`tech_t3_logistics`):**
  - **Ender IO:**
    - Machines: `enderio:primitive_alloy_smelter`, `enderio:alloy_smelter`, `enderio:sag_mill`, `enderio:slice_and_splice`, `enderio:soul_binder`, `enderio:powered_spawner`, `enderio:stirling_generator`, `enderio:vacuum_chest`, `enderio:xp_vacuum`, `enderio:travel_anchor`, `enderio:basic_capacitor_bank`, `enderio:advanced_capacitor_bank`, `enderio:vibrant_capacitor_bank`
    - Conduits: `enderio:energy_conduit`, `enderio:item_conduit`, `enderio:fluid_conduit`, `enderio:pressurized_fluid_conduit`, `enderio:ender_fluid_conduit`, `enderio:redstone_conduit`, `enderio:refined_storage_conduit` *(AE2 ME conduits removed & hidden!)*
    - Materials: `enderio:grains_of_infinity`, `enderio:iron_gear` *(Infinity Bimetal Gear — preserved from unification!)*, `enderio:energized_gear`, `enderio:vibrant_gear`, `enderio:dark_bimetal_gear`, `enderio:copper_alloy_ingot`, `enderio:conductive_alloy_ingot`, `enderio:energetic_alloy_ingot`, `enderio:vibrant_alloy_ingot`, `enderio:redstone_alloy_ingot`, `enderio:pulsating_alloy_ingot`, `enderio:dark_steel_ingot`, `enderio:soularium_ingot`, `enderio:end_steel_ingot` *(T4)*, `enderio:basic_capacitor`, `enderio:double_layer_capacitor`, `enderio:octadic_capacitor`, `enderio:empty_soul_vial`, `enderio:void_chassis`, `enderio:ensouled_chassis`
  - **Industrial Foregoing:**
    - Frames: `industrialforegoing:machine_frame_pity`, `industrialforegoing:machine_frame_simple`, `industrialforegoing:machine_frame_advanced`, `industrialforegoing:machine_frame_supreme` *(T4)*
    - Machines: `industrialforegoing:fluid_extractor`, `industrialforegoing:latex_processing_unit`, `industrialforegoing:dissolution_chamber`, `industrialforegoing:mob_slaughter_factory`, `industrialforegoing:mob_crusher`, `industrialforegoing:mob_duplicator`, `industrialforegoing:ore_laser_base`, `industrialforegoing:fluid_laser_base`, `industrialforegoing:laser_drill`, `industrialforegoing:stasis_chamber`, `industrialforegoing:enchantment_extractor`, `industrialforegoing:enchantment_applicator`
    - Materials/Tools: `industrialforegoing:plastic`, `industrialforegoing:dryrubber`, `industrialforegoing:pink_slime`, `industrialforegoing:pink_slime_ingot`, `industrialforegoing:mob_imprisonment_tool`, `industrialforegoing:infinity_drill`, `industrialforegoing:infinity_hammer`, `industrialforegoing:infinity_backpack` *(T4)*
  - **Refined Storage + Addons:**
    - Core: `refinedstorage:machine_casing`, `refinedstorage:controller`, `refinedstorage:disk_drive`, `refinedstorage:grid`, `refinedstorage:crafting_grid`, `refinedstorage:pattern_grid`, `refinedstorage:fluid_grid`, `refinedstorage:crafter`, `refinedstorage:crafter_manager`, `refinedstorage:cable`, `refinedstorage:importer`, `refinedstorage:exporter`, `refinedstorage:external_storage`, `refinedstorage:wireless_transmitter`, `refinedstorage:network_transmitter`, `refinedstorage:network_receiver`
    - Materials/Disks: `refinedstorage:silicon` *(canonical `#forge:silicon`)*, `refinedstorage:quartz_enriched_iron`, `refinedstorage:basic_processor`, `refinedstorage:improved_processor`, `refinedstorage:advanced_processor`, `refinedstorage:{1k,4k,16k,64k}_storage_disk`, `refinedstorageaddons:wireless_crafting_grid`
    - Addons: `extrastorage:{iron,gold,diamond,netherite}_crafter`, `extrastorage:disk_{256k,1024k,4096k,16384k}`, `cabletiers:{elite,ultra,mega}_{importer,exporter,constructor,destructor,interface,requester}`, `rsinfinitybooster:infinity_card` *(late T3)*, `rsinfinitybooster:dimension_card` *(T4 End)*
  - **LaserIO:** `laserio:laser_node`, `laserio:laser_connector`, `laserio:laser_connector_advanced`, `laserio:laser_wrench`, `laserio:logic_chip`, `laserio:card_{item,fluid,energy,redstone}`, `laserio:overclocker_card`, `laserio:overclocker_node`
  - **Hostile Neural Networks:** `hostilenetworks:sim_chamber`, `hostilenetworks:loot_fabricator`, `hostilenetworks:deep_learner`, `hostilenetworks:blank_data_model`, `hostilenetworks:prediction_matrix`, `hostilenetworks:overworld_prediction`, `hostilenetworks:nether_prediction`, `hostilenetworks:end_prediction`
  - **Productive Bees:** `productivebees:advanced_oak_beehive`, `productivebees:expansion_box_oak`, `productivebees:centrifuge`, `productivebees:powered_centrifuge`, `productivebees:heated_centrifuge`, `productivebees:incubator`, `productivebees:breeding_chamber`, `productivebees:gene_indexer`, `productivebees:honey_treat`, `productivebees:bee_cage`, `productivebees:sturdy_bee_cage`, `productivebees:upgrade_simulator` *(Server-friendly QoL recipe added!)*, `productivebees:upgrade_productivity{,_2,_3,_4}`, `productivebees:upgrade_time`
- **Magic T3 (`magic_t3_occult`):**
  - **Occultism:** `occultism:dictionary_of_spirits`, `occultism:divination_rod`, `occultism:otherstone`, `occultism:otherworld_goggles`, `occultism:sacrificial_bowl`, `occultism:golden_sacrificial_bowl`, `occultism:chalk_{white,gold,purple,red}`, `occultism:storage_controller`, `occultism:storage_stabilizer_tier{1,2,3,4}`, `occultism:storage_remote`, `occultism:satchel`, `occultism:dimensional_mineshaft`, `occultism:miner_{foliot_unspecialized,djinni_ores,afrit_deeps,marid_master}`, `occultism:spirit_attuned_gem`, `occultism:iesnium_ingot`, `occultism:iesnium_pickaxe`, `occultism:afrit_essence`, `occultism:soul_gem`
  - **Malum:** `malum:encyclopedia_arcana`, `malum:spirit_altar`, `malum:spirit_crucible`, `malum:spirit_jar`, `malum:runic_workbench`, `malum:crude_scythe`, `malum:soul_stained_steel_scythe`, `malum:soul_stained_steel_ingot`, `malum:hallowed_gold_ingot`, `malum:malignant_pewter_ingot`, `malum:hex_ash`, `malum:raw_soulstone`, `malum:refined_soulstone`, `malum:{sacred,wicked,arcane,eldritch,aerial,aqueous,earthen,infernal}_spirit`
  - **Forbidden & Arcanus:** `forbidden_arcanus:arcane_crystal`, `forbidden_arcanus:arcane_crystal_dust`, `forbidden_arcanus:mundabitur_dust`, `forbidden_arcanus:corrupti_dust`, `forbidden_arcanus:deorum_ingot`, `forbidden_arcanus:obsidian_ingot`, `forbidden_arcanus:darkstone`, `forbidden_arcanus:arcane_chiseled_polished_darkstone`, `forbidden_arcanus:hephaestus_forge` *(T3 setup, T4 maxed)*, `forbidden_arcanus:darkstone_pedestal`, `forbidden_arcanus:aureal_bottle`, `forbidden_arcanus:orb_of_temporary_flight` *(re-recipied for T3)*, `forbidden_arcanus:stellarite_piece`, `forbidden_arcanus:dark_matter`, `forbidden_arcanus:eternal_stella` *(T4; single-use)*, `forbidden_arcanus:dark_nether_star` *(T4)*
  - **Botania (T3 Elven / T4 Gaia):** `botania:alfheim_portal`, `botania:elementium_ingot`, `botania:dragonstone`, `botania:dreamwood`, `botania:gaia_pylon`, `botania:gaia_ingot`, `botania:life_essence`
- **Enigmatic Legacy (Curated & Strict — Tier 3–4 Opt-In Accessories):**
  - **Enabled & Safe for Quests/Market:** `enigmaticlegacy:the_acknowledgment`, `enigmaticlegacy:cursed_ring` *(Opt-in Tier 3 craft; NEVER given on spawn!)*, `enigmaticlegacy:cursed_scroll` *(tuned)*, `enigmaticlegacy:ender_ring`, `enigmaticlegacy:magnet_ring`, `enigmaticlegacy:super_magnet_ring`, `enigmaticlegacy:mining_charm`, `enigmaticlegacy:monster_charm`, `enigmaticlegacy:berserk_charm`, `enigmaticlegacy:xp_scroll`, `enigmaticlegacy:golem_heart`, `enigmaticlegacy:blazing_core`, `enigmaticlegacy:ocean_stone`, `enigmaticlegacy:eye_of_nebula`, `enigmaticlegacy:void_pearl`, `enigmaticlegacy:angel_blessing`, `enigmaticlegacy:twisted_mirror`, `enigmaticlegacy:forbidden_axe`
  - **DISABLED (Do NOT put in quests/Market/loot!):** `enigmatic_amulet`, `ascension_amulet`, `deception_amulet`, `escape_scroll`, `heaven_scroll`, `fabulous_scroll`, `extradimensional_eye`, `forbidden_fruit`, `the_cube`, `desolation_ring`, `the_infinitum`, `astral_breaker`, and all `etherium_*` armor/tools.

### Recommended Verified Ingredients for Agent 2's Phase 3 Proofs (Once Registered in `00_synota_items.js`)
- `synota:tech_proof_t2`: `thermal:machine_frame` + `thermal:signalum_ingot` + `thermal:invar_ingot` + `thermal:rf_coil`
- `synota:magic_proof_t2`: `botania:terrasteel_ingot` + `botania:rune_mana` + `ars_nouveau:source_gem_block` + `aether:enchanted_gravitite`
- `synota:tech_proof_t3`: `refinedstorage:advanced_processor` + `enderio:vibrant_alloy_ingot` + `enderio:dark_steel_ingot` + `industrialforegoing:pink_slime_ingot` + `industrialforegoing:plastic`
- `synota:magic_proof_t3`: `occultism:iesnium_ingot` + `malum:soul_stained_steel_ingot` + `botania:elementium_ingot` + `forbidden_arcanus:deorum_ingot`

---

## 5. Unification, Config Tuning & Cross-Mod Scripts Summary

### Unification (`pack/config/almostunified/unify.json`)
- Priority order: `minecraft` > `thermal` > `tconstruct` > `refinedstorage` > `enderio` > `industrialforegoing` > `ars_nouveau` > `irons_spellbooks` > `botania` > `occultism` > `malum` > `forbidden_arcanus` > `productivebees`.
- Unified `forge:silicon` -> `refinedstorage:silicon`, `forge:dusts/{iron,gold,copper,tin,silver,coal,lapis,quartz,obsidian,ender_pearl}` -> `thermal` / `enderio`, `forge:gears/{iron,gold,diamond}` -> `thermal`, and all Silver tags -> `thermal`.
- **Protected Exclusions:**
  - `ignoredTags`: `forge:storage_blocks/quartz` *(preserves Botania's 7 decorative quartz blocks!)*, `forge:storage_blocks/obsidian` *(preserves F&A processed obsidian)*.
  - `ignoredItems`: `enderio:iron_gear` *(preserves Ender IO Infinity Bimetal Gear progression!)*, `malum:natural_quartz` *(preserves Malum Overworld Natural Quartz)*.

### New Modular KubeJS Scripts (`var`-only compliant!)
- `pack/kubejs/server_scripts/05_compat_boss_anti_cheese.js` — Boss blacklists across MGU, Ender IO, IF, Occultism, Productive Bees, and `#forge:bosses`.
- `pack/kubejs/server_scripts/05_compat_enigmatic_legacy.js` — Strips Day-1 Enigmatic Legacy spawn gifts, removes disabled OP recipes, adds opt-in T3 `cursed_ring` & `the_acknowledgment` crafts.
- `pack/kubejs/server_scripts/05_compat_refined_storage.js` — Removes AE2 ME conduits (`enderio:me_conduit`, `dense_me_conduit`), silicon bridge, gates `rsinfinitybooster:infinity_card` (late T3) & `dimension_card` (T4 End).
- `pack/kubejs/server_scripts/05_compat_tech_tier2_3.js` — Thermal <-> IF rubber/plastic bridge, Productive Bees Simulation Upgrade QoL recipe, MGU Mob Masher T2 anchor, HNN T3 tech anchor.
- `pack/kubejs/server_scripts/05_compat_magic_tier2_3.js` — Adds Aether Delight & My Nether's Delight meals to `#synota:hearty_meals`, Occultism silver fallback bridge, F&A Orb of Temporary Flight T3 recipe, and Early/Mid Magitech Synergy bridges.
- `pack/kubejs/client_scripts/00_synota_tooltips.js` & `01_jei_cleanup.js` — Tier 2–4 JEI tooltips and JEI hiding of disabled Enigmatic Legacy items, AE2 conduits, suppressed Occultism silver ores, and deprecated `tinydryrubber`.

### Gameplay Configs Created
- `pack/config/enigmaticlegacy-common.omniconf` (Curated & Strict; `CrashOnUnnamedPool=false`, `CustomDungeonLootEnabled=false`, `SoulCrystalsMode=0`, `CursedRingDontTouchMyBees=true`, OP items disabled)
- `pack/config/aether-common.toml`, `pack/config/aether-client.toml`, `pack/defaultconfigs/aether-server.toml` (Curios menu unified, duplicate Aether accessory button hidden, no ruined portals / Day-1 portal frame, Life Shards capped at 5)
- `pack/config/forbidden_arcanus-common.toml` (`stella_arcanum.block_damage = false`, `orb_of_temporary_flight.time = 2400`, `eternal_stella.uses = 1`)
- `pack/defaultconfigs/productivebees-server.toml` (`allowBeeSimulation = true`, `disableWanderGoal = true`, `enableResinBeeEncasing = false`, `hiveTickRate = 600`, unified `preferredTagSource`)
- `pack/defaultconfigs/rsinfinitybooster-server.toml` (`infinityCard = 2000 FE/t`, `dimensionCard = 8000 FE/t`, `chunkLoadingEnabled = false` — delegate to FTB Chunks)
- `pack/config/hostilenetworks.cfg` (`Sim Chamber Upgrades Model = 2`)
- `pack/defaultconfigs/occultism-server.toml` (`ritualDurationMultiplier = 0.85`)
- `pack/config/defaultoptions/keybindings.txt` — Updated with all 39 JAR-verified Phase 3 keybinds; **0 conflicts** across all 40 bound keys & vanilla/FTB defaults.

---

## 6. Watchpoints for Agent 5 (Visuals & Performance)
- **Malum + Lodestone + Oculus Shaders:** Lodestone uses custom translucent particle/lighting render passes; verify shaderpacks (e.g., Complementary Unbound/Reimagined) around Malum Spirit Altars & Totems. Runs smoothly with shaders disabled.
- **The Aether Skybox + Oculus:** If any shaderpack clashes with Aether's custom skybox, `pack/config/aether-client.toml` exposes `"Disables Aether custom skybox"`.
- **Productive Bees TPS:** Already pre-tuned (`disableWanderGoal = true`, `allowBeeSimulation = true`, `hiveTickRate = 600`) for low-end clients and 4–6 player servers.
- **Enigmatic Legacy + Epic Fight `20.15.2`:** Watch `latest.log` during first integrated launch for any unused texture warning from Enigmatic Legacy; add a tiny client-side resourcepack override if needed.

---

# Wave 2 Addendum — P0 Recipe Fixes, Agent 5 Requests & Curated Gameplay Additions

> **Base:** Fast-forwarded to `main` (`9b6cd7d`, `138` baseline CF mods) + **13 Wave 2 CurseForge mods** = **`151` CurseForge mods + `1` local mod `synota_core` (`152` JARs total)**  
> **Dependencies:** `0` missing mandatory dependencies across all 13 new JARs.

---

## 7. Wave 2 Mod Roster (13 Newly Added Mods)

| CurseForge Slug | Display Name | Mod ID (`mods.toml`) | Project ID | File ID | JAR Filename | Side | Tier / Role |
| :--- | :--- | :--- | :---: | :---: | :--- | :---: | :--- |
| `serene-seasons` | Serene Seasons *(Agent 5 request)* | `sereneseasons` | `291874` | `8246702` | `SereneSeasons-forge-1.20.1-9.1.0.3.jar` | `both` | Atmosphere (All Tiers, `seasonal_crops = false`) |
| `glitchcore` | GlitchCore *(dep: Serene Seasons)* | `glitchcore` | `955399` | `5787839` | `GlitchCore-forge-1.20.1-0.0.1.1.jar` | `both` | Library |
| `naturalist` | Naturalist *(Agent 5 request; uses `geckolib`)* | `naturalist` | `627986` | `9289192` | `naturalist-2.0.9-forge-1.20.1.jar` | `both` | Overworld Wildlife / Culinary (T0+) |
| `dusty-decorations` | Dusty Decorations *(uses `geckolib`)* | `dustydecorations` | `843344` | `7917126` | `DustyDecorations_1.20.1Forge_V1.13.jar` | `both` | Rustic Building / Decor (T0+) |
| `domestication-innovation` | Domestication Innovation | `domesticationinnovation` | `591149` | `4911955` | `domesticationinnovation-1.7.1-1.20.1.jar` | `both` | Pet Companions / Enchants (T0–T2) |
| `citadel` | Citadel *(dep: Domestication Innovation)* | `citadel` | `331936` | `7476570` | `citadel-2.6.3-1.20.1.jar` | `both` | Library |
| `streams-reflowing` | Streams Reflowing *(JiJ: `mixinextras-0.4.1`)* | `streamsreflowing` | `1581408` | `9639262` | `StreamsReflowing-1.20.1-forge-2.17.5.jar` | `both` | Flowing Overworld Rivers / Worldgen |
| `animal-weight` | Animal Weights | `animalweights` | `1544774` | `8974820` | `animalweights-1.20.1-Forge-1.2.1.jar` | `both` | Livestock Care / Husbandry (T0+) |
| `nyfs-spiders` | Nyf's Spiders *(JiJ: `awcapi-1.0.3`)* | `nyfsspiders` | `686058` | `9013691` | `nyfsspiders-Forge-1.20.1-3.0.2.jar` | `both` | Improved Spider Climbing AI |
| `skarrier-mobs` | Skarrier Mobs *(uses `geckolib`)* | `skarrier_mobs` | `1566041` | `9543936` | `skarrier_mobs-1.1.3-forge-1.20.1.jar` | `both` | **Tiers 2–4 Combat / Bosses** *(Needs Agent 2/3 gating!)* |
| `hands-on-delight` | Hands-On Delight *(3D FD cooking)* | `handson_delight` | `1790221` | `9770852` | `handson_delight-forge-1.20.1-1.7.0.jar` | `both` | Culinary Immersion (T0+; crafting recipes kept!) |
| `diegesis` | Diegesis *(dep: Hands-On Delight)* | `diegesis` | `1790227` | `9823842` | `diegesis-forge-1.20.1-1.0.0-beta.19.4.jar` | `both` | Library *(Flagged for Agent 5 render smoke test)* |
| `terramity` | Terramity *(uses `curios`, `caelus`, `patchouli`, `geckolib`)* | `terramity` | `1084134` | `6054971` | `terramity-0.9.8-forge-1.20.1.jar` | `both` | **Tiers 2–5 Expansion** *(Needs Agent 2/3 gating!)* |

> **Already Installed / Skipped User Wishlist Items:**
> - **Waystones:** Already installed (`waystones-forge-1.20.1-14.1.21.jar`, balanced recipe in `03_recipes_and_unification.js`).
> - **Cosy Critters & Creepy Crawlies:** Skipped by user agreement (avoids 4–6 player server TPS ambient entity bloat alongside `naturalist`).
> - **Punchy! Moves + Fluid & Foolish:** Skipped (hard skeleton/camera animation conflict with `epic-fight-20.15.2`).
> - **ImmersiveVFX:** Skipped (no Minecraft `1.20.1` Forge build exists).
> - **Create: Sky:** Skipped (violates Zero Create hard rule; `Simple Clouds` recommended to Agent 5 instead — see §11).
> - **Client-Only Visual/UI Wishlist Mods** (`Particular Reforged`, `3D Maps`, `AFK Cinematics`, `Undertale Death Screen`, `Studious Keybinds`, `Simple Clouds`): Handed off to Agent 5 in §11.

---

## 8. Confirmed Agent 2 P0 Fixes & Extra Verified Phase 3 Starter IDs

### A. All Agent 2 P0 Tier 0–2 Recipe Fixes & Phase 3 Proof Recipes Applied
- **Tier 0 (`03_recipes_and_unification.js`):**
  - `farmersdelight:cooking_pot` — Added Tier 0 Copper + Bricks + Wooden Shovel + Bowl recipe (`synota:crafting/cooking_pot_copper_t0`), while retaining classic Iron + Water Bucket as an alt recipe (`synota:crafting/cooking_pot_iron_alt`).
  - `bountiful:bountyboard` — Replaced Diamond recipe with Tier 0 Planks + Logs + Paper + Copper Ingot (`synota:crafting/bountyboard_copper_t0`).
  - `synota:guild_catchup_t1` — **Removed** crafting recipe completely; all Catch-Up Charters (`guild_catchup_t1/t2/t3`) are strictly Market-only.
- **Tier 1 Magic Stations (`03_recipes_and_unification.js`):**
  - `irons_spellbooks:scroll_forge` — Overworld T1 recipe (Polished Deepslate + Arcane Essence + Amethyst Block + Copper Ingot).
  - `irons_spellbooks:arcane_anvil` — Overworld T1 recipe (Amethyst Block + Arcane Essence + Polished Deepslate + Anvil).
  - `irons_spellbooks:alchemist_cauldron` — Overworld T1 recipe (Iron Ingots + Cauldron + Arcane Essence + Gold Ingots).
  - `ars_nouveau:enchanting_apparatus` — Overworld T1 recipe (Gold Nuggets + Sourcestone + Gold Ingots + Source Gem Block).
- **Tier 2 Pre-Nether Bridges (`03_recipes_and_unification.js` & `05_compat_magic_tier2_3.js`):**
  - `minecraft:glowstone_dust` (x4) — Pre-Nether synthesis from Redstone + Gold Nuggets + Amethyst Shard (`synota:crafting/pre_nether_glowstone_dust`).
  - `ars_nouveau:apprentice_spell_book` — Replaced `ars_nouveau:apprentice_spell_book_upgrade` using exact `ars_nouveau:book_upgrade` type (preserves player spells/NBT!) with Novice Spell Book + Obsidian + 2× Diamond + 2× `aether:zanite_gemstone` + 2× `aether:ambrosium_shard` + `ars_nouveau:source_gem_block`.
  - `botania:rune_fire` (x2) — Added Pre-Nether `botania:runic_altar` alt recipe using `aether:ambrosium_shard` + `minecraft:bricks` + Gunpowder + Mana Dust + Manasteel (`synota:compat/botania_rune_fire_pre_nether`).
  - `botania:spark` — Added Pre-Nether craft using `aether:ambrosium_shard` + `#botania:petals` + Gold Nugget (`synota:compat/botania_spark_pre_nether`).
- **Phase 3 Branch Proof Recipes (`03_recipes_and_unification.js`):**
  - `synota:tech_proof_t2` — `#forge:ingots/invar` + `thermal:signalum_ingot` + `thermal:rf_coil` + `thermal:machine_frame` + `#forge:gears/iron`
  - `synota:magic_proof_t2` — `aether:ambrosium_shard` + `botania:terrasteel_ingot` + `botania:rune_mana` + `ars_nouveau:source_gem_block` + `irons_spellbooks:arcane_essence` + `aether:enchanted_gravitite`
  - `synota:tech_proof_t3` — `enderio:dark_steel_ingot` + `enderio:vibrant_alloy_ingot` + `industrialforegoing:plastic` + `industrialforegoing:pink_slime_ingot` + `refinedstorage:advanced_processor`
  - `synota:magic_proof_t3` — `occultism:iesnium_ingot` + `malum:soul_stained_steel_ingot` + `forbidden_arcanus:deorum_ingot` + `forbidden_arcanus:arcane_crystal` + `botania:elementium_ingot`

### B. Extra Verified Phase 3 Starter & Gear IDs (Answering `from_quests_gating.md` §3D)
- **The Aether (extra dungeon sets):** `aether:neptune_{helmet,chestplate,leggings,boots,gloves}`, `aether:phoenix_{helmet,chestplate,leggings,boots,gloves,bow}`
- **Thermal Dynamics & Foundation Note:** Thermal Dynamics `11.0.1.23` has **NO `item_duct`** in 1.20.1 — use `thermal:energy_duct`, `thermal:fluid_duct`, `thermal:fluid_duct_windowed` for energy/fluid and **`pipez:item_pipe`** + **`pipez:wrench`** for Tier 2 item transport! Thermal Foundation provides `thermal:wrench` and Integral Components (`thermal:upgrade_augment_1`, `thermal:upgrade_augment_2`, `thermal:upgrade_augment_3`).
- **Botania (exact starter & tool IDs — watch suffixes!):** `botania:livingrock`, `botania:livingwood_log`, `botania:livingwood_twig`, `botania:twig_wand`, `botania:dreamwood_wand`, `botania:endoflame`, `botania:floating_endoflame`, `botania:hopperhock`, `botania:floating_hopperhock`, `botania:travel_belt`, `botania:super_travel_belt`, `botania:manasteel_{helmet,chestplate,leggings,boots,sword,pick,axe,shovel,hoe}`, `botania:terrasteel_{helmet,chestplate,leggings,boots}`, `botania:terra_{sword,pick,axe}` *(NOT `terrasteel_sword`/`manasteel_pickaxe`!)*, `botania:elementium_{helmet,chestplate,leggings,boots,sword,pickaxe,axe,shovel,hoe}`.
- **Occultism (starters):** `occultism:datura_seeds` (Demon's Dream Seeds), `occultism:datura` (Demon's Dream Fruit).
- **Malum (starters):** `malum:runewood_item_pedestal`, `malum:soulwood_item_pedestal`, `malum:runewood_totem_base`, `malum:soulwood_totem_base`, `malum:ritual_plinth`.
- **Forbidden & Arcanus (starters & armor):** `forbidden_arcanus:clibano_core`, `forbidden_arcanus:reinforced_deorum_{sword,pickaxe,axe,shovel,hoe}`, `forbidden_arcanus:draco_arcanus_{helmet,chestplate,leggings,boots,sword,pickaxe,axe,shovel,hoe,staff,scepter}`, `forbidden_arcanus:tyr_{helmet,chestplate,leggings,boots}`, `forbidden_arcanus:mortem_{helmet,chestplate,leggings,boots}`.
- **Ender IO (starter tool):** `enderio:yeta_wrench`.
- **Cataclysm Signature Boss Gear (T3–T5 gating):** `cataclysm:ignitium_{helmet,chestplate,elytra_chestplate,leggings,boots,upgrade_smithing_template}`, `cataclysm:cursium_{helmet,chestplate,leggings,boots,upgrade_smithing_template}`, `cataclysm:the_incinerator`, `cataclysm:the_annihilator`, `cataclysm:the_immolator`, `cataclysm:bulwark_of_the_flame`, `cataclysm:infernal_forge`, `cataclysm:void_forge`, `cataclysm:gauntlet_of_{guard,bulwark,maelstrom}`, `cataclysm:meat_shredder`, `cataclysm:laser_gatling`, `cataclysm:wither_assault_shoulder_weapon`, `cataclysm:tidal_claws`, `cataclysm:soul_render`, `cataclysm:ceraunus`, `cataclysm:astrape`.
- **Weapons of Miracles (`wom:*`):** Already JAR-verified in `docs/handoffs/from_integrator.md` §2.

---

## 9. Verified Wave 2 IDs for Gating, Quests & Economy (Agents 1, 2 & 3)

### A. Terramity (`terramity-0.9.8-forge-1.20.1.jar`) — Needs Tier 2–5 Curation & Gating!
- **Curios Safety Verified:** Terramity does **NOT** inject custom Curios entity slot counts (maps trinkets only into standard `belt`/`charm`/`hands`/`head`/`necklace`/`ring` tags), so Synota's boss-gated Curios slot progression stays 100% intact.
- **Config Tuned (`pack/config/TerramityCommonConfig.toml`):** `Multiplayer Boss Health Scaling = true`, `Can Bosses Despawn = false`, `MobGriefing = false`.
- **Guidebook:** `patchouli:guide_book` with NBT `{"patchouli:book":"terramity:terramity_guidebook"}` (directory `terramity_guidebook`).
- **10 Bosses & Mini-Bosses (all protected in `05_compat_boss_anti_cheese.js`):**
  - **Tier 2–3 (Overworld / Early Progression):** `terramity:gob` (Gnome King — drops `dimlite_upgrade_smithing_template`, `virentium_upgrade_smithing_template`), `terramity:super_sniffer` (drops `cosmilite_upgrade_smithing_template`, `virentium_upgrade_smithing_template`), `terramity:duskrok`
  - **Tier 3 (Nether / Spire):** `terramity:hellrok`, `terramity:trial_guardian` (Trial Spire — drops `hellspec_upgrade_smithing_template`, `conductite_upgrade_smithing_template`, `void_upgrade_smithing_template`)
  - **Tier 4–5 (End / Apex):** `terramity:ultra_sniffer` (drops `black_matter`, `prismatic_jewel`, `antiprism`, endgame templates), `terramity:gundalf`, `terramity:enchanter_merlin`, `terramity:sorceress_circe` (Shadow Wizards), `terramity:virtue`
- **18 Ore Blocks (for Agent 2 AStages ore disguising!):**
  - *Overworld (recommend T2–T3 gating):* `terramity:sapphire_ore` (`stone`), `terramity:deepslate_sapphire_ore` (`deepslate`), `terramity:topaz_ore` (`stone`), `terramity:deepslate_topaz_ore` (`deepslate`), `terramity:deepslate_dimlite_ore` (`deepslate`), `terramity:deepslate_iridescent_ore` (`deepslate`), `terramity:deepslate_iridium_ore` (`deepslate`), `terramity:gaianite_cluster_ore` (`deepslate`)
  - *Nether (T3):* `terramity:nether_ruby_ore`, `terramity:igneo_ruby_ore`, `terramity:nether_iridium_ore`, `terramity:daemonium_ore` (`netherrack`)
  - *End / Bedrock / Apex (T4–T5):* `terramity:end_onyx_ore`, `terramity:end_iridium_ore`, `terramity:cosmic_ore`, `terramity:profaned_ore`, `terramity:bedrock_black_matter_ore`, `terramity:decayed_black_matter_ore`
- **Key Progression Metals, Gems & Templates:**
  - Gems: `terramity:sapphire`, `terramity:topaz`, `terramity:ruby`, `terramity:onyx`, `terramity:iridium`, `terramity:iridium_chunk`, `terramity:prismatic_jewel`, `terramity:antiprism`
  - Metals/Alloys: `terramity:dimlite_ingot`, `terramity:virentium_alloy_ingot`, `terramity:cosmilite_ingot`, `terramity:hellspec_alloy`, `terramity:conductite`, `terramity:void_alloy`, `terramity:nyxium`, `terramity:reverium`, `terramity:exodium_superalloy`, `terramity:profanum`, `terramity:black_matter`
  - Smithing Templates: `terramity:{dimlite,virentium,cosmilite,hellspec,conductite,void}_upgrade_smithing_template`
- **17 Structures:** `terramity:{ancient_outcrop,chthonian_breach,chthonic_cathedral,chthonic_dungeon,court_of_gnomes,fairy_fountain,fire_lookout_tower,infested_laboratory,mausoleum,mudhut,overgrown_facility,prismatic_pond,snow_fort,subterranean_shrine,suspicious_shrine,sword_shrine,trial_spire}`
- **Economy & Anti-Skip Watchpoints for Agents 2 & 3:** Gate Terramity firearms (`terramity:advanced_pistol`, `anti_material_rifle`, `antimatter_rifle`, etc.), explosives (`antimatter_bomb`, `black_hole_bomb`), `terramity:warp_whistle`, `terramity:ocarina_of_power`, and `terramity:slot_machine` appropriately across Tiers 2–5 so Overworld chest loot doesn't bypass Tier 1–2 pacing or Lightman's Currency economy!

### B. Skarrier Mobs (`skarrier_mobs-1.1.3-forge-1.20.1.jar`) — Needs Tier 2–4 Combat & Drop Integration!
- **9 Boss / Elite Entity IDs (all protected in `05_compat_boss_anti_cheese.js`):**
  - `skarrier_mobs:endorah_body`, `skarrier_mobs:endorah_head_main`, `skarrier_mobs:endorah_head_main_flying` *(Endorah — Tier 4 End boss)*
  - `skarrier_mobs:grave_construct`, `skarrier_mobs:grave_construct_phase_melee`, `skarrier_mobs:grave_construct_phase_ranged` *(Grave Construct — Tier 2–3)*
  - `skarrier_mobs:slither_matriarch`, `skarrier_mobs:colossadon`, `skarrier_mobs:tunnel_gore` *(Tier 2–3 elite encounters)*
- **5 Structures:** `skarrier_mobs:stone_golem_circle`, `skarrier_mobs:tunnel_gore_lair_x`, `skarrier_mobs:tunnel_gore_tunnel_{1,2,3}`
- **8 Custom Deep Ores:** `skarrier_mobs:{,tangled_}wrong_deepslate_ore_{diamond,emerald,gold,invulnerite}` *(Recommend gating `wrong_deepslate_ore_invulnerite` to Tier 3+ and checking `diamond`/`emerald` variants against Tier 2 AStages ore disguises!)*
- **Armor / Tool Tiers (for Agent 2 AStages gating & Agent 3 Market/Bounties):**
  - `skarrier_mobs:resisteel_{ingot,helmet,chestplate,leggings,boots,sword,pickaxe,axe,shovel,hoe}`
  - `skarrier_mobs:deep_alloy_{ingot,armor_helmet,armor_chestplate,armor_leggings,armor_boots,sword,pickaxe,axe,shovel,hoe}`
  - `skarrier_mobs:decayerite_{ingot,upgrade_template,sword,pickaxe,axe,shovel,hoe}`
  - `skarrier_mobs:invulnerite_{chunk,nugget,upgrade_template,armor_helmet,armor_chestplate,armor_leggings,armor_boots,sword,pickaxe,axe,shovel,hoe}`
  - `skarrier_mobs:semi_living_flesh`, `skarrier_mobs:semi_living_flesh_armor_{helmet,chestplate,leggings,boots}` *(Boots dash rebound to `keypad.5`)*
  - `skarrier_mobs:tyrant_scale`, `skarrier_mobs:tyrant_armor_{helmet,chestplate,leggings,boots}`, `skarrier_mobs:ascendant_ingot`, `skarrier_mobs:contagium_ingot`, `skarrier_mobs:pristinium_ingot`
  - Totems: `skarrier_mobs:totem_of_{extinction,freezing,repulsion,seething}`

### C. Other Wave 2 Gameplay Mods (Verified IDs)
- **Serene Seasons (`sereneseasons`):** `sereneseasons:calendar`, `sereneseasons:season_sensor`. Configs written at `pack/config/sereneseasons/fertility.toml` (`seasonal_crops = false`, `crop_tooltips = false`, `out_of_season_crop_behavior = 0`) and `pack/config/sereneseasons/seasons.toml` (`sub_season_duration = 8`, `progress_season_while_offline = false`). Biome tag bridge in `05_compat_wave2_additions.js` (`#forge:is_desert`/`savanna`/`jungle` -> `sereneseasons:tropical_biomes`; `#forge:is_cave` -> `sereneseasons:blacklisted_biomes`).
- **Naturalist (`naturalist`):** 50 entities (`deer`, `bear`, `black_bear`, `boar`, `duck`, `alligator`, `bass`, `catfish`, `crab`, `butterfly`, `firefly`, `snail`, `tortoise`, `zebra`, `giraffe`, `elephant`, `lion`, `rhino`, `hippo`, `mammoth`, `great_white_shark`, `whale`, etc.). Foods integrated into `#synota:hearty_meals` (`cooked_venison`, `cooked_mammoth_meat`, `cooked_crab_meat`, `cooked_duck`) & `#forge:eggs` (`naturalist:duck_egg`); utility items: `naturalist:capture_net`, `naturalist:whistle`, `naturalist:knapsack`.
- **Domestication Innovation (`domesticationinnovation`):** `domesticationinnovation:collar_tag`, `deed_of_ownership`, `wayward_lantern`, `drum`, `feather_on_a_stick`, `pet_bed_<color>` (16 colors), `rotten_apple`, `sinister_carrot`, plus 35 pet enchantments. Config tuned in `pack/config/domestication-innovation.toml` (`swing_through_pets = true`, `pet_bed_respawns = true`, `collar_tags = true`, `trinary_command_system = true`, `pet_curse_enchantments_loot_only = true`).
- **Dusty Decorations (`dustydecorations`):** 487 rustic decorative blocks (barrels, wicker baskets, cushions, awnings, banisters, shelves, bookstacks, lanterns, murals, quoins — `dustydecorations:*`).
- **Animal Weights (`animalweights`):** `animalweights:magnifying_glass` *(JEI tooltip added in `00_synota_tooltips.js`)*.
- **Hands-On Delight (`handson_delight`):** Config tuned in `pack/config/handson_delight.properties` (`remove_crafting_recipes=false`, `stirring_required=false`, `recipe_book=true`) so crafting-grid & Refined Storage autocrafting remain 100% intact. Native `mynethersdelight:nether_stove` support verified; `aetherdelight` salads/drinks/swet syrup & `naturalist:duck_egg` wired into `handson_delight:{tossed,poured,cracked}` in `05_compat_wave2_additions.js`.
- **Nyf's Spiders (`nyfsspiders`):** Config tuned in `pack/config/nyfsspiders-common.toml` (`prevent_climbing_in_rain = true`, `path_finder_debug_preview = false`).
- **Streams Reflowing (`streamsreflowing`):** Flowing Overworld river streams alongside Terralith + Tectonic; default config preserved.

---

## 10. Wave 2 Keybind & Config Updates (Zero Conflicts Verified)

- **`pack/defaultconfigs/ftbchunks/client-config.snbt`:** Set `{ minimap: { enabled: false } }` so Diorama renders the sole HUD minimap while FTB Chunks team claims remain active.
- **`pack/config/defaultoptions/keybindings.txt`:**
  - `key_key.spatialgui.config` -> `F6` (cleared `F8` Oculus shader toggle conflict!) · `key_key.spatialgui.toggle` -> `unknown`
  - `key_key.cinematiczoom.zoom` -> `right.control` (avoids `C`/`Z`)
  - `key_key.diorama.open_map` -> `M` (sole world map screen) · Diorama pan/zoom/toggle controls pinned cleanly (`Numpad +/-`, `keypad.multiply`, `keypad.divide`, `keypad.decimal`, `right.bracket`)
  - `key_key.ftbchunks.map` & minimap toggles -> `unknown` · `key_key.ftbchunks.claim_manager` -> `keypad.enter`
  - `key_key.aether.invisibility_toggle.desc` -> `keypad.0`
  - Terramity active abilities rebound off conflicting `K/C/V/H/X/Y` defaults: `slam` -> `keypad.1`, `dash_ability` -> `keypad.2`, `active_ability` -> `keypad.3`, `armor_set_bonus_ability` -> `keypad.4` (`fire_gun` RMB, `sword_swing_keybind` LMB, and `double_jump` Space preserved as passive hooks)
  - `key_key.skarrier_mobs.semi_living_boots_dash_keybind` -> `keypad.5` (cleared `Y` conflict)

---

## 11. Wave 2 Handoff for Agent 5 (`feat/visuals-and-perf`)

1. **Completed Agent 5 Requests:** `serene-seasons` (+ `glitchcore`) installed with `pack/config/sereneseasons/fertility.toml` (`seasonal_crops = false`, note GlitchCore path is `config/sereneseasons/fertility.toml`, not `sereneseasons-server.toml`), `naturalist` installed, FTB Chunks corner minimap disabled (`pack/defaultconfigs/ftbchunks/client-config.snbt`), and `spatial-gui-forge` / `cinematic-zoom` / `diorama` / `ftb-chunks-forge` keybinds pinned cleanly with 0 conflicts.
2. **New Boss Entity IDs to Append to `pack/config/entityculling.json`:**
   - **Aether & Cataclysm & Botania (from §2):** `aether:slider`, `aether:valkyrie_queen`, `aether:sun_spirit`, `cataclysm:netherite_monstrosity`, `cataclysm:ignis`, `cataclysm:ender_guardian`, `cataclysm:the_harbinger`, `cataclysm:the_leviathan`, `cataclysm:ancient_remnant`, `cataclysm:maledictus`, `cataclysm:scylla`, `botania:doppleganger`
   - **Wave 2 Terramity (10):** `terramity:gob`, `terramity:super_sniffer`, `terramity:ultra_sniffer`, `terramity:trial_guardian`, `terramity:virtue`, `terramity:enchanter_merlin`, `terramity:sorceress_circe`, `terramity:gundalf`, `terramity:duskrok`, `terramity:hellrok`
   - **Wave 2 Skarrier Mobs (9):** `skarrier_mobs:endorah_body`, `skarrier_mobs:endorah_head_main`, `skarrier_mobs:endorah_head_main_flying`, `skarrier_mobs:grave_construct`, `skarrier_mobs:grave_construct_phase_melee`, `skarrier_mobs:grave_construct_phase_ranged`, `skarrier_mobs:slither_matriarch`, `skarrier_mobs:colossadon`, `skarrier_mobs:tunnel_gore`
3. **Render / UI Smoke Test Required (`Diegesis` + `Spatial GUI` + `Oculus`):** `hands-on-delight` depends on `diegesis` (beta `1.0.0-beta.19.4`), which projects in-world 3D cooking interactions on Farmer's Delight stations. Please verify during integrated boot that `Diegesis` interacts cleanly with `Spatial GUI`, `Oculus 1.8.0` shaders, and `ImmediatelyFast`.
4. **User's Client-Side Visual / UI Mod Wishlist (Owner: Agent 5):**
   Per user request, the following pure client visual/UI mods fall under `feat/visuals-and-perf` — please evaluate/add as appropriate (all 1.20.1 Forge):
   - **Volumetric Clouds (Zero-Create replacement for `Create: Sky`):** **Simple Clouds** (`simple-clouds`, CurseForge Forge 1.20.1) — note shader/Distant Horizons skybox interaction check!
   - **Particular:** **Particular Reforged** (`particular-reforged`, Forge 1.20.1 port) — check GPU particle overhead with `Oculus` + `Embeddium` on low-end GPUs.
   - **3D Maps:** (`maps-3d` / Forge 1.20.1) — 3D item-frame map rendering; check against `ImmediatelyFast` & `Entity Culling`.
   - **AFK Cinematics:** (`absolute-afk-cinema` / `cinematicafk`) — **important watchpoint:** verify interaction with **`dynamic-fps`** (ensure idle FPS throttling doesn't turn the AFK camera pan into a 1 FPS slideshow!).
   - **Undertale Death Screen:** (`undertale-death-screen`) — verify clean compatibility with **`PlayerRevive`** downed screen and **`Spatial GUI`**.
   - **Studious Keybinds:** Verify 1.20.1 Forge availability and overlap with already-installed **`Controlling`**.

---

# Wave 3 Addendum — Phase 4 Endgame Mekanism, P0 Keybind Sweep & Unification Audit

> **Base:** Fast-forwarded to `main` (`0.5.0-wave2`, `167` CF mods + `2` local mods) + **3 Phase 4 Mekanism mods** = **`170` CurseForge mods + `2` local mods (`synota_core`, `synota_oracle`) = `172` JARs total**  
> **Dependencies:** `0` missing mandatory dependencies across all 3 Mekanism JARs (`mekanism 10.4.16` requires Forge `>= 47.1.1`; `mekanismgenerators` & `mekanismtools` require `mekanism [10.4.16]`). **Zero Create / Zero Flywheel / Zero AE2.**

---

## 12. Phase 4 Mod Roster (3 Newly Added Mekanism Mods)

| CurseForge Slug | Display Name | Mod ID (`mods.toml`) | Project ID | File ID | JAR Filename | Side | Tier Placement |
| :--- | :--- | :--- | :---: | :---: | :--- | :---: | :--- |
| `mekanism` | Mekanism | `mekanism` | `268560` | `6552911` | `Mekanism-1.20.1-10.4.16.80.jar` | `both` | **Tier 4 Tech (`tech_t4_quantum`)** |
| `mekanism-generators` | Mekanism Generators | `mekanismgenerators` | `268566` | `6552914` | `MekanismGenerators-1.20.1-10.4.16.80.jar` | `both` | **Tier 4 Tech (`tech_t4_quantum`)** |
| `mekanism-tools` | Mekanism Tools *(mob armor spawns disabled!)* | `mekanismtools` | `268567` | `6552915` | `MekanismTools-1.20.1-10.4.16.80.jar` | `both` | **Tier 4 Tech / Gear** |

---

## 13. Verified Phase 4 Mekanism Ores, Stations, Generators & Gear IDs (For Agents 1, 2, 3 & 6)

### A. Verified Mekanism Ores (For Agent 2 `02d_gating_tier4_5.js`, Agent 1 `tier_4_ores.json` & Agent 6 Oracle Masking)
| Tier Stage | Ore Block ID | Recommended Disguise Block | Notes |
| :--- | :--- | :--- | :--- |
| `tier_4_void_mastery` | `mekanism:osmium_ore` | `minecraft:stone` | Overworld Mekanism primary ore |
| `tier_4_void_mastery` | `mekanism:deepslate_osmium_ore` | `minecraft:deepslate` | Deepslate Osmium ore |
| `tier_4_void_mastery` | `mekanism:uranium_ore` | `minecraft:stone` | Overworld Fission fuel ore |
| `tier_4_void_mastery` | `mekanism:deepslate_uranium_ore` | `minecraft:deepslate` | Deepslate Uranium ore |
| `tier_4_void_mastery` | `mekanism:fluorite_ore` | `minecraft:stone` | Overworld Hydrofluoric / Fissile prep ore |
| `tier_4_void_mastery` | `mekanism:deepslate_fluorite_ore` | `minecraft:deepslate` | Deepslate Fluorite ore |

> **Duplicate Mekanism Tin & Lead Suppressed:** `mekanism:tin_ore`, `mekanism:deepslate_tin_ore`, `mekanism:lead_ore`, and `mekanism:deepslate_lead_ore` are **disabled in worldgen** via both `pack/config/Mekanism/world.toml` (`shouldGenerate = false`) and `pack/kubejs/data/mekanism/forge/biome_modifier/{tin,lead}.json` (`forge:none`), and hidden from JEI in `pack/kubejs/client_scripts/01_jei_cleanup.js`. Only canonical `thermal:tin_ore` / `thermal:lead_ore` spawn in Overworld chunks. `mekanism:block_salt` (surface salt patches) stays enabled natively.

### B. Verified Key Mekanism Machines, Circuits, Pellets, Generators & Gear IDs
- **Core Machines & Processing (`mekanism:`):** `steel_casing`, `metallurgic_infuser`, `enrichment_chamber`, `crusher`, `energized_smelter`, `osmium_compressor`, `combiner`, `purification_chamber`, `chemical_injection_chamber`, `chemical_dissolution_chamber`, `chemical_washer`, `chemical_crystallizer`, `chemical_infuser`, `chemical_oxidizer`, `pressurized_reaction_chamber`, `solar_neutron_activator`, `isotopic_centrifuge`, `digital_miner`, `antiprotonic_nucleosynthesizer`, `sps_casing`, `sps_port`, `supercharged_coil`, `teleporter`, `teleporter_frame`, `portable_teleporter`, `oredictionificator`, `cardboard_box`, `configurator`, `robit`
- **QIO & Logistics (`mekanism:`):** `qio_drive_array`, `qio_dashboard`, `portable_qio_dashboard`, `qio_importer`, `qio_exporter`, `qio_drive_{base,hyper_dense,time_dilating,supermassive}`, `{basic,advanced,elite,ultimate}_{universal_cable,mechanical_pipe,logistical_transporter,pressurized_tube,energy_cube,induction_cell}`
- **Circuits, Alloys, Metals & Endgame Pellets (`mekanism:`):** `{basic,advanced,elite,ultimate}_control_circuit`, `alloy_infused`, `alloy_reinforced`, `alloy_atomic`, `ingot_osmium`, `ingot_uranium`, `fluorite_gem`, `ingot_refined_obsidian`, `ingot_refined_glowstone`, `hdpe_pellet`, `hdpe_sheet`, `pellet_plutonium`, `pellet_polonium`, `pellet_antimatter`, `salt`
- **Endgame Gear (`mekanism:`):** `atomic_disassembler`, `meka_tool`, `mekasuit_helmet`, `mekasuit_bodyarmor`, `mekasuit_pants`, `mekasuit_boots`, `jetpack`, `jetpack_armored`, `free_runners`, `free_runners_armored`, `hdpe_elytra`, `module_jetpack_unit`, `module_inhalation_purification_unit`
- **Generators & Reactors (`mekanismgenerators:`):** `heat_generator`, `solar_generator`, `advanced_solar_generator`, `wind_generator`, `bio_generator`, `gas_burning_generator`, `turbine_casing`, `turbine_valve`, `turbine_vent`, `turbine_rotor`, `turbine_blade`, `rotational_complex`, `electromagnetic_coil`, `saturating_condenser`, `fission_reactor_casing`, `fission_reactor_port`, `fission_reactor_logic_adapter`, `fission_fuel_assembly`, `control_rod_assembly`, `reactor_glass`, `fusion_reactor_controller`, `fusion_reactor_frame`, `fusion_reactor_port`, `fusion_reactor_logic_adapter`, `laser_focus_matrix`, `hohlraum`
- **Mekanism Tools (`mekanismtools:`):** `{osmium,refined_obsidian,refined_glowstone,bronze,lapis_lazuli,steel}_{helmet,chestplate,leggings,boots,sword,pickaxe,axe,shovel,hoe,paxel,shield}` *(Mob spawning with Mekanism Tools armor/weapons is set to `0.0` in `pack/config/Mekanism/tools.toml` so Overworld mobs never drop Tier 4 gear early!)*

---

## 14. Almost Unified, Phase 4 Recipes & Terramity/Skarrier Unification Audit

### A. Unification (`pack/config/almostunified/unify.json` + `05_compat_mekanism.js`)
- Added `"mekanism"` to `modPriorities` immediately after `"minecraft"`, `"thermal"`, and `"tconstruct"`:
  - **`thermal`** remains canonical for `tin`, `lead`, `bronze`, `silver`, `nickel`, `sulfur`, `niter`, and shared dusts (`copper`, `iron`, `gold`, `diamond`, `emerald`, `lapis`, `quartz`, `netherite`, `forge:dusts/wood` sawdust).
  - **`tconstruct`** remains canonical for `#forge:ingots/steel`, `#forge:nuggets/steel`, and `#forge:storage_blocks/steel` (keeping Tiers 1–3 Tinkers Steel cleanly decoupled from Tier 4 Mekanism item gating! Mekanism's 33 steel recipes natively consume `#forge:ingots/steel` and its `dust_steel` smelts into `tconstruct:steel_ingot`).
  - **`mekanism`** is canonical for `osmium`, `uranium`, `fluorite`, `refined_obsidian`, `refined_glowstone`, `salt`, `dust_steel`, and `dust_obsidian`.
  - **`refinedstorage`** remains canonical for `#forge:silicon` via `priorityOverrides`.
- Added `pack/kubejs/server_scripts/05_compat_mekanism.js`:
  - **Cardboard Box Blacklist (`mekanism:cardboard_blacklist` + `cardboardModBlacklist` in `config/Mekanism/general.toml`):** Blocks relocating `waystones`, `shippingbin`, `bountiful`, `lightmanscurrency`, `lootr`, `minecraft:spawner`, `aether:sun_altar`, `forbidden_arcanus:hephaestus_forge`, `malum:spirit_altar`, `occultism:golden_sacrificial_bowl`, and all 6 Cataclysm boss altars (`cataclysm:altar_of_{abyss,amethyst,fire,void}`, `boss_respawner`, `cursed_tombstone`).
  - **Digital Miner Blacklist (`mekanism:miner_blacklist`):** Blocks mining spawners, Cataclysm altars, and `terramity:{bedrock,decayed}_black_matter_ore`.
  - **Server TPS (`config/Mekanism/general.toml`):** `allowChunkloading = false` (delegates chunkloading to FTB Chunks), `easyMinerFilters = true`, `digital_miner.maxRadius = 24`.

### B. Terramity & Skarrier Mobs Unification Audit (Zero Overlaps Confirmed!)
- **Terramity (`terramity-0.9.8-forge-1.20.1.jar`):** Direct JAR inspection confirmed **0 overlapping `#forge:ingots/*`, `#forge:ores/*`, `#forge:dusts/*`, or `#forge:gems/*` tags** with Thermal, Tinkers, Ender IO, or Mekanism. Thermal Foundation does not generate Ruby/Sapphire ores in worldgen, so Terramity's Ruby/Sapphire/Topaz/Onyx/Iridium/Dimlite/Cosmilite/etc. progression stays 100% isolated.
- **Skarrier Mobs (`skarrier_mobs-1.1.3-forge-1.20.1.jar`):** Confirmed **0 overlapping `#forge:ingots/*` or `#forge:dusts/*` tags**. Only `data/forge/tags/blocks/ores.json` tags its 4 `wrong_deepslate_ore_{diamond,emerald,gold,invulnerite}` blocks (already documented for Agent 2 AStages disguising).
- **Streams Reflowing × Terralith × Tectonic:** No conflicting worldgen datapack overrides found in `pack/config/`; default config preserved cleanly.

### C. Phase 4 Branch Proof & Tier 5 Convergence Catalyst Recipes (`03_recipes_and_unification.js`)
Guarded via safe runtime item check (`synotaHasItem`) so `feat/mod-integration` boots cleanly before or after Agent 2's Wave 3 `00_synota_items.js` registration merges; all Catch-Up Charters (`guild_catchup_t1..t4`) remain strictly **uncraftable (Market-only)**:
- **`synota:tech_proof_t4` (*Quantum Singularity Seal*):** `mekanism:alloy_atomic` + `mekanism:ultimate_control_circuit` + `mekanism:pellet_polonium` + `mekanism:hdpe_sheet` + `enderio:end_steel_ingot` + `refinedstorage:advanced_processor`
- **`synota:magic_proof_t4` (*Archmage Astral Seal*):** `botania:gaia_ingot` + `forbidden_arcanus:dark_nether_star` + `botania:life_essence` + `forbidden_arcanus:stellarite_piece` + `irons_spellbooks:arcane_ingot` + `occultism:afrit_essence`
- **`synota:convergence_catalyst` (*Magitech Convergence Catalyst*):** `synota:tech_proof_t4` + `synota:magic_proof_t4` + `mekanism:pellet_antimatter` + `forbidden_arcanus:dark_nether_star` + `cataclysm:void_core` + `cataclysm:witherite_ingot` + `botania:gaia_ingot`

---

## 15. Wave 3 P0 Keybind Sweep & Handoff for Agent 5

### A. All P0 Keybind Conflicts Resolved (`pack/config/defaultoptions/keybindings.txt`)
Every conflict flagged in `wave3_bug_triage.md` plus all Wave 2 client & Phase 4 Mekanism defaults were verified directly from JAR classfiles and pinned cleanly (**56 bound, 60 explicitly unbound, 0 duplicates, 0 vanilla collisions, 0 JEI/Oculus/Controlling Conflicts-tab overlaps**):
- `key_key.dungeonconfig.open` -> `unknown` *(cleared `Ctrl+K` vs `K` Skill Tree)*
- `key_key.sophisticatedcore.transfer_to_storage` (`[`) & `transfer_to_inventory` (`]`) pinned cleanly; Cataclysm `helmet_ability` moved to `keypad.6` & `chestplate_ability` to `keypad.7`
- `key_key.sophisticatedbackpacks.toggle_upgrade_1..5` & `tool_swap` -> `unknown` *(cleared `Alt+Z` / `Alt+X` vs Tinkers `Z` / Iron's Spells `X`)*
- `key_key.botania_corporea_request` & `key_keybinding.enderio.probe_mode` -> `unknown` *(freed `Page Up` / `Page Down` for JEI Recipe Pages)*
- `key_key.refinedstorage.focusSearchBar` -> `unknown` *(cleared `Tab` vs vanilla List Players)*
- `key_key.presencefootsteps.settings` -> `unknown` *(cleared `F10` vs Oculus)*
- `key_key.absoluteafkcinema.{toggle,settings,nextTrack}` -> `unknown` *(cleared `F8`/`F9`/`F10` vs Oculus)*
- `BetterClouds-1.1.jar`: Verified **0 keybinds** in JAR
- **Mekanism (10 keys):** `module_tweaker` -> `F6` *(uses slot freed by Spatial GUI removal; cleared `\` Lightman's conflict)*, `mode` -> `keypad.8` *(cleared `N`)*, `key_hud` -> `keypad.9` *(cleared `H`)*, `key_boost` -> `right.shift` *(cleared `LCtrl` Sprint)*, `{head,chest,legs,feet}_mode` & `description` -> `unknown` *(cleared `V`/`G`/`J`/`B`/`Shift+N`; `details` stays GUI-only `LShift`)*

### B. Wave 3 Notes for Agent 5 (`feat/visuals-and-perf`)
1. **`pack/config/weatherglass.properties`:** Add **`mekanism`** and **`mekanismgenerators`** to `glass_mods_auto` (Mekanism adds `mekanism:structural_glass` and `mekanismgenerators:reactor_glass`!).
2. **`pack/config/entityculling.json`:** Consider adding Mekanism multiblock tile entities (`mekanism:digital_miner`, `mekanism:sps_casing`, `mekanismgenerators:fission_reactor_casing`, `mekanismgenerators:fusion_reactor_controller`, `mekanismgenerators:turbine_casing`) to `blockEntityWhitelist` so large Tier 4 reactors/turbines don't flicker behind walls.
3. **`Inventory Tabs` Keybind:** If `Inventory Tabs` registers any keybind in Wave 3, post the exact translation key in `docs/handoffs/from_visuals_perf.md` so Agent 4 can pin it cleanly.
