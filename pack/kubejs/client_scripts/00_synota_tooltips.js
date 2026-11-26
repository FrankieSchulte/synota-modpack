// priority: 100
// Clean Tier & Progression tooltips for JEI and Inventory clarity

ItemEvents.tooltip(event => {
  const addTierNote = (items, colorFn, text) => {
    items.forEach(id => {
      event.add(id, colorFn(text))
    })
  }

  addTierNote(
    [
      'shippingbin:shipping_bin',
      'bountiful:bountyboard',
      'farmersdelight:cooking_pot',
    ],
    t => Text.green(t),
    '★ Tier 0: Primitive Homestead — Core Economy & Survival'
  )

  addTierNote(
    [
      'tconstruct:seared_melter',
      'tconstruct:smeltery_controller',
      'thermal:bronze_ingot',
      'thermal:copper_gear',
    ],
    t => Text.yellow(t),
    '⚙ Tier 1 Tech Branch: Foundry & Flux (Requires Tier 1: Frontier)'
  )

  addTierNote(
    [
      'irons_spellbooks:scroll_forge',
      'irons_spellbooks:inscription_table',
      'irons_spellbooks:copper_spell_book',
      'ars_nouveau:novice_spell_book',
      'ars_nouveau:imbuement_chamber',
      'ars_nouveau:enchanting_apparatus',
    ],
    t => Text.lightPurple(t),
    '✦ Tier 1 Magic Branch: Apprentice Arcana (Requires Tier 1: Frontier)'
  )

  addTierNote(
    [
      'waystones:waystone',
      'minecraft:iron_pickaxe',
      'minecraft:iron_sword',
    ],
    t => Text.aqua(t),
    '◆ Unlocks at Tier 1: The Frontier & Forges'
  )

  addTierNote(
    [
      'minecraft:diamond_pickaxe',
      'minecraft:diamond_sword',
      'minecraft:diamond_chestplate',
    ],
    t => Text.gold(t),
    '⚔ Unlocks at Tier 2: Sky & Steel (Defeat a Frontier Guardian)'
  )
})
