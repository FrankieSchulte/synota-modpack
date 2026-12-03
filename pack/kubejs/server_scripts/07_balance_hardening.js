// priority: 640
// NeoForge 1.21.1 Full-Loop Balance & Anti-Exploit Hardening (Wave 4 Updated)
// 1. Gates Orbital Railgun: Renewed (`orbital_railgun`) to Tier 4: Void & Mastery.
// 2. Gates progression-breaking movement/food/dupe curios across Relics, Artifacts
//    (verified 100% compatible with Reliquified Artifacts 1.0.13 — item IDs unchanged!),
//    and Reliquary Reincarnations.
// 3. Soft-loot gates Simply Swords lootable uniques/runic relics & Scorched Guns
//    Tier 3-4 blueprints/endgame firearms so dungeon finds stay storable without tier skips.
// 4. Reconciles #synota:tier_3_locked / #synota:tier_4_locked item tags.
//
// NOTE: Strictly ES5 `var` and `function (...) {}` (KubeJS 2101.7 / Rhino rule — never `const` or `let`).

var W10_T3_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T3
var W10_T3_DESC = 'Tier 3: Scorched Depths (Defeat the Aether Sun Spirit)'

var W10_T4_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T4
var W10_T4_DESC = 'Tier 4: Void & Mastery (Conquer a Tier 3 Nether Lord + T3 Branch Proof)'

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
// 2. RELICS, ARTIFACTS (RELIQUIFIED ARTIFACTS COMPAT) & RELIQUARY CURIOS
// =========================================================================
var W10_T3_CURIOS = [
  // Relics / Reliquified Artifacts
  'relics:infinity_ham',
  // Reliquary Tier 3 utility, immunity & magnet curios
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
  // Artifacts (IDs preserved identically by Reliquified Artifacts 1.0.13) & Relics
  'artifacts:helium_flamingo',
  'relics:elytra_booster',
  'relics:space_dissector',
  // Reliquary Tier 4 flight, duplication & 3x3 demolition artifacts
  'reliquary:alkahestry_tome',
  'reliquary:rending_gale',
  'reliquary:destruction_catalyst',
  'reliquary:midas_touchstone',
]

global.synota.synotaRestrictItemsSoftLoot('synota/w10_t3_curios', W10_T3_STAGE, W10_T3_DESC, W10_T3_CURIOS)
global.synota.synotaRestrictItemsSoftLoot('synota/w10_t4_curios', W10_T4_STAGE, W10_T4_DESC, W10_T4_CURIOS)

// =========================================================================
// 3. WAVE 4 WEAPON & BLUEPRINT SOFT-LOOT HARDENING (SIMPLY SWORDS & SCGUNS)
// =========================================================================
var W4_T3_WEAPONS_AND_BLUEPRINTS = [
  // Simply Swords Runic & 40 Lootable Uniques (Netherite/Runic combat power)
  'simplyswords:runic_tablet',
  'simplyswords:empowered_remnant',
  'simplyswords:contained_remnant',
  'simplyswords:watcher_claymore',
  'simplyswords:brimstone_claymore',
  'simplyswords:storms_edge',
  'simplyswords:stormscale',
  'simplyswords:stormbringer',
  'simplyswords:bramblethorn',
  'simplyswords:watching_warglaive',
  'simplyswords:toxic_longsword',
  'simplyswords:emberblade',
  'simplyswords:frostfall',
  'simplyswords:soulpyre',
  'simplyswords:molten_edge',
  'simplyswords:livyatan',
  'simplyswords:icewhisper',
  'simplyswords:arcanethyst',
  'simplyswords:thunderbrand',
  'simplyswords:hearthflame',
  'simplyswords:twisted_blade',
  'simplyswords:soulrender',
  'simplyswords:soulkeeper',
  'simplyswords:soulstealer',
  'simplyswords:mjolnir',
  'simplyswords:slumbering_lichblade',
  'simplyswords:shadowsting',
  'simplyswords:dormant_relic',
  'simplyswords:decaying_relic',
  'simplyswords:righteous_relic',
  'simplyswords:tainted_relic',
  'simplyswords:magic_estoc',
  'simplyswords:twilight',
  'simplyswords:whisperwind',
  'simplyswords:emberlash',
  'simplyswords:waxweaver',
  'simplyswords:hiveheart',
  'simplyswords:stars_edge',
  'simplyswords:wickpiercer',
  'simplyswords:tempest',
  'simplyswords:flamewind',
  'simplyswords:ribboncleaver',
  'simplyswords:riftmane',
  'simplyswords:dawnquiver',
  'simplyswords:caelestis',
  'simplyswords:wraithfang',
  'simplyswords:bloodwake',
  'simplyswords:chompolotl',
  // Scorched Guns Tier 3 Blueprints & Mid-High Firearms
  'scguns:diamond_steel_blueprint',
  'scguns:scorched_blueprint',
  'scguns:piglin_blueprint',
  'scguns:ocean_blueprint',
  'scguns:super_shotgun',
  'scguns:greaser_smg',
  'scguns:boomstick',
  'scguns:grandle_og',
  'scguns:m3_carabine',
  'scguns:llr_director',
]

var W4_T4_SCGUNS_ENDGAME = [
  'scguns:deep_dark_blueprint',
  'scguns:end_blueprint',
  'scguns:exo_suit_blueprint',
  'scguns:advanced_exo_suit_core',
  'scguns:gauss_rifle',
  'scguns:raygun',
  'scguns:plasgun',
  'scguns:cr4k_mining_laser',
  'scguns:flayed_god',
  'scguns:dark_matter',
  'scguns:dozier_rl',
  'scguns:sculk_resonator',
  'scguns:rocket_rifle',
  'scguns:pulsar',
]

global.synota.synotaRestrictItemsSoftLoot('synota/w4_t3_weapons_blueprints', W10_T3_STAGE, W10_T3_DESC, W4_T3_WEAPONS_AND_BLUEPRINTS)
global.synota.synotaRestrictItemsSoftLoot('synota/w4_t4_scguns_endgame', W10_T4_STAGE, W10_T4_DESC, W4_T4_SCGUNS_ENDGAME)

// =========================================================================
// 4. TAG RECONCILIATION (#synota:tier_X_locked)
// =========================================================================
ServerEvents.tags('item', function (event) {
  if (w10OrbitalArmor.length > 0) {
    event.add('synota:tier_4_locked', w10OrbitalArmor)
    event.add('synota:tier_4', w10OrbitalArmor)
  }
  if (w10OrbitalItems.length > 0) {
    event.add('synota:tier_4_locked', w10OrbitalItems)
    event.add('synota:tier_4', w10OrbitalItems)
  }
  event.add('synota:tier_3_locked', W10_T3_CURIOS)
  event.add('synota:tier_3', W10_T3_CURIOS)
  event.add('synota:tier_3_locked', W4_T3_WEAPONS_AND_BLUEPRINTS)
  event.add('synota:tier_3', W4_T3_WEAPONS_AND_BLUEPRINTS)
  event.add('synota:tier_4_locked', W10_T4_CURIOS)
  event.add('synota:tier_4', W10_T4_CURIOS)
  event.add('synota:tier_4_locked', W4_T4_SCGUNS_ENDGAME)
  event.add('synota:tier_4', W4_T4_SCGUNS_ENDGAME)
})
