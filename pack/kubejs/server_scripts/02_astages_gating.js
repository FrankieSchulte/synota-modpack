// priority: 800
// Valheim / Terraria-style Hybrid Hard Gating powered by AStages 2.5.3-1.21.1
// NeoForge 1.21.1 / KubeJS 2101.7 (strict ES5 var-only discipline)
// Players can freely explore biomes and pick up/store locked loot in chests,
// but must clear Tier/Boss gates to harvest higher ores, wield gated gear, or enter sealed dimensions.

function synotaSafe(label, fn) {
  try {
    fn()
  } catch (err) {
    console.error('[Synota AStages] Failed registering ' + label + ': ' + err)
  }
}

function synotaRestrictOre(id, stage, oreBlockId, disguiseBlockId) {
  synotaSafe(id, function () {
    var oreBlock = Block.getBlock(oreBlockId)
    var disguiseBlock = Block.getBlock(disguiseBlockId)
    if (!oreBlock || !disguiseBlock) {
      console.warn('[Synota AStages] Skipping missing block in ' + id + ': ' + oreBlockId)
      return
    }
    AStages.addRestrictionForOre(id, stage, oreBlock.defaultBlockState(), disguiseBlock.defaultBlockState())
      .matchAllBlockStates()
      .affectPlayerActions()
  })
}

global.synota._synotaGatedItems = {}
global.synota._synotaGatedByStage = {}

function synotaRecordStageItems(stage, itemIds) {
  if (!global.synota._synotaGatedByStage[stage]) {
    global.synota._synotaGatedByStage[stage] = []
  }
  var bucket = global.synota._synotaGatedByStage[stage]
  for (var i = 0; i < itemIds.length; i++) {
    bucket.push(itemIds[i])
  }
}

function synotaResolveItems(itemIds, stage) {
  var resolved = []
  var resolvedIds = []
  itemIds.forEach(function (itemId) {
    if (global.synota._synotaGatedItems[itemId]) return
    if (!Item.exists(itemId)) {
      console.warn('[Synota AStages] Skipping unknown item ID: ' + itemId)
      return
    }
    var stack = Item.of(itemId)
    if (stack && !stack.isEmpty()) {
      global.synota._synotaGatedItems[itemId] = true
      resolved.push(stack.item)
      resolvedIds.push(itemId)
    } else {
      console.warn('[Synota AStages] Skipping unknown item ID: ' + itemId)
    }
  })
  if (stage && resolvedIds.length > 0) {
    synotaRecordStageItems(stage, resolvedIds)
  }
  return resolved
}

function synotaShortTierLabel(tierLabel) {
  var m = String(tierLabel || '').match(/Tier\s+\d+/)
  return m ? m[0] : 'Locked'
}

function synotaRestrictItemsSoftLoot(id, stage, tierLabel, itemIds) {
  synotaSafe(id, function () {
    var items = synotaResolveItems(itemIds, stage)
    if (items.length === 0) return
    var shortTier = synotaShortTierLabel(tierLabel)
    var r = AStages.addRestrictionForItem(id, stage, items[0])
    for (var i = 1; i < items.length; i++) {
      r.restrict(items[i])
    }
    r.allowPickup()
      .allowInventoryStorage()
      .allowContainerStorage()
      .showInRecipeViewer()
      .globalHiddenMessage(function () { return Text.red('Unfamiliar Item (' + shortTier + ')') })
      .useMessage(function () { return Text.red('✖ Locked: Requires ' + tierLabel + ' to use.') })
      .attackMessage(function () { return Text.red('✖ Locked: Requires ' + tierLabel + ' to wield.') })
      .placeMessage(function () { return Text.red('✖ Locked: Requires ' + tierLabel + ' to place.') })
      .breakMessage(function () { return Text.red('✖ Locked: Requires ' + tierLabel + ' to mine with this.') })
  })
}

function synotaRestrictArmorSoftLoot(id, stage, tierLabel, armorIds) {
  synotaSafe(id, function () {
    var items = synotaResolveItems(armorIds, stage)
    if (items.length === 0) return
    var shortTier = synotaShortTierLabel(tierLabel)
    var r = AStages.addRestrictionForArmor(id, stage, items[0])
    for (var i = 1; i < items.length; i++) {
      r.restrict(items[i])
    }
    r.allowPickup()
      .allowInventoryStorage()
      .allowContainerStorage()
      .showInRecipeViewer()
      .globalHiddenMessage(function () { return Text.red('Unfamiliar Item (' + shortTier + ')') })
      .useMessage(function () { return Text.red('✖ Locked: Requires ' + tierLabel + ' to equip.') })
  })
}

// KubeJS 2101.7 native registry scan (Item.getTypeList() returns List<String>)
function synotaCollectModItemIds(namespace, filterFn) {
  var matches = []
  try {
    var prefix = namespace + ':'
    var keys = Item.getTypeList()
    for (var i = 0; i < keys.size(); i++) {
      var fullId = '' + keys.get(i)
      if (fullId.indexOf(prefix) === 0) {
        var path = fullId.substring(prefix.length)
        if (filterFn(path, fullId)) {
          matches.push(fullId)
        }
      }
    }
  } catch (err) {
    console.warn('[Synota AStages] Registry scan skipped for ' + namespace + ': ' + err)
  }
  return matches
}

function synotaHasAnySuffix(path, suffixes) {
  for (var i = 0; i < suffixes.length; i++) {
    if (path.endsWith(suffixes[i])) return true
  }
  return false
}

function synotaHasAnySubstr(path, parts) {
  for (var i = 0; i < parts.length; i++) {
    if (path.indexOf(parts[i]) !== -1) return true
  }
  return false
}

var SYNOTA_ARMOR_SUFFIXES = [
  '_helmet', '_chestplate', '_leggings', '_boots',
  '_chest', '_pants', '_shoes',
  '_hood', '_cape', '_bottoms', '_mask', '_crown',
  '_robe', '_robes', '_cloak', '_bodyarmor',
]

var SYNOTA_GEAR_SUFFIXES = [
  '_sword', '_pickaxe', '_axe', '_shovel', '_hoe',
  '_greatsword', '_katana', '_spear', '_lance', '_hammer',
  '_dagger', '_scythe', '_claymore', '_bow', '_crossbow',
  '_staff', '_wand', '_blade', '_claws', '_gauntlet',
  '_paxel', '_mace', '_knife', '_sickle', '_saw',
]

function synotaIsArmorPath(path) {
  return synotaHasAnySuffix(path, SYNOTA_ARMOR_SUFFIXES)
}

function synotaIsGearPath(path) {
  return synotaHasAnySuffix(path, SYNOTA_GEAR_SUFFIXES)
}

global.synota.synotaSafe = synotaSafe
global.synota.synotaRestrictOre = synotaRestrictOre
global.synota.synotaRestrictItemsSoftLoot = synotaRestrictItemsSoftLoot
global.synota.synotaRestrictArmorSoftLoot = synotaRestrictArmorSoftLoot
global.synota.synotaCollectModItemIds = synotaCollectModItemIds
global.synota.synotaHasAnySuffix = synotaHasAnySuffix
global.synota.synotaHasAnySubstr = synotaHasAnySubstr
global.synota.synotaIsArmorPath = synotaIsArmorPath
global.synota.synotaIsGearPath = synotaIsGearPath

// =========================================================================
// 1. SEALED DIMENSION GATES
// =========================================================================
synotaSafe('synota/dim_nether', function () {
  AStages.addRestrictionForDimension('synota/dim_nether', global.synota.SYNOTA_STAGES.TEAM_TIERS.T3, 'minecraft:the_nether')
    .enterMessage(function () { return Text.red('✖ The Nether Portal is sealed! Defeat the Aether Sun Spirit (Tier 3: Scorched Depths) to enter.') })
})

synotaSafe('synota/dim_end', function () {
  AStages.addRestrictionForDimension('synota/dim_end', global.synota.SYNOTA_STAGES.TEAM_TIERS.T4, 'minecraft:the_end')
    .enterMessage(function () { return Text.darkPurple('✖ The End Portal is sealed! Conquer Tier 3 Nether Bosses (Tier 4: Void & Mastery) to enter.') })
})

// =========================================================================
// 2. TIER 0 -> TIER 1 HARD GATES (tier_1_frontier)
// =========================================================================
var T1 = global.synota.SYNOTA_STAGES.TEAM_TIERS.T1
var T1_LABEL = 'Tier 1: The Frontier & Forges'

// Canonical Tier 1 Ores (Iron, Tin, Silver, Lead, Spinel)
synotaRestrictOre('synota/ore_iron', T1, 'minecraft:iron_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_iron', T1, 'minecraft:deepslate_iron_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_tin', T1, 'mekanism:tin_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_tin', T1, 'mekanism:deepslate_tin_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_mi_tin', T1, 'modern_industrialization:tin_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_mi_deepslate_tin', T1, 'modern_industrialization:deepslate_tin_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_cc_tin', T1, 'caverns_and_chasms:tin_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_cc_deepslate_tin', T1, 'caverns_and_chasms:deepslate_tin_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_silver', T1, 'occultism:silver_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_silver', T1, 'occultism:silver_ore_deepslate', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_cc_silver', T1, 'caverns_and_chasms:silver_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_cc_deepslate_silver', T1, 'caverns_and_chasms:deepslate_silver_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_lead', T1, 'mekanism:lead_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_lead', T1, 'mekanism:deepslate_lead_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_mi_lead', T1, 'modern_industrialization:lead_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_mi_deepslate_lead', T1, 'modern_industrialization:deepslate_lead_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_cc_spinel', T1, 'caverns_and_chasms:spinel_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_cc_deepslate_spinel', T1, 'caverns_and_chasms:deepslate_spinel_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_scguns_anthralite', T1, 'scguns:anthralite_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_scguns_deepslate_anthralite', T1, 'scguns:deepslate_anthralite_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_scguns_sulfur', T1, 'scguns:sulfur_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_scguns_deepslate_sulfur', T1, 'scguns:deepslate_sulfur_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_scguns_phosphorite', T1, 'scguns:phosphorite', 'minecraft:stone')
synotaRestrictOre('synota/ore_scguns_rich_phosphorite', T1, 'scguns:rich_phosphorite', 'minecraft:stone')

synotaRestrictItemsSoftLoot('synota/t1_iron_tools', T1, T1_LABEL, [
  'minecraft:iron_pickaxe',
  'minecraft:iron_axe',
  'minecraft:iron_shovel',
  'minecraft:iron_hoe',
  'minecraft:iron_sword',
  'epicfight:iron_greatsword',
  'epicfight:iron_spear',
  'epicfight:iron_tachi',
  'epicfight:iron_longsword',
  'epicfight:iron_dagger',
  'wom:iron_greataxe',
  'wom:iron_staff',
  'wom:golden_greataxe',
  'wom:golden_staff',
])

synotaRestrictArmorSoftLoot('synota/t1_iron_armor', T1, T1_LABEL, [
  'minecraft:iron_helmet',
  'minecraft:iron_chestplate',
  'minecraft:iron_leggings',
  'minecraft:iron_boots',
  'wom:golden_chrono',
  'wom:golden_kit',
  'wom:golden_mokassin',
  'wom:golden_monocle',
])

var t1MekToolsItems = synotaCollectModItemIds('mekanismtools', function (path) {
  if (path == 'iron_paxel') return true
  return (path.indexOf('lapis_lazuli_') === 0 || path.indexOf('bronze_') === 0) && !synotaIsArmorPath(path)
})
synotaRestrictItemsSoftLoot('synota/t1_mekanism_tools', T1, T1_LABEL, t1MekToolsItems)

var t1MekToolsArmor = synotaCollectModItemIds('mekanismtools', function (path) {
  return (path.indexOf('lapis_lazuli_') === 0 || path.indexOf('bronze_') === 0) && synotaIsArmorPath(path)
})
synotaRestrictArmorSoftLoot('synota/t1_mekanism_tools_armor', T1, T1_LABEL, t1MekToolsArmor)

// Productive Metalworks Foundry controllers (all colors), Silent Gear & Just Dire Things T1
var t1FoundryControllers = synotaCollectModItemIds('productivemetalworks', function (path) {
  return path.endsWith('_foundry_controller')
})
synotaRestrictItemsSoftLoot('synota/t1_foundry_controllers', T1, T1_LABEL, t1FoundryControllers)

// Gate ALL Waystones variants (waystones, sharestones, portstones, warp plates, warp/bound/return scrolls) to Tier 1
var t1AllWaystones = synotaCollectModItemIds('waystones', function (path) {
  return path != 'warp_dust' && path != 'blank_scroll' && path != 'attuned_shard'
})
synotaRestrictItemsSoftLoot('synota/t1_waystones_all', T1, T1_LABEL, t1AllWaystones)

synotaRestrictItemsSoftLoot('synota/t1_stations', T1, T1_LABEL, [
  'minecraft:enchanting_table',
  'productivemetalworks:casting_table',
  'productivemetalworks:casting_basin',
  'productivemetalworks:foundry_tap',
  'silentgear:alloy_forge',
  'justdirethings:gooblock_tier1',
  'irons_spellbooks:scroll_forge',
  'irons_spellbooks:inscription_table',
  'irons_spellbooks:arcane_anvil',
  'irons_spellbooks:alchemist_cauldron',
  'irons_spellbooks:copper_spell_book',
  'irons_spellbooks:iron_spell_book',
  'irons_spellbooks:rotten_spell_book',
  'irons_spellbooks:staff_of_the_nines',
  'ars_nouveau:novice_spell_book',
  'ars_nouveau:imbuement_chamber',
  'ars_nouveau:enchanting_apparatus',
  'ars_nouveau:scribes_table',
  'ars_nouveau:ritual_brazier',
  'ars_nouveau:alteration_table',
  'explorerscompass:explorerscompass',
  'hexerei:mixing_cauldron',
  'hexerei:book_of_shadows_altar',
  'hexerei:pestle_and_mortar',
  'hexerei:candle_dipper',
  'hexerei:crystal_ball',
  'hexerei:crow_flute',
  'hexerei:willow_altar',
  'hexerei:witch_hazel_altar',
  'sophisticatedbackpacks:iron_backpack',
  'sophisticatedbackpacks:gold_backpack',
])

synotaRestrictArmorSoftLoot('synota/t1_hexerei_armor', T1, T1_LABEL, [
  'hexerei:witch_helmet',
  'hexerei:witch_chestplate',
  'hexerei:witch_boots',
  'hexerei:mushroom_witch_hat',
])

// Wave 4 Tier 1 Additions: Silent Gear Metalworks casts, Simply Swords (iron/gold),
// Scorched Guns Tier 1 workbench/flintlocks/scrap guns, Iron's Gems 'n Jewelry,
// Functional Storage base drawers, Torchmaster & Apothic Enchanting basic shelves.
var t1SgearCasts = synotaCollectModItemIds('sgearmetalworks', function (path) {
  return path.endsWith('_cast')
})
synotaRestrictItemsSoftLoot('synota/t1_sgearmetalworks_casts', T1, T1_LABEL, t1SgearCasts)

var t1SimplySwords = synotaCollectModItemIds('simplyswords', function (path) {
  if (path == 'sword_on_a_stick') return true
  if (path.indexOf('/') !== -1) return false
  return (
    path.indexOf('iron_') === 0 ||
    path.indexOf('gold_') === 0 ||
    path.indexOf('bronze_') === 0 ||
    path.indexOf('copper_') === 0
  )
})
synotaRestrictItemsSoftLoot('synota/t1_simplyswords', T1, T1_LABEL, t1SimplySwords)

var t1FunctionalStorage = synotaCollectModItemIds('functionalstorage', function (path) {
  if (
    path == 'storage_controller' ||
    path == 'framed_storage_controller' ||
    path == 'controller_extension' ||
    path == 'framed_controller_extension' ||
    path == 'compacting_drawer' ||
    path == 'compacting_framed_drawer' ||
    path == 'simple_compacting_drawer' ||
    path == 'framed_simple_compacting_drawer' ||
    path == 'armory_cabinet' ||
    path == 'linking_tool' ||
    path == 'configuration_tool' ||
    path == 'copper_upgrade' ||
    path == 'void_upgrade' ||
    path == 'collector_upgrade' ||
    path == 'puller_upgrade' ||
    path == 'pusher_upgrade'
  ) {
    return true
  }
  if (path.indexOf('crimson_') === 0 || path.indexOf('warped_') === 0) return false
  return path.endsWith('_1') || path.endsWith('_2') || path.endsWith('_4')
})
synotaRestrictItemsSoftLoot('synota/t1_functionalstorage', T1, T1_LABEL, t1FunctionalStorage)

synotaRestrictItemsSoftLoot('synota/t1_wave4_stations_and_guns', T1, T1_LABEL, [
  // Iron's Gems 'n Jewelry
  'irons_jewelry:jewelcrafting_station',
  'irons_jewelry:ring',
  'irons_jewelry:necklace',
  // Torchmaster
  'torchmaster:megatorch',
  'torchmaster:dreadlamp',
  'torchmaster:feral_flare_lantern',
  'torchmaster:frozen_pearl',
  // Apothic Enchanting Tier 1 table, basic shelves & seashelf entry (aligned with synota_core)
  'apothic_enchanting:apothic_enchanting_table',
  'apothic_enchanting:basic_bookshelf',
  'apothic_enchanting:stoneshelf',
  'apothic_enchanting:melonshelf',
  'apothic_enchanting:seashelf',
  'apothic_enchanting:infused_seashelf',
  'apothic_enchanting:scrap_tome',
  // Ars Additions Tier 1 utility charms & storage (aligned with synota_core)
  'ars_additions:handy_haversack',
  'ars_additions:xp_jar',
  'ars_additions:night_vision_charm',
  'ars_additions:water_breathing_charm',
  'ars_additions:powdered_snow_walk_charm',
  'ars_additions:golden_charm',
  'ars_additions:codex_entry',
  // Reliquary Tier 1 entry utilities (aligned with synota_core)
  'reliquary:apothecary_cauldron',
  'reliquary:apothecary_mortar',
  'reliquary:lantern_of_paranoia',
  'reliquary:sojourner_staff',
  'reliquary:harvest_rod',
  'reliquary:mercy_cross',
  'reliquary:mob_charm',
  'reliquary:mob_charm_belt',
  // Scorched Guns Tier 1 workbench, press, macerator, basic turret & flintlock/copper/scrap guns
  'scguns:gun_bench',
  'scguns:macerator',
  'scguns:mechanical_press',
  'scguns:basic_turret',
  'scguns:iron_bayonet',
  'scguns:flare_pistol',
  'scguns:flintlock_pistol',
  'scguns:musket',
  'scguns:blunderbuss',
  'scguns:handcannon',
  'scguns:doublet',
  'scguns:longarm',
  'scguns:fencer_carabine',
  'scguns:fencer_thumper',
  'scguns:repeating_musket',
  'scguns:teslock_rifle',
  'scguns:saketini',
  'scguns:saketini_ironport',
  'scguns:pax',
  'scguns:winnie',
  'scguns:winnie_millend',
  'scguns:callwell',
  'scguns:callwell_conversion',
  'scguns:callwell_terminal',
  'scguns:red_raydar',
  'scguns:arc_worker',
  'scguns:birdfeeder',
  'scguns:blooper',
  'scguns:boomstick',
  'scguns:bruiser',
  'scguns:llr_director',
  'scguns:makeshift_rifle',
  'scguns:rusty_gnat',
  'scguns:scrapper',
  'scguns:umax_pistol',
  'scguns:whistler',
])

synotaRestrictArmorSoftLoot('synota/t1_scguns_armor', T1, T1_LABEL, [
  'scguns:scrap_helmet',
  'scguns:scrap_chestplate',
  'scguns:scrap_leggings',
  'scguns:scrap_boots',
  'scguns:iron_mask',
  'scguns:brass_mask',
  'scguns:redcoat_hat',
  'scguns:redcoat_coat',
  'scguns:redcoat_pants',
  'scguns:redcoat_boots',
  'scguns:ridgetop',
])

// =========================================================================
// 3. TIER 1 -> TIER 2 HARD GATES (tier_2_sky_and_steel)
// =========================================================================
var T2 = global.synota.SYNOTA_STAGES.TEAM_TIERS.T2
var T2_LABEL = 'Tier 2: Sky & Steel (Defeat a Frontier Guardian Boss)'

synotaRestrictOre('synota/ore_diamond', T2, 'minecraft:diamond_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_diamond', T2, 'minecraft:deepslate_diamond_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_emerald', T2, 'minecraft:emerald_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_emerald', T2, 'minecraft:deepslate_emerald_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_oritech_nickel', T2, 'oritech:nickel_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_oritech_deepslate_nickel', T2, 'oritech:deepslate_nickel_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_mi_nickel', T2, 'modern_industrialization:nickel_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_mi_deepslate_nickel', T2, 'modern_industrialization:deepslate_nickel_ore', 'minecraft:cobbled_deepslate')
synotaRestrictOre('synota/ore_bic_diamond', T2, 'born_in_chaos_v1:infected_diamond_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_bic_deepslate_diamond', T2, 'born_in_chaos_v1:infected_deepslate_diamond_ore', 'minecraft:cobbled_deepslate')

synotaRestrictItemsSoftLoot('synota/t2_diamond_tools', T2, T2_LABEL, [
  'minecraft:diamond_pickaxe',
  'minecraft:diamond_axe',
  'minecraft:diamond_shovel',
  'minecraft:diamond_hoe',
  'minecraft:diamond_sword',
  'minecraft:mace',
  'epicfight:diamond_greatsword',
  'epicfight:diamond_spear',
  'epicfight:diamond_tachi',
  'epicfight:diamond_longsword',
  'epicfight:diamond_dagger',
  'epicfight:uchigatana',
])

synotaRestrictArmorSoftLoot('synota/t2_diamond_armor', T2, T2_LABEL, [
  'minecraft:diamond_helmet',
  'minecraft:diamond_chestplate',
  'minecraft:diamond_leggings',
  'minecraft:diamond_boots',
])

synotaRestrictItemsSoftLoot('synota/t2_magic_gear', T2, T2_LABEL, [
  'irons_spellbooks:gold_spell_book',
  'irons_spellbooks:diamond_spell_book',
  'irons_spellbooks:evoker_spell_book',
  'irons_spellbooks:villager_spell_book',
  'irons_spellbooks:druidic_spell_book',
  'ars_nouveau:apprentice_spell_book',
  'ars_nouveau:storage_lectern',
])

// =========================================================================
// 4. TIER 3 NETHER & SCORCHED DEPTHS GATES (tier_3_scorched_depths)
// =========================================================================
var T3 = global.synota.SYNOTA_STAGES.TEAM_TIERS.T3
var T3_LABEL = 'Tier 3: Scorched Depths (Defeat the Aether Sun Spirit)'

synotaRestrictOre('synota/ore_ancient_debris', T3, 'minecraft:ancient_debris', 'minecraft:netherrack')
synotaRestrictOre('synota/ore_crimson_iron', T3, 'silentgear:crimson_iron_ore', 'minecraft:netherrack')
synotaRestrictOre('synota/ore_blackstone_crimson_iron', T3, 'silentgear:blackstone_crimson_iron_ore', 'minecraft:blackstone')
synotaRestrictOre('synota/ore_cc_soul_silver', T3, 'caverns_and_chasms:soul_silver_ore', 'minecraft:soul_soil')

synotaRestrictItemsSoftLoot('synota/t3_netherite_tools', T3, T3_LABEL, [
  'minecraft:netherite_pickaxe',
  'minecraft:netherite_axe',
  'minecraft:netherite_shovel',
  'minecraft:netherite_hoe',
  'minecraft:netherite_sword',
  'epicfight:netherite_greatsword',
  'epicfight:netherite_spear',
  'epicfight:netherite_tachi',
  'epicfight:netherite_longsword',
  'epicfight:netherite_dagger',
])

synotaRestrictArmorSoftLoot('synota/t3_netherite_armor', T3, T3_LABEL, [
  'minecraft:netherite_helmet',
  'minecraft:netherite_chestplate',
  'minecraft:netherite_leggings',
  'minecraft:netherite_boots',
])

synotaRestrictItemsSoftLoot('synota/t3_magic_books', T3, T3_LABEL, [
  'irons_spellbooks:blaze_spell_book',
  'irons_spellbooks:necronomicon_spell_book',
])

// =========================================================================
// 5. TIER 4 ENDGAME SPELLBOOK ANTI-SKIP GATES (tier_4_void_mastery)
// =========================================================================
var T4 = global.synota.SYNOTA_STAGES.TEAM_TIERS.T4
var T4_LABEL = 'Tier 4: Void & Mastery (Conquer a Tier 3 Nether Lord)'

synotaRestrictItemsSoftLoot('synota/t4_archmage_books', T4, T4_LABEL, [
  'irons_spellbooks:netherite_spell_book',
  'irons_spellbooks:dragonskin_spell_book',
  'ars_nouveau:archmage_spell_book',
])
