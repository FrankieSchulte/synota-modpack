// priority: 900
// First-join onboarding, unified AStages + KubeJS + FTB Teams stage sync,
// Terraria-style 100:1 coin auto-stacking, custom Synota items & Tier 1 Boss triggers.
// NOTE: Uses `var` inside functions/callbacks to avoid Rhino 2001.2.3 `const` redeclaration errors.

var $FTBTeamsAPI = Java.loadClass('dev.ftb.mods.ftbteams.api.FTBTeamsAPI')
var _synotaCoinLock = {}

function synotaGetTeam(player) {
  try {
    var api = $FTBTeamsAPI.api()
    if (api && api.isManagerLoaded()) {
      var opt = api.getManager().getTeamForPlayer(player)
      if (opt && opt.isPresent()) {
        return opt.get()
      }
    }
  } catch (err) {
    console.warn('[Synota] FTB Teams lookup skipped: ' + err)
  }
  return null
}

function synotaGrantSinglePlayer(player, stage) {
  var newlyAdded = false
  try {
    if (!AStages.playerHasStage(player, stage)) {
      AStages.addStageToPlayer(player, stage)
      newlyAdded = true
    }
  } catch (err) {
    console.error('[Synota] Failed AStages.addStageToPlayer for ' + stage + ': ' + err)
  }
  if (!player.stages.has(stage)) {
    player.stages.add(stage)
    newlyAdded = true
  }
  return newlyAdded
}

function synotaRecordTeamStage(server, teamId, stage) {
  var root = server.persistentData
  if (!root.contains('synota_team_stages')) {
    root.put('synota_team_stages', {})
  }
  var teamMap = root.getCompound('synota_team_stages')
  if (!teamMap.contains(teamId)) {
    teamMap.put(teamId, {})
  }
  var stagesObj = teamMap.getCompound(teamId)
  stagesObj.putBoolean(stage, true)
  teamMap.put(teamId, stagesObj)
  root.put('synota_team_stages', teamMap)
}

function synotaGrantStage(player, stage, isPartyStage, silent) {
  var server = player.server
  var label = global.SYNOTA_STAGE_LABELS[stage] || stage

  if (isPartyStage) {
    var team = synotaGetTeam(player)
    if (team) {
      var teamId = team.getId().toString()
      synotaRecordTeamStage(server, teamId, stage)
      var onlineMembers = team.getOnlineMembers()
      onlineMembers.forEach(function (member) {
        var added = synotaGrantSinglePlayer(member, stage)
        if (added && !silent) {
          member.tell(Text.gold('★ ').append(Text.translate('synota.stage.unlocked_party', label).gold().bold()))
        }
      })
      return
    }
  }

  var addedSingle = synotaGrantSinglePlayer(player, stage)
  if (addedSingle && !silent) {
    var key = isPartyStage ? 'synota.stage.unlocked_party' : 'synota.stage.unlocked_personal'
    player.tell(Text.aqua('★ ').append(Text.translate(key, label).aqua().bold()))
  }
}

global.grantSynotaStage = synotaGrantStage

function synotaGrantCuriosSlotOnce(player, curiosStage, flagKey, slotType) {
  if (player.persistentData.getBoolean(flagKey)) {
    return false
  }
  player.persistentData.putBoolean(flagKey, true)
  synotaGrantSinglePlayer(player, curiosStage)
  player.server.runCommandSilent('curios add ' + slotType + ' ' + player.username + ' 1')
  player.tell(Text.lightPurple('✦ Frontier Milestone: You unlocked +1 permanent Curios [' + slotType + '] accessory slot!'))
  return true
}

// Keep KubeJS stages, FTB Teams, and idempotent Curios unlocks synced whenever AStages grants a stage
AStageEvents.added(function (event) {
  var player = event.player
  var stage = event.stage
  if (!player || !stage) return

  if (!player.stages.has(stage)) {
    player.stages.add(stage)
  }

  // Idempotent permanent +1 Curios slot trigger (cannot ever double-fire!)
  if (stage == global.SYNOTA_STAGES.CURIOS.T1) {
    synotaGrantCuriosSlotOnce(player, global.SYNOTA_STAGES.CURIOS.T1, 'synota_curios_t1_granted', 'charm')
  }

  if (global.SYNOTA_PARTY_STAGES.indexOf(stage) !== -1) {
    var team = synotaGetTeam(player)
    if (team) {
      var teamId = team.getId().toString()
      synotaRecordTeamStage(player.server, teamId, stage)
      team.getOnlineMembers().forEach(function (member) {
        if (member.uuid.toString() !== player.uuid.toString()) {
          synotaGrantSinglePlayer(member, stage)
        }
      })
    }
  }
})

// First-join onboarding + offline party stage catch-up on login
PlayerEvents.loggedIn(function (event) {
  var player = event.player
  var server = event.server

  if (!player.persistentData.getBoolean('synota_initialized')) {
    player.persistentData.putBoolean('synota_initialized', true)
    synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T0, true, true)
    player.give('synota:guild_charter')
    player.give('lightmanscurrency:wallet_leather')
    player.give(Item.of('lightmanscurrency:coin_copper', 25))
    player.tell(Text.translate('synota.welcome.title').gold().bold())
    player.tell(Text.translate('synota.welcome.subtitle').gray())
  } else {
    synotaGrantSinglePlayer(player, global.SYNOTA_STAGES.TEAM_TIERS.T0)
  }

  // Sync any party stages unlocked while this player was offline
  var team = synotaGetTeam(player)
  if (team && server.persistentData.contains('synota_team_stages')) {
    var teamId = team.getId().toString()
    var teamMap = server.persistentData.getCompound('synota_team_stages')
    if (teamMap.contains(teamId)) {
      var stagesObj = teamMap.getCompound(teamId)
      global.SYNOTA_PARTY_STAGES.forEach(function (stage) {
        if (stagesObj.getBoolean(stage)) {
          var added = synotaGrantSinglePlayer(player, stage)
          if (added) {
            var label = global.SYNOTA_STAGE_LABELS[stage] || stage
            player.tell(Text.translate('synota.stage.synced_login', label).yellow())
          }
        }
      })
    }
  }
})

// Terraria-style 100:1 automatic coin tier conversion in player inventory
// 100 Copper -> 1 Silver (coin_iron) -> 1 Gold -> 1 Platinum (coin_emerald)
var SYNOTA_COIN_CHAIN = [
  ['lightmanscurrency:coin_copper', 'lightmanscurrency:coin_iron'],
  ['lightmanscurrency:coin_iron', 'lightmanscurrency:coin_gold'],
  ['lightmanscurrency:coin_gold', 'lightmanscurrency:coin_emerald'],
]

function synotaAutoConvertCoins(player) {
  if (!player || player.level.isClientSide()) return
  var uid = player.uuid.toString()
  if (_synotaCoinLock[uid]) return
  _synotaCoinLock[uid] = true
  try {
    var inv = player.inventory
    var convertedAny = false
    for (var tier = 0; tier < SYNOTA_COIN_CHAIN.length; tier++) {
      var fromId = SYNOTA_COIN_CHAIN[tier][0]
      var toId = SYNOTA_COIN_CHAIN[tier][1]
      var total = 0
      for (var i = 0; i < inv.getContainerSize(); i++) {
        var st = inv.getItem(i)
        if (!st.isEmpty() && st.id == fromId) {
          total += st.count
        }
      }
      if (total >= 100) {
        var upgrades = Math.floor(total / 100)
        var toRemove = upgrades * 100
        for (var j = 0; j < inv.getContainerSize() && toRemove > 0; j++) {
          var slot = inv.getItem(j)
          if (!slot.isEmpty() && slot.id == fromId) {
            var take = Math.min(slot.count, toRemove)
            slot.shrink(take)
            toRemove -= take
          }
        }
        player.give(Item.of(toId, upgrades))
        convertedAny = true
      }
    }
    if (convertedAny) {
      player.server.runCommandSilent('playsound minecraft:entity.experience_orb.pickup player ' + player.username + ' ~ ~ ~ 0.45 1.7')
    }
  } finally {
    delete _synotaCoinLock[uid]
  }
}

PlayerEvents.inventoryChanged('lightmanscurrency:coin_copper', function (event) {
  synotaAutoConvertCoins(event.player)
})
PlayerEvents.inventoryChanged('lightmanscurrency:coin_iron', function (event) {
  synotaAutoConvertCoins(event.player)
})
PlayerEvents.inventoryChanged('lightmanscurrency:coin_gold', function (event) {
  synotaAutoConvertCoins(event.player)
})

// Right-click custom Synota progression items
ItemEvents.rightClicked('synota:guild_initiation_seal', function (event) {
  var player = event.player
  var item = event.item
  var server = event.server
  if (player.level.isClientSide()) return

  if (AStages.playerHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T1)) {
    player.tell(Text.yellow('Your party has already unlocked Tier 1: The Frontier & Forges!'))
    return
  }

  item.count--
  synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T1, true, false)
  server.runCommandSilent('playsound minecraft:ui.toast.challenge_complete player ' + player.username + ' ~ ~ ~ 0.9 1.0')
  player.tell(Text.green('Iron, Tin, Silver & Lead ores, Tinkers Smelteries, Apprentice Magic & Market Tier 1 are now unlocked!'))
})

ItemEvents.rightClicked('synota:guild_catchup_t1', function (event) {
  var player = event.player
  var item = event.item
  var server = event.server
  if (player.level.isClientSide()) return

  item.count--
  synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T0, false, true)
  synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T1, false, false)
  server.runCommandSilent('playsound minecraft:entity.player.levelup player ' + player.username + ' ~ ~ ~ 0.8 1.2')
})

ItemEvents.rightClicked('synota:skill_tome_minor', function (event) {
  var player = event.player
  var item = event.item
  var server = event.server
  if (player.level.isClientSide()) return

  item.count--
  server.runCommandSilent('puffish_skills points add ' + player.username + ' puffish_skills:synota_frontier 1')
  server.runCommandSilent('playsound minecraft:entity.experience_orb.pickup player ' + player.username + ' ~ ~ ~ 1.0 1.2')
  player.tell(Text.aqua('✦ Absorbed Frontier Mastery Tome: +1 Skill Point! Press K to open your Skill Tree.'))
})

ItemEvents.rightClicked('synota:guild_respec_scroll', function (event) {
  var player = event.player
  var item = event.item
  var server = event.server
  if (player.level.isClientSide()) return

  item.count--
  server.runCommandSilent('puffish_skills skills reset ' + player.username + ' puffish_skills:synota_frontier')
  server.runCommandSilent('playsound minecraft:block.enchantment_table.use player ' + player.username + ' ~ ~ ~ 1.0 1.0')
  player.tell(Text.gold('✦ Guild Respec Scroll activated: All spent Skill Tree points have been refunded!'))
})

ItemEvents.rightClicked('synota:frontier_boss_trophy', function (event) {
  var player = event.player
  var item = event.item
  var server = event.server
  if (player.level.isClientSide()) return

  if (AStages.playerHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T2)) {
    player.tell(Text.yellow('Tier 2: Sky & Steel is already unlocked! You can sell extra Trophies in the Shipping Bin for Gold.'))
    return
  }

  item.count--
  synotaGrantStage(player, global.SYNOTA_STAGES.BOSSES.T1, true, false)
  synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T2, true, false)
  synotaGrantCuriosSlotOnce(player, global.SYNOTA_STAGES.CURIOS.T1, 'synota_curios_t1_granted', 'charm')
  server.runCommandSilent('playsound minecraft:ui.toast.challenge_complete player ' + player.username + ' ~ ~ ~ 1.0 1.0')
  player.tell(Text.gold('★ Tier 2: Sky & Steel unlocked! Diamond/Nickel harvesting and Tier 2 gear are now open!'))
})

// Tier 1 Frontier Boss victory broadcast (cleanly avoids duplicating Quest completion rewards!)
var TIER1_FRONTIER_BOSSES = [
  'mowziesmobs:ferrous_wroughtnaut',
  'mowziesmobs:frostmaw',
  'mowziesmobs:umvuthi',
  'bosses_of_mass_destruction:void_blossom',
]

EntityEvents.death(function (event) {
  var entity = event.entity
  var source = event.source
  var server = event.server
  if (!entity || !source || !server) return

  var entityType = entity.type
  if (TIER1_FRONTIER_BOSSES.indexOf(entityType) === -1) return

  var killer = source.player
  if (!killer) return

  server.tell(
    Text.gold('⚔ ')
      .append(Text.yellow(killer.username).bold())
      .append(Text.gold(' defeated Frontier Guardian ' + entity.displayName.string + '! Submit the Trophy in your Questbook (or right-click it) to unlock Tier 2!'))
  )
})
