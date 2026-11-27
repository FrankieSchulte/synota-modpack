// priority: 655
// Wave 2 Integration: Hands-On Delight x Aether Delight x My Nether's Delight x Naturalist
// + Serene Seasons x Terralith biome compatibility tags.

ServerEvents.tags('item', function (event) {
  // 1. Hands-On Delight 3D cooking animation tags for Aether Delight & Naturalist
  //    (My Nether's Delight's nether_stove & recipes are already supported natively by Hands-On Delight!)
  event.add('handson_delight:tossed', [
    'aetherdelight:goldenleaf_salad',
    'aetherdelight:luxbuds_salad',
    'aetherdelight:strange_root_salad',
  ])

  event.add('handson_delight:poured', [
    'aetherdelight:ambrosia_dew',
    'aetherdelight:aetherflower_tea',
    'aetherdelight:swet_syrup',
  ])

  event.add('handson_delight:cracked', [
    'naturalist:duck_egg',
  ])

  // 2. Naturalist culinary tag harmonization with Farmer's Delight & #synota:hearty_meals
  event.add('forge:eggs', [
    'naturalist:duck_egg',
  ])

  event.add('synota:hearty_meals', [
    'naturalist:cooked_venison',
    'naturalist:cooked_mammoth_meat',
    'naturalist:cooked_crab_meat',
    'naturalist:cooked_duck',
  ])
})

ServerEvents.tags('worldgen/biome', function (event) {
  // Serene Seasons x Terralith: map hot/arid/jungle Overworld biomes into Wet/Dry tropical seasons
  // and keep cave biomes excluded from seasonal surface shifts.
  event.add('sereneseasons:tropical_biomes', [
    '#forge:is_desert',
    '#forge:is_savanna',
    '#forge:is_jungle',
  ])

  event.add('sereneseasons:blacklisted_biomes', [
    '#forge:is_cave',
  ])
})
