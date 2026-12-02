// ScrubNub Synota's Suite — Wave 4 Cross-Mod Integration (NeoForge 1.21.1 / KubeJS 2101.7)
// Bridges Powah!, Scorched Guns, Functional Storage, Flux Networks, Compact Machines,
// Silent Gear Metalworks, Simply Swords, Iron's Jewelry, Apothic Enchanting & Ars Additions/Ocultas.
// Strict Rhino var-only ES5 discipline; #c:* common tags only.

ServerEvents.tags('item', function (event) {
    // Ensure Scorched Guns sulfur & anthralite integrate cleanly with pack #c:* material tags
    event.add('c:dusts/sulfur', 'scguns:sulfur_dust');
    event.add('c:ingots/anthralite', 'scguns:anthralite_ingot');

    // Group Iron's Gems 'n Jewelry gems into #c:gems for cross-mod crafting/quest filters
    var jewelryGems = [
        'irons_jewelry:ruby',
        'irons_jewelry:sapphire',
        'irons_jewelry:topaz',
        'irons_jewelry:moonstone',
        'irons_jewelry:peridot',
        'irons_jewelry:onyx',
        'irons_jewelry:garnet'
    ];
    for (var i = 0; i < jewelryGems.length; i++) {
        event.add('c:gems', jewelryGems[i]);
    }
});

ServerEvents.recipes(function (event) {
    // 1. Powah! Uraninite clarity: allow smelting Mekanism Uranium Dust + Blaze Powder into starter Uraninite
    //    (supplements Powah's native Energizing Orb `#c:ingots/uranium` -> `powah:uraninite` recipe,
    //    since Powah's duplicate Uraninite worldgen ores are suppressed in favor of Mekanism Uranium).
    event.shapeless('2x powah:uraninite', [
        '#c:ingots/uranium',
        'powah:dielectric_paste',
        'minecraft:blaze_powder'
    ]).id('synota:uranium_to_powah_uraninite_alt');

    // 2. Powah! Dielectric Paste alt using Oritech Carbon Fibre / Coal + Clay
    event.shapeless('16x powah:dielectric_paste', [
        'oritech:carbon_fibre_strands',
        'minecraft:clay_ball',
        'minecraft:blaze_powder'
    ]).id('synota:oritech_dielectric_paste_alt');

    // 3. Flux Networks Flux Core convenience alt bridging Ender IO Pulsating Alloy
    event.shaped('4x fluxnetworks:flux_core', [
        'FOF',
        'OEO',
        'FOF'
    ], {
        F: 'fluxnetworks:flux_dust',
        O: '#c:obsidian',
        E: 'enderio:pulsating_alloy_ingot'
    }).id('synota:flux_core_enderio_alt');

    // 4. Compact Machines Personal Shrinking Device alt bridging Oritech / Ender IO
    event.shaped('compactmachines:personal_shrinking_device', [
        ' S ',
        'GEG',
        'SBS'
    ], {
        S: '#c:ingots/steel',
        G: '#c:glass_panes',
        E: 'minecraft:ender_eye',
        B: 'oritech:basic_battery'
    }).id('synota:compact_machines_psd_alt');
});
