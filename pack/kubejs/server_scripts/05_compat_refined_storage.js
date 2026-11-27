// priority: 670
// Refined Storage + Addons + Ender IO Integration (Refined Storage Only / Zero AE2)
// 1. Removes AE2 ME Conduit recipes from Ender IO (Zero AE2 rule).
// 2. Unifies Silicon smelting & tagging to canonical refinedstorage:silicon.
// 3. Re-balances RSInfinityBooster Infinity Card (late Tier 3) and Dimension Card (Tier 4 End).

ServerEvents.recipes(function (event) {
  // Zero AE2 cleanliness: remove Ender IO AE2 ME conduits (Refined Storage Conduit remains active!)
  event.remove({ output: 'enderio:me_conduit' })
  event.remove({ output: 'enderio:dense_me_conduit' })

  // Fallback shapeless bridge if any loot/machine yields Ender IO silicon
  event.shapeless('refinedstorage:silicon', [
    'enderio:silicon',
  ]).id('synota:compat/unify_enderio_silicon_to_rs')

  // Late Tier 3 Infinity Range Booster (requires Ender IO + Industrial Foregoing + Nether Star)
  event.remove({ output: 'rsinfinitybooster:infinity_card' })
  event.shaped('rsinfinitybooster:infinity_card', [
    'VRV',
    'PSP',
    'NNN',
  ], {
    V: 'enderio:vibrant_alloy_ingot',
    R: 'refinedstorage:range_upgrade',
    P: 'industrialforegoing:pink_slime_ingot',
    S: 'minecraft:nether_star',
    N: 'minecraft:netherite_ingot',
  }).id('synota:compat/rs_infinity_card_tier3')

  // Tier 4 Cross-Dimensional Card (requires End Dragon Breath, Shulker Shell, End Steel, Enderium)
  event.remove({ output: 'rsinfinitybooster:dimension_card' })
  event.shaped('rsinfinitybooster:dimension_card', [
    'ISI',
    'DND',
    'IEI',
  ], {
    I: 'rsinfinitybooster:infinity_card',
    S: 'minecraft:shulker_shell',
    D: 'minecraft:dragon_breath',
    N: 'minecraft:nether_star',
    E: 'enderio:end_steel_ingot',
  }).id('synota:compat/rs_dimension_card_tier4')
})
