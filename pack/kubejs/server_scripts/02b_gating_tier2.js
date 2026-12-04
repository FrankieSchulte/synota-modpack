// priority: 790
// Tier 2: Sky & Steel (tier_2_sky_and_steel) AStages Anti-Skip Gating
// NeoForge 1.21.1 / KubeJS 2101.7 / AStages 2.5.3 (strict ES5 var-only discipline)
// Covers: The Aether + Deep Aether + Aether's Delight + Aether Treasure Reforging,
//         Oritech early/mid tech, Just Dire Things T2, Modern Industrialization Steam,
//         Nature's Aura T2, Silent Gear Bort, Hexerei Brooms, Ars Elemental,
//         Mob Grinding Utils, Pipez T2, Mekanism Tools Steel, and Weapons of Miracles T2.

var T2_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T2
var T2_DESC = 'Tier 2: Sky & Steel (Defeat a Frontier Guardian Boss)'

// 1. SEALED AETHER DIMENSION GATE
// Message includes "Portal is sealed" so synota_core promotes it to the Danger Portal Banner.
global.synota.synotaSafe('synota/dim_aether', function () {
  AStages.addRestrictionForDimension('synota/dim_aether', T2_STAGE, 'aether:the_aether')
    .enterMessage(function () {
      return Text.aqua('✖ The Aether Portal is sealed! Defeat a Tier 1 Frontier Guardian (Tier 2: Sky & Steel) to enter.')
    })
})

// 2. TIER 2 DISGUISED ORES (Aether, Deep Aether, Aether's Delight, Silent Gear, Modern Industrialization)
global.synota.synotaRestrictOre('synota/ore_aether_ambrosium', T2_STAGE, 'aether:ambrosium_ore', 'aether:holystone')
global.synota.synotaRestrictOre('synota/ore_aether_zanite', T2_STAGE, 'aether:zanite_ore', 'aether:holystone')
global.synota.synotaRestrictOre('synota/ore_aether_gravitite', T2_STAGE, 'aether:gravitite_ore', 'aether:holystone')
global.synota.synotaRestrictOre('synota/ore_deep_aether_skyjade', T2_STAGE, 'deep_aether:skyjade_ore', 'aether:holystone')
global.synota.synotaRestrictOre('synota/ore_aethersdelight_arkenium', T2_STAGE, 'aethersdelight:arkenium_ore', 'aether:holystone')
global.synota.synotaRestrictOre('synota/ore_silentgear_bort', T2_STAGE, 'silentgear:bort_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_silentgear_deepslate_bort', T2_STAGE, 'silentgear:deepslate_bort_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_mi_bauxite', T2_STAGE, 'modern_industrialization:bauxite_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_mi_deepslate_bauxite', T2_STAGE, 'modern_industrialization:deepslate_bauxite_ore', 'minecraft:cobbled_deepslate')
global.synota.synotaRestrictOre('synota/ore_mi_antimony', T2_STAGE, 'modern_industrialization:antimony_ore', 'minecraft:stone')
global.synota.synotaRestrictOre('synota/ore_mi_deepslate_antimony', T2_STAGE, 'modern_industrialization:deepslate_antimony_ore', 'minecraft:cobbled_deepslate')

// 3. AETHER STATIONS, TOOLS, WEAPONS & ACCESSORIES (Soft-Loot)
global.synota.synotaRestrictItemsSoftLoot('synota/t2_aether_gear', T2_STAGE, T2_DESC, [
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
  'aether:diamond_gloves',
  'aethersdelight:holystone_stove',
  'aethersdelight:arkenium_blast_furnace',
  'aethersdelight:holystone_knife',
  'aethersdelight:zanite_knife',
  'aethersdelight:gravitite_knife',
  'aethersdelight:arkenium_knife',
  'aether_treasure_reforging:valkyrie_upgrade_smithing_template',
  'aether_treasure_reforging:neptune_upgrade_smithing_template',
  'aether_treasure_reforging:phoenix_upgrade_smithing_template',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t2_aether_armor', T2_STAGE, T2_DESC, [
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

// 4. DEEP AETHER (TIER 2)
global.synota.synotaRestrictItemsSoftLoot('synota/t2_deep_aether_gear', T2_STAGE, T2_DESC, [
  'deep_aether:combiner',
  'deep_aether:aerwhale_saddle',
  'deep_aether:slider_eye',
  'deep_aether:sun_core',
  'deep_aether:storm_sword',
  'deep_aether:storm_bow',
  'deep_aether:skyjade_sword',
  'deep_aether:skyjade_pickaxe',
  'deep_aether:skyjade_axe',
  'deep_aether:skyjade_shovel',
  'deep_aether:skyjade_hoe',
  'deep_aether:skyjade_gloves',
  'deep_aether:skyjade_ring',
  'deep_aether:stratus_sword',
  'deep_aether:stratus_pickaxe',
  'deep_aether:stratus_axe',
  'deep_aether:stratus_shovel',
  'deep_aether:stratus_hoe',
  'deep_aether:wind_shield',
  'deep_aether:stratus_gloves',
  'deep_aether:stratus_ring',
  'deep_aether:gravitite_ring',
  'deep_aether:spooky_ring',
  'deep_aether:aercloud_necklace',
  'deep_aether:stormforged_smithing_template',
  'deep_aether:stratus_smithing_template',
  'deep_aether:stormforged_gloves',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t2_deep_aether_armor', T2_STAGE, T2_DESC, [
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

// 5. ORITECH (Tier 2 Early/Mid Industrial Multiblocks)
global.synota.synotaRestrictItemsSoftLoot('synota/t2_oritech_machines', T2_STAGE, T2_DESC, [
  'oritech:basic_generator_block',
  'oritech:bio_generator_block',
  'oritech:lava_generator_block',
  'oritech:fuel_generator_block',
  'oritech:pulverizer_block',
  'oritech:foundry_block',
  'oritech:assembler_block',
  'oritech:centrifuge_block',
  'oritech:basic_battery',
  'oritech:steam_engine_block',
  'oritech:big_solar_panel_block',
  'oritech:charger_block',
  'oritech:hand_drill',
  'silentgear:material_grader',
  'silentgear:salvager',
  'sophisticatedbackpacks:diamond_backpack',
  'sophisticatedbackpacks:magnet_upgrade',
])

// 6. JUST DIRE THINGS (Tier 2 Blazegold Gear, Goo & Automation)
global.synota.synotaRestrictItemsSoftLoot('synota/t2_justdirethings', T2_STAGE, T2_DESC, [
  'justdirethings:gooblock_tier2',
  'justdirethings:goosoil_tier2',
  'justdirethings:blockbreakert1',
  'justdirethings:blockplacert1',
  'justdirethings:blockswappert1',
  'justdirethings:clickert1',
  'justdirethings:droppert1',
  'justdirethings:sensort1',
  'justdirethings:fluidcollectort1',
  'justdirethings:fluidplacert1',
  'justdirethings:itemcollector',
  'justdirethings:generatort1',
  'justdirethings:generatorfluidt1',
  'justdirethings:pocket_generator',
  'justdirethings:blazegold_sword',
  'justdirethings:blazegold_pickaxe',
  'justdirethings:blazegold_axe',
  'justdirethings:blazegold_shovel',
  'justdirethings:blazegold_hoe',
  'justdirethings:bow_blazegold',
  'justdirethings:blazejet_wand',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t2_justdirethings_armor', T2_STAGE, T2_DESC, [
  'justdirethings:blazegold_helmet',
  'justdirethings:blazegold_chestplate',
  'justdirethings:blazegold_leggings',
  'justdirethings:blazegold_boots',
])

// 7. MODERN INDUSTRIALIZATION (Tier 2 Steam Age)
global.synota.synotaRestrictItemsSoftLoot('synota/t2_modern_industrialization_steam', T2_STAGE, T2_DESC, [
  'modern_industrialization:forge_hammer',
  'modern_industrialization:bronze_boiler',
  'modern_industrialization:bronze_furnace',
  'modern_industrialization:bronze_cutting_machine',
  'modern_industrialization:bronze_water_pump',
  'modern_industrialization:large_steam_boiler',
  'modern_industrialization:bronze_compressor',
  'modern_industrialization:bronze_macerator',
  'modern_industrialization:bronze_mixer',
  'modern_industrialization:bronze_machine_casing',
  'modern_industrialization:coke_oven',
  'modern_industrialization:steel_boiler',
  'modern_industrialization:steel_compressor',
  'modern_industrialization:steel_macerator',
  'modern_industrialization:steel_mixer',
  'modern_industrialization:steam_blast_furnace',
  'modern_industrialization:steam_quarry',
])

// 8. NATURE'S AURA (Tier 2 Verdant Magic Core & Gear)
global.synota.synotaRestrictItemsSoftLoot('synota/t2_naturesaura_core', T2_STAGE, T2_DESC, [
  'naturesaura:nature_altar',
  'naturesaura:offering_table',
  'naturesaura:eye',
  'naturesaura:eye_improved',
  'naturesaura:ender_crate',
  'naturesaura:ender_access',
  'naturesaura:rf_converter',
  'naturesaura:placer',
  'naturesaura:infused_iron_sword',
  'naturesaura:infused_iron_pickaxe',
  'naturesaura:infused_iron_axe',
  'naturesaura:infused_iron_shovel',
  'naturesaura:infused_iron_hoe',
  'naturesaura:sky_sword',
  'naturesaura:sky_pickaxe',
  'naturesaura:sky_axe',
  'naturesaura:sky_shovel',
  'naturesaura:sky_hoe',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t2_naturesaura_armor', T2_STAGE, T2_DESC, [
  'naturesaura:infused_iron_helmet',
  'naturesaura:infused_iron_chest',
  'naturesaura:infused_iron_pants',
  'naturesaura:infused_iron_shoes',
  'naturesaura:sky_helmet',
  'naturesaura:sky_chest',
  'naturesaura:sky_pants',
  'naturesaura:sky_shoes',
])

// 9. MOB GRINDING UTILS & PIPEZ (Tier 2 Automation)
global.synota.synotaRestrictItemsSoftLoot('synota/t2_mgu_and_pipez', T2_STAGE, T2_DESC, [
  'mob_grinding_utils:saw',
  'mob_grinding_utils:fan',
  'mob_grinding_utils:absorption_hopper',
  'mob_grinding_utils:dreadful_dirt',
  'mob_grinding_utils:delightful_dirt',
  'mob_grinding_utils:entity_spawner',
  'pipez:basic_upgrade',
  'pipez:improved_upgrade',
])

// 10. WEAPONS OF MIRACLES TIER 2 (Diamond & Emerald Gear)
global.synota.synotaRestrictItemsSoftLoot('synota/t2_wom_weapons', T2_STAGE, T2_DESC, [
  'wom:diamond_greataxe',
  'wom:diamond_staff',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t2_wom_armor', T2_STAGE, T2_DESC, [
  'wom:diamond_armbracelet',
  'wom:diamond_crown',
  'wom:diamond_legbottomseal',
  'wom:diamond_legtopseal',
  'wom:emerald_anklebracelet',
  'wom:emerald_chakra',
  'wom:emerald_earrings',
  'wom:emerald_tasset',
])

// 11. MEKANISM TOOLS TIER 2 (Diamond Paxel & Steel Tools/Armor)
var t2MekToolsItems = global.synota.synotaCollectModItemIds('mekanismtools', function (path) {
  if (path == 'diamond_paxel') return true
  return path.indexOf('steel_') === 0 && !global.synota.synotaIsArmorPath(path)
})
global.synota.synotaRestrictItemsSoftLoot('synota/t2_mekanism_tools', T2_STAGE, T2_DESC, t2MekToolsItems)

var t2MekToolsArmor = global.synota.synotaCollectModItemIds('mekanismtools', function (path) {
  return path.indexOf('steel_') === 0 && global.synota.synotaIsArmorPath(path)
})
global.synota.synotaRestrictArmorSoftLoot('synota/t2_mekanism_tools_armor', T2_STAGE, T2_DESC, t2MekToolsArmor)

// 12. HEXEREI BROOMS & ARS ELEMENTAL (TIER 2)
global.synota.synotaRestrictItemsSoftLoot('synota/t2_hexerei_brooms', T2_STAGE, T2_DESC, [
  'hexerei:mahogany_broom',
  'hexerei:willow_broom',
  'hexerei:witch_hazel_broom',
])

global.synota.synotaRestrictItemsSoftLoot('synota/t2_ars_elemental_gear', T2_STAGE, T2_DESC, [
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
  'ars_elemental:siren_charm',
  'ars_elemental:firenando_charm',
  'ars_elemental:flashjack_charm',
  'ars_elemental:spell_horn',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t2_ars_elemental_armor', T2_STAGE, T2_DESC, [
  // Medium (Robes) sets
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
  // Light (Hood/Tunic/Pants/Shoes) & Heavy (Helmet/Chestplate/Leggings_Heavy/Boots_Heavy) sets
  'ars_elemental:fire_hood',
  'ars_elemental:fire_tunic',
  'ars_elemental:fire_pants',
  'ars_elemental:fire_shoes',
  'ars_elemental:fire_helmet',
  'ars_elemental:fire_chestplate',
  'ars_elemental:fire_leggings_heavy',
  'ars_elemental:fire_boots_heavy',
  'ars_elemental:aqua_hood',
  'ars_elemental:aqua_tunic',
  'ars_elemental:aqua_pants',
  'ars_elemental:aqua_shoes',
  'ars_elemental:aqua_helmet',
  'ars_elemental:aqua_chestplate',
  'ars_elemental:aqua_leggings_heavy',
  'ars_elemental:aqua_boots_heavy',
  'ars_elemental:air_hood',
  'ars_elemental:air_tunic',
  'ars_elemental:air_pants',
  'ars_elemental:air_shoes',
  'ars_elemental:air_helmet',
  'ars_elemental:air_chestplate',
  'ars_elemental:air_leggings_heavy',
  'ars_elemental:air_boots_heavy',
  'ars_elemental:earth_hood',
  'ars_elemental:earth_tunic',
  'ars_elemental:earth_pants',
  'ars_elemental:earth_shoes',
  'ars_elemental:earth_helmet',
  'ars_elemental:earth_chestplate',
  'ars_elemental:earth_leggings_heavy',
  'ars_elemental:earth_boots_heavy',
])

// 13. WAVE 4-6 TIER 2 ADDITIONS (1:1 aligned with synota_core & 07_balance_hardening.js):
//     Simply Swords (Diamond + Steel), Scorched Guns T2 (Anthralite/Iron/Wrecker/Ocean),
//     Powah! (Starter/Basic/Hardened), Reliquary Mid Gear, Ars Additions T2,
//     Apothic Enchanting Mid Shelves & Not Enough Trials Secret Keys.
var t2SimplySwords = global.synota.synotaCollectModItemIds('simplyswords', function (path) {
  if (path.indexOf('/') !== -1) return false
  return path.indexOf('diamond_') === 0 || path.indexOf('steel_') === 0
})
global.synota.synotaRestrictItemsSoftLoot('synota/t2_simplyswords', T2_STAGE, T2_DESC, t2SimplySwords)

var t2PowahItems = global.synota.synotaCollectModItemIds('powah', function (path) {
  if (path == 'energizing_orb' || path == 'dielectric_casing' || path == 'wrench') return true
  return (
    path.endsWith('_starter') ||
    path.endsWith('_basic') ||
    path.endsWith('_hardened')
  )
})
global.synota.synotaRestrictItemsSoftLoot('synota/t2_powah_early', T2_STAGE, T2_DESC, t2PowahItems)

global.synota.synotaRestrictItemsSoftLoot('synota/t2_scguns_ballistics', T2_STAGE, T2_DESC, [
  'scguns:powered_macerator',
  'scguns:powered_mechanical_press',
  'scguns:polar_generator',
  'scguns:lightning_battery',
  'scguns:cryoniter',
  'scguns:thermolith',
  // Anthralite & mid melee weapons/bayonets
  'scguns:anthralite_sword',
  'scguns:anthralite_axe',
  'scguns:anthralite_pickaxe',
  'scguns:anthralite_knife',
  'scguns:anthralite_hammer',
  'scguns:anthralite_paxel',
  'scguns:anthralite_bayonet',
  'scguns:diamond_bayonet',
  'scguns:war_axe',
  'scguns:cog_mace',
  // Iron Blueprint firearms (excluding rocket_rifle, pulsar -> T4; ultra_knight_hawk -> T3)
  'scguns:auvtomag',
  'scguns:brawler',
  'scguns:combat_shotgun',
  'scguns:crusader',
  'scguns:defender_pistol',
  'scguns:greaser_smg',
  'scguns:gyrojet_pistol',
  'scguns:iron_javelin',
  'scguns:iron_spear',
  'scguns:m3_carabine',
  'scguns:m3_marksman',
  'scguns:mk43_rifle',
  'scguns:trenchur',
  'scguns:triquetra',
  'scguns:venturi',
  // Wrecker Blueprint firearms (excluding whizzbanger -> T4)
  'scguns:basker',
  'scguns:homemaker',
  'scguns:kalaskah',
  'scguns:killer_23',
  'scguns:mak_mkii',
  'scguns:mokova',
  'scguns:railworker',
  'scguns:stigg',
  'scguns:stiletto',
  'scguns:tl_runner',
  'scguns:turnpike',
  // Ocean Blueprint & Mid Energy Rifles
  'scguns:bomb_lance',
  'scguns:floundergat',
  'scguns:hullbreaker',
  'scguns:hyperbaria',
  'scguns:marlin',
  'scguns:sequoia',
  'scguns:spirulida',
  'scguns:laser_musket',
  'scguns:plasmabuss',
])

global.synota.synotaRestrictArmorSoftLoot('synota/t2_scguns_armor', T2_STAGE, T2_DESC, [
  'scguns:anthralite_helmet',
  'scguns:anthralite_chestplate',
  'scguns:anthralite_leggings',
  'scguns:anthralite_boots',
  'scguns:anthralite_respirator',
  'scguns:treated_brass_helmet',
  'scguns:treated_brass_chestplate',
  'scguns:treated_brass_leggings',
  'scguns:treated_brass_boots',
  'scguns:cog_knight_helmet',
  'scguns:cog_knight_chestplate',
  'scguns:cog_knight_leggings',
  'scguns:cog_knight_boots',
  'scguns:adrien_helm',
  'scguns:adrien_chestplate',
  'scguns:adrien_leggings',
  'scguns:adrien_boots',
])

global.synota.synotaRestrictItemsSoftLoot('synota/t2_reliquary_mid', T2_STAGE, T2_DESC, [
  'reliquary:handgun',
  'reliquary:magicbane',
  'reliquary:ice_magus_rod',
  'reliquary:glacial_staff',
  'reliquary:pyromancer_staff',
  'reliquary:serpent_staff',
  'reliquary:shears_of_winter',
  'reliquary:salamander_eye',
  'reliquary:twilight_cloak',
  'reliquary:kraken_shell',
  'reliquary:rod_of_lyssa',
  'reliquary:fertile_lily_pad',
])

global.synota.synotaRestrictItemsSoftLoot('synota/t2_ars_additions_apothic_net', T2_STAGE, T2_DESC, [
  // Ars Additions Tier 2 (aligned with synota_core)
  'ars_additions:warp_index',
  'ars_additions:warp_nexus',
  'ars_additions:enchanting_wixie_cauldron',
  'ars_additions:advanced_dominion_wand',
  'ars_additions:fall_prevention_charm',
  'ars_additions:fire_resistance_charm',
  'ars_additions:ritual_locate_structure',
  'ars_additions:lost_codex_entry',
  'ars_additions:wayfinder',
  'ars_additions:unstable_reliquary',
  'ars_additions:nexus_warp_scroll',
  'ars_additions:exploration_warp_scroll',
  'ars_additions:imbued_spell_parchment',
  // Apothic Enchanting Tier 2 Mid Shelves & Tomes (aligned with synota_core)
  'apothic_enchanting:crystal_seashelf',
  'apothic_enchanting:heart_seashelf',
  'apothic_enchanting:beeshelf',
  'apothic_enchanting:filtering_shelf',
  'apothic_enchanting:geode_shelf',
  'apothic_enchanting:dormant_deepshelf',
  'apothic_enchanting:library',
  'apothic_enchanting:improved_scrap_tome',
  'apothic_enchanting:flimsy_ender_lead',
  // Functional Storage Tier 2 Upgrades
  'functionalstorage:gold_upgrade',
  'functionalstorage:diamond_upgrade',
  'functionalstorage:redstone_upgrade',
])
