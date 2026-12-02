// ScrubNub Synota's Suite — Client Tooltips (KubeJS 2101.7 / NeoForge 1.21.1)
// Uses KubeJS 2101.7 ItemEvents.modifyTooltips API (replaces legacy 1.20.1 ItemEvents.tooltip).
// Strict Rhino var-only discipline.

ItemEvents.modifyTooltips(function (event) {
    // Branch Proofs & Convergence Catalyst
    event.add('synota:tech_proof_t1', [
        Text.gold('Tier 1 Tech Mastery Proof — Foundry & Modular Craft'),
        Text.gray('Crafted from Productive Metalworks, Silent Gear & Bronze.'),
        Text.darkGray('Submit in Tier 1 Frontier quests to unlock Tier 2 Tech.')
    ]);
    event.add('synota:tech_proof_t2', [
        Text.gold('Tier 2 Tech Mastery Proof — Kinetic & Steam Industry'),
        Text.gray('Crafted from Oritech, Just Dire Things & Modern Industrialization Steam.'),
        Text.darkGray('Submit in Tier 2 Sky & Steel quests to unlock Tier 3 Tech.')
    ]);
    event.add('synota:tech_proof_t3', [
        Text.gold('Tier 3 Tech Mastery Proof — Digital Storage & Energetics'),
        Text.gray('Crafted from Refined Storage 2, Ender IO 8, Industrial Foregoing & Oritech.'),
        Text.darkGray('Submit in Tier 3 Scorched Depths quests to unlock Tier 4 Tech.')
    ]);
    event.add('synota:tech_proof_t4', [
        Text.gold('Tier 4 Tech Mastery Proof — Atomic & Quantum Engineering'),
        Text.gray('Crafted from Mekanism, Oritech Prometheum, MI Digital & Eclipse Alloy.'),
        Text.darkGray('Submit in Tier 4 Void Mastery quests toward Magitech Convergence.')
    ]);

    event.add('synota:magic_proof_t1', [
        Text.lightPurple('Tier 1 Magic Mastery Proof — Arcane Initiation'),
        Text.gray('Crafted from Ars Nouveau Source & Iron\'s Spells Arcane Essence.'),
        Text.darkGray('Submit in Tier 1 Frontier quests to unlock Tier 2 Magic.')
    ]);
    event.add('synota:magic_proof_t2', [
        Text.lightPurple('Tier 2 Magic Mastery Proof — Verdant & Hedge Craft'),
        Text.gray('Crafted from Nature\'s Aura & Hexerei rituals.'),
        Text.darkGray('Submit in Tier 2 Sky & Steel quests to unlock Tier 3 Magic.')
    ]);
    event.add('synota:magic_proof_t3', [
        Text.lightPurple('Tier 3 Magic Mastery Proof — Sanguine & Spirit Arts'),
        Text.gray('Crafted from EvilCraft, Occultism, Malum & Forbidden and Arcanus.'),
        Text.darkGray('Submit in Tier 3 Scorched Depths quests to unlock Tier 4 Magic.')
    ]);
    event.add('synota:magic_proof_t4', [
        Text.lightPurple('Tier 4 Magic Mastery Proof — Forbidden Archmagery'),
        Text.gray('Crafted from Ars Elemental, EvilCraft Promises, Depth Ingots & Eternal Stella.'),
        Text.darkGray('Submit in Tier 4 Void Mastery quests toward Magitech Convergence.')
    ]);

    event.add('synota:convergence_catalyst', [
        Text.aqua('Tier 5 Magitech Convergence Catalyst'),
        Text.gray('Fuses Tier 4 Tech & Magic Proofs with Antimatter, Quantum Circuits & Etherium.'),
        Text.darkGray('The pinnacle key of ScrubNub Synota\'s Suite.')
    ]);

    // Flagship progression & balance clarity tooltips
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
