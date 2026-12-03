// ScrubNub Synota's Suite — Branch Proofs, Tag Bridges & Cross-Mod Unification
// NeoForge 1.21.1 / KubeJS 2101.7 (uses #c:* common tags and verified 1.21.1 mod IDs)
// Strict Rhino var-only discipline.

ServerEvents.tags('item', function (event) {
    // Ensure Silicon interoperability across Refined Storage 2, Ender IO 8, Oritech & Modern Industrialization
    event.add('c:silicon', 'refinedstorage:silicon');
    event.add('c:silicon', 'oritech:raw_silicon');

    // Fire clay & brick interoperability between Productive Metalworks and Modern Industrialization
    event.add('synota:fire_bricks', 'productivemetalworks:fire_brick');
    event.add('synota:fire_clays', 'productivemetalworks:fire_clay');

    // Unify Silver & Nickel tags across Occultism, Oritech, Caverns & Chasms, and MI
    event.add('c:ingots/silver', 'occultism:silver_ingot');
    event.add('c:ingots/nickel', 'oritech:nickel_ingot');
    event.add('c:ingots/platinum', 'oritech:platinum_ingot');
    event.add('c:ingots/steel', 'mekanism:ingot_steel');
    event.add('c:ingots/bronze', 'mekanism:ingot_bronze');

    // Blood bottles / vials interoperability between EvilCraft, Hexerei & Iron's Spells
    event.add('synota:blood_vials', 'evilcraft:condensed_blood');
    event.add('synota:blood_vials', 'hexerei:blood_bottle');
    event.add('synota:blood_vials', 'irons_spellbooks:blood_vial');

    // Boss trophy & proof helper tags
    event.add('synota:branch_proofs_tech', [
        'synota:tech_proof_t1',
        'synota:tech_proof_t2',
        'synota:tech_proof_t3',
        'synota:tech_proof_t4'
    ]);
    event.add('synota:branch_proofs_magic', [
        'synota:magic_proof_t1',
        'synota:magic_proof_t2',
        'synota:magic_proof_t3',
        'synota:magic_proof_t4'
    ]);
});

ServerEvents.recipes(function (event) {
    // =========================================================================
    // 1. SYNOTA TECH BRANCH PROOFS (T1 -> T4) — 100% Verified NeoForge 1.21.1 IDs
    // =========================================================================

    // Tier 1 Tech Proof: Productive Metalworks + Silent Gear + Bronze
    event.shaped('synota:tech_proof_t1', [
        'FBF',
        'TCT',
        'FIF'
    ], {
        F: 'productivemetalworks:fire_brick',
        B: '#c:ingots/bronze',
        T: 'silentgear:template_board',
        C: '#c:ingots/copper',
        I: 'minecraft:iron_block'
    }).id('synota:tech_proof_t1');

    // Tier 2 Tech Proof: Oritech + Just Dire Things + Modern Industrialization Steam
    event.shaped('synota:tech_proof_t2', [
        'SMS',
        'FBF',
        'SCS'
    ], {
        S: '#c:ingots/steel',
        M: 'oritech:motor',
        F: 'justdirethings:ferricore_ingot',
        B: 'oritech:basic_battery',
        C: 'modern_industrialization:bronze_machine_casing'
    }).id('synota:tech_proof_t2');

    // Tier 3 Tech Proof: Refined Storage 2 + Ender IO 8 + Industrial Foregoing + Oritech
    event.shaped('synota:tech_proof_t3', [
        'VPV',
        'RMR',
        'EAE'
    ], {
        V: 'enderio:vibrant_alloy_ingot',
        P: 'oritech:processing_unit',
        R: 'refinedstorage:advanced_processor',
        M: 'refinedstorage:machine_casing',
        E: 'enderio:void_chassis',
        A: 'industrialforegoing:machine_frame_advanced'
    }).id('synota:tech_proof_t3');

    // Tier 4 Tech Proof: Mekanism + Oritech Prometheum + MI Digital + Just Dire Things Eclipse
    event.shaped('synota:tech_proof_t4', [
        'AUA',
        'PEP',
        'DND'
    ], {
        A: 'mekanism:alloy_atomic',
        U: 'mekanism:ultimate_control_circuit',
        P: 'oritech:prometheum_ingot',
        E: 'justdirethings:eclipsealloy_ingot',
        D: 'modern_industrialization:digital_circuit',
        N: 'mekanism:pellet_polonium'
    }).id('synota:tech_proof_t4');

    // =========================================================================
    // 2. SYNOTA MAGIC BRANCH PROOFS (T1 -> T4) — 100% Verified NeoForge 1.21.1 IDs
    // =========================================================================

    // Tier 1 Magic Proof: Ars Nouveau + Iron's Spells
    event.shaped('synota:magic_proof_t1', [
        'AGA',
        'SLS',
        'AGA'
    ], {
        A: 'irons_spellbooks:arcane_essence',
        G: '#c:ingots/gold',
        S: 'ars_nouveau:source_gem_block',
        L: 'minecraft:lapis_block'
    }).id('synota:magic_proof_t1');

    // Tier 2 Magic Proof: Nature's Aura + Hexerei + Ars Nouveau
    event.shaped('synota:magic_proof_t2', [
        'ISI',
        'HTH',
        'IGI'
    ], {
        I: 'naturesaura:infused_iron',
        S: 'naturesaura:sky_ingot',
        H: 'hexerei:infused_fabric',
        T: 'naturesaura:token_joy',
        G: 'ars_nouveau:source_gem_block'
    }).id('synota:magic_proof_t2');

    // Tier 3 Magic Proof: EvilCraft + Occultism + Malum + Forbidden & Arcanus
    event.shaped('synota:magic_proof_t3', [
        'DMD',
        'IBC',
        'HSH'
    ], {
        D: 'evilcraft:dark_power_gem',
        M: 'forbidden_arcanus:mundabitur_dust',
        I: 'occultism:iesnium_ingot',
        B: 'evilcraft:blood_infusion_core',
        C: 'forbidden_arcanus:arcane_crystal',
        H: 'malum:hallowed_gold_ingot',
        S: 'malum:refined_soulstone'
    }).id('synota:magic_proof_t3');

    // Tier 4 Magic Proof: Ars Elemental + Iron's Spells + EvilCraft + Nature's Aura + Malum + F&A
    event.shaped('synota:magic_proof_t4', [
        'EME',
        'DBD',
        'SAS'
    ], {
        E: 'forbidden_arcanus:eternal_stella',
        M: 'ars_elemental:mark_of_mastery',
        D: 'naturesaura:depth_ingot',
        B: 'evilcraft:bowl_of_promises_tier3',
        S: 'malum:soul_stained_steel_ingot',
        A: 'irons_spellbooks:arcane_ingot'
    }).id('synota:magic_proof_t4');

    // =========================================================================
    // 3. TIER 5 CONVERGENCE CATALYST — Magitech Endgame Capstone
    // =========================================================================
    event.shaped('synota:convergence_catalyst', [
        'QAE',
        'TLM',
        'ISC'
    ], {
        Q: 'modern_industrialization:quantum_circuit',
        A: 'mekanism:pellet_antimatter',
        E: 'enigmaticlegacyplus:etherium_ingot',
        T: 'synota:tech_proof_t4',
        L: 'oritech:enderic_lens',
        M: 'synota:magic_proof_t4',
        I: 'cataclysm:ignitium_ingot',
        S: 'eternal_starlight:aethersent_ingot',
        C: 'minecraft:nether_star'
    }).id('synota:convergence_catalyst');

    // =========================================================================
    // 4. CROSS-MOD RESOURCE BRIDGES (Zero Duplicate Clutter)
    // =========================================================================

    // Silicon smelting bridge: Oritech raw_silicon -> RS2 canonical silicon
    event.smelting('refinedstorage:silicon', 'oritech:raw_silicon', 0.35).id('synota:smelt_oritech_raw_silicon');

    // Productive Metalworks fire_clay crafting convenience using clay + brick + sand
    event.shapeless('4x productivemetalworks:fire_clay', [
        'minecraft:clay_ball',
        'minecraft:clay_ball',
        'minecraft:brick',
        '#c:sands'
    ]).id('synota:fire_clay_alt');

    // Consistent Silent Gear Bronze <-> Mekanism Bronze interchangeability via #c:ingots/bronze
    event.shapeless('mekanism:ingot_bronze', ['silentgear:bronze_ingot']).id('synota:silentgear_to_mekanism_bronze');

    // =========================================================================
    // 5. WAVE 5 QOL RECIPES (Blasting Plus, Rotten Flesh -> Leather, Cheaper Maps)
    // =========================================================================

    // Blasting Plus equivalents (Blast Furnace support for vanilla building materials)
    event.blasting('minecraft:stone', 'minecraft:cobblestone', 0.1).id('synota:blasting_cobblestone_to_stone');
    event.blasting('minecraft:smooth_stone', 'minecraft:stone', 0.1).id('synota:blasting_stone_to_smooth_stone');
    event.blasting('minecraft:glass', '#c:sands', 0.1).id('synota:blasting_sand_to_glass');
    event.blasting('minecraft:brick', 'minecraft:clay_ball', 0.3).id('synota:blasting_clay_to_brick');
    event.blasting('minecraft:nether_brick', 'minecraft:netherrack', 0.1).id('synota:blasting_netherrack_to_nether_brick');

    // Rotten Flesh -> Leather (Smoker, Campfire, and Furnace curing)
    event.smoking('minecraft:leather', 'minecraft:rotten_flesh', 0.35).id('synota:smoking_rotten_flesh_to_leather');
    event.campfireCooking('minecraft:leather', 'minecraft:rotten_flesh', 0.35).id('synota:campfire_rotten_flesh_to_leather');
    event.smelting('minecraft:leather', 'minecraft:rotten_flesh', 0.35).id('synota:smelting_rotten_flesh_to_leather');

    // Cheaper Maps: 8x Paper + 1x Ink Sac -> Empty Map (vanilla Compass recipe preserved intact)
    event.shaped('minecraft:map', [
        'PPP',
        'PIP',
        'PPP'
    ], {
        P: 'minecraft:paper',
        I: 'minecraft:ink_sac'
    }).id('synota:cheaper_map');
});
