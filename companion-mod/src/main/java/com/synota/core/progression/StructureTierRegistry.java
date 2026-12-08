package com.synota.core.progression;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Canonical Structure-to-Tier registry (Tiers 1..4) covering vanilla 1.21 Trial Chambers,
 * structure mods (totw_modded, structory, structory_towers, dungeons_arise, dungeons_arise_seven_seas,
 * explorify, valhelsia_structures), and major vanilla/YUNG's/modded dungeons — plus live data-driven
 * structure tag overrides ({@code #synota:tier_1} .. {@code #synota:tier_4} in
 * {@code data/synota/tags/worldgen/structure/}).
 *
 * Used by {@link BiomeMobScalingHandler} so hostile mobs spawning inside higher-tier dungeons
 * scale to {@code Math.max(biomeTier, structureTier)} cleanly with zero chunk loading.
 */
public final class StructureTierRegistry {
    public static final TagKey<Structure> TIER_1_STRUCTURES =
            TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("synota", "tier_1"));
    public static final TagKey<Structure> TIER_2_STRUCTURES =
            TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("synota", "tier_2"));
    public static final TagKey<Structure> TIER_3_STRUCTURES =
            TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("synota", "tier_3"));
    public static final TagKey<Structure> TIER_4_STRUCTURES =
            TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("synota", "tier_4"));

    private static final Map<String, Integer> STRUCTURE_TIERS = new LinkedHashMap<>();

    private static volatile Registry<Structure> cachedRegistry = null;
    private static volatile Map<Structure, Integer> cachedStructureMap = null;

    static {
        // =====================================================================
        // TIER 1 — Frontier
        // =====================================================================
        // Towers of the Wild Modded
        reg(1,
                "totw_modded:regular",
                "totw_modded:desert",
                "totw_modded:ice",
                "totw_modded:derelict",
                "totw_modded:derelict_grass",
                "totw_modded:jungle",
                "totw_modded:badlands",
                "totw_modded:ocean",
                "totw_modded:ocean_warm"
        );
        // Structory
        reg(1,
                "structory:abandoned_camp",
                "structory:abandoned_chapel",
                "structory:boat",
                "structory:firetower",
                "structory:graveyard",
                "structory:outcast_villager_desert",
                "structory:outcast_villager_grassy",
                "structory:ruin_grassy",
                "structory:swamp_ruin",
                "structory:taiga_ruin_surface",
                "structory:jungle_ruin",
                "structory:dense_forest_ruin"
        );
        // Structory: Towers
        reg(1,
                "structory_towers:farmer_outpost",
                "structory_towers:foraging_outpost",
                "structory_towers:small_firetower",
                "structory_towers:nomad_outpost",
                "structory_towers:taiga_outpost"
        );
        // When Dungeons Arise
        reg(1,
                "dungeons_arise:fishing_hut",
                "dungeons_arise:wishing_well",
                "dungeons_arise:small_prairie_house",
                "dungeons_arise:merchant_campsite",
                "dungeons_arise:small_blimp",
                "dungeons_arise:greenwood_pub",
                "dungeons_arise:jungle_tree_house"
        );
        // When Dungeons Arise: Seven Seas
        reg(1,
                "dungeons_arise_seven_seas:small_yacht"
        );
        // Explorify
        reg(1,
                "explorify:campsite",
                "explorify:farmstead",
                "explorify:guide_post_cold",
                "explorify:guide_post_warm",
                "explorify:mangrove_hut",
                "explorify:supply_cache/birch",
                "explorify:supply_cache/dark",
                "explorify:supply_cache/desert",
                "explorify:supply_cache/forest",
                "explorify:supply_cache/jungle",
                "explorify:supply_cache/mangrove",
                "explorify:supply_cache/taiga",
                "explorify:tavern",
                "explorify:desert_shrine",
                "explorify:ruins"
        );
        // Valhelsia Structures
        reg(1,
                "valhelsia_structures:big_tree",
                "valhelsia_structures:desert_house",
                "valhelsia_structures:player_house",
                "valhelsia_structures:spawner_room",
                "valhelsia_structures:tower_ruin"
        );
        // Existing & Wave 6 Tier 1 Dungeons, Outposts & Boss Lairs
        reg(1,
                "minecraft:monument",
                "betteroceanmonuments:ocean_monument",
                "minecraft:mansion",
                "nova_structures:undead_crypt",
                "nova_structures:witch_villa",
                "nova_structures:ruin_town",
                "nova_structures:badlands_miner_outpost",
                "nova_structures:bunker",
                "nova_structures:creeping_crypt",
                "nova_structures:deepslate_camp",
                "nova_structures:desert_ruins",
                "nova_structures:firewatch_tower_birch",
                "nova_structures:firewatch_tower_cherry",
                "nova_structures:firewatch_tower_dark_oak",
                "nova_structures:firewatch_tower_forest",
                "nova_structures:firewatch_tower_jungle",
                "nova_structures:firewatch_tower_mangrove",
                "nova_structures:firewatch_tower_savanna",
                "nova_structures:firewatch_tower_swamp",
                "nova_structures:firewatch_tower_taiga",
                "nova_structures:illager_camp",
                "nova_structures:jungle_ruins",
                "nova_structures:mangrove_witch_hut",
                "nova_structures:remnant_bee_keeper",
                "nova_structures:remnant_big_remnant",
                "nova_structures:remnant_big_remnant_2",
                "nova_structures:remnant_big_remnant_3",
                "nova_structures:remnant_birch_graveyard",
                "nova_structures:remnant_bunny_base",
                "nova_structures:remnant_desert_remnant",
                "nova_structures:remnant_forest_smith",
                "nova_structures:remnant_frog_ranch",
                "nova_structures:remnant_graveyard",
                "nova_structures:remnant_medium_remnant",
                "nova_structures:remnant_medium_remnant_2",
                "nova_structures:remnant_miner_hut",
                "nova_structures:remnant_mud_brick_constructor",
                "nova_structures:remnant_ominous_shop",
                "nova_structures:remnant_ruin_farmer",
                "nova_structures:remnant_ruin_smith",
                "nova_structures:remnant_sawmill",
                "nova_structures:remnant_school_remnant",
                "nova_structures:remnant_taiga_castle",
                "nova_structures:remnant_woodland_hud",
                "nova_structures:remnant_zombie_horse_ranch",
                "nova_structures:shrine_combat_tier_1",
                "nova_structures:shrine_combat_tier_2",
                "nova_structures:tavern_acacia",
                "nova_structures:tavern_birch",
                "nova_structures:tavern_cherry",
                "nova_structures:tavern_dark_oak",
                "nova_structures:tavern_desert",
                "nova_structures:tavern_jungle",
                "nova_structures:tavern_mangrove",
                "nova_structures:tavern_oak",
                "nova_structures:tavern_snowy",
                "nova_structures:tavern_spruce",
                "nova_structures:tavern_swamp",
                "nova_structures:underground_house",
                "nova_structures:wild_ruin",
                "mowziesmobs:wrought_chamber",
                "hexerei:dark_coven",
                "hexerei:nature_coven",
                "hexerei:owl_post_office",
                "hexerei:witch_hut",
                "ars_elemental:starbuncle_shrine",
                "ars_nouveau:guardian_wilden_den",
                "ars_nouveau:hunter_wilden_den",
                "ars_nouveau:stalker_wilden_den",
                "betterdeserttemples:desert_temple",
                "betterdungeons:skeleton_dungeon",
                "betterdungeons:small_dungeon",
                "betterdungeons:spider_dungeon",
                "betterdungeons:zombie_dungeon",
                "betterjungletemples:jungle_temple",
                "betterwitchhuts:witch_circle",
                "betterwitchhuts:witch_hut",
                "biomeswevegone:abandoned_prairie_house",
                "biomeswevegone:aspen_manor_1",
                "biomeswevegone:aspen_manor_2",
                "biomeswevegone:bog_trial",
                "biomeswevegone:prairie_house",
                "born_in_chaos_v1:clown_caravan_plains",
                "born_in_chaos_v1:clown_caravan_savanna",
                "born_in_chaos_v1:clown_caravan_taiga",
                "born_in_chaos_v1:farm",
                "born_in_chaos_v1:mound_of_hounds",
                "born_in_chaos_v1:observation_tower_forest",
                "born_in_chaos_v1:observation_tower_plains",
                "born_in_chaos_v1:grave_2003wise",
                "born_in_chaos_v1:grave_2_dling",
                "born_in_chaos_v1:grave_d_4rk_devil_x",
                "born_in_chaos_v1:grave_darktitan",
                "born_in_chaos_v1:grave_derivas",
                "born_in_chaos_v1:grave_euthymia",
                "born_in_chaos_v1:grave_feral",
                "born_in_chaos_v1:grave_fubuki_banzai",
                "born_in_chaos_v1:grave_memesus",
                "born_in_chaos_v1:grave_mike_and_rory",
                "born_in_chaos_v1:grave_nino_4416",
                "born_in_chaos_v1:grave_orion",
                "born_in_chaos_v1:grave_petasi",
                "born_in_chaos_v1:grave_plug",
                "born_in_chaos_v1:grave_rotborne",
                "born_in_chaos_v1:grave_somfunambulist",
                "born_in_chaos_v1:grave_tem_187",
                "born_in_chaos_v1:grave_the_gentleman_frog",
                "born_in_chaos_v1:gravecarrionexe",
                "caverns_and_chasms:forge",
                "caverns_and_chasms:tin_monolith",
                "irons_spellbooks:evoker_fort",
                "irons_spellbooks:pyromancer_tower",
                "irons_spellbooks:mangrove_hut",
                "bosses_of_mass_destruction:void_blossom",
                "ars_additions:arcane_library",
                "scguns:trench",
                "scguns:osgood_lab_outpost",
                "supplementaries:galleon",
                "terralith:desert_outpost",
                "terralith:glacial_hut",
                "terralith:rubble_desert",
                "terralith:rubble_forest",
                "terralith:rubble_jungle",
                "terralith:rubble_mesa",
                "terralith:rubble_mountain",
                "terralith:rubble_taiga",
                "terralith:underground/giant_bee_hive",
                "terralith:underground/mining_outpost",
                "terralith:underground/oak_cabin",
                "terralith:underground/old_refinery",
                "terralith:underground/witch_hut",
                "terralith:underground_cabin",
                "terralith:valley_lodge",
                "terralith:witch_hut"
        );

        // =====================================================================
        // TIER 2 — Sky & Steel
        // =====================================================================
        // Towers of the Wild Modded
        reg(2,
                "totw_modded:aether"
        );
        // Structory
        reg(2,
                "structory:old_manor",
                "structory:northern_ruin",
                "structory:taiga_ruin_underground"
        );
        // Structory: Towers
        reg(2,
                "structory_towers:ancient_temple",
                "structory_towers:engineer_tower",
                "structory_towers:great_toadstool",
                "structory_towers:lighthouse",
                "structory_towers:mirage_outpost",
                "structory_towers:ocean_pillar",
                "structory_towers:overgrown_mangrove",
                "structory_towers:pillager_lookout",
                "structory_towers:quarter_outpost",
                "structory_towers:sacred_relic_temple",
                "structory_towers:wizard_tower"
        );
        // When Dungeons Arise
        reg(2,
                "dungeons_arise:abandoned_temple",
                "dungeons_arise:bandit_village",
                "dungeons_arise:bathhouse",
                "dungeons_arise:giant_mushroom",
                "dungeons_arise:illager_campsite",
                "dungeons_arise:illager_corsair",
                "dungeons_arise:illager_fort",
                "dungeons_arise:illager_galley",
                "dungeons_arise:illager_windmill",
                "dungeons_arise:infested_temple",
                "dungeons_arise:kisegi_sanctuary",
                "dungeons_arise:lighthouse",
                "dungeons_arise:mining_complex",
                "dungeons_arise:mushroom_house",
                "dungeons_arise:mushroom_village",
                "dungeons_arise:thornborn_towers",
                "dungeons_arise:undead_pirate_ship"
        );
        // When Dungeons Arise: Seven Seas
        reg(2,
                "dungeons_arise_seven_seas:corsair_corvette",
                "dungeons_arise_seven_seas:pirate_junk",
                "dungeons_arise_seven_seas:victory_frigate"
        );
        // Explorify
        reg(2,
                "explorify:badlands_pyramid",
                "explorify:dark_forest_settlement",
                "explorify:mausoleum",
                "explorify:watchtower/plains",
                "explorify:watchtower/savanna",
                "explorify:watchtower/taiga"
        );
        // Valhelsia Structures
        reg(2,
                "valhelsia_structures:castle",
                "valhelsia_structures:castle_ruin",
                "valhelsia_structures:deep_spawner_room",
                "valhelsia_structures:forge",
                "valhelsia_structures:spawner_dungeon",
                "valhelsia_structures:witch_hut"
        );
        // Existing & Wave 6 Tier 2 Dungeons & Boss Lairs (including Vanilla 1.21 Trial Chambers, Deep Aether & Outposts)
        reg(2,
                "minecraft:trial_chambers",
                "notenoughtrials:vertical_trial_chambers",
                "aether:bronze_dungeon",
                "aether:silver_dungeon",
                "aether:gold_dungeon",
                "deep_aether:brass_dungeon",
                "deep_aether:altar_camp",
                "deep_aether:campfire",
                "deep_aether:combiner_corridor",
                "nova_structures:illager_manor",
                "nova_structures:stray_fort",
                "nova_structures:donjon",
                "nova_structures:conduit_ruin",
                "nova_structures:illager_hideout",
                "nova_structures:lone_citadel",
                "nova_structures:shrine_combat_tier_3",
                "nova_structures:shrine_tower",
                "nova_structures:toxic_lair",
                "nova_structures:trident_trial_monument",
                "bosses_of_mass_destruction:lich_tower",
                "block_factorys_bosses:yeti_hideout",
                "block_factorys_bosses:sandworm_nest",
                "born_in_chaos_v1:dark_tower_forest",
                "born_in_chaos_v1:dark_tower_plain",
                "born_in_chaos_v1:dark_tower_taiga",
                "born_in_chaos_v1:infernal_pumpkin",
                "cataclysm:abandoned_spire",
                "cataclysm:abandoned_temple",
                "cataclysm:amethyst_nest",
                "cataclysm:desert_site",
                "cataclysm:desert_temple",
                "caverns_and_chasms:vault",
                "enigmaticlegacyplus:spellstone_hut",
                "eternal_starlight:portal_ruins_cold",
                "eternal_starlight:portal_ruins_common",
                "eternal_starlight:portal_ruins_desert",
                "eternal_starlight:portal_ruins_forest",
                "eternal_starlight:portal_ruins_jungle",
                "irons_spellbooks:catacombs",
                "irons_spellbooks:ice_spider_den",
                "irons_spellbooks:impaled_icebreaker",
                "irons_spellbooks:mountain_tower",
                "mowziesmobs:frostmaw_spawn",
                "mowziesmobs:umvuthana_grove",
                "mowziesmobs:monastery",
                "hexerei:baba_yaga_hut",
                "ars_additions:nexus_tower",
                "scguns:cog_chambers",
                "scguns:osgood_lab",
                "scguns:asgharian_tower",
                "terralith:mage_complex",
                "terralith:mage_tower",
                "terralith:mage_tower_autumn",
                "terralith:mage_tower_spring",
                "terralith:mage_tower_summer",
                "terralith:mage_tower_winter",
                "terralith:spire",
                "terralith:underground/frosted_dungeon",
                "terralith:underground/sunken_tower",
                "hybrid_aquatic:whale_fall"
        );

        // =====================================================================
        // TIER 3 — Scorched Depths
        // =====================================================================
        // Towers of the Wild Modded
        reg(3,
                "totw_modded:nether"
        );
        // Structory: Towers
        reg(3,
                "structory_towers:nether/fortress_tower",
                "structory_towers:nether/strange_outpost",
                "structory_towers:nether/warped_outpost",
                "structory_towers:warped_greatsword"
        );
        // When Dungeons Arise
        reg(3,
                "dungeons_arise:bandit_towers",
                "dungeons_arise:ceryneian_hind",
                "dungeons_arise:coliseum",
                "dungeons_arise:foundry",
                "dungeons_arise:keep_kayra",
                "dungeons_arise:mechanical_nest",
                "dungeons_arise:mining_system",
                "dungeons_arise:monastery",
                "dungeons_arise:mushroom_mines",
                "dungeons_arise:plague_asylum",
                "dungeons_arise:scorched_mines",
                "dungeons_arise:shiraz_palace",
                "dungeons_arise:typhon",
                "dungeons_arise:heavenly_rider",
                "dungeons_arise:heavenly_challenger",
                "dungeons_arise:heavenly_conqueror"
        );
        // When Dungeons Arise: Seven Seas
        reg(3,
                "dungeons_arise_seven_seas:unicorn_galleon"
        );
        // Explorify
        reg(3,
                "explorify:black_spiral"
        );
        // Existing & Wave 6 Tier 3 Dungeons, Nether Sanctums & Eternal Starlight Landmarks
        reg(3,
                "minecraft:ancient_city",
                "minecraft:fortress",
                "betterfortresses:fortress",
                "betterdungeons:small_nether_dungeon",
                "minecraft:bastion_remnant",
                "incendium:forbidden_castle",
                "incendium:sanctum",
                "incendium:infernal_altar",
                "incendium:pipeline",
                "incendium:nether_reactor",
                "incendium:abandoned_tower",
                "incendium:quartz_kitchen",
                "incendium:ruined_lab",
                "nova_structures:hamlet",
                "nova_structures:nether_keep",
                "nova_structures:nether_port",
                "nova_structures:nether_skeleton_tower_crimson",
                "nova_structures:nether_skeleton_tower_soul",
                "nova_structures:nether_skeleton_tower_warped",
                "nova_structures:nether_skeleton_tower_waste",
                "nova_structures:piglin_camp",
                "nova_structures:piglin_donjon",
                "nova_structures:piglin_outstation",
                "nova_structures:skeleton_camp_crimson",
                "nova_structures:skeleton_camp_soul",
                "nova_structures:skeleton_camp_warped",
                "nova_structures:skeleton_camp_waste",
                "nova_structures:shrine_combat_tier_4",
                "nova_structures:shrine_combat_tier_5",
                "evilcraft:dark_temple",
                "cataclysm:soul_black_smith",
                "cataclysm:burning_arena",
                "block_factorys_bosses:kraken_ship",
                "block_factorys_bosses:dragon_tower",
                "bosses_of_mass_destruction:gauntlet_arena",
                "irons_spellbooks:citadel",
                "irons_spellbooks:ancient_battleground",
                "eternal_starlight:cursed_garden",
                "eternal_starlight:golem_forge",
                "eternal_starlight:stranghoul_den",
                "scguns:asgharian_citadel"
        );

        // =====================================================================
        // TIER 4 — Void & Mastery
        // =====================================================================
        // Towers of the Wild Modded
        reg(4,
                "totw_modded:end"
        );
        // Structory: Towers
        reg(4,
                "structory_towers:end/end_tower"
        );
        // When Dungeons Arise (End Dimension)
        reg(4,
                "dungeons_arise:aviary"
        );
        // Explorify
        reg(4,
                "explorify:end_shipwreck"
        );
        // Existing & Wave 6 Tier 4 End Dungeons, Nullscape & Apex Citadels
        reg(4,
                "minecraft:stronghold",
                "betterstrongholds:stronghold",
                "minecraft:end_city",
                "nullscape:dragon_skeleton",
                "nullscape:rift",
                "nova_structures:end_castle",
                "nova_structures:end_lighthouse",
                "nova_structures:end_ship",
                "cataclysm:ruined_citadel",
                "cataclysm:ancient_factory",
                "cataclysm:sunken_city",
                "cataclysm:cursed_pyramid",
                "cataclysm:frosted_prison",
                "cataclysm:acropolis",
                "block_factorys_bosses:underworld_arena",
                "bosses_of_mass_destruction:obsidilith_arena"
        );
    }

    private StructureTierRegistry() {}

    private static void reg(int tier, String... ids) {
        for (String id : ids) {
            STRUCTURE_TIERS.put(id, tier);
        }
    }

    public static int getTierForId(ResourceLocation id) {
        if (id == null) return 0;
        return STRUCTURE_TIERS.getOrDefault(id.toString(), 0);
    }

    /**
     * Resolves a structure's tier from both the curated registry AND live datapack tags
     * ({@code #synota:tier_1}..{@code #synota:tier_4}).
     */
    public static int getTierForStructure(ServerLevel level, Structure structure, ResourceLocation id) {
        if (level != null && structure != null) {
            Integer cached = resolveStructureCache(level).get(structure);
            if (cached != null && cached > 0) {
                return cached;
            }
        }
        return getTierForId(id);
    }

    public static void clearCache() {
        cachedRegistry = null;
        cachedStructureMap = null;
    }

    /**
     * Returns the highest registered Synota Tier (1..4) of any structure whose actual pieces
     * contain {@code pos}, or {@code 0} if none match. Strictly non-chunk-loading and safe during
     * entity spawn / chunk promotion.
     */
    public static int getHighestStructureTierAt(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) return 0;
        if (!level.isLoaded(pos)) return 0;

        try {
            StructureManager sm = level.structureManager();
            Map<Structure, LongSet> all = sm.getAllStructuresAt(pos);
            if (all == null || all.isEmpty()) return 0;

            Map<Structure, Integer> tierByStructure = resolveStructureCache(level);
            int bestTier = 0;

            for (Map.Entry<Structure, LongSet> entry : all.entrySet()) {
                Structure structure = entry.getKey();
                Integer mappedTier = tierByStructure.get(structure);
                if (mappedTier == null || mappedTier <= bestTier) continue;

                // Ensure all start chunks referenced by this structure are already loaded so
                // getStructureWithPieceAt never triggers a synchronous neighboring chunk load!
                LongSet startChunks = entry.getValue();
                if (startChunks == null || startChunks.isEmpty() || !areAllStartChunksLoaded(level, startChunks)) {
                    continue;
                }

                StructureStart start = sm.getStructureWithPieceAt(pos, structure);
                if (start != null && start.isValid()) {
                    bestTier = mappedTier;
                    if (bestTier >= 4) {
                        return bestTier;
                    }
                }
            }
            return bestTier;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static boolean areAllStartChunksLoaded(ServerLevel level, LongSet startChunks) {
        LongIterator it = startChunks.iterator();
        while (it.hasNext()) {
            long packed = it.nextLong();
            if (!level.hasChunk(ChunkPos.getX(packed), ChunkPos.getZ(packed))) {
                return false;
            }
        }
        return true;
    }

    private static Map<Structure, Integer> resolveStructureCache(ServerLevel level) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        if (cachedRegistry == registry && cachedStructureMap != null) {
            return cachedStructureMap;
        }
        Map<Structure, Integer> built = new IdentityHashMap<>();
        for (Map.Entry<String, Integer> entry : STRUCTURE_TIERS.entrySet()) {
            ResourceLocation rl = ResourceLocation.tryParse(entry.getKey());
            if (rl == null) continue;
            Structure s = registry.get(rl);
            if (s != null) {
                built.put(s, entry.getValue());
            }
        }
        // Merge data-driven structure tier tags (#synota:tier_1 .. #synota:tier_4) so datapacks/KubeJS can extend/override tiers cleanly
        applyTagTier(registry, built, TIER_1_STRUCTURES, 1);
        applyTagTier(registry, built, TIER_2_STRUCTURES, 2);
        applyTagTier(registry, built, TIER_3_STRUCTURES, 3);
        applyTagTier(registry, built, TIER_4_STRUCTURES, 4);
        cachedRegistry = registry;
        cachedStructureMap = built;
        return built;
    }

    private static void applyTagTier(Registry<Structure> registry, Map<Structure, Integer> target, TagKey<Structure> tag, int tier) {
        registry.getTag(tag).ifPresent(holderSet -> {
            for (Holder<Structure> holder : holderSet) {
                if (holder.isBound()) {
                    target.merge(holder.value(), tier, Math::max);
                }
            }
        });
    }
}
