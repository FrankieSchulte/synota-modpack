// priority: 590
// Phase 3 — Tier 2 & Tier 3 Boss Drops & Cinematic Boss Triumph Banners
// Rule: ZERO duplicate boss+quest rewards!
// - Boss death/LootJS ONLY drops Boss Trophy (primary gate bosses), Terraria coins,
//   and a signature Epic Fight / WoM Skill Book + plays the synota_core Boss Triumph Banner.
// - Questbook / Trophy right-click handles Tier unlock, idempotent Curios Slot, Mastery Tomes & Quest Gold!
// NOTE: Strictly uses `var` (KubeJS 2001.6.5 / Rhino rule — never `const`/`let`).

LootJS.modifiers(function (event) {
  // Tier 2 Primary Gate Boss: Aether Sun Spirit
  event
    .addEntityLootModifier('aether:sun_spirit')
    .addLoot(
      LootEntry.of('synota:sun_spirit_trophy'),
      LootEntry.of('lightmanscurrency:coin_gold', 2),
      LootEntry.of(Item.of('epicfight:skillbook', '{skill:"epicfight:phantom_ascent"}'))
    )

  // Tier 2 Optional Side Bosses (Silver coins + signature Tier 2 Combat Manuals)
  var tier2SideBosses = [
    {
      entity: 'aether:slider',
      skill: 'epicfight:impact_guard',
      silverCoins: 60,
    },
    {
      entity: 'aether:valkyrie_queen',
      skill: 'epicfight:hypervitality',
      silverCoins: 60,
    },
    {
      entity: 'bosses_of_mass_destruction:lich',
      skill: 'epicfight:berserker',
      silverCoins: 60,
    },
    {
      entity: 'terramity:gob',
      skill: 'epicfight:rushing_tempo',
      silverCoins: 50,
    },
    {
      entity: 'terramity:super_sniffer',
      skill: 'epicfight:adaptive_skin',
      silverCoins: 65,
    },
    {
      entity: 'skarrier_mobs:grave_construct',
      skill: 'epicfight:bonebreaker',
      silverCoins: 60,
    },
  ]

  tier2SideBosses.forEach(function (entry) {
    event
      .addEntityLootModifier(entry.entity)
      .addLoot(
        LootEntry.of('lightmanscurrency:coin_iron', entry.silverCoins),
        LootEntry.of(Item.of('epicfight:skillbook', '{skill:"' + entry.skill + '"}'))
      )
  })

  // Tier 3 Optional Spire Boss (Terramity Trial Guardian)
  event
    .addEntityLootModifier('terramity:trial_guardian')
    .addLoot(
      LootEntry.of('lightmanscurrency:coin_gold', 4),
      LootEntry.of(Item.of('epicfight:skillbook', '{skill:"wom:perfect_bulwark"}'))
    )

  // Tier 3 Primary Gate Bosses: Cataclysm Netherite Monstrosity & Ignis
  var tier3NetherLords = [
    {
      entity: 'cataclysm:netherite_monstrosity',
      skill: 'epicfight:demolition_leap',
      goldCoins: 5,
    },
    {
      entity: 'cataclysm:ignis',
      skill: 'wom:vengeful_parry',
      goldCoins: 5,
    },
  ]

  tier3NetherLords.forEach(function (entry) {
    event
      .addEntityLootModifier(entry.entity)
      .addLoot(
        LootEntry.of('synota:nether_lord_trophy'),
        LootEntry.of('lightmanscurrency:coin_gold', entry.goldCoins),
        LootEntry.of(Item.of('epicfight:skillbook', '{skill:"' + entry.skill + '"}'))
      )
  })
})

var TIER2_SIDE_BOSS_IDS = [
  'aether:slider',
  'aether:valkyrie_queen',
  'bosses_of_mass_destruction:lich',
  'terramity:gob',
  'terramity:super_sniffer',
  'skarrier_mobs:grave_construct',
  'terramity:trial_guardian',
]

var TIER3_NETHER_LORD_IDS = [
  'cataclysm:netherite_monstrosity',
  'cataclysm:ignis',
]

EntityEvents.death(function (event) {
  var entity = event.entity
  var source = event.source
  var server = event.server
  if (!entity || !server) return

  var entityType = entity.type
  var resolveKiller = global.synotaResolveBossKillerName
  var killerName = resolveKiller ? resolveKiller(entity, source) : 'a Frontier Party'
  var bossName = entity.displayName.string

  if (entityType == 'aether:sun_spirit') {
    server.runCommandSilent('synota banner @a boss 3 SUN SPIRIT CONQUERED | ' + bossName + ' slain by ' + killerName + ' · Claim Trophy to Unseal The Nether!')
    server.tell(
      Text.gold('⚔ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.gold(' conquered the Aether Sun Spirit! Claim the Sun Spirit Trophy in your Questbook (or right-click it) to unlock Tier 3: Scorched Depths!'))
    )
    return
  }

  if (TIER2_SIDE_BOSS_IDS.indexOf(entityType) !== -1) {
    server.runCommandSilent('synota banner @a boss 2 TITAN FELLED | ' + bossName + ' slain by ' + killerName + ' · Tier II Side Boss Conquered!')
    server.tell(
      Text.aqua('⚔ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.aqua(' defeated Tier II Side Boss ' + bossName + '! Claim your optional Side Hunt bonus in Chapter 2!'))
    )
    return
  }

  if (TIER3_NETHER_LORD_IDS.indexOf(entityType) !== -1) {
    server.runCommandSilent('synota banner @a boss 4 NETHER LORD CONQUERED | ' + bossName + ' slain by ' + killerName + ' · Claim Trophy + T3 Proof to Unseal The End!')
    server.tell(
      Text.darkPurple('⚔ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.darkPurple(' conquered Nether Lord ' + bossName + '! Submit the Nether Lord Trophy with Tech III or Magic III mastery to unlock Tier 4: Void & Mastery!'))
    )
  }
})
