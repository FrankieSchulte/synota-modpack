// priority: 900
// First-join onboarding, unified AStages + KubeJS + FTB Teams stage sync,
// custom Synota progression item handlers, and Tier 1 Boss victory triggers.

const $FTBTeamsAPI = Java.loadClass('dev.ftb.mods.ftbteams.api.FTBTeamsAPI')

function synotaGetTeam(player) {
  try {
    const api = $FTBTeamsAPI.api()
    if (api && api.isManagerLoaded()) {
      const opt = api.getManager().getTeamForPlayer(player)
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
  let newlyAdded = false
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
  const root = server.persistentData
  if (!root.contains('synota_team_stages')) {
    root.put('synota_team_stages', {})
  }
  const teamMap = root.getCompound('synota_team_stages')
  if (!teamMap.contains(teamId)) {
    teamMap.put(teamId, {})
  }
  const stagesObj = teamMap.getCompound(teamId)
  stagesObj.putBoolean(stage, true)
  teamMap.put(teamId, stagesObj)
  root.put('synota_team_stages', teamMap)
}

function synotaGrantStage(player, stage, isPartyStage, silent) {
  const server = player.server
  const label = global.SYNOTA_STAGE_LABELS[stage] || stage

  if (isPartyStage) {
    const team = synotaGetTeam(player)
    if (team) {
      const teamId = team.getId().toString()
      synotaRecordTeamStage(server, teamId, stage)
      const onlineMembers = team.getOnlineMembers()
      onlineMembers.forEach(member => {
        const added = synotaGrantSinglePlayer(member, stage)
        if (added && !silent) {
          member.tell(Text.gold('★ ').append(Text.translate('synota.stage.unlocked_party', label).gold().bold()))
        }
      })
      return
    }
  }

  const added = synotaGrantSinglePlayer(player, stage)
  if (added && !silent) {
    const key = isPartyStage ? 'synota.stage.unlocked_party' : 'synota.stage.unlocked_personal'
    player.tell(Text.aqua('★ ').append(Text.translate(key, label).aqua().bold()))
  }
}

global.grantSynotaStage = synotaGrantStage

function synotaGrantCuriosSlotOnce(player, curiosStage, slotType) {
  if (AStages.playerHasStage(player, curiosStage) && player.stages.has(curiosStage)) {
    return false
  }
  synotaGrantStage(player, curiosStage, false, true)
  player.server.runCommandSilent('curios add ' + slotType + ' ' + player.username + ' 1')
  player.tell(Text.lightPurple('✦ Frontier Milestone: You unlocked +1 permanent Curios [' + slotType + '] accessory slot!'))
  return true
}

// Keep KubeJS stages and FTB Teams synced whenever AStages grants a stage (e.g. from FTB Quests commands)
AStageEvents.added(event => {
  const player = event.player
  const stage = event.stage
  if (!player || !stage) return

  if (!player.stages.has(stage)) {
    player.stages.add(stage)
  }

  if (global.SYNOTA_PARTY_STAGES.indexOf(stage) !== -1) {
    const team = synotaGetTeam(player)
    if (team) {
      const teamId = team.getId().toString()
      synotaRecordTeamStage(player.server, teamId, stage)
      team.getOnlineMembers().forEach(member => {
        if (member.uuid.toString() !== player.uuid.toString()) {
          synotaGrantSinglePlayer(member, stage)
        }
      })
    }
  }
})

// First-join onboarding + offline party stage catch-up on login
PlayerEvents.loggedIn(event => {
  const { player, server } = event

  if (!player.persistentData.getBoolean('synota_initialized')) {
    player.persistentData.putBoolean('synota_initialized', true)
    synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T0, true, true)
    player.give('synota:guild_charter')
    player.give(Item.of('lightmanscurrency:coin_copper', 12))
    player.tell(Text.translate('synota.welcome.title').gold().bold())
    player.tell(Text.translate('synota.welcome.subtitle').gray())
  } else {
    // Ensure AStages & KubeJS stages stay mirrored for returning players
    synotaGrantSinglePlayer(player, global.SYNOTA_STAGES.TEAM_TIERS.T0)
  }

  // Sync any party stages unlocked while this player was offline
  const team = synotaGetTeam(player)
  if (team && server.persistentData.contains('synota_team_stages')) {
    const teamId = team.getId().toString()
    const teamMap = server.persistentData.getCompound('synota_team_stages')
    if (teamMap.contains(teamId)) {
      const stagesObj = teamMap.getCompound(teamId)
      global.SYNOTA_PARTY_STAGES.forEach(stage => {
        if (stagesObj.getBoolean(stage)) {
          const added = synotaGrantSinglePlayer(player, stage)
          if (added) {
            const label = global.SYNOTA_STAGE_LABELS[stage] || stage
            player.tell(Text.translate('synota.stage.synced_login', label).yellow())
          }
        }
      })
    }
  }
})

// Right-click custom Synota progression items
ItemEvents.rightClicked('synota:guild_initiation_seal', event => {
  const { player, item, server } = event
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

ItemEvents.rightClicked('synota:guild_catchup_t1', event => {
  const { player, item, server } = event
  if (player.level.isClientSide()) return

  item.count--
  synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T0, false, true)
  synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T1, false, false)
  server.runCommandSilent('playsound minecraft:entity.player.levelup player ' + player.username + ' ~ ~ ~ 0.8 1.2')
})

ItemEvents.rightClicked('synota:skill_tome_minor', event => {
  const { player, item, server } = event
  if (player.level.isClientSide()) return

  item.count--
  server.runCommandSilent('puffish_skills points add ' + player.username + ' puffish_skills:synota_frontier 1')
  server.runCommandSilent('playsound minecraft:entity.experience_orb.pickup player ' + player.username + ' ~ ~ ~ 1.0 1.2')
  player.tell(Text.aqua('✦ Absorbed Frontier Mastery Tome: +1 Skill Point! Press K to open your Skill Tree.'))
})

ItemEvents.rightClicked('synota:guild_respec_scroll', event => {
  const { player, item, server } = event
  if (player.level.isClientSide()) return

  item.count--
  server.runCommandSilent('puffish_skills skills reset ' + player.username + ' puffish_skills:synota_frontier')
  server.runCommandSilent('playsound minecraft:block.enchantment_table.use player ' + player.username + ' ~ ~ ~ 1.0 1.0')
  player.tell(Text.gold('✦ Guild Respec Scroll activated: All spent Skill Tree points have been refunded!'))
})

ItemEvents.rightClicked('synota:frontier_boss_trophy', event => {
  const { player, item, server } = event
  if (player.level.isClientSide()) return

  item.count--
  synotaGrantStage(player, global.SYNOTA_STAGES.BOSSES.T1, true, false)
  synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T2, true, false)
  synotaGrantCuriosSlotOnce(player, global.SYNOTA_STAGES.CURIOS.T1, 'charm')
  server.runCommandSilent('playsound minecraft:ui.toast.challenge_complete player ' + player.username + ' ~ ~ ~ 1.0 1.0')
  player.tell(Text.gold('★ Tier 2: Sky & Steel unlocked! Diamond/Nickel harvesting and Tier 2 gear are now open!'))
})

// Automatic Tier 1 Frontier Boss victory trigger
const TIER1_FRONTIER_BOSSES = [
  'mowziesmobs:ferrous_wroughtnaut',
  'mowziesmobs:frostmaw',
  'mowziesmobs:umvuthi',
  'bosses_of_mass_destruction:void_blossom',
]

EntityEvents.death(event => {
  const { entity, source, server } = event
  if (!entity || !source || !server) return

  const entityType = entity.type
  if (TIER1_FRONTIER_BOSSES.indexOf(entityType) === -1) return

  const killer = source.player
  if (!killer) return

  synotaGrantStage(killer, global.SYNOTA_STAGES.BOSSES.T1, true, false)
  synotaGrantStage(killer, global.SYNOTA_STAGES.TEAM_TIERS.T2, true, false)

  // Grant +1 permanent Curios charm slot to the slayer and online teammates
  const team = synotaGetTeam(killer)
  if (team) {
    team.getOnlineMembers().forEach(member => {
      synotaGrantCuriosSlotOnce(member, global.SYNOTA_STAGES.CURIOS.T1, 'charm')
    })
  } else {
    synotaGrantCuriosSlotOnce(killer, global.SYNOTA_STAGES.CURIOS.T1, 'charm')
  }

  server.tell(
    Text.gold('⚔ ')
      .append(Text.yellow(killer.username).bold())
      .append(Text.gold(' slew a Frontier Guardian (' + entity.displayName.string + '), unlocking Tier 2: Sky & Steel!'))
  )
})
