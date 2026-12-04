// priority: 780
// Tier 3: Scorched Depths (tier_3_scorched_depths) AStages Anti-Skip Gating
// NeoForge 1.21.1 / KubeJS 2101.7 / AStages 2.5.3 (strict ES5 var-only discipline)
// Covers: Eternal Starlight dimension & T3 gear, Overworld/Nether Tier 3 ores,
//         Refined Storage 2 (+ Quartz Arsenal / RSInfinityBooster), Ender IO 8,
//         Industrial Foregoing, Oritech T3, Just Dire Things T3, Modern Industrialization LV/MV,
//         LaserIO, Hostile Neural Networks, Productive Bees, Pipez T3,
//         EvilCraft T3, Occultism, Malum, Forbidden & Arcanus, Enigmatic Legacy+,
//         Weapons of Miracles T3, and Cataclysm Nether Boss gear.

var T3_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T3
var T3_DESC = 'Tier 3: Scorched Depths (Defeat the Aether Sun Spirit)'

// 1. SEALED ETERNAL STARLIGHT & COMPACT MACHINES DIMENSION GATES
global.synota.synotaSafe('synota/dim_eternal_starlight', function () {
  AStages.addRestrictionForDimension('synota/dim_eternal_starlight', T3_STAGE, 'eternal_starlight:starlight')
    .enterMessage(function () {
      return Text.lightPurple('✖ The Starlight Portal is sealed! Defeat the Aether Sun Spirit (Tier 3: Scorched Depths) to enter.')
    })
})

global.synota.synotaSafe('synota/dim_compact_machines', function () {
  AStages.addRestrictionForDimension('synota/dim_compact_machines', T3_STAGE, 'compactmachines:compact_world')
    .enterMessage(function () {
      return Text.red('✖ Compact Machine pocket dimensions require Tier 3: Scorched Depths!')
    })
})

// 2. TIER 3 DISGUISED ORES (Overworld anti-skip + Nether defense-in-depth)
global.synota.synotaRestrictOre('synota/ore_iesnium', T3_STAGE, 'occultism:iesnium_ore', 'minecraft:netherrack')
global.synota.synotaRestrictOre('synota/ore_irons_arcane_debris', T3_STAGE, 'irons_spellbooks:arcane_debris', 'minecraft:cobbled_deepslate')

global.synota.synotaRestrictOre('synota/ore_malum_soulstone', T3_STAGE, 'malum:soulstone_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_malum_deepslate_soulstone', T3_STAGE, 'malum:deepslate_soulstone_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_malum_brilliant', T3_STAGE, 'malum:brilliant_stone', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_malum_deepslate_brilliant', T3_STAGE, 'malum:brilliant_deepslate', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_malum_cthonic_gold', T3_STAGE, 'malum:cthonic_gold_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_malum_blazing_quartz', T3_STAGE, 'malum:blazing_quartz_ore', 'minecraft:netherrack')
global.synota.synotaRestrictOre('synota/ore_malum_natural_quartz', T3_STAGE, 'malum:natural_quartz_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_malum_deepslate_quartz', T3_STAGE, 'malum:deepslate_quartz_ore', 'minecraft:cobbled_deepslate')

global.synota.synotaRestrictOre('synota/ore_fa_arcane_crystal', T3_STAGE, 'forbidden_arcanus:arcane_crystal_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_fa_deepslate_arcane_crystal', T3_STAGE, 'forbidden_arcanus:deepslate_arcane_crystal_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_fa_stella_arcanum', T3_STAGE, 'forbidden_arcanus:stella_arcanum', 'minecraft:stone')

global.synota.synotaRestrictOre('synota/ore_evilcraft_dark', T3_STAGE, 'evilcraft:dark_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_evilcraft_deepslate_dark', T3_STAGE, 'evilcraft:dark_ore_deepslate', 'minecraft:cobbled_deepslate')

global.synota.synotaRestrictOre('synota/ore_oritech_deepslate_platinum', T3_STAGE, 'oritech:deepslate_platinum_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_mi_tungsten', T3_STAGE, 'modern_industrialization:tungsten_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_mi_deepslate_tungsten', T3_STAGE, 'modern_industrialization:deepslate_tungsten_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_mi_monazite', T3_STAGE, 'modern_industrialization:monazite_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_mi_deepslate_monazite', T3_STAGE, 'modern_industrialization:deepslate_monazite_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_irons_mithril', T3_STAGE, 'irons_spellbooks:mithril_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_irons_deepslate_mithril', T3_STAGE, 'irons_spellbooks:deepslate_mithril_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_scguns_nether_sulfur', T3_STAGE, 'scguns:nether_sulfur_ore', 'minecraft:netherrack')
global.synota.synotaRestrictOre('synota/ore_scguns_vehement_coal', T3_STAGE, 'scguns:vehement_coal_ore', 'minecraft:netherrack')

// 3. REFINED STORAGE 2 (+ ALL 15 COLORED BLOCK VARIANTS, QUARTZ ARSENAL & RSINFINITYBOOSTER)
// Note: Autocrafting (all colors of autocrafter, autocrafter_manager, autocrafting_monitor, extrastorage crafters, cabletiers autocrafters) is Tier 4.
var t3RefinedStorageColored = global.synota.synotaCollectModItemIds('refinedstorage', function (path) {
  if (path.indexOf('autocraft') !== -1) return false
  return (
    path == 'machine_casing' ||
    path == 'disk_drive' ||
    path == 'importer' ||
    path == 'exporter' ||
    path == 'external_storage' ||
    path == 'disk_interface' ||
    path == 'wireless_grid' ||
    path == 'portable_grid' ||
    path == 'constructor' ||
    path == 'destructor' ||
    path.endsWith('controller') ||
    path.endsWith('grid') ||
    path.endsWith('wireless_transmitter') ||
    path.endsWith('network_transmitter') ||
    path.endsWith('network_receiver') ||
    path.endsWith('security_manager') ||
    path.endsWith('detector') ||
    path.endsWith('relay')
  )
})
t3RefinedStorageColored.push('refinedstorage_quartz_arsenal:wireless_crafting_grid')
t3RefinedStorageColored.push('rsinfinitybooster:infinity_card')
global.synota.synotaRestrictItemsSoftLoot('synota/t3_refined_storage', T3_STAGE, T3_DESC, t3RefinedStorageColored)

// 4. ENDER IO 8 MACHINES & UNIFIED CONDUITS (closed all craft-through machine holes)
global.synota.synotaRestrictItemsSoftLoot('synota/t3_enderio', T3_STAGE, T3_DESC, [
  'enderio:void_chassis',
  'enderio:alloy_smelter',
  'enderio:sag_mill',
  'enderio:slice_and_splice',
  'enderio:soul_binder',
  'enderio:powered_spawner',
  'enderio:stirling_generator',
  'enderio:crafter',
  'enderio:enchanter',
  'enderio:xp_obelisk',
  'enderio:aversion_obelisk',
  'enderio:attractor_obelisk',
  'enderio:inhibitor_obelisk',
  'enderio:relocator_obelisk',
  'enderio:weather_obelisk',
  'enderio:vacuum_chest',
  'enderio:xp_vacuum',
  'enderio:travel_anchor',
  'enderio:painted_travel_anchor',
  'enderio:wired_charger',
  'enderio:wireless_charger',
  'enderio:electromagnet',
  'enderio:glider',
  'enderio:soul_vial',
  'enderio:impulse_hopper',
  'enderio:fluid_tank',
  'enderio:pressurized_fluid_tank',
  'enderio:vat',
  'enderio:painting_machine',
  'enderio:basic_capacitor_bank',
  'enderio:advanced_capacitor_bank',
  'enderio:vibrant_capacitor_bank',
  'enderio:conduit',
  'enderio:staff_of_travelling',
  'enderio:staff_of_levity',
])

// 5. INDUSTRIAL FOREGOING (T3 Tier — closed all craft-through machines)
global.synota.synotaRestrictItemsSoftLoot('synota/t3_industrial_foregoing', T3_STAGE, T3_DESC, [
  'industrialforegoing:machine_frame_pity',
  'industrialforegoing:machine_frame_simple',
  'industrialforegoing:machine_frame_advanced',
  'industrialforegoing:fluid_extractor',
  'industrialforegoing:latex_processing_unit',
  'industrialforegoing:dissolution_chamber',
  'industrialforegoing:mob_slaughter_factory',
  'industrialforegoing:mob_crusher',
  'industrialforegoing:mob_duplicator',
  'industrialforegoing:ore_laser_base',
  'industrialforegoing:fluid_laser_base',
  'industrialforegoing:laser_drill',
  'industrialforegoing:stasis_chamber',
  'industrialforegoing:enchantment_extractor',
  'industrialforegoing:enchantment_applicator',
  'industrialforegoing:enchantment_factory',
  'industrialforegoing:enchantment_sorter',
  'industrialforegoing:mob_imprisonment_tool',
  'industrialforegoing:block_breaker',
  'industrialforegoing:block_placer',
  'industrialforegoing:biofuel_generator',
  'industrialforegoing:bioreactor',
  'industrialforegoing:hydroponic_bed',
  'industrialforegoing:mechanical_dirt',
  'industrialforegoing:material_stonework_factory',
  'industrialforegoing:lava_fabricator',
  'industrialforegoing:plant_gatherer',
  'industrialforegoing:plant_sower',
  'industrialforegoing:plant_fertilizer',
  'industrialforegoing:animal_rancher',
  'industrialforegoing:animal_feeder',
  'industrialforegoing:common_black_hole_unit',
  'industrialforegoing:advanced_black_hole_unit',
  'industrialforegoing:supreme_black_hole_unit',
  'industrialforegoing:black_hole_controller',
  'industrialforegoing:wither_builder',
  'industrialforegoing:meat_feeder',
])

// 6. ORITECH T3, JUST DIRE THINGS T3, SILENT GEAR T3 & MODERN INDUSTRIALIZATION LV/MV
global.synota.synotaRestrictItemsSoftLoot('synota/t3_oritech_jdt_mi', T3_STAGE, T3_DESC, [
  'oritech:atomic_forge_block',
  'oritech:laser_arm_block',
  'oritech:advanced_battery',
  'oritech:destroyer_block',
  'oritech:deep_drill_block',
  'oritech:fragment_forge_block',
  'oritech:drone_port_block',
  'oritech:placer_block',
  'oritech:enchanter_block',
  'oritech:spawner_controller_block',
  'silentgear:metal_alloyer',
  'silentgear:recrystallizer',
  'silentgear:refabricator',
  'silentgear:crimson_steel_ingot',
  'justdirethings:gooblock_tier3',
  'justdirethings:goosoil_tier3',
  'justdirethings:blockbreakert2',
  'justdirethings:blockplacert2',
  'justdirethings:blockswappert2',
  'justdirethings:clickert2',
  'justdirethings:droppert2',
  'justdirethings:sensort2',
  'justdirethings:fluidcollectort2',
  'justdirethings:fluidplacert2',
  'justdirethings:creaturecatcher',
  'justdirethings:energytransmitter',
  'justdirethings:playeraccessor',
  'justdirethings:polymorphic_wand_v2',
  'justdirethings:celestigem_sword',
  'justdirethings:celestigem_pickaxe',
  'justdirethings:celestigem_axe',
  'justdirethings:celestigem_shovel',
  'justdirethings:celestigem_hoe',
  'justdirethings:celestigem_paxel',
  'justdirethings:bow_celestigem',
  'justdirethings:voidshift_wand',
  'justdirethings:totem_of_death_recall',
  'modern_industrialization:basic_machine_hull',
  'modern_industrialization:advanced_machine_hull',
  'modern_industrialization:electric_blast_furnace',
  'modern_industrialization:electric_compressor',
  'modern_industrialization:electric_macerator',
  'modern_industrialization:electric_mixer',
  'modern_industrialization:assembler',
  'modern_industrialization:centrifuge',
  'modern_industrialization:chemical_reactor',
  'modern_industrialization:electrolyzer',
  'modern_industrialization:electric_furnace',
  'modern_industrialization:electric_cutting_machine',
  'modern_industrialization:electric_wiremill',
  'modern_industrialization:electric_packer',
  'modern_industrialization:distillation_tower',
  'modern_industrialization:oil_drilling_rig',
  'modern_industrialization:lv_steam_turbine',
  'modern_industrialization:mv_steam_turbine',
  'modern_industrialization:lv_diesel_generator',
  'modern_industrialization:mv_diesel_generator',
  'modern_industrialization:aluminum_drill',
  'modern_industrialization:diesel_mining_drill',
  'modern_industrialization:diesel_chainsaw',
  'aether:netherite_gloves',
  'caverns_and_chasms:necromium_pickaxe',
  'sophisticatedbackpacks:netherite_backpack',
  'sophisticatedbackpacks:advanced_magnet_upgrade',
  'sophisticatedbackpacks:battery_upgrade',
  'sophisticatedbackpacks:everlasting_upgrade',
  'sophisticatedbackpacks:stack_upgrade_tier_3',
  'sophisticatedbackpacks:stack_upgrade_tier_4',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t3_jdt_mi_armor', T3_STAGE, T3_DESC, [
  'justdirethings:celestigem_helmet',
  'justdirethings:celestigem_chestplate',
  'justdirethings:celestigem_leggings',
  'justdirethings:celestigem_boots',
  'modern_industrialization:diesel_jetpack',
])

// 7. LASERIO, HOSTILE NEURAL NETWORKS, PRODUCTIVE BEES (ALL 180+ HIVES) & PIPEZ T3
var t3ProductiveBees = global.synota.synotaCollectModItemIds('productivebees', function (path) {
  return (
    path.indexOf('advanced_') === 0 ||
    path.indexOf('expansion_box_') === 0 ||
    path.indexOf('upgrade_') === 0 ||
    path.indexOf('centrifuge') !== -1 ||
    path == 'incubator' ||
    path == 'breeding_chamber' ||
    path == 'catcher' ||
    path == 'feeder' ||
    path == 'bottler' ||
    path == 'gene_indexer' ||
    path == 'honey_generator'
  )
})
global.synota.synotaRestrictItemsSoftLoot('synota/t3_productivebees_all', T3_STAGE, T3_DESC, t3ProductiveBees)

global.synota.synotaRestrictItemsSoftLoot('synota/t3_logistics_and_resources', T3_STAGE, T3_DESC, [
  'laserio:laser_node',
  'laserio:laser_connector',
  'laserio:laser_connector_advanced',
  'hostilenetworks:sim_chamber',
  'hostilenetworks:loot_fabricator',
  'hostilenetworks:deep_learner',
  'pipez:advanced_upgrade',
  'pipez:ultimate_upgrade',
  'mynethersdelight:nether_bricks_stove',
])

// 8. TIER 3 MAGIC STATIONS & GEAR (EvilCraft, Occultism ALL Chalks/Miners, Malum, F&A, Nature's Aura T3)
var t3OccultismAll = global.synota.synotaCollectModItemIds('occultism', function (path) {
  if (path == 'miner_marid_master') return false // Tier 4
  return (
    path.indexOf('chalk_') === 0 ||
    path.indexOf('sacrificial_bowl') !== -1 ||
    path.indexOf('storage_stabilizer') === 0 ||
    path.indexOf('ritual_satchel') === 0 ||
    path.indexOf('miner_') === 0 ||
    path == 'satchel' ||
    path == 'eldritch_chalice' ||
    path == 'stable_wormhole' ||
    path == 'storage_controller' ||
    path == 'storage_remote' ||
    path == 'dimensional_mineshaft' ||
    path == 'iesnium_pickaxe' ||
    path == 'otherworld_goggles' ||
    path == 'soul_gem'
  )
})
global.synota.synotaRestrictItemsSoftLoot('synota/t3_occultism_all', T3_STAGE, T3_DESC, t3OccultismAll)

global.synota.synotaRestrictItemsSoftLoot('synota/t3_magic_stations', T3_STAGE, T3_DESC, [
  'evilcraft:blood_extractor',
  'evilcraft:blood_infuser',
  'evilcraft:blood_chest',
  'evilcraft:colossal_blood_chest',
  'evilcraft:environmental_accumulator',
  'evilcraft:sanguinary_environmental_accumulator',
  'evilcraft:spirit_furnace',
  'evilcraft:box_of_eternal_closure',
  'evilcraft:broom',
  'evilcraft:mace_of_distortion',
  'evilcraft:necromancer_staff',
  'evilcraft:vengeance_pickaxe',
  'evilcraft:blood_pearl_of_teleportation',
  'evilcraft:effortless_ring',
  'evilcraft:exalted_crafter',
  'evilcraft:exalted_crafter_empowered',
  'evilcraft:entangled_chalice',
  'evilcraft:eternal_water',
  'evilcraft:invigorating_pendant',
  'evilcraft:primed_pendant',
  'evilcraft:vengeance_ring',
  'evilcraft:dark_tank',
  'naturesaura:death_ring',
  'naturesaura:chunk_loader',
  'naturesaura:time_changer',
  'naturesaura:weather_changer',
  'naturesaura:animal_spawner',
  'ars_nouveau:ritual_burrowing',
  'malum:spirit_altar',
  'malum:spirit_crucible',
  'malum:runic_workbench',
  'malum:crude_scythe',
  'malum:soul_stained_steel_scythe',
  'forbidden_arcanus:darkstone_pedestal',
  'forbidden_arcanus:clibano_core',
  'forbidden_arcanus:boss_catcher',
  'forbidden_arcanus:quantum_catcher',
  'forbidden_arcanus:draco_arcanus_sword',
  'forbidden_arcanus:draco_arcanus_pickaxe',
  'forbidden_arcanus:draco_arcanus_axe',
  'forbidden_arcanus:draco_arcanus_shovel',
  'forbidden_arcanus:draco_arcanus_hoe',
  'forbidden_arcanus:draco_arcanus_staff',
  'forbidden_arcanus:draco_arcanus_scepter',
  'born_in_chaos_v1:all_charm',
  'born_in_chaos_v1:death_totem',
  'born_in_chaos_v1:charmof_fury',
  'born_in_chaos_v1:charmof_power',
  'born_in_chaos_v1:charmof_resistance',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t3_magic_armor', T3_STAGE, T3_DESC, [
  'forbidden_arcanus:draco_arcanus_helmet',
  'forbidden_arcanus:draco_arcanus_chestplate',
  'forbidden_arcanus:draco_arcanus_leggings',
  'forbidden_arcanus:draco_arcanus_boots',
  'forbidden_arcanus:mortem_helmet',
  'forbidden_arcanus:mortem_chestplate',
  'forbidden_arcanus:mortem_leggings',
  'forbidden_arcanus:mortem_boots',
])

// 9. ENIGMATIC LEGACY+ (Curated Tier 3 Opt-In Accessories)
global.synota.synotaRestrictItemsSoftLoot('synota/t3_enigmatic_legacy', T3_STAGE, T3_DESC, [
  'enigmaticlegacyplus:cursed_ring',
  'enigmaticlegacyplus:cursed_scroll',
  'enigmaticlegacyplus:ender_ring',
  'enigmaticlegacyplus:magnet_ring',
  'enigmaticlegacyplus:dislocation_ring',
  'enigmaticlegacyplus:xp_scroll',
  'enigmaticlegacyplus:golem_heart',
  'enigmaticlegacyplus:twisted_mirror',
  'enigmaticlegacyplus:the_twist',
  'enigmaticlegacyplus:execution_axe',
])

// 10. WEAPONS OF MIRACLES TIER 3 (Netherite & Tier 3 Legendary Arsenal)
global.synota.synotaRestrictItemsSoftLoot('synota/t3_wom_weapons', T3_STAGE, T3_DESC, [
  'wom:netherite_greataxe',
  'wom:netherite_staff',
  'wom:agony',
  'wom:blackstar',
  'wom:demon_seal',
  'wom:eternal_fire_arcane',
  'wom:evil_tachi',
  'wom:jabberwocky',
  'wom:napoleon',
  'wom:nova',
  'wom:orbit',
  'wom:ruine',
  'wom:satsujin',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t3_wom_armor', T3_STAGE, T3_DESC, [
  'wom:netherite_belt',
  'wom:netherite_chains',
  'wom:netherite_manicle',
  'wom:netherite_mask',
])

// 11. CATACLYSM TIER 3 NETHER BOSS GEAR (Monstrosity & Ignis)
global.synota.synotaRestrictItemsSoftLoot('synota/t3_cataclysm_weapons', T3_STAGE, T3_DESC, [
  'cataclysm:the_incinerator',
  'cataclysm:bulwark_of_the_flame',
  'cataclysm:infernal_forge',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t3_cataclysm_armor', T3_STAGE, T3_DESC, [
  'cataclysm:ignitium_helmet',
  'cataclysm:ignitium_chestplate',
  'cataclysm:ignitium_elytra_chestplate',
  'cataclysm:ignitium_leggings',
  'cataclysm:ignitium_boots',
])

// 12. MEKANISM TOOLS TIER 3 (Netherite Paxel)
var t3MekToolsItems = global.synota.synotaCollectModItemIds('mekanismtools', function (path) {
  return path == 'netherite_paxel'
})
global.synota.synotaRestrictItemsSoftLoot('synota/t3_mekanism_tools', T3_STAGE, T3_DESC, t3MekToolsItems)

// 13. WAVE 4+6 TIER 3 ADDITIONS: Simply Swords (Netherite + Runic + Mid Uniques), Scorched Guns T3,
//     Cataclysm: Spellbooks Nether/Mid Gear, Ars Ocultas, Ars Additions T3, Flux Networks, Compact Machines,
//     Functional Storage T3, Powah! (Blazing/Niotic), Apothic Enchanting (Hellish/Sculk) & Reliquary T3 Relics.
var t3SimplySwordsNetherite = global.synota.synotaCollectModItemIds('simplyswords', function (path) {
  if (path.indexOf('/') !== -1) return false
  return path.indexOf('netherite_') === 0 || path.indexOf('runic_') === 0 || path == 'runic_forge'
})
global.synota.synotaRestrictItemsSoftLoot('synota/t3_simplyswords_netherite', T3_STAGE, T3_DESC, t3SimplySwordsNetherite)

global.synota.synotaRestrictItemsSoftLoot('synota/t3_simplyswords_uniques', T3_STAGE, T3_DESC, [
  'simplyswords:runic_tablet',
  'simplyswords:empowered_remnant',
  'simplyswords:contained_remnant',
  'simplyswords:tampered_remnant',
  'simplyswords:netherfused_gem',
  'simplyswords:runefused_gem',
  'simplyswords:bloodwake',
  'simplyswords:bramblethorn',
  'simplyswords:chompolotl',
  'simplyswords:decaying_relic',
  'simplyswords:dormant_relic',
  'simplyswords:dreadwhisper',
  'simplyswords:emberblade',
  'simplyswords:emberlash',
  'simplyswords:flamewind',
  'simplyswords:frostfall',
  'simplyswords:gloampiercer',
  'simplyswords:hiveheart',
  'simplyswords:icewhisper',
  'simplyswords:magiblade',
  'simplyswords:magiscythe',
  'simplyswords:magispear',
  'simplyswords:molten_edge',
  'simplyswords:righteous_relic',
  'simplyswords:shadowsting',
  'simplyswords:slumbering_lichblade',
  'simplyswords:soulstealer',
  'simplyswords:stormscale',
  'simplyswords:tainted_relic',
  'simplyswords:tempest',
  'simplyswords:toxic_longsword',
  'simplyswords:twisted_blade',
  'simplyswords:waking_lichblade',
  'simplyswords:waxweaver',
  'simplyswords:whisperwind',
  'simplyswords:wickpiercer',
  'simplyswords:wraithfang',
  'simplyswords:wraithmaw',
])

global.synota.synotaRestrictItemsSoftLoot('synota/t3_scguns_heavy', T3_STAGE, T3_DESC, [
  'scguns:auto_turret',
  'scguns:shotgun_turret',
  'scguns:sniper_turret',
  'scguns:turret_platform',
  'scguns:netherite_bayonet',
  'scguns:diamond_steel_blueprint',
  'scguns:piglin_blueprint',
  'scguns:ocean_blueprint',
  'scguns:scorched_blueprint',
  // Treated Brass Blueprint firearms (reconciled with synota_core T3)
  'scguns:cogloader',
  'scguns:gale',
  'scguns:gattaler',
  'scguns:grandle',
  'scguns:grandle_og',
  'scguns:hammer_gl',
  'scguns:howler',
  'scguns:howler_conversion',
  'scguns:jackhammer',
  'scguns:jr_wristbreaker',
  'scguns:libertas',
  'scguns:m22_waltz',
  'scguns:niami',
  'scguns:osgood_50',
  'scguns:scratches',
  'scguns:spitfire',
  'scguns:thunderhead',
  'scguns:waltz_conversion',
  // Diamond Steel Blueprint firearms
  'scguns:cyclone',
  'scguns:drill',
  'scguns:drill_conversion',
  'scguns:inertial',
  'scguns:inquisitor',
  'scguns:krauser',
  'scguns:lockewood',
  'scguns:mas_55',
  'scguns:mas_peddler',
  'scguns:micina',
  'scguns:minksy',
  'scguns:nailer',
  'scguns:prush_gun',
  'scguns:rg_jigsaw',
  'scguns:shard_culler',
  'scguns:soul_drummer',
  'scguns:truant',
  'scguns:uppercut',
  'scguns:valora',
  'scguns:zilk_45',
  // Piglin Nether & Deep Dark Blueprint firearms
  'scguns:freyr',
  'scguns:mangalitsa',
  'scguns:pyroclastic_flow',
  'scguns:trotters',
  'scguns:vulcanic_repeater',
  'scguns:echoes_2',
  'scguns:forlorn_hope',
  'scguns:whispers',
  // Heavy / Rare Tier 3 Firearms
  'scguns:big_bore',
  'scguns:ultra_knight_hawk',
  'scguns:blasphemy',
  'scguns:kiln_gun',
  'scguns:ribs_glory',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t3_scguns_armor', T3_STAGE, T3_DESC, [
  'scguns:diamond_steel_helmet',
  'scguns:diamond_steel_chestplate',
  'scguns:diamond_steel_leggings',
  'scguns:diamond_steel_boots',
  'scguns:netherite_respirator',
])

global.synota.synotaRestrictItemsSoftLoot('synota/t3_cataclysm_spellbooks_gear', T3_STAGE, T3_DESC, [
  'cataclysm_spellbooks:ignis_spell_book',
  'cataclysm_spellbooks:desert_spell_book',
  'cataclysm_spellbooks:monstrous_flamberge',
  'cataclysm_spellbooks:bloom_stone_staff',
  'cataclysm_spellbooks:coral_staff',
  'cataclysm_spellbooks:amber_staff',
  'cataclysm_spellbooks:hellfire_forge',
  'cataclysm_spellbooks:soul_brazier',
  'cataclysm_spellbooks:necklace_of_the_past',
  'cataclysm_spellbooks:necklace_of_thoth',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t3_cataclysm_spellbooks_armor', T3_STAGE, T3_DESC, [
  'cataclysm_spellbooks:monstrous_wizard_hat',
  'cataclysm_spellbooks:ignis_helmet',
  'cataclysm_spellbooks:ignis_chestplate',
  'cataclysm_spellbooks:ignis_chestplate_elytra',
  'cataclysm_spellbooks:ignis_leggings',
  'cataclysm_spellbooks:ignis_boots',
  'cataclysm_spellbooks:bloom_stone_hat',
  'cataclysm_spellbooks:bloom_stone_chestplate',
  'cataclysm_spellbooks:bloom_stone_skirt',
  'cataclysm_spellbooks:bloom_stone_greaves',
  'cataclysm_spellbooks:pharaoh_helmet',
  'cataclysm_spellbooks:pharaoh_chestplate',
  'cataclysm_spellbooks:pharaoh_leggings',
  'cataclysm_spellbooks:pharaoh_greaves',
  'cataclysm_spellbooks:engineer_hood',
  'cataclysm_spellbooks:engineer_suit',
  'cataclysm_spellbooks:engineer_leggings',
  'cataclysm_spellbooks:engineer_boots',
])

var t3PowahItems = global.synota.synotaCollectModItemIds('powah', function (path) {
  if (path == 'crystal_blazing' || path == 'crystal_niotic' || path == 'binding_card') return true
  return path.endsWith('_blazing') || path.endsWith('_niotic')
})
global.synota.synotaRestrictItemsSoftLoot('synota/t3_powah_mid', T3_STAGE, T3_DESC, t3PowahItems)

global.synota.synotaRestrictItemsSoftLoot('synota/t3_wave4_tech_magic_charms', T3_STAGE, T3_DESC, [
  // Ars Ocultas
  'ars_ocultas:altar',
  // Ars Additions (Nether/Chunk-Loading/End-Prep Tier 3)
  'ars_additions:stabilized_warp_index',
  'ars_additions:ender_source_jar',
  'ars_additions:source_spawner',
  'ars_additions:ritual_chunk_loading',
  'ars_additions:undying_charm',
  'ars_additions:wither_protection_charm',
  'ars_additions:sonic_boom_protection_charm',
  'ars_additions:ender_mask_charm',
  'ars_additions:dispel_protection_charm',
  'ars_additions:ancient_codex_entry',
  // Flux Networks (Gargantuan Storage is Tier 4)
  'fluxnetworks:flux_core',
  'fluxnetworks:flux_block',
  'fluxnetworks:flux_plug',
  'fluxnetworks:flux_point',
  'fluxnetworks:flux_controller',
  'fluxnetworks:flux_configurator',
  'fluxnetworks:basic_flux_storage',
  'fluxnetworks:herculean_flux_storage',
  // Compact Machines (Enlarging Module is Tier 4)
  'compactmachines:personal_shrinking_device',
  'compactmachines:new_machine',
  'compactmachines:wall',
  'compactmachines:shrinking_module',
  // Functional Storage Nether & Ender Tier
  'functionalstorage:netherite_upgrade',
  'functionalstorage:ender_drawer',
  'functionalstorage:crimson_1',
  'functionalstorage:crimson_2',
  'functionalstorage:crimson_4',
  'functionalstorage:warped_1',
  'functionalstorage:warped_2',
  'functionalstorage:warped_4',
  'functionalstorage:water_generator_upgrade',
  'functionalstorage:dripping_upgrade',
  'functionalstorage:obsidian_upgrade',
  // Apothic Enchanting Hellish, Sculk & Advanced Utility
  'apothic_enchanting:hellshelf',
  'apothic_enchanting:infused_hellshelf',
  'apothic_enchanting:blazing_hellshelf',
  'apothic_enchanting:glowing_hellshelf',
  'apothic_enchanting:deepshelf',
  'apothic_enchanting:echoing_deepshelf',
  'apothic_enchanting:echoing_sculkshelf',
  'apothic_enchanting:soul_touched_deepshelf',
  'apothic_enchanting:soul_touched_sculkshelf',
  'apothic_enchanting:sightshelf',
  'apothic_enchanting:sightshelf_t2',
  'apothic_enchanting:treasure_shelf',
  'apothic_enchanting:extraction_tome',
  'apothic_enchanting:ender_lead',
  'apothic_enchanting:occult_ender_lead',
  // Reliquary Tier 3 Charms & Relics (aligned with 07_balance_hardening.js & synota_core T3; Alkahestry/Gale/Catalyst/Midas are Tier 4)
  'reliquary:fortune_coin',
  'reliquary:emperor_chalice',
  'reliquary:hero_medallion',
  'reliquary:interdiction_torch',
  'reliquary:angelheart_vial',
  'reliquary:angelic_feather',
  'reliquary:phoenix_down',
  'reliquary:ender_staff',
  'reliquary:witherless_rose',
  'reliquary:infernal_chalice',
  'reliquary:infernal_claw',
  'reliquary:infernal_claws',
  'reliquary:infernal_tear',
  'reliquary:void_tear',
  'reliquary:eye_of_the_storm',
  'reliquary:wraith_node',
])
