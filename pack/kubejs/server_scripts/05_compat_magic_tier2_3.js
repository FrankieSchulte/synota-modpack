// priority: 660
// Phase 3 Magic T2-T3, Dimensional Food & Early Magitech Synergy Bridges
// Covers: Aether Delight, My Nether's Delight, Botania, Occultism, Malum, Forbidden & Arcanus, Magitech Hybrid Bridges

ServerEvents.tags('item', function (event) {
  // Expand #synota:hearty_meals with curated Phase 3 Aether & Nether Delight meals
  event.add('synota:hearty_meals', [
    'aetherdelight:quail_stew',
    'aetherdelight:goldenleaf_salad',
    'aetherdelight:luxbuds_salad',
    'aetherdelight:cooked_aerfillet',
    'mynethersdelight:crimson_stroganoff',
    'mynethersdelight:fried_hoglin_chop',
    'mynethersdelight:chilidog',
    'mynethersdelight:plate_of_cold_striderloaf',
  ])
})

ServerEvents.recipes(function (event) {
  // 1. Occultism Silver fallback conversion -> canonical Thermal Silver (in case loot yields Occultism silver)
  event.shapeless('thermal:silver_ingot', ['occultism:silver_ingot'])
    .id('synota:compat/occultism_silver_ingot_to_thermal')
  event.shapeless('thermal:silver_nugget', ['occultism:silver_nugget'])
    .id('synota:compat/occultism_silver_nugget_to_thermal')
  event.shapeless('thermal:raw_silver', ['occultism:raw_silver'])
    .id('synota:compat/occultism_raw_silver_to_thermal')

  // 2. Forbidden & Arcanus Anti-Skip: Gate Orb of Temporary Flight behind Tier 3 Nether/Arcane components
  event.remove({ output: 'forbidden_arcanus:orb_of_temporary_flight' })
  event.shaped('forbidden_arcanus:orb_of_temporary_flight', [
    'DAD',
    'PBP',
    'DGD',
  ], {
    D: 'forbidden_arcanus:deorum_ingot',
    A: 'forbidden_arcanus:arcane_crystal',
    P: 'minecraft:phantom_membrane',
    B: 'minecraft:blaze_rod',
    G: 'minecraft:ghast_tear',
  }).id('synota:compat/fa_orb_of_temporary_flight_tier3')

  // 3. Optional Early Magitech Synergy Bridge (Tier 2 Tech + Magic hybrid efficiency!)
  //    Botania Manasteel + Thermal Invar + Ars Source Gem -> Signalum Ingot shortcut
  event.shapeless(Item.of('thermal:signalum_ingot', 2), [
    'botania:manasteel_ingot',
    '#forge:ingots/invar',
    'ars_nouveau:source_gem',
    'minecraft:redstone',
  ]).id('synota:compat/magitech_early_signalum_bridge')

  // 4. Mid-Game Magitech Synergy Bridge (Tier 3 Tech + Magic hybrid efficiency!)
  //    Botania Mana Pearl + Ender IO Grains of Infinity + Ars Source Gem -> Vibrant Alloy shortcut
  event.shapeless(Item.of('enderio:vibrant_alloy_ingot', 2), [
    'botania:mana_pearl',
    'enderio:grains_of_infinity',
    'ars_nouveau:source_gem',
    'enderio:energetic_alloy_ingot',
  ]).id('synota:compat/magitech_mid_vibrant_bridge')
})
