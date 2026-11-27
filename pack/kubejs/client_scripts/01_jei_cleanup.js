// priority: 90
// JEI Cleanup: Hide disabled OP Enigmatic Legacy items, AE2 conduits (Zero AE2 rule),
// deprecated items, and suppressed duplicate Occultism Silver Ores.

JEIEvents.hideItems(function (event) {
  var hiddenItems = [
    // Disabled Enigmatic Legacy items (curated balance & death-stakes protection)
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

    // Zero AE2 cleanliness (Refined Storage only)
    'enderio:me_conduit',
    'enderio:dense_me_conduit',

    // Suppressed duplicate worldgen ores & deprecated items
    'occultism:silver_ore',
    'occultism:silver_ore_deepslate',
    'mekanism:tin_ore',
    'mekanism:deepslate_tin_ore',
    'mekanism:lead_ore',
    'mekanism:deepslate_lead_ore',
    'industrialforegoing:tinydryrubber',
  ]

  hiddenItems.forEach(function (itemId) {
    event.hide(itemId)
  })
})
