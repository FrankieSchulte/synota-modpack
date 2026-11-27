// priority: 650
// Agent 3 (Skill Tree, Economy & Loot) — Tier 0-3 Loot Balance
// 1. Removes random Epic Fight / Weapons of Miracles skillbook drops from generic non-boss mobs
//    so Combat Manuals remain curated rewards from Quests, Frontier Bosses (04_loot_and_bosses.js),
//    and the Frontier Guild Market.
// 2. Injects light Terraria 100:1 Coin drops into dungeon chests and player-killed hostile mobs
//    (killedByPlayer prevents passive fall/lava farm coin printing).
// NOTE: Uses `var` strictly (KubeJS 2001.6.5 / Rhino rule — never `const` or `let` in callbacks).

LootJS.modifiers(function (event) {
  var genericSkillbookMobs = [
    'minecraft:zombie',
    'minecraft:husk',
    'minecraft:drowned',
    'minecraft:zombie_villager',
    'minecraft:skeleton',
    'minecraft:stray',
    'minecraft:wither_skeleton',
    'minecraft:creeper',
    'minecraft:spider',
    'minecraft:cave_spider',
    'minecraft:enderman',
    'minecraft:witch',
    'minecraft:pillager',
    'minecraft:vindicator',
    'minecraft:evoker',
    'minecraft:ravager',
    'minecraft:piglin',
    'minecraft:piglin_brute',
    'minecraft:zombified_piglin',
    'minecraft:ghast',
    'minecraft:blaze',
    'minecraft:shulker',
    'minecraft:phantom',
    'minecraft:hoglin',
    'minecraft:zoglin',
    'minecraft:guardian',
    'minecraft:elder_guardian',
  ]

  genericSkillbookMobs.forEach(function (mobId) {
    event
      .addEntityLootModifier(mobId)
      .removeLoot('epicfight:skillbook')
  })

  // Standard hostile mobs: light Copper Coin pocket change on player kill
  var standardMobs = [
    'minecraft:zombie',
    'minecraft:husk',
    'minecraft:drowned',
    'minecraft:skeleton',
    'minecraft:stray',
    'minecraft:creeper',
    'minecraft:spider',
    'minecraft:cave_spider',
    'minecraft:phantom',
    'minecraft:pillager',
    'minecraft:zombified_piglin',
  ]

  standardMobs.forEach(function (mobId) {
    event
      .addEntityLootModifier(mobId)
      .killedByPlayer()
      .randomChance(0.25)
      .addWeightedLoot([1, 4], [
        Item.of('lightmanscurrency:coin_copper').weight(1),
      ])
  })

  // Tough / Nether / Deep mobs: modest Copper pouches on player kill
  var toughMobs = [
    'minecraft:enderman',
    'minecraft:witch',
    'minecraft:vindicator',
    'minecraft:blaze',
    'minecraft:wither_skeleton',
    'minecraft:piglin',
    'minecraft:ghast',
    'minecraft:guardian',
    'minecraft:hoglin',
  ]

  toughMobs.forEach(function (mobId) {
    event
      .addEntityLootModifier(mobId)
      .killedByPlayer()
      .randomChance(0.45)
      .addWeightedLoot([1, 3], [
        Item.of('lightmanscurrency:coin_copper', 3).weight(3),
        Item.of('lightmanscurrency:coin_copper', 5).weight(2),
      ])
  })

  // Elite / Raid mini-bosses: 1-2 Silver Coins on player kill
  var eliteMobs = [
    'minecraft:evoker',
    'minecraft:ravager',
    'minecraft:piglin_brute',
    'minecraft:elder_guardian',
  ]

  eliteMobs.forEach(function (mobId) {
    event
      .addEntityLootModifier(mobId)
      .killedByPlayer()
      .randomChance(0.85)
      .addWeightedLoot([1, 2], [
        Item.of('lightmanscurrency:coin_iron', 1).weight(1),
      ])
  })

  // Dungeon / Structure chests (including Lootr instanced chests):
  // 40% chance for 1-3 Terraria-scale coin pouches (Copper or occasional Silver)
  event
    .addLootTypeModifier(LootType.CHEST)
    .randomChance(0.4)
    .addWeightedLoot([1, 3], [
      Item.of('lightmanscurrency:coin_copper', 6).weight(5),
      Item.of('lightmanscurrency:coin_copper', 12).weight(3),
      Item.of('lightmanscurrency:coin_iron', 1).weight(1),
    ])
})
