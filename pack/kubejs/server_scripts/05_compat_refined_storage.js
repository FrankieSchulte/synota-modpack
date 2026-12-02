// ScrubNub Synota's Suite — Refined Storage 2 (RS2) & Addons Integration
// NeoForge 1.21.1 / KubeJS 2101.7 (Refined Storage 2.0.9 + Quartz Arsenal + Mekanism Integration +
// ExtraStorage 5.1.0 + Cable Tiers 0.6.15 + RSInfinityBooster 2.0.0 — ZERO AE2!)
// Strict Rhino var-only discipline.

ServerEvents.recipes(function (event) {
    // 1. Gate RS2 Machine Casing cleanly at Tier 3 (bridges Ender IO 8 + RS2 Quartz Enriched Iron)
    event.remove({ output: 'refinedstorage:machine_casing' });
    event.shaped('refinedstorage:machine_casing', [
        'QQQ',
        'QVQ',
        'QQQ'
    ], {
        Q: 'refinedstorage:quartz_enriched_iron',
        V: 'enderio:void_chassis'
    }).id('synota:rs2_machine_casing');

    // 2. Gate RS2 Controller with Ender IO Energetic Alloy & RS2 Advanced Processor
    event.remove({ output: 'refinedstorage:controller' });
    event.shaped('refinedstorage:controller', [
        'QEQ',
        'AMA',
        'QSQ'
    ], {
        Q: 'refinedstorage:quartz_enriched_iron',
        E: 'enderio:energetic_alloy_ingot',
        A: 'refinedstorage:advanced_processor',
        M: 'refinedstorage:machine_casing',
        S: '#c:silicon'
    }).id('synota:rs2_controller');

    // 3. Quartz Arsenal Wireless Crafting Grid — clean upgrade from RS2 Wireless Grid
    event.remove({ output: 'refinedstorage_quartz_arsenal:wireless_crafting_grid' });
    event.shaped('refinedstorage_quartz_arsenal:wireless_crafting_grid', [
        'QAQ',
        'CWC',
        'QEQ'
    ], {
        Q: 'refinedstorage:quartz_enriched_iron',
        A: 'refinedstorage:advanced_processor',
        C: 'refinedstorage:crafting_grid',
        W: 'refinedstorage:wireless_grid',
        E: 'enderio:vibrant_alloy_ingot'
    }).id('synota:rs2_wireless_crafting_grid');

    // 4. Gate RSInfinityBooster Infinity Card (Tier 3-4 unlimited same-dimension wireless)
    event.remove({ output: 'rsinfinitybooster:infinity_card' });
    event.shaped('rsinfinitybooster:infinity_card', [
        'RER',
        'EPE',
        'NNN'
    ], {
        R: 'refinedstorage:range_upgrade',
        E: 'enderio:vibrant_alloy_ingot',
        P: 'oritech:processing_unit',
        N: '#c:ingots/netherite'
    }).id('synota:rs2_infinity_card');

    // 5. Gate RSInfinityBooster Dimension Card (Tier 4 cross-dimensional wireless capstone)
    event.remove({ output: 'rsinfinitybooster:dimension_card' });
    event.shaped('rsinfinitybooster:dimension_card', [
        'IAI',
        'PNP',
        'IAI'
    ], {
        I: 'rsinfinitybooster:infinity_card',
        A: 'mekanism:alloy_atomic',
        P: 'mekanism:pellet_polonium',
        N: 'minecraft:nether_star'
    }).id('synota:rs2_dimension_card');

    // 6. ExtraStorage Neural Processor bridge with Ender IO Soularium & RS2 Advanced Processor
    event.shaped('extrastorage:neural_processor', [
        ' S ',
        'PAP',
        ' S '
    ], {
        S: 'enderio:soularium_ingot',
        P: 'refinedstorage:advanced_processor',
        A: 'oritech:processing_unit'
    }).id('synota:extrastorage_neural_processor_alt');
});
