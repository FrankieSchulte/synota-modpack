// priority: 900
// First-join onboarding, unified AStages + KubeJS + FTB Teams stage sync,
// synota_core HUD Banner/Toast/Tier bridge, custom Synota items & Tier 1 Boss triggers.
// NOTE: Uses `var` inside functions/callbacks to avoid Rhino 2001.2.3 `const` redeclaration errors.

var $FTBTeamsAPI = Java.loadClass('dev.ftb.mods.ftbteams.api.FTBTeamsAPI')
var _synotaSilentSync = {}

// Populate full display labels for Tiers 2–5, Curios & Hybrid stages without editing 00_stage_constants.js
var SYNOTA_EXTRA_STAGE_LABELS = {
  tech_t2_industrial: 'Tech II: Thermal Automation',
  tech_t3_logistics: 'Tech III: Conduits & Digital Storage',
  tech_t4_quantum: 'Tech IV: Mekanism & Autocrafting',
  magic_t2_botanical: 'Magic II: Source & Mana Automation',
  magic_t3_occult: 'Magic III: Spirits & Soul Alchemy',
  magic_t4_archmage: 'Magic IV: Gaia & Hephaestus Mastery',
  magitech_synergy_early: 'Early Magitech Synergy',
  magitech_synergy_apex: 'Apex Magitech Convergence',
  boss_t2_sun_spirit_slain: 'Aether Sun Spirit Conquered',
  boss_t3_nether_lord_slain: 'Nether Lord Conquered',
  boss_t4_guardians_slain: 'Void Guardians Conquered',
  boss_t5_apex_conquered: 'Apex Convergence Conquered',
  curios_slot_t2: '+1 Curios Accessory Slot (Tier II)',
  curios_slot_t4: '+1 Curios Accessory Slot (Tier IV)',
}

function synotaGetStageLabel(stage) {
  return (global.SYNOTA_STAGE_LABELS && global.SYNOTA_STAGE_LABELS[stage])
    || SYNOTA_EXTRA_STAGE_LABELS[stage]
    || stage
}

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

function synotaHasStage(player, stage) {
  if (!player || !stage) return false
  if (player.stages.has(stage)) return true
  if (stage == global.SYNOTA_STAGES.TEAM_TIERS.T0) return false
  try {
    return AStages.playerHasStage(player, stage)
  } catch (err) {
    return false
  }
}

global.synotaHasStage = synotaHasStage

function synotaComputeAndSyncHud(player) {
  if (!player || !player.server) return
  var partyTier = 0
  if (synotaHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T5)) partyTier = 5
  else if (synotaHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T4)) partyTier = 4
  else if (synotaHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T3)) partyTier = 3
  else if (synotaHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T2)) partyTier = 2
  else if (synotaHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T1)) partyTier = 1

  var techTier = 0
  if (synotaHasStage(player, global.SYNOTA_STAGES.PLAYER_TECH.T4)) techTier = 4
  else if (synotaHasStage(player, global.SYNOTA_STAGES.PLAYER_TECH.T3)) techTier = 3
  else if (synotaHasStage(player, global.SYNOTA_STAGES.PLAYER_TECH.T2)) techTier = 2
  else if (synotaHasStage(player, global.SYNOTA_STAGES.PLAYER_TECH.T1)) techTier = 1

  var magicTier = 0
  if (synotaHasStage(player, global.SYNOTA_STAGES.PLAYER_MAGIC.T4)) magicTier = 4
  else if (synotaHasStage(player, global.SYNOTA_STAGES.PLAYER_MAGIC.T3)) magicTier = 3
  else if (synotaHasStage(player, global.SYNOTA_STAGES.PLAYER_MAGIC.T2)) magicTier = 2
  else if (synotaHasStage(player, global.SYNOTA_STAGES.PLAYER_MAGIC.T1)) magicTier = 1

  player.server.runCommandSilent('synota sync ' + player.username + ' ' + partyTier + ' ' + techTier + ' ' + magicTier)
}

function synotaFireMilestoneHud(player, stage) {
  if (!player || !player.server) return
  var srv = player.server
  var name = player.username
  if (stage == global.SYNOTA_STAGES.TEAM_TIERS.T1) {
    srv.runCommandSilent('synota banner ' + name + ' milestone 1 TIER I UNLOCKED | The Frontier & Forges · Ores, Smelteries & Apprentice Magic Open')
  } else if (stage == global.SYNOTA_STAGES.TEAM_TIERS.T2) {
    srv.runCommandSilent('synota banner ' + name + ' milestone 2 TIER II UNLOCKED | Sky & Steel · The Aether, Diamond/Emerald Veins & Tier II Gear Open')
  } else if (stage == global.SYNOTA_STAGES.TEAM_TIERS.T3) {
    srv.runCommandSilent('synota banner ' + name + ' milestone 3 TIER III UNLOCKED | Scorched Depths · The Sealed Nether Portal Opens')
  } else if (stage == global.SYNOTA_STAGES.TEAM_TIERS.T4) {
    srv.runCommandSilent('synota banner ' + name + ' milestone 4 TIER IV UNLOCKED | Void & Mastery · The Sealed End Portal Opens')
  } else if (stage == global.SYNOTA_STAGES.TEAM_TIERS.T5) {
    srv.runCommandSilent('synota banner ' + name + ' milestone 5 TIER V UNLOCKED | Magitech Convergence · Unite Tech & Magic')
  } else if (stage == global.SYNOTA_STAGES.PLAYER_TECH.T1) {
    srv.runCommandSilent('synota toast ' + name + ' unlock Tech I Unlocked | Foundry & Flux mastery active')
  } else if (stage == global.SYNOTA_STAGES.PLAYER_TECH.T2) {
    srv.runCommandSilent('synota toast ' + name + ' unlock Tech II Unlocked | Thermal Automation mastery active')
  } else if (stage == global.SYNOTA_STAGES.PLAYER_TECH.T3) {
    srv.runCommandSilent('synota toast ' + name + ' unlock Tech III Unlocked | Conduits & Digital Storage mastery active')
  } else if (stage == global.SYNOTA_STAGES.PLAYER_TECH.T4) {
    srv.runCommandSilent('synota toast ' + name + ' unlock Tech IV Unlocked | Mekanism & Autocrafting mastery active')
  } else if (stage == global.SYNOTA_STAGES.PLAYER_MAGIC.T1) {
    srv.runCommandSilent('synota toast ' + name + ' unlock Magic I Unlocked | Apprentice Arcana mastery active')
  } else if (stage == global.SYNOTA_STAGES.PLAYER_MAGIC.T2) {
    srv.runCommandSilent('synota toast ' + name + ' unlock Magic II Unlocked | Source & Mana Automation mastery active')
  } else if (stage == global.SYNOTA_STAGES.PLAYER_MAGIC.T3) {
    srv.runCommandSilent('synota toast ' + name + ' unlock Magic III Unlocked | Spirits & Soul Alchemy mastery active')
  } else if (stage == global.SYNOTA_STAGES.PLAYER_MAGIC.T4) {
    srv.runCommandSilent('synota toast ' + name + ' unlock Magic IV Unlocked | Gaia & Hephaestus Mastery active')
  } else if (stage == global.SYNOTA_STAGES.HYBRID.EARLY) {
    srv.runCommandSilent('synota toast ' + name + ' unlock Early Magitech Synergy | Dual Tech II & Magic II mastery achieved')
  } else if (stage == global.SYNOTA_STAGES.HYBRID.APEX) {
    srv.runCommandSilent('synota toast ' + name + ' unlock Apex Magitech Convergence | Dual Tech IV & Magic IV mastery achieved')
  }
}

function synotaGrantSinglePlayer(player, stage) {
  var newlyAdded = false
  // Base starting stage tier_0_homestead has no AStages locks; keep it on KubeJS player.stages only
  // so AStages never logs "Warning: stage tier_0_homestead not recognized!" on first join.
  if (stage != global.SYNOTA_STAGES.TEAM_TIERS.T0) {
    try {
      if (!AStages.playerHasStage(player, stage)) {
        AStages.addStageToPlayer(player, stage)
        newlyAdded = true
      }
    } catch (err) {
      console.error('[Synota] Failed AStages.addStageToPlayer for ' + stage + ': ' + err)
    }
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
  var label = synotaGetStageLabel(stage)

  if (isPartyStage) {
    var team = synotaGetTeam(player)
    if (team) {
      var teamId = team.getId().toString()
      synotaRecordTeamStage(server, teamId, stage)
      var onlineMembers = team.getOnlineMembers()
      onlineMembers.forEach(function (member) {
        var hadBefore = synotaHasStage(member, stage)
        synotaGrantSinglePlayer(member, stage)
        synotaComputeAndSyncHud(member)
        if (!hadBefore && !silent) {
          member.tell(Text.gold('★ ').append(Text.translate('synota.stage.unlocked_party', label).gold().bold()))
        }
      })
      return
    }
  }

  var addedSingle = synotaGrantSinglePlayer(player, stage)
  synotaComputeAndSyncHud(player)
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
  player.server.runCommandSilent('synota toast ' + player.username + ' unlock +1 Curios Slot Unlocked | Permanent [' + slotType + '] accessory slot added')
  player.tell(Text.lightPurple('✦ Frontier Milestone: You unlocked +1 permanent Curios [' + slotType + '] accessory slot!'))
  return true
}

function synotaCheckHybridSynergies(player) {
  var techT2 = global.SYNOTA_STAGES.PLAYER_TECH.T2
  var magicT2 = global.SYNOTA_STAGES.PLAYER_MAGIC.T2
  var earlyHybrid = global.SYNOTA_STAGES.HYBRID.EARLY
  if (AStages.playerHasStage(player, techT2) && AStages.playerHasStage(player, magicT2) && !AStages.playerHasStage(player, earlyHybrid)) {
    synotaGrantSinglePlayer(player, earlyHybrid)
    player.tell(Text.lightPurple('✦ Dual Mastery Achieved! Early Magitech Synergy is now unlocked!'))
  }

  var techT4 = global.SYNOTA_STAGES.PLAYER_TECH.T4
  var magicT4 = global.SYNOTA_STAGES.PLAYER_MAGIC.T4
  var apexHybrid = global.SYNOTA_STAGES.HYBRID.APEX
  if (AStages.playerHasStage(player, techT4) && AStages.playerHasStage(player, magicT4) && !AStages.playerHasStage(player, apexHybrid)) {
    synotaGrantSinglePlayer(player, apexHybrid)
    player.tell(Text.gold('★ Dual Apex Mastery Achieved! Apex Magitech Convergence is now unlocked!'))
  }
}

// Keep KubeJS stages, FTB Teams, synota_core HUD, Hybrid synergies, and idempotent Curios unlocks synced
AStageEvents.added(function (event) {
  var player = event.player
  var stage = event.stage
  if (!player || !stage) return

  if (!player.stages.has(stage)) {
    player.stages.add(stage)
  }

  var uid = player.uuid.toString()
  if (_synotaSilentSync[uid]) {
    return
  }

  synotaComputeAndSyncHud(player)
  synotaFireMilestoneHud(player, stage)

  if (stage == global.SYNOTA_STAGES.CURIOS.T1) {
    synotaGrantCuriosSlotOnce(player, global.SYNOTA_STAGES.CURIOS.T1, 'synota_curios_t1_granted', 'charm')
  } else if (stage == global.SYNOTA_STAGES.CURIOS.T2) {
    synotaGrantCuriosSlotOnce(player, global.SYNOTA_STAGES.CURIOS.T2, 'synota_curios_t2_granted', 'charm')
  } else if (stage == global.SYNOTA_STAGES.CURIOS.T4) {
    synotaGrantCuriosSlotOnce(player, global.SYNOTA_STAGES.CURIOS.T4, 'synota_curios_t4_granted', 'charm')
  }

  if (
    stage == global.SYNOTA_STAGES.PLAYER_TECH.T2 ||
    stage == global.SYNOTA_STAGES.PLAYER_MAGIC.T2 ||
    stage == global.SYNOTA_STAGES.PLAYER_TECH.T4 ||
    stage == global.SYNOTA_STAGES.PLAYER_MAGIC.T4
  ) {
    synotaCheckHybridSynergies(player)
  }

  if (global.SYNOTA_PARTY_STAGES.indexOf(stage) !== -1) {
    var team = synotaGetTeam(player)
    if (team) {
      var teamId = team.getId().toString()
      synotaRecordTeamStage(player.server, teamId, stage)
      var label = synotaGetStageLabel(stage)
      team.getOnlineMembers().forEach(function (member) {
        if (member.uuid.toString() !== uid) {
          var memberAdded = synotaGrantSinglePlayer(member, stage)
          synotaComputeAndSyncHud(member)
          if (memberAdded && stage != global.SYNOTA_STAGES.TEAM_TIERS.T0) {
            member.tell(Text.gold('★ ').append(Text.translate('synota.stage.unlocked_party', label).gold().bold()))
          }
        }
      })
    }
  }
})

// Starter guidebooks/trinkets auto-injected by mods on first join (swept at 5t & 25t once only)
var SYNOTA_STARTER_SWEEP_IDS = [
  'patchouli:guide_book',
  'tconstruct:materials_and_you',
  'ars_nouveau:worn_notebook',
  'botania:lexicon',
  'enigmaticlegacy:the_acknowledgment',
  'enigmaticlegacy:enigmatic_amulet',
  'enigmaticlegacy:cursed_ring',
  'aether:book_of_lore',
  'hexerei:book_of_shadows',
]

function synotaSweepStarterBooks(player) {
  if (!player || player.level.isClientSide()) return
  if (player.persistentData.getBoolean('synota_starter_swept')) return
  var inv = player.inventory
  var removed = false
  for (var i = 0; i < inv.getContainerSize(); i++) {
    var st = inv.getItem(i)
    if (!st.isEmpty() && SYNOTA_STARTER_SWEEP_IDS.indexOf(st.id) !== -1) {
      inv.setItem(i, Item.of('minecraft:air'))
      removed = true
    }
  }
  if (removed) {
    player.inventoryMenu.broadcastChanges()
  }
}

// First-join onboarding + offline party stage catch-up + HUD sync on login
PlayerEvents.loggedIn(function (event) {
  var player = event.player
  var server = event.server
  var uid = player.uuid.toString()

  if (!player.persistentData.getBoolean('synota_initialized')) {
    player.persistentData.putBoolean('synota_initialized', true)
    player.persistentData.putBoolean('synota_starter_swept', false)
    synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T0, true, true)
    // Wave 6 P0: Sweep auto-granted mod starter books/trinkets at 5t & 25t so players spawn
    // completely empty-handed, then set synota_starter_swept = true so crafted books stay untouched.
    var joinUuid = player.uuid
    server.scheduleInTicks(5, function () {
      var p5 = server.getPlayerList().getPlayer(joinUuid)
      if (p5) synotaSweepStarterBooks(p5)
    })
    server.scheduleInTicks(25, function () {
      var p25 = server.getPlayerList().getPlayer(joinUuid)
      if (p25) {
        synotaSweepStarterBooks(p25)
        p25.persistentData.putBoolean('synota_starter_swept', true)
      }
    })
    player.tell(Text.translate('synota.welcome.title').gold().bold())
    player.tell(Text.translate('synota.welcome.subtitle').gray())
    server.runCommandSilent('synota toast ' + player.username + ' info Frontier Guild Induction | Press N for Quests · K for Skill Tree')
  } else {
    _synotaSilentSync[uid] = true
    try {
      synotaGrantSinglePlayer(player, global.SYNOTA_STAGES.TEAM_TIERS.T0)
    } finally {
      delete _synotaSilentSync[uid]
    }
  }

  var team = synotaGetTeam(player)
  if (team && server.persistentData.contains('synota_team_stages')) {
    var teamId = team.getId().toString()
    var teamMap = server.persistentData.getCompound('synota_team_stages')
    if (teamMap.contains(teamId)) {
      var stagesObj = teamMap.getCompound(teamId)
      _synotaSilentSync[uid] = true
      try {
        global.SYNOTA_PARTY_STAGES.forEach(function (stage) {
          if (stagesObj.getBoolean(stage)) {
            var added = synotaGrantSinglePlayer(player, stage)
            if (added) {
              var label = synotaGetStageLabel(stage)
              player.tell(Text.translate('synota.stage.synced_login', label).yellow())
            }
          }
        })
      } finally {
        delete _synotaSilentSync[uid]
      }
    }
  }

  synotaComputeAndSyncHud(player)
})

// NOTE (Wave 4 P0): Terraria-style 100:1 coin auto-condensation is handled exclusively
// by synota_core's WalletCoinCondenser on ground pickup and Wallet deposit.
// Main-inventory PlayerEvents.inventoryChanged auto-conversion hooks were intentionally removed
// so players can freely break down coins and hold >100 coins of any tier in their inventory.

// Right-click custom Synota progression items
ItemEvents.rightClicked('synota:guild_initiation_seal', function (event) {
  var player = event.player
  if (player.level.isClientSide()) return

  if (AStages.playerHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T1)) {
    player.tell(Text.yellow('Your party has already unlocked Tier 1: The Frontier & Forges! Claim the Tier 0 Capstone in your Questbook (N) for bonus rewards.'))
    return
  }

  // Keep the Soulbound Seal so players can still claim the Questbook Capstone reward cleanly
  synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T1, true, false)
  player.tell(Text.green('Iron, Tin, Silver & Lead ores, Tinkers Smelteries, Apprentice Magic & Market Tier 1 are now unlocked!'))
  player.tell(Text.gray('Tip: Keep your Guild Initiation Seal to claim the Capstone Mastery Tome & 5 Silver in your Questbook (N)!'))
})

function synotaApplyCatchUp(player, item, targetStage, prereqStages, label) {
  if (AStages.playerHasStage(player, targetStage)) {
    player.tell(Text.yellow('You have already unlocked ' + label + '! Charter was not consumed.'))
    return
  }

  item.count--
  var uid = player.uuid.toString()
  _synotaSilentSync[uid] = true
  try {
    prereqStages.forEach(function (st) {
      synotaGrantSinglePlayer(player, st)
    })
  } finally {
    delete _synotaSilentSync[uid]
  }
  synotaGrantStage(player, targetStage, false, false)
  player.server.runCommandSilent('playsound minecraft:entity.player.levelup player ' + player.username + ' ~ ~ ~ 0.8 1.2')
}

ItemEvents.rightClicked('synota:guild_catchup_t1', function (event) {
  var player = event.player
  if (player.level.isClientSide()) return
  synotaApplyCatchUp(
    player,
    event.item,
    global.SYNOTA_STAGES.TEAM_TIERS.T1,
    [global.SYNOTA_STAGES.TEAM_TIERS.T0],
    'Tier 1: The Frontier & Forges'
  )
})

ItemEvents.rightClicked('synota:guild_catchup_t2', function (event) {
  var player = event.player
  if (player.level.isClientSide()) return
  synotaApplyCatchUp(
    player,
    event.item,
    global.SYNOTA_STAGES.TEAM_TIERS.T2,
    [
      global.SYNOTA_STAGES.TEAM_TIERS.T0,
      global.SYNOTA_STAGES.TEAM_TIERS.T1,
      global.SYNOTA_STAGES.BOSSES.T1,
    ],
    'Tier 2: Sky & Steel'
  )
})

ItemEvents.rightClicked('synota:guild_catchup_t3', function (event) {
  var player = event.player
  if (player.level.isClientSide()) return
  synotaApplyCatchUp(
    player,
    event.item,
    global.SYNOTA_STAGES.TEAM_TIERS.T3,
    [
      global.SYNOTA_STAGES.TEAM_TIERS.T0,
      global.SYNOTA_STAGES.TEAM_TIERS.T1,
      global.SYNOTA_STAGES.BOSSES.T1,
      global.SYNOTA_STAGES.TEAM_TIERS.T2,
      global.SYNOTA_STAGES.BOSSES.T2,
    ],
    'Tier 3: Scorched Depths'
  )
})

ItemEvents.rightClicked('synota:guild_catchup_t4', function (event) {
  var player = event.player
  if (player.level.isClientSide()) return
  synotaApplyCatchUp(
    player,
    event.item,
    global.SYNOTA_STAGES.TEAM_TIERS.T4,
    [
      global.SYNOTA_STAGES.TEAM_TIERS.T0,
      global.SYNOTA_STAGES.TEAM_TIERS.T1,
      global.SYNOTA_STAGES.BOSSES.T1,
      global.SYNOTA_STAGES.TEAM_TIERS.T2,
      global.SYNOTA_STAGES.BOSSES.T2,
      global.SYNOTA_STAGES.TEAM_TIERS.T3,
      global.SYNOTA_STAGES.BOSSES.T3,
    ],
    'Tier 4: Void & Mastery'
  )
})

ItemEvents.rightClicked('synota:perk_reroll_token', function (event) {
  var player = event.player
  var item = event.item
  var server = event.server
  if (player.level.isClientSide()) return

  item.count--
  server.runCommandSilent('synota skills addreroll ' + player.username + ' 1')
  server.runCommandSilent('synota toast ' + player.username + ' unlock +1 Perk Reroll Point | Press K -> Reroll Lv to redo any past level')
  player.tell(Text.gold('✦ Absorbed Fateweaver Reroll Token: +1 Reroll Point! Press K -> Reroll Lv to redo any past level\'s perk.'))
})

ItemEvents.rightClicked('synota:skill_tome_minor', function (event) {
  var player = event.player
  var item = event.item
  var server = event.server
  if (player.level.isClientSide()) return

  item.count--
  server.runCommandSilent('synota skills levelup ' + player.username + ' held 1')
  server.runCommandSilent('synota toast ' + player.username + ' unlock Combat Mastery Tome | +1 Level Draft queued (press K)')
  player.tell(Text.aqua('✦ Absorbed Frontier Mastery Tome: +1 Roguelike Combat Level for your held weapon style (up to Tier cap). Press K to draft 1 of 3 upgrades!'))
})

ItemEvents.rightClicked('synota:skill_tome_major', function (event) {
  var player = event.player
  var item = event.item
  var server = event.server
  if (player.level.isClientSide()) return

  item.count--
  server.runCommandSilent('synota skills levelup ' + player.username + ' all 1')
  server.runCommandSilent('puffish_skills points add ' + player.username + ' puffish_skills:mining 1')
  server.runCommandSilent('puffish_skills points add ' + player.username + ' puffish_skills:farming 1')
  server.runCommandSilent('puffish_skills points add ' + player.username + ' puffish_skills:exploration 1')
  server.runCommandSilent('synota toast ' + player.username + ' unlock Grand Mastery Absorbed | +1 All Combat Tracks & +1 Life Skill Points')
  player.tell(Text.lightPurple('✦ Absorbed Grand Frontier Mastery Tome: +1 Level across Melee, Ranged, Magic & Defense (press K to draft) and +1 Mining/Farming/Exploration points (P)!'))
})

ItemEvents.rightClicked('synota:guild_respec_scroll', function (event) {
  var player = event.player
  var item = event.item
  var server = event.server
  if (player.level.isClientSide()) return

  item.count--
  server.runCommandSilent('synota skills respec ' + player.username)
  server.runCommandSilent('puffish_skills skills reset ' + player.username + ' puffish_skills:mining')
  server.runCommandSilent('puffish_skills skills reset ' + player.username + ' puffish_skills:farming')
  server.runCommandSilent('puffish_skills skills reset ' + player.username + ' puffish_skills:exploration')
  server.runCommandSilent('synota toast ' + player.username + ' info Combat & Life Skills Reset | Fresh 3-card drafts queued (press K)')
  player.tell(Text.gold('✦ Guild Respec Scroll activated: All Combat perks cleared and re-queued for fresh 3-card drafts (press K), and Mining/Farming/Exploration points refunded (P)!'))
})

ItemEvents.rightClicked('synota:frontier_boss_trophy', function (event) {
  var player = event.player
  if (player.level.isClientSide()) return

  // Anti-skip: must have unlocked Tier 1 before claiming Tier 2
  if (!AStages.playerHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T1)) {
    player.tell(Text.red('✖ You must unlock Tier 1: The Frontier & Forges before claiming Tier 2!'))
    return
  }

  var unlockedTier = false
  if (!AStages.playerHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T2)) {
    synotaGrantStage(player, global.SYNOTA_STAGES.BOSSES.T1, true, false)
    synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T2, true, false)
    unlockedTier = true
  }

  // Personal Curios slot works even if a co-op teammate already unlocked Tier 2 for the party!
  var unlockedCurios = synotaGrantCuriosSlotOnce(player, global.SYNOTA_STAGES.CURIOS.T1, 'synota_curios_t1_granted', 'charm')

  if (unlockedTier) {
    player.tell(Text.gold('★ Tier 2: Sky & Steel unlocked! The Aether portal, Diamond/Emerald/Nickel harvesting & Tier 2 gear are now open!'))
    player.tell(Text.gray('Tip: Keep/share this Trophy so every teammate can claim the Tier 1 Boss Gate Questbook rewards (or sell extra Trophies in the Shipping Bin!).'))
  } else if (!unlockedCurios) {
    player.tell(Text.yellow('Tier 2 & your Tier 1 Curios Slot are already claimed! Share this Trophy with teammates or sell extra Trophies in the Shipping Bin for Gold.'))
  }
})

ItemEvents.rightClicked('synota:sun_spirit_trophy', function (event) {
  var player = event.player
  if (player.level.isClientSide()) return

  // Anti-skip: must have unlocked Tier 2 before claiming Tier 3
  if (!AStages.playerHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T2)) {
    player.tell(Text.red('✖ You must unlock Tier 2: Sky & Steel before claiming Tier 3!'))
    return
  }

  var unlockedTier = false
  if (!AStages.playerHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T3)) {
    synotaGrantStage(player, global.SYNOTA_STAGES.BOSSES.T2, true, false)
    synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T3, true, false)
    unlockedTier = true
  }

  var unlockedCurios = synotaGrantCuriosSlotOnce(player, global.SYNOTA_STAGES.CURIOS.T2, 'synota_curios_t2_granted', 'charm')

  if (unlockedTier) {
    player.tell(Text.gold('★ Tier 3: Scorched Depths unlocked! The Sealed Nether Portal (Incendium), Netherite & Tier 3 Tech/Magic are now open!'))
    player.tell(Text.gray('Tip: Keep/share this Trophy so every teammate can claim the Tier 2 Boss Gate Questbook rewards (or sell extra Trophies in the Shipping Bin!).'))
  } else if (!unlockedCurios) {
    player.tell(Text.yellow('Tier 3 & your Tier 2 Curios Slot are already claimed! Share this Trophy with teammates or sell extra Trophies in the Shipping Bin.'))
  }
})

ItemEvents.rightClicked('synota:nether_lord_trophy', function (event) {
  var player = event.player
  if (player.level.isClientSide()) return

  // Anti-skip: requires Tier 3 AND either Tech III or Magic III mastery (per PROGRESSION_CONTRACT)
  if (!AStages.playerHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T3)) {
    player.tell(Text.red('✖ You must unlock Tier 3: Scorched Depths before claiming Tier 4!'))
    return
  }

  var hasT3Branch =
    AStages.playerHasStage(player, global.SYNOTA_STAGES.PLAYER_TECH.T3) ||
    AStages.playerHasStage(player, global.SYNOTA_STAGES.PLAYER_MAGIC.T3)
  if (!hasT3Branch) {
    player.tell(Text.red('✖ Unlock Tech III (Logistics Core Seal) or Magic III (Spirit Conduit Seal) before unsealing The End!'))
    return
  }

  if (AStages.playerHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T4)) {
    player.tell(Text.yellow('Tier 4: Void & Mastery is already unlocked! Share this Trophy with teammates or sell extra Trophies in the Shipping Bin.'))
    return
  }

  synotaGrantStage(player, global.SYNOTA_STAGES.BOSSES.T3, true, false)
  synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T4, true, false)
  player.tell(Text.darkPurple('★ Tier 4: Void & Mastery unlocked! The Sealed End Portal (Nullscape) & Tier 4 Mastery are now open!'))
  player.tell(Text.gray('Tip: Keep/share this Trophy so teammates can claim the Tier 3 Boss Gate Questbook rewards!'))
})

ItemEvents.rightClicked('synota:void_guardian_trophy', function (event) {
  var player = event.player
  var item = event.item
  if (player.level.isClientSide()) return

  if (!synotaHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T4)) {
    player.tell(Text.red('✖ You must unlock Tier 4: Void & Mastery before claiming Tier 5!'))
    return
  }

  var unlockedTier = false
  if (!synotaHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T5)) {
    var hasT4Branch =
      synotaHasStage(player, global.SYNOTA_STAGES.PLAYER_TECH.T4) ||
      synotaHasStage(player, global.SYNOTA_STAGES.PLAYER_MAGIC.T4)
    if (!hasT4Branch) {
      player.tell(Text.red('✖ Unlock Tech IV (Quantum Singularity Seal) or Magic IV (Archmage Astral Seal) before unlocking Tier 5!'))
      return
    }
    if (item.count < 2) {
      player.tell(Text.red('✖ Hold at least 2 Void Guardian Trophies (from defeating 2+ Tier 4 Guardians) to unlock Tier 5!'))
      return
    }
    synotaGrantStage(player, global.SYNOTA_STAGES.BOSSES.T4, true, false)
    synotaGrantStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T5, true, false)
    unlockedTier = true
  }

  // Personal Curios slot works even if a co-op teammate already unlocked Tier 5 for the party!
  var unlockedCurios = synotaGrantCuriosSlotOnce(player, global.SYNOTA_STAGES.CURIOS.T4, 'synota_curios_t4_granted', 'charm')

  if (unlockedTier) {
    player.tell(Text.gold('★ Tier 5: Magitech Convergence unlocked! Unite Science & Arcana to forge the Convergence Catalyst!'))
    player.tell(Text.gray('Tip: Keep/share your Void Guardian Trophies so teammates can claim their Tier 4 Boss Gate Questbook rewards & +1 Curios Slot!'))
  } else if (!unlockedCurios) {
    player.tell(Text.yellow('Tier 5 & your Tier 4 Curios Slot are already claimed! Share extra Trophies with teammates or sell them in the Shipping Bin.'))
  }
})

ItemEvents.rightClicked('synota:apex_guild_trophy', function (event) {
  var player = event.player
  var server = event.server
  if (player.level.isClientSide()) return

  if (!synotaHasStage(player, global.SYNOTA_STAGES.TEAM_TIERS.T5)) {
    player.tell(Text.red('✖ You must unlock Tier 5: Magitech Convergence before claiming Hall of Fame honors!'))
    return
  }

  if (synotaHasStage(player, global.SYNOTA_STAGES.BOSSES.T5)) {
    player.tell(Text.gold('★ Your party is already enshrined in the Frontier Guild Hall of Fame! Claim the Tier 5 Apex Finale in your Questbook (N).'))
    return
  }

  synotaGrantStage(player, global.SYNOTA_STAGES.BOSSES.T5, true, false)
  server.runCommandSilent('synota banner @a milestone 5 HALL OF FAME | ' + player.username + ' conquered Magitech Convergence — Frontier Guild Legend!')
  player.tell(Text.gold('★ Frontier Guild Hall of Fame achieved! Claim your 5 Platinum & Mastery Tomes in Chapter 5!'))
})

// Tier 1 Frontier Boss victory broadcast + cinematic Boss Triumph Banner!
var TIER1_FRONTIER_BOSSES = [
  'mowziesmobs:ferrous_wroughtnaut',
  'mowziesmobs:frostmaw',
  'mowziesmobs:umvuthi',
  'bosses_of_mass_destruction:void_blossom',
]

function synotaResolveBossKillerName(entity, source) {
  if (source) {
    if (source.player) return source.player.username
    if (source.actual && source.actual.isPlayer()) return source.actual.username
  }
  try {
    var nearest = entity.level.getNearestPlayer(entity, 48)
    if (nearest) return nearest.username
  } catch (err) {
    // Fallback below
  }
  return 'a Frontier Party'
}

global.synotaResolveBossKillerName = synotaResolveBossKillerName

EntityEvents.death(function (event) {
  var entity = event.entity
  var source = event.source
  var server = event.server
  if (!entity || !server) return

  var entityType = entity.type
  if (TIER1_FRONTIER_BOSSES.indexOf(entityType) === -1) return

  var killerName = synotaResolveBossKillerName(entity, source)
  var bossName = entity.displayName.string
  server.runCommandSilent('synota banner @a boss 2 GUARDIAN FELLED | ' + bossName + ' slain by ' + killerName + ' · Claim Trophy for Tier II!')
  server.tell(
    Text.gold('⚔ ')
      .append(Text.yellow(killerName).bold())
      .append(Text.gold(' defeated Frontier Guardian ' + bossName + '! Claim the Trophy in your Questbook (or right-click it) to unlock Tier 2!'))
  )
})
