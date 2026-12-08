// priority: 590
// Tier 2 & Tier 3 Boss Drops & Cinematic Boss Triumph Banners
// NeoForge 1.21.1 / KubeJS 2101.7 / LootJS 3.7 (strict ES5 var-only discipline)
// Rule: ZERO duplicate boss+quest rewards, and ZERO duplicate WoM skillbooks with 05_compat_wave9_mods.js!
// - Boss death/LootJS ONLY drops Boss Trophy (primary gate bosses), Terraria coins,
//   and a signature Epic Fight / WoM Skill Book (except Bosses' Rise & Eternal Starlight whose WoM
//   books are handled in 05_compat_wave9_mods.js) + plays the synota_core Boss Triumph Banner.
// - Questbook / Trophy right-click handles Tier unlock, idempotent Curios Slot, Mastery Tomes & Quest Gold.

LootJS.lootTables(function (event) {
  var addPools = global.synota.synotaAddBossDropPools

  // Tier 2 Primary Gate Boss: Aether Sun Spirit
  addPools(event, 'aether:sun_spirit', [
    Item.of('synota:sun_spirit_trophy'),
    Item.of('lightmanscurrency:coin_gold', 2),
    Item.of('epicfight:skillbook[epicfight:skill="epicfight:phantom_ascent"]'),
  ])

  // Tier 2 Optional Side Bosses (Silver coins + signature Tier 2 Combat Manuals)
  var tier2SideBosses = [
    { entity: 'aether:slider', skill: 'epicfight:impact_guard', silverCoins: 60 },
    { entity: 'aether:valkyrie_queen', skill: 'epicfight:hypervitality', silverCoins: 60 },
    { entity: 'deep_aether:eots_controller', skill: 'epicfight:adaptive_skin', silverCoins: 65 },
    { entity: 'bosses_of_mass_destruction:lich', skill: 'epicfight:berserker', silverCoins: 60 },
    { entity: 'born_in_chaos_v1:lord_pumpkinhead', skill: 'epicfight:bonebreaker', silverCoins: 60 },
    // Bosses' Rise T2 (WoM books dropped by 05_compat_wave9_mods.js — add coins only!)
    { entity: 'block_factorys_bosses:yeti', skill: null, silverCoins: 60 },
    { entity: 'block_factorys_bosses:sandworm', skill: null, silverCoins: 60 },
  ]

  for (var i = 0; i < tier2SideBosses.length; i++) {
    var t2 = tier2SideBosses[i]
    var t2Drops = [Item.of('lightmanscurrency:coin_iron', t2.silverCoins)]
    if (t2.skill) {
      t2Drops.push(Item.of('epicfight:skillbook[epicfight:skill="' + t2.skill + '"]'))
    }
    addPools(event, t2.entity, t2Drops)
  }

  // Tier 3 Primary Gate Bosses: Cataclysm Netherite Monstrosity & Ignis
  var tier3NetherLords = [
    { entity: 'cataclysm:netherite_monstrosity', skill: 'epicfight:demolition_leap', goldCoins: 5 },
    { entity: 'cataclysm:ignis', skill: 'epicfight:meteor_slam', goldCoins: 5 },
  ]

  for (var j = 0; j < tier3NetherLords.length; j++) {
    var nl = tier3NetherLords[j]
    addPools(event, nl.entity, [
      Item.of('synota:nether_lord_trophy'),
      Item.of('lightmanscurrency:coin_gold', nl.goldCoins),
      Item.of('epicfight:skillbook[epicfight:skill="' + nl.skill + '"]'),
    ])
  }

  // Tier 3 Optional Side Bosses (Nether, Bosses' Rise & Eternal Starlight)
  var tier3SideBosses = [
    { entity: 'bosses_of_mass_destruction:gauntlet', skill: 'epicfight:steel_whirlwind', goldCoins: 4 },
    { entity: 'irons_spellbooks:dead_king', skill: 'wom:voodoo_magic', goldCoins: 4 },
    { entity: 'irons_spellbooks:fire_boss', skill: 'wom:solar_arcano', goldCoins: 5 },
    // Bosses' Rise & Eternal Starlight T3 (WoM books dropped by 05_compat_wave9_mods.js — coins only!)
    { entity: 'block_factorys_bosses:kraken', skill: null, goldCoins: 4 },
    { entity: 'block_factorys_bosses:infernal_dragon', skill: null, goldCoins: 5 },
    { entity: 'eternal_starlight:the_gatekeeper', skill: null, silverCoins: 40 },
    { entity: 'eternal_starlight:starlight_golem', skill: null, goldCoins: 4 },
    { entity: 'eternal_starlight:lunar_monstrosity', skill: null, goldCoins: 5 },
    { entity: 'eternal_starlight:permafrost', skill: null, goldCoins: 3 },
  ]

  for (var k = 0; k < tier3SideBosses.length; k++) {
    var t3 = tier3SideBosses[k]
    var t3Drops = t3.silverCoins
      ? [Item.of('lightmanscurrency:coin_iron', t3.silverCoins)]
      : [Item.of('lightmanscurrency:coin_gold', t3.goldCoins)]
    if (t3.skill) {
      t3Drops.push(Item.of('epicfight:skillbook[epicfight:skill="' + t3.skill + '"]'))
    }
    addPools(event, t3.entity, t3Drops)
  }
})

var TIER2_SIDE_BOSS_IDS = [
  'aether:slider',
  'aether:valkyrie_queen',
  'deep_aether:eots_controller',
  'bosses_of_mass_destruction:lich',
  'born_in_chaos_v1:lord_pumpkinhead',
  'block_factorys_bosses:yeti',
  'block_factorys_bosses:sandworm',
]

var TIER3_SIDE_BOSS_IDS = [
  'bosses_of_mass_destruction:gauntlet',
  'irons_spellbooks:dead_king',
  'irons_spellbooks:fire_boss',
  'block_factorys_bosses:kraken',
  'block_factorys_bosses:infernal_dragon',
  'eternal_starlight:the_gatekeeper',
  'eternal_starlight:starlight_golem',
  'eternal_starlight:lunar_monstrosity',
  'eternal_starlight:permafrost',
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
  var resolveKiller = global.synota.synotaResolveBossKillerName
  var killerName = resolveKiller ? resolveKiller(entity, source) : 'a Frontier Party'
  var bossName = entity.displayName.string

  if (entityType == 'aether:sun_spirit') {
    server.runCommandSilent('synota banner @a boss 3 SUN SPIRIT CONQUERED | ' + bossName + ' slain by ' + killerName + ' · Claim Trophy to Unseal The Nether')
    server.tell(
      Text.gold('⚔ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.gold(' conquered the Aether Sun Spirit. Claim the Sun Spirit Trophy in your Questbook (or right-click it) to unlock Tier 3: Scorched Depths.'))
    )
    return
  }

  if (TIER2_SIDE_BOSS_IDS.indexOf(entityType) !== -1) {
    server.runCommandSilent('synota banner @a boss 2 TITAN FELLED | ' + bossName + ' slain by ' + killerName + ' · Tier II Side Boss Conquered')
    server.tell(
      Text.aqua('⚔ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.aqua(' defeated Tier II Side Boss ' + bossName + '. Claim your optional Side Hunt bonus in Chapter 2.'))
    )
    return
  }

  if (TIER3_SIDE_BOSS_IDS.indexOf(entityType) !== -1) {
    server.runCommandSilent('synota banner @a boss 3 CHAMPION FELLED | ' + bossName + ' slain by ' + killerName + ' · Tier III Bounty Conquered')
    server.tell(
      Text.lightPurple('⚔ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.lightPurple(' defeated Tier III Boss ' + bossName + '. Claim your bounty bonus in Chapter 3.'))
    )
    return
  }

  if (TIER3_NETHER_LORD_IDS.indexOf(entityType) !== -1) {
    server.runCommandSilent('synota banner @a boss 4 NETHER LORD CONQUERED | ' + bossName + ' slain by ' + killerName + ' · Claim Trophy to Unseal The End')
    server.tell(
      Text.darkPurple('⚔ ')
        .append(Text.yellow(killerName).bold())
        .append(Text.darkPurple(' conquered Nether Lord ' + bossName + '. Right-click the Nether Lord Trophy (or submit it in Chapter 3) to unlock Tier 4: Void & Mastery.'))
    )
  }
})
