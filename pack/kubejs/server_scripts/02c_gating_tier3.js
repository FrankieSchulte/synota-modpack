// priority: 780
// Phase 3 — Tier 3: Scorched Depths (tier_3_scorched_depths) & Tier 4 Preview Anti-Skip Gating
// Covers: Overworld & Nether Tier 3 ores (disguised -> cobble/deepslate/netherrack),
//         Refined Storage (+ Addons / ExtraStorage), Ender IO, Industrial Foregoing,
//         LaserIO, HNN, Productive Bees, Pipez T3, Occultism, Malum, Forbidden & Arcanus,
//         Botania Alfheim, Enigmatic Legacy, Weapons of Miracles T3+, and Tier 4 locks.
// NOTE: Strictly uses `var` (KubeJS 2001.6.5 / Rhino rule — never `const`/`let`).

var T3_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T3
var T3_DESC = 'Tier 3: Scorched Depths (Defeat the Aether Sun Spirit)'

// 1. TIER 3 DISGUISED ORES (Overworld anti-skip + Nether defense-in-depth)
global.synotaRestrictOre('synota/ore_iesnium', T3_STAGE, 'occultism:iesnium_ore', 'minecraft:netherrack')

global.synotaRestrictOre('synota/ore_malum_soulstone', T3_STAGE, 'malum:soulstone_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_malum_deepslate_soulstone', T3_STAGE, 'malum:deepslate_soulstone_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_malum_brilliant', T3_STAGE, 'malum:brilliant_stone', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_malum_deepslate_brilliant', T3_STAGE, 'malum:brilliant_deepslate', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_malum_cthonic_gold', T3_STAGE, 'malum:cthonic_gold_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_malum_blazing_quartz', T3_STAGE, 'malum:blazing_quartz_ore', 'minecraft:netherrack')
global.synotaRestrictOre('synota/ore_malum_natural_quartz', T3_STAGE, 'malum:natural_quartz_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_malum_deepslate_quartz', T3_STAGE, 'malum:deepslate_quartz_ore', 'minecraft:deepslate')

global.synotaRestrictOre('synota/ore_fa_arcane_crystal', T3_STAGE, 'forbidden_arcanus:arcane_crystal_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_fa_deepslate_arcane_crystal', T3_STAGE, 'forbidden_arcanus:deepslate_arcane_crystal_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_fa_xpetrified', T3_STAGE, 'forbidden_arcanus:xpetrified_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_fa_stella_arcanum', T3_STAGE, 'forbidden_arcanus:stella_arcanum', 'minecraft:stone')

// 2. REFINED STORAGE (+ ADDONS, EXTRASTORAGE, RSINFINITYBOOSTER)
global.synotaRestrictItemsSoftLoot('synota/t3_refined_storage', T3_STAGE, T3_DESC, [
  'refinedstorage:machine_casing',
  'refinedstorage:controller',
  'refinedstorage:disk_drive',
  'refinedstorage:grid',
  'refinedstorage:crafting_grid',
  'refinedstorage:pattern_grid',
  'refinedstorage:fluid_grid',
  'refinedstorage:crafter',
  'refinedstorage:crafter_manager',
  'refinedstorage:importer',
  'refinedstorage:exporter',
  'refinedstorage:external_storage',
  'refinedstorage:wireless_transmitter',
  'refinedstorage:network_transmitter',
  'refinedstorage:network_receiver',
  'refinedstorageaddons:wireless_crafting_grid',
  'extrastorage:iron_crafter',
  'extrastorage:gold_crafter',
  'extrastorage:diamond_crafter',
  'extrastorage:netherite_crafter',
  'rsinfinitybooster:infinity_card',
])

// 3. ENDER IO MACHINES & CONDUITS
global.synotaRestrictItemsSoftLoot('synota/t3_enderio', T3_STAGE, T3_DESC, [
  'enderio:primitive_alloy_smelter',
  'enderio:alloy_smelter',
  'enderio:sag_mill',
  'enderio:slice_and_splice',
  'enderio:soul_binder',
  'enderio:powered_spawner',
  'enderio:stirling_generator',
  'enderio:vacuum_chest',
  'enderio:xp_vacuum',
  'enderio:travel_anchor',
  'enderio:basic_capacitor_bank',
  'enderio:advanced_capacitor_bank',
  'enderio:vibrant_capacitor_bank',
  'enderio:energy_conduit',
  'enderio:item_conduit',
  'enderio:fluid_conduit',
  'enderio:pressurized_fluid_conduit',
  'enderio:ender_fluid_conduit',
  'enderio:redstone_conduit',
  'enderio:refined_storage_conduit',
])

// 4. INDUSTRIAL FOREGOING (T3 Tier)
global.synotaRestrictItemsSoftLoot('synota/t3_industrial_foregoing', T3_STAGE, T3_DESC, [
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
  'industrialforegoing:mob_imprisonment_tool',
])

// 5. LASERIO, HOSTILE NEURAL NETWORKS, PRODUCTIVE BEES & PIPEZ T3
global.synotaRestrictItemsSoftLoot('synota/t3_logistics_and_resources', T3_STAGE, T3_DESC, [
  'laserio:laser_node',
  'laserio:laser_connector',
  'laserio:laser_connector_advanced',
  'hostilenetworks:sim_chamber',
  'hostilenetworks:loot_fabricator',
  'hostilenetworks:deep_learner',
  'productivebees:advanced_oak_beehive',
  'productivebees:centrifuge',
  'productivebees:powered_centrifuge',
  'productivebees:heated_centrifuge',
  'productivebees:incubator',
  'productivebees:breeding_chamber',
  'pipez:advanced_upgrade',
  'pipez:ultimate_upgrade',
  'mynethersdelight:nether_stove',
])

// 6. TIER 3 MAGIC STATIONS & GEAR (Occultism, Malum, Forbidden & Arcanus, Botania Alfheim)
global.synotaRestrictItemsSoftLoot('synota/t3_magic_stations', T3_STAGE, T3_DESC, [
  'occultism:storage_controller',
  'occultism:storage_remote',
  'occultism:dimensional_mineshaft',
  'occultism:iesnium_pickaxe',
  'occultism:otherworld_goggles',
  'occultism:sacrificial_bowl',
  'occultism:golden_sacrificial_bowl',
  'occultism:chalk_white',
  'occultism:chalk_gold',
  'occultism:chalk_purple',
  'occultism:chalk_red',
  'occultism:soul_gem',
  'malum:spirit_altar',
  'malum:spirit_crucible',
  'malum:runic_workbench',
  'malum:crude_scythe',
  'malum:soul_stained_steel_scythe',
  'forbidden_arcanus:hephaestus_forge',
  'forbidden_arcanus:darkstone_pedestal',
  'forbidden_arcanus:orb_of_temporary_flight',
  'forbidden_arcanus:clibano_core',
  'forbidden_arcanus:reinforced_deorum_sword',
  'forbidden_arcanus:reinforced_deorum_pickaxe',
  'forbidden_arcanus:reinforced_deorum_axe',
  'forbidden_arcanus:reinforced_deorum_shovel',
  'forbidden_arcanus:reinforced_deorum_hoe',
  'forbidden_arcanus:draco_arcanus_sword',
  'forbidden_arcanus:draco_arcanus_pickaxe',
  'forbidden_arcanus:draco_arcanus_axe',
  'forbidden_arcanus:draco_arcanus_shovel',
  'forbidden_arcanus:draco_arcanus_hoe',
  'forbidden_arcanus:draco_arcanus_staff',
  'forbidden_arcanus:draco_arcanus_scepter',
  'botania:alfheim_portal',
  'botania:elementium_pickaxe',
  'botania:elementium_axe',
  'botania:elementium_shovel',
  'botania:elementium_sword',
  'botania:elementium_shears',
])

global.synotaRestrictArmorSoftLoot('synota/t3_magic_armor', T3_STAGE, T3_DESC, [
  'botania:elementium_helmet',
  'botania:elementium_chestplate',
  'botania:elementium_leggings',
  'botania:elementium_boots',
  'forbidden_arcanus:draco_arcanus_helmet',
  'forbidden_arcanus:draco_arcanus_chestplate',
  'forbidden_arcanus:draco_arcanus_leggings',
  'forbidden_arcanus:draco_arcanus_boots',
  'forbidden_arcanus:mortem_helmet',
  'forbidden_arcanus:mortem_chestplate',
  'forbidden_arcanus:mortem_leggings',
  'forbidden_arcanus:mortem_boots',
])

// 7. ENIGMATIC LEGACY (Curated Tier 3 Opt-In Accessories)
global.synotaRestrictItemsSoftLoot('synota/t3_enigmatic_legacy', T3_STAGE, T3_DESC, [
  'enigmaticlegacy:cursed_ring',
  'enigmaticlegacy:cursed_scroll',
  'enigmaticlegacy:ender_ring',
  'enigmaticlegacy:magnet_ring',
  'enigmaticlegacy:super_magnet_ring',
  'enigmaticlegacy:mining_charm',
  'enigmaticlegacy:monster_charm',
  'enigmaticlegacy:berserk_charm',
  'enigmaticlegacy:xp_scroll',
  'enigmaticlegacy:golem_heart',
  'enigmaticlegacy:blazing_core',
  'enigmaticlegacy:ocean_stone',
  'enigmaticlegacy:twisted_mirror',
  'enigmaticlegacy:forbidden_axe',
])

// 8. WEAPONS OF MIRACLES TIER 3+ (Netherite & Legendary Arsenal)
global.synotaRestrictItemsSoftLoot('synota/t3_wom_weapons', T3_STAGE, T3_DESC, [
  'wom:netherite_greataxe',
  'wom:netherite_staff',
  'wom:agony',
  'wom:antitheus',
  'wom:blackstar',
  'wom:ender_blaster',
  'wom:eternal_fire_arcane',
  'wom:evil_tachi',
  'wom:gesetz',
  'wom:herrscher',
  'wom:hollow_longsword',
  'wom:jabberwocky',
  'wom:moonless',
  'wom:napoleon',
  'wom:nova',
  'wom:orbit',
  'wom:ruine',
  'wom:satsujin',
  'wom:solar',
  'wom:tormented_mind',
])

global.synotaRestrictArmorSoftLoot('synota/t3_wom_armor', T3_STAGE, T3_DESC, [
  'wom:netherite_belt',
  'wom:netherite_chains',
  'wom:netherite_manicle',
  'wom:netherite_mask',
  'wom:cursed_mask',
  'wom:unholy_cursed_mask',
])

// 9. CATACLYSM TIER 3 NETHER BOSS GEAR (Monstrosity & Ignis)
global.synotaRestrictItemsSoftLoot('synota/t3_cataclysm_weapons', T3_STAGE, T3_DESC, [
  'cataclysm:the_incinerator',
  'cataclysm:bulwark_of_the_flame',
  'cataclysm:infernal_forge',
])

global.synotaRestrictArmorSoftLoot('synota/t3_cataclysm_armor', T3_STAGE, T3_DESC, [
  'cataclysm:ignitium_helmet',
  'cataclysm:ignitium_chestplate',
  'cataclysm:ignitium_elytra_chestplate',
  'cataclysm:ignitium_leggings',
  'cataclysm:ignitium_boots',
])

// 10. WAVE 2 — TERRAMITY TIER 3 ORES, FIREARMS, WARP WHISTLE & ALLOY GEAR
global.synotaRestrictOre('synota/ore_terramity_deepslate_iridescent', T3_STAGE, 'terramity:deepslate_iridescent_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_terramity_deepslate_iridium', T3_STAGE, 'terramity:deepslate_iridium_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_terramity_nether_ruby', T3_STAGE, 'terramity:nether_ruby_ore', 'minecraft:netherrack')
global.synotaRestrictOre('synota/ore_terramity_igneo_ruby', T3_STAGE, 'terramity:igneo_ruby_ore', 'minecraft:netherrack')
global.synotaRestrictOre('synota/ore_terramity_nether_iridium', T3_STAGE, 'terramity:nether_iridium_ore', 'minecraft:netherrack')
global.synotaRestrictOre('synota/ore_terramity_daemonium', T3_STAGE, 'terramity:daemonium_ore', 'minecraft:netherrack')

var t3TerramityItems = global.synotaCollectModItemIds('terramity', function (path) {
  return global.synotaClassifyTerramityTier(path) == 't3' && !global.synotaIsArmorPath(path)
})
global.synotaRestrictItemsSoftLoot('synota/t3_terramity_gear', T3_STAGE, T3_DESC, t3TerramityItems)

var t3TerramityArmor = global.synotaCollectModItemIds('terramity', function (path) {
  return global.synotaClassifyTerramityTier(path) == 't3' && global.synotaIsArmorPath(path)
})
global.synotaRestrictArmorSoftLoot('synota/t3_terramity_armor', T3_STAGE, T3_DESC, t3TerramityArmor)

// 11. WAVE 2 — SKARRIER MOBS TIER 3 ORES, DEEP ALLOY, DECAYERITE, INVULNERITE & TOTEMS
global.synotaRestrictOre('synota/ore_skarrier_invulnerite', T3_STAGE, 'skarrier_mobs:wrong_deepslate_ore_invulnerite', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_skarrier_tangled_invulnerite', T3_STAGE, 'skarrier_mobs:tangled_wrong_deepslate_ore_invulnerite', 'minecraft:deepslate')

global.synotaRestrictItemsSoftLoot('synota/t3_skarrier_gear', T3_STAGE, T3_DESC, [
  'skarrier_mobs:deep_alloy_sword',
  'skarrier_mobs:deep_alloy_pickaxe',
  'skarrier_mobs:deep_alloy_axe',
  'skarrier_mobs:deep_alloy_shovel',
  'skarrier_mobs:deep_alloy_hoe',
  'skarrier_mobs:decayerite_sword',
  'skarrier_mobs:decayerite_pickaxe',
  'skarrier_mobs:decayerite_axe',
  'skarrier_mobs:decayerite_shovel',
  'skarrier_mobs:decayerite_hoe',
  'skarrier_mobs:invulnerite_sword',
  'skarrier_mobs:invulnerite_pickaxe',
  'skarrier_mobs:invulnerite_axe',
  'skarrier_mobs:invulnerite_shovel',
  'skarrier_mobs:invulnerite_hoe',
  'skarrier_mobs:totem_of_extinction',
  'skarrier_mobs:totem_of_freezing',
  'skarrier_mobs:totem_of_repulsion',
  'skarrier_mobs:totem_of_seething',
])

global.synotaRestrictArmorSoftLoot('synota/t3_skarrier_armor', T3_STAGE, T3_DESC, [
  'skarrier_mobs:deep_alloy_armor_helmet',
  'skarrier_mobs:deep_alloy_armor_chestplate',
  'skarrier_mobs:deep_alloy_armor_leggings',
  'skarrier_mobs:deep_alloy_armor_boots',
  'skarrier_mobs:invulnerite_armor_helmet',
  'skarrier_mobs:invulnerite_armor_chestplate',
  'skarrier_mobs:invulnerite_armor_leggings',
  'skarrier_mobs:invulnerite_armor_boots',
])

// 12. WAVE 4 — MEKANISM TOOLS TIER 3 (Netherite Paxel)
var t3MekToolsItems = global.synotaCollectModItemIds('mekanismtools', function (path) {
  return path == 'netherite_paxel'
})
global.synotaRestrictItemsSoftLoot('synota/t3_mekanism_tools', T3_STAGE, T3_DESC, t3MekToolsItems)

// 13. WAVE 5 — BLOOD MAGIC TIER 3 CORE & LIVING ARMOR
global.synotaRestrictItemsSoftLoot('synota/t3_bloodmagic_stations', T3_STAGE, T3_DESC, [
  'bloodmagic:altar',
  'bloodmagic:sacrificialdagger',
  'bloodmagic:daggerofsacrifice',
  'bloodmagic:soulforge',
  'bloodmagic:alchemytable',
  'bloodmagic:alchemicalreactionchamber',
  'bloodmagic:incensealtar',
  'bloodmagic:masterritualstone',
  'bloodmagic:ritualstone',
  'bloodmagic:ritualdiviner',
  'bloodmagic:ritualdivinerdusk',
  'bloodmagic:weakbloodorb',
  'bloodmagic:apprenticebloodorb',
  'bloodmagic:magicianbloodorb',
  'bloodmagic:masterbloodorb',
  'bloodmagic:soulsword',
  'bloodmagic:soulaxe',
  'bloodmagic:soulpickaxe',
  'bloodmagic:sentient_bow',
  'bloodmagic:teleposer',
  'bloodmagic:divinationsigil',
  'bloodmagic:sigilofholding',
])

global.synotaRestrictArmorSoftLoot('synota/t3_bloodmagic_armor', T3_STAGE, T3_DESC, [
  'bloodmagic:livinghelmet',
  'bloodmagic:livingplate',
  'bloodmagic:livingleggings',
  'bloodmagic:livingboots',
])

// 14. WAVE 5 — DEEPER AND DARKER TIER 3 (THE OTHERSIDE DIMENSION, ORES & RESONARIUM)
global.synotaSafe('synota/dim_otherside', function () {
  AStages.addRestrictionForDimension('synota/dim_otherside', T3_STAGE, 'deeperdarker:otherside')
    .enterMessage(function () {
      return Text.darkAqua('✖ The Otherside Portal is sealed! Defeat the Aether Sun Spirit (Tier 3: Scorched Depths) to enter.')
    })
})

var t3OthersideMinerals = ['coal', 'copper', 'iron', 'gold', 'diamond', 'emerald', 'lapis', 'redstone']
for (var oi = 0; oi < t3OthersideMinerals.length; oi++) {
  var oreMat = t3OthersideMinerals[oi]
  global.synotaRestrictOre('synota/ore_dd_sculk_' + oreMat, T3_STAGE, 'deeperdarker:sculk_stone_' + oreMat + '_ore', 'deeperdarker:sculk_stone')
  global.synotaRestrictOre('synota/ore_dd_gloom_' + oreMat, T3_STAGE, 'deeperdarker:gloomslate_' + oreMat + '_ore', 'deeperdarker:gloomslate')
}

global.synotaRestrictItemsSoftLoot('synota/t3_deeperdarker_gear', T3_STAGE, T3_DESC, [
  'deeperdarker:resonarium_sword',
  'deeperdarker:resonarium_pickaxe',
  'deeperdarker:resonarium_axe',
  'deeperdarker:resonarium_shovel',
  'deeperdarker:resonarium_hoe',
  'deeperdarker:sonorous_staff',
  'deeperdarker:sculk_transmitter',
])

global.synotaRestrictArmorSoftLoot('synota/t3_deeperdarker_armor', T3_STAGE, T3_DESC, [
  'deeperdarker:resonarium_helmet',
  'deeperdarker:resonarium_chestplate',
  'deeperdarker:resonarium_leggings',
  'deeperdarker:resonarium_boots',
])

// (Tier 4 & Tier 5 locks live in modular 02d_gating_tier4_5.js!)
