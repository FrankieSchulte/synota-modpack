// priority: 680
// Boss Anti-Cheese Protections across all Phase 1, Phase 3 & Wave 2 capture/duplication/encasing mods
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

    // Wave 2 Bosses & Mini-Bosses (Terramity)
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

    // Wave 2 Bosses & Elite Encounters (Skarrier Mobs)
    'skarrier_mobs:endorah_body',
    'skarrier_mobs:endorah_head_main',
    'skarrier_mobs:endorah_head_main_flying',
    'skarrier_mobs:grave_construct',
    'skarrier_mobs:grave_construct_phase_melee',
    'skarrier_mobs:grave_construct_phase_ranged',
    'skarrier_mobs:slither_matriarch',
    'skarrier_mobs:colossadon',
    'skarrier_mobs:tunnel_gore',

    // Expansion Bosses & Elite Encounters (Deep Aether & Deeper and Darker)
    'deep_aether:eots_controller',
    'deep_aether:eots_segment',
    'deeperdarker:stalker',
    'deeperdarker:shriek_worm',
    'deeperdarker:shattered',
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
    'supplementaries:capture_blacklist',
    'bloodmagic:telepose_blacklist',
  ]

  blacklistTags.forEach(function (tagId) {
    event.add(tagId, protectedBosses)
  })
})
