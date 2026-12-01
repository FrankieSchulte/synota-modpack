// priority: 750
// Wave 9 Mod Integration & Balance:
//   - Born in Chaos (born_in_chaos_v1): Biome-tier mob safety filter, T1-T5 gear gating, ore gating, boss rewards & anti-cheese
//   - Caverns & Chasms (caverns_and_chasms): T1-T3 gear/ore gating, Mining XP tags, Tier 0 surface mob protection
//   - Eternal Starlight (eternal_starlight): Tier 3 dimension seal, T2-T4 gear gating, Mining XP & Hearty Meals tags, boss rewards & banners
//   - Bosses' Rise (block_factorys_bosses): T2-T4 boss loot/skillbooks/banners, T2-T4 boss gear gating & anti-cheese
//   - Carry On (carryon): Tag-level boss & exploit block blacklist reinforcement
//
// NOTE: Strictly uses ES5 `var` and `function (...) {}` (KubeJS 2001.6.5 / Rhino rule — never `const` or `let`).

var W9_T1_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T1
var W9_T1_DESC = 'Tier 1: The Frontier & Forges'

var W9_T2_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T2
var W9_T2_DESC = 'Tier 2: Sky & Steel (Defeat a Frontier Guardian Boss)'

var W9_T3_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T3
var W9_T3_DESC = 'Tier 3: Scorched Depths (Defeat the Aether Sun Spirit)'

var W9_T4_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T4
var W9_T4_DESC = 'Tier 4: Void & Mastery (Conquer a Tier 3 Nether Lord + T3 Branch Proof)'

var W9_T5_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T5
var W9_T5_DESC = 'Tier 5: Magitech Convergence (Conquer 2+ Tier 4 Guardians + T4 Branch Proof)'

// =========================================================================
// 1. ETERNAL STARLIGHT — SEALED TIER 3 DIMENSION GATE & ORES
// =========================================================================
// Message includes "Portal is sealed" so synota_core promotes it to the Danger Portal Banner!
global.synotaSafe('synota/dim_eternal_starlight', function () {
  AStages.addRestrictionForDimension('synota/dim_eternal_starlight', W9_T3_STAGE, 'eternal_starlight:starlight')
    .enterMessage(function () {
      return Text.darkAqua('✖ The Eternal Starlight Portal is sealed! Defeat the Aether Sun Spirit (Tier 3: Scorched Depths) to enter.')
    })
})

// Disguised Tier 3 Eternal Starlight Ores (defense-in-depth)
var W9_ES_ORES_GRIMSTONE = [
  'eternal_starlight:grimstone_starcore_ore',
  'eternal_starlight:grimstone_starlit_diamond_ore',
  'eternal_starlight:grimstone_deepsilver_ore',
  'eternal_starlight:grimstone_malarite_ore',
  'eternal_starlight:grimstone_saltpeter_ore',
  'eternal_starlight:thermal_springstone',
]
var W9_ES_ORES_VOIDSTONE = [
  'eternal_starlight:voidstone_starcore_ore',
  'eternal_starlight:voidstone_starlit_diamond_ore',
  'eternal_starlight:voidstone_deepsilver_ore',
  'eternal_starlight:voidstone_malarite_ore',
  'eternal_starlight:voidstone_saltpeter_ore',
]
var W9_ES_ORES_ICE = [
  'eternal_starlight:eternal_ice_starcore_ore',
  'eternal_starlight:eternal_ice_starlit_diamond_ore',
  'eternal_starlight:eternal_ice_deepsilver_ore',
  'eternal_starlight:eternal_ice_saltpeter_ore',
  'eternal_starlight:haze_ice_starcore_ore',
  'eternal_starlight:haze_ice_starlit_diamond_ore',
  'eternal_starlight:haze_ice_deepsilver_ore',
  'eternal_starlight:haze_ice_saltpeter_ore',
]
var W9_ES_ORES_MUD = [
  'eternal_starlight:nightfall_mud_deepsilver_ore',
  'eternal_starlight:nightfall_mud_malarite_ore',
  'eternal_starlight:packed_nightfall_mud_deepsilver_ore',
  'eternal_starlight:packed_nightfall_mud_malarite_ore',
]

var W9_ALL_ES_ORES = []
var esi = 0
for (esi = 0; esi < W9_ES_ORES_GRIMSTONE.length; esi++) {
  var esg = W9_ES_ORES_GRIMSTONE[esi]
  W9_ALL_ES_ORES.push(esg)
  global.synotaRestrictOre('synota/ore_es_' + esg.split(':')[1], W9_T3_STAGE, esg, 'eternal_starlight:grimstone')
}
for (esi = 0; esi < W9_ES_ORES_VOIDSTONE.length; esi++) {
  var esv = W9_ES_ORES_VOIDSTONE[esi]
  W9_ALL_ES_ORES.push(esv)
  global.synotaRestrictOre('synota/ore_es_' + esv.split(':')[1], W9_T3_STAGE, esv, 'eternal_starlight:voidstone')
}
for (esi = 0; esi < W9_ES_ORES_ICE.length; esi++) {
  var esic = W9_ES_ORES_ICE[esi]
  W9_ALL_ES_ORES.push(esic)
  global.synotaRestrictOre('synota/ore_es_' + esic.split(':')[1], W9_T3_STAGE, esic, 'minecraft:packed_ice')
}
for (esi = 0; esi < W9_ES_ORES_MUD.length; esi++) {
  var esm = W9_ES_ORES_MUD[esi]
  W9_ALL_ES_ORES.push(esm)
  global.synotaRestrictOre('synota/ore_es_' + esm.split(':')[1], W9_T3_STAGE, esm, 'eternal_starlight:nightfall_mud')
}

// =========================================================================
// 2. CAVERNS & CHASMS + BORN IN CHAOS DISGUISED ORES
// =========================================================================
var W9_CC_T1_ORES = [
  'caverns_and_chasms:silver_ore',
  'caverns_and_chasms:deepslate_silver_ore',
  'caverns_and_chasms:soul_silver_ore',
  'caverns_and_chasms:tin_ore',
  'caverns_and_chasms:deepslate_tin_ore',
  'caverns_and_chasms:cylindrite_tin_ore',
  'caverns_and_chasms:cassiterite_tin_ore',
]

var W9_CC_T2_ORES = [
  'caverns_and_chasms:spinel_ore',
  'caverns_and_chasms:deepslate_spinel_ore',
  'caverns_and_chasms:turquoise_ore',
  'caverns_and_chasms:deepslate_turquoise_ore',
]

var W9_BIC_T2_ORES = [
  'born_in_chaos_v1:infected_diamond_ore',
  'born_in_chaos_v1:infected_deepslate_diamond_ore',
]

global.synotaRestrictOre('synota/ore_cc_silver', W9_T1_STAGE, 'caverns_and_chasms:silver_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_cc_deepslate_silver', W9_T1_STAGE, 'caverns_and_chasms:deepslate_silver_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_cc_soul_silver', W9_T1_STAGE, 'caverns_and_chasms:soul_silver_ore', 'minecraft:soul_soil')
global.synotaRestrictOre('synota/ore_cc_tin', W9_T1_STAGE, 'caverns_and_chasms:tin_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_cc_deepslate_tin', W9_T1_STAGE, 'caverns_and_chasms:deepslate_tin_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_cc_cylindrite_tin', W9_T1_STAGE, 'caverns_and_chasms:cylindrite_tin_ore', 'caverns_and_chasms:cylindrite')
global.synotaRestrictOre('synota/ore_cc_cassiterite_tin', W9_T1_STAGE, 'caverns_and_chasms:cassiterite_tin_ore', 'caverns_and_chasms:cassiterite')

global.synotaRestrictOre('synota/ore_cc_spinel', W9_T2_STAGE, 'caverns_and_chasms:spinel_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_cc_deepslate_spinel', W9_T2_STAGE, 'caverns_and_chasms:deepslate_spinel_ore', 'minecraft:deepslate')
global.synotaRestrictOre('synota/ore_cc_turquoise', W9_T2_STAGE, 'caverns_and_chasms:turquoise_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_cc_deepslate_turquoise', W9_T2_STAGE, 'caverns_and_chasms:deepslate_turquoise_ore', 'minecraft:deepslate')

global.synotaRestrictOre('synota/ore_bic_infected_diamond', W9_T2_STAGE, 'born_in_chaos_v1:infected_diamond_ore', 'minecraft:stone')
global.synotaRestrictOre('synota/ore_bic_infected_deepslate_diamond', W9_T2_STAGE, 'born_in_chaos_v1:infected_deepslate_diamond_ore', 'minecraft:deepslate')

// =========================================================================
// 3. WAVE 9 ARMOR & WEAPON TIER GATING (AStages + #synota:tier_X_locked / JEI)
// =========================================================================

// --- TIER 1 GEAR (Born in Chaos early + Caverns & Chasms Copper/Silver) ---
var W9_T1_ARMOR = [
  'born_in_chaos_v1:spiny_shell_armor_helmet',
  'born_in_chaos_v1:spiny_shell_armor_chestplate',
  'born_in_chaos_v1:spiritual_guide_sombrero_helmet',
  'born_in_chaos_v1:damned_demomans_hat_helmet',
  'born_in_chaos_v1:killer_rabbit_ears_helmet',
  'born_in_chaos_v1:missionary_hat_helmet',
  'caverns_and_chasms:silver_helmet',
  'caverns_and_chasms:silver_chestplate',
  'caverns_and_chasms:silver_leggings',
  'caverns_and_chasms:silver_boots',
  'caverns_and_chasms:cowl',
  'caverns_and_chasms:monocle',
]

var W9_T1_WEAPONS = [
  'born_in_chaos_v1:carrot_sword',
  'born_in_chaos_v1:sweet_sword',
  'born_in_chaos_v1:sweet_axe',
  'born_in_chaos_v1:wood_splitter_axe',
  'born_in_chaos_v1:nut_hammer',
  'born_in_chaos_v1:stop_hammer',
  'born_in_chaos_v1:spider_bite_sword',
  'born_in_chaos_v1:trident_hayfork',
  'born_in_chaos_v1:shell_mace',
  'caverns_and_chasms:silver_sword',
  'caverns_and_chasms:silver_pickaxe',
  'caverns_and_chasms:silver_axe',
  'caverns_and_chasms:silver_shovel',
  'caverns_and_chasms:silver_hoe',
  'caverns_and_chasms:kunai',
]

// Collect all Caverns & Chasms copper oxidation/waxed armor & tools dynamically (exact registry IDs)
var w9CcCopperArmor = global.synotaCollectModItemIds('caverns_and_chasms', function (path) {
  return path.indexOf('copper_') !== -1 && global.synotaIsArmorPath(path)
})
var w9CcCopperTools = global.synotaCollectModItemIds('caverns_and_chasms', function (path) {
  return path.indexOf('copper_') !== -1 && global.synotaIsGearPath(path)
})

var ci = 0
for (ci = 0; ci < w9CcCopperArmor.length; ci++) {
  W9_T1_ARMOR.push(w9CcCopperArmor[ci])
}
for (ci = 0; ci < w9CcCopperTools.length; ci++) {
  W9_T1_WEAPONS.push(w9CcCopperTools[ci])
}

global.synotaRestrictArmorSoftLoot('synota/w9_t1_armor', W9_T1_STAGE, W9_T1_DESC, W9_T1_ARMOR)
global.synotaRestrictItemsSoftLoot('synota/w9_t1_weapons', W9_T1_STAGE, W9_T1_DESC, W9_T1_WEAPONS)

// --- TIER 2 GEAR (Born in Chaos mid + C&C Sanguine/Spinel + ES Gatekeeper/Early + Bosses' Rise T2) ---
var W9_T2_ARMOR = [
  'born_in_chaos_v1:lord_pumpkinheads_hat_helmet',
  'caverns_and_chasms:sanguine_helmet',
  'caverns_and_chasms:sanguine_chestplate',
  'caverns_and_chasms:sanguine_leggings',
  'caverns_and_chasms:sanguine_boots',
  'eternal_starlight:amaramber_mask',
  'eternal_starlight:amaramber_chestplate',
  'eternal_starlight:air_sac_mask',
  'eternal_starlight:air_sac_boots',
]

var W9_T2_WEAPONS = [
  // Born in Chaos mid-tier weapons & staffs
  'born_in_chaos_v1:dark_ritual_dagger',
  'born_in_chaos_v1:intoxicating_dagger',
  'born_in_chaos_v1:frostbitten_blade',
  'born_in_chaos_v1:spiritual_sword',
  'born_in_chaos_v1:soul_cutlass',
  'born_in_chaos_v1:sharpened_dark_metal_sword',
  'born_in_chaos_v1:skullbreaker_hammer',
  'born_in_chaos_v1:bonescaller_staff',
  'born_in_chaos_v1:staff_of_magic_arrows',
  'born_in_chaos_v1:staffof_blindness',
  'born_in_chaos_v1:pumpkinstaffa',
  'born_in_chaos_v1:pumpkinhandgun',
  'born_in_chaos_v1:fel_lamp',
  'born_in_chaos_v1:charmof_endurance',
  'born_in_chaos_v1:charmof_stealth',
  // Caverns & Chasms T2 utilities & relics
  'caverns_and_chasms:aegis',
  'caverns_and_chasms:bejeweled_pearl',
  'caverns_and_chasms:bejeweled_anvil',
  'caverns_and_chasms:dismantling_table',
  'caverns_and_chasms:atoning_table',
  // Eternal Starlight Overworld Gatekeeper drops & early Starlight tools
  'eternal_starlight:glistering_sword',
  'eternal_starlight:glistering_greatsword',
  'eternal_starlight:glistering_morning_star',
  'eternal_starlight:glistering_bow',
  'eternal_starlight:amaramber_sword',
  'eternal_starlight:amaramber_axe',
  'eternal_starlight:amaramber_pickaxe',
  'eternal_starlight:amaramber_shovel',
  'eternal_starlight:amaramber_hoe',
  'eternal_starlight:amaramber_sickle',
  'eternal_starlight:malarite_sword',
  'eternal_starlight:malarite_axe',
  'eternal_starlight:malarite_pickaxe',
  'eternal_starlight:malarite_shovel',
  'eternal_starlight:malarite_hoe',
  'eternal_starlight:malarite_sickle',
  'eternal_starlight:malarite_spear',
  // Bosses' Rise Tier 2 boss drops & guard gear (Yeti, Sandworm, Tower/Ship guards)
  'block_factorys_bosses:ice_gauntlet',
  'block_factorys_bosses:sandworm_gauntlet',
  'block_factorys_bosses:large_sword',
  'block_factorys_bosses:warrior_sword',
  'block_factorys_bosses:dagger',
  'block_factorys_bosses:pirate_saber',
  'block_factorys_bosses:enhanced_shield',
]

global.synotaRestrictArmorSoftLoot('synota/w9_t2_armor', W9_T2_STAGE, W9_T2_DESC, W9_T2_ARMOR)
global.synotaRestrictItemsSoftLoot('synota/w9_t2_weapons', W9_T2_STAGE, W9_T2_DESC, W9_T2_WEAPONS)

// --- TIER 3 GEAR (Born in Chaos Dark Metal/Nightmare + C&C Necromium + ES Core Dimension + Bosses' Rise T3) ---
var W9_T3_ARMOR = [
  // Born in Chaos Dark Metal & Nightmare Mantle
  'born_in_chaos_v1:dark_metal_armor_helmet',
  'born_in_chaos_v1:dark_metal_armor_chestplate',
  'born_in_chaos_v1:dark_metal_armor_leggings',
  'born_in_chaos_v1:dark_metal_armor_boots',
  'born_in_chaos_v1:nightmare_mantleofthe_night_helmet',
  'born_in_chaos_v1:nightmare_mantleofthe_night_chestplate',
  'born_in_chaos_v1:nightmare_mantleofthe_night_leggings',
  'born_in_chaos_v1:nightmare_mantleofthe_night_boots',
  // Caverns & Chasms Necromium
  'caverns_and_chasms:necromium_helmet',
  'caverns_and_chasms:necromium_chestplate',
  'caverns_and_chasms:necromium_leggings',
  'caverns_and_chasms:necromium_boots',
  // Eternal Starlight Tier 3 Dimension Armors
  'eternal_starlight:thermal_springstone_helmet',
  'eternal_starlight:thermal_springstone_chestplate',
  'eternal_starlight:thermal_springstone_leggings',
  'eternal_starlight:thermal_springstone_boots',
  'eternal_starlight:glacite_helmet',
  'eternal_starlight:glacite_chestplate',
  'eternal_starlight:glacite_leggings',
  'eternal_starlight:glacite_boots',
  'eternal_starlight:deepsilver_helmet',
  'eternal_starlight:deepsilver_chestplate',
  'eternal_starlight:deepsilver_leggings',
  'eternal_starlight:deepsilver_boots',
  'eternal_starlight:starlit_diamond_helmet',
  'eternal_starlight:starlit_diamond_chestplate',
  'eternal_starlight:starlit_diamond_leggings',
  'eternal_starlight:starlit_diamond_boots',
  'eternal_starlight:alchemist_mask',
  'eternal_starlight:alchemist_robe',
  // Bosses' Rise Tier 3 Infernal Dragon Armor
  'block_factorys_bosses:dragon_bones_chestplate',
  'block_factorys_bosses:dragon_bones_leggings',
  'block_factorys_bosses:dragon_bones_boots',
]

var W9_T3_WEAPONS = [
  // Born in Chaos elite arsenal & charms
  'born_in_chaos_v1:nightmare_scythe',
  'born_in_chaos_v1:great_reaper_axe',
  'born_in_chaos_v1:soulbane',
  'born_in_chaos_v1:darkwarblade',
  'born_in_chaos_v1:orbofthe_summoner',
  'born_in_chaos_v1:stormcallers_horn',
  'born_in_chaos_v1:lord_pumpkinheads_lamp',
  'born_in_chaos_v1:charmof_fury',
  'born_in_chaos_v1:charmof_power',
  'born_in_chaos_v1:charmof_resistance',
  // Caverns & Chasms Necromium tools/weapons
  'caverns_and_chasms:necromium_sword',
  'caverns_and_chasms:necromium_pickaxe',
  'caverns_and_chasms:necromium_axe',
  'caverns_and_chasms:necromium_shovel',
  'caverns_and_chasms:necromium_hoe',
  // Eternal Starlight Tier 3 weapons & tools
  'eternal_starlight:thermal_springstone_sword',
  'eternal_starlight:thermal_springstone_axe',
  'eternal_starlight:thermal_springstone_pickaxe',
  'eternal_starlight:thermal_springstone_shovel',
  'eternal_starlight:thermal_springstone_hoe',
  'eternal_starlight:thermal_springstone_scythe',
  'eternal_starlight:thermal_springstone_hammer',
  'eternal_starlight:glacite_sword',
  'eternal_starlight:glacite_axe',
  'eternal_starlight:glacite_pickaxe',
  'eternal_starlight:glacite_shovel',
  'eternal_starlight:glacite_hoe',
  'eternal_starlight:glacite_scythe',
  'eternal_starlight:glacite_shield',
  'eternal_starlight:deepsilver_sword',
  'eternal_starlight:deepsilver_axe',
  'eternal_starlight:deepsilver_pickaxe',
  'eternal_starlight:deepsilver_shovel',
  'eternal_starlight:deepsilver_hoe',
  'eternal_starlight:deepsilver_sickle',
  'eternal_starlight:starlit_diamond_sword',
  'eternal_starlight:starlit_diamond_axe',
  'eternal_starlight:starlit_diamond_pickaxe',
  'eternal_starlight:starlit_diamond_shovel',
  'eternal_starlight:starlit_diamond_hoe',
  'eternal_starlight:starfire_sword',
  'eternal_starlight:starfire_axe',
  'eternal_starlight:starfire_scythe',
  'eternal_starlight:starfire_hammer',
  'eternal_starlight:starfire_crossbow',
  'eternal_starlight:flowglaze_sword',
  'eternal_starlight:flowglaze_axe',
  'eternal_starlight:flowglaze_pickaxe',
  'eternal_starlight:flowglaze_shovel',
  'eternal_starlight:flowglaze_hoe',
  'eternal_starlight:flowglaze_scythe',
  'eternal_starlight:flowglaze_bow',
  'eternal_starlight:flowglaze_shield',
  'eternal_starlight:golem_steel_greatsword',
  'eternal_starlight:crystal_greatsword',
  'eternal_starlight:crystal_crossbow',
  'eternal_starlight:moonring_greatsword',
  'eternal_starlight:moonring_bow',
  'eternal_starlight:crescent_spear',
  'eternal_starlight:petal_scythe',
  'eternal_starlight:bonemore',
  'eternal_starlight:doomeden_rapier',
  'eternal_starlight:dagger_of_hunger',
  'eternal_starlight:shattered_sword',
  'eternal_starlight:energy_sword',
  'eternal_starlight:energy_boomerang',
  'eternal_starlight:bow_of_blood',
  'eternal_starlight:mechanical_crossbow',
  'eternal_starlight:wilted_crossbow',
  'eternal_starlight:seeds_launcher',
  'eternal_starlight:pungency_fruit_axe',
  'eternal_starlight:pungency_fruit_spear',
  'eternal_starlight:starfall_longbow',
  'eternal_starlight:underminer',
  'eternal_starlight:gravity_pickaxe',
  'eternal_starlight:rage_of_stars',
  // Bosses' Rise Tier 3 boss drops (Kraken & Infernal Dragon)
  'block_factorys_bosses:kraken_trident',
  'block_factorys_bosses:undying_tentacle',
  'block_factorys_bosses:dragon_shank',
  'block_factorys_bosses:dragon_guard_shield',
]

global.synotaRestrictArmorSoftLoot('synota/w9_t3_armor', W9_T3_STAGE, W9_T3_DESC, W9_T3_ARMOR)
global.synotaRestrictItemsSoftLoot('synota/w9_t3_weapons', W9_T3_STAGE, W9_T3_DESC, W9_T3_WEAPONS)

// --- TIER 4 GEAR (Born in Chaos pinnacle charms + ES Aethersent/Unrealium + Bosses' Rise Underworld Knight) ---
var W9_T4_ARMOR = [
  'eternal_starlight:aethersent_hood',
  'eternal_starlight:aethersent_cape',
  'eternal_starlight:aethersent_bottoms',
  'eternal_starlight:aethersent_boots',
  'eternal_starlight:unrealium_helmet',
  'eternal_starlight:unrealium_chestplate',
  'eternal_starlight:unrealium_leggings',
  'eternal_starlight:unrealium_boots',
  'block_factorys_bosses:knight_helmet',
  'block_factorys_bosses:knight_chestplate',
  'block_factorys_bosses:knight_leggings',
  'block_factorys_bosses:knight_boots',
]

var W9_T4_WEAPONS = [
  'born_in_chaos_v1:all_charm',
  'born_in_chaos_v1:death_totem',
  'eternal_starlight:unrealium_sword',
  'eternal_starlight:unrealium_axe',
  'eternal_starlight:unrealium_pickaxe',
  'eternal_starlight:unrealium_shovel',
  'eternal_starlight:unrealium_hoe',
  'eternal_starlight:unrealium_crossbow',
  'block_factorys_bosses:knight_sword',
]

global.synotaRestrictArmorSoftLoot('synota/w9_t4_armor', W9_T4_STAGE, W9_T4_DESC, W9_T4_ARMOR)
global.synotaRestrictItemsSoftLoot('synota/w9_t4_weapons', W9_T4_STAGE, W9_T4_DESC, W9_T4_WEAPONS)

// --- TIER 5 PINNACLE (Born in Chaos Supreme Measure) ---
var W9_T5_WEAPONS = [
  'born_in_chaos_v1:supreme_measure',
]
global.synotaRestrictItemsSoftLoot('synota/w9_t5_weapons', W9_T5_STAGE, W9_T5_DESC, W9_T5_WEAPONS)

// =========================================================================
// 4. TAGS: JEI TIER TAGS, MINING XP, HEARTY MEALS, BIOMES & BOSS ANTI-CHEESE
// =========================================================================
ServerEvents.tags('item', function (event) {
  // Feed synota_core hard combat locks + JEI-searchable #synota:tier_1..5 badges!
  event.add('synota:tier_1_locked', W9_T1_ARMOR)
  event.add('synota:tier_1_locked', W9_T1_WEAPONS)
  event.add('synota:tier_1', W9_T1_ARMOR)
  event.add('synota:tier_1', W9_T1_WEAPONS)

  event.add('synota:tier_2_locked', W9_T2_ARMOR)
  event.add('synota:tier_2_locked', W9_T2_WEAPONS)
  event.add('synota:tier_2', W9_T2_ARMOR)
  event.add('synota:tier_2', W9_T2_WEAPONS)

  event.add('synota:tier_3_locked', W9_T3_ARMOR)
  event.add('synota:tier_3_locked', W9_T3_WEAPONS)
  event.add('synota:tier_3', W9_T3_ARMOR)
  event.add('synota:tier_3', W9_T3_WEAPONS)

  event.add('synota:tier_4_locked', W9_T4_ARMOR)
  event.add('synota:tier_4_locked', W9_T4_WEAPONS)
  event.add('synota:tier_4', W9_T4_ARMOR)
  event.add('synota:tier_4', W9_T4_WEAPONS)

  event.add('synota:tier_5_locked', W9_T5_WEAPONS)
  event.add('synota:tier_5', W9_T5_WEAPONS)

  // Life Skills Mining XP Smeltables (Caverns & Chasms + Eternal Starlight)
  event.add('synota:mining_xp_smeltables', [
    'caverns_and_chasms:silver_ingot',
    'caverns_and_chasms:tin_ingot',
    'caverns_and_chasms:spinel',
    'caverns_and_chasms:turquoise',
    'caverns_and_chasms:zirconia',
    'caverns_and_chasms:necromium_ingot',
    'caverns_and_chasms:exposed_copper_ingot',
    'caverns_and_chasms:weathered_copper_ingot',
    'caverns_and_chasms:oxidized_copper_ingot',
    'eternal_starlight:deepsilver_ingot',
    'eternal_starlight:thermal_springstone_ingot',
    'eternal_starlight:amaramber_ingot',
    'eternal_starlight:aethersent_ingot',
    'eternal_starlight:golem_steel_ingot',
    'eternal_starlight:oxidized_golem_steel_ingot',
    'eternal_starlight:unrealium_ingot',
    'eternal_starlight:starlit_diamond',
    'eternal_starlight:malarite',
    'eternal_starlight:glacite_shard',
    'eternal_starlight:starcore',
    'eternal_starlight:thioquartz_shard',
  ])

  // Life Skills Cooking / Hearty Meals (Eternal Starlight culinary dishes)
  event.add('synota:hearty_meals', [
    'eternal_starlight:bouldershroom_stew',
    'eternal_starlight:crinoa_porridge',
    'eternal_starlight:pungency_stew',
    'eternal_starlight:shadow_snail_pie',
    'eternal_starlight:jinglestem_sandwich',
    'eternal_starlight:shadow_escargot',
    'eternal_starlight:cooked_aurora_deer_steak',
    'eternal_starlight:cooked_ratlin_meat',
    'eternal_starlight:cooked_shadow_snail_meat',
    'eternal_starlight:cooked_rookfish',
    'eternal_starlight:cooked_luminofish',
    'eternal_starlight:cooked_luminaris',
  ])
})

ServerEvents.tags('block', function (event) {
  // Life Skills Mining XP Ores + synota_core tier ore toast tags
  event.add('synota:mining_xp_ores', W9_CC_T1_ORES)
  event.add('synota:mining_xp_ores', W9_CC_T2_ORES)
  event.add('synota:mining_xp_ores', W9_ALL_ES_ORES)

  event.add('synota:tier_1_ores', W9_CC_T1_ORES)
  event.add('synota:tier_2_ores', W9_CC_T2_ORES)
  event.add('synota:tier_2_ores', W9_BIC_T2_ORES)
  event.add('synota:tier_3_ores', W9_ALL_ES_ORES)

  // Carry On block blacklist reinforcement for quest/economy/boss-spawner blocks
  event.add('carryon:block_blacklist', [
    'block_factorys_bosses:boss_spawner',
    'block_factorys_bosses:kraken_spawner',
    'block_factorys_bosses:underworld_arena_door',
    'valhelsia_structures:special_spawner',
    'valhelsia_structures:dungeon_door',
    'valhelsia_structures:explorers_tent',
    'shippingbin:shipping_bin',
    'bountiful:bountyboard',
  ])
})

ServerEvents.tags('worldgen/biome', function (event) {
  // Register all 22 Eternal Starlight dimension biomes under Tier 3 (#synota:biome_tier_3)
  event.add('synota:biome_tier_3', [
    'eternal_starlight:crystallized_desert',
    'eternal_starlight:dark_swamp',
    'eternal_starlight:ether_river',
    'eternal_starlight:glimmer_scrubland',
    'eternal_starlight:grim_shore',
    'eternal_starlight:icy_sea',
    'eternal_starlight:lucent_mycelium_isle',
    'eternal_starlight:lush_shallow_sea',
    'eternal_starlight:permafrost_peaks',
    'eternal_starlight:scarlet_forest',
    'eternal_starlight:shimmer_river',
    'eternal_starlight:solaris_isles',
    'eternal_starlight:spiral_kelp_forest',
    'eternal_starlight:starlight_dense_forest',
    'eternal_starlight:starlight_forest',
    'eternal_starlight:starlight_permafrost_forest',
    'eternal_starlight:starlight_taiga',
    'eternal_starlight:starlit_sea',
    'eternal_starlight:the_abyss',
    'eternal_starlight:torreya_forest',
    'eternal_starlight:umbral_plains',
    'eternal_starlight:warm_shore',
  ])
})

ServerEvents.tags('entity_type', function (event) {
  var wave9ProtectedBosses = [
    // Bosses' Rise (block_factorys_bosses)
    'block_factorys_bosses:yeti',
    'block_factorys_bosses:sandworm',
    'block_factorys_bosses:kraken',
    'block_factorys_bosses:kraken_tentacle',
    'block_factorys_bosses:infernal_dragon',
    'block_factorys_bosses:underworld_knight',
    'block_factorys_bosses:pirate_captain',
    'block_factorys_bosses:pirate_rook',
    'block_factorys_bosses:dragon_guard_sword',
    'block_factorys_bosses:soul_knight_wither_skeleton',
    // Eternal Starlight bosses
    'eternal_starlight:the_gatekeeper',
    'eternal_starlight:starlight_golem',
    'eternal_starlight:lunar_monstrosity',
    'eternal_starlight:permafrost',
    'eternal_starlight:solar_creeper',
    // Born in Chaos bosses & named elites
    'born_in_chaos_v1:lord_pumpkinhead',
    'born_in_chaos_v1:lord_pumpkinhead_withouta_horse',
    'born_in_chaos_v1:lord_the_headless',
    'born_in_chaos_v1:sir_pumpkinhead',
    'born_in_chaos_v1:sir_pumpkinhead_without_horse',
    'born_in_chaos_v1:sir_the_headless',
    'born_in_chaos_v1:supreme_bonescaller',
    'born_in_chaos_v1:supreme_bonescaller_stage_2',
    'born_in_chaos_v1:krampus',
    'born_in_chaos_v1:missioner',
    'born_in_chaos_v1:nightmare_stalker',
    'born_in_chaos_v1:lifestealer',
    'born_in_chaos_v1:lifestealer_true_form',
    'born_in_chaos_v1:fallen_chaos_knight',
    'born_in_chaos_v1:dire_hound_leader',
  ]

  var w9AntiCheeseTags = [
    'forge:bosses',
    'mob_grinding_utils:no_swab',
    'mob_grinding_utils:no_spawn',
    'enderio:soul_vial_blacklist',
    'enderio:spawner_blacklist',
    'industrialforegoing:mob_imprisonment_tool_blacklist',
    'industrialforegoing:mob_duplicator_blacklist',
    'industrialforegoing:mob_crusher_blacklist',
    'occultism:soul_gem_deny_list',
    'productivebees:bee_encase_blacklist',
    'supplementaries:capture_blacklist',
    'bloodmagic:telepose_blacklist',
    'carryon:entity_blacklist',
  ]

  w9AntiCheeseTags.forEach(function (tagId) {
    event.add(tagId, wave9ProtectedBosses)
  })
})

// =========================================================================
// 5. BIOME-TIER NATURAL SPAWN SAFETY FILTER (Born in Chaos + Caverns & Chasms)
//    Pairs with data/born_in_chaos_v1/forge/biome_modifier/*.json overrides as
//    defense-in-depth so Tier 0-1 Overworld stays fair while Tier 2-3 escalates!
// =========================================================================
var $TagKey = Java.loadClass('net.minecraft.tags.TagKey')
var $Registries = Java.loadClass('net.minecraft.core.registries.Registries')
var $ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')

var W9_BIOME_T0_TAG = $TagKey.create($Registries.BIOME, new $ResourceLocation('synota', 'biome_tier_0'))
var W9_BIOME_T1_TAG = $TagKey.create($Registries.BIOME, new $ResourceLocation('synota', 'biome_tier_1'))
var W9_BIOME_T2_TAG = $TagKey.create($Registries.BIOME, new $ResourceLocation('synota', 'biome_tier_2'))

// Born in Chaos mobs unlocked at Tier 2+ (blocked from natural spawns in Tier 0-1 Overworld)
var W9_BIC_TIER2_MOBS = {
  'born_in_chaos_v1:door_knight': true,
  'born_in_chaos_v1:bonescaller': true,
  'born_in_chaos_v1:skeleton_thrasher': true,
  'born_in_chaos_v1:skeleton_demoman': true,
  'born_in_chaos_v1:zombie_bruiser': true,
  'born_in_chaos_v1:zombie_clown': true,
  'born_in_chaos_v1:zombie_fisherman': true,
  'born_in_chaos_v1:zombie_lumberjack': true,
  'born_in_chaos_v1:phantom_creeper': true,
  'born_in_chaos_v1:mother_spider': true,
  'born_in_chaos_v1:pumpkin_bruiser': true,
  'born_in_chaos_v1:bloody_gadfly': true,
  'born_in_chaos_v1:glutton_fish': true,
  'born_in_chaos_v1:swarmer': true,
  'born_in_chaos_v1:spiritof_chaos': true,
  'born_in_chaos_v1:krampus_henchman': true,
}

// Born in Chaos elite terrors unlocked at Tier 3+ (blocked from natural spawns in Tier 0-2 Overworld)
var W9_BIC_TIER3_MOBS = {
  'born_in_chaos_v1:nightmare_stalker': true,
  'born_in_chaos_v1:fallen_chaos_knight': true,
  'born_in_chaos_v1:lifestealer': true,
  'born_in_chaos_v1:lifestealer_true_form': true,
  'born_in_chaos_v1:dark_vortex': true,
  'born_in_chaos_v1:missioner': true,
  'born_in_chaos_v1:dire_hound_leader': true,
  'born_in_chaos_v1:sir_pumpkinhead': true,
  'born_in_chaos_v1:sir_pumpkinhead_without_horse': true,
  'born_in_chaos_v1:sir_the_headless': true,
  'born_in_chaos_v1:supreme_bonescaller': true,
  'born_in_chaos_v1:krampus': true,
  'born_in_chaos_v1:scarlet_persecutor': true,
  'born_in_chaos_v1:infernal_spirit': true,
}

// Caverns & Chasms cave threats kept underground (no Tier 0 Overworld surface ambush above Y=40)
var W9_CC_CAVE_MOBS = {
  'caverns_and_chasms:deeper': true,
  'caverns_and_chasms:evendeeper': true,
  'caverns_and_chasms:peeper': true,
  'caverns_and_chasms:mime': true,
}

EntityEvents.spawned(function (event) {
  var entity = event.entity
  if (!entity || !entity.level || entity.level.isClientSide()) return

  var etype = String(entity.type)
  var isBicT2 = W9_BIC_TIER2_MOBS[etype] === true
  var isBicT3 = W9_BIC_TIER3_MOBS[etype] === true
  var isCcCave = W9_CC_CAVE_MOBS[etype] === true
  if (!isBicT2 && !isBicT3 && !isCcCave) return

  // Only filter Overworld natural spawns (never touch Nether, End, Starlight, or custom-named/persistent mobs)
  var dimStr = String(entity.level.dimension)
  if (dimStr.indexOf('minecraft:overworld') === -1) return

  try {
    if (entity.hasCustomName()) return
    if (entity.isPersistenceRequired && entity.isPersistenceRequired()) return

    var biomeHolder = entity.level.getBiome(entity.blockPosition())
    if (!biomeHolder) return

    if (isCcCave) {
      if (entity.y > 40 && biomeHolder.is(W9_BIOME_T0_TAG)) {
        event.cancel()
      }
      return
    }

    if (isBicT3) {
      if (biomeHolder.is(W9_BIOME_T0_TAG) || biomeHolder.is(W9_BIOME_T1_TAG) || biomeHolder.is(W9_BIOME_T2_TAG)) {
        event.cancel()
      }
      return
    }

    if (isBicT2) {
      if (biomeHolder.is(W9_BIOME_T0_TAG) || biomeHolder.is(W9_BIOME_T1_TAG)) {
        event.cancel()
      }
    }
  } catch (err) {
    // Never crash world ticks on edge-case entity checks
  }
})

// =========================================================================
// 6. BOSSES' RISE, ETERNAL STARLIGHT & BORN IN CHAOS BOSS LOOT PAYOUTS
// =========================================================================
LootJS.modifiers(function (event) {
  // --- Bosses' Rise (Tier 2 -> Tier 4 Bosses) ---
  var w9BossesRiseDrops = [
    { entity: 'block_factorys_bosses:yeti', coin: 'lightmanscurrency:coin_iron', count: 65, skill: 'epicfight:technician' },
    { entity: 'block_factorys_bosses:sandworm', coin: 'lightmanscurrency:coin_iron', count: 65, skill: 'epicfight:stamina_pillager' },
    { entity: 'block_factorys_bosses:kraken', coin: 'lightmanscurrency:coin_gold', count: 3, skill: 'epicfight:forbidden_strength' },
    { entity: 'block_factorys_bosses:infernal_dragon', coin: 'lightmanscurrency:coin_gold', count: 4, skill: 'epicfight:death_harvest' },
    { entity: 'block_factorys_bosses:underworld_knight', coin: 'lightmanscurrency:coin_gold', count: 12, skill: 'wom:shadow_step' },
  ]

  w9BossesRiseDrops.forEach(function (entry) {
    event
      .addEntityLootModifier(entry.entity)
      .killedByPlayer()
      .addLoot(
        LootEntry.of(entry.coin, entry.count),
        LootEntry.of(Item.of('epicfight:skillbook', '{skill:"' + entry.skill + '"}'))
      )
  })

  // --- Eternal Starlight Bosses (uses eternal_starlight:bosses/* loot tables!) ---
  // The Gatekeeper is a repeatable Overworld spar, so cap coin payout to prevent farming.
  event
    .addLootTableModifier('eternal_starlight:bosses/the_gatekeeper')
    .addLoot(LootEntry.of('lightmanscurrency:coin_iron', 20))

  event
    .addLootTableModifier('eternal_starlight:bosses/permafrost')
    .addLoot(LootEntry.of('lightmanscurrency:coin_gold', 2))

  event
    .addLootTableModifier('eternal_starlight:bosses/starlight_golem')
    .addLoot(LootEntry.of('lightmanscurrency:coin_gold', 3))

  event
    .addLootTableModifier('eternal_starlight:bosses/lunar_monstrosity')
    .addLoot(LootEntry.of('lightmanscurrency:coin_gold', 3))

  event
    .addEntityLootModifier('eternal_starlight:solar_creeper')
    .killedByPlayer()
    .addLoot(LootEntry.of('lightmanscurrency:coin_gold', 4))

  // --- Born in Chaos Bosses & Mini-Bosses ---
  // Multi-phase bosses split their payout across phases so phase transitions never double-pay.
  var w9BicBossCoins = [
    { entity: 'born_in_chaos_v1:lord_pumpkinhead', coin: 'lightmanscurrency:coin_gold', count: 1 },
    { entity: 'born_in_chaos_v1:lord_the_headless', coin: 'lightmanscurrency:coin_gold', count: 2 },
    { entity: 'born_in_chaos_v1:sir_pumpkinhead', coin: 'lightmanscurrency:coin_iron', count: 15 },
    { entity: 'born_in_chaos_v1:sir_the_headless', coin: 'lightmanscurrency:coin_iron', count: 30 },
    { entity: 'born_in_chaos_v1:supreme_bonescaller', coin: 'lightmanscurrency:coin_iron', count: 15 },
    { entity: 'born_in_chaos_v1:supreme_bonescaller_stage_2', coin: 'lightmanscurrency:coin_iron', count: 25 },
    { entity: 'born_in_chaos_v1:krampus', coin: 'lightmanscurrency:coin_iron', count: 55 },
    { entity: 'born_in_chaos_v1:missioner', coin: 'lightmanscurrency:coin_iron', count: 30 },
    { entity: 'born_in_chaos_v1:nightmare_stalker', coin: 'lightmanscurrency:coin_iron', count: 25 },
    { entity: 'born_in_chaos_v1:lifestealer_true_form', coin: 'lightmanscurrency:coin_iron', count: 30 },
    { entity: 'born_in_chaos_v1:fallen_chaos_knight', coin: 'lightmanscurrency:coin_iron', count: 20 },
    { entity: 'born_in_chaos_v1:dire_hound_leader', coin: 'lightmanscurrency:coin_iron', count: 20 },
  ]

  w9BicBossCoins.forEach(function (entry) {
    event
      .addEntityLootModifier(entry.entity)
      .killedByPlayer()
      .addLoot(LootEntry.of(entry.coin, entry.count))
  })
})

// =========================================================================
// 7. CINEMATIC BOSS TRIUMPH BANNERS (Bosses' Rise, Eternal Starlight & BiC)
// =========================================================================
var W9_BOSS_BANNERS = {
  'block_factorys_bosses:yeti': { tier: 2, title: 'YETI FELLED', label: 'Tier II Boss Skor, The Yeti' },
  'block_factorys_bosses:sandworm': { tier: 2, title: 'SANDWORM SLAIN', label: 'Tier II Boss Sirok, The Sandworm' },
  'block_factorys_bosses:kraken': { tier: 3, title: 'KRAKEN CONQUERED', label: 'Tier III Boss The Kraken' },
  'block_factorys_bosses:infernal_dragon': { tier: 3, title: 'ASHLORD VANQUISHED', label: 'Tier III Boss Ashlord, The Infernal Dragon' },
  'block_factorys_bosses:underworld_knight': { tier: 4, title: 'HELVAR CONQUERED', label: 'Tier IV Boss Helvar, The Underworld Knight' },
  'eternal_starlight:permafrost': { tier: 3, title: 'PERMAFROST SHATTERED', label: 'Tier III Starlight Boss Permafrost' },
  'eternal_starlight:starlight_golem': { tier: 3, title: 'GOLEM FORGE CLEARED', label: 'Tier III Starlight Boss Starlight Golem' },
  'eternal_starlight:lunar_monstrosity': { tier: 3, title: 'LUNAR BEAST FELLED', label: 'Tier III Starlight Boss Lunar Monstrosity' },
  'eternal_starlight:solar_creeper': { tier: 3, title: 'SOLAR TITAN SLAIN', label: 'Tier III Starlight Boss Solar Creeper' },
  'born_in_chaos_v1:lord_pumpkinhead': { tier: 3, title: 'PUMPKINHEAD FALLEN', label: 'Tier III Chaos Boss Lord Pumpkinhead' },
  'born_in_chaos_v1:lord_the_headless': { tier: 3, title: 'PUMPKINHEAD FALLEN', label: 'Tier III Chaos Boss Lord Pumpkinhead' },
}

EntityEvents.death(function (event) {
  var entity = event.entity
  var source = event.source
  var server = event.server
  if (!entity || !server) return

  var etype = String(entity.type)
  var info = W9_BOSS_BANNERS[etype]
  if (!info) return

  var resolveKiller = global.synotaResolveBossKillerName
  var killerName = resolveKiller ? resolveKiller(entity, source) : 'a Frontier Party'

  server.runCommandSilent(
    'synota banner @a boss ' + info.tier + ' ' + info.title + ' | ' + info.label + ' slain by ' + killerName + '!'
  )
  server.tell(
    Text.gold('⚔ ')
      .append(Text.yellow(killerName).bold())
      .append(Text.gold(' conquered ' + info.label + '!'))
  )
})
