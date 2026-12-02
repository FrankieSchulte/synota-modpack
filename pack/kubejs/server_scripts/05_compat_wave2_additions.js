// ScrubNub Synota's Suite — Culinary, Leisure & Aether Delight Integration
// NeoForge 1.21.1 / KubeJS 2101.7: The Aether's Delight (`aethersdelight`), End's Delight,
// My Nether's Delight, Farmer's Delight, Spice of Life: Onion (`solonion`), Pool Table (`pooltable`)
// Strict Rhino var-only discipline.

ServerEvents.tags('item', function (event) {
    // Unify dimensional knives into #c:tools/knife for Farmer's Delight cutting board compat
    event.add('c:tools/knife', 'aethersdelight:arkenium_knife');
    event.add('c:tools/knife', 'aethersdelight:gravitite_knife');

    // Tag SoL: Onion lunch containers for quest/skill visibility
    event.add('synota:lunch_containers', [
        'solonion:lunchbag',
        'solonion:lunchbox',
        'solonion:golden_lunchbox'
    ]);
});

ServerEvents.recipes(function (event) {
    // Accessible Spice of Life: Onion Food Book recipe for homestead cooks
    event.shapeless('solonion:food_book', [
        'minecraft:book',
        'farmersdelight:onion'
    ]).id('synota:solonion_food_book_fd_alt');

    // Pool Table cue & felt convenience bridge using #c:ingots/brass or gold
    event.shaped('pooltable:cue', [
        '  W',
        ' S ',
        'S  '
    ], {
        W: 'minecraft:white_wool',
        S: '#c:rods/wooden'
    }).id('synota:pooltable_cue_alt');
});
