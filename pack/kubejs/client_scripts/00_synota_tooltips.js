// priority: 100
// Clean Tier, Progression & Terraria-Scale Coin tooltips for JEI and Inventory clarity

ItemEvents.tooltip(function (event) {
  var addNote = function (items, colorFn, text) {
    items.forEach(function (id) {
      event.add(id, colorFn(text))
    })
  }

  addNote(
    [
      'lightmanscurrency:coin_copper',
      'lightmanscurrency:coin_iron',
      'lightmanscurrency:coin_gold',
      'lightmanscurrency:coin_emerald',
    ],
    function (t) { return Text.gray(t) },
    '100 Copper = 1 Silver · 100 Silver = 1 Gold · 100 Gold = 1 Platinum (Auto-Converts!)'
  )

  addNote(
    [
      'shippingbin:shipping_bin',
      'bountiful:bountyboard',
      'farmersdelight:cooking_pot',
    ],
    function (t) { return Text.green(t) },
    '★ Tier 0: Primitive Homestead — Core Economy & Survival'
  )

  addNote(
    [
      'tconstruct:seared_melter',
      'tconstruct:smeltery_controller',
      'thermal:bronze_ingot',
      'thermal:copper_gear',
    ],
    function (t) { return Text.yellow(t) },
    '⚙ Tier 1 Tech Branch: Foundry & Flux (Requires Tier 1: Frontier)'
  )

  addNote(
    [
      'irons_spellbooks:scroll_forge',
      'irons_spellbooks:inscription_table',
      'irons_spellbooks:copper_spell_book',
      'ars_nouveau:novice_spell_book',
      'ars_nouveau:imbuement_chamber',
      'ars_nouveau:enchanting_apparatus',
    ],
    function (t) { return Text.lightPurple(t) },
    '✦ Tier 1 Magic Branch: Apprentice Arcana (Requires Tier 1: Frontier)'
  )

  addNote(
    [
      'waystones:waystone',
      'minecraft:iron_pickaxe',
      'minecraft:iron_sword',
    ],
    function (t) { return Text.aqua(t) },
    '◆ Unlocks at Tier 1: The Frontier & Forges'
  )

  addNote(
    [
      'minecraft:diamond_pickaxe',
      'minecraft:diamond_sword',
      'minecraft:diamond_chestplate',
    ],
    function (t) { return Text.gold(t) },
    '⚔ Unlocks at Tier 2: Sky & Steel (Defeat a Frontier Guardian)'
  )
})
