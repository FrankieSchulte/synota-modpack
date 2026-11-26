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
  synotaSafe(id, () => {
    const oreBlock = Block.getBlock(oreBlockId)
    const disguiseBlock = Block.getBlock(disguiseBlockId)
    if (!oreBlock || !disguiseBlock) {
      console.warn('[Synota AStages] Skipping missing block in ' + id + ': ' + oreBlockId)
      return
    }
    AStages.addRestrictionForOre(id, stage, oreBlock.defaultBlockState(), disguiseBlock.defaultBlockState())
      .matchAllBlockStates()
      .affectPlayerActions()
  })
}

function synotaResolveItems(itemIds) {
  const resolved = []
  itemIds.forEach(itemId => {
    const stack = Item.of(itemId)
    if (stack && !stack.isEmpty()) {
      resolved.push(stack.item)
    } else {
      console.warn('[Synota AStages] Skipping unknown item ID: ' + itemId)
    }
  })
  return resolved
}

function synotaRestrictItemsSoftLoot(id, stage, tierLabel, itemIds) {
  synotaSafe(id, () => {
    const items = synotaResolveItems(itemIds)
    if (items.length === 0) return
    const r = AStages.addRestrictionForItem(id, stage, items[0])
    for (let i = 1; i < items.length; i++) {
      r.restrict(items[i])
    }
    r.allowPickup()
      .allowInventoryStorage()
      .allowContainerStorage()
      .showInRecipeViewer()
      .showName()
      .showTooltip()
      .useMessage(() => Text.red('✖ Locked: Requires ' + tierLabel + ' to use!'))
      .attackMessage(() => Text.red('✖ Locked: Requires ' + tierLabel + ' to wield!'))
      .placeMessage(() => Text.red('✖ Locked: Requires ' + tierLabel + ' to place!'))
      .breakMessage(() => Text.red('✖ Locked: Requires ' + tierLabel + ' to mine with this!'))
  })
}

function synotaRestrictArmorSoftLoot(id, stage, tierLabel, armorIds) {
  synotaSafe(id, () => {
    const items = synotaResolveItems(armorIds)
    if (items.length === 0) return
    const r = AStages.addRestrictionForArmor(id, stage, items[0])
    for (let i = 1; i < items.length; i++) {
      r.restrict(items[i])
    }
    r.allowPickup()
      .allowInventoryStorage()
      .allowContainerStorage()
      .showInRecipeViewer()
      .showName()
      .showTooltip()
      .useMessage(() => Text.red('✖ Locked: Requires ' + tierLabel + ' to equip!'))
  })
}

// ============================================================================
// 1. SEALED DIMENSION GATES (Party-Wide)
// ============================================================================
synotaSafe('synota/dim_nether', () => {
  AStages.addRestrictionForDimension('synota/dim_nether', global.SYNOTA_STAGES.TEAM_TIERS.T3, 'minecraft:the_nether')
    .enterMessage(() => Text.red('✖ The Nether Portal is sealed! Defeat the Aether Sun Spirit (Tier 3: Scorched Depths) to enter.'))
})

synotaSafe('synota/dim_end', () => {
  AStages.addRestrictionForDimension('synota/dim_end', global.SYNOTA_STAGES.TEAM_TIERS.T4, 'minecraft:the_end')
    .enterMessage(() => Text.darkPurple('✖ The End Portal is sealed! Conquer Tier 3 Nether Bosses (Tier 4: Void & Mastery) to enter.'))
})

// ============================================================================
// 2. TIER 0 -> TIER 1 HARD GATES (Unlocked by Guild Initiation Seal -> tier_1_frontier)
//    In Tier 0: Wood, Flint, Stone, Coal, Copper, Farmer's Delight, Shipping Bin & Bounties!
// ============================================================================
const T1 = global.SYNOTA_STAGES.TEAM_TIERS.T1
const T1_LABEL = 'Tier 1: The Frontier & Forges'

// Tier 1 Ores (disguised as stone/deepslate & unharvestable until Tier 1)
synotaRestrictOre('synota/ore_iron', T1, 'minecraft:iron_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_iron', T1, 'minecraft:deepslate_iron_ore', 'minecraft:deepslate')
synotaRestrictOre('synota/ore_tin', T1, 'thermal:tin_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_tin', T1, 'thermal:deepslate_tin_ore', 'minecraft:deepslate')
synotaRestrictOre('synota/ore_silver', T1, 'thermal:silver_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_silver', T1, 'thermal:deepslate_silver_ore', 'minecraft:deepslate')
synotaRestrictOre('synota/ore_lead', T1, 'thermal:lead_ore', 'minecraft:stone')
synotaRestrictOre('synota/ore_deepslate_lead', T1, 'thermal:deepslate_lead_ore', 'minecraft:deepslate')

// Tier 1 Vanilla Iron Tools & Armor
synotaRestrictItemsSoftLoot('synota/t1_iron_tools', T1, T1_LABEL, [
  'minecraft:iron_pickaxe',
  'minecraft:iron_axe',
  'minecraft:iron_shovel',
  'minecraft:iron_hoe',
  'minecraft:iron_sword',
])

synotaRestrictArmorSoftLoot('synota/t1_iron_armor', T1, T1_LABEL, [
  'minecraft:iron_helmet',
  'minecraft:iron_chestplate',
  'minecraft:iron_leggings',
  'minecraft:iron_boots',
])

// Tier 1 Tech, Magic & Fast-Travel Stations
synotaRestrictItemsSoftLoot('synota/t1_stations', T1, T1_LABEL, [
  'tconstruct:seared_melter',
  'tconstruct:smeltery_controller',
  'irons_spellbooks:scroll_forge',
  'irons_spellbooks:inscription_table',
  'irons_spellbooks:arcane_anvil',
  'irons_spellbooks:copper_spell_book',
  'irons_spellbooks:iron_spell_book',
  'ars_nouveau:novice_spell_book',
  'ars_nouveau:imbuement_chamber',
  'ars_nouveau:enchanting_apparatus',
  'ars_nouveau:scribes_table',
  'waystones:waystone',
  'waystones:mossy_waystone',
  'waystones:sandy_waystone',
])

// ============================================================================
// 3. TIER 1 -> TIER 2 HARD GATES (Unlocked by slaying a Tier 1 Frontier Guardian -> tier_2_sky_and_steel)
// ============================================================================
const T2 = global.SYNOTA_STAGES.TEAM_TIERS.T2
const T2_LABEL = 'Tier 2: Sky & Steel (Defeat a Frontier Guardian Boss)'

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
])

synotaRestrictArmorSoftLoot('synota/t2_diamond_armor', T2, T2_LABEL, [
  'minecraft:diamond_helmet',
  'minecraft:diamond_chestplate',
  'minecraft:diamond_leggings',
  'minecraft:diamond_boots',
])

// ============================================================================
// 4. TIER 3 NETHERITE PREVIEW GATE (tier_3_scorched_depths)
// ============================================================================
const T3 = global.SYNOTA_STAGES.TEAM_TIERS.T3
const T3_LABEL = 'Tier 3: Scorched Depths'

synotaRestrictItemsSoftLoot('synota/t3_netherite_tools', T3, T3_LABEL, [
  'minecraft:netherite_pickaxe',
  'minecraft:netherite_axe',
  'minecraft:netherite_shovel',
  'minecraft:netherite_hoe',
  'minecraft:netherite_sword',
])

synotaRestrictArmorSoftLoot('synota/t3_netherite_armor', T3, T3_LABEL, [
  'minecraft:netherite_helmet',
  'minecraft:netherite_chestplate',
  'minecraft:netherite_leggings',
  'minecraft:netherite_boots',
])
