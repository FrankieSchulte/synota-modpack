// priority: 650
// Agent 3 (Skill Tree, Economy & Loot) — Tier 0-5 Loot Balance (Wave 3)
// 1. Removes random Epic Fight / Weapons of Miracles skillbook drops from generic non-boss mobs
//    so Combat Manuals remain curated rewards from Quests, Frontier Bosses (04_loot_and_bosses.js),
//    and the Frontier Guild Market.
// 2. Strips Terramity progression/economy-bypass items from generic dungeon chests.
// 3. Injects Terraria 100:1 Coin drops into dungeon chests, player-killed hostile/Aether mobs,
//    and Wave 2 Terramity & Skarrier Mobs bosses/elites (killedByPlayer prevents farm cheese).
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

  // Prevent Terramity economy/grief/skip items from leaking out of generic Overworld chests
  var blockedChestItems = [
    'terramity:slot_machine',
    'terramity:antimatter_bomb',
    'terramity:black_hole_bomb',
    'terramity:warp_whistle',
    'terramity:ocarina_of_power',
  ]

  blockedChestItems.forEach(function (itemId) {
    event
      .addLootTypeModifier(LootType.CHEST)
      .removeLoot(itemId)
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

  // Tough / Aether / Nether / Deep mobs: modest Copper pouches on player kill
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
    'aether:zephyr',
    'aether:cockatrice',
    'aether:sentry',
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

  // Wave 2 Terramity & Skarrier Mobs boss/elite coin drops (Terraria 100:1 curve)
  // Note: Multi-phase/multi-part bosses (grave_construct, endorah_head_main) only target the
  // primary kill entity so coins never duplicate across phase transitions or body segments.
  var wave2BossCoins = [
    // Tier 2-3 Overworld / Deep Encounters (40-60 Silver)
    { entity: 'skarrier_mobs:slither_matriarch', coin: 'lightmanscurrency:coin_iron', count: 40 },
    { entity: 'skarrier_mobs:colossadon', coin: 'lightmanscurrency:coin_iron', count: 45 },
    { entity: 'skarrier_mobs:tunnel_gore', coin: 'lightmanscurrency:coin_iron', count: 50 },
    { entity: 'skarrier_mobs:grave_construct', coin: 'lightmanscurrency:coin_iron', count: 60 },
    { entity: 'terramity:gob', coin: 'lightmanscurrency:coin_iron', count: 50 },
    { entity: 'terramity:duskrok', coin: 'lightmanscurrency:coin_iron', count: 50 },
    { entity: 'terramity:super_sniffer', coin: 'lightmanscurrency:coin_iron', count: 60 },
    // Tier 3 Nether / Trial Spire Bosses (3-4 Gold)
    { entity: 'terramity:hellrok', coin: 'lightmanscurrency:coin_gold', count: 3 },
    { entity: 'terramity:trial_guardian', coin: 'lightmanscurrency:coin_gold', count: 4 },
    // Tier 4-5 Endgame & Shadow Wizard Bosses (12-25 Gold)
    { entity: 'terramity:gundalf', coin: 'lightmanscurrency:coin_gold', count: 12 },
    { entity: 'terramity:enchanter_merlin', coin: 'lightmanscurrency:coin_gold', count: 12 },
    { entity: 'terramity:sorceress_circe', coin: 'lightmanscurrency:coin_gold', count: 12 },
    { entity: 'terramity:virtue', coin: 'lightmanscurrency:coin_gold', count: 12 },
    { entity: 'skarrier_mobs:endorah_head_main', coin: 'lightmanscurrency:coin_gold', count: 15 },
    { entity: 'terramity:ultra_sniffer', coin: 'lightmanscurrency:coin_gold', count: 25 },
  ]

  wave2BossCoins.forEach(function (entry) {
    event
      .addEntityLootModifier(entry.entity)
      .killedByPlayer()
      .addLoot(LootEntry.of(entry.coin, entry.count))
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
