// priority: 650
// Agent 3 (Skill Tree, Economy & Loot) — Biome-Tier Loot Progression & Balance (Tiers 0-5)
//
// 1. Disables Lightman's Currency's native chest GLM & Epic Fight's global random skillbook GLM
//    (paired with empty datapack overrides for lightmanscurrency:loot_addons/{chest,entity,boss}/*)
//    so Day-1 Buried Treasure never drops Platinum Coins and Combat Manuals stay curated rewards.
// 2. Strips all 33 unused non-Terraria Lightman's coins/piles/blocks + village archaeology coin leaks
//    + Terramity progression/grief-bypass items + Overworld Helium Flamingo.
// 3. Surgical P0 Overworld anti-skip nerfs (preserving every mod's unique structure personality!):
//    no Day-1 Desert Ancient Debris/Netherite, no Tier 4 Onyx / Tier 3 Daemonium / Wither Skulls in
//    Overworld Terramity structures, no Tier 5 Black Matter in Tier 3 Nether, no Tier 3 Ender IO
//    Dark Steel / Vibrant alloys in Tier 0-1 Overworld chests, and toned-down Terralith Day-1 villages.
// 4. Additive Biome-Tier Chest Caches (#synota:biome_tier_0 .. #synota:biome_tier_4) layering
//    rebalanced Terraria 100:1 Coin caches + Fateweaver Reroll Tokens (ONLY on non-junk chests!)
//    + tier-appropriate bonus ores/supplies on top of real loot chests.
// 5. Spawn-Locked Tiered Mob Coin & XP Rewards (reads synota_biome_tier stamped on spawn by
//    synota_core so kiting a Tier 2-3 mob across a biome border never cheeses rewards) + baseline
//    mob coins + non-overlapping Wave 2 side encounters + missing Vanilla/Modded boss coin payouts
//    + Warden Sculk Catalyst restoration + barren dungeon chest buffs (Aether, Mowzie's, Ocean
//    Monuments, Witch Huts, BOMD Lich Tower & Gauntlet).
//
// NOTE: Strictly uses `var` (KubeJS 2001.6.5 / Rhino rule — never `const` or `let`).

function synotaRandInt(minVal, maxVal) {
  return minVal + Math.floor(Math.random() * (maxVal - minVal + 1))
}

// =========================================================================
// CHEST JUNK FILTER & TIERED COIN + FATEWEAVER REROLL TOKEN HELPERS
// =========================================================================
var SYNOTA_JUNK_CHEST_EXACT = {
  // Ice & Snow
  'minecraft:ice': true,
  'minecraft:packed_ice': true,
  'minecraft:blue_ice': true,
  'minecraft:snow': true,
  'minecraft:snow_block': true,
  'minecraft:snowball': true,
  'minecraft:powder_snow_bucket': true,
  // Basic terrain & stone
  'minecraft:dirt': true,
  'minecraft:coarse_dirt': true,
  'minecraft:rooted_dirt': true,
  'minecraft:grass_block': true,
  'minecraft:podzol': true,
  'minecraft:mycelium': true,
  'minecraft:sand': true,
  'minecraft:red_sand': true,
  'minecraft:gravel': true,
  'minecraft:clay': true,
  'minecraft:clay_ball': true,
  'minecraft:mud': true,
  'minecraft:packed_mud': true,
  'minecraft:cobblestone': true,
  'minecraft:cobbled_deepslate': true,
  'minecraft:stone': true,
  'minecraft:deepslate': true,
  'minecraft:granite': true,
  'minecraft:diorite': true,
  'minecraft:andesite': true,
  'minecraft:tuff': true,
  'minecraft:calcite': true,
  'minecraft:netherrack': true,
  'minecraft:basalt': true,
  'minecraft:blackstone': true,
  'minecraft:soul_sand': true,
  'minecraft:soul_soil': true,
  'minecraft:end_stone': true,
  'minecraft:flint': true,
  'minecraft:sandstone': true,
  'minecraft:red_sandstone': true,
  // Plants, starter crops & basic food filler
  'minecraft:stick': true,
  'minecraft:dead_bush': true,
  'minecraft:grass': true,
  'minecraft:tall_grass': true,
  'minecraft:fern': true,
  'minecraft:large_fern': true,
  'minecraft:vine': true,
  'minecraft:seagrass': true,
  'minecraft:kelp': true,
  'minecraft:dried_kelp': true,
  'minecraft:lily_pad': true,
  'minecraft:sugar_cane': true,
  'minecraft:bamboo': true,
  'minecraft:cactus': true,
  'minecraft:wheat': true,
  'minecraft:wheat_seeds': true,
  'minecraft:pumpkin_seeds': true,
  'minecraft:melon_seeds': true,
  'minecraft:beetroot_seeds': true,
  'minecraft:torchflower_seeds': true,
  'minecraft:potato': true,
  'minecraft:poisonous_potato': true,
  'minecraft:carrot': true,
  'minecraft:beetroot': true,
  'minecraft:bread': true,
  'minecraft:apple': true,
  'minecraft:sweet_berries': true,
  'minecraft:glow_berries': true,
  'minecraft:pumpkin': true,
  'minecraft:melon_slice': true,
  'minecraft:cocoa_beans': true,
  'minecraft:sugar': true,
  'minecraft:egg': true,
  'minecraft:brown_mushroom': true,
  'minecraft:red_mushroom': true,
  'minecraft:dandelion': true,
  'minecraft:poppy': true,
  'minecraft:blue_orchid': true,
  'minecraft:allium': true,
  'minecraft:azure_bluet': true,
  'minecraft:red_tulip': true,
  'minecraft:orange_tulip': true,
  'minecraft:white_tulip': true,
  'minecraft:pink_tulip': true,
  'minecraft:oxeye_daisy': true,
  'minecraft:cornflower': true,
  'minecraft:lily_of_the_valley': true,
  'minecraft:sunflower': true,
  'minecraft:lilac': true,
  'minecraft:rose_bush': true,
  'minecraft:peony': true,
  // Common mob drops & village filler
  'minecraft:rotten_flesh': true,
  'minecraft:bone': true,
  'minecraft:bone_meal': true,
  'minecraft:string': true,
  'minecraft:feather': true,
  'minecraft:spider_eye': true,
  'minecraft:paper': true,
  'minecraft:leather': true,
  'minecraft:rabbit_hide': true,
  'minecraft:ink_sac': true,
  'minecraft:bowl': true,
  'minecraft:bucket': true,
  'minecraft:glass_bottle': true,
  'minecraft:torch': true,
  'minecraft:soul_torch': true,
  'minecraft:coal': true,
  'minecraft:charcoal': true,
  'minecraft:gunpowder': true,
  'minecraft:brick': true,
  'minecraft:flower_pot': true,
  'minecraft:painting': true,
  'minecraft:item_frame': true,
  'minecraft:candle': true,
  'minecraft:lantern': true,
  'minecraft:ladder': true,
  'minecraft:arrow': true,
  'minecraft:book': true,
  'minecraft:map': true,
  'minecraft:compass': true,
  'minecraft:clock': true,
  'minecraft:wooden_hoe': true,
  'minecraft:wooden_shovel': true,
  'minecraft:wooden_pickaxe': true,
  'minecraft:wooden_axe': true,
  'minecraft:wooden_sword': true,
  'minecraft:stone_hoe': true,
  'minecraft:stone_shovel': true,
  'minecraft:stone_pickaxe': true,
  'minecraft:stone_axe': true,
  'minecraft:leather_helmet': true,
  'minecraft:leather_chestplate': true,
  'minecraft:leather_leggings': true,
  'minecraft:leather_boots': true,
}

var SYNOTA_JUNK_CHEST_SUFFIXES = [
  '_sapling', '_leaves', '_log', '_wood', '_planks', '_slab', '_stairs',
  '_fence', '_fence_gate', '_wall', '_wool', '_carpet', '_bed', '_banner',
  '_seeds', '_flower', '_grass', '_fern', '_bush', '_moss', '_vine',
  '_ice', '_snow', '_dirt', '_sand', '_sandstone', '_stone', '_cobblestone',
  '_brick', '_bricks', '_terracotta', '_concrete', '_concrete_powder',
  '_glass', '_glass_pane', '_dye', '_mushroom', '_fungus', '_roots',
  '_sprouts', '_torch', '_candle', '_lantern', '_sign', '_hanging_sign',
  '_boat', '_door', '_trapdoor', '_button', '_pressure_plate',
]

function synotaIsJunkChestItem(stack) {
  if (!stack || stack.isEmpty()) return true
  var id = String(stack.id)
  if (!id || id === 'minecraft:air') return true
  if (id.indexOf('lightmanscurrency:') === 0) return true
  if (SYNOTA_JUNK_CHEST_EXACT[id] === true) return true

  var colonIdx = id.indexOf(':')
  var path = colonIdx !== -1 ? id.substring(colonIdx + 1) : id
  if (path.indexOf('wooden_') === 0 || path.indexOf('stone_') === 0 || path.indexOf('leather_') === 0) {
    return true
  }
  for (var i = 0; i < SYNOTA_JUNK_CHEST_SUFFIXES.length; i++) {
    if (path.endsWith(SYNOTA_JUNK_CHEST_SUFFIXES[i])) return true
  }
  return false
}

function synotaChestHasRealLoot(ctx) {
  try {
    if (!ctx) return false
    if (ctx.getLootTableId) {
      var tid = String(ctx.getLootTableId())
      if (tid === 'minecraft:chests/spawn_bonus_chest') return false
    }
    if (ctx.lootSize && ctx.lootSize() <= 0) return false
    var hasReal = false
    ctx.forEachLoot(function (stack) {
      if (hasReal) return
      if (!synotaIsJunkChestItem(stack)) {
        hasReal = true
      }
    })
    return hasReal
  } catch (err) {
    return false
  }
}

function synotaIsTier5Chest(ctx) {
  try {
    if (!ctx) return false
    var tid = ctx.getLootTableId ? String(ctx.getLootTableId()) : ''
    if (
      tid.indexOf('end_city') !== -1 ||
      tid.indexOf('cataclysm:') === 0 ||
      tid.indexOf('bloodmagic:') === 0 ||
      tid.indexOf('dungeons_and_taverns:chests/end') !== -1 ||
      tid.indexOf('terramity:chests/gundalf') !== -1 ||
      tid.indexOf('terramity:chests/spire') !== -1
    ) {
      return true
    }
    var lvl = ctx.getLevel ? ctx.getLevel() : null
    if (lvl) {
      if (String(lvl.dimension) === 'bloodmagic:dungeon') return true
      var pos = ctx.getBlockPos ? ctx.getBlockPos() : null
      if (pos) {
        var bHolder = lvl.getBiome(pos)
        if (bHolder && bHolder.unwrapKey && bHolder.unwrapKey().isPresent()) {
          var bId = String(bHolder.unwrapKey().get().location())
          if (bId.indexOf('nullscape:') === 0) return true
        }
      }
    }
  } catch (err) {
    return false
  }
  return false
}

function synotaApplyTierChestRewards(ctx, biomeTier) {
  if (!synotaChestHasRealLoot(ctx)) return
  var tid = ctx.getLootTableId ? String(ctx.getLootTableId()) : ''
  var structureTier = synotaGetStructureLootTier(tid)
  var effectiveTier = structureTier > biomeTier ? structureTier : biomeTier
  if (effectiveTier < 0) effectiveTier = 0
  if (effectiveTier > 5) effectiveTier = 5
  var cfg = SYNOTA_CHEST_TIER_BY_NUM[effectiveTier]
  if (!cfg) return
  if (cfg.primaryCoin && Math.random() < cfg.primaryChance) {
    ctx.addLoot(LootEntry.of(cfg.primaryCoin, synotaRandInt(cfg.primaryMin, cfg.primaryMax)))
  }
  if (cfg.rareCoin && Math.random() < cfg.rareChance) {
    ctx.addLoot(LootEntry.of(cfg.rareCoin, synotaRandInt(cfg.rareMin, cfg.rareMax)))
  }
  if (cfg.rerollChance > 0 && Math.random() < cfg.rerollChance) {
    ctx.addLoot(LootEntry.of('synota:perk_reroll_token', 1))
  }
}

// =========================================================================
// WAVE 14 STRUCTURE-TIER RESOLVER & ANTI-SKIP / ANTI-FLOOD SANITIZER
// Covers all 7 landmark structure mods:
//   totw_modded, structory, structory_towers, dungeons_arise,
//   dungeons_arise_seven_seas, explorify, valhelsia_structures
// Canonical tiers match StructureTierRegistry (1..4); returns 0 otherwise.
// =========================================================================
function synotaStartsWithAny(str, prefixes) {
  for (var i = 0; i < prefixes.length; i++) {
    if (str.indexOf(prefixes[i]) === 0) return true
  }
  return false
}

function synotaContainsAny(str, parts) {
  for (var i = 0; i < parts.length; i++) {
    if (str.indexOf(parts[i]) !== -1) return true
  }
  return false
}

var SYNOTA_W14_STRUCTORY_T2 = [
  'harvest/manor2/',
  'harvest/old_manor/',
  'ruin/taiga/',
  'library/high',
]

var SYNOTA_W14_TOWERS_T1 = [
  'farm_',
  'forager_',
  'nomad_',
  'small_firetower_',
  'taiga_',
]

var SYNOTA_W14_TOWERS_T3 = [
  'crimson_',
  'warped_',
  'sword_portal',
]

var SYNOTA_W14_WDA_T4 = [
  'chests/heavenly_rider/',
  'chests/heavenly_challenger/',
  'chests/heavenly_conqueror/',
]

var SYNOTA_W14_WDA_T3 = [
  'chests/bandit_towers/',
  'chests/ceryneian_hind/',
  'chests/coliseum/',
  'chests/foundry/',
  'chests/keep_kayra/',
  'chests/mechanical_nest/',
  'chests/mining_system/',
  'chests/monastery/',
  'chests/mushroom_mines/',
  'chests/plague_asylum/',
  'chests/scorched_mines/',
  'chests/shiraz_palace/',
  'chests/typhon/',
  'chests/mines_treasure_big',
]

var SYNOTA_W14_WDA_T1 = [
  'chests/fishing_hut/',
  'chests/wishing_well/',
  'chests/small_prairie_house/',
  'chests/merchant_campsite/',
  'chests/small_blimp/',
  'chests/greenwood_pub/',
  'chests/jungle_tree_house/',
  'chests/mines_treasure_small',
]

var SYNOTA_W14_EXPLORIFY_T2 = [
  'dark_forest_settlement',
  'mausoleum',
  'pyramid',
  'watchtower',
  'settlement',
]

var SYNOTA_W14_VALHELSIA_T2 = [
  'chests/castle',
  'chests/deep_spawner_room',
  'chests/forge',
  'chests/spawner_dungeon',
  'chests/witch_hut',
  'chests/treasure',
]

function synotaGetStructureLootTier(tableId) {
  if (!tableId) return 0
  var colon = tableId.indexOf(':')
  if (colon === -1) return 0
  var ns = tableId.substring(0, colon)
  var path = tableId.substring(colon + 1)

  if (ns === 'totw_modded') {
    return 1
  }
  if (ns === 'structory') {
    if (synotaStartsWithAny(path, SYNOTA_W14_STRUCTORY_T2)) return 2
    return 1
  }
  if (ns === 'structory_towers') {
    if (path.indexOf('end_tower') !== -1) return 4
    if (synotaContainsAny(path, SYNOTA_W14_TOWERS_T3)) return 3
    if (synotaContainsAny(path, SYNOTA_W14_TOWERS_T1)) return 1
    return 2
  }
  if (ns === 'dungeons_arise') {
    if (path.indexOf('chests/') !== 0) return 0
    if (synotaStartsWithAny(path, SYNOTA_W14_WDA_T4)) return 4
    if (synotaStartsWithAny(path, SYNOTA_W14_WDA_T3)) return 3
    if (synotaStartsWithAny(path, SYNOTA_W14_WDA_T1)) return 1
    return 2
  }
  if (ns === 'dungeons_arise_seven_seas') {
    if (path.indexOf('chests/') !== 0) return 0
    if (path.indexOf('chests/unicorn_galleon/') === 0) return 3
    if (path.indexOf('chests/small_yacht/') === 0) return 1
    return 2
  }
  if (ns === 'explorify') {
    if (path.indexOf('end_shipwreck') !== -1) return 4
    if (path.indexOf('black_spiral') !== -1) return 3
    if (synotaContainsAny(path, SYNOTA_W14_EXPLORIFY_T2)) return 2
    return 1
  }
  if (ns === 'valhelsia_structures') {
    if (path.indexOf('chests/') !== 0 && path.indexOf('treasure/') !== 0) return 0
    if (synotaStartsWithAny(path, SYNOTA_W14_VALHELSIA_T2)) return 2
    return 1
  }
  return 0
}

var SYNOTA_DIAMOND_TO_IRON = {
  'minecraft:diamond_sword': 'minecraft:iron_sword',
  'minecraft:diamond_axe': 'minecraft:iron_axe',
  'minecraft:diamond_pickaxe': 'minecraft:iron_pickaxe',
  'minecraft:diamond_shovel': 'minecraft:iron_shovel',
  'minecraft:diamond_hoe': 'minecraft:iron_hoe',
  'minecraft:diamond_helmet': 'minecraft:iron_helmet',
  'minecraft:diamond_chestplate': 'minecraft:iron_chestplate',
  'minecraft:diamond_leggings': 'minecraft:iron_leggings',
  'minecraft:diamond_boots': 'minecraft:iron_boots',
}

function synotaSanitizeWave14StructureLoot(ctx) {
  try {
    if (!ctx || !ctx.getLootTableId) return
    var tid = String(ctx.getLootTableId())
    var sTier = synotaGetStructureLootTier(tid)
    if (sTier <= 0) return

    var toRemove = {}
    var toAdd = []

    ctx.forEachLoot(function (stack) {
      if (!stack || stack.isEmpty()) return
      var id = String(stack.id)
      var isNetherite = id.indexOf('minecraft:netherite_') === 0 || id === 'minecraft:ancient_debris'

      if (sTier === 1) {
        if (isNetherite) {
          toRemove[id] = true
          toAdd.push(LootEntry.of('minecraft:iron_ingot', 1))
          toAdd.push(LootEntry.of('lightmanscurrency:coin_copper', synotaRandInt(4, 10)))
        } else if (
          id === 'minecraft:elytra' ||
          id === 'minecraft:nether_star' ||
          id === 'minecraft:wither_skeleton_skull' ||
          id === 'minecraft:trident'
        ) {
          toRemove[id] = true
          toAdd.push(LootEntry.of('lightmanscurrency:coin_copper', synotaRandInt(4, 10)))
        } else if (id === 'minecraft:totem_of_undying' || id === 'minecraft:enchanted_golden_apple') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('minecraft:golden_apple', 1))
          toAdd.push(LootEntry.of('lightmanscurrency:coin_copper', synotaRandInt(4, 8)))
        } else if (id === 'minecraft:diamond_block') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('minecraft:iron_ingot', synotaRandInt(2, 3)))
        } else if (id === 'minecraft:emerald_block') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('minecraft:emerald', synotaRandInt(1, 2)))
        } else if (id === 'minecraft:gold_block') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('minecraft:gold_ingot', synotaRandInt(2, 3)))
        } else if (SYNOTA_DIAMOND_TO_IRON[id]) {
          toRemove[id] = true
          toAdd.push(LootEntry.of(SYNOTA_DIAMOND_TO_IRON[id], 1))
        }
      } else if (sTier === 2) {
        if (isNetherite) {
          toRemove[id] = true
          toAdd.push(LootEntry.of('minecraft:diamond', synotaRandInt(1, 2)))
        } else if (id === 'minecraft:elytra' || id === 'minecraft:nether_star' || id === 'minecraft:wither_skeleton_skull') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('lightmanscurrency:coin_iron', 1))
        } else if (id === 'minecraft:diamond_block') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('minecraft:diamond', synotaRandInt(2, 3)))
        } else if (id === 'minecraft:emerald_block') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('minecraft:emerald', synotaRandInt(3, 4)))
        } else if (id === 'minecraft:totem_of_undying' || id === 'minecraft:enchanted_golden_apple') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('minecraft:golden_apple', 1))
          toAdd.push(LootEntry.of('lightmanscurrency:coin_iron', 1))
        }
      } else if (sTier === 3) {
        if (id === 'minecraft:elytra' || id === 'minecraft:nether_star') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('lightmanscurrency:coin_iron', 2))
        } else if (id === 'minecraft:netherite_block') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('minecraft:netherite_scrap', 1))
        } else if (id === 'minecraft:diamond_block' || id === 'minecraft:emerald_block') {
          if (stack.count > 1) stack.count = 1
        } else if (id === 'minecraft:gold_block' || id === 'minecraft:netherite_scrap') {
          if (stack.count > 2) stack.count = 2
        } else if (id === 'minecraft:netherite_ingot') {
          if (stack.count > 1) stack.count = 1
        }
      } else if (sTier >= 4) {
        if (id === 'minecraft:nether_star') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('lightmanscurrency:coin_gold', 1))
        } else if (id === 'minecraft:netherite_block') {
          toRemove[id] = true
          toAdd.push(LootEntry.of('minecraft:netherite_ingot', 2))
        } else if (id === 'minecraft:diamond_block' || id === 'minecraft:emerald_block') {
          if (stack.count > 2) stack.count = 2
        }
      }
    })

    for (var remId in toRemove) {
      if (toRemove[remId] === true) {
        ctx.removeLoot(remId)
      }
    }
    for (var j = 0; j < toAdd.length; j++) {
      ctx.addLoot(toAdd[j])
    }
  } catch (err) {
    console.warn('[Synota Loot Balance] Wave 14 sanitizer skipped: ' + err)
  }
}

var SYNOTA_CHEST_TIER_CFGS = {
  // Tier 0: Copper ONLY (~35% for 2-6 Copper), Reroll Token 0.1%
  t0: {
    primaryCoin: 'lightmanscurrency:coin_copper',
    primaryChance: 0.35,
    primaryMin: 2,
    primaryMax: 6,
    rareCoin: null,
    rareChance: 0,
    rareMin: 0,
    rareMax: 0,
    rerollChance: 0.001,
  },
  // Tier 1: Copper ONLY (~45% for 5-14 Copper), Reroll Token 0.5%
  t1: {
    primaryCoin: 'lightmanscurrency:coin_copper',
    primaryChance: 0.45,
    primaryMin: 5,
    primaryMax: 14,
    rareCoin: null,
    rareChance: 0,
    rareMin: 0,
    rareMax: 0,
    rerollChance: 0.005,
  },
  // Tier 2: Copper (~50% for 10-24 Copper) + RARE Silver (~12% for 1-2 Silver), Reroll Token 1.0%
  t2: {
    primaryCoin: 'lightmanscurrency:coin_copper',
    primaryChance: 0.50,
    primaryMin: 10,
    primaryMax: 24,
    rareCoin: 'lightmanscurrency:coin_iron',
    rareChance: 0.12,
    rareMin: 1,
    rareMax: 2,
    rerollChance: 0.01,
  },
  // Tier 3: Copper (~50% for 18-40 Copper) + RARE Silver (~22% for 1-4 Silver; NO Gold!), Reroll Token 2.0%
  t3: {
    primaryCoin: 'lightmanscurrency:coin_copper',
    primaryChance: 0.50,
    primaryMin: 18,
    primaryMax: 40,
    rareCoin: 'lightmanscurrency:coin_iron',
    rareChance: 0.22,
    rareMin: 1,
    rareMax: 4,
    rerollChance: 0.02,
  },
  // Tier 4: Silver (~45% for 2-6 Silver) + RARE Gold (~12% for 1 Gold), Reroll Token 3.0%
  t4: {
    primaryCoin: 'lightmanscurrency:coin_iron',
    primaryChance: 0.45,
    primaryMin: 2,
    primaryMax: 6,
    rareCoin: 'lightmanscurrency:coin_gold',
    rareChance: 0.12,
    rareMin: 1,
    rareMax: 1,
    rerollChance: 0.03,
  },
  // Tier 5: Silver (~55% for 4-10 Silver) + RARE Gold (~22% for 1-2 Gold), Reroll Token 4.0%
  t5: {
    primaryCoin: 'lightmanscurrency:coin_iron',
    primaryChance: 0.55,
    primaryMin: 4,
    primaryMax: 10,
    rareCoin: 'lightmanscurrency:coin_gold',
    rareChance: 0.22,
    rareMin: 1,
    rareMax: 2,
    rerollChance: 0.04,
  },
}

var SYNOTA_CHEST_TIER_BY_NUM = [
  SYNOTA_CHEST_TIER_CFGS.t0,
  SYNOTA_CHEST_TIER_CFGS.t1,
  SYNOTA_CHEST_TIER_CFGS.t2,
  SYNOTA_CHEST_TIER_CFGS.t3,
  SYNOTA_CHEST_TIER_CFGS.t4,
  SYNOTA_CHEST_TIER_CFGS.t5,
]

LootJS.modifiers(function (event) {
  // =========================================================================
  // 1. DISABLE UNCURATED GLOBAL LOOT MODIFIERS (P0 FIX)
  // =========================================================================
  // Kills Lightman's Currency T3/T4/T5 chest coin injection (6 Platinum in Buried Treasure!)
  event.removeGlobalModifier('lightmanscurrency:coins_in_chests')
  // Kills random Epic Fight skillbook drops across ALL vanilla & modded mobs/chests
  // (04_loot_and_bosses.js / 04b / 04c run at lower priority 600-580 and still award boss manuals!)
  event.removeGlobalModifier('epicfight:skillbook_modifier')

  // =========================================================================
  // 2. STRIP UNUSED LIGHTMAN'S CURRENCY ITEMS & ARCHAEOLOGY COIN LEAKS
  // =========================================================================
  var removedLightmansCoins = [
    'lightmanscurrency:coin_diamond',
    'lightmanscurrency:coin_netherite',
    'lightmanscurrency:coin_ancient',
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

  removedLightmansCoins.forEach(function (coinId) {
    event.addLootTypeModifier(LootType.CHEST).removeLoot(coinId)
    event.addLootTypeModifier(LootType.ENTITY).removeLoot(coinId)
  })

  // Strip Lightman's Desert Banker & Village Shop archaeology Platinum/Gold coin leaks
  event
    .addLootTableModifier(/^lightmanscurrency:(archaeology|chest)\/.*/)
    .removeLoot('lightmanscurrency:coin_emerald')
    .removeLoot('lightmanscurrency:coin_gold')
    .removeLoot('lightmanscurrency:coin_iron')
    .removeLoot('lightmanscurrency:coin_ancient')

  // =========================================================================
  // 3. SURGICAL P0 PROGRESSION-SKIP NERFS (KEEPING UNIQUE LOOT INTACT)
  // =========================================================================
  // Block Terramity grief/economy-skip gadgets from generic chests
  var blockedChestItems = [
    'terramity:slot_machine',
    'terramity:antimatter_bomb',
    'terramity:black_hole_bomb',
    'terramity:warp_whistle',
    'terramity:ocarina_of_power',
  ]
  blockedChestItems.forEach(function (itemId) {
    event.addLootTypeModifier(LootType.CHEST).removeLoot(itemId)
  })

  // Keep Helium Flamingo flight End City-only (remove from Overworld Strongholds/Ancient Cities)
  event
    .addLootTypeModifier(LootType.CHEST)
    .anyDimension('minecraft:overworld')
    .removeLoot('artifacts:helium_flamingo')

  // Terramity Overworld Desert Ancient Outcrop: no Day-1 Ancient Debris, Netherite Scrap, or Iridium
  event
    .addLootTableModifier('terramity:chests/ancient_outcrop_loot')
    .replaceLoot('minecraft:ancient_debris', 'terramity:sapphire')
    .replaceLoot('minecraft:netherite_scrap', 'terramity:topaz')
    .replaceLoot('terramity:iridium_chunk', 'minecraft:gold_ingot')

  // Terramity Overworld Structures: strip Tier 3-4 ores/materials, pre-Nether Wither Skulls,
  // and OP early flight/immortality curios (keep all other themed Terramity loot intact!)
  var terramityOverworldTables = [
    'terramity:chests/infested_lab_loot',
    'terramity:chests/overgrown_facility_loot',
    'terramity:chests/subterranean_shrine_loot',
    'terramity:chests/catacombs_loot',
    'terramity:chests/suspicious_shrine_loot',
  ]
  terramityOverworldTables.forEach(function (tableId) {
    event
      .addLootTableModifier(tableId)
      .replaceLoot('terramity:onyx', 'terramity:sapphire')
      .replaceLoot('terramity:daemonium_chunk', 'minecraft:iron_ingot')
      .replaceLoot('terramity:deepslate_iridescent_ore', 'terramity:topaz')
      .removeLoot('minecraft:wither_skeleton_skull')
      .removeLoot('terramity:hover_charm')
      .removeLoot('terramity:anti_gravity_belt')
      .removeLoot('terramity:tome_of_ascension')
      .removeLoot('terramity:die_of_revival')
  })

  // Terramity Overworld Mobs: stop Duskrok Netherite Scrap & Gatmancer Tier 4 Onyx farming
  event
    .addEntityLootModifier('terramity:duskrok')
    .replaceLoot('minecraft:netherite_scrap', 'minecraft:gold_ingot')

  event
    .addEntityLootModifier('terramity:gatmancer')
    .replaceLoot('terramity:onyx', 'terramity:sapphire')

  // Terramity Tier 3 Nether Chthonic Dungeon: keep Tier 5 Black Matter & Prismatic Jewel in T4-5!
  event
    .addLootTableModifier('terramity:chests/chthonic_dungeon_loot')
    .replaceLoot('terramity:black_matter', 'terramity:daemonium_chunk')
    .replaceLoot('terramity:prismatic_jewel', 'terramity:ruby')

  // High-tier Alloys, Weapons, Relics & Boss Materials: strip/downgrade in Tier 0-1 Overworld chests only
  // (Players braving Tier 2-3 Overworld hotspots or the Nether/Starlight/End can still find them!)
  var earlyBiomeTags = ['#synota:biome_tier_0', '#synota:biome_tier_1']
  var earlyBlockedHighTierLoot = [
    // Ender IO Tier 3
    'enderio:dark_steel_sword',
    'enderio:dark_steel_ingot',
    'enderio:vibrant_alloy_ingot',
    'enderio:pulsating_alloy_ingot',
    'enderio:vibrant_gear',
    'enderio:energized_gear',
    // Born in Chaos Tier 3-5
    'born_in_chaos_v1:dark_metal_ingot',
    'born_in_chaos_v1:dark_metal_nugget',
    'born_in_chaos_v1:dark_metal_block',
    'born_in_chaos_v1:nightmare_scythe',
    'born_in_chaos_v1:darkwarblade',
    'born_in_chaos_v1:soulbane',
    'born_in_chaos_v1:great_reaper_axe',
    'born_in_chaos_v1:supreme_measure',
    'born_in_chaos_v1:all_charm',
    'born_in_chaos_v1:death_totem',
    'born_in_chaos_v1:charmof_fury',
    'born_in_chaos_v1:charmof_power',
    'born_in_chaos_v1:charmof_resistance',
    // Caverns & Chasms Tier 3 Necromium
    'caverns_and_chasms:necromium_ingot',
    'caverns_and_chasms:necromium_nugget',
    'caverns_and_chasms:necromium_sword',
    'caverns_and_chasms:necromium_pickaxe',
    'caverns_and_chasms:necromium_helmet',
    'caverns_and_chasms:necromium_chestplate',
    'caverns_and_chasms:necromium_leggings',
    'caverns_and_chasms:necromium_boots',
    // Iron's Spellbooks Tier 3-4 inks & endgame books
    'irons_spellbooks:epic_ink',
    'irons_spellbooks:legendary_ink',
    'irons_spellbooks:dragonskin_spell_book',
    'irons_spellbooks:netherite_spell_book',
    'irons_spellbooks:blaze_spell_book',
    // Relics progression-skipping curios in Day-1 chests
    'relics:elytra_booster',
    'relics:space_dissector',
    'relics:infinity_ham',
    // Cataclysm / Terramity / Bosses' Rise Tier 3-5 materials & boss gear
    'cataclysm:ignitium_ingot',
    'cataclysm:cursium_ingot',
    'cataclysm:witherite_ingot',
    'cataclysm:void_core',
    'cataclysm:essence_of_the_storm',
    'terramity:black_matter',
    'terramity:profanum',
    'terramity:antiprism',
    'terramity:prismatic_jewel',
    'terramity:void_alloy',
    'terramity:exodium_superalloy',
    'terramity:hellspec_alloy',
    'terramity:conductite',
    'terramity:nyxium',
    'terramity:reverium',
    'terramity:onyx',
    'terramity:iridium',
    'terramity:iridium_chunk',
    'block_factorys_bosses:knight_sword',
    'block_factorys_bosses:knight_helmet',
    'block_factorys_bosses:knight_chestplate',
    'block_factorys_bosses:knight_leggings',
    'block_factorys_bosses:knight_boots',
    'block_factorys_bosses:kraken_trident',
    'block_factorys_bosses:dragon_shank',
  ]
  earlyBiomeTags.forEach(function (bTag) {
    var mod = event
      .addLootTypeModifier(LootType.CHEST)
      .anyDimension('minecraft:overworld')
      .anyBiome(bTag)
      .apply(function (ctx) {
        var tid = ctx && ctx.getLootTableId ? String(ctx.getLootTableId()) : ''
        // Preserve properly sanitized Tier 3-4 megastructure rewards (e.g. WDA Skyships/Palaces/Foundry)
        if (synotaGetStructureLootTier(tid) >= 3) return
        var rem = {}
        var add = []
        ctx.forEachLoot(function (stack) {
          if (!stack || stack.isEmpty()) return
          var id = String(stack.id)
          if (id === 'minecraft:ancient_debris' || id === 'minecraft:netherite_scrap') {
            rem[id] = true
            add.push(LootEntry.of('minecraft:gold_ingot', 1))
          } else if (id === 'minecraft:netherite_ingot') {
            rem[id] = true
            add.push(LootEntry.of('minecraft:diamond', 1))
          }
        })
        for (var k in rem) {
          if (rem[k] === true) ctx.removeLoot(k)
        }
        for (var a = 0; a < add.length; a++) {
          ctx.addLoot(add[a])
        }
      })
    earlyBlockedHighTierLoot.forEach(function (blockedId) {
      mod.removeLoot(blockedId)
    })
  })

  // Wave 14 Landmark & Structure Mods (TotW Modded, Structory, Structory Towers, WDA, Seven Seas,
  // Explorify, Valhelsia Structures): tier-matched anti-skip & mineral-block flood sanitizer!
  event
    .addLootTableModifier(/^(totw_modded|structory|structory_towers|dungeons_arise|dungeons_arise_seven_seas|explorify|valhelsia_structures):.*/)
    .apply(function (ctx) {
      synotaSanitizeWave14StructureLoot(ctx)
    })

  // Terralith Day-1 Fortified/Desert Villages: prevent Day-1 Emerald Blocks, Diamond Ore & Notch Apples
  event
    .addLootTableModifier(/^terralith:village\/.*/)
    .replaceLoot('minecraft:emerald_block', 'minecraft:gold_ingot')
    .replaceLoot('minecraft:deepslate_diamond_ore', 'minecraft:raw_iron')
    .replaceLoot('minecraft:enchanted_golden_apple', 'minecraft:golden_apple')

  event
    .addLootTableModifier('terralith:spire/treasure')
    .removeLoot('minecraft:trident')

  // =========================================================================
  // 4. ADDITIVE BIOME-TIER + STRUCTURE-TIER CHEST CACHES & REROLL TOKENS (T0-T5)
  //    Evaluates native chest loot FIRST: empty, spawn_bonus_chest, and
  //    junk-only filler chests receive ZERO bonus coins and ZERO Reroll Tokens!
  //    Uses effectiveTier = Math.max(biomeTier, structureTier) for Wave 14 mods.
  // =========================================================================
  // Tier 0 (Homestead): Copper ONLY (~35% for 2-6 Copper) + 0.1% Reroll Token
  event
    .addLootTypeModifier(LootType.CHEST)
    .anyBiome('#synota:biome_tier_0')
    .apply(function (ctx) {
      synotaApplyTierChestRewards(ctx, 0)
    })

  // Modest Copper bonus on classic Overworld Treasure chests (Buried Treasure, Pyramids,
  // Jungle Temples, Shipwreck Treasure) — NO early Silver leaks in Tier 0-1!
  var overworldTreasureTables = [
    'minecraft:chests/buried_treasure',
    'minecraft:chests/desert_pyramid',
    'minecraft:chests/jungle_temple',
    'minecraft:chests/shipwreck_treasure',
    'betterdeserttemples:chests/tomb_pharaoh',
    'betterjungletemples:chests/treasure',
  ]
  overworldTreasureTables.forEach(function (tableId) {
    event
      .addLootTableModifier(tableId)
      .addWeightedLoot([1, 2], [
        LootEntry.of('lightmanscurrency:coin_copper', 8).withWeight(3),
        LootEntry.of('lightmanscurrency:coin_copper', 14).withWeight(2),
      ])
  })

  // Tier 1 (Frontier Wilds): Copper ONLY (~45% for 5-14 Copper) + 0.5% Reroll Token + Frontier supplies
  event
    .addLootTypeModifier(LootType.CHEST)
    .anyBiome('#synota:biome_tier_1')
    .apply(function (ctx) {
      synotaApplyTierChestRewards(ctx, 1)
    })

  event
    .addLootTypeModifier(LootType.CHEST)
    .anyBiome('#synota:biome_tier_1')
    .randomChance(0.4)
    .addWeightedLoot([1, 1], [
      LootEntry.of('minecraft:raw_iron', 3).withWeight(4),
      LootEntry.of('thermal:raw_tin', 3).withWeight(3),
      LootEntry.of('thermal:raw_silver', 2).withWeight(3),
      LootEntry.of('thermal:raw_lead', 2).withWeight(3),
      LootEntry.of('minecraft:raw_gold', 2).withWeight(2),
      LootEntry.of('irons_spellbooks:arcane_essence', 3).withWeight(2),
    ])

  // Tier 2 (Harsh Overworld Peaks/Caves + The Aether):
  // Copper (~50% for 10-24) + RARE Silver (~12% for 1-2) + 1.0% Reroll Token + Tier 2 ores & alloys
  event
    .addLootTypeModifier(LootType.CHEST)
    .anyBiome('#synota:biome_tier_2')
    .apply(function (ctx) {
      synotaApplyTierChestRewards(ctx, 2)
    })

  event
    .addLootTypeModifier(LootType.CHEST)
    .anyBiome('#synota:biome_tier_2')
    .randomChance(0.5)
    .addWeightedLoot([1, 1], [
      LootEntry.of('minecraft:diamond', 2).withWeight(3),
      LootEntry.of('thermal:raw_nickel', 3).withWeight(3),
      LootEntry.of('terramity:sapphire', 2).withWeight(3),
      LootEntry.of('terramity:topaz', 2).withWeight(3),
      LootEntry.of('aether:zanite_gemstone', 2).withWeight(2),
      LootEntry.of('tconstruct:steel_ingot', 2).withWeight(2),
      LootEntry.of('botania:manasteel_ingot', 2).withWeight(2),
      LootEntry.of('irons_spellbooks:uncommon_ink', 1).withWeight(2),
    ])

  // Tier 3 Dimension Chests (The Nether / Eternal Starlight / Otherside):
  // Copper (~50% for 18-40) + RARE Silver (~22% for 1-4; NO Gold!) + 2.0% Reroll Token + T3 ores
  var tier3Dims = ['minecraft:the_nether', 'eternal_starlight:starlight', 'deeperdarker:otherside']
  event
    .addLootTypeModifier(LootType.CHEST)
    .anyDimension(tier3Dims)
    .anyBiome('#synota:biome_tier_3')
    .apply(function (ctx) {
      synotaApplyTierChestRewards(ctx, 3)
    })

  event
    .addLootTypeModifier(LootType.CHEST)
    .anyDimension(tier3Dims)
    .anyBiome('#synota:biome_tier_3')
    .randomChance(0.55)
    .addWeightedLoot([1, 1], [
      LootEntry.of('minecraft:netherite_scrap', 1).withWeight(2),
      LootEntry.of('tconstruct:raw_cobalt', 3).withWeight(3),
      LootEntry.of('forbidden_arcanus:arcane_crystal', 2).withWeight(3),
      LootEntry.of('malum:raw_soulstone', 3).withWeight(3),
      LootEntry.of('terramity:ruby', 2).withWeight(3),
      LootEntry.of('terramity:iridium_chunk', 2).withWeight(2),
      LootEntry.of('enderio:dark_steel_ingot', 2).withWeight(2),
      LootEntry.of('irons_spellbooks:rare_ink', 1).withWeight(2),
    ])

  // Overworld Tier 3 Hotspots (Deep Dark / Volcanic / Caldera / Scorched Caves):
  // Capped to Tier 2 coin/reroll curve & Tier 2+ loot so Day-1 Overworld explorers cannot skip progression!
  event
    .addLootTypeModifier(LootType.CHEST)
    .anyDimension('minecraft:overworld')
    .anyBiome('#synota:biome_tier_3')
    .apply(function (ctx) {
      synotaApplyTierChestRewards(ctx, 2)
    })

  event
    .addLootTypeModifier(LootType.CHEST)
    .anyDimension('minecraft:overworld')
    .anyBiome('#synota:biome_tier_3')
    .randomChance(0.45)
    .addWeightedLoot([1, 1], [
      LootEntry.of('minecraft:diamond', 2).withWeight(3),
      LootEntry.of('minecraft:raw_gold', 4).withWeight(3),
      LootEntry.of('terramity:sapphire', 2).withWeight(3),
      LootEntry.of('terramity:topaz', 2).withWeight(3),
      LootEntry.of('irons_spellbooks:uncommon_ink', 2).withWeight(2),
    ])

  // Tier 4 & Tier 5 (The End / Nullscape / Blood Magic Dungeon / End Cities / Cataclysm Vaults):
  //   Tier 4: Silver (~45% for 2-6) + RARE Gold (~12% for 1) + 3.0% Reroll Token
  //   Tier 5 (End Cities, Nullscape outer biomes, Blood Magic Dungeon, Cataclysm/Pinnacle vaults):
  //           Silver (~55% for 4-10) + RARE Gold (~22% for 1-2) + 4.0% Reroll Token
  event
    .addLootTypeModifier(LootType.CHEST)
    .anyBiome('#synota:biome_tier_4')
    .apply(function (ctx) {
      synotaApplyTierChestRewards(ctx, synotaIsTier5Chest(ctx) ? 5 : 4)
    })

  event
    .addLootTypeModifier(LootType.CHEST)
    .anyBiome('#synota:biome_tier_4')
    .randomChance(0.6)
    .addWeightedLoot([1, 1], [
      LootEntry.of('mekanism:raw_osmium', 3).withWeight(3),
      LootEntry.of('mekanism:raw_uranium', 2).withWeight(3),
      LootEntry.of('mekanism:fluorite_gem', 4).withWeight(3),
      LootEntry.of('terramity:onyx', 2).withWeight(2),
      LootEntry.of('botania:mana_diamond', 2).withWeight(2),
      LootEntry.of('irons_spellbooks:epic_ink', 1).withWeight(2),
    ])

  // =========================================================================
  // 5. BARREN MODDED DUNGEON CHEST BUFFS (MAKING HARD LANDMARKS WORTH CLEARING!)
  // =========================================================================
  // The Aether (Tier 2 Hub): Bronze & Silver Dungeons get Aether Delight & T2 synergy fuel; Gold gets Gold Coins
  event
    .addLootTableModifier('aether:chests/dungeon/bronze/bronze_dungeon_loot')
    .randomChance(0.65)
    .addWeightedLoot([1, 2], [
      LootEntry.of('aetherdelight:ambrosia_dew', 1).withWeight(3),
      LootEntry.of('aetherdelight:swet_syrup', 1).withWeight(3),
      LootEntry.of('tconstruct:steel_ingot', 2).withWeight(2),
      LootEntry.of('botania:manasteel_ingot', 2).withWeight(2),
    ])

  event
    .addLootTableModifier('aether:chests/dungeon/silver/silver_dungeon_loot')
    .randomChance(0.75)
    .addWeightedLoot([1, 2], [
      LootEntry.of('aetherdelight:ambrosia_dew', 2).withWeight(3),
      LootEntry.of('tconstruct:steel_ingot', 3).withWeight(3),
      LootEntry.of('botania:manasteel_ingot', 3).withWeight(3),
      LootEntry.of('irons_spellbooks:rare_ink', 1).withWeight(2),
    ])

  event
    .addLootTableModifier('aether:chests/dungeon/gold/gold_dungeon_reward')
    .addLoot(LootEntry.of('lightmanscurrency:coin_gold', 2))

  // Mowzie's Mobs Monastery & Umvuthana Grove (currently 90%+ stone/grass/paper)
  event
    .addLootTableModifier('mowziesmobs:chests/monastery_chest')
    .addLoot(
      LootEntry.of('lightmanscurrency:coin_iron', 10),
      LootEntry.of('farmersdelight:roast_chicken', 1),
      LootEntry.of('irons_spellbooks:arcane_essence', 6)
    )

  event
    .addLootTableModifier('mowziesmobs:chests/umvuthana_grove_chest')
    .addLoot(
      LootEntry.of('lightmanscurrency:coin_iron', 8),
      LootEntry.of('minecraft:gold_ingot', 3),
      LootEntry.of('irons_spellbooks:arcane_essence', 4)
    )

  // YUNG's Better Ocean Monument (currently only Nautilus Shells + Prismarine)
  event
    .addLootTableModifier('betteroceanmonuments:chests/upper_side_chamber')
    .addLoot(
      LootEntry.of('lightmanscurrency:coin_iron', 20),
      LootEntry.of('minecraft:gold_ingot', 6),
      LootEntry.of('minecraft:diamond', 2)
    )
    .addWeightedLoot([1, 1], [
      LootEntry.of('minecraft:trident', 1).withWeight(1),
      LootEntry.of('irons_spellbooks:rare_ink', 1).withWeight(2),
      LootEntry.of('minecraft:heart_of_the_sea', 1).withWeight(1),
    ])

  // YUNG's Better Witch Hut (modest early alchemical/coin boost)
  event
    .addLootTableModifier('betterwitchhuts:chests/hut_0')
    .addLoot(
      LootEntry.of('lightmanscurrency:coin_iron', 5),
      LootEntry.of('irons_spellbooks:arcane_essence', 5)
    )

  // BOMD Lich Tower (currently generic iron/ice/basalt) & Nether Gauntlet (currently ONLY 1x blazing_eye!)
  event
    .addLootTableModifier('bosses_of_mass_destruction:chests/lich_tower')
    .addLoot(
      LootEntry.of('lightmanscurrency:coin_iron', 18),
      LootEntry.of('irons_spellbooks:arcane_essence', 10),
      LootEntry.of('irons_spellbooks:rare_ink', 1)
    )

  event
    .addLootTableModifier('bosses_of_mass_destruction:chests/gauntlet')
    .addLoot(
      LootEntry.of('lightmanscurrency:coin_gold', 2),
      LootEntry.of('minecraft:netherite_scrap', 2),
      LootEntry.of('minecraft:blaze_rod', 3),
      LootEntry.of('irons_spellbooks:epic_ink', 1)
    )

  // =========================================================================
  // 6. BASELINE MOB COINS + MISSING VANILLA/MODDED BOSS PAYOUTS + WARDEN FIX
  //    (Zero overlap with 04_loot_and_bosses.js, 04b_bosses_tier2_3.js, 04c!)
  // =========================================================================
  // Standard hostile mobs: light Copper Coin pocket change on player kill (Tier 0 baseline)
  var standardMobs = [
    'minecraft:zombie',
    'minecraft:husk',
    'minecraft:drowned',
    'minecraft:skeleton',
    'minecraft:stray',
    'minecraft:creeper',
    'minecraft:spider',
    'minecraft:cave_spider',
    'minecraft:phantom',
    'minecraft:pillager',
    'minecraft:zombified_piglin',
  ]
  standardMobs.forEach(function (mobId) {
    event
      .addEntityLootModifier(mobId)
      .killedByPlayer()
      .randomChance(0.25)
      .addWeightedLoot([1, 4], [
        LootEntry.of('lightmanscurrency:coin_copper', 1).withWeight(1),
      ])
  })

  // Tough / Aether / Nether / Deep mobs: modest Copper pouches on player kill
  var toughMobs = [
    'minecraft:enderman',
    'minecraft:witch',
    'minecraft:vindicator',
    'minecraft:blaze',
    'minecraft:wither_skeleton',
    'minecraft:piglin',
    'minecraft:ghast',
    'minecraft:guardian',
    'minecraft:hoglin',
    'aether:zephyr',
    'aether:cockatrice',
    'aether:sentry',
  ]
  toughMobs.forEach(function (mobId) {
    event
      .addEntityLootModifier(mobId)
      .killedByPlayer()
      .randomChance(0.45)
      .addWeightedLoot([1, 3], [
        LootEntry.of('lightmanscurrency:coin_copper', 3).withWeight(3),
        LootEntry.of('lightmanscurrency:coin_copper', 5).withWeight(2),
      ])
  })

  // Elite / Raid mini-bosses: 2-4 Silver Coins on player kill
  var eliteMobs = [
    'minecraft:evoker',
    'minecraft:ravager',
    'minecraft:piglin_brute',
  ]
  eliteMobs.forEach(function (mobId) {
    event
      .addEntityLootModifier(mobId)
      .killedByPlayer()
      .randomChance(0.85)
      .addWeightedLoot([1, 2], [
        LootEntry.of('lightmanscurrency:coin_iron', 2).withWeight(1),
      ])
  })

  // Wave 4b Otherside Elite (Deeper & Darker): 6-12 Silver Coins on player kill
  // (Excluded from generic spawn-tier mob bonus below to prevent double-dropping)
  event
    .addEntityLootModifier('deeperdarker:shattered')
    .killedByPlayer()
    .randomChance(0.8)
    .addWeightedLoot([1, 2], [
      LootEntry.of('lightmanscurrency:coin_iron', 6).withWeight(1),
    ])

  // Restore vanilla Sculk Catalyst on Warden (wiped out by skarrier_mobs' warden.json override!)
  // + award 80 Silver for conquering the Deep Dark's apex threat
  event
    .addEntityLootModifier('minecraft:warden')
    .addLoot(LootEntry.of('minecraft:sculk_catalyst', 1))

  event
    .addEntityLootModifier('minecraft:warden')
    .killedByPlayer()
    .addLoot(LootEntry.of('lightmanscurrency:coin_iron', 80))

  // Elder Guardian (Ocean Monument mini-boss): buffed from 1-2 S -> 15 Silver + rare Heart of the Sea
  event
    .addEntityLootModifier('minecraft:elder_guardian')
    .killedByPlayer()
    .addLoot(LootEntry.of('lightmanscurrency:coin_iron', 15))

  event
    .addEntityLootModifier('minecraft:elder_guardian')
    .killedByPlayer()
    .randomChance(0.25)
    .addLoot(LootEntry.of('minecraft:heart_of_the_sea', 1))

  // Curated coin payouts for Vanilla & Modded Bosses NOT covered by 04 / 04b / 04c
  var curatedExtraBossCoins = [
    // Tier 1-2 Overworld Martial / Crypt Bosses
    { entity: 'mowziesmobs:sculptor', coin: 'lightmanscurrency:coin_iron', count: 30 },
    { entity: 'irons_spellbooks:dead_king', coin: 'lightmanscurrency:coin_iron', count: 60 },
    // Tier 2-3 Wave 2 & Wave 4b Non-Overlapping Side Encounters
    { entity: 'deep_aether:eots_controller', coin: 'lightmanscurrency:coin_iron', count: 75 },
    { entity: 'deeperdarker:shriek_worm', coin: 'lightmanscurrency:coin_iron', count: 45 },
    { entity: 'deeperdarker:stalker', coin: 'lightmanscurrency:coin_gold', count: 2 },
    { entity: 'skarrier_mobs:slither_matriarch', coin: 'lightmanscurrency:coin_iron', count: 40 },
    { entity: 'skarrier_mobs:colossadon', coin: 'lightmanscurrency:coin_iron', count: 45 },
    { entity: 'skarrier_mobs:tunnel_gore', coin: 'lightmanscurrency:coin_iron', count: 50 },
    { entity: 'terramity:duskrok', coin: 'lightmanscurrency:coin_iron', count: 12 },
    // Tier 3 Nether Bosses
    { entity: 'terramity:hellrok', coin: 'lightmanscurrency:coin_gold', count: 3 },
    { entity: 'minecraft:wither', coin: 'lightmanscurrency:coin_gold', count: 3 },
    { entity: 'bosses_of_mass_destruction:gauntlet', coin: 'lightmanscurrency:coin_gold', count: 3 },
    // Tier 4 End & Shadow Wizard Side Bosses
    { entity: 'minecraft:ender_dragon', coin: 'lightmanscurrency:coin_gold', count: 10 },
    { entity: 'bosses_of_mass_destruction:obsidilith', coin: 'lightmanscurrency:coin_gold', count: 12 },
    { entity: 'terramity:enchanter_merlin', coin: 'lightmanscurrency:coin_gold', count: 12 },
    { entity: 'terramity:sorceress_circe', coin: 'lightmanscurrency:coin_gold', count: 12 },
  ]

  curatedExtraBossCoins.forEach(function (entry) {
    event
      .addEntityLootModifier(entry.entity)
      .killedByPlayer()
      .addLoot(LootEntry.of(entry.coin, entry.count))
  })
})

// =========================================================================
// 7. SPAWN-LOCKED TIERED MOB BONUS REWARDS (ZERO BIOME-EDGE CHEESE!)
//    Reads `synota_biome_tier` stamped on mob spawn by synota_core (Agent 1).
//    Even if kited out of a Tier 2-4 biome into Tier 0, killing a scaled mob
//    still rewards its true spawn-tier Coins & bonus XP (real players only!).
// =========================================================================
var SYNOTA_CURATED_BOSS_EXCLUSIONS = [
  'minecraft:wither',
  'minecraft:ender_dragon',
  'minecraft:warden',
  'minecraft:elder_guardian',
  'mowziesmobs:ferrous_wroughtnaut',
  'mowziesmobs:frostmaw',
  'mowziesmobs:umvuthi',
  'mowziesmobs:sculptor',
  'irons_spellbooks:dead_king',
  'bosses_of_mass_destruction:void_blossom',
  'bosses_of_mass_destruction:lich',
  'bosses_of_mass_destruction:gauntlet',
  'bosses_of_mass_destruction:obsidilith',
  'aether:slider',
  'aether:valkyrie_queen',
  'aether:sun_spirit',
  'deep_aether:eots_controller',
  'deeperdarker:shattered',
  'deeperdarker:shriek_worm',
  'deeperdarker:stalker',
  'cataclysm:netherite_monstrosity',
  'cataclysm:ignis',
  'cataclysm:ender_guardian',
  'cataclysm:the_harbinger',
  'cataclysm:the_leviathan',
  'cataclysm:ancient_remnant',
  'cataclysm:maledictus',
  'cataclysm:scylla',
  'botania:doppleganger',
  'terramity:gob',
  'terramity:super_sniffer',
  'terramity:ultra_sniffer',
  'terramity:trial_guardian',
  'terramity:virtue',
  'terramity:enchanter_merlin',
  'terramity:sorceress_circe',
  'terramity:gundalf',
  'terramity:duskrok',
  'terramity:hellrok',
  'skarrier_mobs:endorah_body',
  'skarrier_mobs:endorah_head_main',
  'skarrier_mobs:endorah_head_main_flying',
  'skarrier_mobs:grave_construct',
  'skarrier_mobs:grave_construct_phase_melee',
  'skarrier_mobs:grave_construct_phase_ranged',
  'skarrier_mobs:slither_matriarch',
  'skarrier_mobs:colossadon',
  'skarrier_mobs:tunnel_gore',
  // Wave 9 Curated Bosses & Named Elites (Bosses' Rise, Eternal Starlight, Born in Chaos)
  'block_factorys_bosses:yeti',
  'block_factorys_bosses:sandworm',
  'block_factorys_bosses:kraken',
  'block_factorys_bosses:kraken_tentacle',
  'block_factorys_bosses:infernal_dragon',
  'block_factorys_bosses:underworld_knight',
  'eternal_starlight:the_gatekeeper',
  'eternal_starlight:permafrost',
  'eternal_starlight:starlight_golem',
  'eternal_starlight:lunar_monstrosity',
  'eternal_starlight:solar_creeper',
  'born_in_chaos_v1:lord_pumpkinhead',
  'born_in_chaos_v1:lord_pumpkinhead_withouta_horse',
  'born_in_chaos_v1:lord_the_headless',
  'born_in_chaos_v1:sir_pumpkinhead',
  'born_in_chaos_v1:sir_pumpkinhead_without_horse',
  'born_in_chaos_v1:sir_the_headless',
  'born_in_chaos_v1:supreme_bonescaller',
  'born_in_chaos_v1:supreme_bonescaller_stage_2',
  'born_in_chaos_v1:krampus',
  'born_in_chaos_v1:missioner',
  'born_in_chaos_v1:nightmare_stalker',
  'born_in_chaos_v1:lifestealer',
  'born_in_chaos_v1:lifestealer_true_form',
  'born_in_chaos_v1:fallen_chaos_knight',
  'born_in_chaos_v1:dire_hound_leader',
]

EntityEvents.death(function (event) {
  try {
    var entity = event.entity
    var source = event.source
    if (!entity || !source || entity.level.isClientSide()) return
    if (!entity.monster) return

    var player = source.player
    if (!player || player.fake) return

    var mobTier = entity.persistentData.getInt('synota_biome_tier')
    if (!mobTier || mobTier <= 0) return

    var etype = String(entity.type)
    if (SYNOTA_CURATED_BOSS_EXCLUSIONS.indexOf(etype) !== -1) return

    // Grant spawn-tier scaled coin pouch & bonus XP (capped to prevent Enderman/Nether mob-farm inflation)
    if (mobTier === 1) {
      if (Math.random() < 0.45) {
        entity.block.popItem(Item.of('lightmanscurrency:coin_copper', synotaRandInt(8, 16)))
      }
      player.giveExperiencePoints(6)
    } else if (mobTier === 2) {
      if (Math.random() < 0.50) {
        entity.block.popItem(Item.of('lightmanscurrency:coin_iron', synotaRandInt(1, 2)))
      }
      player.giveExperiencePoints(12)
    } else if (mobTier === 3) {
      if (Math.random() < 0.45) {
        entity.block.popItem(Item.of('lightmanscurrency:coin_iron', synotaRandInt(2, 5)))
      }
      player.giveExperiencePoints(22)
    } else if (mobTier >= 4) {
      if (Math.random() < 0.50) {
        entity.block.popItem(Item.of('lightmanscurrency:coin_iron', synotaRandInt(4, 8)))
      }
      player.giveExperiencePoints(32)
    }
  } catch (err) {
    console.warn('[Synota Loot Balance] Spawn-tier mob bonus skipped: ' + err)
  }
})
