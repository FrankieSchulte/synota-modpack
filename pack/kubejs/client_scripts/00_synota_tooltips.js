// priority: 100
// Clean Tier, Progression & Terraria-Scale Coin tooltips for JEI and Inventory clarity

ItemEvents.tooltip(function (event) {
  var addNote = function (items, colorFn, text) {
    items.forEach(function (id) {
      event.add(id, colorFn(text))
    })
  }

  addNote(
    [
      'lightmanscurrency:coin_copper',
      'lightmanscurrency:coin_iron',
      'lightmanscurrency:coin_gold',
      'lightmanscurrency:coin_emerald',
    ],
    function (t) { return Text.gray(t) },
    '100 Copper = 1 Silver · 100 Silver = 1 Gold · 100 Gold = 1 Platinum (Auto-Converts!)'
  )

  addNote(
    [
      'shippingbin:shipping_bin',
      'bountiful:bountyboard',
      'farmersdelight:cooking_pot',
    ],
    function (t) { return Text.green(t) },
    '★ Tier 0: Primitive Homestead — Core Economy & Survival (Copper-Craftable!)'
  )

  addNote(
    [
      'tconstruct:seared_melter',
      'tconstruct:smeltery_controller',
      'thermal:bronze_ingot',
      'thermal:copper_gear',
    ],
    function (t) { return Text.yellow(t) },
    '⚙ Tier 1 Tech Branch: Foundry & Flux (Requires Tier 1: Frontier)'
  )

  addNote(
    [
      'irons_spellbooks:scroll_forge',
      'irons_spellbooks:inscription_table',
      'irons_spellbooks:arcane_anvil',
      'irons_spellbooks:alchemist_cauldron',
      'irons_spellbooks:copper_spell_book',
      'ars_nouveau:novice_spell_book',
      'ars_nouveau:imbuement_chamber',
      'ars_nouveau:enchanting_apparatus',
    ],
    function (t) { return Text.lightPurple(t) },
    '✦ Tier 1 Magic Branch: Apprentice Arcana (Overworld-Craftable at Tier 1!)'
  )

  addNote(
    [
      'waystones:waystone',
      'minecraft:iron_pickaxe',
      'minecraft:iron_sword',
    ],
    function (t) { return Text.aqua(t) },
    '◆ Unlocks at Tier 1: The Frontier & Forges'
  )

  addNote(
    [
      'minecraft:diamond_pickaxe',
      'minecraft:diamond_sword',
      'minecraft:diamond_chestplate',
      'aether:altar',
      'aether:freezer',
      'aether:zanite_gemstone',
      'aether:enchanted_gravitite',
    ],
    function (t) { return Text.gold(t) },
    '⚔ Unlocks at Tier 2: Sky & Steel (Defeat a Frontier Guardian)'
  )

  addNote(
    [
      'thermal:machine_frame',
      'thermal:machine_pulverizer',
      'thermal:machine_furnace',
      'thermal:machine_smelter',
      'thermal:dynamo_stirling',
      'thermal:energy_duct',
      'mob_grinding_utils:saw',
      'pipez:item_pipe',
      'pipez:energy_pipe',
      'synota:tech_proof_t2',
    ],
    function (t) { return Text.yellow(t) },
    '⚙ Tier 2 Tech Branch: Thermal Automation (Requires Tier 2: Sky & Steel)'
  )

  addNote(
    [
      'botania:mana_pool',
      'botania:mana_spreader',
      'botania:runic_altar',
      'botania:terra_plate',
      'botania:terrasteel_ingot',
      'botania:lexicon',
      'ars_nouveau:apprentice_spell_book',
      'synota:magic_proof_t2',
    ],
    function (t) { return Text.lightPurple(t) },
    '✦ Tier 2 Magic Branch: Source & Mana Automation (Pre-Nether Ready!)'
  )

  addNote(
    [
      'enderio:alloy_smelter',
      'enderio:sag_mill',
      'enderio:powered_spawner',
      'enderio:refined_storage_conduit',
      'industrialforegoing:machine_frame_pity',
      'industrialforegoing:dissolution_chamber',
      'industrialforegoing:mob_crusher',
      'industrialforegoing:ore_laser_base',
      'refinedstorage:controller',
      'refinedstorage:disk_drive',
      'refinedstorage:crafting_grid',
      'refinedstorageaddons:wireless_crafting_grid',
      'laserio:laser_node',
      'hostilenetworks:sim_chamber',
      'hostilenetworks:loot_fabricator',
      'productivebees:advanced_oak_beehive',
      'synota:tech_proof_t3',
    ],
    function (t) { return Text.yellow(t) },
    '⚙ Tier 3 Tech Branch: Conduits & Digital Storage (Requires Tier 3: Scorched Depths)'
  )

  addNote(
    [
      'occultism:dictionary_of_spirits',
      'occultism:storage_controller',
      'occultism:dimensional_mineshaft',
      'occultism:iesnium_ingot',
      'malum:spirit_altar',
      'malum:spirit_crucible',
      'malum:soul_stained_steel_ingot',
      'forbidden_arcanus:hephaestus_forge',
      'forbidden_arcanus:arcane_crystal',
      'forbidden_arcanus:orb_of_temporary_flight',
      'botania:alfheim_portal',
      'botania:elementium_ingot',
      'synota:magic_proof_t3',
    ],
    function (t) { return Text.lightPurple(t) },
    '✦ Tier 3 Magic Branch: Spirits & Soul Alchemy (Requires Tier 3: Scorched Depths)'
  )

  addNote(
    [
      'rsinfinitybooster:infinity_card',
    ],
    function (t) { return Text.aqua(t) },
    '◆ Late Tier 3 Tech — Unlimited Same-Dimension Wireless Grid Range (2,000 FE/t)'
  )

  addNote(
    [
      'rsinfinitybooster:dimension_card',
      'botania:gaia_ingot',
      'forbidden_arcanus:eternal_stella',
      'forbidden_arcanus:dark_nether_star',
    ],
    function (t) { return Text.darkPurple(t) },
    '★ Tier 4: Void & Mastery — Endgame Artifact / Cross-Dimension Logistics'
  )

  addNote(
    [
      'mekanism:metallurgic_infuser',
      'mekanism:enrichment_chamber',
      'mekanism:osmium_compressor',
      'mekanism:digital_miner',
      'mekanism:atomic_disassembler',
      'mekanism:mekasuit_helmet',
      'mekanism:mekasuit_bodyarmor',
      'mekanism:mekasuit_pants',
      'mekanism:mekasuit_boots',
      'mekanism:pellet_polonium',
      'mekanism:pellet_antimatter',
      'mekanism:sps_casing',
      'mekanismgenerators:fission_reactor_casing',
      'mekanismgenerators:fusion_reactor_controller',
    ],
    function (t) { return Text.yellow(t) },
    '⚙ Tier 4 Tech Branch: Quantum & Antimatter (Requires Tier 4: Void & Mastery)'
  )

  addNote(
    [
      'synota:convergence_catalyst',
    ],
    function (t) { return Text.gold(t) },
    '✦ Tier 5 Apex Finale — Unites Quantum Tech (T4) & Archmage Magic (T4)!'
  )

  addNote(
    [
      'enigmaticlegacy:cursed_ring',
    ],
    function (t) { return Text.red(t) },
    '☠ Optional High-Risk Challenge Relic (Opt-In Tier 3 Craft — Never Forced on Join!)'
  )

  addNote(
    [
      'productivebees:upgrade_simulator',
    ],
    function (t) { return Text.green(t) },
    '★ Server-Friendly QoL: Simulates bee pollination inside the hive for peak co-op TPS!'
  )

  addNote(
    [
      'animalweights:magnifying_glass',
    ],
    function (t) { return Text.green(t) },
    '★ Inspect livestock weight, health & care conditions (Higher weight = richer drops!)'
  )
})
