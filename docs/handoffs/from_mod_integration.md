# Handoff from Agent 4 — Mod Integration & Cross-Mod Polish (`feat/mod-integration`)

> **Status:** Phase 3 Mid-Game Mod Integration Complete (33 CurseForge mods added; **116 CurseForge mods + 1 local mod `synota_core` total**)  
> **Platform:** Minecraft `1.20.1` · Forge `47.4.29` · **Zero Create / Zero Flywheel / Zero AE2** · **Refined Storage** digital storage  
> **Verification:** Every Mod ID, item ID, block ID, ore ID, entity/boss ID, dimension ID, biome ID, structure ID, keybinding, and config key below was **extracted directly from the downloaded Phase 3 JARs** and verified with zero missing mandatory dependencies (`META-INF/mods.toml` + `META-INF/jarjar/*.jar` audited).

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
