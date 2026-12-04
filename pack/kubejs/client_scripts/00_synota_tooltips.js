// ScrubNub Synota's Suite — Client Tooltips (KubeJS 2101.7 / NeoForge 1.21.1)
// Uses KubeJS 2101.7 ItemEvents.modifyTooltips API (replaces legacy 1.20.1 ItemEvents.tooltip).
// Strict Rhino var-only discipline.

ItemEvents.modifyTooltips(function (event) {
    // Flagship progression & balance clarity tooltips
    // (Synota custom proofs & convergence_catalyst already carry canonical tooltips in 00_synota_items.js)
    event.add('rsinfinitybooster:infinity_card', [
        Text.yellow('Synota Balance: Tier 3-4 Wireless Bridge'),
        Text.gray('Unlimited in-dimension range for Refined Storage 2 Wireless Transmitters.')
    ]);
    event.add('rsinfinitybooster:dimension_card', [
        Text.aqua('Synota Balance: Tier 4 Cross-Dimensional Bridge'),
        Text.gray('Enables cross-dimensional access to your Refined Storage 2 network.')
    ]);
    event.add('orbital_railgun:orbital_railgun', [
        Text.red('Tier 4/5 Orbital Superweapon — Respects FTB Chunks Claims'),
        Text.gray('Requires Mekanism Atomic Alloy, Oritech Enderic Lens & MI Digital Circuits.')
    ]);
    event.add('enigmaticlegacyplus:cursed_ring', [
        Text.darkRed('Opt-In Hardcore Relic — Never Forced on Spawn'),
        Text.gray('Craftable only when you choose to embrace the Seven Curses.')
    ]);
    event.add('modern_industrialization:forge_hammer', [
        Text.yellow('Modern Industrialization — Tier 2 Steam Gateway'),
        Text.gray('Unlocks MI Steam, LV/MV & Quantum lines alongside Oritech and Mekanism.')
    ]);

    // Wave 4 balance & cross-mod clarity tooltips
    event.add('powah:uraninite', [
        Text.green('Synota Unification: Craft from Mekanism Uranium'),
        Text.gray('Energize #c:ingots/uranium in the Powah Energizing Orb (or blend with Dielectric Paste).')
    ]);
    event.add('powah:thermo_generator_nitro', [
        Text.yellow('Synota Balance: Passive Base/Outpost Generator (1,400 FE/t)'),
        Text.gray('Tuned alongside Oritech, MI, Ender IO & Mekanism power curves.')
    ]);
    event.add('powah:reactor_nitro', [
        Text.yellow('Synota Balance: Multiblock Reactor (up to 64,000 FE/t)'),
        Text.gray('Complements Tier 4-5 Mekanism Fission/Fusion and MI Nuclear.')
    ]);
});
