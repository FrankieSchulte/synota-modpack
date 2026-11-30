// priority: 640
// Wave 10 Full-Loop Balance & Anti-Exploit Hardening
// 1. Gates Orbital Arsenal (added in Wave 9 with 0 gating) to Tier 4: Void & Mastery.
// 2. Gates progression-breaking movement/food curios (Helium Flamingo, Elytra Booster, Space Dissector, Infinity Ham).
// 3. Reconciles terramity:deepslate_iridescent_ore block tag (Tier 2 -> Tier 3) to match AStages & bonus_ores_tier_3.
//
// NOTE: Strictly ES5 `var` and `function (...) {}` (KubeJS 2001.6.5 / Rhino rule — never `const` or `let`).

var W10_T3_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T3
var W10_T3_DESC = 'Tier 3: Scorched Depths (Defeat the Aether Sun Spirit)'

var W10_T4_STAGE = global.SYNOTA_STAGES.TEAM_TIERS.T4
var W10_T4_DESC = 'Tier 4: Void & Mastery (Conquer a Tier 3 Nether Lord + T3 Branch Proof)'

// =========================================================================
// 1. ORBITAL ARSENAL — FULL TIER 4 ENDGAME GATING (WAS 100% UNGATED!)
// =========================================================================
var w10OrbitalArmor = global.synotaCollectModItemIds('orbital_arsenal', function (path) {
  return global.synotaIsArmorPath(path)
})

var w10OrbitalItems = global.synotaCollectModItemIds('orbital_arsenal', function (path) {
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
// 3. TAG RECONCILIATION (#synota:tier_X_locked + #synota:tier_3_ores)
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

ServerEvents.tags('block', function (event) {
  // Align synota_core ore-toast tier with 02c_gating_tier3.js & bonus_ores_tier_3.json
  event.remove('synota:tier_2_ores', 'terramity:deepslate_iridescent_ore')
  event.add('synota:tier_3_ores', 'terramity:deepslate_iridescent_ore')
})
