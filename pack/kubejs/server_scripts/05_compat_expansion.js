// ScrubNub Synota's Suite — Content Expansion Cross-Mod Compatibility
// NeoForge 1.21.1 / KubeJS 2101.7 (Ars Elemental, Hexerei, Deep Aether, Aether Treasure Reforging,
// Eternal Starlight, Nature's Aura, EvilCraft, Supplementaries)
// Strict Rhino var-only discipline.

ServerEvents.recipes(function (event) {
    // EvilCraft <-> Hexerei <-> Iron's Spells blood resource bridge
    event.shapeless('evilcraft:condensed_blood', [
        'hexerei:blood_bottle',
        'evilcraft:dark_gem_crushed'
    ]).id('synota:hexerei_to_evilcraft_blood');

    event.shapeless('irons_spellbooks:blood_vial', [
        'minecraft:glass_bottle',
        'evilcraft:condensed_blood'
    ]).id('synota:evilcraft_to_irons_blood_vial');

    // Nature's Aura Gold Leaf <-> Ars Nouveau Source Gem cross-utility
    event.shapeless('2x naturesaura:gold_leaf', [
        'naturesaura:gold_fiber',
        'ars_nouveau:source_gem'
    ]).id('synota:source_to_gold_leaf');

    // Aether Treasure Reforging <-> Deep Aether & Aether's Delight bridge
    event.shaped('aether_treasure_reforging:valkyrum_ingot', [
        ' A ',
        'AGA',
        ' A '
    ], {
        A: 'aethersdelight:arkenium_ingot',
        G: '#c:ingots/gold'
    }).id('synota:arkenium_to_valkyrum_alt');

    // Eternal Starlight Aethersent <-> Ender IO End Steel bridge for Tier 4-5 synergy
    // (Balanced ingredient cost so it cannot be used as a Shipping Bin profit loop!)
    event.shaped('eternal_starlight:aethersent_ingot', [
        'ADA',
        'DED',
        'ADA'
    ], {
        A: 'enigmaticlegacyplus:astral_dust',
        D: 'eternal_starlight:deepsilver_ingot',
        E: 'enderio:end_steel_ingot'
    }).id('synota:eternal_starlight_aethersent_bridge');
});
