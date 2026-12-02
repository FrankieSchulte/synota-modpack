// ScrubNub Synota's Suite — Tier 4 Mekanism 10.7 Cross-Mod Compatibility
// NeoForge 1.21.1 / KubeJS 2101.7 (#c:* tags; bridges Mekanism with Oritech, MI, Ender IO 8 & Productive Metalworks)
// Strict Rhino var-only discipline.

ServerEvents.recipes(function (event) {
    // Mekanism Steel Casing: preserve Tier 4 identity by integrating Ender IO Dark Steel & Oritech/MI steel
    event.remove({ output: 'mekanism:steel_casing' });
    event.shaped('mekanism:steel_casing', [
        'SGP',
        'GOG',
        'PGS'
    ], {
        S: '#c:ingots/steel',
        G: '#c:glass_blocks',
        P: 'enderio:dark_steel_ingot',
        O: '#c:ingots/osmium'
    }).id('synota:mekanism_steel_casing');

    // Cross-mod Bronze crafting using #c:ingots/copper + #c:ingots/tin -> Mekanism canonical bronze
    event.shapeless('4x mekanism:ingot_bronze', [
        '#c:ingots/copper',
        '#c:ingots/copper',
        '#c:ingots/copper',
        '#c:ingots/tin'
    ]).id('synota:canonical_bronze_blend');

    // Mekanism Atomic Alloy <-> Oritech Prometheum synergy shortcut for Tier 4-5 endgame automation
    event.shapeless('2x mekanism:alloy_atomic', [
        'mekanism:alloy_reinforced',
        'mekanism:alloy_reinforced',
        'oritech:prometheum_ingot'
    ]).id('synota:prometheum_atomic_alloy_bridge');

    // Ensure Mekanism Infused Alloy accepts Oritech Fluxite as an alternate redstone-tier catalyst
    event.shapeless('mekanism:alloy_infused', [
        '#c:ingots/iron',
        'oritech:fluxite'
    ]).id('synota:fluxite_infused_alloy_alt');
});
