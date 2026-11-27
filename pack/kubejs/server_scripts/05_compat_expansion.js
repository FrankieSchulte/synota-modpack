// priority: 640
// Expansion Integration: Blood Magic, Ars Elemental, Hexerei, End's Delight, Deep Aether,
// The Aether: Redux, Deeper and Darker, Supplementaries, Chipped & Explorer's Compass.

ServerEvents.tags('block', function (event) {
  // Prevent Blood Magic Teleposers & Mekanism Cardboard Boxes from relocating spawners,
  // boss altars, ritual centerpieces, economy blocks, or Waystones.
  var protectedBlocks = [
    'minecraft:spawner',
    'waystones:waystone',
    'shippingbin:shipping_bin',
    'bountiful:bountyboard',
    'aether:sun_altar',
    'bloodmagic:altar',
    'hexerei:mixing_cauldron',
    'forbidden_arcanus:hephaestus_forge',
    'malum:spirit_altar',
    'occultism:golden_sacrificial_bowl',
    'cataclysm:altar_of_abyss',
    'cataclysm:altar_of_amethyst',
    'cataclysm:altar_of_fire',
    'cataclysm:altar_of_void',
    'cataclysm:boss_respawner',
    'cataclysm:cursed_tombstone',
  ]

  event.add('bloodmagic:telepose_blacklist', protectedBlocks)
  event.add('mekanism:cardboard_blacklist', [
    'bloodmagic:altar',
    'hexerei:mixing_cauldron',
  ])
})

ServerEvents.tags('item', function (event) {
  // 1. Expand #synota:hearty_meals with End's Delight, Deep Aether & Aether Redux meals
  event.add('synota:hearty_meals', [
    'ends_delight:dragon_meat_stew',
    'ends_delight:dragon_leg_with_sauce',
    'ends_delight:grilled_shulker',
    'ends_delight:shulker_soup',
    'ends_delight:ender_noodle',
    'ends_delight:ender_bamboo_rice',
    'ends_delight:end_mixed_salad',
    'ends_delight:roasted_dragon_steak',
    'deep_aether:cooked_quail',
    'aether_redux:mouse_ear_soup',
    'aether_redux:blueberry_pie',
    'aether_redux:enchanted_blueberry_pie',
  ])

  // 2. Hands-On Delight 3D cooking animation tags for End's Delight & Deep Aether
  //    (ends_delight:end_stove is already supported natively by Hands-On Delight!)
  event.add('handson_delight:poured', [
    'ends_delight:chorus_flower_tea',
    'ends_delight:chorus_fruit_milk_tea',
    'ends_delight:chorus_fruit_wine',
    'ends_delight:bubble_tea',
    'ends_delight:dragon_breath_soda',
    'ends_delight:chorus_sauce',
    'ends_delight:liquid_dragon_egg',
  ])

  event.add('handson_delight:tossed', [
    'ends_delight:end_mixed_salad',
    'ends_delight:assorted_salad',
  ])

  event.add('handson_delight:cracked', [
    'deep_aether:quail_egg',
  ])

  event.add('forge:eggs', [
    'deep_aether:quail_egg',
  ])
})

ServerEvents.recipes(function (event) {
  // 1. Balanced Tier 1-2 Frontier Explorer's Compass (prevents trivial Day-0 dungeon hunting)
  event.remove({ output: 'explorerscompass:explorerscompass' })
  event.shaped('explorerscompass:explorerscompass', [
    'SAS',
    'ECE',
    'BSB',
  ], {
    S: '#forge:ingots/silver',
    A: 'minecraft:amethyst_shard',
    E: 'minecraft:ender_pearl',
    C: 'minecraft:compass',
    B: 'minecraft:cracked_stone_bricks',
  }).id('synota:compat/balanced_explorers_compass')

  // 2. Alternate Tier 4 Magic Proof via Blood Magic + Ars Elemental + Botania + Iron's Spells
  //    (Gives dedicated Blood Magic / Ars Elemental Archmages a second native route to Magic IV!)
  var synotaHasItem = function (id) {
    try {
      var stack = Item.of(id)
      return stack && !stack.isEmpty()
    } catch (e) {
      return false
    }
  }

  if (synotaHasItem('synota:magic_proof_t4')) {
    event.shaped('synota:magic_proof_t4', [
      'GBG',
      'LML',
      'IHI',
    ], {
      G: 'botania:gaia_ingot',
      B: 'bloodmagic:etherealslate',
      L: 'botania:life_essence',
      M: 'ars_elemental:mark_of_mastery',
      I: 'irons_spellbooks:arcane_ingot',
      H: 'bloodmagic:ingot_hellforged',
    }).id('synota:crafting/magic_proof_t4_blood_elemental_alt')
  }
})
