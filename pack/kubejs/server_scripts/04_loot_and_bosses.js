// priority: 600
// LootJS 3.7 curation (NeoForge 1.21.1 / KubeJS 2101.7 — strict ES5 var-only):
// 1. Remove random Epic Fight Skill Books from generic loot chests so they are earned via
//    Quests, Frontier Bosses, and the Frontier Guild Market.
// 2. Frontier Guardian Bosses drop Trophy, Silver Coins & signature Epic Fight Skill Book
//    (each in its own LootPool so all 3 drop together 100% of the time).
//    Questbook handles the one-time Mastery Tomes, Gold Coin & +1 Curios Slot to avoid duplicate rewards.

LootJS.modifiers(function (event) {
  event
    .addTableModifier(LootType.CHEST)
    .removeLoot('epicfight:skillbook')

  // Also strip Epic Fight skillbooks from modded container loot tables that omit type="minecraft:chest"
  event
    .addTableModifier(/^(artifacts:chests\/campsite_(chest|barrel)$|bosses_of_mass_destruction:chests\/(gauntlet|obsidilith)$|ctov:chests\/village\/village_(bakery|forager|library|smith)$|dungeons_arise:chests\/(bathhouse\/bathhouse_(barrels|normal)|greenwood_pub\/greenwood_pub_(barrels_hallways|barrels_normal|normal)|mechanical_nest\/mechanical_nest_supply|mining_complex\/mining_complex_(barrel|dripstone_normal|lush_normal))$|irons_spellbooks:chests\/.*|minecraft:chests\/trial_chambers\/end_chest$|mynethersdelight:chests\/mnd_bastion_.*|nova_structures:chests\/(lone_citadel\/c_supply|toxic_lair\/toxic_(boss_|ominous_)?vault)$|scguns:chests\/scguns_.*|structory:(harvest\/old_manor\/(common|treasure)|ruin\/(swamp\/loot|taiga\/(illager_high|illager_low|illager_treasure|loot)))$|supplementaries:loot\/galleon\/.*|terralith:(igloo|witch_hut|mage\/(barracks|extras|treasure)|underground\/giant_bee_hive|village\/(desert|fortified)\/.*)$|incendium:(pipeline\/(common|uncommon|rare|treasure|junk)|lab\/(piglin_loot|rare|treasure|junk)|reactor\/(office|office_treasure|treasure)|sanctum\/(coffin|common_loot|lower_loot|tax_collector)|cvill\/(blacksmith|butcher|farmer|low|lumberjack|medium))$|forbidden_arcanus:chests\/additions\/.*)/)
    .removeLoot('epicfight:skillbook')
})

function synotaAddBossDropPools(event, entityId, stacks) {
  var table = null
  try {
    table = event.getEntityTable(entityId)
  } catch (err) {
    // Some modded bosses (e.g. Obsidilith / mounted Lord Pumpkinhead) drop via custom chests or alternate tables
    return
  }
  if (!table) return
  for (var i = 0; i < stacks.length; i++) {
    var st = stacks[i]
    table.createPool(function (pool) {
      pool.addEntry(LootEntry.of(st))
    })
  }
}

global.synota.synotaAddBossDropPools = synotaAddBossDropPools

LootJS.lootTables(function (event) {
  var bossDrops = [
    {
      entity: 'mowziesmobs:ferrous_wroughtnaut',
      skill: 'epicfight:parrying',
      silverCoins: 25,
      trophy: true,
    },
    {
      entity: 'mowziesmobs:frostmaw',
      skill: 'epicfight:step',
      silverCoins: 25,
      trophy: true,
    },
    {
      entity: 'mowziesmobs:umvuthi',
      skill: 'epicfight:stamina_pillager',
      silverCoins: 30,
      trophy: true,
    },
    {
      entity: 'bosses_of_mass_destruction:void_blossom',
      skill: 'epicfight:endurance',
      silverCoins: 30,
      trophy: true,
    },
    {
      entity: 'mowziesmobs:sculptor',
      skill: 'epicfight:rushing_tempo',
      silverCoins: 25,
      trophy: false,
    },
  ]

  for (var i = 0; i < bossDrops.length; i++) {
    var entry = bossDrops[i]
    var drops = [
      Item.of('lightmanscurrency:coin_iron', entry.silverCoins),
      Item.of('epicfight:skillbook[epicfight:skill="' + entry.skill + '"]'),
    ]
    if (entry.trophy) {
      drops.unshift(Item.of('synota:frontier_boss_trophy'))
    }
    synotaAddBossDropPools(event, entry.entity, drops)
  }
})
