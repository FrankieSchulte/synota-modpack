// priority: 600
// LootJS 3.7 curation (NeoForge 1.21.1 / KubeJS 2101.7 — strict ES5 var-only):
// 1. Remove random Epic Fight Skill Books from generic loot chests so they are earned via
//    Quests, Frontier Bosses, and the Frontier Guild Market.
// 2. Frontier Guardian Bosses drop Trophy, Silver Coins & signature Epic Fight Skill Book
//    (each in its own LootPool so all 3 drop together 100% of the time).
//    Questbook handles the one-time Mastery Tomes, Gold Coin & +1 Curios Slot to avoid duplicate rewards.

LootJS.modifiers(function (event) {
  event
    .addTableModifier(LootType.CHEST)
    .removeLoot('epicfight:skillbook')
})

function synotaAddBossDropPools(event, entityId, stacks) {
  var table = null
  try {
    table = event.getEntityTable(entityId)
  } catch (err) {
    // Some modded bosses (e.g. Obsidilith / mounted Lord Pumpkinhead) drop via custom chests or alternate tables
    return
  }
  if (!table) return
  for (var i = 0; i < stacks.length; i++) {
    var st = stacks[i]
    table.createPool(function (pool) {
      pool.addEntry(LootEntry.of(st))
    })
  }
}

global.synota.synotaAddBossDropPools = synotaAddBossDropPools

LootJS.lootTables(function (event) {
  var bossDrops = [
    {
      entity: 'mowziesmobs:ferrous_wroughtnaut',
      skill: 'epicfight:parrying',
      silverCoins: 25,
      trophy: true,
    },
    {
      entity: 'mowziesmobs:frostmaw',
      skill: 'epicfight:step',
      silverCoins: 25,
      trophy: true,
    },
    {
      entity: 'mowziesmobs:umvuthi',
      skill: 'epicfight:stamina_pillager',
      silverCoins: 30,
      trophy: true,
    },
    {
      entity: 'bosses_of_mass_destruction:void_blossom',
      skill: 'epicfight:endurance',
      silverCoins: 30,
      trophy: true,
    },
    {
      entity: 'mowziesmobs:sculptor',
      skill: 'epicfight:rushing_tempo',
      silverCoins: 25,
      trophy: false,
    },
  ]

  for (var i = 0; i < bossDrops.length; i++) {
    var entry = bossDrops[i]
    var drops = [
      Item.of('lightmanscurrency:coin_iron', entry.silverCoins),
      Item.of('epicfight:skillbook[epicfight:skill="' + entry.skill + '"]'),
    ]
    if (entry.trophy) {
      drops.unshift(Item.of('synota:frontier_boss_trophy'))
    }
    synotaAddBossDropPools(event, entry.entity, drops)
  }
})
