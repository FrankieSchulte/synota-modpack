// ScrubNub Synota's Suite — Recipe Viewer (JEI) Cleanup (KubeJS 2101.7 / NeoForge 1.21.1)
// Uses KubeJS 2101.7 RecipeViewerEvents.removeEntries('item', ...) API.
// Strict Rhino var-only discipline.

RecipeViewerEvents.removeEntries('item', function (event) {
    // Hide disabled/cheese Enigmatic Legacy+ items whose recipes were removed
    var hiddenEnigmatic = [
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
    for (var i = 0; i < hiddenEnigmatic.length; i++) {
        event.remove(hiddenEnigmatic[i]);
    }

    // Hide suppressed Modern Industrialization duplicate ores (Mekanism owns Tin/Lead/Uranium/Salt; Oritech owns Nickel)
    var hiddenDuplicateOres = [
        'modern_industrialization:tin_ore',
        'modern_industrialization:deepslate_tin_ore',
        'modern_industrialization:lead_ore',
        'modern_industrialization:deepslate_lead_ore',
        'modern_industrialization:nickel_ore',
        'modern_industrialization:deepslate_nickel_ore',
        'modern_industrialization:uranium_ore',
        'modern_industrialization:deepslate_uranium_ore',
        'modern_industrialization:salt_ore',
        'modern_industrialization:deepslate_salt_ore',
        'powah:uraninite_ore',
        'powah:uraninite_ore_poor',
        'powah:uraninite_ore_dense',
        'powah:deepslate_uraninite_ore',
        'powah:deepslate_uraninite_ore_poor',
        'powah:deepslate_uraninite_ore_dense'
    ];
    for (var j = 0; j < hiddenDuplicateOres.length; j++) {
        event.remove(hiddenDuplicateOres[j]);
    }
});
