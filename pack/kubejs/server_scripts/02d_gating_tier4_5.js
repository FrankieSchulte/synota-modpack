// priority: 770
// Phase 4 — Tier 4: Void & Mastery (tier_4_void_mastery) & Tier 5: Magitech Convergence (tier_5_convergence)
// Covers: Terramity T4-T5 ores/bombs/ocarina/alloy gear, Skarrier Mobs T4 Tyrant armor,
//         Cataclysm T4 Guardians boss gear, Botania Gaia, Forbidden & Arcanus endgame,
//         Industrial Foregoing Supreme/Infinity, RSInfinityBooster Dimension Card,
//         Enigmatic Legacy T4 relics, and Mekanism 10.4.16 (core, generators & tools).
// NOTE: Strictly uses `var` (KubeJS 2001.6.5 / Rhino rule — never `const`/`let`).

var T4_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T4
var T4_DESC = 'Tier 4: Void & Mastery (Conquer a Tier 3 Nether Lord + T3 Branch Proof)'

var T5_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T5
var T5_DESC = 'Tier 5: Magitech Convergence (Conquer 2+ Tier 4 Guardians + T4 Branch Proof)'

// =========================================================================
// 1. TIER 4 DISGUISED ORES (Terramity End/Void + Mekanism future-proof)
// =========================================================================
global.synotaRestrictOre('synota/ore_terramity_end_onyx', T4_STAGE, 'terramity:end_onyx_ore', 'minecraft:end_stone')
global.synotaRestrictOre('synota/ore_terramity_end_iridium', T4_STAGE, 'terramity:end_iridium_ore', 'minecraft:end_stone')
global.synotaRestrictOre('synota/ore_terramity_cosmic', T4_STAGE, 'terramity:cosmic_ore', 'minecraft:end_stone')
global.synotaRestrictOre('synota/ore_terramity_profaned', T4_STAGE, 'terramity:profaned_ore', 'minecraft:end_stone')

// Mekanism 10.4.16 Tier 4 disguised ores (Tin/Lead worldgen disabled by Agent 4)
global.synotaRestrictOre('synota/ore_mekanism_osmium', T4_STAGE, 'mekanism:osmium_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_mekanism_deepslate_osmium', T4_STAGE, 'mekanism:deepslate_osmium_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_mekanism_uranium', T4_STAGE, 'mekanism:uranium_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_mekanism_deepslate_uranium', T4_STAGE, 'mekanism:deepslate_uranium_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_mekanism_fluorite', T4_STAGE, 'mekanism:fluorite_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_mekanism_deepslate_fluorite', T4_STAGE, 'mekanism:deepslate_fluorite_ore', 'minecraft:deepslate')

// =========================================================================
// 2. TIER 4 ENDGAME STATIONS, RELICS & BOSS GEAR (Soft-Loot)
// =========================================================================
global.synotaRestrictItemsSoftLoot('synota/t4_endgame_stations_and_relics', T4_STAGE, T4_DESC, [
  'botania:gaia_pylon',
  'botania:gaia_ingot',
  'forbidden_arcanus:eternal_stella',
  'forbidden_arcanus:dark_nether_star',
  'industrialforegoing:machine_frame_supreme',
  'industrialforegoing:infinity_drill',
  'industrialforegoing:infinity_hammer',
  'industrialforegoing:infinity_backpack',
  'rsinfinitybooster:dimension_card',
  'occultism:miner_marid_master',
  'enigmaticlegacy:eye_of_nebula',
  'enigmaticlegacy:void_pearl',
  'enigmaticlegacy:angel_blessing',
  'ars_elemental:mark_of_mastery',
  'bloodmagic:archmagebloodorb',
  'bloodmagic:etherealslate',
  'bloodmagic:ingot_hellforged',
  'bloodmagic:hellforgedparts',
  'ends_delight:end_stove',
  'ends_delight:dragon_egg_shell_knife',
  'ends_delight:dragon_tooth_knife',
])

// Wave 5 — Blood Magic Endless Realm & Demonite Ore (Tier 4)
global.synotaSafe('synota/dim_bloodmagic_dungeon', function () {
  AStages.addRestrictionForDimension('synota/dim_bloodmagic_dungeon', T4_STAGE, 'bloodmagic:dungeon')
    .enterMessage(function () {
      return Text.darkRed('✖ The Endless Realm Portal is sealed! Conquer a Tier 3 Nether Lord (Tier 4: Void & Mastery) to enter.')
    })
})
global.synotaRestrictOre('synota/ore_bloodmagic_dungeon', T4_STAGE, 'bloodmagic:dungeon_ore', 'minecraft:deepslate')

// Wave 5 — Deeper and Darker Warden Gear & Soul Elytra (Tier 4)
global.synotaRestrictItemsSoftLoot('synota/t4_deeperdarker_warden_gear', T4_STAGE, T4_DESC, [
  'deeperdarker:warden_sword',
  'deeperdarker:warden_pickaxe',
  'deeperdarker:warden_axe',
  'deeperdarker:warden_shovel',
  'deeperdarker:warden_hoe',
  'deeperdarker:warden_upgrade_smithing_template',
])

global.synotaRestrictArmorSoftLoot('synota/t4_deeperdarker_warden_armor', T4_STAGE, T4_DESC, [
  'deeperdarker:warden_helmet',
  'deeperdarker:warden_chestplate',
  'deeperdarker:warden_leggings',
  'deeperdarker:warden_boots',
  'deeperdarker:soul_elytra',
])

global.synotaRestrictArmorSoftLoot('synota/t4_fa_tyr_armor', T4_STAGE, T4_DESC, [
  'forbidden_arcanus:tyr_helmet',
  'forbidden_arcanus:tyr_chestplate',
  'forbidden_arcanus:tyr_leggings',
  'forbidden_arcanus:tyr_boots',
])

// Cataclysm Tier 4 Guardians Signature Weapons & Cursium Armor
global.synotaRestrictItemsSoftLoot('synota/t4_cataclysm_weapons', T4_STAGE, T4_DESC, [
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

global.synotaRestrictArmorSoftLoot('synota/t4_cataclysm_armor', T4_STAGE, T4_DESC, [
  'cataclysm:cursium_helmet',
  'cataclysm:cursium_chestplate',
  'cataclysm:cursium_leggings',
  'cataclysm:cursium_boots',
])

// Skarrier Mobs Tier 4 Endorah / Tyrant Armor
global.synotaRestrictArmorSoftLoot('synota/t4_skarrier_tyrant_armor', T4_STAGE, T4_DESC, [
  'skarrier_mobs:tyrant_armor_helmet',
  'skarrier_mobs:tyrant_armor_chestplate',
  'skarrier_mobs:tyrant_armor_leggings',
  'skarrier_mobs:tyrant_armor_boots',
])

// Terramity Tier 4 Void / Nyxium / Reverium / Exodium / Antimatter / Ocarina
var t4TerramityItems = global.synotaCollectModItemIds('terramity', function (path) {
  return global.synotaClassifyTerramityTier(path) == 't4' && !global.synotaIsArmorPath(path)
})
global.synotaRestrictItemsSoftLoot('synota/t4_terramity_gear', T4_STAGE, T4_DESC, t4TerramityItems)

var t4TerramityArmor = global.synotaCollectModItemIds('terramity', function (path) {
  return global.synotaClassifyTerramityTier(path) == 't4' && global.synotaIsArmorPath(path)
})
global.synotaRestrictArmorSoftLoot('synota/t4_terramity_armor', T4_STAGE, T4_DESC, t4TerramityArmor)

// Mekanism 10.4.16 Core Machines, Logistics, Reactors, MekaSuit & Mekanism Tools
var t4MekanismMachines = global.synotaCollectModItemIds('mekanism', function (path) {
  if (
    path.indexOf('mekasuit_') === 0 ||
    path == 'jetpack' ||
    path == 'jetpack_armored' ||
    path == 'free_runners' ||
    path == 'free_runners_armored' ||
    path == 'hdpe_elytra' ||
    global.synotaIsArmorPath(path)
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
  ]
  for (var i = 0; i < blockedKeywords.length; i++) {
    if (path.indexOf(blockedKeywords[i]) !== -1) return true
  }
  return false
})
global.synotaRestrictItemsSoftLoot('synota/t4_mekanism_machines', T4_STAGE, T4_DESC, t4MekanismMachines)

var t4MekanismArmor = global.synotaCollectModItemIds('mekanism', function (path) {
  return (
    path.indexOf('mekasuit_') === 0 ||
    path == 'jetpack' ||
    path == 'jetpack_armored' ||
    path == 'free_runners' ||
    path == 'free_runners_armored' ||
    path == 'hdpe_elytra'
  )
})
global.synotaRestrictArmorSoftLoot('synota/t4_mekanism_armor', T4_STAGE, T4_DESC, t4MekanismArmor)

var t4MekGenItems = global.synotaCollectModItemIds('mekanismgenerators', function (path) {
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
global.synotaRestrictItemsSoftLoot('synota/t4_mekanism_generators', T4_STAGE, T4_DESC, t4MekGenItems)

var t4MekToolsPrefixes = ['osmium_', 'refined_obsidian_', 'refined_glowstone_']
var t4MekToolsItems = global.synotaCollectModItemIds('mekanismtools', function (path) {
  for (var i = 0; i < t4MekToolsPrefixes.length; i++) {
    if (path.indexOf(t4MekToolsPrefixes[i]) === 0) return !global.synotaIsArmorPath(path)
  }
  return false
})
global.synotaRestrictItemsSoftLoot('synota/t4_mekanism_tools', T4_STAGE, T4_DESC, t4MekToolsItems)

var t4MekToolsArmor = global.synotaCollectModItemIds('mekanismtools', function (path) {
  for (var i = 0; i < t4MekToolsPrefixes.length; i++) {
    if (path.indexOf(t4MekToolsPrefixes[i]) === 0) return global.synotaIsArmorPath(path)
  }
  return false
})
global.synotaRestrictArmorSoftLoot('synota/t4_mekanism_tools_armor', T4_STAGE, T4_DESC, t4MekToolsArmor)

// =========================================================================
// 3. TIER 5: MAGITECH CONVERGENCE APEX LOCKS (tier_5_convergence)
// =========================================================================
global.synotaRestrictOre('synota/ore_terramity_bedrock_black_matter', T5_STAGE, 'terramity:bedrock_black_matter_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_terramity_decayed_black_matter', T5_STAGE, 'terramity:decayed_black_matter_ore', 'minecraft:deepslate')

var t5TerramityItems = global.synotaCollectModItemIds('terramity', function (path) {
  return global.synotaClassifyTerramityTier(path) == 't5' && !global.synotaIsArmorPath(path)
})
global.synotaRestrictItemsSoftLoot('synota/t5_terramity_apex_gear', T5_STAGE, T5_DESC, t5TerramityItems)

var t5TerramityArmor = global.synotaCollectModItemIds('terramity', function (path) {
  return global.synotaClassifyTerramityTier(path) == 't5' && global.synotaIsArmorPath(path)
})
global.synotaRestrictArmorSoftLoot('synota/t5_terramity_apex_armor', T5_STAGE, T5_DESC, t5TerramityArmor)
