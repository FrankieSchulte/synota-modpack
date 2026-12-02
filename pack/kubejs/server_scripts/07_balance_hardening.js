// priority: 640
// NeoForge 1.21.1 Full-Loop Balance & Anti-Exploit Hardening
// 1. Gates Orbital Railgun: Renewed (`orbital_railgun`) to Tier 4: Void & Mastery.
// 2. Gates progression-breaking movement/food curios (Helium Flamingo, Elytra Booster, Space Dissector, Infinity Ham).
// 3. Reconciles #synota:tier_3_locked / #synota:tier_4_locked item tags.
//
// NOTE: Strictly ES5 `var` and `function (...) {}` (KubeJS 2101.7 / Rhino rule — never `const` or `let`).

var W10_T3_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T3
var W10_T3_DESC = 'Tier 3: Scorched Depths (Defeat the Aether Sun Spirit)'

var W10_T4_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T4
var W10_T4_DESC = 'Tier 4: Void & Mastery (Conquer a Tier 3 Nether Lord + T3 Branch Proof)'

// =========================================================================
// 1. ORBITAL RAILGUN REFORGED — FULL TIER 4 ENDGAME GATING
// =========================================================================
var w10OrbitalArmor = global.synotaCollectModItemIds('orbital_railgun', function (path) {
  return global.synotaIsArmorPath(path)
})

var w10OrbitalItems = global.synotaCollectModItemIds('orbital_railgun', function (path) {
  return !global.synotaIsArmorPath(path)
})

global.synotaRestrictArmorSoftLoot('synota/w10_t4_orbital_armor', W10_T4_STAGE, W10_T4_DESC, w10OrbitalArmor)
global.synotaRestrictItemsSoftLoot('synota/w10_t4_orbital_items', W10_T4_STAGE, W10_T4_DESC, w10OrbitalItems)

// =========================================================================
// 2. PROGRESSION-SKIPPING RELICS & ARTIFACTS CURIOS GATING
// =========================================================================
var W10_T3_CURIOS = [
  'relics:infinity_ham',
]

var W10_T4_CURIOS = [
  'artifacts:helium_flamingo',
  'relics:elytra_booster',
  'relics:space_dissector',
]

global.synotaRestrictItemsSoftLoot('synota/w10_t3_curios', W10_T3_STAGE, W10_T3_DESC, W10_T3_CURIOS)
global.synotaRestrictItemsSoftLoot('synota/w10_t4_curios', W10_T4_STAGE, W10_T4_DESC, W10_T4_CURIOS)

// =========================================================================
// 3. TAG RECONCILIATION (#synota:tier_X_locked)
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
  event.add('synota:tier_4_locked', W10_T4_CURIOS)
  event.add('synota:tier_4', W10_T4_CURIOS)
})
