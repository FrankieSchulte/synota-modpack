// ScrubNub Synota's Suite — Tier 2-4 Magic Branch Integration
// NeoForge 1.21.1 / KubeJS 2101.7: Nature's Aura (T2-3) + EvilCraft (T3-4) + Hexerei + Occultism + Malum + F&A
// Strict Rhino var-only discipline.

ServerEvents.recipes(function (event) {
    // Tier 2 Verdant Magic Bridge: Nature's Aura Infused Iron <-> Ars Nouveau & Hexerei
    event.shaped('naturesaura:nature_altar', [
        'SGS',
        'SFS',
        'III'
    ], {
        S: 'minecraft:stone_bricks',
        G: 'naturesaura:gold_leaf',
        F: 'ars_nouveau:source_gem',
        I: '#c:ingots/gold'
    }).id('synota:nature_altar_ars_alt');

    // Tier 2 -> Tier 3 Magic Bridge: Nature's Aura Sky Ingot + Hexerei Moon Dust -> Occultism Spirit Attuned Gem
    event.shapeless('2x occultism:spirit_attuned_gem', [
        '#c:gems/diamond',
        'naturesaura:sky_ingot',
        'hexerei:moon_dust'
    ]).id('synota:sky_ingot_spirit_gem_bridge');

    // Tier 3 Sanguine Magic Bridge: EvilCraft Blood Infuser -> Malum & Forbidden and Arcanus synergy
    event.shaped('evilcraft:blood_infusion_core', [
        'BDB',
        'DMD',
        'BDB'
    ], {
        B: 'evilcraft:condensed_blood',
        D: 'evilcraft:dark_power_gem',
        M: 'forbidden_arcanus:mundabitur_dust'
    }).id('synota:blood_infusion_core_fa_alt');

    // Tier 3 Malum <-> EvilCraft <-> Occultism cross-catalyst
    event.shapeless('malum:hallowed_gold_ingot', [
        '#c:ingots/gold',
        'malum:refined_soulstone',
        'evilcraft:dark_gem'
    ]).id('synota:hallowed_gold_evilcraft_alt');

    // Tier 4 Forbidden & Arcanus Obsidiansteel <-> Malum Soul Stained Steel bridge
    event.shapeless('forbidden_arcanus:obsidiansteel_ingot', [
        '#c:ingots/steel',
        'minecraft:obsidian',
        'forbidden_arcanus:arcane_crystal'
    ]).id('synota:obsidiansteel_steel_alt');
});
