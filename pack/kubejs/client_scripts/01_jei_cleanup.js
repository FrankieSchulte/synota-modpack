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

    // Unused Lightman's Currency coins, chocolate coins, coin piles, coin blocks & Coin Mint
    // (Keep only our 4 Terraria coins: coin_copper, coin_iron, coin_gold, coin_emerald!)
    'lightmanscurrency:coin_diamond',
    'lightmanscurrency:coin_netherite',
    'lightmanscurrency:coin_ancient',
    'lightmanscurrency:coinmint',
    'lightmanscurrency:coin_chocolate_copper',
    'lightmanscurrency:coin_chocolate_iron',
    'lightmanscurrency:coin_chocolate_gold',
    'lightmanscurrency:coin_chocolate_emerald',
    'lightmanscurrency:coin_chocolate_diamond',
    'lightmanscurrency:coin_chocolate_netherite',
    'lightmanscurrency:coinpile_copper',
    'lightmanscurrency:coinpile_iron',
    'lightmanscurrency:coinpile_gold',
    'lightmanscurrency:coinpile_emerald',
    'lightmanscurrency:coinpile_diamond',
    'lightmanscurrency:coinpile_netherite',
    'lightmanscurrency:coinpile_chocolate_copper',
    'lightmanscurrency:coinpile_chocolate_iron',
    'lightmanscurrency:coinpile_chocolate_gold',
    'lightmanscurrency:coinpile_chocolate_emerald',
    'lightmanscurrency:coinpile_chocolate_diamond',
    'lightmanscurrency:coinpile_chocolate_netherite',
    'lightmanscurrency:coinblock_copper',
    'lightmanscurrency:coinblock_iron',
    'lightmanscurrency:coinblock_gold',
    'lightmanscurrency:coinblock_emerald',
    'lightmanscurrency:coinblock_diamond',
    'lightmanscurrency:coinblock_netherite',
    'lightmanscurrency:coinblock_chocolate_copper',
    'lightmanscurrency:coinblock_chocolate_iron',
    'lightmanscurrency:coinblock_chocolate_gold',
    'lightmanscurrency:coinblock_chocolate_emerald',
    'lightmanscurrency:coinblock_chocolate_diamond',
    'lightmanscurrency:coinblock_chocolate_netherite',

    // Decorative Dusty Decorations duplicates of functional Farmer's Delight quest items
    'dustydecorations:knife_and_cutting_board',
    'dustydecorations:cooking_pot',
  ]

  hiddenItems.forEach(function (itemId) {
    event.hide(itemId)
  })
})
