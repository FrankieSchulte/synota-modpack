// priority: 665
// Phase 3 Tech T2-T3 Cross-Mod Synergy & Anti-Skip Balance
// Covers: Thermal Series, Mob Grinding Utils, Industrial Foregoing, Hostile Neural Networks, Productive Bees, Pipez, LaserIO

ServerEvents.recipes(function (event) {
  // 1. Thermal <-> Industrial Foregoing Rubber/Plastic Bridge
  event.smelting('industrialforegoing:plastic', 'thermal:rubber', 0.35)
    .id('synota:compat/smelt_thermal_rubber_to_plastic')
  event.smelting('thermal:cured_rubber', 'industrialforegoing:dryrubber', 0.35)
    .id('synota:compat/smelt_if_dryrubber_to_cured_rubber')

  // 2. Productive Bees Low-TPS QoL: Clean Tier 3 Simulation Upgrade recipe encouraging lag-free simulated hives
  event.shaped('productivebees:upgrade_simulator', [
    'IGI',
    'RHR',
    'IGI',
  ], {
    I: '#forge:ingots/invar',
    G: '#forge:glass',
    R: 'minecraft:redstone',
    H: 'productivebees:honey_treat',
  }).id('synota:compat/productivebees_simulator_upgrade_bridge')

  // 3. Mob Grinding Utils: Anchor Mob Masher cleanly in Tier 2 Tech (Invar + Iron Gear + Diamond Sword)
  event.remove({ output: 'mob_grinding_utils:saw' })
  event.shaped('mob_grinding_utils:saw', [
    'IDI',
    'SFS',
    'IGI',
  ], {
    I: '#forge:ingots/invar',
    D: 'minecraft:diamond',
    S: 'minecraft:diamond_sword',
    F: 'thermal:machine_frame',
    G: '#forge:gears/iron',
  }).id('synota:compat/mgu_mob_masher_tier2')

  // 4. Hostile Neural Networks: Anchor Simulation Chamber, Loot Fabricator & Prediction Matrix cleanly in Tier 3 Tech
  event.remove({ output: 'hostilenetworks:sim_chamber' })
  event.shaped('hostilenetworks:sim_chamber', [
    'DGD',
    'PMP',
    'SRS',
  ], {
    D: 'enderio:dark_steel_ingot',
    G: '#forge:glass_panes',
    P: 'industrialforegoing:plastic',
    M: 'thermal:machine_frame',
    S: 'thermal:signalum_ingot',
    R: 'refinedstorage:basic_processor',
  }).id('synota:compat/hnn_sim_chamber_tier3')

  event.remove({ output: 'hostilenetworks:loot_fabricator' })
  event.shaped('hostilenetworks:loot_fabricator', [
    'DND',
    'PMP',
    'SRS',
  ], {
    D: 'enderio:dark_steel_ingot',
    N: 'minecraft:nether_brick',
    P: 'industrialforegoing:plastic',
    M: 'thermal:machine_frame',
    S: 'thermal:signalum_ingot',
    R: 'refinedstorage:improved_processor',
  }).id('synota:compat/hnn_loot_fabricator_tier3')

  event.remove({ output: 'hostilenetworks:prediction_matrix' })
  event.shaped(Item.of('hostilenetworks:prediction_matrix', 16), [
    'PG ',
    'GCG',
    ' GP',
  ], {
    P: 'industrialforegoing:plastic',
    G: '#forge:glass_panes',
    C: 'enderio:conductive_alloy_ingot',
  }).id('synota:compat/hnn_prediction_matrix_tier3')
})
