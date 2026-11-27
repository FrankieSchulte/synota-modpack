// priority: 680
// Boss Anti-Cheese Protections across all Phase 1 & Phase 3 capture/duplication/encasing mods
// Prevents Mob Swabbing, Soul Vialing, Mob Imprisonment, Soul Gem capture, Amber encasing, and Mob Crusher instakills on bosses.

ServerEvents.tags('entity_type', function (event) {
  var protectedBosses = [
    // Vanilla Bosses & Mini-Bosses
    'minecraft:wither',
    'minecraft:ender_dragon',
    'minecraft:warden',
    'minecraft:elder_guardian',

    // Phase 1 Frontier Bosses (Mowzie's Mobs & Bosses of Mass Destruction)
    'mowziesmobs:ferrous_wroughtnaut',
    'mowziesmobs:frostmaw',
    'mowziesmobs:umvuthi',
    'mowziesmobs:sculptor',
    'bosses_of_mass_destruction:void_blossom',
    'bosses_of_mass_destruction:lich',
    'bosses_of_mass_destruction:gauntlet',
    'bosses_of_mass_destruction:obsidilith',

    // Phase 3 Tier 2 Bosses (The Aether)
    'aether:slider',
    'aether:valkyrie_queen',
    'aether:sun_spirit',

    // Phase 3 Tier 3-5 Bosses (L_Ender's Cataclysm)
    'cataclysm:netherite_monstrosity',
    'cataclysm:ignis',
    'cataclysm:ender_guardian',
    'cataclysm:the_harbinger',
    'cataclysm:the_leviathan',
    'cataclysm:ancient_remnant',
    'cataclysm:maledictus',
    'cataclysm:scylla',

    // Phase 3 Tier 4 Boss (Botania)
    'botania:doppleganger',
  ]

  var blacklistTags = [
    'forge:bosses',
    'mob_grinding_utils:no_swab',
    'mob_grinding_utils:no_spawn',
    'enderio:soul_vial_blacklist',
    'enderio:spawner_blacklist',
    'industrialforegoing:mob_imprisonment_tool_blacklist',
    'industrialforegoing:mob_duplicator_blacklist',
    'industrialforegoing:mob_crusher_blacklist',
    'occultism:soul_gem_deny_list',
    'productivebees:bee_encase_blacklist',
  ]

  blacklistTags.forEach(function (tagId) {
    event.add(tagId, protectedBosses)
  })
})
