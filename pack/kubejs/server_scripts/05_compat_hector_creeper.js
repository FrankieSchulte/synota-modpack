// priority: 500
// Rare 1-in-100 Hector Salamanca Creeper integration (paired with EMF creeper2.jem & synota sounds.json).
// Strictly Rhino ES5 (var-only, function() only).

var $Creeper = Java.loadClass('net.minecraft.world.entity.monster.Creeper')
var $Component = Java.loadClass('net.minecraft.network.chat.Component')
var HECTOR_SPAWN_CHANCE = 0.01 // 1 in 100 creepers
var HECTOR_NAME = 'Hector Salamanca'

function synotaIsHectorCreeper(entity) {
  if (!entity) return false
  if (entity.persistentData && entity.persistentData.getBoolean('synota_hector')) {
    return true
  }
  try {
    var cname = entity.getCustomName()
    if (cname != null && String(cname.getString()) == HECTOR_NAME) {
      return true
    }
  } catch (err) {}
  return false
}

function synotaPlayHectorSound(server, level, entity, soundId, volume) {
  if (!server || !level || !entity) return
  var dimObj = level.dimension
  var dim = (dimObj && typeof dimObj.location === 'function') ? String(dimObj.location()) : String(dimObj)
  var x = entity.x.toFixed(2)
  var y = entity.y.toFixed(2)
  var z = entity.z.toFixed(2)
  server.runCommandSilent(
    'execute in ' + dim + ' run playsound ' + soundId + ' hostile @a ' + x + ' ' + y + ' ' + z + ' ' + volume + ' 1.0'
  )
}

EntityEvents.spawned('minecraft:creeper', function (event) {
  var entity = event.entity
  if (!entity || !entity.level || entity.level.isClientSide()) return
  var pdata = entity.persistentData
  if (!pdata || pdata.getBoolean('synota_hector_rolled')) return
  pdata.putBoolean('synota_hector_rolled', true)

  if (Math.random() < HECTOR_SPAWN_CHANCE) {
    pdata.putBoolean('synota_hector', true)
    try {
      if (entity.getCustomName() == null) {
        entity.setCustomName($Component.literal(HECTOR_NAME))
        entity.setCustomNameVisible(false)
      }
    } catch (err) {}
  }
})

EntityEvents.hurt(function (event) {
  var entity = event.entity
  if (!entity || !entity.level || entity.level.isClientSide()) return
  if (String(entity.type) != 'minecraft:creeper') return
  if (!synotaIsHectorCreeper(entity)) return
  synotaPlayHectorSound(entity.server, entity.level, entity, 'synota:entity.hector_creeper.hurt', '1.15')
})

PlayerEvents.tick(function (event) {
  var player = event.player
  if (!player || !player.level || player.level.isClientSide()) return
  if (player.age % 4 !== 0) return

  var creepers = player.level.getEntitiesOfClass($Creeper, player.boundingBox.inflate(16.0))
  if (!creepers || creepers.isEmpty()) return

  for (var i = 0; i < creepers.size(); i++) {
    var creeper = creepers.get(i)
    if (!synotaIsHectorCreeper(creeper)) continue

    var swelling = false
    try {
      swelling = creeper.getSwellDir() > 0 || creeper.isIgnited()
    } catch (err) {
      try {
        swelling = creeper.nbt.getByte('ignited') == 1
      } catch (err2) {}
    }

    var pdata = creeper.persistentData
    var wasPrimed = pdata.getBoolean('synota_hector_primed')
    if (swelling && !wasPrimed) {
      pdata.putBoolean('synota_hector_primed', true)
      synotaPlayHectorSound(player.server, player.level, creeper, 'synota:entity.hector_creeper.fuse', '1.35')
    } else if (!swelling && wasPrimed) {
      pdata.putBoolean('synota_hector_primed', false)
    }
  }
})
