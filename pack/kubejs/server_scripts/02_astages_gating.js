// priority: 800
// Valheim / Terraria-style Hybrid Hard Gating powered by AStages 2.5.3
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

global._synotaGatedItems = {}

function synotaResolveItems(itemIds) {
  var resolved = []
  itemIds.forEach(function (itemId) {
    if (global._synotaGatedItems[itemId]) return
    var stack = Item.of(itemId)
    if (stack && !stack.isEmpty()) {
      global._synotaGatedItems[itemId] = true
      resolved.push(stack.item)
    } else {
      console.warn('[Synota AStages] Skipping unknown item ID: ' + itemId)
    }
  })
  return resolved
}

function synotaRestrictItemsSoftLoot(id, stage, tierLabel, itemIds) {
  synotaSafe(id, function () {
    var items = synotaResolveItems(itemIds)
    if (items.length === 0) return
    var r = AStages.addRestrictionForItem(id, stage, items[0])
    for (var i = 1; i < items.length; i++) {
      r.restrict(items[i])
    }
    r.allowPickup()
      .allowInventoryStorage()
      .allowContainerStorage()
      .showInRecipeViewer()
      .showName()
      .showTooltip()
      .setCanAttack(false)
      .setCanItemBeLeftClicked(false)
      .setCanItemBeRightClicked(false)
      .setCanBeEquipped(false)
      .useMessage(function () { return Text.red('✖ Locked: Requires ' + tierLabel + ' to use!') })
      .attackMessage(function () { return Text.red('✖ Locked: Requires ' + tierLabel + ' to wield!') })
      .placeMessage(function () { return Text.red('✖ Locked: Requires ' + tierLabel + ' to place!') })
      .breakMessage(function () { return Text.red('✖ Locked: Requires ' + tierLabel + ' to mine with this!') })
  })
}

function synotaRestrictArmorSoftLoot(id, stage, tierLabel, armorIds) {
  synotaSafe(id, function () {
    var items = synotaResolveItems(armorIds)
    if (items.length === 0) return
    var r = AStages.addRestrictionForArmor(id, stage, items[0])
    for (var i = 1; i < items.length; i++) {
      r.restrict(items[i])
    }
    r.allowPickup()
      .allowInventoryStorage()
      .allowContainerStorage()
      .showInRecipeViewer()
      .showName()
      .showTooltip()
      .setCanBeEquipped(false)
      .setCanItemBeRightClicked(false)
      .useMessage(function () { return Text.red('✖ Locked: Requires ' + tierLabel + ' to equip!') })
  })
}

// Export reusable helpers for modular gating scripts (02b, 02c, 02d)
var $ForgeRegistries = Java.loadClass('net.minecraftforge.registries.ForgeRegistries')

function synotaCollectModItemIds(namespace, filterFn) {
  var matches = []
  try {
    var keys = $ForgeRegistries.ITEMS.getKeys()
    keys.forEach(function (rl) {
      if (rl.getNamespace() == namespace) {
        var path = rl.getPath()
        var fullId = rl.toString()
        if (filterFn(path, fullId)) {
          matches.push(fullId)
        }
      }
    })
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
  '_scouter', '_hood', '_mask', '_crown',
]

var SYNOTA_GEAR_SUFFIXES = [
  '_sword', '_pickaxe', '_axe', '_shovel', '_hoe',
  '_greatsword', '_katana', '_spear', '_lance', '_hammer',
  '_dagger', '_scythe', '_claymore', '_bow', '_crossbow',
  '_staff', '_wand', '_gun', '_pistol', '_rifle', '_shotgun',
  '_revolver', '_smg', '_carbine', '_launcher', '_cannon',
  '_blunderbuss', '_flintlock', '_minigun', '_sniper', '_railgun',
  '_bomb', '_grenade', '_blade', '_claws', '_gauntlet', '_saw',
]

function synotaIsArmorPath(path) {
  return synotaHasAnySuffix(path, SYNOTA_ARMOR_SUFFIXES)
}

function synotaIsGearPath(path) {
  return synotaHasAnySuffix(path, SYNOTA_GEAR_SUFFIXES)
}

// Mutually exclusive Terramity Tier classifier aligned with docs/GEAR_TIER_BALANCE.md (zero duplicates across T1-T5)
function synotaClassifyTerramityTier(path) {
  if (path == 'black_hole_bomb' || path == 'divergency_gauntlet' || path == 'prismatic_gauntlet') return 't5'
  if (path == 'ocarina_of_power' || path == 'antimatter_bomb' || path == 'antimatter_rifle') return 't4'
  if (path == 'warp_whistle' || path == 'advanced_pistol' || path == 'suppressed_advanced_pistol' || path == 'anti_material_rifle') return 't3'
  if (path == 'slot_machine' || path == 'basic_rifle' || path == 'handcannon') return 't2'
  // Tier 1 Terramity starter firearms/blades handled by 02e_gear_tier_gating.js
  if (path == 'basic_pistol' || path == 'flintlock_pistol' || path == 'blunderbuss' || path == 'flare_gun' || path == 'hero_sword' || path == 'embedded_sword') return null

  if (!synotaIsArmorPath(path) && !synotaIsGearPath(path)) return null

  if (synotaHasAnySubstr(path, ['profan', 'black_matter', 'black_hole', 'antiprism', 'prismatic'])) return 't5'
  if (synotaHasAnySubstr(path, ['void', 'nyxium', 'reverium', 'exodium', 'onyx', 'cosmic', 'antimatter'])) return 't4'
  if (synotaHasAnySubstr(path, ['hellspec', 'conductite', 'daemonium', 'ruby', 'iridium', 'iridescent', 'anti_material', 'rifle', 'sniper', 'railgun', 'launcher', 'minigun', 'cannon', 'smg', 'carbine'])) return 't3'
  if (synotaHasAnySubstr(path, ['dimlite', 'virentium', 'cosmilite', 'sapphire', 'topaz', 'gaianite', 'pistol', 'shotgun', 'revolver', 'blunderbuss', 'flintlock', 'gun', 'bomb', 'grenade'])) return 't2'
  return null
}

global.synotaSafe = synotaSafe
global.synotaRestrictOre = synotaRestrictOre
global.synotaRestrictItemsSoftLoot = synotaRestrictItemsSoftLoot
global.synotaRestrictArmorSoftLoot = synotaRestrictArmorSoftLoot
global.synotaCollectModItemIds = synotaCollectModItemIds
global.synotaIsArmorPath = synotaIsArmorPath
global.synotaIsGearPath = synotaIsGearPath
global.synotaClassifyTerramityTier = synotaClassifyTerramityTier

// 1. SEALED DIMENSION GATES
synotaSafe('synota/dim_nether', function () {
  AStages.addRestrictionForDimension('synota/dim_nether', global.SYNOTA_STAGES.TEAM_TIERS.T3, 'minecraft:the_nether')
    .enterMessage(function () { return Text.red('✖ The Nether Portal is sealed! Defeat the Aether Sun Spirit (Tier 3: Scorched Depths) to enter.') })
})

synotaSafe('synota/dim_end', function () {
  AStages.addRestrictionForDimension('synota/dim_end', global.SYNOTA_STAGES.TEAM_TIERS.T4, 'minecraft:the_end')
    .enterMessage(function () { return Text.darkPurple('✖ The End Portal is sealed! Conquer Tier 3 Nether Bosses (Tier 4: Void & Mastery) to enter.') })
})

// 2. TIER 0 -> TIER 1 HARD GATES (tier_1_frontier)
var T1 = global.SYNOTA_STAGES.TEAM_TIERS.T1
var T1_LABEL = 'Tier 1: The Frontier & Forges'

synotaRestrictOre('synota/ore_iron', T1, 'minecraft:iron_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_iron', T1, 'minecraft:deepslate_iron_ore', 'minecraft:deepslate')
synotaRestrictOre('synota/ore_tin', T1, 'thermal:tin_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_tin', T1, 'thermal:deepslate_tin_ore', 'minecraft:deepslate')
synotaRestrictOre('synota/ore_silver', T1, 'thermal:silver_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_silver', T1, 'thermal:deepslate_silver_ore', 'minecraft:deepslate')
synotaRestrictOre('synota/ore_lead', T1, 'thermal:lead_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_lead', T1, 'thermal:deepslate_lead_ore', 'minecraft:deepslate')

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

synotaRestrictItemsSoftLoot('synota/t1_stations', T1, T1_LABEL, [
  'tconstruct:seared_melter',
  'tconstruct:smeltery_controller',
  'irons_spellbooks:scroll_forge',
  'irons_spellbooks:inscription_table',
  'irons_spellbooks:arcane_anvil',
  'irons_spellbooks:alchemist_cauldron',
  'irons_spellbooks:copper_spell_book',
  'irons_spellbooks:iron_spell_book',
  'irons_spellbooks:rotten_spell_book',
  'ars_nouveau:novice_spell_book',
  'ars_nouveau:imbuement_chamber',
  'ars_nouveau:enchanting_apparatus',
  'ars_nouveau:scribes_table',
  'waystones:waystone',
  'waystones:mossy_waystone',
  'waystones:sandy_waystone',
  'waystones:warp_stone',
  'explorerscompass:explorerscompass',
  'hexerei:mixing_cauldron',
  'hexerei:book_of_shadows_altar',
  'hexerei:pestle_and_mortar',
  'hexerei:candle_dipper',
  'hexerei:crystal_ball',
  'hexerei:crow_flute',
])

synotaRestrictArmorSoftLoot('synota/t1_hexerei_armor', T1, T1_LABEL, [
  'hexerei:witch_helmet',
  'hexerei:witch_chestplate',
  'hexerei:witch_boots',
])

// 3. TIER 1 -> TIER 2 HARD GATES (tier_2_sky_and_steel)
var T2 = global.SYNOTA_STAGES.TEAM_TIERS.T2
var T2_LABEL = 'Tier 2: Sky & Steel (Defeat a Frontier Guardian Boss)'

synotaRestrictOre('synota/ore_diamond', T2, 'minecraft:diamond_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_diamond', T2, 'minecraft:deepslate_diamond_ore', 'minecraft:deepslate')
synotaRestrictOre('synota/ore_emerald', T2, 'minecraft:emerald_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_emerald', T2, 'minecraft:deepslate_emerald_ore', 'minecraft:deepslate')
synotaRestrictOre('synota/ore_nickel', T2, 'thermal:nickel_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_nickel', T2, 'thermal:deepslate_nickel_ore', 'minecraft:deepslate')

synotaRestrictItemsSoftLoot('synota/t2_diamond_tools', T2, T2_LABEL, [
  'minecraft:diamond_pickaxe',
  'minecraft:diamond_axe',
  'minecraft:diamond_shovel',
  'minecraft:diamond_hoe',
  'minecraft:diamond_sword',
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

// 4. TIER 3 NETHER & SCORCHED DEPTHS GATES (tier_3_scorched_depths)
var T3 = global.SYNOTA_STAGES.TEAM_TIERS.T3
var T3_LABEL = 'Tier 3: Scorched Depths (Defeat the Aether Sun Spirit)'

synotaRestrictOre('synota/ore_ancient_debris', T3, 'minecraft:ancient_debris', 'minecraft:netherrack')
synotaRestrictOre('synota/ore_cobalt', T3, 'tconstruct:cobalt_ore', 'minecraft:netherrack')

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

synotaRestrictItemsSoftLoot('synota/t3_foundry_and_magic', T3, T3_LABEL, [
  'tconstruct:foundry_controller',
  'tconstruct:scorched_alloyer',
  'irons_spellbooks:blaze_spell_book',
  'irons_spellbooks:necronomicon_spell_book',
])

// 5. TIER 4 ENDGAME SPELLBOOK ANTI-SKIP GATES (tier_4_void_mastery)
var T4 = global.SYNOTA_STAGES.TEAM_TIERS.T4
var T4_LABEL = 'Tier 4: Void & Mastery (Conquer a Tier 3 Nether Lord)'

synotaRestrictItemsSoftLoot('synota/t4_archmage_books', T4, T4_LABEL, [
  'irons_spellbooks:netherite_spell_book',
  'irons_spellbooks:dragonskin_spell_book',
  'ars_nouveau:archmage_spell_book',
])
