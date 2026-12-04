// priority: 640
// NeoForge 1.21.1 Full-Loop Balance, Curio/Relic Tier Gating & AStages <-> synota_core Tag Sync
// 1. Gates Orbital Railgun: Renewed (`orbital_railgun`) to Tier 4: Void & Mastery.
// 2. Gates ALL 22 real Relics 0.12.13 items, OP Artifacts (Reliquified Artifacts 1.0.13 compat),
//    and OP Enigmatic Legacy+ Spellstones & Curios across Tiers 1-4 (enforced in Curios slots by synota_core!).
// 3. Synchronizes 100% of AStages-gated items (global.synota._synotaGatedByStage) directly into
//    #synota:tier_1..5_locked and #synota:tier_1..5 so AStages, LockedContentHandler & JEI NEVER diverge!
//
// NOTE: Strictly ES5 `var` and `function (...) {}` (KubeJS 2101.7 / Rhino rule — never `const` or `let`).

var W10_T1_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T1
var W10_T1_DESC = 'Tier 1: The Frontier & Forges'

var W10_T2_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T2
var W10_T2_DESC = 'Tier 2: Sky & Steel (Defeat a Frontier Guardian Boss)'

var W10_T3_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T3
var W10_T3_DESC = 'Tier 3: Scorched Depths (Defeat the Aether Sun Spirit)'

var W10_T4_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T4
var W10_T4_DESC = 'Tier 4: Void & Mastery (Conquer a Tier 3 Nether Lord)'

var W10_T5_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T5

// =========================================================================
// 1. ORBITAL RAILGUN: RENEWED — FULL TIER 4 ENDGAME GATING
// =========================================================================
var w10OrbitalArmor = global.synota.synotaCollectModItemIds('orbital_railgun', function (path) {
  return global.synota.synotaIsArmorPath(path)
})

var w10OrbitalItems = global.synota.synotaCollectModItemIds('orbital_railgun', function (path) {
  return !global.synota.synotaIsArmorPath(path)
})

global.synota.synotaRestrictArmorSoftLoot('synota/w10_t4_orbital_armor', W10_T4_STAGE, W10_T4_DESC, w10OrbitalArmor)
global.synota.synotaRestrictItemsSoftLoot('synota/w10_t4_orbital_items', W10_T4_STAGE, W10_T4_DESC, w10OrbitalItems)

// =========================================================================
// 2. RELICS 0.12.13 (ALL 22 REAL ITEMS), OP ARTIFACTS & ENIGMATIC LEGACY+ SPELLSTONES/CURIOS
// =========================================================================
var W10_T1_CURIOS = [
  // Relics 0.12.13 early utility & mobility curios
  'relics:chef_hat',
  'relics:golden_tooth',
  'relics:hunting_belt',
  'relics:rider_flute',
  'relics:piglin_mask',
  'relics:jellyfish_necklace',
  'relics:leafy_mantle',
  'relics:roller_skate',
  'relics:springy_boot',
  // Artifacts early combat/mining skips (stops Day-0 mining tier skips & rapid attack speed)
  'artifacts:digging_claws',
  'artifacts:feral_claws',
  'artifacts:antidote_vessel',
  'artifacts:universal_attractor',
]

var W10_T2_CURIOS = [
  // Relics 0.12.13 mid-tier combat/storage curios
  'relics:astral_satchel',
  'relics:experience_disperser',
  'relics:kinetic_belt',
  'relics:cut_glass_boot',
  'relics:midnight_mantle',
  // Artifacts mid-tier combat/sustain curios
  'artifacts:power_glove',
  'artifacts:crystal_heart',
  'artifacts:cross_necklace',
  'artifacts:fire_gauntlet',
  'artifacts:scarf_of_invisibility',
  'artifacts:everlasting_beef',
  'artifacts:eternal_steak',
  // Enigmatic Legacy+ Tier 2 elemental Spellstones
  'enigmaticlegacyplus:ocean_stone',
  'enigmaticlegacyplus:forgotten_ice',
  'enigmaticlegacyplus:revival_leaf',
  'enigmaticlegacyplus:super_magnet_ring',
]

var W10_T3_CURIOS = [
  // Relics 0.12.13 high-tier combat & utility curios
  'relics:shield_of_retaliation',
  'relics:reflective_necklace',
  'relics:sphere_of_self_sacrifice',
  'relics:ghostly_mantle',
  'relics:glitchy_mantle',
  // Artifacts Tier 3 sustain, cheat-death & teleport curios
  'artifacts:vampiric_glove',
  'artifacts:chorus_totem',
  'artifacts:warp_drive',
  // Enigmatic Legacy+ Tier 3 Spellstones & Charms
  'enigmaticlegacyplus:blazing_core',
  'enigmaticlegacyplus:angel_blessing',
  'enigmaticlegacyplus:lost_engine',
  'enigmaticlegacyplus:berserk_emblem',
  'enigmaticlegacyplus:enchantment_transposer',
  'enigmaticlegacyplus:curse_transposer',
  'enigmaticlegacyplus:unholy_grail',
  'enigmaticlegacyplus:dimensional_anchor',
  'enigmaticlegacyplus:infernal_shield',
  'enigmaticlegacyplus:infernal_ring',
  'enigmaticlegacyplus:hell_blade_charm',
  'enigmaticlegacyplus:ichor_charm',
  'enigmaticlegacyplus:scorched_charm',
  'enigmaticlegacyplus:monster_charm',
  // Reliquary Tier 3 utility, immunity & magnet curios (deduplicated safely vs 02c)
  'reliquary:angelic_feather',
  'reliquary:phoenix_down',
  'reliquary:angelheart_vial',
  'reliquary:fortune_coin',
  'reliquary:emperor_chalice',
  'reliquary:infernal_chalice',
  'reliquary:ender_staff',
  'reliquary:hero_medallion',
  'reliquary:void_tear',
  'reliquary:interdiction_torch',
  'reliquary:witherless_rose',
]

var W10_T4_CURIOS = [
  // Artifacts & Relics 0.12.13 Tier 4 apex flight, teleport & time-warp curios
  'artifacts:helium_flamingo',
  'relics:ring_of_the_seven_deadly_sins',
  'relics:clot_of_time',
  'relics:chorus_staff',
  // Enigmatic Legacy+ Tier 4 endgame curios & banned loot defense-in-depth
  'enigmaticlegacyplus:eldritch_amulet',
  'enigmaticlegacyplus:chaos_elytra',
  'enigmaticlegacyplus:majestic_elytra',
  'enigmaticlegacyplus:redemption_amulet',
  'enigmaticlegacyplus:redemption_ring',
  'enigmaticlegacyplus:ascension_amulet',
  'enigmaticlegacyplus:desolation_ring',
  'enigmaticlegacyplus:forbidden_fruit',
  'enigmaticlegacyplus:heaven_scroll',
  'enigmaticlegacyplus:cosmic_scroll',
  'enigmaticlegacyplus:fabulous_scroll',
  'enigmaticlegacyplus:the_infinitum',
  'enigmaticlegacyplus:the_cube',
  // Reliquary Tier 4 flight, duplication & 3x3 demolition artifacts (deduplicated safely vs 02d)
  'reliquary:alkahestry_tome',
  'reliquary:rending_gale',
  'reliquary:destruction_catalyst',
  'reliquary:midas_touchstone',
]

global.synota.synotaRestrictItemsSoftLoot('synota/w10_t1_curios', W10_T1_STAGE, W10_T1_DESC, W10_T1_CURIOS)
global.synota.synotaRestrictItemsSoftLoot('synota/w10_t2_curios', W10_T2_STAGE, W10_T2_DESC, W10_T2_CURIOS)
global.synota.synotaRestrictItemsSoftLoot('synota/w10_t3_curios', W10_T3_STAGE, W10_T3_DESC, W10_T3_CURIOS)
global.synota.synotaRestrictItemsSoftLoot('synota/w10_t4_curios', W10_T4_STAGE, W10_T4_DESC, W10_T4_CURIOS)

// =========================================================================
// 3. SINGLE-SOURCE-OF-TRUTH TAG SYNC (AStages -> #synota:tier_1..5_locked)
//    Guarantees LockedContentHandler (Melee, Firearms, Armor, Curios & Spellbooks)
//    and JEI tier tags stay 100% synchronized with every AStages restriction!
// =========================================================================
ServerEvents.tags('item', function (event) {
  var stageTagPairs = [
    [W10_T1_STAGE, 'synota:tier_1_locked', 'synota:tier_1'],
    [W10_T2_STAGE, 'synota:tier_2_locked', 'synota:tier_2'],
    [W10_T3_STAGE, 'synota:tier_3_locked', 'synota:tier_3'],
    [W10_T4_STAGE, 'synota:tier_4_locked', 'synota:tier_4'],
    [W10_T5_STAGE, 'synota:tier_5_locked', 'synota:tier_5'],
  ]
  var byStage = global.synota._synotaGatedByStage || {}
  for (var i = 0; i < stageTagPairs.length; i++) {
    var st = stageTagPairs[i][0]
    var lockedTag = stageTagPairs[i][1]
    var displayTag = stageTagPairs[i][2]
    var ids = byStage[st]
    if (ids && ids.length > 0) {
      event.add(lockedTag, ids)
      event.add(displayTag, ids)
    }
  }
})
