// priority: 600
// LootJS curation:
// 1. Remove random Epic Fight Skill Books from generic loot chests so they are earned via
//    Quests, Frontier Bosses, and the Frontier Guild Market.
// 2. Guarantee Frontier Guardian Bosses drop Trophies, Mastery Tomes, Gold Coins & curated Skill Books!

LootJS.modifiers(event => {
  // Strip random Epic Fight skill books from generic world chests
  event
    .addLootTypeModifier(LootType.CHEST)
    .removeLoot('epicfight:skillbook')

  // Tier 1 Frontier Bosses — guaranteed milestone rewards + signature Epic Fight Skill Book
  const bossDrops = [
    {
      entity: 'mowziesmobs:ferrous_wroughtnaut',
      skill: 'epicfight:parrying',
      goldCoins: 4,
    },
    {
      entity: 'mowziesmobs:frostmaw',
      skill: 'epicfight:step',
      goldCoins: 4,
    },
    {
      entity: 'mowziesmobs:umvuthi',
      skill: 'epicfight:stamina_pillager',
      goldCoins: 5,
    },
    {
      entity: 'bosses_of_mass_destruction:void_blossom',
      skill: 'epicfight:endurance',
      goldCoins: 5,
    },
  ]

  bossDrops.forEach(entry => {
    event
      .addEntityLootModifier(entry.entity)
      .addLoot(
        LootEntry.of('synota:frontier_boss_trophy'),
        LootEntry.of('synota:skill_tome_minor'),
        LootEntry.of('lightmanscurrency:coin_gold', entry.goldCoins),
        LootEntry.of(Item.of('epicfight:skillbook', '{skill:"' + entry.skill + '"}'))
      )
  })
})
