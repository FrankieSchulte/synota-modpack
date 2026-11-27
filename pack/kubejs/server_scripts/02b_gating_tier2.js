// priority: 790
// Phase 3 — Tier 2: Sky & Steel (tier_2_sky_and_steel) AStages Anti-Skip Gating
// Covers: The Aether dimension/ores/gear, Thermal Expansion/Dynamics/Cultivation,
//         Mob Grinding Utils, Pipez T2, Botania T2, and Weapons of Miracles T2.
// NOTE: Strictly uses `var` (KubeJS 2001.6.5 / Rhino rule — never `const`/`let`).

var T2_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T2
var T2_DESC = 'Tier 2: Sky & Steel (Defeat a Frontier Guardian Boss)'

// 1. SEALED AETHER DIMENSION GATE
// Message includes "Portal is sealed" so synota_core promotes it to the Danger Portal Banner!
global.synotaSafe('synota/dim_aether', function () {
  AStages.addRestrictionForDimension('synota/dim_aether', T2_STAGE, 'aether:the_aether')
    .enterMessage(function () {
      return Text.aqua('✖ The Aether Portal is sealed! Defeat a Tier 1 Frontier Guardian (Tier 2: Sky & Steel) to enter.')
    })
})

// 2. AETHER DISGUISED ORES (defense-in-depth; drop holystone/cobble if mined before Tier 2)
global.synotaRestrictOre('synota/ore_aether_ambrosium', T2_STAGE, 'aether:ambrosium_ore', 'aether:holystone')
global.synotaRestrictOre('synota/ore_aether_zanite', T2_STAGE, 'aether:zanite_ore', 'aether:holystone')
global.synotaRestrictOre('synota/ore_aether_gravitite', T2_STAGE, 'aether:gravitite_ore', 'aether:holystone')

// 3. AETHER STATIONS, TOOLS, WEAPONS & ACCESSORIES (Soft-Loot)
global.synotaRestrictItemsSoftLoot('synota/t2_aether_gear', T2_STAGE, T2_DESC, [
  'aether:altar',
  'aether:freezer',
  'aether:incubator',
  'aether:sun_altar',
  'aether:zanite_pickaxe',
  'aether:zanite_axe',
  'aether:zanite_shovel',
  'aether:zanite_hoe',
  'aether:zanite_sword',
  'aether:zanite_gloves',
  'aether:gravitite_pickaxe',
  'aether:gravitite_axe',
  'aether:gravitite_shovel',
  'aether:gravitite_hoe',
  'aether:gravitite_sword',
  'aether:gravitite_gloves',
  'aether:valkyrie_pickaxe',
  'aether:valkyrie_axe',
  'aether:valkyrie_shovel',
  'aether:valkyrie_hoe',
  'aether:valkyrie_lance',
  'aether:valkyrie_gloves',
  'aether:valkyrie_cape',
  'aether:neptune_gloves',
  'aether:phoenix_gloves',
  'aether:phoenix_bow',
])

global.synotaRestrictArmorSoftLoot('synota/t2_aether_armor', T2_STAGE, T2_DESC, [
  'aether:zanite_helmet',
  'aether:zanite_chestplate',
  'aether:zanite_leggings',
  'aether:zanite_boots',
  'aether:gravitite_helmet',
  'aether:gravitite_chestplate',
  'aether:gravitite_leggings',
  'aether:gravitite_boots',
  'aether:valkyrie_helmet',
  'aether:valkyrie_chestplate',
  'aether:valkyrie_leggings',
  'aether:valkyrie_boots',
  'aether:neptune_helmet',
  'aether:neptune_chestplate',
  'aether:neptune_leggings',
  'aether:neptune_boots',
  'aether:phoenix_helmet',
  'aether:phoenix_chestplate',
  'aether:phoenix_leggings',
  'aether:phoenix_boots',
])

// 4. WEAPONS OF MIRACLES TIER 2 (Diamond & Emerald Gear)
global.synotaRestrictItemsSoftLoot('synota/t2_wom_weapons', T2_STAGE, T2_DESC, [
  'wom:diamond_greataxe',
  'wom:diamond_staff',
])

global.synotaRestrictArmorSoftLoot('synota/t2_wom_armor', T2_STAGE, T2_DESC, [
  'wom:diamond_armbracelet',
  'wom:diamond_crown',
  'wom:diamond_legbottomseal',
  'wom:diamond_legtopseal',
  'wom:emerald_anklebracelet',
  'wom:emerald_chakra',
  'wom:emerald_earrings',
  'wom:emerald_tasset',
])

// 5. THERMAL SERIES (Expansion, Dynamics, Cultivation)
global.synotaRestrictItemsSoftLoot('synota/t2_thermal_machines', T2_STAGE, T2_DESC, [
  'thermal:machine_frame',
  'thermal:dynamo_stirling',
  'thermal:dynamo_magmatic',
  'thermal:dynamo_compression',
  'thermal:dynamo_gourmand',
  'thermal:dynamo_lapidary',
  'thermal:dynamo_numismatic',
  'thermal:machine_pulverizer',
  'thermal:machine_furnace',
  'thermal:machine_smelter',
  'thermal:machine_press',
  'thermal:machine_centrifuge',
  'thermal:machine_crucible',
  'thermal:machine_chiller',
  'thermal:machine_insolator',
  'thermal:machine_sawmill',
  'thermal:machine_crafter',
  'thermal:machine_pyrolyzer',
  'thermal:machine_refinery',
  'thermal:energy_duct',
  'thermal:fluid_duct',
  'thermal:fluid_duct_windowed',
])

// 6. MOB GRINDING UTILS & PIPEZ (Tier 2 Automation)
global.synotaRestrictItemsSoftLoot('synota/t2_mgu_and_pipez', T2_STAGE, T2_DESC, [
  'mob_grinding_utils:saw',
  'mob_grinding_utils:fan',
  'mob_grinding_utils:absorption_hopper',
  'mob_grinding_utils:dreadful_dirt',
  'mob_grinding_utils:delightful_dirt',
  'mob_grinding_utils:entity_spawner',
  'pipez:basic_upgrade',
  'pipez:improved_upgrade',
])

// 7. BOTANIA TIER 2 CORE STATIONS & GEAR
global.synotaRestrictItemsSoftLoot('synota/t2_botania_core', T2_STAGE, T2_DESC, [
  'botania:apothecary_default',
  'botania:mana_pool',
  'botania:diluted_pool',
  'botania:mana_spreader',
  'botania:runic_altar',
  'botania:terra_plate',
  'botania:manasteel_pick',
  'botania:manasteel_axe',
  'botania:manasteel_shovel',
  'botania:manasteel_sword',
  'botania:manasteel_shears',
  'botania:terra_pick',
  'botania:terra_axe',
  'botania:terra_sword',
])

global.synotaRestrictArmorSoftLoot('synota/t2_botania_armor', T2_STAGE, T2_DESC, [
  'botania:manasteel_helmet',
  'botania:manasteel_chestplate',
  'botania:manasteel_leggings',
  'botania:manasteel_boots',
  'botania:terrasteel_helmet',
  'botania:terrasteel_chestplate',
  'botania:terrasteel_leggings',
  'botania:terrasteel_boots',
])

// 8. WAVE 2 — TERRAMITY TIER 2 ORES, GADGETS, EARLY FIREARMS & ALLOY GEAR
global.synotaRestrictOre('synota/ore_terramity_sapphire', T2_STAGE, 'terramity:sapphire_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_terramity_deepslate_sapphire', T2_STAGE, 'terramity:deepslate_sapphire_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_terramity_topaz', T2_STAGE, 'terramity:topaz_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_terramity_deepslate_topaz', T2_STAGE, 'terramity:deepslate_topaz_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_terramity_deepslate_dimlite', T2_STAGE, 'terramity:deepslate_dimlite_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_terramity_gaianite', T2_STAGE, 'terramity:gaianite_cluster_ore', 'minecraft:deepslate')

var t2TerramityItems = global.synotaCollectModItemIds('terramity', function (path) {
  return global.synotaClassifyTerramityTier(path) == 't2' && !global.synotaIsArmorPath(path)
})
global.synotaRestrictItemsSoftLoot('synota/t2_terramity_gear', T2_STAGE, T2_DESC, t2TerramityItems)

var t2TerramityArmor = global.synotaCollectModItemIds('terramity', function (path) {
  return global.synotaClassifyTerramityTier(path) == 't2' && global.synotaIsArmorPath(path)
})
global.synotaRestrictArmorSoftLoot('synota/t2_terramity_armor', T2_STAGE, T2_DESC, t2TerramityArmor)

// 9. WAVE 2 — SKARRIER MOBS TIER 2 ORES, RESISTEEL & SEMI-LIVING FLESH GEAR
global.synotaRestrictOre('synota/ore_skarrier_diamond', T2_STAGE, 'skarrier_mobs:wrong_deepslate_ore_diamond', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_skarrier_tangled_diamond', T2_STAGE, 'skarrier_mobs:tangled_wrong_deepslate_ore_diamond', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_skarrier_emerald', T2_STAGE, 'skarrier_mobs:wrong_deepslate_ore_emerald', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_skarrier_tangled_emerald', T2_STAGE, 'skarrier_mobs:tangled_wrong_deepslate_ore_emerald', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_skarrier_gold', T2_STAGE, 'skarrier_mobs:wrong_deepslate_ore_gold', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_skarrier_tangled_gold', T2_STAGE, 'skarrier_mobs:tangled_wrong_deepslate_ore_gold', 'minecraft:deepslate')

global.synotaRestrictItemsSoftLoot('synota/t2_skarrier_tools', T2_STAGE, T2_DESC, [
  'skarrier_mobs:resisteel_sword',
  'skarrier_mobs:resisteel_pickaxe',
  'skarrier_mobs:resisteel_axe',
  'skarrier_mobs:resisteel_shovel',
  'skarrier_mobs:resisteel_hoe',
])

global.synotaRestrictArmorSoftLoot('synota/t2_skarrier_armor', T2_STAGE, T2_DESC, [
  'skarrier_mobs:resisteel_helmet',
  'skarrier_mobs:resisteel_chestplate',
  'skarrier_mobs:resisteel_leggings',
  'skarrier_mobs:resisteel_boots',
  'skarrier_mobs:semi_living_flesh_armor_helmet',
  'skarrier_mobs:semi_living_flesh_armor_chestplate',
  'skarrier_mobs:semi_living_flesh_armor_leggings',
  'skarrier_mobs:semi_living_flesh_armor_boots',
])

// 10. WAVE 4 — MEKANISM TOOLS TIER 2 (Diamond Paxel & Steel Tools/Armor)
var t2MekToolsItems = global.synotaCollectModItemIds('mekanismtools', function (path) {
  if (path == 'diamond_paxel') return true
  return path.indexOf('steel_') === 0 && !global.synotaIsArmorPath(path)
})
global.synotaRestrictItemsSoftLoot('synota/t2_mekanism_tools', T2_STAGE, T2_DESC, t2MekToolsItems)

var t2MekToolsArmor = global.synotaCollectModItemIds('mekanismtools', function (path) {
  return path.indexOf('steel_') === 0 && global.synotaIsArmorPath(path)
})
global.synotaRestrictArmorSoftLoot('synota/t2_mekanism_tools_armor', T2_STAGE, T2_DESC, t2MekToolsArmor)

// 11. WAVE 5 — HEXEREI BROOMS, ARS ELEMENTAL, DEEP AETHER & AETHER REDUX (TIER 2)
global.synotaRestrictItemsSoftLoot('synota/t2_hexerei_brooms', T2_STAGE, T2_DESC, [
  'hexerei:mahogany_broom',
  'hexerei:willow_broom',
  'hexerei:witch_hazel_broom',
])

global.synotaRestrictItemsSoftLoot('synota/t2_ars_elemental_gear', T2_STAGE, T2_DESC, [
  'ars_elemental:fire_focus',
  'ars_elemental:water_focus',
  'ars_elemental:air_focus',
  'ars_elemental:earth_focus',
  'ars_elemental:necrotic_focus',
  'ars_elemental:fire_bangle',
  'ars_elemental:water_bangle',
  'ars_elemental:air_bangle',
  'ars_elemental:earth_bangle',
  'ars_elemental:anima_bangle',
  'ars_elemental:summon_bangle',
  'ars_elemental:caster_bag',
  'ars_elemental:siren_charm',
  'ars_elemental:firenando_charm',
])

global.synotaRestrictArmorSoftLoot('synota/t2_ars_elemental_armor', T2_STAGE, T2_DESC, [
  'ars_elemental:fire_hat',
  'ars_elemental:fire_robes',
  'ars_elemental:fire_leggings',
  'ars_elemental:fire_boots',
  'ars_elemental:aqua_hat',
  'ars_elemental:aqua_robes',
  'ars_elemental:aqua_leggings',
  'ars_elemental:aqua_boots',
  'ars_elemental:air_hat',
  'ars_elemental:air_robes',
  'ars_elemental:air_leggings',
  'ars_elemental:air_boots',
  'ars_elemental:earth_hat',
  'ars_elemental:earth_robes',
  'ars_elemental:earth_leggings',
  'ars_elemental:earth_boots',
])

global.synotaRestrictOre('synota/ore_deep_aether_skyjade', T2_STAGE, 'deep_aether:skyjade_ore', 'aether:holystone')
global.synotaRestrictOre('synota/ore_aether_redux_veridium', T2_STAGE, 'aether_redux:veridium_ore', 'aether:holystone')

global.synotaRestrictItemsSoftLoot('synota/t2_deep_aether_gear', T2_STAGE, T2_DESC, [
  'deep_aether:combiner',
  'deep_aether:aerwhale_saddle',
  'deep_aether:slider_eye',
  'deep_aether:sun_core',
  'deep_aether:storm_sword',
  'deep_aether:skyjade_sword',
  'deep_aether:skyjade_pickaxe',
  'deep_aether:skyjade_axe',
  'deep_aether:skyjade_shovel',
  'deep_aether:skyjade_hoe',
  'deep_aether:skyjade_shield',
  'deep_aether:skyjade_gloves',
  'deep_aether:skyjade_ring',
  'deep_aether:stratus_sword',
  'deep_aether:stratus_pickaxe',
  'deep_aether:stratus_axe',
  'deep_aether:stratus_shovel',
  'deep_aether:stratus_hoe',
  'deep_aether:stratus_shield',
  'deep_aether:stratus_gloves',
  'deep_aether:stratus_ring',
  'deep_aether:stormforged_gloves',
])

global.synotaRestrictArmorSoftLoot('synota/t2_deep_aether_armor', T2_STAGE, T2_DESC, [
  'deep_aether:skyjade_helmet',
  'deep_aether:skyjade_chestplate',
  'deep_aether:skyjade_leggings',
  'deep_aether:skyjade_boots',
  'deep_aether:stratus_helmet',
  'deep_aether:stratus_chestplate',
  'deep_aether:stratus_leggings',
  'deep_aether:stratus_boots',
  'deep_aether:stormforged_helmet',
  'deep_aether:stormforged_chestplate',
  'deep_aether:stormforged_leggings',
  'deep_aether:stormforged_boots',
])

global.synotaRestrictItemsSoftLoot('synota/t2_aether_redux_gear', T2_STAGE, T2_DESC, [
  'aether_redux:veridium_sword',
  'aether_redux:veridium_pickaxe',
  'aether_redux:veridium_axe',
  'aether_redux:veridium_shovel',
  'aether_redux:veridium_hoe',
  'aether_redux:veridium_dart_shooter',
  'aether_redux:infused_veridium_sword',
  'aether_redux:infused_veridium_pickaxe',
  'aether_redux:infused_veridium_axe',
  'aether_redux:infused_veridium_shovel',
  'aether_redux:infused_veridium_hoe',
  'aether_redux:infused_veridium_dart_shooter',
  'aether_redux:subzero_crossbow',
  'aether_redux:solar_emblem',
  'aether_redux:vampire_amulet',
  'aether_redux:sentry_ring',
])
