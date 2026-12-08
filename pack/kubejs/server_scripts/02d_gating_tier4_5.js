// priority: 770
// Tier 4: Void & Mastery (tier_4_void_mastery) & Tier 5: Magitech Convergence (tier_5_convergence)
// NeoForge 1.21.1 / KubeJS 2101.7 / AStages 2.5.3 (strict ES5 var-only discipline)
// Covers: Mekanism 10.7 (core, generators & tools), RS2 Autocrafting & Cable Tiers / ExtraStorage,
//         Oritech T4 Prometheum/Reactors/Exo, Just Dire Things T4 Eclipse Alloy/Time Wand/Portal Gun,
//         Modern Industrialization HV/EV (T4) & Quantum (T5), EvilCraft T4, Nature's Aura Depth T4,
//         Enigmatic Legacy+ T4, Eternal Starlight Aethersent/Unrealium T4, Cataclysm T4 Guardians,
//         Forbidden & Arcanus Tyr, Industrial Foregoing Supreme/Infinity, and Orbital Railgun: Renewed.

var T4_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T4
var T4_DESC = 'Tier 4: Void & Mastery (Conquer a Tier 3 Nether Lord)'

var T5_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T5
var T5_DESC = 'Tier 5: Magitech Convergence (Conquer 2+ Tier 4 Guardians)'

// =========================================================================
// 1. TIER 4 DISGUISED ORES (Mekanism, Oritech End, Silent Gear End, MI Endgame, Enigmatic Legacy+)
// =========================================================================
global.synota.synotaRestrictOre('synota/ore_mekanism_osmium', T4_STAGE, 'mekanism:osmium_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_mekanism_deepslate_osmium', T4_STAGE, 'mekanism:deepslate_osmium_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_mekanism_uranium', T4_STAGE, 'mekanism:uranium_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_mekanism_deepslate_uranium', T4_STAGE, 'mekanism:deepslate_uranium_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_mekanism_fluorite', T4_STAGE, 'mekanism:fluorite_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_mekanism_deepslate_fluorite', T4_STAGE, 'mekanism:deepslate_fluorite_ore', 'minecraft:cobbled_deepslate')

global.synota.synotaRestrictOre('synota/ore_oritech_deepslate_uranium', T4_STAGE, 'oritech:deepslate_uranium_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_oritech_endstone_platinum', T4_STAGE, 'oritech:endstone_platinum_ore', 'minecraft:end_stone')
global.synota.synotaRestrictOre('synota/ore_silentgear_azure_silver', T4_STAGE, 'silentgear:azure_silver_ore', 'minecraft:end_stone')
global.synota.synotaRestrictOre('synota/ore_mi_uranium', T4_STAGE, 'modern_industrialization:uranium_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_mi_deepslate_uranium', T4_STAGE, 'modern_industrialization:deepslate_uranium_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_mi_platinum', T4_STAGE, 'modern_industrialization:platinum_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_mi_titanium', T4_STAGE, 'modern_industrialization:titanium_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_mi_iridium', T4_STAGE, 'modern_industrialization:iridium_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_enigmatic_etherium', T4_STAGE, 'enigmaticlegacyplus:etherium_ore', 'minecraft:end_stone')

// =========================================================================
// 2. TIER 4 ENDGAME STATIONS, AUTOCRAFTING (ALL RS2 COLORS), MYCELIAL, RELICS & SUPER-WEAPONS (Soft-Loot)
// =========================================================================
var t4RefinedStorageAutocraft = global.synota.synotaCollectModItemIds('refinedstorage', function (path) {
  return path.indexOf('autocraft') !== -1
})
global.synota.synotaRestrictItemsSoftLoot('synota/t4_rs2_autocrafting_all', T4_STAGE, T4_DESC, t4RefinedStorageAutocraft)

var t4IfMycelial = global.synota.synotaCollectModItemIds('industrialforegoing', function (path) {
  return path.indexOf('mycelial_') === 0
})
global.synota.synotaRestrictItemsSoftLoot('synota/t4_if_mycelial_all', T4_STAGE, T4_DESC, t4IfMycelial)

global.synota.synotaRestrictItemsSoftLoot('synota/t4_endgame_stations_and_relics', T4_STAGE, T4_DESC, [
  // Flight & Endgame Storage Upgrades
  'minecraft:elytra',
  'silentgear:elytra',
  'silentgear:starlight_charger',
  'silentgear:tyrian_steel_ingot',
  'silentgear:azure_electrum_ingot',
  'silentgear:azure_silver_ingot',
  'ars_nouveau:ritual_flight',
  'sophisticatedbackpacks:inception_upgrade',
  'sophisticatedbackpacks:stack_upgrade_omega_tier',
  // Refined Storage 2 Autocrafting & Interdimensional Links
  'extrastorage:iron_crafter',
  'extrastorage:gold_crafter',
  'extrastorage:diamond_crafter',
  'extrastorage:netherite_crafter',
  'cabletiers:elite_autocrafter',
  'cabletiers:ultra_autocrafter',
  'cabletiers:mega_autocrafter',
  'rsinfinitybooster:dimension_card',
  // Industrial Foregoing Supreme & Infinity (incl. infinity_nuke & infinity_charger!)
  'industrialforegoing:machine_frame_supreme',
  'industrialforegoing:infinity_drill',
  'industrialforegoing:infinity_hammer',
  'industrialforegoing:infinity_saw',
  'industrialforegoing:infinity_trident',
  'industrialforegoing:infinity_launcher',
  'industrialforegoing:infinity_backpack',
  'industrialforegoing:infinity_nuke',
  'industrialforegoing:infinity_charger',
  // Oritech Tier 4 Reactors, Augments, Accelerators & Powered Tools
  'oritech:reactor_controller',
  'oritech:augment_application_block',
  'oritech:advanced_augment_station',
  'oritech:arcane_augment_station',
  'oritech:accelerator_controller',
  'oritech:black_hole_block',
  'oritech:promethium_pickaxe',
  'oritech:chainsaw',
  'oritech:portable_laser',
  // Just Dire Things Tier 4 Eclipse Alloy, Paradox Machine, Time Wand & Portal Guns
  'justdirethings:gooblock_tier4',
  'justdirethings:goosoil_tier4',
  'justdirethings:paradoxmachine',
  'justdirethings:eclipsealloy_sword',
  'justdirethings:eclipsealloy_pickaxe',
  'justdirethings:eclipsealloy_axe',
  'justdirethings:eclipsealloy_shovel',
  'justdirethings:eclipsealloy_hoe',
  'justdirethings:eclipsealloy_paxel',
  'justdirethings:bow_eclipsealloy',
  'justdirethings:eclipsegate_wand',
  'justdirethings:time_wand',
  'justdirethings:portalgun',
  'justdirethings:portalgun_v2',
  // Modern Industrialization HV / EV / Nuclear / Fusion
  'modern_industrialization:highly_advanced_machine_hull',
  'modern_industrialization:electric_quarry',
  'modern_industrialization:implosion_compressor',
  'modern_industrialization:vacuum_freezer',
  'modern_industrialization:nuclear_reactor',
  'modern_industrialization:fusion_reactor',
  'modern_industrialization:heat_exchanger',
  'modern_industrialization:hv_steam_turbine',
  'modern_industrialization:large_steam_turbine',
  'modern_industrialization:plasma_turbine',
  'modern_industrialization:hv_diesel_generator',
  'modern_industrialization:large_diesel_generator',
  'modern_industrialization:titanium_drill',
  // Magic IV Relics & Tools (EvilCraft, Nature's Aura Depth, F&A, Occultism, Ars Elemental, Enigmatic Legacy+)
  'evilcraft:bowl_of_promises_tier3',
  'evilcraft:mace_of_destruction',
  'naturesaura:depth_sword',
  'naturesaura:depth_pickaxe',
  'naturesaura:depth_axe',
  'naturesaura:depth_shovel',
  'naturesaura:depth_hoe',
  'forbidden_arcanus:eternal_stella',
  'forbidden_arcanus:dark_nether_star',
  'occultism:miner_marid_master',
  'ars_elemental:mark_of_mastery',
  'eternal_starlight:unrealium_pickaxe',
  'enigmaticlegacyplus:eye_of_nebula',
  'enigmaticlegacyplus:void_pearl',
  'enigmaticlegacyplus:ender_slayer',
  'enigmaticlegacyplus:annihilating_sword',
  // End's Delight
  'ends_delight:end_stove',
  'ends_delight:dragon_egg_shell_knife',
  'ends_delight:dragon_tooth_knife',
  // Orbital Railgun: Renewed
  'orbital_railgun:orbital_railgun',
])

// Tier 4 Endgame Armors (F&A Tyr, Oritech Exo/Jetpack, JDT Eclipse Alloy, Nature's Aura Depth)
global.synota.synotaRestrictArmorSoftLoot('synota/t4_endgame_armor', T4_STAGE, T4_DESC, [
  'forbidden_arcanus:tyr_helmet',
  'forbidden_arcanus:tyr_chestplate',
  'forbidden_arcanus:tyr_leggings',
  'forbidden_arcanus:tyr_boots',
  'oritech:exo_helmet',
  'oritech:exo_chestplate',
  'oritech:exo_leggings',
  'oritech:exo_boots',
  'oritech:jetpack',
  'oritech:exo_jetpack',
  'oritech:jetpack_elytra',
  'oritech:jetpack_exo_elytra',
  'justdirethings:eclipsealloy_helmet',
  'justdirethings:eclipsealloy_chestplate',
  'justdirethings:eclipsealloy_leggings',
  'justdirethings:eclipsealloy_boots',
  'naturesaura:depth_helmet',
  'naturesaura:depth_chest',
  'naturesaura:depth_pants',
  'naturesaura:depth_shoes',
])

// Cataclysm Tier 4 Guardians Signature Weapons & Cursium Armor
global.synota.synotaRestrictItemsSoftLoot('synota/t4_cataclysm_weapons', T4_STAGE, T4_DESC, [
  'cataclysm:the_annihilator',
  'cataclysm:the_immolator',
  'cataclysm:void_forge',
  'cataclysm:gauntlet_of_guard',
  'cataclysm:gauntlet_of_bulwark',
  'cataclysm:gauntlet_of_maelstrom',
  'cataclysm:meat_shredder',
  'cataclysm:laser_gatling',
  'cataclysm:wither_assault_shoulder_weapon',
  'cataclysm:tidal_claws',
  'cataclysm:soul_render',
  'cataclysm:ceraunus',
  'cataclysm:astrape',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t4_cataclysm_armor', T4_STAGE, T4_DESC, [
  'cataclysm:cursium_helmet',
  'cataclysm:cursium_chestplate',
  'cataclysm:cursium_leggings',
  'cataclysm:cursium_boots',
])

// Wave 4+6 Tier 4 Additions: Simply Swords Apex Uniques & Osmium/Prometheum compat,
// Scorched Guns ExoSuits & Endgame Artillery, Cataclysm: Spellbooks Guardian Abyssal/Technomancy Gear,
// Powah! (Spirited/Nitro), Apothic Ender/Alexandria, Reliquary Alkahestry & Endgame Tech/Charms.
var t4SimplySwordsCompat = global.synota.synotaCollectModItemIds('simplyswords', function (path) {
  if (path.indexOf('/') !== -1) return false
  return path.indexOf('osmium_') === 0 || path.indexOf('prometheum_') === 0
})
global.synota.synotaRestrictItemsSoftLoot('synota/t4_simplyswords_compat', T4_STAGE, T4_DESC, t4SimplySwordsCompat)

global.synota.synotaRestrictItemsSoftLoot('synota/t4_simplyswords_apex', T4_STAGE, T4_DESC, [
  'simplyswords:arcanethyst',
  'simplyswords:awakened_lichblade',
  'simplyswords:brimstone_claymore',
  'simplyswords:caelestis',
  'simplyswords:dawnquiver',
  'simplyswords:dreadtide',
  'simplyswords:enigma',
  'simplyswords:harbinger',
  'simplyswords:hearthflame',
  'simplyswords:ionbound_stormscale',
  'simplyswords:livyatan',
  'simplyswords:mjolnir',
  'simplyswords:ribboncleaver',
  'simplyswords:riftmane',
  'simplyswords:soulkeeper',
  'simplyswords:soulpyre',
  'simplyswords:soulrender',
  'simplyswords:soulstalker',
  'simplyswords:stars_edge',
  'simplyswords:stormbringer',
  'simplyswords:storms_edge',
  'simplyswords:sunfire',
  'simplyswords:the_devourer',
  'simplyswords:thunderbrand',
  'simplyswords:watcher_claymore',
  'simplyswords:watching_warglaive',
])

global.synota.synotaRestrictItemsSoftLoot('synota/t4_scguns_endgame', T4_STAGE, T4_DESC, [
  'scguns:exo_suit_core',
  'scguns:advanced_exo_suit_core',
  'scguns:exo_suit_blueprint',
  'scguns:deep_dark_blueprint',
  'scguns:end_blueprint',
  'scguns:jetpack_module',
  'scguns:gas_mask_module',
  'scguns:armor_plate',
  'scguns:heavy_armor_plate',
  'scguns:armor_pouches',
  'scguns:heavy_armor_pouches',
  // Hardened Tier 4 Heavy Artillery, Energy & Explosive Weapons (aligned with 07_balance_hardening.js & synota_core T4)
  'scguns:rocket_rifle',
  'scguns:pulsar',
  'scguns:gauss_rifle',
  'scguns:dozier_rl',
  'scguns:cr4k_mining_laser',
  'scguns:plasgun',
  'scguns:sculk_resonator',
  'scguns:super_shotgun',
  'scguns:whizzbanger',
  // End Blueprint firearms
  'scguns:carapice',
  'scguns:dark_matter',
  'scguns:lone_wonder',
  'scguns:raygun',
  'scguns:shellurker',
  'scguns:weevil',
  // Scorched Blueprint top-tier artillery
  'scguns:astella',
  'scguns:earths_corpse',
  'scguns:flayed_god',
  'scguns:locust',
  'scguns:nervepinch',
  'scguns:newborn_cyst',
  'scguns:prima_materia',
  'scguns:rat_king_and_queen',
  'scguns:sterilizer',
  'scguns:terra_incognita',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t4_scguns_exosuit', T4_STAGE, T4_DESC, [
  'scguns:exo_suit_helmet',
  'scguns:exo_suit_chestplate',
  'scguns:exo_suit_leggings',
  'scguns:exo_suit_boots',
])

global.synota.synotaRestrictItemsSoftLoot('synota/t4_cataclysm_spellbooks_gear', T4_STAGE, T4_DESC, [
  'cataclysm_spellbooks:abyss_spell_book',
  'cataclysm_spellbooks:codex_of_malice_spell_book',
  'cataclysm_spellbooks:disc_driver',
  'cataclysm_spellbooks:void_staff',
  'cataclysm_spellbooks:spellstealer',
  'cataclysm_spellbooks:spirit_sunderer',
  'cataclysm_spellbooks:leviathans_blessing',
  'cataclysm_spellbooks:abyssal_upgrade_orb',
  'cataclysm_spellbooks:technomancy_upgrade_orb',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t4_cataclysm_spellbooks_armor', T4_STAGE, T4_DESC, [
  'cataclysm_spellbooks:abyssal_warlock_helmet',
  'cataclysm_spellbooks:abyssal_warlock_mask',
  'cataclysm_spellbooks:abyssal_warlock_chestplate',
  'cataclysm_spellbooks:abyssal_warlock_leggings',
  'cataclysm_spellbooks:abyssal_warlock_boots',
  'cataclysm_spellbooks:cursium_mage_circlet',
  'cataclysm_spellbooks:cursium_mage_chestplate',
  'cataclysm_spellbooks:cursium_mage_elytra',
  'cataclysm_spellbooks:cursium_mage_skirt',
  'cataclysm_spellbooks:cursium_mage_boots',
  'cataclysm_spellbooks:excelsius_power_visors',
  'cataclysm_spellbooks:excelsius_power_chestplate',
  'cataclysm_spellbooks:excelsius_resist_visors',
  'cataclysm_spellbooks:excelsius_resist_chestplate',
  'cataclysm_spellbooks:excelsius_speed_visors',
  'cataclysm_spellbooks:excelsius_speed_chestplate',
  'cataclysm_spellbooks:excelsius_leggings',
  'cataclysm_spellbooks:excelsius_greaves',
])

var t4PowahItems = global.synota.synotaCollectModItemIds('powah', function (path) {
  if (path == 'crystal_spirited' || path == 'crystal_nitro' || path == 'binding_card_dim') return true
  return path.endsWith('_spirited') || path.endsWith('_nitro')
})
global.synota.synotaRestrictItemsSoftLoot('synota/t4_powah_endgame', T4_STAGE, T4_DESC, t4PowahItems)

global.synota.synotaRestrictItemsSoftLoot('synota/t4_apothic_endgame', T4_STAGE, T4_DESC, [
  'apothic_enchanting:endshelf',
  'apothic_enchanting:pearl_endshelf',
  'apothic_enchanting:draconic_endshelf',
  'apothic_enchanting:ender_library',
  'apothic_enchanting:raven_enchanting_table',
  'ars_additions:void_protection_charm',
  'fluxnetworks:gargantuan_flux_storage',
  'compactmachines:enlarging_module',
  // Reliquary Tier 4 Transmutation & Endgame Relics (aligned with 07_balance_hardening.js & synota_core T4)
  'reliquary:alkahestry_tome',
  'reliquary:alkahestry_altar',
  'reliquary:rending_gale',
  'reliquary:destruction_catalyst',
  'reliquary:midas_touchstone',
])

// =========================================================================
// 3. MEKANISM 10.7 CORE MACHINES, GENERATORS, MEKASUIT & TOOLS (TIER 4)
// =========================================================================
var t4MekanismMachines = global.synota.synotaCollectModItemIds('mekanism', function (path) {
  if (
    path.indexOf('mekasuit_') === 0 ||
    path == 'jetpack' ||
    path == 'jetpack_armored' ||
    path == 'free_runners' ||
    path == 'free_runners_armored' ||
    path == 'hdpe_elytra' ||
    global.synota.synotaIsArmorPath(path)
  ) {
    return false
  }
  var blockedKeywords = [
    'steel_casing', 'metallurgic_infuser', 'enrichment_chamber', 'osmium_compressor', 'crusher',
    'purification_chamber', 'chemical_', 'electrolytic_separator', 'pressurized_reaction',
    'isotopic_centrifuge', 'solar_neutron', 'antiprotonic_nucleosynthesizer', 'sps_',
    'supercharged_coil', 'digital_miner', 'teleporter', 'quantum_entangloporter',
    'qio_', 'oredictionificator', 'cardboard_box', 'configurator', 'modification_station',
    'atomic_disassembler', 'meka_tool', 'robit', 'factory', 'combiner', 'energized_smelter',
    'universal_cable', 'mechanical_pipe', 'logistical_transporter', 'pressurized_tube',
    'energy_cube', 'induction_', 'laser',
    'dimensional_stabilizer', 'formulaic_assemblicator', 'precision_sawmill',
    'rotary_condensentrator', 'electric_pump', 'fluidic_plenisher',
    'resistive_heater', 'fuelwood_heater', 'flamethrower', 'scuba_tank',
    'chargepad', 'personal_chest', 'personal_barrel', '_bin', '_fluid_tank',
    'boiler_', 'dynamic_', 'thermal_evaporation_',
  ]
  for (var i = 0; i < blockedKeywords.length; i++) {
    if (path.indexOf(blockedKeywords[i]) !== -1) return true
  }
  return false
})
global.synota.synotaRestrictItemsSoftLoot('synota/t4_mekanism_machines', T4_STAGE, T4_DESC, t4MekanismMachines)

var t4MekanismArmor = global.synota.synotaCollectModItemIds('mekanism', function (path) {
  return (
    path.indexOf('mekasuit_') === 0 ||
    path == 'jetpack' ||
    path == 'jetpack_armored' ||
    path == 'free_runners' ||
    path == 'free_runners_armored' ||
    path == 'hdpe_elytra'
  )
})
global.synota.synotaRestrictArmorSoftLoot('synota/t4_mekanism_armor', T4_STAGE, T4_DESC, t4MekanismArmor)

var t4MekGenItems = global.synota.synotaCollectModItemIds('mekanismgenerators', function (path) {
  var genKeywords = [
    'generator', 'reactor', 'turbine', 'fission_', 'fusion_',
    'control_rod_assembly', 'rotational_complex', 'electromagnetic_coil',
    'saturating_condenser', 'laser_focus_matrix', 'hohlraum',
  ]
  for (var i = 0; i < genKeywords.length; i++) {
    if (path.indexOf(genKeywords[i]) !== -1) return true
  }
  return false
})
global.synota.synotaRestrictItemsSoftLoot('synota/t4_mekanism_generators', T4_STAGE, T4_DESC, t4MekGenItems)

var t4MekToolsPrefixes = ['osmium_', 'refined_obsidian_', 'refined_glowstone_']
var t4MekToolsItems = global.synota.synotaCollectModItemIds('mekanismtools', function (path) {
  for (var i = 0; i < t4MekToolsPrefixes.length; i++) {
    if (path.indexOf(t4MekToolsPrefixes[i]) === 0) return !global.synota.synotaIsArmorPath(path)
  }
  return false
})
global.synota.synotaRestrictItemsSoftLoot('synota/t4_mekanism_tools', T4_STAGE, T4_DESC, t4MekToolsItems)

var t4MekToolsArmor = global.synota.synotaCollectModItemIds('mekanismtools', function (path) {
  for (var i = 0; i < t4MekToolsPrefixes.length; i++) {
    if (path.indexOf(t4MekToolsPrefixes[i]) === 0) return global.synota.synotaIsArmorPath(path)
  }
  return false
})
global.synota.synotaRestrictArmorSoftLoot('synota/t4_mekanism_tools_armor', T4_STAGE, T4_DESC, t4MekToolsArmor)

// =========================================================================
// 4. TIER 5: MAGITECH CONVERGENCE APEX LOCKS (tier_5_convergence)
// =========================================================================
global.synota.synotaRestrictItemsSoftLoot('synota/t5_quantum_apex_gear', T5_STAGE, T5_DESC, [
  'modern_industrialization:quantum_machine_hull',
  'modern_industrialization:quantum_machine_casing',
  'modern_industrialization:quantum_sword',
  'modern_industrialization:quantum_upgrade',
  'modern_industrialization:replicator',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t5_quantum_apex_armor', T5_STAGE, T5_DESC, [
  'modern_industrialization:quantum_helmet',
  'modern_industrialization:quantum_chestplate',
  'modern_industrialization:quantum_leggings',
  'modern_industrialization:quantum_boots',
  'modern_industrialization:gravichestplate',
])
