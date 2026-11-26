// priority: 600
// LootJS curation:
// 1. Remove random Epic Fight Skill Books from generic loot chests so they are earned via
//    Quests, Frontier Bosses, and the Frontier Guild Market.
// 2. Frontier Guardian Bosses drop Trophy, Silver Coins & signature Epic Fight Skill Book
//    (Questbook handles the one-time Mastery Tomes, Gold Coin & +1 Curios Slot to avoid duplicate rewards!).

LootJS.modifiers(function (event) {
  event
    .addLootTypeModifier(LootType.CHEST)
    .removeLoot('epicfight:skillbook')

  var bossDrops = [
    {
      entity: 'mowziesmobs:ferrous_wroughtnaut',
      skill: 'epicfight:parrying',
      silverCoins: 25,
    },
    {
      entity: 'mowziesmobs:frostmaw',
      skill: 'epicfight:step',
      silverCoins: 25,
    },
    {
      entity: 'mowziesmobs:umvuthi',
      skill: 'epicfight:stamina_pillager',
      silverCoins: 30,
    },
    {
      entity: 'bosses_of_mass_destruction:void_blossom',
      skill: 'epicfight:endurance',
      silverCoins: 30,
    },
  ]

  bossDrops.forEach(function (entry) {
    event
      .addEntityLootModifier(entry.entity)
      .addLoot(
        LootEntry.of('synota:frontier_boss_trophy'),
        LootEntry.of('lightmanscurrency:coin_iron', entry.silverCoins),
        LootEntry.of(Item.of('epicfight:skillbook', '{skill:"' + entry.skill + '"}'))
      )
  })
})
