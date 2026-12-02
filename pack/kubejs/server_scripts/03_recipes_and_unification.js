// priority: 700
// Cohesive Phase 1-4 cross-mod tags, P0 Tier 0-2 progression recipe fixes,
// Pre-Nether Tier 2 bridges, Lightman's Currency cleanup, and Phase 3-4 Branch Proof recipes.
// NOTE: Catch-Up Charters (guild_catchup_t1/t2/t3/t4) are intentionally uncraftable (Market-only).

ServerEvents.tags('item', function (event) {
  event.add('synota:hearty_meals', [
    'farmersdelight:beef_stew',
    'farmersdelight:chicken_soup',
    'farmersdelight:vegetable_soup',
    'farmersdelight:fish_stew',
    'farmersdelight:fried_rice',
    'farmersdelight:pumpkin_soup',
    'farmersdelight:baked_cod_stew',
    'farmersdelight:noodle_soup',
    'farmersdelight:pasta_with_meatballs',
    'farmersdelight:pasta_with_mutton_chop',
    'farmersdelight:roast_chicken',
    'farmersdelight:ratatouille',
    'farmersdelight:mushroom_rice',
    'minecraft:mushroom_stew',
    'minecraft:rabbit_stew',
    'minecraft:beetroot_soup',
  ])

  // Any Tier 4 Cataclysm Guardian signature drop feeds into the Tier 5 Convergence Catalyst
  event.add('synota:cataclysm_t4_drops', [
    'cataclysm:void_core',
    'cataclysm:witherite_ingot',
    'cataclysm:abyssal_egg',
    'cataclysm:remnant_skull',
    'cataclysm:cursium_ingot',
    'cataclysm:essence_of_the_storm',
  ])
})

ServerEvents.recipes(function (event) {
  // =========================================================================
  // 0. LIGHTMAN'S CURRENCY CLEANUP (Keep ONLY our 4 Terraria Coins!)
  // =========================================================================
  var removedLightmansCoins = [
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
  ]

  removedLightmansCoins.forEach(function (itemId) {
    event.remove({ output: itemId })
    event.remove({ input: itemId })
  })
  event.remove({ type: 'lightmanscurrency:coin_mint' })

  // Remove decorative Dusty Decorations duplicates of functional questbook items
  // so players never accidentally craft decorative-only versions of Farmer's Delight tools.
  event.remove({ output: 'dustydecorations:knife_and_cutting_board' })
  event.remove({ output: 'dustydecorations:cooking_pot' })

  // =========================================================================
  // 1. TIER 0: PRIMITIVE HOMESTEAD (Zero Iron / Zero Diamond Softlocks!)
  // =========================================================================

  // Tier 0 Copper-based Cooking Pot (Iron Ore is gated to Tier 1!)
  event.remove({ output: 'farmersdelight:cooking_pot' })
  event.shaped('farmersdelight:cooking_pot', [
    'BSB',
    'CWC',
    'CCC',
  ], {
    B: 'minecraft:brick',
    S: 'minecraft:wooden_shovel',
    C: 'minecraft:copper_ingot',
    W: 'minecraft:bowl',
  }).id('synota:crafting/cooking_pot_copper_t0')

  // Classic Iron Cooking Pot retained as an alternate recipe for Tier 1+
  event.shaped('farmersdelight:cooking_pot', [
    'BSB',
    'IWI',
    'III',
  ], {
    B: 'minecraft:brick',
    S: 'minecraft:wooden_shovel',
    I: '#forge:ingots/iron',
    W: 'minecraft:water_bucket',
  }).id('synota:crafting/cooking_pot_iron_alt')

  // Tier 0 Bounty Board (replaces Diamond requirement with Copper + Wood + Paper)
  event.remove({ output: 'bountiful:bountyboard' })
  event.shaped('bountiful:bountyboard', [
    'PLP',
    'ACA',
    'PLP',
  ], {
    P: '#minecraft:planks',
    L: '#minecraft:logs',
    A: 'minecraft:paper',
    C: 'minecraft:copper_ingot',
  }).id('synota:crafting/bountyboard_copper_t0')

  // Accessible Tier 0 Shipping Bin (Wood + Copper + Wooden Barrel)
  event.remove({ output: 'shippingbin:shipping_bin' })
  event.shaped('shippingbin:shipping_bin', [
    'CTC',
    'PBP',
    'PPP',
  ], {
    C: 'minecraft:copper_ingot',
    T: '#minecraft:trapdoors',
    P: '#minecraft:planks',
    B: '#forge:barrels/wooden',
  }).id('synota:crafting/shipping_bin')

  // Tier 0 Capstone: Guild Initiation Seal (bridges Primitive Homestead -> Tier 1 Frontier)
  event.shaped('synota:guild_initiation_seal', [
    ' C ',
    'FPB',
    ' L ',
  ], {
    C: 'minecraft:copper_ingot',
    F: 'minecraft:flint',
    P: 'minecraft:paper',
    B: '#synota:hearty_meals',
    L: 'minecraft:leather',
  }).id('synota:crafting/guild_initiation_seal')

  // =========================================================================
  // 2. TIER 1: THE FRONTIER & FORGES (Overworld Magic & Metallurgy Bridges)
  // =========================================================================

  // Frontier Alloying Bridge (Tier 1 Bronze without requiring Thermal Expansion machines yet)
  event.shapeless(Item.of('thermal:bronze_ingot', 4), [
    'minecraft:copper_ingot',
    'minecraft:copper_ingot',
    'minecraft:copper_ingot',
    '#forge:ingots/tin',
    '#minecraft:coals',
  ]).id('synota:crafting/primitive_bronze_alloy')

  // Economy-balanced Waystone (Terraria-scale Silver Coins + Warp Stone + Obsidian)
  event.remove({ output: 'waystones:waystone' })
  event.shaped('waystones:waystone', [
    ' S ',
    'GWG',
    'OOO',
  ], {
    S: 'minecraft:stone_bricks',
    G: 'lightmanscurrency:coin_iron',
    W: 'waystones:warp_stone',
    O: 'minecraft:obsidian',
  }).id('synota:crafting/balanced_waystone')

  // P0 Tier 1 Magic Stations — Overworld-craftable without Nether/Diamond softlocks
  event.remove({ output: 'irons_spellbooks:scroll_forge' })
  event.shaped('irons_spellbooks:scroll_forge', [
    'DDD',
    'EAE',
    'CCC',
  ], {
    D: 'minecraft:polished_deepslate',
    E: 'irons_spellbooks:arcane_essence',
    A: 'minecraft:amethyst_block',
    C: 'minecraft:copper_ingot',
  }).id('synota:crafting/scroll_forge_tier1')

  event.remove({ output: 'irons_spellbooks:arcane_anvil' })
  event.shaped('irons_spellbooks:arcane_anvil', [
    'AAA',
    ' E ',
    'SVS',
  ], {
    A: 'minecraft:amethyst_block',
    E: 'irons_spellbooks:arcane_essence',
    S: 'minecraft:polished_deepslate',
    V: 'minecraft:anvil',
  }).id('synota:crafting/arcane_anvil_tier1')

  event.remove({ output: 'irons_spellbooks:alchemist_cauldron' })
  event.shaped('irons_spellbooks:alchemist_cauldron', [
    'I I',
    'ICI',
    'EGE',
  ], {
    I: '#forge:ingots/iron',
    C: 'minecraft:cauldron',
    E: 'irons_spellbooks:arcane_essence',
    G: '#forge:ingots/gold',
  }).id('synota:crafting/alchemist_cauldron_tier1')

  event.remove({ output: 'ars_nouveau:enchanting_apparatus' })
  event.shaped('ars_nouveau:enchanting_apparatus', [
    'NSN',
    'GAG',
    'NSN',
  ], {
    N: '#forge:nuggets/gold',
    S: 'ars_nouveau:sourcestone',
    G: '#forge:ingots/gold',
    A: 'ars_nouveau:source_gem_block',
  }).id('synota:crafting/enchanting_apparatus_tier1')

  // Tech I Mastery Proof: Foundry Mastery Seal (Tinkers + Thermal metallurgy)
  event.shaped('synota:tech_proof_t1', [
    'SGS',
    'BMB',
    'SIS',
  ], {
    S: 'tconstruct:seared_bricks',
    G: 'thermal:copper_gear',
    B: 'thermal:bronze_ingot',
    M: 'minecraft:copper_block',
    I: 'minecraft:iron_ingot',
  }).id('synota:crafting/tech_proof_t1')

  // Magic I Mastery Proof: Arcane Initiate Seal (Ars Nouveau + Iron's Spells)
  event.shaped('synota:magic_proof_t1', [
    'EAE',
    'SIG',
    'EAE',
  ], {
    E: 'irons_spellbooks:arcane_essence',
    A: 'ars_nouveau:source_gem',
    S: 'irons_spellbooks:common_ink',
    I: 'minecraft:gold_ingot',
    G: 'minecraft:amethyst_shard',
  }).id('synota:crafting/magic_proof_t1')

  // =========================================================================
  // 3. TIER 2: SKY & STEEL (Pre-Nether Aether & Ars Bridges + T2 Proofs)
  // =========================================================================

  // Pre-Nether Glowstone synthesis (enables building the Tier 2 Aether Portal before Tier 3 Nether!)
  event.shaped(Item.of('minecraft:glowstone_dust', 4), [
    'RGR',
    'GAG',
    'RGR',
  ], {
    R: 'minecraft:redstone',
    G: '#forge:nuggets/gold',
    A: 'minecraft:amethyst_shard',
  }).id('synota:crafting/pre_nether_glowstone_dust')

  // Pre-Nether Ars Nouveau Apprentice Spell Book (uses ars_nouveau:book_upgrade to preserve spells & NBT!)
  event.remove({ id: 'ars_nouveau:apprentice_spell_book_upgrade' })
  event.custom({
    type: 'ars_nouveau:book_upgrade',
    pattern: [
      '   ',
      ' y ',
      '   ',
    ],
    key: {
      y: { item: 'ars_nouveau:spell_book' },
    },
    ingredients: [
      { item: 'ars_nouveau:novice_spell_book' },
      { item: 'minecraft:obsidian' },
      { item: 'minecraft:diamond' },
      { item: 'minecraft:diamond' },
      { item: 'aether:zanite_gemstone' },
      { item: 'aether:zanite_gemstone' },
      { item: 'aether:ambrosium_shard' },
      { item: 'aether:ambrosium_shard' },
      { item: 'ars_nouveau:source_gem_block' },
    ],
    result: { item: 'ars_nouveau:apprentice_spell_book' },
  }).id('synota:crafting/apprentice_spell_book_tier2')

  // Tech II Mastery Proof: Industrial Alloy Seal (Thermal Automation)
  event.shaped('synota:tech_proof_t2', [
    'ISI',
    'RMR',
    'IGI',
  ], {
    I: '#forge:ingots/invar',
    S: 'thermal:signalum_ingot',
    R: 'thermal:rf_coil',
    M: 'thermal:machine_frame',
    G: '#forge:gears/iron',
  }).id('synota:crafting/tech_proof_t2')

  // Magic II Mastery Proof: Verdant Mana Seal (Botania + Ars + Aether)
  event.shaped('synota:magic_proof_t2', [
    'ATA',
    'RSR',
    'EGE',
  ], {
    A: 'aether:ambrosium_shard',
    T: 'botania:terrasteel_ingot',
    R: 'botania:rune_mana',
    S: 'ars_nouveau:source_gem_block',
    E: 'irons_spellbooks:arcane_essence',
    G: 'aether:enchanted_gravitite',
  }).id('synota:crafting/magic_proof_t2')

  // =========================================================================
  // 4. TIER 3: SCORCHED DEPTHS (Phase 3 Branch Proof Recipes)
  // =========================================================================

  // Tech III Mastery Proof: Logistics Core Seal (Refined Storage + Ender IO + Industrial Foregoing)
  event.shaped('synota:tech_proof_t3', [
    'DVP',
    'SRS',
    'PVD',
  ], {
    D: 'enderio:dark_steel_ingot',
    V: 'enderio:vibrant_alloy_ingot',
    P: 'industrialforegoing:plastic',
    S: 'industrialforegoing:pink_slime_ingot',
    R: 'refinedstorage:advanced_processor',
  }).id('synota:crafting/tech_proof_t3')

  // Magic III Mastery Proof: Spirit Conduit Seal (Occultism + Malum + Botania + Forbidden & Arcanus)
  event.shaped('synota:magic_proof_t3', [
    'IMN',
    'CEC',
    'NMI',
  ], {
    I: 'occultism:iesnium_ingot',
    M: 'malum:soul_stained_steel_ingot',
    N: 'forbidden_arcanus:deorum_ingot',
    C: 'forbidden_arcanus:arcane_crystal',
    E: 'botania:elementium_ingot',
  }).id('synota:crafting/magic_proof_t3')

  // =========================================================================
  // 5. TIERS 4 & 5: VOID & MASTERY -> MAGITECH CONVERGENCE (Phase 4)
  // Guarded with runtime item check so branch boots cleanly before/after Agent 2's
  // Phase 4 registration in 00_synota_items.js. Catch-Up Charters stay Market-only!
  // =========================================================================

  var synotaHasItem = function (id) {
    try {
      var stack = Item.of(id)
      return stack && !stack.isEmpty()
    } catch (e) {
      return false
    }
  }

  // Tech IV Mastery Proof: Quantum Singularity Seal (Mekanism Polonium/Atomic + End Steel + RS)
  if (synotaHasItem('synota:tech_proof_t4')) {
    event.shaped('synota:tech_proof_t4', [
      'AUA',
      'PCP',
      'ERE',
    ], {
      A: 'mekanism:alloy_atomic',
      U: 'mekanism:ultimate_control_circuit',
      P: 'mekanism:pellet_polonium',
      C: 'mekanism:hdpe_sheet',
      E: 'enderio:end_steel_ingot',
      R: 'refinedstorage:advanced_processor',
    }).id('synota:crafting/tech_proof_t4')
  }

  // Magic IV Mastery Proof: Archmage Astral Seal (Botania Gaia + Hephaestus + Occultism + Iron's Spells)
  if (synotaHasItem('synota:magic_proof_t4')) {
    event.shaped('synota:magic_proof_t4', [
      'GDG',
      'LSL',
      'IOI',
    ], {
      G: 'botania:gaia_ingot',
      D: 'forbidden_arcanus:dark_nether_star',
      L: 'botania:life_essence',
      S: 'forbidden_arcanus:stellarite_piece',
      I: 'irons_spellbooks:arcane_ingot',
      O: 'occultism:afrit_essence',
    }).id('synota:crafting/magic_proof_t4')
  }

  // Tier 5 Apex Finale: Magitech Convergence Catalyst (Unites Tech T4 + Magic T4 + Antimatter + Any T4 Cataclysm Guardian Drops)
  if (synotaHasItem('synota:convergence_catalyst') && synotaHasItem('synota:tech_proof_t4') && synotaHasItem('synota:magic_proof_t4')) {
    event.shaped('synota:convergence_catalyst', [
      'CAC',
      'TSM',
      'CGC',
    ], {
      C: '#synota:cataclysm_t4_drops',
      A: 'mekanism:pellet_antimatter',
      T: 'synota:tech_proof_t4',
      S: 'forbidden_arcanus:dark_nether_star',
      M: 'synota:magic_proof_t4',
      G: 'botania:gaia_ingot',
    }).id('synota:crafting/convergence_catalyst')
  }
})
