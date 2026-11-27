// priority: 100
// Clean Tier, Progression & Terraria-Scale Coin tooltips for JEI and Inventory clarity

ItemEvents.tooltip(function (event) {
  var addNote = function (items, colorFn, text) {
    items.forEach(function (id) {
      event.add(id, colorFn(text))
    })
  }

  addNote(
    ['lightmanscurrency:coin_iron'],
    function (t) { return Text.gray(t) },
    'Worth 100 Copper coins'
  )

  addNote(
    ['lightmanscurrency:coin_gold'],
    function (t) { return Text.gray(t) },
    'Worth 100 Silver coins'
  )

  addNote(
    ['lightmanscurrency:coin_emerald'],
    function (t) { return Text.gray(t) },
    'Worth 100 Gold coins'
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
      'synota:tech_proof_t4',
    ],
    function (t) { return Text.yellow(t) },
    '⚙ Tier 4 Tech Branch: Quantum & Antimatter (Requires Tier 4: Void & Mastery)'
  )

  addNote(
    [
      'synota:magic_proof_t4',
    ],
    function (t) { return Text.lightPurple(t) },
    '✦ Tier 4 Magic Branch: Gaia & Hephaestus Mastery (Requires Tier 4: Void & Mastery)'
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

  addNote(
    [
      'hexerei:mixing_cauldron',
      'hexerei:book_of_shadows',
      'hexerei:mahogany_broom',
      'hexerei:willow_broom',
      'hexerei:witch_hazel_broom',
    ],
    function (t) { return Text.lightPurple(t) },
    '✦ Tier 1–2 Magic: Hexerei Witchcraft, Herbs & Flying Brooms'
  )

  addNote(
    [
      'ars_elemental:fire_focus',
      'ars_elemental:water_focus',
      'ars_elemental:air_focus',
      'ars_elemental:earth_focus',
      'ars_elemental:mark_of_mastery',
      'ars_elemental:caster_bag',
    ],
    function (t) { return Text.lightPurple(t) },
    '✦ Tier 2–4 Magic: Ars Elemental Schools & Archmage Mastery'
  )

  addNote(
    [
      'bloodmagic:altar',
      'bloodmagic:soulforge',
      'bloodmagic:alchemytable',
      'bloodmagic:alchemicalreactionchamber',
      'bloodmagic:masterritualstone',
      'bloodmagic:etherealslate',
      'bloodmagic:ingot_hellforged',
    ],
    function (t) { return Text.darkRed(t) },
    '✦ Tier 3–4 Magic: Blood Magic Altars, Rituals & Demon Will (Feeds Magic IV!)'
  )

  addNote(
    [
      'deep_aether:skyjade',
      'deep_aether:stratus_ingot',
      'aether_redux:veridium_ingot',
    ],
    function (t) { return Text.gold(t) },
    '⚔ Tier 2: Deep Aether & Aether Redux — Expanded Sky Realm Metallurgy'
  )

  addNote(
    [
      'deeperdarker:heart_of_the_deep',
      'deeperdarker:warden_carapace',
      'deeperdarker:resonarium',
      'deeperdarker:soul_elytra',
      'deeperdarker:sculk_transmitter',
    ],
    function (t) { return Text.darkAqua(t) },
    '◆ Tier 3–4 Dimension: The Otherside (Deeper and Darker — Ancient City Portal)'
  )

  addNote(
    [
      'ends_delight:end_stove',
      'ends_delight:dragon_meat_stew',
      'ends_delight:grilled_shulker',
    ],
    function (t) { return Text.darkPurple(t) },
    '★ Tier 4 Culinary: End\'s Delight (Supports Hands-On Delight 3D Cooking!)'
  )

  addNote(
    [
      'naturescompass:naturescompass',
      'explorerscompass:explorerscompass',
    ],
    function (t) { return Text.aqua(t) },
    '◆ Frontier Exploration Tool — Locate Terralith Biomes & Modded Structures'
  )
})
