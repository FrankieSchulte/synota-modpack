// ScrubNub Synota's Suite — Boss Anti-Cheese & Canonical Boss Tag Registration
// NeoForge 1.21.1 / KubeJS 2101.7 (#c:bosses, verified 1.21.1 entity IDs)
// Strict Rhino var-only discipline.

ServerEvents.tags('entity_type', function (event) {
    // Ensure every progression boss across all 1.21.1 mods is registered in #c:bosses
    var bosses = [
        // Vanilla
        'minecraft:ender_dragon',
        'minecraft:wither',
        'minecraft:elder_guardian',
        'minecraft:warden',
        // The Aether & Deep Aether
        'aether:slider',
        'aether:valkyrie_queen',
        'aether:sun_spirit',
        'deep_aether:eots_controller',
        // L_Ender's Cataclysm 3.33
        'cataclysm:ignis',
        'cataclysm:netherite_monstrosity',
        'cataclysm:ender_guardian',
        'cataclysm:the_harbinger',
        'cataclysm:the_leviathan',
        'cataclysm:ancient_remnant',
        'cataclysm:maledictus',
        'cataclysm:scylla',
        // Mowzie's Mobs 1.8.2
        'mowziesmobs:frostmaw',
        'mowziesmobs:ferrous_wroughtnaut',
        'mowziesmobs:umvuthi',
        'mowziesmobs:sculptor',
        // Bosses of Mass Destruction 1.3.3
        'bosses_of_mass_destruction:lich',
        'bosses_of_mass_destruction:obsidilith',
        'bosses_of_mass_destruction:gauntlet',
        'bosses_of_mass_destruction:void_blossom',
        // Bosses' Rise (block_factorys_bosses 2.1.2)
        'block_factorys_bosses:infernal_dragon',
        'block_factorys_bosses:yeti',
        'block_factorys_bosses:sandworm',
        'block_factorys_bosses:underworld_knight',
        'block_factorys_bosses:kraken',
        // Eternal Starlight 0.9.2
        'eternal_starlight:the_gatekeeper',
        'eternal_starlight:starlight_golem',
        'eternal_starlight:lunar_monstrosity',
        'eternal_starlight:permafrost',
        // Iron's Spells 'n Spellbooks 3.16.4
        'irons_spellbooks:dead_king',
        'irons_spellbooks:fire_boss',
        // Born in Chaos 1.7.6
        'born_in_chaos_v1:lord_pumpkinhead',
        'born_in_chaos_v1:lord_pumpkinhead_withouta_horse'
    ];
    for (var i = 0; i < bosses.length; i++) {
        event.add('c:bosses', bosses[i]);
    }

    // Airtight anti-cheese blacklists across ALL capture, crusher, duplicator, paradox, polymorph,
    // AI-freeze, disintegration & teleport mods (zero boss pokéballing / Mob Crusher one-shots!)
    var captureBlacklists = [
        'enderio:soul_vial_blacklist',
        'enderio:spawner_blacklist',
        'industrialforegoing:mob_imprisonment_tool_blacklist',
        'industrialforegoing:mob_crusher_blacklist',
        'industrialforegoing:mob_duplicator_blacklist',
        'forbidden_arcanus:boss_catcher_blacklisted',
        'justdirethings:creature_catcher_deny',
        'justdirethings:paradox_deny',
        'justdirethings:paradox_absorb_deny',
        'justdirethings:no_ai_deny',
        'justdirethings:no_earthquake',
        'justdirethings:polymorphic_target_deny',
        'ars_nouveau:jar_blacklist',
        'ars_nouveau:drygmy_blacklist',
        'ars_nouveau:disintegration_blacklist',
        'c:capturing_not_supported',
        'c:teleporting_not_supported'
    ];
    for (var j = 0; j < captureBlacklists.length; j++) {
        event.add(captureBlacklists[j], '#c:bosses');
    }
});

// Prevent boat/minecart trapping cheese on #c:bosses
EntityEvents.spawned(function (event) {
    var ent = event.entity;
    if (!ent || !ent.isLiving()) return;
    if (ent.entityType.is('c:bosses') && ent.isPassenger()) {
        ent.stopRiding();
    }
});
