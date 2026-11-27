// priority: 675
// Curated & Strict Enigmatic Legacy Integration:
// 1. Suppresses Day-1 free spawn grants (Ring of the Seven Curses, Enigmatic Amulet, The Acknowledgment)
//    so the Seven Curses stays 100% opt-in and death-stakes / Tier 0 pacing stay intact.
// 2. Removes recipes for OP / creative-flight / death-bypass / hunger-breaking items disabled in enigmaticlegacy-common.omniconf.
// 3. Adds clean Tier 3 opt-in recipes for Ring of the Seven Curses and The Acknowledgment.

var SYNOTA_DISABLED_ENIGMATIC_ITEMS = [
  'enigmaticlegacy:enigmatic_amulet',
  'enigmaticlegacy:ascension_amulet',
  'enigmaticlegacy:deception_amulet',
  'enigmaticlegacy:escape_scroll',
  'enigmaticlegacy:heaven_scroll',
  'enigmaticlegacy:fabulous_scroll',
  'enigmaticlegacy:extradimensional_eye',
  'enigmaticlegacy:forbidden_fruit',
  'enigmaticlegacy:the_cube',
  'enigmaticlegacy:desolation_ring',
  'enigmaticlegacy:the_infinitum',
  'enigmaticlegacy:astral_breaker',
  'enigmaticlegacy:etherium_helmet',
  'enigmaticlegacy:etherium_chestplate',
  'enigmaticlegacy:etherium_leggings',
  'enigmaticlegacy:etherium_boots',
  'enigmaticlegacy:etherium_pickaxe',
  'enigmaticlegacy:etherium_axe',
  'enigmaticlegacy:etherium_shovel',
  'enigmaticlegacy:etherium_sword',
  'enigmaticlegacy:etherium_scythe',
]

PlayerEvents.loggedIn(function (event) {
  var player = event.player
  var pData = player.persistentData

  // Pre-mark Enigmatic Legacy starter-gift persistent keys so it never grants Day-1 freebies
  pData.putBoolean('enigmaticlegacy.cursedgift', true)
  pData.putBoolean('enigmaticlegacy.firstjoin', true)
  pData.putBoolean('enigmaticlegacy.patchouliforce', true)

  // One-time cleanup on very first join in case EnigmaticEventHandler ran before KubeJS on tick 0
  if (!pData.getBoolean('synota_el_spawn_cleaned')) {
    pData.putBoolean('synota_el_spawn_cleaned', true)
    player.server.scheduleInTicks(1, function () {
      var starterGifts = [
        'enigmaticlegacy:cursed_ring',
        'enigmaticlegacy:enigmatic_amulet',
        'enigmaticlegacy:the_acknowledgment',
      ]
      starterGifts.forEach(function (itemId) {
        for (var slot = 0; slot < player.inventory.slots; slot++) {
          var stack = player.inventory.getStackInSlot(slot)
          if (stack && !stack.isEmpty() && stack.id === itemId) {
            player.inventory.setStackInSlot(slot, Item.empty)
          }
        }
      })
    })
  }
})

ServerEvents.recipes(function (event) {
  SYNOTA_DISABLED_ENIGMATIC_ITEMS.forEach(function (itemId) {
    event.remove({ output: itemId })
  })

  // Opt-in Tier 3 Ring of the Seven Curses (requires Nether materials — never forced on Day 1)
  event.shaped('enigmaticlegacy:cursed_ring', [
    'CNC',
    'BRB',
    'CGC',
  ], {
    C: 'minecraft:crying_obsidian',
    N: 'minecraft:netherite_scrap',
    B: 'minecraft:blaze_powder',
    R: 'enigmaticlegacy:golden_ring',
    G: 'minecraft:gold_ingot',
  }).id('synota:compat/enigmatic_opt_in_cursed_ring')

  // Craftable guidebook (The Acknowledgment)
  event.shapeless('enigmaticlegacy:the_acknowledgment', [
    'minecraft:book',
    'minecraft:gold_nugget',
    'minecraft:ender_pearl',
  ]).id('synota:compat/enigmatic_acknowledgment_book')
})
