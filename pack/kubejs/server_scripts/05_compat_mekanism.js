// priority: 645
// Phase 4 Tech: Mekanism (+ Generators & Tools) Integration, Anti-Cheese & Unification Bridges
// Zero Create / Zero AE2 compliant. Duplicate Tin/Lead worldgen disabled in config/Mekanism/world.toml
// and data/mekanism/forge/biome_modifier/{tin,lead}.json.

ServerEvents.tags('block', function (event) {
  // 1. Cardboard Box Anti-Cheese: prevent relocating spawners, boss altars, or ritual centerpieces
  event.add('mekanism:cardboard_blacklist', [
    'minecraft:spawner',
    'aether:sun_altar',
    'forbidden_arcanus:hephaestus_forge',
    'malum:spirit_altar',
    'occultism:golden_sacrificial_bowl',
    'cataclysm:altar_of_abyss',
    'cataclysm:altar_of_amethyst',
    'cataclysm:altar_of_fire',
    'cataclysm:altar_of_void',
    'cataclysm:boss_respawner',
    'cataclysm:cursed_tombstone',
  ])

  // 2. Digital Miner Anti-Skip: prevent remote-mining boss altars, spawners, or bedrock-tier Terramity ores
  event.add('mekanism:miner_blacklist', [
    'minecraft:spawner',
    'cataclysm:altar_of_abyss',
    'cataclysm:altar_of_amethyst',
    'cataclysm:altar_of_fire',
    'cataclysm:altar_of_void',
    'cataclysm:boss_respawner',
    'cataclysm:cursed_tombstone',
    'terramity:bedrock_black_matter_ore',
    'terramity:decayed_black_matter_ore',
  ])
})

ServerEvents.recipes(function (event) {
  // 1. Industrial Foregoing Ore Laser Base Cleanup (keeps Laser Drill at Tier 3 cleanly!):
  //    - Remove unused Thermal Ruby/Sapphire ores (Terramity owns Ruby & Sapphire!)
  //    - Remove Tier 4 Mekanism Osmium/Uranium/Fluorite so Tier 3 Laser Drills cannot skip
  //      Tier 4 Mekanism ore discovery & Digital Miner progression.
  var removedLaserOres = [
    'industrialforegoing:laser_drill_ore/ores/ruby',
    'industrialforegoing:laser_drill_ore/ores/sapphire',
    'industrialforegoing:laser_drill_ore/ores/fluorite',
    'industrialforegoing:laser_drill_ore/raw_materials/osmium',
    'industrialforegoing:laser_drill_ore/raw_materials/uranium',
  ]
  removedLaserOres.forEach(function (recipeId) {
    event.remove({ id: recipeId })
  })

  // 2. Canonical Ingot Fallback Conversions (if stray loot yields non-canonical Mekanism metals)
  event.shapeless('thermal:tin_ingot', ['mekanism:ingot_tin'])
    .id('synota:compat/mekanism_tin_to_thermal')
  event.shapeless('thermal:lead_ingot', ['mekanism:ingot_lead'])
    .id('synota:compat/mekanism_lead_to_thermal')
  event.shapeless('thermal:bronze_ingot', ['mekanism:ingot_bronze'])
    .id('synota:compat/mekanism_bronze_to_thermal')
  event.shapeless('tconstruct:steel_ingot', ['mekanism:ingot_steel'])
    .id('synota:compat/mekanism_steel_to_tconstruct')

  // 3. Tier 4 Magitech Synergy Bridge (Hybrid Tech + Magic atomic alloy amplification)
  event.shapeless(Item.of('mekanism:alloy_atomic', 4), [
    'mekanism:alloy_reinforced',
    'mekanism:alloy_reinforced',
    'botania:life_essence',
    'forbidden_arcanus:stellarite_piece',
    'ars_nouveau:source_gem_block',
  ]).id('synota:compat/magitech_tier4_atomic_bridge')
})
