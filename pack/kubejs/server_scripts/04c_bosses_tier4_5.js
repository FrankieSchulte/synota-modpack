// priority: 580
// Phase 4 — Tier 4 (Void & Mastery) & Tier 5 (Magitech Convergence) Boss Drops,
// Triumph Banners, and synota:convergence_catalyst -> /synota convergence Ritual Spectacle!
// Rule: ZERO duplicate boss+quest rewards!
// NOTE: Strictly uses `var` (KubeJS 2001.6.5 / Rhino rule — never `const`/`let`).

var _synotaConvergenceCooldown = {}

LootJS.modifiers(function (event) {
  // Tier 4 Primary Cataclysm Guardians (Defeat 2+ + T4 Branch Proof -> Tier 5!)
  var tier4Guardians = [
    { entity: 'cataclysm:ender_guardian', skill: 'wom:ender_step', goldCoins: 15 },
    { entity: 'cataclysm:the_harbinger', skill: 'wom:orbital_beam', goldCoins: 15 },
    { entity: 'cataclysm:the_leviathan', skill: 'wom:charybdis', goldCoins: 15 },
    { entity: 'cataclysm:ancient_remnant', skill: 'wom:avatar_of_might', goldCoins: 15 },
    { entity: 'cataclysm:maledictus', skill: 'wom:soul_protection', goldCoins: 15 },
    { entity: 'cataclysm:scylla', skill: 'epicfight:wrathful_lighting', goldCoins: 18 },
  ]

  tier4Guardians.forEach(function (entry) {
    event
      .addEntityLootModifier(entry.entity)
      .addLoot(
        LootEntry.of('synota:void_guardian_trophy'),
        LootEntry.of('lightmanscurrency:coin_gold', entry.goldCoins),
        LootEntry.of(Item.of('epicfight:skillbook', '{skill:"' + entry.skill + '"}'))
      )
  })

  // Tier 4 Magic & Deep End Side Bosses (Guardian of Gaia, Endorah, Shadow Wizard Gundalf)
  var tier4SideBosses = [
    { entity: 'botania:doppleganger', skill: 'wom:lunar_eclipse', goldCoins: 10 },
    { entity: 'skarrier_mobs:endorah_head_main', skill: 'wom:demonic_ascension', goldCoins: 10 },
    { entity: 'skarrier_mobs:endorah_head_main_flying', skill: 'wom:demonic_ascension', goldCoins: 10 },
    { entity: 'terramity:gundalf', skill: 'wom:solar_arcano', goldCoins: 20 },
  ]

  tier4SideBosses.forEach(function (entry) {
    event
      .addEntityLootModifier(entry.entity)
      .addLoot(
        LootEntry.of('lightmanscurrency:coin_gold', entry.goldCoins),
        LootEntry.of(Item.of('epicfight:skillbook', '{skill:"' + entry.skill + '"}'))
      )
  })

  // Tier 5 Apex Bosses (Terramity Ultra Sniffer & Virtue — drop Apex Hall of Fame Trophy!)
  var tier5ApexBosses = [
    { entity: 'terramity:ultra_sniffer', skill: 'wom:true_berserk', goldCoins: 50 },
    { entity: 'terramity:virtue', skill: 'wom:time_travel', goldCoins: 50 },
  ]

  tier5ApexBosses.forEach(function (entry) {
    event
      .addEntityLootModifier(entry.entity)
      .addLoot(
        LootEntry.of('synota:apex_guild_trophy'),
        LootEntry.of('lightmanscurrency:coin_gold', entry.goldCoins),
        LootEntry.of(Item.of('epicfight:skillbook', '{skill:"' + entry.skill + '"}'))
      )
  })
})

var TIER4_GUARDIAN_IDS = [
  'cataclysm:ender_guardian',
  'cataclysm:the_harbinger',
  'cataclysm:the_leviathan',
  'cataclysm:ancient_remnant',
  'cataclysm:maledictus',
  'cataclysm:scylla',
]

var TIER4_ENDORAH_IDS = [
  'skarrier_mobs:endorah_head_main',
  'skarrier_mobs:endorah_head_main_flying',
]

var TIER5_APEX_BOSS_IDS = [
  'terramity:ultra_sniffer',
  'terramity:virtue',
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

  if (TIER4_GUARDIAN_IDS.indexOf(entityType) !== -1) {
    server.runCommandSilent('synota banner @a boss 4 VOID GUARDIAN FELLED | ' + bossName + ' slain by ' + killerName + ' · Defeat 2 Guardians + T4 Proof for Tier V!')
    server.tell(
      Text.darkPurple('⚔ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.darkPurple(' defeated Tier IV Guardian ' + bossName + '! Claim 2 Void Guardian Trophies + Tech IV/Magic IV Mastery to unlock Tier 5: Magitech Convergence!'))
    )
    return
  }

  if (entityType == 'botania:doppleganger') {
    server.runCommandSilent('synota banner @a boss 4 GAIA CONQUERED | Guardian of Gaia slain by ' + killerName + ' · Archmage Mastery Awaits!')
    server.tell(
      Text.lightPurple('✦ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.lightPurple(' conquered the Guardian of Gaia!'))
    )
    return
  }

  if (TIER4_ENDORAH_IDS.indexOf(entityType) !== -1) {
    server.runCommandSilent('synota banner @a boss 4 ENDORAH VANQUISHED | ' + bossName + ' slain by ' + killerName + ' · Ruler of the Deep End Fallen!')
    server.tell(
      Text.darkPurple('⚔ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.darkPurple(' vanquished ' + bossName + ' in the Void!'))
    )
    return
  }

  if (TIER5_APEX_BOSS_IDS.indexOf(entityType) !== -1) {
    server.runCommandSilent('synota banner @a boss 5 APEX CONQUERED | ' + bossName + ' slain by ' + killerName + ' · Claim the Hall of Fame Trophy!')
    server.tell(
      Text.gold('★ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.gold(' conquered Apex Boss ' + bossName + '! Submit the Frontier Guild Hall of Fame Trophy in Chapter 5!'))
    )
  }
})

// Wire synota:convergence_catalyst right-click -> Agent 1's /synota convergence spectacle + Apex Synergy!
ItemEvents.rightClicked('synota:convergence_catalyst', function (event) {
  var player = event.player
  var server = event.server
  if (player.level.isClientSide()) return

  var hasStage = global.synotaHasStage
  if (!hasStage || !hasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T5)) {
    player.tell(Text.red('✖ Locked: Unlock Tier 5: Magitech Convergence before activating the Convergence Catalyst!'))
    return
  }

  var uid = player.uuid.toString()
  var now = Date.now()
  var lastUse = _synotaConvergenceCooldown[uid] || 0
  if (now - lastUse < 10000) {
    player.tell(Text.gray('The Magitech Convergence Catalyst is resonating — wait a few seconds before channeling again.'))
    return
  }
  _synotaConvergenceCooldown[uid] = now

  // Trigger Agent 1's in-world Tier V Magitech Convergence Helix + Lightning + Prismatic Burst spectacle!
  server.runCommandSilent(
    'synota convergence ' + player.username + ' MAGITECH CONVERGENCE | ' + player.username + ' united Science & Arcana — Apex Finale Awakens!'
  )

  if (!hasStage(player, global.SYNOTA_STAGES.HYBRID.APEX)) {
    global.grantSynotaStage(player, global.SYNOTA_STAGES.HYBRID.APEX, false, false)
  }

  player.tell(Text.gold('★ Magitech Convergence resonated! Your Soulbound Catalyst remains intact — conquer the Apex Finale in Chapter 5!'))
})
