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
    // 0. TIER 0-2 PROGRESSION & PRE-NETHER/PRE-DIAMOND BRIDGE RECIPES
    //    (Eliminates every survival softlock without breaking tier gates!)
    // =========================================================================

    // P0 FIX: Tier 0 Guild Initiation Seal (Copper, Flint, Paper, Leather, Hearty Meal)
    event.shaped('synota:guild_initiation_seal', [
        'CFC',
        'PMP',
        'CLC'
    ], {
        C: '#c:ingots/copper',
        F: 'minecraft:flint',
        P: 'minecraft:paper',
        M: '#synota:hearty_meals',
        L: 'minecraft:leather'
    }).id('synota:guild_initiation_seal');

    // P0 FIX: Tier 0 Copper Cooking Pot (matches Tier 0 Homestead quest without requiring Tier 1 Iron!)
    event.shaped('farmersdelight:cooking_pot', [
        'BSB',
        'CWC',
        'CCC'
    ], {
        B: 'minecraft:brick',
        S: 'minecraft:wooden_shovel',
        C: '#c:ingots/copper',
        W: 'minecraft:bowl'
    }).id('synota:copper_cooking_pot');

    // Tier 0 Chipped Carpenter's Table (wooden axe + copper so optional T0 quest works before T1 Iron Axe)
    event.shaped('chipped:carpenters_table', [
        '  A',
        'PPP',
        'LCL'
    ], {
        A: 'minecraft:wooden_axe',
        P: '#minecraft:planks',
        L: '#minecraft:logs',
        C: '#c:ingots/copper'
    }).id('synota:t0_carpenters_table');

    // P0 FIX: Tier 1 Pre-Diamond Magic I Stations (Ars Enchanting Apparatus, Iron's Arcane Anvil, Hexerei Pestle)
    event.shaped('ars_nouveau:enchanting_apparatus', [
        'GIG',
        'ISI',
        'GIG'
    ], {
        G: '#c:ingots/gold',
        I: '#c:ingots/iron',
        S: 'ars_nouveau:source_gem_block'
    }).id('synota:t1_enchanting_apparatus_bridge');

    event.shaped('irons_spellbooks:arcane_anvil', [
        'AAA',
        ' I ',
        'SSS'
    ], {
        A: 'irons_spellbooks:arcane_essence',
        I: '#c:ingots/iron',
        S: 'minecraft:polished_deepslate'
    }).id('synota:t1_arcane_anvil_bridge');

    event.shaped('hexerei:pestle_and_mortar', [
        'F F',
        'S S',
        'SSS'
    ], {
        F: 'minecraft:flint',
        S: 'minecraft:smooth_stone'
    }).id('synota:t1_hexerei_pestle_bridge');

    // P0 FIX: Tier 2 Pre-Nether Bridge Recipes (Apprentice Book, JDT Goo T2, Nature's Aura Offering Table / Calling Spirit, Powah Rod Starter)
    event.shaped('ars_nouveau:apprentice_spell_book', [
        'GAG',
        'BNB',
        'GSG'
    ], {
        G: '#c:ingots/gold',
        A: 'minecraft:amethyst_shard',
        B: 'aether:zanite_gemstone',
        N: 'ars_nouveau:novice_spell_book',
        S: 'ars_nouveau:source_gem_block'
    }).id('synota:t2_apprentice_spell_book_bridge');

    event.shaped('justdirethings:gooblock_tier2', [
        'RZR',
        'AGA',
        'RZR'
    ], {
        R: 'minecraft:redstone',
        Z: 'aether:zanite_gemstone',
        A: 'aether:ambrosium_shard',
        G: 'justdirethings:gooblock_tier1'
    }).id('synota:t2_gooblock_tier2_bridge');

    event.shaped('naturesaura:offering_table', [
        'SIS',
        'LAL',
        'LLL'
    ], {
        S: 'naturesaura:infused_iron',
        I: 'aether:zanite_gemstone',
        L: '#minecraft:logs',
        A: 'naturesaura:token_joy'
    }).id('synota:t2_offering_table_bridge');

    event.shapeless('4x naturesaura:calling_spirit', [
        'naturesaura:infused_iron',
        'naturesaura:gold_leaf',
        'aether:ambrosium_shard',
        'minecraft:amethyst_shard'
    ]).id('synota:t2_calling_spirit_bridge');

    event.shaped('powah:energizing_rod_starter', [
        ' A ',
        'DCD',
        ' B '
    ], {
        A: 'minecraft:amethyst_shard',
        D: 'powah:dielectric_paste',
        C: 'powah:capacitor_basic_tiny',
        B: 'powah:dielectric_casing'
    }).id('synota:t2_powah_energizing_rod_starter_bridge');

    // P0 ANTI-SKIP: Remove Productive Metalworks Tier-1 Foundry alloy bypasses (Uru Metal, Steel, T3/T4 alloys)
    // Steel belongs in Tier 2 (Oritech / MI Blast Furnace); Refined Obsidian/Glowstone/Enderium/Uru belong in T4+!
    var removedFoundryRecipes = [
        'productivemetalworks:alloying/molten_uru_metal',
        'productivemetalworks:alloying/atm/molten_uru_metal',
        'sgearmetalworks:pbees/uru_metal_bee',
        'productivemetalworks:alloying/molten_steel',
        'productivemetalworks:alloying/molten_signalum',
        'productivemetalworks:alloying/molten_lumium',
        'productivemetalworks:alloying/molten_enderium',
        'productivemetalworks:alloying/molten_refined_obsidian',
        'productivemetalworks:alloying/molten_refined_glowstone',
        'productivemetalworks:alloying/molten_tyrian_steel',
        'productivemetalworks:alloying/molten_azure_electrum'
    ];
    for (var rf = 0; rf < removedFoundryRecipes.length; rf++) {
        event.remove({ id: removedFoundryRecipes[rf] });
    }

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

    // =========================================================================
    // 6. TOM'S SIMPLE STORAGE MOD — TIER 1 ACCESSIBLE LINKED-CHEST RECIPES
    //    Removes Tier 2 Diamond & Tier 3 Nether Quartz/Glowstone bottlenecks
    //    so players can link base chests into a unified terminal in Tier 1.
    //    (Advanced Wireless Terminal keeps its vanilla Netherite smithing recipe.)
    // =========================================================================
    event.remove({ id: 'toms_storage:inventory_connector' });
    event.shaped('toms_storage:inventory_connector', [
        'PCP',
        'IRI',
        'PLP'
    ], {
        P: '#minecraft:planks',
        C: '#c:chests',
        I: '#c:ingots/iron',
        R: 'minecraft:repeater',
        L: '#c:gems/lapis'
    }).id('synota:toms_storage_inventory_connector');

    event.remove({ id: 'toms_storage:storage_terminal' });
    event.shaped('toms_storage:storage_terminal', [
        'PCP',
        'RBG',
        'PIP'
    ], {
        P: '#minecraft:planks',
        C: '#c:chests',
        R: 'minecraft:repeater',
        B: '#c:dusts/redstone',
        G: '#c:glass_blocks/colorless',
        I: '#c:ingots/iron'
    }).id('synota:toms_storage_storage_terminal');

    event.remove({ id: 'toms_storage:crafting_terminal' });
    event.shaped('toms_storage:crafting_terminal', [
        ' I ',
        'WTW',
        ' L '
    ], {
        I: '#c:ingots/iron',
        W: 'minecraft:crafting_table',
        T: 'toms_storage:storage_terminal',
        L: '#c:gems/lapis'
    }).id('synota:toms_storage_crafting_terminal');

    event.remove({ id: 'toms_storage:inventory_cable_connector' });
    event.shaped('toms_storage:inventory_cable_connector', [
        ' PC',
        'KRI',
        ' PG'
    ], {
        P: '#minecraft:planks',
        C: '#c:chests',
        K: 'toms_storage:inventory_cable',
        R: '#c:dusts/redstone',
        I: '#c:ingots/iron',
        G: '#c:ingots/copper'
    }).id('synota:toms_storage_inventory_cable_connector');

    event.remove({ id: 'toms_storage:inventory_interface' });
    event.shaped('toms_storage:inventory_interface', [
        'PTP',
        'RCR',
        'PIP'
    ], {
        P: '#minecraft:planks',
        T: '#minecraft:trapdoors',
        R: '#c:dusts/redstone',
        C: '#c:chests',
        I: '#c:ingots/iron'
    }).id('synota:toms_storage_inventory_interface');

    event.remove({ id: 'toms_storage:wireless_terminal' });
    event.shaped('toms_storage:wireless_terminal', [
        'PSP',
        'REG',
        'PIP'
    ], {
        P: '#minecraft:planks',
        S: 'minecraft:spyglass',
        R: 'minecraft:repeater',
        E: '#c:ender_pearls',
        G: '#c:glass_blocks/colorless',
        I: '#c:ingots/iron'
    }).id('synota:toms_storage_wireless_terminal');

    event.remove({ id: 'toms_storage:level_emitter' });
    event.shaped('toms_storage:level_emitter', [
        'PTP',
        'KRP',
        'PIP'
    ], {
        P: '#minecraft:planks',
        T: 'minecraft:redstone_torch',
        K: 'toms_storage:inventory_cable',
        R: 'minecraft:repeater',
        I: '#c:ingots/iron'
    }).id('synota:toms_storage_level_emitter');

    event.remove({ id: 'toms_storage:poly_item_filter' });
    event.shapeless('toms_storage:polymorphic_item_filter', [
        'toms_storage:item_filter',
        'minecraft:repeater',
        '#c:gems/lapis'
    ]).id('synota:toms_storage_poly_item_filter');

    event.remove({ id: 'toms_storage:tag_item_filter' });
    event.shapeless('toms_storage:tag_item_filter', [
        'toms_storage:item_filter',
        'minecraft:repeater',
        'minecraft:name_tag'
    ]).id('synota:toms_storage_tag_item_filter');
});
