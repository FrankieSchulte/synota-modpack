// ScrubNub Synota's Suite — Bosses' Rise, Eternal Starlight & Weapons of Miracles Loot Integration
// NeoForge 1.21.1 / KubeJS 2101.7 / LootJS 3.7 (uses LootJS.lootTables & 1.21.1 Data Components)
// Strict Rhino var-only discipline.

LootJS.lootTables(function (event) {
    // Guaranteed Weapons of Miracles skillbook drops on flagship progression bosses
    // Uses verified 1.21.1 Epic Fight Data Component `epicfight:skill` and verified WoM 2.0.178 skill IDs
    var bossSkillBooks = [
        { entity: 'block_factorys_bosses:yeti', skill: 'wom:precise_roll' },
        { entity: 'block_factorys_bosses:sandworm', skill: 'wom:shadow_step' },
        { entity: 'block_factorys_bosses:kraken', skill: 'wom:aqua_maneuvre' },
        { entity: 'block_factorys_bosses:underworld_knight', skill: 'wom:vengeful_parry' },
        { entity: 'block_factorys_bosses:infernal_dragon', skill: 'wom:demonic_ascension' },
        { entity: 'eternal_starlight:the_gatekeeper', skill: 'wom:counter_attack' },
        { entity: 'eternal_starlight:starlight_golem', skill: 'wom:perfect_bulwark' },
        { entity: 'eternal_starlight:lunar_monstrosity', skill: 'wom:lunar_eclipse' },
        { entity: 'cataclysm:scylla', skill: 'wom:charybdis' }
    ];

    for (var i = 0; i < bossSkillBooks.length; i++) {
        var entry = bossSkillBooks[i];
        var table = event.getEntityTable(entry.entity);
        if (table) {
            var bookItem = Item.of('epicfight:skillbook[epicfight:skill="' + entry.skill + '"]');
            table.createPool(function (pool) {
                pool.addEntry(LootEntry.of(bookItem));
            });
        }
    }
});
