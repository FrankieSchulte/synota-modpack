// priority: 770
// Phase 4 — Tier 4: Void & Mastery (tier_4_void_mastery) & Tier 5: Magitech Convergence (tier_5_convergence)
// Covers: Terramity T4-T5 ores/bombs/ocarina/alloy gear, Skarrier Mobs T4 Tyrant armor,
//         Cataclysm T4 Guardians boss gear, Botania Gaia, Forbidden & Arcanus endgame,
//         Industrial Foregoing Supreme/Infinity, RSInfinityBooster Dimension Card,
//         Enigmatic Legacy T4 relics, and future-proof Mekanism T4 hooks (auto-activates when installed!).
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

// Mekanism ores (safely skipped until Agent 4 installs Mekanism in Wave 3, then activates automatically!)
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

// Mekanism Core Machines, Generators, Tools & MekaSuit (auto-activates once Mekanism is added!)
var t4MekanismMachines = global.synotaCollectModItemIds('mekanism', function (path) {
  var blockedKeywords = [
    'metallurgic_infuser', 'enrichment_chamber', 'osmium_compressor', 'crusher',
    'purification_chamber', 'chemical_', 'electrolytic_separator', 'pressurized_reaction',
    'isotopic_centrifuge', 'solar_neutron', 'sps_', 'digital_miner', 'teleporter',
    'quantum_entangloporter', 'qio_', 'atomic_disassembler', 'meka_tool',
    'jetpack', 'free_runners', 'robit', 'factory', 'combiner', 'energized_smelter',
  ]
  for (var i = 0; i < blockedKeywords.length; i++) {
    if (path.indexOf(blockedKeywords[i]) !== -1) return !global.synotaIsArmorPath(path)
  }
  return false
})
global.synotaRestrictItemsSoftLoot('synota/t4_mekanism_machines', T4_STAGE, T4_DESC, t4MekanismMachines)

var t4MekanismArmor = global.synotaCollectModItemIds('mekanism', function (path) {
  return path.indexOf('mekasuit') !== -1 || path.indexOf('jetpack') !== -1 || path.indexOf('free_runners') !== -1
})
global.synotaRestrictArmorSoftLoot('synota/t4_mekanism_armor', T4_STAGE, T4_DESC, t4MekanismArmor)

var t4MekGenItems = global.synotaCollectModItemIds('mekanismgenerators', function (path) {
  return path.indexOf('generator') !== -1 || path.indexOf('reactor') !== -1 || path.indexOf('turbine') !== -1
})
global.synotaRestrictItemsSoftLoot('synota/t4_mekanism_generators', T4_STAGE, T4_DESC, t4MekGenItems)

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
