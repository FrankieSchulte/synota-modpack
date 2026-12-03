// priority: 580
// Tier 4 (Void & Mastery) & Tier 5 (Magitech Convergence) Boss Drops,
// Triumph Banners, and synota:convergence_catalyst -> /synota convergence Ritual Spectacle.
// NeoForge 1.21.1 / KubeJS 2101.7 / LootJS 3.7 (strict ES5 var-only discipline)
// Rule: ZERO duplicate boss+quest rewards, and ZERO duplicate WoM skillbooks with 05_compat_wave9_mods.js!

var _synotaConvergenceCooldown = {}

LootJS.lootTables(function (event) {
  var addPools = global.synota.synotaAddBossDropPools

  // Tier 4 Primary Cataclysm Guardians (Defeat 2+ + T4 Branch Proof -> Tier 5)
  // Note: cataclysm:scylla's wom:charybdis skillbook is dropped by 05_compat_wave9_mods.js
  var tier4Guardians = [
    { entity: 'cataclysm:ender_guardian', skill: 'wom:ender_step', goldCoins: 15 },
    { entity: 'cataclysm:the_harbinger', skill: 'wom:orbital_beam', goldCoins: 15 },
    { entity: 'cataclysm:the_leviathan', skill: 'wom:true_berserk', goldCoins: 15 },
    { entity: 'cataclysm:ancient_remnant', skill: 'wom:avatar_of_might', goldCoins: 15 },
    { entity: 'cataclysm:maledictus', skill: 'wom:soul_protection', goldCoins: 15 },
    { entity: 'cataclysm:scylla', skill: null, goldCoins: 18 },
  ]

  for (var i = 0; i < tier4Guardians.length; i++) {
    var g = tier4Guardians[i]
    var drops = [
      Item.of('synota:void_guardian_trophy'),
      Item.of('lightmanscurrency:coin_gold', g.goldCoins),
    ]
    if (g.skill) {
      drops.push(Item.of('epicfight:skillbook[epicfight:skill="' + g.skill + '"]'))
    }
    addPools(event, g.entity, drops)
  }

  // Tier 4 Side Bosses (Obsidilith & Underworld Knight)
  // Note: block_factorys_bosses:underworld_knight's wom:vengeful_parry book is in 05_compat_wave9_mods.js
  addPools(event, 'bosses_of_mass_destruction:obsidilith', [
    Item.of('lightmanscurrency:coin_gold', 12),
    Item.of('epicfight:skillbook[epicfight:skill="wom:time_travel"]'),
  ])

  addPools(event, 'block_factorys_bosses:underworld_knight', [
    Item.of('lightmanscurrency:coin_gold', 15),
  ])
})

var TIER4_GUARDIAN_IDS = [
  'cataclysm:ender_guardian',
  'cataclysm:the_harbinger',
  'cataclysm:the_leviathan',
  'cataclysm:ancient_remnant',
  'cataclysm:maledictus',
  'cataclysm:scylla',
]

var TIER4_SIDE_BOSS_IDS = [
  'bosses_of_mass_destruction:obsidilith',
  'block_factorys_bosses:underworld_knight',
]

EntityEvents.death(function (event) {
  var entity = event.entity
  var source = event.source
  var server = event.server
  if (!entity || !server) return

  var entityType = entity.type
  var resolveKiller = global.synota.synotaResolveBossKillerName
  var killerName = resolveKiller ? resolveKiller(entity, source) : 'a Frontier Party'
  var bossName = entity.displayName.string

  if (TIER4_GUARDIAN_IDS.indexOf(entityType) !== -1) {
    server.runCommandSilent('synota banner @a boss 4 VOID GUARDIAN FELLED | ' + bossName + ' slain by ' + killerName + ' · Defeat 2 Guardians + T4 Proof for Tier V')
    server.tell(
      Text.darkPurple('⚔ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.darkPurple(' defeated Tier IV Guardian ' + bossName + '. Claim 2 Void Guardian Trophies + Tech IV or Magic IV Mastery to unlock Tier 5: Magitech Convergence.'))
    )
    return
  }

  if (TIER4_SIDE_BOSS_IDS.indexOf(entityType) !== -1) {
    server.runCommandSilent('synota banner @a boss 4 VOID CHAMPION FELLED | ' + bossName + ' slain by ' + killerName + ' · Tier IV Side Boss Conquered')
    server.tell(
      Text.lightPurple('⚔ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.lightPurple(' conquered Tier IV Boss ' + bossName + '.'))
    )
  }
})

// Wire synota:convergence_catalyst right-click -> Agent 1's /synota convergence spectacle + Apex Synergy
ItemEvents.rightClicked('synota:convergence_catalyst', function (event) {
  var player = event.player
  var server = event.server
  if (player.level.isClientSide()) return

  var hasStage = global.synota.synotaHasStage
  if (!hasStage || !hasStage(player, global.synota.SYNOTA_STAGES.TEAM_TIERS.T5)) {
    player.tell(Text.red('✖ Locked: Unlock Tier 5: Magitech Convergence before activating the Convergence Catalyst.'))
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

  // Trigger Agent 1's in-world Tier V Magitech Convergence Helix + Lightning + Prismatic Burst spectacle
  server.runCommandSilent(
    'synota convergence ' + player.username + ' MAGITECH CONVERGENCE | ' + player.username + ' united Science & Arcana — Apex Finale Awakens'
  )

  if (!hasStage(player, global.synota.SYNOTA_STAGES.HYBRID.APEX)) {
    global.synota.grantSynotaStage(player, global.synota.SYNOTA_STAGES.HYBRID.APEX, false, false)
  }

  player.tell(Text.gold('★ Magitech Convergence resonated. Your Soulbound Catalyst remains intact — conquer the Apex Finale in Chapter 5.'))
})
