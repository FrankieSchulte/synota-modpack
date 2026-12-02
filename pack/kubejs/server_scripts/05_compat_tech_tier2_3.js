// ScrubNub Synota's Suite — Tier 1-5 Tech Branch Integration
// NeoForge 1.21.1 / KubeJS 2101.7: Productive Metalworks + Silent Gear (T1) ->
// Oritech + Just Dire Things + Modern Industrialization Steam (T2) ->
// Ender IO 8 + Industrial Foregoing + MI LV/MV (T3) ->
// Mekanism + Oritech Endgame + MI HV/EV + Orbital Railgun: Renewed (T4-5)
// Strict Rhino var-only discipline.

ServerEvents.recipes(function (event) {
    // 1. Tier 2 Tech Gateway: Modern Industrialization Forge Hammer bridges cleanly from T1 Bronze/Foundry
    event.remove({ output: 'modern_industrialization:forge_hammer' });
    event.shaped('modern_industrialization:forge_hammer', [
        'III',
        ' B ',
        'FFF'
    ], {
        I: '#c:ingots/iron',
        B: '#c:ingots/bronze',
        F: 'productivemetalworks:fire_brick'
    }).id('synota:mi_forge_hammer_tier2');

    // 2. Oritech <-> Just Dire Things Tier 2 cross-bridge (Ferricore + Oritech Motor -> Ender IO Void Chassis alt)
    event.shaped('enderio:void_chassis', [
        'SMS',
        'IFI',
        'SMS'
    ], {
        S: '#c:ingots/steel',
        M: 'oritech:magnetic_coil',
        I: 'justdirethings:ferricore_ingot',
        F: 'oritech:machine_core_2'
    }).id('synota:enderio_void_chassis_oritech_alt');

    // 3. Industrial Foregoing Pity Machine Frame -> bridges Oritech Nickel & Just Dire Things Ferricore
    event.shaped('industrialforegoing:machine_frame_pity', [
        'LIL',
        'RFR',
        'LIL'
    ], {
        L: '#minecraft:logs',
        I: '#c:ingots/nickel',
        R: '#c:dusts/redstone',
        F: 'justdirethings:ferricore_ingot'
    }).id('synota:if_pity_frame_alt');

    // 4. Modern Industrialization Endgame Pacing: gate Quantum Machine Hull strictly behind Tier 5 Convergence
    event.remove({ output: 'modern_industrialization:quantum_machine_hull' });
    event.shaped('modern_industrialization:quantum_machine_hull', [
        'IQI',
        'ACA',
        'IQI'
    ], {
        I: 'modern_industrialization:iridium_ingot',
        Q: 'modern_industrialization:quantum_circuit',
        A: 'mekanism:pellet_antimatter',
        C: 'synota:convergence_catalyst'
    }).id('synota:mi_quantum_hull_convergence');

    // 5. Orbital Railgun: Renewed (Tier 4/5 Superweapon; claim-safe via orbital_railgun-common.toml)
    event.remove({ output: 'orbital_railgun:orbital_railgun' });
    event.shaped('orbital_railgun:orbital_railgun', [
        'ADL',
        'ENU',
        'PDA'
    ], {
        A: 'mekanism:alloy_atomic',
        D: 'modern_industrialization:digital_circuit',
        L: 'oritech:enderic_lens',
        E: 'justdirethings:eclipsealloy_ingot',
        N: 'minecraft:nether_star',
        U: 'mekanism:ultimate_control_circuit',
        P: 'oritech:prometheum_ingot'
    }).id('synota:orbital_railgun_tier4_5');

    // 6. Silent Gear <-> Oritech / MI Steel & Alloy accessibility
    event.shapeless('silentgear:blaze_gold_ingot', [
        '#c:ingots/gold',
        'minecraft:blaze_powder',
        'justdirethings:blazegold_ingot'
    ]).id('synota:justdire_to_silentgear_blazegold');
});
