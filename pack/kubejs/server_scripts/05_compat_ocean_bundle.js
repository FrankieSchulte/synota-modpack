// priority: 740
// ScrubNub Synota's Suite — Ocean & Coastal Bundle Integration, Balance & Unification
// Covers: Hybrid Aquatic, Tide 2, Crabber's Delight, Ocean's Delight, [Let's Do] Beachparty,
// Small Ships, and Do a Barrel Roll.
// NeoForge 1.21.1 / KubeJS 2101.7 / AStages 2.5.3 / LootJS 3.7.0
// Strict Rhino ES5 var/function discipline (never const, let, or arrow functions).

var OCEAN_T1_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T1
var OCEAN_T1_DESC = 'Tier 1: The Frontier & Forges'

var OCEAN_T2_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T2
var OCEAN_T2_DESC = 'Tier 2: Sky & Steel (Defeat a Frontier Guardian Boss)'

var OCEAN_T3_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T3
var OCEAN_T3_DESC = 'Tier 3: Scorched Depths (Defeat the Aether Sun Spirit)'

var OCEAN_T4_STAGE = global.synota.SYNOTA_STAGES.TEAM_TIERS.T4
var OCEAN_T4_DESC = 'Tier 4: Void & Mastery (Conquer a Tier 3 Nether Lord)'

// =========================================================================
// 1. GEAR, ARMOR & FISHING ROD TIER GATING (SOFT-LOOT RULES)
//    Base Copper Diving Suit, Seashell/Coral iron-tier gear, Turtle Chestplate,
//    Small Ships, Beachparty wearables, and early Tide rods remain Tier 0.
// =========================================================================
global.synota.synotaRestrictArmorSoftLoot('synota/ocean_t1_armor', OCEAN_T1_STAGE, OCEAN_T1_DESC, [
  'hybrid_aquatic:glowing_diving_helmet',
  'hybrid_aquatic:glowing_diving_suit',
  'hybrid_aquatic:glowing_diving_leggings',
  'hybrid_aquatic:glowing_diving_boots',
])

global.synota.synotaRestrictItemsSoftLoot('synota/ocean_t1_gear', OCEAN_T1_STAGE, OCEAN_T1_DESC, [
  'hybrid_aquatic:karkinos_claw',
  'tide:golden_fishing_rod',
  'tide:crystal_fishing_rod',
  'tide:midas_fishing_rod',
])

// Reinforced Diving armor gives 18 defense + high knockback resistance (near-Diamond),
// craftable via Black Pearls from Overworld Giant Clams — gate to Tier 2.
global.synota.synotaRestrictArmorSoftLoot('synota/ocean_t2_armor', OCEAN_T2_STAGE, OCEAN_T2_DESC, [
  'hybrid_aquatic:reinforced_diving_helmet',
  'hybrid_aquatic:reinforced_diving_suit',
  'hybrid_aquatic:reinforced_diving_leggings',
  'hybrid_aquatic:reinforced_diving_boots',
])

global.synota.synotaRestrictItemsSoftLoot('synota/ocean_t2_gear', OCEAN_T2_STAGE, OCEAN_T2_DESC, [
  'tide:diamond_fishing_rod',
  'tide:echo_fishing_rod',
  'tide:enchanted_pocket_watch',
])

global.synota.synotaRestrictItemsSoftLoot('synota/ocean_t3_gear', OCEAN_T3_STAGE, OCEAN_T3_DESC, [
  'tide:netherite_fishing_rod',
  'tide:blazing_fishing_rod',
])

global.synota.synotaRestrictArmorSoftLoot('synota/ocean_t4_armor', OCEAN_T4_STAGE, OCEAN_T4_DESC, [
  'tide:dragonfin_boots',
])

// =========================================================================
// 2. LOOT TABLE PROGRESSION SANITIZER (PREVENT DAY-1 TIER SKIPS)
// =========================================================================
function synotaSwapOceanLoot(loot, swapMap) {
  if (!loot) return
  var toRemove = {}
  var toAdd = []
  var sz = loot.size()
  for (var i = 0; i < sz; i++) {
    var stack = loot.get(i)
    if (!stack || stack.isEmpty()) continue
    var id = String(stack.id)
    var spec = swapMap[id]
    if (spec) {
      toRemove[id] = true
      if (spec.item) {
        toAdd.push(Item.of(spec.item, spec.count || 1))
      }
      if (spec.bonusItem) {
        toAdd.push(Item.of(spec.bonusItem, spec.bonusCount || 1))
      }
    }
  }
  for (var remId in toRemove) {
    if (toRemove[remId] === true) {
      loot.remove(remId)
    }
  }
  for (var j = 0; j < toAdd.length; j++) {
    loot.addItem(toAdd[j])
  }
}

LootJS.modifiers(function (event) {
  // Beachparty Seashells: prevent Day-1 beachcombing for Diamonds & Gold Ingots
  event
    .addTableModifier('beachparty:gameplay/seashell')
    .customAction(function (context, loot) {
      synotaSwapOceanLoot(loot, {
        'minecraft:diamond': { item: 'lightmanscurrency:coin_copper', count: 4 },
        'minecraft:gold_ingot': { item: 'lightmanscurrency:coin_copper', count: 2 },
      })
    })

  // Hybrid Aquatic Ocean Crates (all 9 wood types): keep hooks & diving templates,
  // downgrade early Diamond/Gold/Iron bulk drops to Copper coins & Copper ingots
  event
    .addTableModifier(/^hybrid_aquatic:gameplay\/.*_crate_treasure$/)
    .customAction(function (context, loot) {
      synotaSwapOceanLoot(loot, {
        'minecraft:diamond': { item: 'lightmanscurrency:coin_copper', count: 6 },
        'minecraft:gold_ingot': { item: 'lightmanscurrency:coin_copper', count: 3 },
        'minecraft:iron_ingot': { item: 'minecraft:copper_ingot', count: 3 },
      })
    })

  // Tide 2 Surface Saltwater Crates: keep coastal supplies & iron nuggets, trim early ingots
  event
    .addTableModifier('tide:chests/crates/surface_saltwater')
    .customAction(function (context, loot) {
      synotaSwapOceanLoot(loot, {
        'minecraft:gold_ingot': { item: 'lightmanscurrency:coin_copper', count: 3 },
        'minecraft:iron_ingot': { item: 'minecraft:iron_nugget', count: 4 },
      })
    })

  // Tide 2 Deep / Lava Crates & Desert Well fishing: no Day-1 Diamond farming
  event
    .addTableModifier(/^tide:(chests\/crates\/(deep|deep_lava|underground_lava)|gameplay\/fishing\/desert_well)$/)
    .customAction(function (context, loot) {
      synotaSwapOceanLoot(loot, {
        'minecraft:diamond': { item: 'lightmanscurrency:coin_copper', count: 8 },
      })
    })

  // Tide 2 Village & Gold Bonus Fishing: strip free Totems of Undying & Enchanted Golden Apples
  event
    .addTableModifier(/^tide:gameplay\/fishing\/bonus_(gold|village)$/)
    .customAction(function (context, loot) {
      synotaSwapOceanLoot(loot, {
        'minecraft:totem_of_undying': { item: 'lightmanscurrency:coin_copper', count: 8 },
        'minecraft:enchanted_golden_apple': { item: 'minecraft:golden_apple', count: 1 },
      })
    })

  // Tide 2 Nether Crates & Treasure Fishing: keep Nether crafting materials & rewards,
  // replace AFK-fishable Ancient Debris / Netherite Scrap with Silver Coins
  event
    .addTableModifier(/^tide:(chests\/crates\/nether|gameplay\/fishing\/treasure_nether)$/)
    .customAction(function (context, loot) {
      synotaSwapOceanLoot(loot, {
        'minecraft:ancient_debris': { item: 'lightmanscurrency:coin_iron', count: 6 },
        'minecraft:netherite_scrap': { item: 'lightmanscurrency:coin_iron', count: 6 },
      })
    })

  // Tide 2 End Crates: keep Shulker Shells & Chorus loot, remove free Elytra fishing skip
  event
    .addTableModifier('tide:chests/crates/end')
    .customAction(function (context, loot) {
      synotaSwapOceanLoot(loot, {
        'minecraft:elytra': {
          item: 'lightmanscurrency:coin_iron',
          count: 12,
          bonusItem: 'minecraft:shulker_shell',
          bonusCount: 1,
        },
      })
    })
})

// =========================================================================
// 3. TIER 1 OCEAN MINIBOSS LOOT (HYBRID AQUATIC KARKINOS)
//    Pairs with CoopBossLootHandler (co-op share + 25% Reroll Token).
// =========================================================================
LootJS.lootTables(function (event) {
  var karkinosTable = event.getEntityTable('hybrid_aquatic:karkinos')
  if (karkinosTable) {
    karkinosTable.createPool(function (pool) {
      pool.addEntry(LootEntry.of(Item.of('lightmanscurrency:coin_iron', 20)))
    })
  }
})

// =========================================================================
// 4. CROSS-MOD TAG & RECIPE UNIFICATION
//    Ensures every Crabber's Delight recipe works seamlessly with Beachparty
//    Palm Trees/Coconuts/Seashells, Hybrid Aquatic Seafood/Pearls, and Ocean's Delight.
// =========================================================================
ServerEvents.tags('item', function (event) {
  // Beachparty Palm Logs -> Crabber's Delight Palm Planks & Palm Furniture
  event.add('crabbersdelight:palm_logs', [
    'beachparty:palm_log',
    'beachparty:stripped_palm_log',
    'beachparty:palm_wood',
    'beachparty:stripped_palm_wood',
  ])

  // Hybrid Aquatic Crustaceans -> Crabber's Delight Raw Seafood tag
  event.add('crabbersdelight:raw_seafood', [
    'hybrid_aquatic:raw_crab',
    'hybrid_aquatic:raw_shrimp',
    'hybrid_aquatic:raw_lobster',
  ])

  // Ocean's Delight Tentacles -> Crabber's Delight Raw Squid tag
  event.add('crabbersdelight:raw_squid', 'oceansdelight:tentacles')

  // Unify Pearls across Hybrid Aquatic & Crabber's Delight
  event.add('c:gems/pearl', [
    'hybrid_aquatic:pearl',
    'crabbersdelight:pearl',
  ])
})

ServerEvents.recipes(function (event) {
  // Coconut & Palm bridges (Beachparty <-> Crabber's Delight)
  event.shapeless('crabbersdelight:coconut', ['beachparty:coconut'])
    .id('synota:ocean/bp_to_cd_coconut')
  event.shapeless('beachparty:coconut', ['crabbersdelight:coconut'])
    .id('synota:ocean/cd_to_bp_coconut')
  event.shapeless('crabbersdelight:coconut_halve', ['beachparty:coconut_open'])
    .id('synota:ocean/bp_open_to_cd_coconut_halve')
  event.shapeless('crabbersdelight:palm_sapling', ['beachparty:palm_sprout'])
    .id('synota:ocean/bp_to_cd_palm_sapling')

  // Seashell bridge (Beachparty Seashell -> Crabber's Delight decorative Seashells)
  event.shapeless('2x crabbersdelight:seashells', ['beachparty:seashell'])
    .id('synota:ocean/bp_to_cd_seashells')

  // Crustacean & Pearl bridges (Hybrid Aquatic <-> Crabber's Delight)
  event.shapeless('crabbersdelight:crab', ['hybrid_aquatic:raw_crab'])
    .id('synota:ocean/ha_to_cd_crab')
  event.shapeless('crabbersdelight:shrimp', ['hybrid_aquatic:raw_shrimp'])
    .id('synota:ocean/ha_to_cd_shrimp')
  event.shapeless('crabbersdelight:clawster', ['hybrid_aquatic:raw_lobster'])
    .id('synota:ocean/ha_to_cd_clawster')
  event.shapeless('crabbersdelight:pearl', ['hybrid_aquatic:pearl'])
    .id('synota:ocean/ha_to_cd_pearl')
  event.shapeless('hybrid_aquatic:pearl', ['crabbersdelight:pearl'])
    .id('synota:ocean/cd_to_ha_pearl')
})
