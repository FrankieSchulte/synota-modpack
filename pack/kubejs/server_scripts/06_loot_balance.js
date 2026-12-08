// priority: 650
// Agent 3 (Skill Tree, Economy & Loot) — NeoForge 1.21.1 / LootJS 3.7.0
// Biome-Tier, Structure-Tier & Wave 4 Loot Progression & Balance (Tiers 0-5)
//
// 1. Disables Lightman's Currency's native chest GLM & Epic Fight's global random skillbook GLM
//    (paired with empty datapack overrides for lightmanscurrency:loot_table/loot_addons/{chest,entity,boss}/*)
//    so Day-1 Buried Treasure never drops Platinum Coins and Combat Manuals stay curated rewards.
// 2. Strips all 33 unused non-Terraria Lightman's coins/piles/blocks across CHEST, ENTITY, and VAULT
//    loot + Lightman's village/archaeology coin leaks + Overworld Helium Flamingo.
// 3. Surgical P0 Overworld anti-skip nerfs (preserving every mod's unique structure personality!):
//    no Day-1 Ancient Debris / Netherite / Tier 3-5 alloys / Heavy Core / Mace / Simply Swords uniques
//    / high-tier Scorched Guns blueprints & guns / Reliquary OP charms in Tier 0-1 Overworld chests,
//    toned-down Terralith Day-1 villages, Hexerei coffer gold-block caps, landmark anti-flood sanitizer,
//    and Vanilla 1.21 + Not Enough Trials split/secret/tutorial vaults & Boss Spawner Heavy Core/Trident guards.
// 4. Additive Biome-Tier + Structure-Tier Chest Caches (#synota:biome_tier_0 .. #synota:biome_tier_4)
//    tuned for the post-World-Audit ~80% underground clutter trim + Underground Delve bonuses +
//    Cataclysm Acropolis / Bosses' Rise / Hexerei Dark Coven / Scorched Guns coverage.
// 5. Spawn-Locked Tiered Mob Coin & XP Rewards (reads synota_biome_tier stamped on spawn by
//    synota_core so kiting a Tier 2-4 mob across a biome border never cheeses rewards) + baseline
//    mob coins (incl. 1.21 Bogged & Breeze) + non-overlapping boss coin payouts + barren dungeon buffs.
//
// NOTE: Strictly uses `var` and `function` (KubeJS 2101.7 / Rhino rule — never `const` or `let`).

function synotaRandInt(minVal, maxVal) {
  return minVal + Math.floor(Math.random() * (maxVal - minVal + 1))
}

function synotaRolls(minVal, maxVal) {
  if (minVal === maxVal) return minVal
  return [minVal, maxVal]
}

function synotaEntry(itemId, count, weight) {
  var entry = LootEntry.of(Item.of(itemId, count || 1))
  if (weight !== undefined && weight !== null) {
    entry = entry.withWeight(weight)
  }
  return entry
}

function synotaGetTableId(context) {
  try {
    if (!context) return ''
    if (context.getId) return String(context.getId())
    if (context.getQueriedLootTableId) return String(context.getQueriedLootTableId())
  } catch (err) {
    return ''
  }
  return ''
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
  'minecraft:short_grass': true,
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

function synotaChestHasRealLoot(context, loot) {
  try {
    if (!context || !loot) return false
    var tid = synotaGetTableId(context)
    if (tid === 'minecraft:chests/spawn_bonus_chest') return false
    // Skip Trial Spawner drop tables (type=minecraft:chest) so NET spawners never stack chest coins
    if (tid.indexOf('spawners/') !== -1) return false
    var sz = loot.size()
    if (sz <= 0) return false
    for (var i = 0; i < sz; i++) {
      var stack = loot.get(i)
      if (!synotaIsJunkChestItem(stack)) {
        return true
      }
    }
    return false
  } catch (err) {
    return false
  }
}

function synotaIsTier5Chest(context) {
  try {
    if (!context) return false
    var tid = synotaGetTableId(context)
    if (
      tid.indexOf('end_city') !== -1 ||
      tid === 'cataclysm:chests/acropolis_treasure' ||
      tid === 'cataclysm:chests/desert_treasure' ||
      tid === 'cataclysm:chests/frosted_prison_treasure' ||
      tid.indexOf('dungeons_and_taverns:chests/end') !== -1 ||
      tid.indexOf('enigmaticlegacyplus:chests/end_') === 0
    ) {
      return true
    }
    var lvl = context.getLevel ? context.getLevel() : null
    if (lvl && context.getPosition) {
      var pos = context.getPosition()
      if (pos) {
        var blk = lvl.getBlock(Math.floor(pos.x()), Math.floor(pos.y()), Math.floor(pos.z()))
        if (blk && blk.biomeId) {
          var bId = String(blk.biomeId)
          if (bId.indexOf('nullscape:') === 0) return true
        }
      }
    }
  } catch (err) {
    return false
  }
  return false
}

function synotaApplyTierChestRewards(context, loot, biomeTier) {
  if (!synotaChestHasRealLoot(context, loot)) return
  var tid = synotaGetTableId(context)
  var structureTier = synotaGetStructureLootTier(tid)
  var effectiveTier = structureTier > biomeTier ? structureTier : biomeTier
  if (synotaIsTier5Chest(context) && effectiveTier < 5) {
    effectiveTier = 5
  }
  if (effectiveTier < 0) effectiveTier = 0
  if (effectiveTier > 5) effectiveTier = 5
  var cfg = SYNOTA_CHEST_TIER_BY_NUM[effectiveTier]
  if (!cfg) return
  if (cfg.primaryCoin && Math.random() < cfg.primaryChance) {
    loot.addItem(Item.of(cfg.primaryCoin, synotaRandInt(cfg.primaryMin, cfg.primaryMax)))
  }
  if (cfg.rareCoin && Math.random() < cfg.rareChance) {
    loot.addItem(Item.of(cfg.rareCoin, synotaRandInt(cfg.rareMin, cfg.rareMax)))
  }
  if (cfg.rerollChance > 0 && Math.random() < cfg.rerollChance) {
    loot.addItem(Item.of('synota:perk_reroll_token', 1))
  }
}

// Verified non-"minecraft:chest" standalone container loot tables (zero overlap with LootType.CHEST)
var SYNOTA_NON_CHEST_STANDALONE_CONTAINERS = /^(artifacts:chests\/campsite_(chest|barrel)$|beachparty:chests\/.*|bosses_of_mass_destruction:chests\/(gauntlet|obsidilith)$|ctov:chests\/village\/village_(bakery|forager|library|smith)$|dungeons_arise:chests\/(bathhouse\/bathhouse_(barrels|normal)|greenwood_pub\/greenwood_pub_(barrels_hallways|barrels_normal|normal)|mechanical_nest\/mechanical_nest_supply|mining_complex\/mining_complex_(barrel|dripstone_normal|lush_normal))$|irons_spellbooks:chests\/(battleground\/.*|catacombs\/(armory_loot|coffin_loot|dead_king_vault|hidden_trough_treasure|wall_loot)|citadel\/.*|evoker_fort\/guard_tower|filler_storage_loot|generic_magic_treasure|mountain_tower\/ice_barrel|priest_house|pyromancer_tower\/(burnt_chest|fire_ale_cask|fire_ale_trove|old_cask|pyromancer_basic_storage))$|minecraft:chests\/trial_chambers\/end_chest$|nova_structures:chests\/(lone_citadel\/c_supply|toxic_lair\/toxic_(boss_|ominous_)?vault)$|structory:(harvest\/old_manor\/(common|treasure)|ruin\/(swamp\/loot|taiga\/(illager_high|illager_low|illager_treasure|loot)))$|supplementaries:loot\/galleon\/safe.*$|terralith:(igloo|witch_hut|mage\/(barracks|treasure)|underground\/giant_bee_hive|village\/(desert|fortified)\/.*)$|incendium:(pipeline\/(common|uncommon|rare|treasure)|lab\/(piglin_loot|rare|treasure)|reactor\/(office|office_treasure|treasure)|sanctum\/(coffin|common_loot|lower_loot|tax_collector)|cvill\/(blacksmith|butcher|farmer|low|lumberjack|medium))$)/

// Injected non-"minecraft:chest" chest subtables: sanitize/early-block without double-rolling tier coins
var SYNOTA_NON_CHEST_ALL_CONTAINERS = /^(artifacts:chests\/campsite_(chest|barrel(\/.*)?)$|beachparty:chests\/.*|bosses_of_mass_destruction:chests\/(gauntlet|obsidilith)$|ctov:chests\/village\/village_(bakery|forager|library|smith)$|dungeons_arise:chests\/(bathhouse\/bathhouse_(barrels|normal)|greenwood_pub\/greenwood_pub_(barrels_hallways|barrels_normal|normal)|mechanical_nest\/mechanical_nest_supply|mining_complex\/mining_complex_(barrel|dripstone_normal|lush_normal))$|irons_spellbooks:chests\/.*|minecraft:chests\/trial_chambers\/end_chest$|mynethersdelight:chests\/mnd_bastion_.*|nova_structures:chests\/(lone_citadel\/c_supply|toxic_lair\/toxic_(boss_|ominous_)?vault)$|scguns:chests\/scguns_.*|structory:(harvest\/old_manor\/(common|treasure)|ruin\/(swamp\/loot|taiga\/(illager_high|illager_low|illager_treasure|loot)))$|supplementaries:loot\/galleon\/.*|terralith:(igloo|witch_hut|mage\/(barracks|extras|treasure)|underground\/giant_bee_hive|village\/(desert|fortified)\/.*)$|tide:chests\/crates\/.*|incendium:(pipeline\/(common|uncommon|rare|treasure|junk)|lab\/(piglin_loot|rare|treasure|junk)|reactor\/(office|office_treasure|treasure)|sanctum\/(coffin|common_loot|lower_loot|tax_collector)|cvill\/(blacksmith|butcher|farmer|low|lumberjack|medium)|castle\/barrel\/.*)$|forbidden_arcanus:chests\/additions\/.*)/

// =========================================================================
// STRUCTURE-TIER RESOLVER & ANTI-SKIP / ANTI-FLOOD SANITIZER
// Covers all 7 landmark structure mods + Vanilla 1.21 & Not Enough Trials
// + Cataclysm (incl. Acropolis) + Bosses' Rise + Hexerei + Scorched Guns +
// Ars Additions + Caverns & Chasms + Nova Structures + Eternal Starlight.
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
  'chests/aviary/',
]

var SYNOTA_W14_WDA_T3 = [
  'chests/bandit_towers/',
  'chests/ceryneian_hind/',
  'chests/coliseum/',
  'chests/foundry/',
  'chests/heavenly_rider/',
  'chests/heavenly_challenger/',
  'chests/heavenly_conqueror/',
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

  if (ns === 'minecraft') {
    if (path === 'chests/end_city_treasure') return 4
    if (
      path.indexOf('chests/bastion_') === 0 ||
      path === 'chests/nether_bridge' ||
      path.indexOf('chests/nether_fortress/') === 0 ||
      path.indexOf('chests/ancient_city') === 0
    ) {
      return 3
    }
    if (
      path.indexOf('chests/trial_chambers/') === 0 ||
      path.indexOf('pots/trial_chambers/') === 0 ||
      path === 'chests/woodland_mansion' ||
      path.indexOf('chests/illager_mansion/') === 0 ||
      path.indexOf('chests/stronghold_') === 0 ||
      path.indexOf('chests/shater') === 0 ||
      path === 'chests/chest_level_3' ||
      path === 'chests/firewell_d'
    ) {
      return 2
    }
    if (
      path === 'chests/abandoned_mineshaft' ||
      path === 'chests/simple_dungeon' ||
      path === 'chests/desert_pyramid' ||
      path === 'chests/jungle_temple' ||
      path === 'chests/ruined_portal' ||
      path === 'chests/buried_treasure' ||
      path.indexOf('chests/shipwreck_') === 0 ||
      path.indexOf('chests/underwater_ruin_') === 0 ||
      path === 'chests/pillager_outpost' ||
      path === 'chests/igloo_chest' ||
      path === 'chests/chest_level_1' ||
      path === 'chests/chest_level_2'
    ) {
      return 1
    }
    return 0
  }
  if (ns === 'cataclysm') {
    if (
      path === 'chests/acropolis_treasure' ||
      path === 'chests/desert_treasure' ||
      path === 'chests/frosted_prison_treasure'
    ) {
      return 4
    }
    if (path.indexOf('chests/') === 0) return 2
    return 0
  }
  if (ns === 'eternal_starlight') {
    if (path.indexOf('chests/') === 0) return 3
    return 0
  }
  if (ns === 'aether' || ns === 'deep_aether') {
    if (path.indexOf('chests/') === 0) return 2
    return 0
  }
  if (ns === 'incendium') {
    return 3
  }
  if (ns === 'betterfortresses') {
    if (path.indexOf('chests/') === 0) return 3
    return 0
  }
  if (ns === 'betterstrongholds') {
    if (path.indexOf('chests/') === 0) return 2
    return 0
  }
  if (ns === 'betterdungeons') {
    if (path.indexOf('small_nether_dungeon/') === 0) return 3
    if (path.indexOf('chests/') !== -1) return 1
    return 0
  }
  if (ns === 'betterdeserttemples' || ns === 'betterjungletemples' || ns === 'artifacts' || ns === 'biomeswevegone') {
    if (path.indexOf('chests/') === 0) return 1
    return 0
  }
  if (ns === 'yungsextras') {
    if (path.indexOf('desert/') === 0 || path.indexOf('chests/') === 0) return 1
    return 0
  }
  if (ns === 'supplementaries') {
    if (path.indexOf('loot/galleon/') === 0 || path.indexOf('chests/') === 0) return 1
    return 0
  }
  if (ns === 'bosses_of_mass_destruction') {
    if (path === 'chests/obsidilith') return 4
    if (path === 'chests/gauntlet') return 3
    if (path.indexOf('chests/') === 0) return 2
    return 0
  }
  if (ns === 'irons_spellbooks') {
    if (path.indexOf('chests/citadel/') === 0 || path.indexOf('chests/battleground/') === 0) return 3
    if (
      path.indexOf('chests/catacombs/') === 0 ||
      path.indexOf('chests/evoker_fort') === 0 ||
      path.indexOf('chests/pyromancer_tower') === 0 ||
      path.indexOf('chests/mountain_tower') === 0 ||
      path.indexOf('chests/impaled_icebreaker') === 0
    ) {
      return 2
    }
    if (path.indexOf('chests/') === 0) return 1
    return 0
  }
  if (ns === 'terralith') {
    if (path.indexOf('spire/') === 0 || path === 'mage/treasure') return 2
    if (
      path.indexOf('village/') === 0 ||
      path === 'desert_outpost' ||
      path === 'igloo' ||
      path === 'witch_hut' ||
      path.indexOf('mage/') === 0 ||
      path.indexOf('ruin/') === 0 ||
      path.indexOf('underground/') === 0 ||
      path.indexOf('chests/') === 0
    ) {
      return 1
    }
    return 0
  }
  if (ns === 'ctov') {
    if (path.indexOf('chests/village/') === 0 || path.indexOf('chests/') === 0) return 1
    return 0
  }
  if (ns === 'block_factorys_bosses') {
    if (path.indexOf('chests/underworld_arena') === 0) return 4
    if (path.indexOf('chests/dragon_tower') === 0) return 3
    return 0
  }
  if (ns === 'beachparty' || ns === 'crabbersdelight') {
    if (path.indexOf('chests/') === 0) return 1
    return 0
  }
  if (ns === 'tide') {
    if (path.indexOf('chests/crates/') !== 0) return 0
    if (path.indexOf('end') !== -1 || path.indexOf('purpur') !== -1) return 4
    if (path.indexOf('nether') !== -1 || path.indexOf('obsidian') !== -1 || path.indexOf('crimson') !== -1 || path.indexOf('warped') !== -1) return 3
    if (path.indexOf('deep') !== -1 || path.indexOf('ocean') !== -1) return 2
    return 1
  }
  if (ns === 'hexerei') {
    if (path === 'chests/dark_coven_coffer' || path === 'chests/nature_coven_coffer') return 2
    if (path.indexOf('chests/') === 0) return 1
    return 0
  }
  if (ns === 'scguns') {
    if (path === 'chests/trench_supply' || path === 'chests/village_gunsmith') return 1
    if (
      path.indexOf('chests/asgharian_') === 0 ||
      path.indexOf('chests/cog_chamber_') === 0 ||
      path.indexOf('chests/osgood_lab_') === 0
    ) {
      return 2
    }
    return 0
  }
  if (ns === 'ars_additions') {
    if (path === 'chests/nexus_tower') return 2
    if (path === 'chests/arcane_library' || path === 'chests/ruined_portal') return 1
    return 0
  }
  if (ns === 'caverns_and_chasms') {
    if (path === 'chests/vault') return 2
    if (path === 'chests/simple_dungeon' || path === 'chests/abandoned_mineshaft') return 1
    return 0
  }
  if (ns === 'nova_structures') {
    if (
      path.indexOf('chests/end_') === 0 ||
      path.indexOf('pots/end_') === 0 ||
      path.indexOf('spawners/end_') === 0
    ) {
      return 4
    }
    if (
      path.indexOf('chests/nether_') === 0 ||
      path.indexOf('chests/piglin_') === 0 ||
      path.indexOf('chests/hamlet/') === 0
    ) {
      return 3
    }
    if (
      path.indexOf('chests/lone_citadel/') === 0 ||
      path.indexOf('spawners/lone_citadel/') === 0 ||
      path.indexOf('chests/trident_trial_monument/') === 0 ||
      path.indexOf('spawners/trident_trial_monument/') === 0 ||
      path.indexOf('chests/creeping_crypt/') === 0 ||
      path.indexOf('chests/illager_hideout') === 0 ||
      path === 'chests/shrine/combat_treasure_4' ||
      path === 'chests/shrine/combat_treasure_5'
    ) {
      return 2
    }
    if (path.indexOf('chests/') === 0) return 1
    return 0
  }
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
    if (path.indexOf('chests/kisegi_sanctuary/') === 0) return 2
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

function synotaSanitizeWave14StructureLoot(context, loot) {
  try {
    if (!context || !loot) return
    var tid = synotaGetTableId(context)
    var sTier = synotaGetStructureLootTier(tid)
    if (sTier <= 0) return

    var isOverworld = false
    try {
      var lvl = context.getLevel ? context.getLevel() : null
      if (lvl && lvl.dimension) {
        isOverworld = String(lvl.dimension) === 'minecraft:overworld'
      }
    } catch (dimErr) {
      isOverworld = false
    }
    var isCataclysmVault = tid.indexOf('cataclysm:chests/') === 0

    var toRemove = {}
    var toAdd = []
    var sz = loot.size()
    var diamondCap = sTier <= 1 ? 0 : (sTier === 2 ? 3 : (sTier === 3 ? 5 : 8))
    var diamondsKept = 0
    var isBarrelOrNormal = tid.indexOf('_barrel') !== -1 || tid.indexOf('_normal') !== -1

    for (var i = 0; i < sz; i++) {
      var stack = loot.get(i)
      if (!stack || stack.isEmpty()) continue
      var id = String(stack.id)
      var isNetherite = id.indexOf('minecraft:netherite_') === 0 || id === 'minecraft:ancient_debris'

      // Never allow Overworld structures (WDA, etc.) to leak Netherite/Debris outside Cataclysm Guardian vaults
      if (isOverworld && !isCataclysmVault && isNetherite) {
        toRemove[id] = true
        if (sTier >= 2 && diamondsKept < diamondCap) {
          toAdd.push(Item.of('minecraft:diamond', 1))
          diamondsKept += 1
        } else {
          toAdd.push(Item.of('minecraft:gold_ingot', 2))
        }
        continue
      }

      // Per-chest cumulative raw diamond cap (closes Lootr x party-size 12-48 diamond floods in WDA/Artifacts/etc.)
      if (id === 'minecraft:diamond') {
        if (diamondCap <= 0) {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:iron_ingot', synotaRandInt(2, 3)))
          continue
        }
        var allowed = diamondCap - diamondsKept
        if (allowed <= 0) {
          stack.count = 0
          continue
        }
        if (stack.count > allowed) {
          stack.count = allowed
        }
        diamondsKept += stack.count
        continue
      }

      if (sTier === 1) {
        if (isNetherite) {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:iron_ingot', 1))
          toAdd.push(Item.of('lightmanscurrency:coin_copper', synotaRandInt(4, 10)))
        } else if (
          id === 'minecraft:elytra' ||
          id === 'minecraft:nether_star' ||
          id === 'minecraft:wither_skeleton_skull' ||
          id === 'minecraft:trident' ||
          id === 'minecraft:heavy_core' ||
          id === 'minecraft:mace'
        ) {
          toRemove[id] = true
          toAdd.push(Item.of('lightmanscurrency:coin_copper', synotaRandInt(4, 10)))
        } else if (id === 'minecraft:totem_of_undying' || id === 'minecraft:enchanted_golden_apple') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:golden_apple', 1))
          toAdd.push(Item.of('lightmanscurrency:coin_copper', synotaRandInt(4, 8)))
        } else if (id === 'minecraft:diamond_block') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:iron_ingot', synotaRandInt(2, 3)))
        } else if (id === 'minecraft:emerald_block') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:emerald', synotaRandInt(1, 2)))
        } else if (id === 'minecraft:gold_block' || id === 'minecraft:raw_gold_block') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:gold_ingot', synotaRandInt(2, 4)))
        } else if (id === 'minecraft:iron_block' || id === 'minecraft:raw_iron_block') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:iron_ingot', synotaRandInt(3, 5)))
        } else if (SYNOTA_DIAMOND_TO_IRON[id]) {
          toRemove[id] = true
          toAdd.push(Item.of(SYNOTA_DIAMOND_TO_IRON[id], 1))
        }
      } else if (sTier === 2) {
        if (isNetherite) {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:diamond', synotaRandInt(1, 2)))
        } else if (id === 'minecraft:elytra' || id === 'minecraft:nether_star' || id === 'minecraft:wither_skeleton_skull') {
          toRemove[id] = true
          toAdd.push(Item.of('lightmanscurrency:coin_iron', 1))
        } else if (id === 'minecraft:diamond_block') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:diamond', synotaRandInt(2, 3)))
        } else if (id === 'minecraft:emerald_block') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:emerald', synotaRandInt(3, 4)))
        } else if (id === 'minecraft:gold_block' || id === 'minecraft:raw_gold_block') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:gold_ingot', synotaRandInt(3, 5)))
        } else if (id === 'minecraft:iron_block' || id === 'minecraft:raw_iron_block') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:iron_ingot', synotaRandInt(4, 6)))
        } else if (id === 'minecraft:totem_of_undying' || id === 'minecraft:enchanted_golden_apple') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:golden_apple', 1))
          toAdd.push(Item.of('lightmanscurrency:coin_iron', 1))
        }
      } else if (sTier === 3) {
        if (id === 'minecraft:elytra' || id === 'minecraft:nether_star') {
          toRemove[id] = true
          toAdd.push(Item.of('lightmanscurrency:coin_iron', 2))
        } else if (isBarrelOrNormal && (id === 'minecraft:totem_of_undying' || id === 'minecraft:enchanted_golden_apple')) {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:golden_apple', 1))
        } else if (id === 'minecraft:netherite_block') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:netherite_scrap', 1))
        } else if (id === 'minecraft:diamond_block' || id === 'minecraft:emerald_block') {
          if (stack.count > 1) stack.count = 1
        } else if (
          id === 'minecraft:gold_block' ||
          id === 'minecraft:raw_gold_block' ||
          id === 'minecraft:iron_block' ||
          id === 'minecraft:raw_iron_block' ||
          id === 'minecraft:netherite_scrap'
        ) {
          if (stack.count > 2) stack.count = 2
        } else if (id === 'minecraft:netherite_ingot') {
          if (stack.count > 1) stack.count = 1
        }
      } else if (sTier >= 4) {
        if (id === 'minecraft:nether_star') {
          toRemove[id] = true
          toAdd.push(Item.of('lightmanscurrency:coin_gold', 1))
        } else if (id === 'minecraft:netherite_block') {
          toRemove[id] = true
          toAdd.push(Item.of('minecraft:netherite_ingot', 2))
        } else if (id === 'minecraft:diamond_block' || id === 'minecraft:emerald_block') {
          if (stack.count > 2) stack.count = 2
        } else if (id === 'minecraft:iron_block' || id === 'minecraft:gold_block' || id === 'minecraft:raw_gold_block') {
          if (stack.count > 2) stack.count = 2
        }
      }
    }

    for (var remId in toRemove) {
      if (toRemove[remId] === true) {
        loot.remove(remId)
      }
    }
    for (var j = 0; j < toAdd.length; j++) {
      loot.addItem(toAdd[j])
    }
  } catch (err) {
    console.warn('[Synota Loot Balance] Wave 14 sanitizer skipped: ' + err)
  }
}

// Tuned for post-World-Audit underground structure trim (~74/km² -> ~12-15/km²):
// slightly more consistent Copper rewards in Tier 0-1 so rarer cave delves feel rewarding!
var SYNOTA_CHEST_TIER_CFGS = {
  // Tier 0: Copper ONLY (~45% for 3-8 Copper), Reroll Token 0.15%
  t0: {
    primaryCoin: 'lightmanscurrency:coin_copper',
    primaryChance: 0.45,
    primaryMin: 3,
    primaryMax: 8,
    rareCoin: null,
    rareChance: 0,
    rareMin: 0,
    rareMax: 0,
    rerollChance: 0.0015,
  },
  // Tier 1: Copper ONLY (~55% for 6-16 Copper), Reroll Token 0.6%
  t1: {
    primaryCoin: 'lightmanscurrency:coin_copper',
    primaryChance: 0.55,
    primaryMin: 6,
    primaryMax: 16,
    rareCoin: null,
    rareChance: 0,
    rareMin: 0,
    rareMax: 0,
    rerollChance: 0.006,
  },
  // Tier 2: Copper (~55% for 12-26 Copper) + RARE Silver (~14% for 1-2 Silver), Reroll Token 1.0%
  t2: {
    primaryCoin: 'lightmanscurrency:coin_copper',
    primaryChance: 0.55,
    primaryMin: 12,
    primaryMax: 26,
    rareCoin: 'lightmanscurrency:coin_iron',
    rareChance: 0.14,
    rareMin: 1,
    rareMax: 2,
    rerollChance: 0.01,
  },
  // Tier 3: Silver (~55% for 6-14 Silver) + Copper (~50% for 25-50 Copper; ~6S EV), Reroll Token 2.0%
  t3: {
    primaryCoin: 'lightmanscurrency:coin_iron',
    primaryChance: 0.65,
    primaryMin: 8,
    primaryMax: 18,
    rareCoin: 'lightmanscurrency:coin_copper',
    rareChance: 0.50,
    rareMin: 25,
    rareMax: 50,
    rerollChance: 0.02,
  },
  // Tier 4: Silver (~70% for 15-35 Silver) + RARE Gold (~22% for 1-2 Gold; ~40S EV), Reroll Token 3.0%
  t4: {
    primaryCoin: 'lightmanscurrency:coin_iron',
    primaryChance: 0.70,
    primaryMin: 15,
    primaryMax: 35,
    rareCoin: 'lightmanscurrency:coin_gold',
    rareChance: 0.22,
    rareMin: 1,
    rareMax: 2,
    rerollChance: 0.03,
  },
  // Tier 5: Silver (~75% for 30-60 Silver) + Gold (~40% for 2-4 Gold; ~1.5G EV), Reroll Token 4.0%
  t5: {
    primaryCoin: 'lightmanscurrency:coin_iron',
    primaryChance: 0.75,
    primaryMin: 30,
    primaryMax: 60,
    rareCoin: 'lightmanscurrency:coin_gold',
    rareChance: 0.40,
    rareMin: 2,
    rareMax: 4,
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
  event.removeGlobalModifiers('lightmanscurrency:coins_in_chests')
  // Kills random Epic Fight skillbook drops across ALL vanilla & modded mobs/chests
  // (04_loot_and_bosses.js / 04b / 04c run at lower priority 600-580 and still award boss manuals!)
  event.removeGlobalModifiers('epicfight:skillbook_modifier')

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
    if (!Item.exists(coinId)) return
    event.addTableModifier(LootType.CHEST).removeLoot(coinId)
    event.addTableModifier(LootType.ENTITY).removeLoot(coinId)
    event.addTableModifier(LootType.VAULT).removeLoot(coinId)
  })

  // Strip Lightman's Desert Banker & Village Shop archaeology Platinum/Gold coin leaks
  event
    .addTableModifier(/^lightmanscurrency:(archaeology|chest)\/.*/)
    .removeLoot('lightmanscurrency:coin_emerald')
    .removeLoot('lightmanscurrency:coin_gold')
    .removeLoot('lightmanscurrency:coin_iron')
    .removeLoot('lightmanscurrency:coin_ancient')

  // =========================================================================
  // 3. SURGICAL P0 PROGRESSION-SKIP NERFS (KEEPING UNIQUE LOOT INTACT)
  // =========================================================================
  // Globally strip banned Enigmatic Legacy+ Forbidden Fruit from all containers & entities
  if (Item.exists('enigmaticlegacyplus:forbidden_fruit')) {
    event.addTableModifier(LootType.CHEST).removeLoot('enigmaticlegacyplus:forbidden_fruit')
    event.addTableModifier(LootType.ENTITY).removeLoot('enigmaticlegacyplus:forbidden_fruit')
    event.addTableModifier(LootType.VAULT).removeLoot('enigmaticlegacyplus:forbidden_fruit')
    event.addTableModifier(SYNOTA_NON_CHEST_ALL_CONTAINERS).removeLoot('enigmaticlegacyplus:forbidden_fruit')
  }

  // Keep Helium Flamingo flight End City-only (remove from Overworld chests, non-CHEST containers & Trial Vaults)
  event
    .addTableModifier(LootType.CHEST)
    .matchDimension(['minecraft:overworld'])
    .removeLoot('artifacts:helium_flamingo')

  event
    .addTableModifier(SYNOTA_NON_CHEST_ALL_CONTAINERS)
    .matchDimension(['minecraft:overworld'])
    .removeLoot('artifacts:helium_flamingo')

  event
    .addTableModifier(LootType.VAULT)
    .matchDimension(['minecraft:overworld'])
    .removeLoot('artifacts:helium_flamingo')

  // High-tier Alloys, Weapons, Relics & Boss Materials: strip/downgrade in Tier 0-1 Overworld chests only
  // (Players braving Tier 2-3 Overworld hotspots, Trial Vaults, or the Nether/Starlight/End still find them!)
  var earlyBiomeTags = ['#synota:biome_tier_0', '#synota:biome_tier_1']
  var earlyBlockedHighTierLoot = [
    // Vanilla 1.21 Trial Chamber apex items (keep strictly inside Ominous Vaults / Boss Rooms!)
    'minecraft:heavy_core',
    'minecraft:mace',
    // Simply Swords: keep all 40 lootable Uniques & Runic relics out of Day-1 Tier 0-1 chests
    'simplyswords:runic_tablet',
    'simplyswords:empowered_remnant',
    'simplyswords:contained_remnant',
    'simplyswords:watcher_claymore',
    'simplyswords:brimstone_claymore',
    'simplyswords:storms_edge',
    'simplyswords:stormscale',
    'simplyswords:stormbringer',
    'simplyswords:bramblethorn',
    'simplyswords:watching_warglaive',
    'simplyswords:toxic_longsword',
    'simplyswords:emberblade',
    'simplyswords:frostfall',
    'simplyswords:soulpyre',
    'simplyswords:molten_edge',
    'simplyswords:livyatan',
    'simplyswords:icewhisper',
    'simplyswords:arcanethyst',
    'simplyswords:thunderbrand',
    'simplyswords:hearthflame',
    'simplyswords:twisted_blade',
    'simplyswords:soulrender',
    'simplyswords:soulkeeper',
    'simplyswords:soulstealer',
    'simplyswords:mjolnir',
    'simplyswords:slumbering_lichblade',
    'simplyswords:shadowsting',
    'simplyswords:dormant_relic',
    'simplyswords:decaying_relic',
    'simplyswords:righteous_relic',
    'simplyswords:tainted_relic',
    'simplyswords:whisperwind',
    'simplyswords:emberlash',
    'simplyswords:waxweaver',
    'simplyswords:hiveheart',
    'simplyswords:stars_edge',
    'simplyswords:wickpiercer',
    'simplyswords:tempest',
    'simplyswords:flamewind',
    'simplyswords:ribboncleaver',
    'simplyswords:riftmane',
    'simplyswords:dawnquiver',
    'simplyswords:caelestis',
    'simplyswords:wraithfang',
    'simplyswords:bloodwake',
    'simplyswords:chompolotl',
    // Scorched Guns: keep Tier 3-4 blueprints, exo-cores & endgame firearms out of Tier 0-1 chests
    'scguns:diamond_steel_blueprint',
    'scguns:scorched_blueprint',
    'scguns:deep_dark_blueprint',
    'scguns:end_blueprint',
    'scguns:exo_suit_blueprint',
    'scguns:piglin_blueprint',
    'scguns:ocean_blueprint',
    'scguns:advanced_exo_suit_core',
    'scguns:super_shotgun',
    'scguns:greaser_smg',
    'scguns:gauss_rifle',
    'scguns:raygun',
    'scguns:plasgun',
    'scguns:cr4k_mining_laser',
    'scguns:flayed_god',
    'scguns:dark_matter',
    'scguns:dozier_rl',
    'scguns:sculk_resonator',
    'scguns:rocket_rifle',
    'scguns:pulsar',
    'scguns:grandle_og',
    'scguns:boomstick',
    'scguns:m3_carabine',
    'scguns:llr_director',
    // Reliquary: keep progression-skipping flight/dupe/immortality charms out of Tier 0-1 chests
    'reliquary:alkahestry_tome',
    'reliquary:angelic_feather',
    'reliquary:phoenix_down',
    'reliquary:rending_gale',
    'reliquary:ender_staff',
    'reliquary:angelheart_vial',
    'reliquary:fortune_coin',
    'reliquary:emperor_chalice',
    'reliquary:infernal_chalice',
    'reliquary:destruction_catalyst',
    'reliquary:midas_touchstone',
    'reliquary:witherless_rose',
    'reliquary:void_tear',
    'reliquary:interdiction_torch',
    'reliquary:hero_medallion',
    // Ender IO Tier 3
    'enderio:dark_steel_sword',
    'enderio:dark_steel_ingot',
    'enderio:vibrant_alloy_ingot',
    'enderio:pulsating_alloy_ingot',
    'enderio:vibrant_gear',
    'enderio:energized_gear',
    // Oritech / Just Dire Things / Modern Industrialization Tier 3-5 alloys & circuits
    'oritech:adamant_ingot',
    'oritech:duratium_ingot',
    'oritech:energite_ingot',
    'oritech:prometheum_ingot',
    'justdirethings:celestigem',
    'justdirethings:eclipsealloy_ingot',
    'modern_industrialization:titanium_ingot',
    'modern_industrialization:iridium_ingot',
    'modern_industrialization:quantum_circuit',
    // Enigmatic Legacy+ & Eternal Starlight Tier 3-4 metals
    'enigmaticlegacyplus:etherium_ingot',
    'eternal_starlight:golem_steel_ingot',
    'eternal_starlight:aethersent_ingot',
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
    // Iron's Spellbooks & Cataclysm: Spellbooks Tier 3-4 inks, spellbooks & endgame weapons
    'irons_spellbooks:epic_ink',
    'irons_spellbooks:legendary_ink',
    'irons_spellbooks:dragonskin_spell_book',
    'irons_spellbooks:netherite_spell_book',
    'irons_spellbooks:blaze_spell_book',
    'irons_spellbooks:legendary_spell_book',
    'irons_spellbooks:ice_spell_book',
    'irons_spellbooks:cursed_doll_spell_book',
    'irons_spellbooks:hellrazor',
    'irons_spellbooks:misery',
    'irons_spellbooks:magehunter',
    'irons_spellbooks:spellbreaker',
    'irons_spellbooks:twilight_gale',
    'cataclysm_spellbooks:monstrous_flamberge',
    'cataclysm_spellbooks:hellfire_forge',
    'cataclysm_spellbooks:spirit_sunderer',
    'cataclysm_spellbooks:disc_driver',
    // Enigmatic Legacy+ Spellstones (keep out of Day-1 Overworld T0-1 chests)
    'enigmaticlegacyplus:blazing_core',
    'enigmaticlegacyplus:lost_engine',
    'enigmaticlegacyplus:angel_blessing',
    'enigmaticlegacyplus:ocean_stone',
    'enigmaticlegacyplus:revival_leaf',
    'enigmaticlegacyplus:forgotten_ice',
    'enigmaticlegacyplus:golem_heart',
    'enigmaticlegacyplus:eye_of_nebula',
    // Relics 0.12.13 high-tier combat/mobility curios
    'relics:ring_of_the_seven_deadly_sins',
    'relics:clot_of_time',
    'relics:chorus_staff',
    'relics:glitchy_mantle',
    'relics:ghostly_mantle',
    'relics:sphere_of_self_sacrifice',
    'relics:shield_of_retaliation',
    'relics:reflective_necklace',
    // OP Artifacts (keep out of Day-1 Overworld T0-1 chests)
    'artifacts:everlasting_beef',
    'artifacts:eternal_steak',
    'artifacts:warp_drive',
    'artifacts:vampiric_glove',
    'artifacts:chorus_totem',
    'artifacts:antidote_vessel',
    'artifacts:withered_bracelet',
    // Tier 3 Reliquary boss/Nether drops
    'reliquary:molten_core',
    'reliquary:nebulous_heart',
    'reliquary:withered_rib',
    // Born in Chaos Tier 3 dark metal materials (prevent T0-T2 chest leaks)
    'born_in_chaos_v1:pileof_dark_metal',
    'born_in_chaos_v1:dark_metal_ingot',
    'born_in_chaos_v1:dark_metal_block',
    // Cataclysm & Bosses' Rise Tier 3-5 materials & boss gear
    'cataclysm:ignitium_ingot',
    'cataclysm:cursium_ingot',
    'cataclysm:witherite_ingot',
    'cataclysm:void_core',
    'cataclysm:essence_of_the_storm',
    'block_factorys_bosses:knight_sword',
    'block_factorys_bosses:knight_helmet',
    'block_factorys_bosses:knight_chestplate',
    'block_factorys_bosses:knight_leggings',
    'block_factorys_bosses:knight_boots',
    'block_factorys_bosses:kraken_trident',
    'block_factorys_bosses:dragon_shank',
  ]
  var earlyBlockedMap = {}
  for (var ebIdx = 0; ebIdx < earlyBlockedHighTierLoot.length; ebIdx++) {
    earlyBlockedMap[earlyBlockedHighTierLoot[ebIdx]] = true
  }

  function synotaFilterEarlyOverworldChest(context, loot) {
    var tid = synotaGetTableId(context)
    // Preserve properly sanitized Tier 3-4 megastructure & Cataclysm Guardian vaults!
    if (synotaGetStructureLootTier(tid) >= 3) return
    var rem = {}
    var add = []
    var sz = loot.size()
    for (var i = 0; i < sz; i++) {
      var stack = loot.get(i)
      if (!stack || stack.isEmpty()) continue
      var id = String(stack.id)
      if (id === 'minecraft:ancient_debris' || id === 'minecraft:netherite_scrap') {
        rem[id] = true
        add.push(Item.of('minecraft:gold_ingot', 1))
      } else if (id === 'minecraft:netherite_ingot') {
        rem[id] = true
        add.push(Item.of('minecraft:diamond', 1))
      } else if (earlyBlockedMap[id] === true) {
        rem[id] = true
      } else if (id === 'irons_spellbooks:scroll') {
        // Strip Epic/Legendary (high-level) spell scrolls in T0-T1 Overworld chests
        try {
          var rarityName = stack.rarity ? String(stack.rarity).toUpperCase() : ''
          if (rarityName.indexOf('EPIC') !== -1 || rarityName.indexOf('LEGENDARY') !== -1) {
            rem[id] = true
            add.push(Item.of('irons_spellbooks:arcane_essence', 2))
          }
        } catch (rErr) {
          // Ignore rarity inspection failure
        }
      }
    }
    for (var k in rem) {
      if (rem[k] === true) loot.remove(k)
    }
    for (var a = 0; a < add.length; a++) {
      loot.addItem(add[a])
    }
  }

  earlyBiomeTags.forEach(function (bTag) {
    event
      .addTableModifier(LootType.CHEST)
      .matchDimension(['minecraft:overworld'])
      .matchBiome(bTag)
      .customAction(synotaFilterEarlyOverworldChest)

    event
      .addTableModifier(SYNOTA_NON_CHEST_ALL_CONTAINERS)
      .matchDimension(['minecraft:overworld'])
      .matchBiome(bTag)
      .customAction(synotaFilterEarlyOverworldChest)
  })

  // Full-pack Structure Tier Anti-Skip & Mineral-Block Flood Sanitizer:
  // Runs on EVERY mapped CHEST table + non-CHEST container tables + Trial Chamber / Nova Structures pots & spawners
  // whenever synotaGetStructureLootTier(tableId) > 0, closing all early T3-4 leaks across all mods!
  event
    .addTableModifier(LootType.CHEST)
    .customAction(function (context, loot) {
      synotaSanitizeWave14StructureLoot(context, loot)
    })

  event
    .addTableModifier(SYNOTA_NON_CHEST_ALL_CONTAINERS)
    .customAction(function (context, loot) {
      synotaSanitizeWave14StructureLoot(context, loot)
    })

  event
    .addTableModifier(/^(minecraft:pots\/trial_chambers\/.*|nova_structures:(pots|spawners)\/.*)/)
    .customAction(function (context, loot) {
      synotaSanitizeWave14StructureLoot(context, loot)
    })

  // Clamp excessive early enchantments / Diamond Hoe leaks in Terralith villages & Supplementaries epic urns
  event
    .addTableModifier(/^terralith:village\/.*\/junk$/)
    .replaceLoot('minecraft:diamond_hoe', synotaEntry('minecraft:iron_hoe', 1))

  event
    .addTableModifier('supplementaries:loot/urn_loot/rare')
    .replaceLoot('minecraft:diamond', synotaEntry('minecraft:gold_ingot', 2))

  event
    .addTableModifier('supplementaries:loot/urn_loot/epic')
    .replaceLoot('minecraft:enchanted_book', synotaEntry('minecraft:book', 2))
    .replaceLoot('minecraft:diamond', synotaEntry('minecraft:gold_ingot', 2))
    .replaceLoot('minecraft:diamond_helmet', synotaEntry('minecraft:iron_helmet', 1))
    .replaceLoot('minecraft:diamond_boots', synotaEntry('minecraft:iron_boots', 1))

  // Seed modest themed utility rewards into previously barren/junk-only structure chests so Lootr chests always feel worthwhile
  var barrenLibraryChests = [
    'betterdeserttemples:chests/library',
    'betterstrongholds:chests/grand_library',
    'betterstrongholds:chests/library_md',
    'nova_structures:chests/illager_hideout_library',
    'incendium:castle/barrel/library_low',
  ]
  barrenLibraryChests.forEach(function (tbl) {
    event
      .addTableModifier(tbl)
      .addLoot(
        synotaEntry('minecraft:experience_bottle', 2),
        synotaEntry('irons_spellbooks:arcane_essence', 2)
      )
  })

  var barrenUtilityChests = [
    'betterdeserttemples:chests/wardrobe',
    'nova_structures:chests/illager_hideout_trash',
    'nova_structures:chests/tavern_quest',
    'structory:mood/farmer',
    'structory:mood/grassy',
    'structory:mood/miner',
    'artifacts:chests/campsite_barrel/cobblestone',
    'artifacts:chests/campsite_barrel/crops',
  ]
  barrenUtilityChests.forEach(function (tbl) {
    event
      .addTableModifier(tbl)
      .addLoot(
        synotaEntry('minecraft:experience_bottle', 1),
        synotaEntry('lightmanscurrency:coin_copper', 6)
      )
  })

  // Terralith Day-1 Fortified/Desert Villages: prevent Day-1 Emerald Blocks, Diamond Ore & Notch Apples
  event
    .addTableModifier(/^terralith:village\/.*/)
    .replaceLoot('minecraft:emerald_block', synotaEntry('minecraft:gold_ingot', 1))
    .replaceLoot('minecraft:deepslate_diamond_ore', synotaEntry('minecraft:raw_iron', 1))
    .replaceLoot('minecraft:enchanted_golden_apple', synotaEntry('minecraft:golden_apple', 1))

  event
    .addTableModifier('terralith:spire/treasure')
    .removeLoot('minecraft:trident')

  // Hexerei Dark Coven & Nature Coven Coffers (newly spawning in 1.21.1 after hardcoded swamp fix):
  // downgrade Day-1 Gold Blocks to Gold Ingots in Tier 0-1 swamps & buff dark_coven_basic alchemy loot
  var hexereiCofferTables = [
    'hexerei:chests/dark_coven_coffer',
    'hexerei:chests/nature_coven_coffer',
  ]
  hexereiCofferTables.forEach(function (cofferId) {
    event
      .addTableModifier(cofferId)
      .replaceLoot('minecraft:gold_block', synotaEntry('minecraft:gold_ingot', 3))
  })

  event
    .addTableModifier('hexerei:chests/dark_coven_basic')
    .addLoot(
      synotaEntry('lightmanscurrency:coin_copper', 12),
      synotaEntry('irons_spellbooks:arcane_essence', 4)
    )

  // =========================================================================
  // 3B. VANILLA 1.21 & NOT ENOUGH TRIALS (NET v6.4) VAULTS & BOSS GUARDS
  //     NET split vaults all declare type=minecraft:vault (zero CHEST overlap):
  //       - vault/{armor,weapons,valuables}: Tier 2 Trial rewards
  //       - vault/ominous & vanilla reward_ominous*: Ominous 2-5 S + 4% Reroll
  //       - vault/luck_potion*: Secret 1-3 S + 2% Reroll
  //       - vault/tutorial/* & vault/error: capped to 4-8 Copper (no farm!)
  //     NET Boss Spawners (100% Heavy Core / Trident): capped to protect economy!
  // =========================================================================
  event
    .addTableModifier(LootType.VAULT)
    .replaceLoot('minecraft:diamond_block', synotaEntry('minecraft:diamond', 2))
    .replaceLoot('minecraft:emerald_block', synotaEntry('minecraft:emerald', 3))
    .customAction(function (context, loot) {
      var tid = synotaGetTableId(context)
      if (tid.indexOf('/tutorial/') !== -1 || tid.indexOf('/error') !== -1) {
        loot.addItem(Item.of('lightmanscurrency:coin_copper', synotaRandInt(4, 8)))
        return
      }
      if (tid.indexOf('ominous') !== -1) {
        loot.addItem(Item.of('lightmanscurrency:coin_iron', synotaRandInt(2, 5)))
        if (Math.random() < 0.04) {
          loot.addItem(Item.of('synota:perk_reroll_token', 1))
        }
        return
      }
      if (tid.indexOf('luck_potion') !== -1) {
        loot.addItem(Item.of('lightmanscurrency:coin_iron', synotaRandInt(1, 3)))
        if (Math.random() < 0.02) {
          loot.addItem(Item.of('synota:perk_reroll_token', 1))
        }
        return
      }
      loot.addItem(Item.of('lightmanscurrency:coin_copper', synotaRandInt(12, 28)))
      if (Math.random() < 0.18) {
        loot.addItem(Item.of('lightmanscurrency:coin_iron', synotaRandInt(1, 2)))
      }
      if (Math.random() < 0.01) {
        loot.addItem(Item.of('synota:perk_reroll_token', 1))
      }
    })

  event
    .addTableModifier(/^minecraft:chests\/trial_chambers\/.*/)
    .replaceLoot('minecraft:diamond_block', synotaEntry('minecraft:diamond', 2))
    .replaceLoot('minecraft:emerald_block', synotaEntry('minecraft:emerald', 3))

  // NET End Chest: replace Enchanted Golden Apple with Golden Apple + 1 Silver
  event
    .addTableModifier('minecraft:chests/trial_chambers/end_chest')
    .replaceLoot('minecraft:enchanted_golden_apple', synotaEntry('minecraft:golden_apple', 1))
    .addLoot(synotaEntry('lightmanscurrency:coin_iron', 1))

  // NET Ominous Boss Spawner Balance Guard:
  // NET drops a 100% guaranteed Heavy Core -> cap to 25% so Heavy Core (2 G bin / 8 G market)
  // stays an exciting chase drop; 75% fallback still rewards a generous Ominous Trial Trophy payout!
  event
    .addTableModifier('minecraft:spawners/ominous/trial_chamber/boss')
    .customAction(function (context, loot) {
      if (Math.random() >= 0.25) {
        loot.remove('minecraft:heavy_core')
        loot.addItem(Item.of('lightmanscurrency:coin_iron', synotaRandInt(2, 4)))
        loot.addItem(Item.of('minecraft:breeze_rod', synotaRandInt(2, 3)))
        loot.addItem(Item.of('minecraft:ominous_trial_key', 1))
        if (Math.random() < 0.10) {
          loot.addItem(Item.of('synota:perk_reroll_token', 1))
        }
      } else {
        loot.addItem(Item.of('lightmanscurrency:coin_iron', 2))
      }
    })

  // NET Normal Boss Spawner Balance Guard:
  // NET drops a 100% guaranteed Trident -> cap to 35% so Ocean Monuments / Elder Guardians keep value!
  event
    .addTableModifier('minecraft:spawners/trial_chamber/boss')
    .customAction(function (context, loot) {
      if (Math.random() >= 0.35) {
        loot.remove('minecraft:trident')
        loot.addItem(Item.of('lightmanscurrency:coin_iron', synotaRandInt(1, 2)))
        loot.addItem(Item.of('minecraft:breeze_rod', 2))
        loot.addItem(Item.of('minecraft:trial_key', 1))
      } else {
        loot.addItem(Item.of('lightmanscurrency:coin_copper', synotaRandInt(18, 30)))
      }
    })

  // =========================================================================
  // 4. ADDITIVE BIOME-TIER + STRUCTURE-TIER CHEST CACHES & REROLL TOKENS (T0-T5)
  //    Evaluates native chest loot FIRST: empty, spawn_bonus_chest, spawners/*,
  //    and junk-only filler chests receive ZERO bonus coins / Reroll Tokens!
  //    Uses effectiveTier = Math.max(biomeTier, structureTier).
  // =========================================================================
  // Tier 0 (Homestead): Copper ONLY (~45% for 3-8 Copper) + 0.15% Reroll Token
  event
    .addTableModifier(LootType.CHEST)
    .matchBiome('#synota:biome_tier_0')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, 0)
    })

  event
    .addTableModifier(SYNOTA_NON_CHEST_STANDALONE_CONTAINERS)
    .matchBiome('#synota:biome_tier_0')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, 0)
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
      .addTableModifier(tableId)
      .pool(function (pool) {
        pool.rolls(synotaRolls(1, 2))
        pool.addEntry(synotaEntry('lightmanscurrency:coin_copper', 8, 3))
        pool.addEntry(synotaEntry('lightmanscurrency:coin_copper', 14, 2))
      })
  })

  // Post-World-Audit Underground Delve Bonus:
  // Now that underground dungeon/forge/mineshaft clutter was trimmed ~80% (74/km² -> ~12-15/km²),
  // real underground discoveries grant a modest extra Copper & Frontier mineral/gem roll!
  var undergroundDelveTables = [
    'minecraft:chests/simple_dungeon',
    'minecraft:chests/abandoned_mineshaft',
    'caverns_and_chasms:chests/simple_dungeon',
    'caverns_and_chasms:chests/abandoned_mineshaft',
    'caverns_and_chasms:chests/vault',
  ]
  undergroundDelveTables.forEach(function (tableId) {
    event
      .addTableModifier(tableId)
      .randomChance(0.50)
      .pool(function (pool) {
        pool.rolls(synotaRolls(1, 1))
        pool.addEntry(synotaEntry('lightmanscurrency:coin_copper', 10, 4))
        pool.addEntry(synotaEntry('minecraft:raw_iron', 3, 3))
        pool.addEntry(synotaEntry('caverns_and_chasms:spinel', 2, 2))
        pool.addEntry(synotaEntry('scguns:anthralite_ingot', 2, 2))
        pool.addEntry(synotaEntry('irons_jewelry:garnet', 1, 1))
      })
  })

  event
    .addTableModifier(/^(terralith:underground\/.*|nova_structures:chests\/dungeon_.*)/)
    .randomChance(0.45)
    .pool(function (pool) {
      pool.rolls(synotaRolls(1, 1))
      pool.addEntry(synotaEntry('lightmanscurrency:coin_copper', 10, 4))
      pool.addEntry(synotaEntry('minecraft:raw_iron', 3, 3))
      pool.addEntry(synotaEntry('scguns:anthralite_ingot', 2, 2))
      pool.addEntry(synotaEntry('irons_jewelry:topaz', 1, 1))
    })

  // Tier 1 (Frontier Wilds): Copper ONLY (~55% for 6-16 Copper) + 0.6% Reroll Token + Frontier supplies
  event
    .addTableModifier(LootType.CHEST)
    .matchBiome('#synota:biome_tier_1')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, 1)
    })

  event
    .addTableModifier(SYNOTA_NON_CHEST_STANDALONE_CONTAINERS)
    .matchBiome('#synota:biome_tier_1')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, 1)
    })

  event
    .addTableModifier(LootType.CHEST)
    .matchBiome('#synota:biome_tier_1')
    .randomChance(0.50)
    .pool(function (pool) {
      pool.rolls(synotaRolls(1, 1))
      pool.addEntry(synotaEntry('minecraft:raw_iron', 3, 4))
      pool.addEntry(synotaEntry('mekanism:raw_tin', 3, 3))
      pool.addEntry(synotaEntry('occultism:raw_silver', 2, 3))
      pool.addEntry(synotaEntry('mekanism:raw_lead', 2, 3))
      pool.addEntry(synotaEntry('minecraft:raw_gold', 2, 2))
      pool.addEntry(synotaEntry('caverns_and_chasms:spinel', 2, 2))
      pool.addEntry(synotaEntry('silentgear:bort', 2, 2))
      pool.addEntry(synotaEntry('scguns:anthralite_ingot', 2, 2))
      pool.addEntry(synotaEntry('irons_jewelry:garnet', 1, 1))
      pool.addEntry(synotaEntry('irons_spellbooks:arcane_essence', 3, 2))
    })

  // Tier 2 (Harsh Overworld Peaks/Caves + The Aether):
  // Copper (~55% for 12-26) + RARE Silver (~14% for 1-2) + 1.0% Reroll Token + Tier 2 ores & alloys
  event
    .addTableModifier(LootType.CHEST)
    .matchBiome('#synota:biome_tier_2')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, 2)
    })

  event
    .addTableModifier(SYNOTA_NON_CHEST_STANDALONE_CONTAINERS)
    .matchBiome('#synota:biome_tier_2')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, 2)
    })

  event
    .addTableModifier(LootType.CHEST)
    .matchBiome('#synota:biome_tier_2')
    .randomChance(0.50)
    .pool(function (pool) {
      pool.rolls(synotaRolls(1, 1))
      pool.addEntry(synotaEntry('minecraft:diamond', 2, 3))
      pool.addEntry(synotaEntry('oritech:raw_nickel', 3, 3))
      pool.addEntry(synotaEntry('justdirethings:ferricore_ingot', 2, 3))
      pool.addEntry(synotaEntry('modern_industrialization:aluminum_ingot', 2, 2))
      pool.addEntry(synotaEntry('powah:steel_energized', 2, 2))
      pool.addEntry(synotaEntry('scguns:treated_brass_ingot', 2, 2))
      pool.addEntry(synotaEntry('aether:zanite_gemstone', 2, 2))
      pool.addEntry(synotaEntry('naturesaura:infused_iron', 2, 2))
      pool.addEntry(synotaEntry('aethersdelight:arkenium_ingot', 2, 2))
      pool.addEntry(synotaEntry('irons_jewelry:sapphire', 1, 2))
      pool.addEntry(synotaEntry('irons_spellbooks:uncommon_ink', 1, 2))
    })

  // Tier 3 Dimension Chests (The Nether / Eternal Starlight):
  var tier3Dims = ['minecraft:the_nether', 'eternal_starlight:starlight']
  event
    .addTableModifier(LootType.CHEST)
    .matchDimension(tier3Dims)
    .matchBiome('#synota:biome_tier_3')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, 3)
    })

  event
    .addTableModifier(SYNOTA_NON_CHEST_STANDALONE_CONTAINERS)
    .matchDimension(tier3Dims)
    .matchBiome('#synota:biome_tier_3')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, 3)
    })

  event
    .addTableModifier(LootType.CHEST)
    .matchDimension(tier3Dims)
    .matchBiome('#synota:biome_tier_3')
    .randomChance(0.55)
    .pool(function (pool) {
      pool.rolls(synotaRolls(1, 1))
      pool.addEntry(synotaEntry('minecraft:netherite_scrap', 1, 2))
      pool.addEntry(synotaEntry('oritech:adamant_ingot', 2, 3))
      pool.addEntry(synotaEntry('justdirethings:celestigem', 1, 2))
      pool.addEntry(synotaEntry('powah:crystal_blazing', 2, 2))
      pool.addEntry(synotaEntry('scguns:diamond_steel_ingot', 2, 2))
      pool.addEntry(synotaEntry('forbidden_arcanus:arcane_crystal', 2, 3))
      pool.addEntry(synotaEntry('malum:raw_soulstone', 3, 3))
      pool.addEntry(synotaEntry('evilcraft:dark_power_gem', 2, 2))
      pool.addEntry(synotaEntry('eternal_starlight:deepsilver_ingot', 2, 3))
      pool.addEntry(synotaEntry('enderio:dark_steel_ingot', 2, 2))
      pool.addEntry(synotaEntry('irons_jewelry:onyx', 1, 2))
      pool.addEntry(synotaEntry('irons_spellbooks:rare_ink', 1, 2))
    })

  // Overworld Tier 3 Hotspots (Deep Dark / Volcanic / Caldera / Scorched Caves):
  // Capped to Tier 2 coin/reroll curve & Tier 2+ loot so Day-1 Overworld explorers cannot skip progression!
  event
    .addTableModifier(LootType.CHEST)
    .matchDimension(['minecraft:overworld'])
    .matchBiome('#synota:biome_tier_3')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, 2)
    })

  event
    .addTableModifier(SYNOTA_NON_CHEST_STANDALONE_CONTAINERS)
    .matchDimension(['minecraft:overworld'])
    .matchBiome('#synota:biome_tier_3')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, 2)
    })

  event
    .addTableModifier(LootType.CHEST)
    .matchDimension(['minecraft:overworld'])
    .matchBiome('#synota:biome_tier_3')
    .randomChance(0.45)
    .pool(function (pool) {
      pool.rolls(synotaRolls(1, 1))
      pool.addEntry(synotaEntry('minecraft:diamond', 2, 3))
      pool.addEntry(synotaEntry('minecraft:raw_gold', 4, 3))
      pool.addEntry(synotaEntry('oritech:raw_nickel', 3, 3))
      pool.addEntry(synotaEntry('justdirethings:ferricore_ingot', 2, 2))
      pool.addEntry(synotaEntry('evilcraft:dark_gem', 2, 2))
      pool.addEntry(synotaEntry('irons_jewelry:ruby', 1, 2))
      pool.addEntry(synotaEntry('irons_spellbooks:uncommon_ink', 2, 2))
    })

  // Tier 4 & Tier 5 (The End / Nullscape / End Cities / Cataclysm Vaults):
  //   Tier 4: Silver (~45% for 2-6) + RARE Gold (~12% for 1) + 3.0% Reroll Token
  //   Tier 5 (End Cities, Nullscape outer biomes, Cataclysm/Enigmatic End vaults):
  //           Silver (~55% for 4-10) + RARE Gold (~22% for 1-2) + 4.0% Reroll Token
  event
    .addTableModifier(LootType.CHEST)
    .matchBiome('#synota:biome_tier_4')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, synotaIsTier5Chest(context) ? 5 : 4)
    })

  event
    .addTableModifier(SYNOTA_NON_CHEST_STANDALONE_CONTAINERS)
    .matchBiome('#synota:biome_tier_4')
    .customAction(function (context, loot) {
      synotaApplyTierChestRewards(context, loot, synotaIsTier5Chest(context) ? 5 : 4)
    })

  event
    .addTableModifier(LootType.CHEST)
    .matchBiome('#synota:biome_tier_4')
    .randomChance(0.60)
    .pool(function (pool) {
      pool.rolls(synotaRolls(1, 1))
      pool.addEntry(synotaEntry('mekanism:raw_osmium', 3, 3))
      pool.addEntry(synotaEntry('mekanism:raw_uranium', 2, 3))
      pool.addEntry(synotaEntry('mekanism:fluorite_gem', 4, 3))
      pool.addEntry(synotaEntry('powah:uraninite', 3, 2))
      pool.addEntry(synotaEntry('powah:crystal_spirited', 1, 2))
      pool.addEntry(synotaEntry('oritech:prometheum_ingot', 1, 2))
      pool.addEntry(synotaEntry('modern_industrialization:titanium_ingot', 2, 2))
      pool.addEntry(synotaEntry('eternal_starlight:aethersent_ingot', 1, 2))
      pool.addEntry(synotaEntry('irons_spellbooks:epic_ink', 1, 2))
    })

  // =========================================================================
  // 5. BARREN MODDED DUNGEON & NEW 1.21.1 LANDMARK CHEST BUFFS
  // =========================================================================
  // Cataclysm Acropolis (Scylla — Tier 4 Warm/Lukewarm Ocean Guardian Vault)
  event
    .addTableModifier('cataclysm:chests/acropolis_treasure')
    .addLoot(
      synotaEntry('lightmanscurrency:coin_iron', 12),
      synotaEntry('irons_spellbooks:epic_ink', 1)
    )

  // The Aether (Tier 2 Hub): Bronze & Silver Dungeons get Aether's Delight & T2 synergy fuel; Gold gets Gold Coins
  event
    .addTableModifier('aether:chests/dungeon/bronze/bronze_dungeon_loot')
    .randomChance(0.65)
    .pool(function (pool) {
      pool.rolls(synotaRolls(1, 2))
      pool.addEntry(synotaEntry('aethersdelight:ginger_ale', 2, 3))
      pool.addEntry(synotaEntry('aethersdelight:arkenium_ingot', 2, 3))
      pool.addEntry(synotaEntry('oritech:biosteel_ingot', 2, 2))
      pool.addEntry(synotaEntry('naturesaura:infused_iron', 2, 2))
    })

  event
    .addTableModifier('aether:chests/dungeon/silver/silver_dungeon_loot')
    .randomChance(0.75)
    .pool(function (pool) {
      pool.rolls(synotaRolls(1, 2))
      pool.addEntry(synotaEntry('aethersdelight:flying_beef_stew', 2, 3))
      pool.addEntry(synotaEntry('aether_treasure_reforging:valkyrum_ingot', 1, 2))
      pool.addEntry(synotaEntry('naturesaura:sky_ingot', 2, 3))
      pool.addEntry(synotaEntry('irons_spellbooks:rare_ink', 1, 2))
    })

  event
    .addTableModifier('aether:chests/dungeon/gold/gold_dungeon_reward')
    .addLoot(synotaEntry('lightmanscurrency:coin_iron', 50))

  // Mowzie's Mobs Monastery & Umvuthana Grove (currently 90%+ stone/grass/paper)
  event
    .addTableModifier('mowziesmobs:chests/monastery_chest')
    .addLoot(
      synotaEntry('lightmanscurrency:coin_iron', 3),
      synotaEntry('farmersdelight:roast_chicken', 1),
      synotaEntry('irons_spellbooks:arcane_essence', 6)
    )

  event
    .addTableModifier('mowziesmobs:chests/umvuthana_grove_chest')
    .addLoot(
      synotaEntry('lightmanscurrency:coin_iron', 2),
      synotaEntry('minecraft:gold_ingot', 3),
      synotaEntry('irons_spellbooks:arcane_essence', 4)
    )

  // YUNG's Better Ocean Monument (currently only Nautilus Shells + Prismarine)
  event
    .addTableModifier('betteroceanmonuments:chests/upper_side_chamber')
    .addLoot(
      synotaEntry('lightmanscurrency:coin_iron', 5),
      synotaEntry('minecraft:gold_ingot', 4)
    )
    .pool(function (pool) {
      pool.rolls(synotaRolls(1, 1))
      pool.addEntry(synotaEntry('minecraft:trident', 1, 1))
      pool.addEntry(synotaEntry('irons_spellbooks:rare_ink', 1, 2))
      pool.addEntry(synotaEntry('minecraft:heart_of_the_sea', 1, 1))
    })

  // YUNG's Better Witch Hut (modest early alchemical/coin boost)
  event
    .addTableModifier('betterwitchhuts:chests/hut_0')
    .addLoot(
      synotaEntry('lightmanscurrency:coin_copper', 50),
      synotaEntry('irons_spellbooks:arcane_essence', 5)
    )

  // BOMD Lich Tower & Nether Gauntlet
  event
    .addTableModifier('bosses_of_mass_destruction:chests/lich_tower')
    .addLoot(
      synotaEntry('lightmanscurrency:coin_iron', 12),
      synotaEntry('irons_spellbooks:arcane_essence', 10),
      synotaEntry('irons_spellbooks:rare_ink', 1)
    )

  event
    .addTableModifier('bosses_of_mass_destruction:chests/gauntlet')
    .addLoot(
      synotaEntry('lightmanscurrency:coin_iron', 40),
      synotaEntry('minecraft:netherite_scrap', 2),
      synotaEntry('minecraft:blaze_rod', 3),
      synotaEntry('irons_spellbooks:epic_ink', 1)
    )

  // =========================================================================
  // 6. BASELINE MOB COINS + MISSING VANILLA/MODDED BOSS PAYOUTS
  //    (Zero overlap with 04_loot_and_bosses.js, 04b_bosses_tier2_3.js, 04c!)
  // =========================================================================
  // Standard hostile mobs: light Copper Coin pocket change on player kill (Tier 0 baseline)
  var standardMobs = [
    'minecraft:zombie',
    'minecraft:husk',
    'minecraft:drowned',
    'minecraft:skeleton',
    'minecraft:stray',
    'minecraft:bogged',
    'minecraft:creeper',
    'minecraft:spider',
    'minecraft:cave_spider',
    'minecraft:phantom',
    'minecraft:pillager',
    'minecraft:zombified_piglin',
  ]
  standardMobs.forEach(function (mobId) {
    event
      .addEntityModifier(mobId)
      .killedByPlayer()
      .randomChance(0.25)
      .pool(function (pool) {
        pool.rolls(synotaRolls(1, 4))
        pool.addEntry(synotaEntry('lightmanscurrency:coin_copper', 1, 1))
      })
  })

  // Tough / Trial Chamber / Aether / Nether mobs: modest Copper pouches on player kill
  var toughMobs = [
    'minecraft:enderman',
    'minecraft:witch',
    'minecraft:vindicator',
    'minecraft:breeze',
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
      .addEntityModifier(mobId)
      .killedByPlayer()
      .randomChance(0.45)
      .pool(function (pool) {
        pool.rolls(synotaRolls(1, 3))
        pool.addEntry(synotaEntry('lightmanscurrency:coin_copper', 3, 3))
        pool.addEntry(synotaEntry('lightmanscurrency:coin_copper', 5, 2))
      })
  })

  // Elite / Raid mini-bosses: 2-4 Silver Coins on player kill
  var eliteMobs = [
    'minecraft:evoker',
    'minecraft:ravager',
    'minecraft:piglin_brute',
  ]
  eliteMobs.forEach(function (mobId) {
    event
      .addEntityModifier(mobId)
      .killedByPlayer()
      .randomChance(0.85)
      .pool(function (pool) {
        pool.rolls(synotaRolls(1, 2))
        pool.addEntry(synotaEntry('lightmanscurrency:coin_iron', 2, 1))
      })
  })

  // Warden: award 80 Silver for conquering the Deep Dark's apex threat
  event
    .addEntityModifier('minecraft:warden')
    .killedByPlayer()
    .addLoot(synotaEntry('lightmanscurrency:coin_iron', 80))

  // Elder Guardian (Ocean Monument mini-boss): 15 Silver + rare Heart of the Sea
  event
    .addEntityModifier('minecraft:elder_guardian')
    .killedByPlayer()
    .addLoot(synotaEntry('lightmanscurrency:coin_iron', 15))

  event
    .addEntityModifier('minecraft:elder_guardian')
    .killedByPlayer()
    .randomChance(0.25)
    .addLoot(synotaEntry('minecraft:heart_of_the_sea', 1))

  // Curated coin payouts ONLY for Vanilla & Modded Bosses NOT already paid in 04 / 04b / 04c
  // (All Bosses' Rise, Eternal Starlight main bosses incl. Permafrost, BOMD, Mowzie's, Deep Aether EotS,
  //  and Iron's Spells bosses receive their curated coins in 04_loot_and_bosses.js / 04b / 04c.)
  var curatedExtraBossCoins = [
    // Tier 2 Born in Chaos Final Phase Head (paired w/ 60S on mount -> 1 Gold total, aligned below Sun Spirit's 2G)
    { entity: 'born_in_chaos_v1:lord_pumpkinhead_head', coin: 'lightmanscurrency:coin_iron', count: 40 },
    // Tier 3 Vanilla Wither
    { entity: 'minecraft:wither', coin: 'lightmanscurrency:coin_gold', count: 3 },
    // Tier 4 Vanilla End Boss
    { entity: 'minecraft:ender_dragon', coin: 'lightmanscurrency:coin_gold', count: 10 },
  ]

  curatedExtraBossCoins.forEach(function (entry) {
    event
      .addEntityModifier(entry.entity)
      .killedByPlayer()
      .addLoot(synotaEntry(entry.coin, entry.count))
  })

  // =========================================================================
  // 6B. MOB DROP POOL SANITIZERS (Close OP Non-Boss Drops & Progression Skips)
  // =========================================================================
  // WDA Gladiator: clamp 12 diamonds / 16 emeralds / 24 iron down to balanced dungeon elite loot
  event
    .addTableModifier('dungeons_arise:entities/gladiator_loot')
    .customAction(function (_ctx, loot) {
      for (var i = 0; i < loot.size(); i++) {
        var st = loot.get(i)
        if (!st || st.isEmpty()) continue
        var id = String(st.id)
        if (id === 'minecraft:diamond' && st.count > 1) st.count = 1
        else if (id === 'minecraft:emerald' && st.count > 2) st.count = 2
        else if (id === 'minecraft:gold_ingot' && st.count > 3) st.count = 3
        else if (id === 'minecraft:iron_ingot' && st.count > 4) st.count = 4
      }
    })

  // Enigmatic Legacy+ Cursed Ring Addons: prevent Overworld Evokers from skipping Sealed Nether Blaze Rods / printing Notch Apples
  event
    .addTableModifier('enigmaticlegacyplus:entities/addon/evoker_addon')
    .replaceLoot('minecraft:blaze_rod', synotaEntry('minecraft:emerald', 2))
    .replaceLoot('minecraft:enchanted_golden_apple', synotaEntry('minecraft:golden_apple', 1))
    .customAction(function (_ctx, loot) {
      for (var i = 0; i < loot.size(); i++) {
        var st = loot.get(i)
        if (st && !st.isEmpty() && String(st.id) === 'minecraft:phantom_membrane' && st.count > 3) {
          st.count = 3
        }
      }
    })

  event
    .addTableModifier('enigmaticlegacyplus:entities/addon/wither_skeleton_addon')
    .replaceLoot('minecraft:netherite_scrap', synotaEntry('minecraft:gold_ingot', 2))

  event
    .addTableModifier('enigmaticlegacyplus:entities/addon/piglin_brute_addon')
    .replaceLoot('minecraft:netherite_scrap', synotaEntry('minecraft:gold_ingot', 3))

  // Born in Chaos non-boss drop alignment (no early diamonds, T3 dark metal piles in T2, or guaranteed Death Totems)
  event
    .addTableModifier('born_in_chaos_v1:entities/barrel_zombie')
    .replaceLoot('minecraft:diamond', synotaEntry('minecraft:iron_ingot', 2))

  event
    .addTableModifier('born_in_chaos_v1:entities/skeleton_thrasher')
    .replaceLoot('born_in_chaos_v1:pileof_dark_metal', synotaEntry('born_in_chaos_v1:dark_metal_nugget', 2))

  event
    .addTableModifier('born_in_chaos_v1:entities/supreme_bonescaller_stage_2')
    .replaceLoot('born_in_chaos_v1:death_totem', synotaEntry('born_in_chaos_v1:ethereal_spirit', 2))

  // Hexerei Crow Villager Pickpocket: prevent Tier 0-1 tamed crows from stealing Diamond gear from villagers
  event
    .addTableModifier('hexerei:entities/crow_pickpocket_villager')
    .replaceLoot('minecraft:diamond', synotaEntry('minecraft:emerald', 1))
    .replaceLoot('minecraft:diamond_helmet', synotaEntry('minecraft:iron_ingot', 1))
    .replaceLoot('minecraft:diamond_pickaxe', synotaEntry('minecraft:iron_ingot', 1))
    .replaceLoot('minecraft:diamond_sword', synotaEntry('minecraft:iron_ingot', 1))

  // Anti-AFK & Environmental Mob-Grinder Guard: strip Lightman's Currency coins whenever
  // the kill was NOT performed directly by a real player (!killer || killer.fake)
  // so automated farms, suffocation traps, and crushers cannot print AFK coins!
  event
    .addTableModifier(LootType.ENTITY)
    .customAction(function (context, loot) {
      try {
        var killer = context.getKillerPlayer ? context.getKillerPlayer() : null
        if (!killer || killer.fake) {
          loot.remove('lightmanscurrency:coin_copper')
          loot.remove('lightmanscurrency:coin_iron')
          loot.remove('lightmanscurrency:coin_gold')
          loot.remove('lightmanscurrency:coin_emerald')
        }
      } catch (err) {
        // Safe no-op if killer context is absent
      }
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
  'hybrid_aquatic:karkinos',
  'mowziesmobs:ferrous_wroughtnaut',
  'mowziesmobs:frostmaw',
  'mowziesmobs:umvuthi',
  'mowziesmobs:sculptor',
  'irons_spellbooks:dead_king',
  'irons_spellbooks:fire_boss',
  'bosses_of_mass_destruction:void_blossom',
  'bosses_of_mass_destruction:lich',
  'bosses_of_mass_destruction:gauntlet',
  'bosses_of_mass_destruction:obsidilith',
  'aether:slider',
  'aether:valkyrie_queen',
  'aether:sun_spirit',
  'deep_aether:eots_controller',
  'cataclysm:netherite_monstrosity',
  'cataclysm:ignis',
  'cataclysm:ender_guardian',
  'cataclysm:the_harbinger',
  'cataclysm:the_leviathan',
  'cataclysm:ancient_remnant',
  'cataclysm:maledictus',
  'cataclysm:scylla',
  // Bosses' Rise, Eternal Starlight & Born in Chaos Curated Bosses & Named Elites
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
  'born_in_chaos_v1:lord_pumpkinhead',
  'born_in_chaos_v1:lord_pumpkinhead_head',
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

    var player = source.player || (source.actual && source.actual.isPlayer && source.actual.isPlayer() ? source.actual : null)
    if (!player || player.fake) return

    var mobTier = entity.persistentData.getInt('synota_biome_tier')
    if (!mobTier || mobTier <= 0) return

    var etype = String(entity.type)
    if (SYNOTA_CURATED_BOSS_EXCLUSIONS.indexOf(etype) !== -1) return

    // Grant spawn-tier scaled coin pouch & bonus XP.
    // Anti-mob-farm rate limit: at most 1 spawn-tier coin pouch per 6 seconds (120 ticks)
    // per player so sweeping-sword Enderman/Blaze grinders cannot print Gold/Platinum,
    // while active dungeon & biome exploration stays fully rewarding!
    var nowTick = entity.level.time
    var lastCoinTick = player.persistentData.getLong('synota_last_tier_coin_tick')
    var canDropCoins = !lastCoinTick || (nowTick - lastCoinTick) >= 120 || nowTick < lastCoinTick

    if (mobTier === 1) {
      if (canDropCoins && Math.random() < 0.40) {
        entity.block.popItem(Item.of('lightmanscurrency:coin_copper', synotaRandInt(6, 12)))
        player.persistentData.putLong('synota_last_tier_coin_tick', nowTick)
      }
      player.giveExperiencePoints(6)
    } else if (mobTier === 2) {
      if (canDropCoins && Math.random() < 0.40) {
        entity.block.popItem(Item.of('lightmanscurrency:coin_copper', synotaRandInt(35, 65)))
        player.persistentData.putLong('synota_last_tier_coin_tick', nowTick)
      }
      player.giveExperiencePoints(12)
    } else if (mobTier === 3) {
      if (canDropCoins && Math.random() < 0.35) {
        entity.block.popItem(Item.of('lightmanscurrency:coin_iron', synotaRandInt(1, 2)))
        player.persistentData.putLong('synota_last_tier_coin_tick', nowTick)
      }
      player.giveExperiencePoints(22)
    } else if (mobTier >= 4) {
      if (canDropCoins && Math.random() < 0.40) {
        entity.block.popItem(Item.of('lightmanscurrency:coin_iron', synotaRandInt(2, 4)))
        player.persistentData.putLong('synota_last_tier_coin_tick', nowTick)
      }
      player.giveExperiencePoints(32)
    }
  } catch (err) {
    console.warn('[Synota Loot Balance] Spawn-tier mob bonus skipped: ' + err)
  }
})
