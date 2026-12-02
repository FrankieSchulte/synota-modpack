// ScrubNub Synota's Suite — Enigmatic Legacy+ 1.21.1 Balance & Recipe Integration
// Mod ID on NeoForge 1.21.1 is `enigmaticlegacyplus` (verified in enigmaticlegacyplus-1.21.1-1.1.2.jar).
// Strict Rhino var-only discipline.

ServerEvents.recipes(function (event) {
    // Remove overpowered / creative-tier / anti-progression Enigmatic Legacy+ items
    // (mirrors v0.9.36 GEAR_TIER_BALANCE policy so Tier 4-5 Mekanism/MI/Cataclysm gear stays meaningful)
    var disabledOutputs = [
        'enigmaticlegacyplus:ascension_amulet',
        'enigmaticlegacyplus:desolation_ring',
        'enigmaticlegacyplus:forbidden_fruit',
        'enigmaticlegacyplus:heaven_scroll',
        'enigmaticlegacyplus:cosmic_scroll',
        'enigmaticlegacyplus:fabulous_scroll',
        'enigmaticlegacyplus:the_infinitum',
        'enigmaticlegacyplus:the_cube',
        'enigmaticlegacyplus:etherium_helmet',
        'enigmaticlegacyplus:etherium_chestplate',
        'enigmaticlegacyplus:etherium_leggings',
        'enigmaticlegacyplus:etherium_boots',
        'enigmaticlegacyplus:etherium_sword',
        'enigmaticlegacyplus:etherium_hammer',
        'enigmaticlegacyplus:etherium_scythe'
    ];
    for (var i = 0; i < disabledOutputs.length; i++) {
        event.remove({ output: disabledOutputs[i] });
    }

    // Opt-in Ring of the Seven Curses recipe (never forced on player spawn; craftable at Tier 1+ if desired)
    event.remove({ output: 'enigmaticlegacyplus:cursed_ring' });
    event.shaped('enigmaticlegacyplus:cursed_ring', [
        'OGO',
        'GRG',
        'OGO'
    ], {
        O: '#c:obsidian',
        G: '#c:ingots/gold',
        R: 'enigmaticlegacyplus:iron_ring'
    }).id('synota:opt_in_cursed_ring');

    // Keep Etherium Ingot as a valuable Tier 4-5 magic/convergence crafting material
    event.shaped('enigmaticlegacyplus:etherium_ingot', [
        'ADA',
        'DND',
        'ADA'
    ], {
        A: 'enigmaticlegacyplus:astral_dust',
        D: '#c:gems/diamond',
        N: '#c:ingots/netherite'
    }).id('synota:etherium_ingot_convergence_alt');
});
