package com.synota.core.progression;

import com.synota.core.attachment.SynotaAttachments;
import com.synota.core.config.SynotaConfig;
import com.synota.core.network.ShowBannerPacket;
import com.synota.core.network.SynotaNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Fires one-time Valheim-style discovery banners when a player first enters a major boss citadel
 * or signature adventure landmark across all 5 dimensions (Overworld, The Aether / Deep Aether,
 * The Nether / Incendium, The End / Nullscape, and Eternal Starlight).
 *
 * Includes a deterministic {@link #formatReadableName(ResourceLocation)} fallback so any tiered
 * structure added by datapacks or future mods renders cleanly and raw {@code modid:structure_name}
 * strings can never appear on screen.
 *
 * Persists per-player via NeoForge Data Attachment {@code synota_core:discovered_structures}.
 */
public final class StructureDiscoveryHandler {
    private static final String LEGACY_NBT_DISCOVERED = "synota_core_discovered_structures";
    private static final int CHECK_INTERVAL_TICKS = 40;

    private record LandmarkMeta(String displayName, String regionSubtitle, int recommendedTier) {}

    private static final Map<String, LandmarkMeta> EXACT_LANDMARKS = new LinkedHashMap<>();

    static {
        // =====================================================================
        // DIMENSION 2: The Aether & Deep Aether (Tier II)
        // =====================================================================
        EXACT_LANDMARKS.put("aether:bronze_dungeon", new LandmarkMeta("Bronze Dungeon", "The Aether · Slider's Sanctum", 2));
        EXACT_LANDMARKS.put("aether:silver_dungeon", new LandmarkMeta("Silver Dungeon", "The Aether · Valkyrie Citadel", 2));
        EXACT_LANDMARKS.put("aether:gold_dungeon", new LandmarkMeta("Gold Dungeon", "The Aether · Sun Spirit's Vault", 2));
        EXACT_LANDMARKS.put("deep_aether:brass_dungeon", new LandmarkMeta("Brass Dungeon", "Deep Aether · Eye of the Storm", 2));
        EXACT_LANDMARKS.put("deep_aether:altar_camp", new LandmarkMeta("Altar Encampment", "Deep Aether · Skyroot Camp", 2));
        EXACT_LANDMARKS.put("deep_aether:campfire", new LandmarkMeta("Skyroot Campfire", "Deep Aether · Wayfarer Rest", 2));
        EXACT_LANDMARKS.put("deep_aether:combiner_corridor", new LandmarkMeta("Combiner Corridor", "Deep Aether · Brass Sanctum", 2));

        // =====================================================================
        // DIMENSION 3: The Nether & Incendium (Tier III)
        // =====================================================================
        EXACT_LANDMARKS.put("minecraft:fortress", new LandmarkMeta("Nether Fortress", "The Nether · Scorched Stronghold", 3));
        EXACT_LANDMARKS.put("betterfortresses:fortress", new LandmarkMeta("Nether Fortress", "The Nether · Scorched Stronghold", 3));
        EXACT_LANDMARKS.put("minecraft:bastion_remnant", new LandmarkMeta("Bastion Remnant", "The Nether · Piglin Vault", 3));
        EXACT_LANDMARKS.put("betterdungeons:small_nether_dungeon", new LandmarkMeta("Scorched Crypt", "The Nether · Subterranean Dungeon", 3));
        EXACT_LANDMARKS.put("incendium:forbidden_castle", new LandmarkMeta("Forbidden Castle", "Incendium · Scorched Fortress", 3));
        EXACT_LANDMARKS.put("incendium:sanctum", new LandmarkMeta("Piglin Sanctum", "Incendium · Scorched Bastion", 3));
        EXACT_LANDMARKS.put("incendium:infernal_altar", new LandmarkMeta("Infernal Altar", "Incendium · Cursed Shrine", 3));
        EXACT_LANDMARKS.put("incendium:pipeline", new LandmarkMeta("Nether Pipeline", "Incendium · Industrial Ruins", 3));
        EXACT_LANDMARKS.put("incendium:nether_reactor", new LandmarkMeta("Nether Reactor", "Incendium · Molten Core", 3));
        EXACT_LANDMARKS.put("incendium:abandoned_tower", new LandmarkMeta("Abandoned Quartz Tower", "Incendium · Quartz Flats", 3));
        EXACT_LANDMARKS.put("incendium:quartz_kitchen", new LandmarkMeta("Quartz Kitchen", "Incendium · Piglin Outpost", 3));
        EXACT_LANDMARKS.put("incendium:ruined_lab", new LandmarkMeta("Ruined Laboratory", "Incendium · Withered Forest", 3));
        EXACT_LANDMARKS.put("nova_structures:hamlet", new LandmarkMeta("Piglin Hamlet", "The Nether · Scorched Settlement", 3));
        EXACT_LANDMARKS.put("nova_structures:nether_keep", new LandmarkMeta("Nether Keep", "The Nether · Blazing Fortress", 3));
        EXACT_LANDMARKS.put("nova_structures:nether_port", new LandmarkMeta("Nether Port", "The Nether · Lava Harbor", 3));
        EXACT_LANDMARKS.put("nova_structures:piglin_camp", new LandmarkMeta("Piglin Camp", "The Nether · Warband Outpost", 3));
        EXACT_LANDMARKS.put("nova_structures:piglin_donjon", new LandmarkMeta("Piglin Donjon", "The Nether · Fortified Bastion", 3));
        EXACT_LANDMARKS.put("nova_structures:piglin_outstation", new LandmarkMeta("Piglin Outstation", "The Nether · Frontier Garrison", 3));
        EXACT_LANDMARKS.put("nova_structures:nether_skeleton_tower_crimson", new LandmarkMeta("Crimson Bone Tower", "The Nether · Wither Watchtower", 3));
        EXACT_LANDMARKS.put("nova_structures:nether_skeleton_tower_soul", new LandmarkMeta("Soulfire Bone Tower", "The Nether · Wither Watchtower", 3));
        EXACT_LANDMARKS.put("nova_structures:nether_skeleton_tower_warped", new LandmarkMeta("Warped Bone Tower", "The Nether · Wither Watchtower", 3));
        EXACT_LANDMARKS.put("nova_structures:nether_skeleton_tower_waste", new LandmarkMeta("Wasteland Bone Tower", "The Nether · Wither Watchtower", 3));
        EXACT_LANDMARKS.put("nova_structures:skeleton_camp_crimson", new LandmarkMeta("Crimson Skeleton Camp", "The Nether · Wither Encampment", 3));
        EXACT_LANDMARKS.put("nova_structures:skeleton_camp_soul", new LandmarkMeta("Soulfire Skeleton Camp", "The Nether · Wither Encampment", 3));
        EXACT_LANDMARKS.put("nova_structures:skeleton_camp_warped", new LandmarkMeta("Warped Skeleton Camp", "The Nether · Wither Encampment", 3));
        EXACT_LANDMARKS.put("nova_structures:skeleton_camp_waste", new LandmarkMeta("Wasteland Skeleton Camp", "The Nether · Wither Encampment", 3));

        // =====================================================================
        // DIMENSION 4: The End & Nullscape (Tier IV)
        // =====================================================================
        EXACT_LANDMARKS.put("minecraft:stronghold", new LandmarkMeta("Ancient Stronghold", "Overworld · End Portal Vault", 4));
        EXACT_LANDMARKS.put("betterstrongholds:stronghold", new LandmarkMeta("Ancient Stronghold", "Overworld · End Portal Vault", 4));
        EXACT_LANDMARKS.put("minecraft:end_city", new LandmarkMeta("End City", "The End · The Outer Void", 4));
        EXACT_LANDMARKS.put("nullscape:dragon_skeleton", new LandmarkMeta("Ancient Dragon Skeleton", "Nullscape · Void Remnant", 4));
        EXACT_LANDMARKS.put("nullscape:rift", new LandmarkMeta("Void Rift", "Nullscape · Dimensional Tear", 4));
        EXACT_LANDMARKS.put("nova_structures:end_castle", new LandmarkMeta("End Castle", "The End · Shulker Citadel", 4));
        EXACT_LANDMARKS.put("nova_structures:end_lighthouse", new LandmarkMeta("End Lighthouse", "The End · Astral Beacon", 4));
        EXACT_LANDMARKS.put("nova_structures:end_ship", new LandmarkMeta("Adrift End Ship", "The End · Void Vessel", 4));
        EXACT_LANDMARKS.put("dungeons_arise:aviary", new LandmarkMeta("Skybound Aviary", "The End · Phantom Citadel", 4));

        // =====================================================================
        // DIMENSION 5: Eternal Starlight (Portal Ruins T2 · Starlight T3)
        // =====================================================================
        EXACT_LANDMARKS.put("eternal_starlight:portal_ruins_cold", new LandmarkMeta("Frozen Starlight Portal", "Overworld · Astral Gateway", 2));
        EXACT_LANDMARKS.put("eternal_starlight:portal_ruins_common", new LandmarkMeta("Starlight Portal Ruins", "Overworld · Astral Gateway", 2));
        EXACT_LANDMARKS.put("eternal_starlight:portal_ruins_desert", new LandmarkMeta("Sunscorched Starlight Portal", "Overworld · Astral Gateway", 2));
        EXACT_LANDMARKS.put("eternal_starlight:portal_ruins_forest", new LandmarkMeta("Overgrown Starlight Portal", "Overworld · Astral Gateway", 2));
        EXACT_LANDMARKS.put("eternal_starlight:portal_ruins_jungle", new LandmarkMeta("Verdant Starlight Portal", "Overworld · Astral Gateway", 2));
        EXACT_LANDMARKS.put("eternal_starlight:cursed_garden", new LandmarkMeta("Cursed Garden", "Eternal Starlight · Lunar Monstrosity", 3));
        EXACT_LANDMARKS.put("eternal_starlight:golem_forge", new LandmarkMeta("Golem Forge", "Eternal Starlight · Starlight Golem", 3));
        EXACT_LANDMARKS.put("eternal_starlight:stranghoul_den", new LandmarkMeta("Stranghoul Den", "Eternal Starlight · Starlit Lair", 3));

        // =====================================================================
        // L_Ender's Cataclysm Citadels & Outposts (Tiers II–IV)
        // =====================================================================
        EXACT_LANDMARKS.put("cataclysm:abandoned_spire", new LandmarkMeta("Frostbound Spire", "Cataclysm · Frozen Outpost", 2));
        EXACT_LANDMARKS.put("cataclysm:abandoned_temple", new LandmarkMeta("Frostbound Temple", "Cataclysm · Maledictus Ruins", 2));
        EXACT_LANDMARKS.put("cataclysm:amethyst_nest", new LandmarkMeta("Amethyst Crab Nest", "Cataclysm · Crystal Cavern", 2));
        EXACT_LANDMARKS.put("cataclysm:desert_site", new LandmarkMeta("Ancient Excavation Site", "Cataclysm · Buried Ruins", 2));
        EXACT_LANDMARKS.put("cataclysm:desert_temple", new LandmarkMeta("Sunken Desert Temple", "Cataclysm · Remnant Outpost", 2));
        EXACT_LANDMARKS.put("cataclysm:soul_black_smith", new LandmarkMeta("Soul Blacksmith", "Cataclysm Citadel · Netherite Monstrosity", 3));
        EXACT_LANDMARKS.put("cataclysm:burning_arena", new LandmarkMeta("Burning Arena", "Cataclysm Citadel · Ignis", 3));
        EXACT_LANDMARKS.put("cataclysm:ruined_citadel", new LandmarkMeta("Ruined Citadel", "Cataclysm Citadel · Ender Guardian", 4));
        EXACT_LANDMARKS.put("cataclysm:ancient_factory", new LandmarkMeta("Ancient Factory", "Cataclysm Citadel · The Harbinger", 4));
        EXACT_LANDMARKS.put("cataclysm:sunken_city", new LandmarkMeta("Sunken City", "Cataclysm Citadel · The Leviathan", 4));
        EXACT_LANDMARKS.put("cataclysm:cursed_pyramid", new LandmarkMeta("Cursed Pyramid", "Cataclysm Citadel · Ancient Remnant", 4));
        EXACT_LANDMARKS.put("cataclysm:frosted_prison", new LandmarkMeta("Frosted Prison", "Cataclysm Citadel · Maledictus", 4));
        EXACT_LANDMARKS.put("cataclysm:acropolis", new LandmarkMeta("Sunken Acropolis", "Cataclysm Citadel · Scylla", 4));

        // =====================================================================
        // Mowzie's Mobs, Bosses' Rise & Bosses of Mass Destruction (Tiers I–IV)
        // =====================================================================
        EXACT_LANDMARKS.put("mowziesmobs:wrought_chamber", new LandmarkMeta("Wrought Chamber", "Frontier Boss Lair · Ferrous Wroughtnaut", 1));
        EXACT_LANDMARKS.put("mowziesmobs:frostmaw_spawn", new LandmarkMeta("Frostmaw's Den", "Frozen Boss Lair · Frostmaw", 2));
        EXACT_LANDMARKS.put("mowziesmobs:umvuthana_grove", new LandmarkMeta("Umvuthana Grove", "Frontier Boss Lair · Umvuthi's Domain", 2));
        EXACT_LANDMARKS.put("mowziesmobs:monastery", new LandmarkMeta("Sculptor's Monastery", "Mountain Boss Lair · Tongbi the Sculptor", 2));
        EXACT_LANDMARKS.put("block_factorys_bosses:yeti_hideout", new LandmarkMeta("Yeti Hideout", "Frozen Boss Lair · Yeti", 2));
        EXACT_LANDMARKS.put("block_factorys_bosses:sandworm_nest", new LandmarkMeta("Sandworm Nest", "Arid Boss Lair · Sandworm", 2));
        EXACT_LANDMARKS.put("block_factorys_bosses:kraken_ship", new LandmarkMeta("Kraken's Wreck", "Abyssal Boss Lair · Kraken", 3));
        EXACT_LANDMARKS.put("block_factorys_bosses:dragon_tower", new LandmarkMeta("Dragon Tower", "Highland Boss Citadel · Infernal Dragon", 3));
        EXACT_LANDMARKS.put("block_factorys_bosses:underworld_arena", new LandmarkMeta("Underworld Arena", "Scorched Boss Sanctum · Underworld Knight", 4));
        EXACT_LANDMARKS.put("hybrid_aquatic:whale_fall", new LandmarkMeta("Abyssal Whale Fall", "Deep Ocean · Hybrid Aquatic", 2));
        EXACT_LANDMARKS.put("bosses_of_mass_destruction:void_blossom", new LandmarkMeta("Void Blossom Cavern", "Frontier Boss Lair · Void Blossom", 1));
        EXACT_LANDMARKS.put("bosses_of_mass_destruction:lich_tower", new LandmarkMeta("Lich Tower", "Arcane Spire · Night Lich", 2));
        EXACT_LANDMARKS.put("bosses_of_mass_destruction:gauntlet_arena", new LandmarkMeta("Gauntlet Arena", "Nether Boss Sanctum · Nether Gauntlet", 3));
        EXACT_LANDMARKS.put("bosses_of_mass_destruction:obsidilith_arena", new LandmarkMeta("Obsidilith Arena", "End Boss Sanctum · Obsidilith", 4));

        // =====================================================================
        // Magic Sanctums: Iron's Spells, Hexerei, Ars, EvilCraft & Enigmatic Legacy+
        // =====================================================================
        EXACT_LANDMARKS.put("irons_spellbooks:evoker_fort", new LandmarkMeta("Evoker Fort", "Iron's Spells · Illager Bastion", 1));
        EXACT_LANDMARKS.put("irons_spellbooks:pyromancer_tower", new LandmarkMeta("Pyromancer Tower", "Iron's Spells · Ember Spire", 1));
        EXACT_LANDMARKS.put("irons_spellbooks:mangrove_hut", new LandmarkMeta("Mangrove Alchemist Hut", "Iron's Spells · Swamp Sanctum", 1));
        EXACT_LANDMARKS.put("irons_spellbooks:catacombs", new LandmarkMeta("Ancient Catacombs", "Iron's Spells · Dead King's Crypt", 2));
        EXACT_LANDMARKS.put("irons_spellbooks:ice_spider_den", new LandmarkMeta("Ice Spider Den", "Iron's Spells · Glacial Cavern", 2));
        EXACT_LANDMARKS.put("irons_spellbooks:impaled_icebreaker", new LandmarkMeta("Impaled Icebreaker", "Iron's Spells · Frozen Wreck", 2));
        EXACT_LANDMARKS.put("irons_spellbooks:mountain_tower", new LandmarkMeta("Cryomancer Tower", "Iron's Spells · Glacial Spire", 2));
        EXACT_LANDMARKS.put("irons_spellbooks:citadel", new LandmarkMeta("Ancient Citadel", "Iron's Spells · Nether Sanctum", 3));
        EXACT_LANDMARKS.put("irons_spellbooks:ancient_battleground", new LandmarkMeta("Ancient Battleground", "Iron's Spells · Scorched Wastes", 3));
        EXACT_LANDMARKS.put("hexerei:dark_coven", new LandmarkMeta("Dark Coven", "Hexerei · Occult Enclave", 1));
        EXACT_LANDMARKS.put("hexerei:nature_coven", new LandmarkMeta("Nature Coven", "Hexerei · Druidic Enclave", 1));
        EXACT_LANDMARKS.put("hexerei:owl_post_office", new LandmarkMeta("Owl Post Office", "Hexerei · Woodland Couriers", 1));
        EXACT_LANDMARKS.put("hexerei:witch_hut", new LandmarkMeta("Witchwood Hut", "Hexerei · Swamp Sanctuary", 1));
        EXACT_LANDMARKS.put("hexerei:baba_yaga_hut", new LandmarkMeta("Baba Yaga's Hut", "Hexerei · Witchwood Sanctuary", 2));
        EXACT_LANDMARKS.put("ars_elemental:starbuncle_shrine", new LandmarkMeta("Starbuncle Shrine", "Ars Elemental · Arcane Grove", 1));
        EXACT_LANDMARKS.put("ars_nouveau:guardian_wilden_den", new LandmarkMeta("Wilden Guardian Den", "Ars Nouveau · Frozen Wilds", 1));
        EXACT_LANDMARKS.put("ars_nouveau:hunter_wilden_den", new LandmarkMeta("Wilden Hunter Den", "Ars Nouveau · Frontier Woods", 1));
        EXACT_LANDMARKS.put("ars_nouveau:stalker_wilden_den", new LandmarkMeta("Wilden Stalker Den", "Ars Nouveau · Shadowed Woods", 1));
        EXACT_LANDMARKS.put("ars_additions:arcane_library", new LandmarkMeta("Arcane Library", "Ars Additions · Forgotten Archives", 1));
        EXACT_LANDMARKS.put("ars_additions:nexus_tower", new LandmarkMeta("Arcane Nexus Tower", "Ars Additions · Wayfarer Spire", 2));
        EXACT_LANDMARKS.put("enigmaticlegacyplus:spellstone_hut", new LandmarkMeta("Spellstone Sanctuary", "Enigmatic Legacy · Arcane Hermitage", 2));
        EXACT_LANDMARKS.put("evilcraft:dark_temple", new LandmarkMeta("Dark Temple", "EvilCraft · Sanguine Shrine", 3));

        // =====================================================================
        // Scorched Guns Strongholds & Research Vaults (Tiers I–III)
        // =====================================================================
        EXACT_LANDMARKS.put("scguns:trench", new LandmarkMeta("Scorched Trench", "Scorched Guns · Frontline Fortification", 1));
        EXACT_LANDMARKS.put("scguns:osgood_lab_outpost", new LandmarkMeta("Osgood Lab Outpost", "Scorched Guns · Frontier Field Camp", 1));
        EXACT_LANDMARKS.put("scguns:cog_chambers", new LandmarkMeta("Cog Chambers", "Scorched Guns · Clockwork Vault", 2));
        EXACT_LANDMARKS.put("scguns:osgood_lab", new LandmarkMeta("Osgood Laboratory", "Scorched Guns · Brass Research Vault", 2));
        EXACT_LANDMARKS.put("scguns:asgharian_tower", new LandmarkMeta("Asgharian Tower", "Scorched Guns · Watchtower Garrison", 2));
        EXACT_LANDMARKS.put("scguns:asgharian_citadel", new LandmarkMeta("Asgharian Citadel", "Scorched Guns · Armored Stronghold", 3));

        // =====================================================================
        // Vanilla 1.21, Not Enough Trials, YUNG's, Caverns & Chasms & Supplementaries
        // =====================================================================
        EXACT_LANDMARKS.put("minecraft:monument", new LandmarkMeta("Ocean Monument", "Overworld · Abyssal Temple", 1));
        EXACT_LANDMARKS.put("betteroceanmonuments:ocean_monument", new LandmarkMeta("Ocean Monument", "Overworld · Abyssal Temple", 1));
        EXACT_LANDMARKS.put("minecraft:mansion", new LandmarkMeta("Woodland Mansion", "Overworld · Illager Estate", 1));
        EXACT_LANDMARKS.put("minecraft:trial_chambers", new LandmarkMeta("Trial Chambers", "Overworld · Copper Vaults", 2));
        EXACT_LANDMARKS.put("notenoughtrials:vertical_trial_chambers", new LandmarkMeta("Vertical Trial Chambers", "Mountain Vaults · Ominous Trials", 2));
        EXACT_LANDMARKS.put("minecraft:ancient_city", new LandmarkMeta("Ancient City", "Deep Dark · Sculk Ruins", 3));
        EXACT_LANDMARKS.put("betterdeserttemples:desert_temple", new LandmarkMeta("Desert Temple", "Arid Frontier · Pharaoh's Tomb", 1));
        EXACT_LANDMARKS.put("betterdungeons:skeleton_dungeon", new LandmarkMeta("Skeleton Catacombs", "Underground Frontier · Bone Crypt", 1));
        EXACT_LANDMARKS.put("betterdungeons:small_dungeon", new LandmarkMeta("Monster Dungeon", "Underground Frontier · Spawner Vault", 1));
        EXACT_LANDMARKS.put("betterdungeons:spider_dungeon", new LandmarkMeta("Arachnid Cavern", "Underground Frontier · Webbed Lair", 1));
        EXACT_LANDMARKS.put("betterdungeons:zombie_dungeon", new LandmarkMeta("Zombie Crypt", "Underground Frontier · Sunken Tomb", 1));
        EXACT_LANDMARKS.put("betterjungletemples:jungle_temple", new LandmarkMeta("Jungle Temple", "Overgrown Frontier · Ancient Shrine", 1));
        EXACT_LANDMARKS.put("betterwitchhuts:witch_circle", new LandmarkMeta("Witch's Stone Circle", "Swamp Frontier · Coven Ritual", 1));
        EXACT_LANDMARKS.put("betterwitchhuts:witch_hut", new LandmarkMeta("Swamp Witch Hut", "Swamp Frontier · Alchemist Den", 1));
        EXACT_LANDMARKS.put("caverns_and_chasms:forge", new LandmarkMeta("Subterranean Forge", "Caverns & Chasms · Deep Foundry", 1));
        EXACT_LANDMARKS.put("caverns_and_chasms:tin_monolith", new LandmarkMeta("Tin Monolith", "Caverns & Chasms · Ancient Spire", 1));
        EXACT_LANDMARKS.put("caverns_and_chasms:vault", new LandmarkMeta("Deepstone Vault", "Caverns & Chasms · Ancient Treasury", 2));
        EXACT_LANDMARKS.put("supplementaries:galleon", new LandmarkMeta("Sunken Galleon", "Overworld · Merchant Wreck", 1));
        EXACT_LANDMARKS.put("dungeons_arise:kisegi_sanctuary", new LandmarkMeta("Kisegi Sanctuary", "Frontier Temple · Sacred Hall", 2));
        EXACT_LANDMARKS.put("dungeons_arise:mining_complex", new LandmarkMeta("Abandoned Mining Complex", "Deep Frontier · Industrial Shafts", 2));

        // =====================================================================
        // Overworld Worldgen: OTBWG, Born in Chaos, Terralith & Dungeons and Taverns
        // =====================================================================
        EXACT_LANDMARKS.put("biomeswevegone:abandoned_prairie_house", new LandmarkMeta("Abandoned Prairie House", "Overworld · Forgotten Homestead", 1));
        EXACT_LANDMARKS.put("biomeswevegone:aspen_manor_1", new LandmarkMeta("Aspen Manor", "Overworld · Woodland Estate", 1));
        EXACT_LANDMARKS.put("biomeswevegone:aspen_manor_2", new LandmarkMeta("Aspen Manor", "Overworld · Woodland Estate", 1));
        EXACT_LANDMARKS.put("biomeswevegone:bog_trial", new LandmarkMeta("Bog Trial Grounds", "Overworld · Sunken Arena", 1));
        EXACT_LANDMARKS.put("biomeswevegone:prairie_house", new LandmarkMeta("Prairie Homestead", "Overworld · Frontier Outpost", 1));

        EXACT_LANDMARKS.put("born_in_chaos_v1:clown_caravan_plains", new LandmarkMeta("Clown Caravan", "Born in Chaos · Cursed Troupe", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:clown_caravan_savanna", new LandmarkMeta("Clown Caravan", "Born in Chaos · Cursed Troupe", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:clown_caravan_taiga", new LandmarkMeta("Clown Caravan", "Born in Chaos · Cursed Troupe", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:farm", new LandmarkMeta("Haunted Farmstead", "Born in Chaos · Forsaken Fields", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:mound_of_hounds", new LandmarkMeta("Mound of Hounds", "Born in Chaos · Desert Barrow", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:observation_tower_forest", new LandmarkMeta("Shadowed Watchtower", "Born in Chaos · Cursed Lookout", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:observation_tower_plains", new LandmarkMeta("Shadowed Watchtower", "Born in Chaos · Cursed Lookout", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:dark_tower_forest", new LandmarkMeta("Dark Chaos Tower", "Born in Chaos · Shadow Spire", 2));
        EXACT_LANDMARKS.put("born_in_chaos_v1:dark_tower_plain", new LandmarkMeta("Dark Chaos Tower", "Born in Chaos · Shadow Spire", 2));
        EXACT_LANDMARKS.put("born_in_chaos_v1:dark_tower_taiga", new LandmarkMeta("Dark Chaos Tower", "Born in Chaos · Shadow Spire", 2));
        EXACT_LANDMARKS.put("born_in_chaos_v1:infernal_pumpkin", new LandmarkMeta("Infernal Pumpkin Shrine", "Born in Chaos · Lord Pumpkinhead's Altar", 2));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_2003wise", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_2_dling", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_d_4rk_devil_x", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_darktitan", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_derivas", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_euthymia", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_feral", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_fubuki_banzai", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_memesus", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_mike_and_rory", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_nino_4416", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_orion", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_petasi", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_plug", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_rotborne", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_somfunambulist", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_tem_187", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:grave_the_gentleman_frog", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));
        EXACT_LANDMARKS.put("born_in_chaos_v1:gravecarrionexe", new LandmarkMeta("Forgotten Barrow", "Born in Chaos · Cursed Grave", 1));

        // Terralith Landmarks (Tiers I–II)
        EXACT_LANDMARKS.put("terralith:desert_outpost", new LandmarkMeta("Desert Outpost", "Overworld · Sunbaked Garrison", 1));
        EXACT_LANDMARKS.put("terralith:glacial_hut", new LandmarkMeta("Glacial Hut", "Overworld · Frostbound Shelter", 1));
        EXACT_LANDMARKS.put("terralith:rubble_desert", new LandmarkMeta("Desert Ruins", "Overworld · Weathered Remnants", 1));
        EXACT_LANDMARKS.put("terralith:rubble_forest", new LandmarkMeta("Forest Ruins", "Overworld · Overgrown Remnants", 1));
        EXACT_LANDMARKS.put("terralith:rubble_jungle", new LandmarkMeta("Jungle Ruins", "Overworld · Tangled Remnants", 1));
        EXACT_LANDMARKS.put("terralith:rubble_mesa", new LandmarkMeta("Mesa Ruins", "Overworld · Sunbaked Remnants", 1));
        EXACT_LANDMARKS.put("terralith:rubble_mountain", new LandmarkMeta("Highland Ruins", "Overworld · Crag Remnants", 1));
        EXACT_LANDMARKS.put("terralith:rubble_taiga", new LandmarkMeta("Taiga Ruins", "Overworld · Northern Remnants", 1));
        EXACT_LANDMARKS.put("terralith:underground/giant_bee_hive", new LandmarkMeta("Giant Subterranean Hive", "Overworld · Honeyed Cavern", 1));
        EXACT_LANDMARKS.put("terralith:underground/mining_outpost", new LandmarkMeta("Deep Mining Outpost", "Overworld · Subterranean Shafts", 1));
        EXACT_LANDMARKS.put("terralith:underground/oak_cabin", new LandmarkMeta("Buried Cabin", "Overworld · Subterranean Shelter", 1));
        EXACT_LANDMARKS.put("terralith:underground/old_refinery", new LandmarkMeta("Old Subterranean Refinery", "Overworld · Abandoned Smeltery", 1));
        EXACT_LANDMARKS.put("terralith:underground/witch_hut", new LandmarkMeta("Cavern Witch Hut", "Overworld · Underground Coven", 1));
        EXACT_LANDMARKS.put("terralith:underground_cabin", new LandmarkMeta("Underground Cabin", "Overworld · Hidden Shelter", 1));
        EXACT_LANDMARKS.put("terralith:valley_lodge", new LandmarkMeta("Valley Lodge", "Overworld · Timber Homestead", 1));
        EXACT_LANDMARKS.put("terralith:witch_hut", new LandmarkMeta("Highland Witch Hut", "Overworld · Coven Outpost", 1));
        EXACT_LANDMARKS.put("terralith:mage_complex", new LandmarkMeta("Arcane Mage Complex", "Overworld · Sorcerer's Enclave", 2));
        EXACT_LANDMARKS.put("terralith:mage_tower", new LandmarkMeta("Mage Tower", "Overworld · Arcane Spire", 2));
        EXACT_LANDMARKS.put("terralith:mage_tower_autumn", new LandmarkMeta("Autumn Skylands Spire", "Skylands · Arcane Tower", 2));
        EXACT_LANDMARKS.put("terralith:mage_tower_spring", new LandmarkMeta("Spring Skylands Spire", "Skylands · Arcane Tower", 2));
        EXACT_LANDMARKS.put("terralith:mage_tower_summer", new LandmarkMeta("Summer Skylands Spire", "Skylands · Arcane Tower", 2));
        EXACT_LANDMARKS.put("terralith:mage_tower_winter", new LandmarkMeta("Winter Skylands Spire", "Skylands · Arcane Tower", 2));
        EXACT_LANDMARKS.put("terralith:spire", new LandmarkMeta("Obsidian Spire", "Overworld · Frostfire Bastion", 2));
        EXACT_LANDMARKS.put("terralith:underground/frosted_dungeon", new LandmarkMeta("Frosted Cavern Dungeon", "Overworld · Glacial Depths", 2));
        EXACT_LANDMARKS.put("terralith:underground/sunken_tower", new LandmarkMeta("Sunken Cavern Tower", "Overworld · Buried Keep", 2));

        // Dungeons and Taverns Overworld Landmarks (Tiers I–III)
        EXACT_LANDMARKS.put("nova_structures:undead_crypt", new LandmarkMeta("Undead Crypt", "Frontier Dungeon · Restless Catacombs", 1));
        EXACT_LANDMARKS.put("nova_structures:witch_villa", new LandmarkMeta("Witch Villa", "Frontier Estate · Coven Manor", 1));
        EXACT_LANDMARKS.put("nova_structures:ruin_town", new LandmarkMeta("Ruined Town", "Forgotten Settlement · Ancient Ruins", 1));
        EXACT_LANDMARKS.put("nova_structures:badlands_miner_outpost", new LandmarkMeta("Badlands Miner Outpost", "Arid Frontier · Pillager Camp", 1));
        EXACT_LANDMARKS.put("nova_structures:bunker", new LandmarkMeta("Subterranean Bunker", "Frontier Ruins · Fortified Shelter", 1));
        EXACT_LANDMARKS.put("nova_structures:creeping_crypt", new LandmarkMeta("Creeping Crypt", "Taiga Frontier · Overgrown Vault", 1));
        EXACT_LANDMARKS.put("nova_structures:deepslate_camp", new LandmarkMeta("Deepslate Encampment", "Deep Frontier · Expedition Camp", 1));
        EXACT_LANDMARKS.put("nova_structures:desert_ruins", new LandmarkMeta("Desert Ruins", "Arid Frontier · Buried Temple", 1));
        EXACT_LANDMARKS.put("nova_structures:firewatch_tower_birch", new LandmarkMeta("Birch Firewatch Tower", "Frontier Lookout · Woodland Spire", 1));
        EXACT_LANDMARKS.put("nova_structures:firewatch_tower_cherry", new LandmarkMeta("Blossom Firewatch Tower", "Frontier Lookout · Sakura Spire", 1));
        EXACT_LANDMARKS.put("nova_structures:firewatch_tower_dark_oak", new LandmarkMeta("Darkwood Firewatch Tower", "Frontier Lookout · Shadow Spire", 1));
        EXACT_LANDMARKS.put("nova_structures:firewatch_tower_forest", new LandmarkMeta("Forest Firewatch Tower", "Frontier Lookout · Timber Spire", 1));
        EXACT_LANDMARKS.put("nova_structures:firewatch_tower_jungle", new LandmarkMeta("Jungle Firewatch Tower", "Frontier Lookout · Canopy Spire", 1));
        EXACT_LANDMARKS.put("nova_structures:firewatch_tower_mangrove", new LandmarkMeta("Mangrove Firewatch Tower", "Frontier Lookout · Marsh Spire", 1));
        EXACT_LANDMARKS.put("nova_structures:firewatch_tower_savanna", new LandmarkMeta("Savanna Firewatch Tower", "Frontier Lookout · Steppe Spire", 1));
        EXACT_LANDMARKS.put("nova_structures:firewatch_tower_swamp", new LandmarkMeta("Swamp Firewatch Tower", "Frontier Lookout · Mire Spire", 1));
        EXACT_LANDMARKS.put("nova_structures:firewatch_tower_taiga", new LandmarkMeta("Taiga Firewatch Tower", "Frontier Lookout · Northern Spire", 1));
        EXACT_LANDMARKS.put("nova_structures:illager_camp", new LandmarkMeta("Illager Camp", "Frontier Outpost · Raider Encampment", 1));
        EXACT_LANDMARKS.put("nova_structures:jungle_ruins", new LandmarkMeta("Jungle Ruins", "Overgrown Frontier · Mossy Sanctum", 1));
        EXACT_LANDMARKS.put("nova_structures:mangrove_witch_hut", new LandmarkMeta("Mangrove Witch Hut", "Marsh Frontier · Coven Den", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_bee_keeper", new LandmarkMeta("Apiarist Ruins", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_big_remnant", new LandmarkMeta("Ancient Stone Ruins", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_big_remnant_2", new LandmarkMeta("Ancient Stone Ruins", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_big_remnant_3", new LandmarkMeta("Ancient Stone Ruins", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_birch_graveyard", new LandmarkMeta("Birchwood Graveyard", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_bunny_base", new LandmarkMeta("Meadow Burrow", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_desert_remnant", new LandmarkMeta("Sandstone Remnant", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_forest_smith", new LandmarkMeta("Ruined Woodland Forge", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_frog_ranch", new LandmarkMeta("Mire Sanctuary", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_graveyard", new LandmarkMeta("Weathered Graveyard", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_medium_remnant", new LandmarkMeta("Mossy Stone Ruins", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_medium_remnant_2", new LandmarkMeta("Mossy Stone Ruins", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_miner_hut", new LandmarkMeta("Abandoned Miner's Hut", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_mud_brick_constructor", new LandmarkMeta("Mangrove Kiln Ruins", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_ominous_shop", new LandmarkMeta("Forsaken Curio Shop", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_ruin_farmer", new LandmarkMeta("Ruined Homestead", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_ruin_smith", new LandmarkMeta("Ruined Smithy", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_sawmill", new LandmarkMeta("Abandoned Sawmill", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_school_remnant", new LandmarkMeta("Ruined Academy", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_taiga_castle", new LandmarkMeta("Ruined Taiga Keep", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_woodland_hud", new LandmarkMeta("Woodland Cabin Ruins", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:remnant_zombie_horse_ranch", new LandmarkMeta("Forsaken Stables", "Overworld · Forgotten Remnant", 1));
        EXACT_LANDMARKS.put("nova_structures:shrine_combat_tier_1", new LandmarkMeta("Initiate's Combat Shrine", "Frontier Trial · Battle Sanctum", 1));
        EXACT_LANDMARKS.put("nova_structures:shrine_combat_tier_2", new LandmarkMeta("Vanguard Combat Shrine", "Frontier Trial · Battle Sanctum", 1));
        EXACT_LANDMARKS.put("nova_structures:tavern_acacia", new LandmarkMeta("Savanna Tavern", "Frontier Rest · Wayfarer Inn", 1));
        EXACT_LANDMARKS.put("nova_structures:tavern_birch", new LandmarkMeta("Birchwood Tavern", "Frontier Rest · Wayfarer Inn", 1));
        EXACT_LANDMARKS.put("nova_structures:tavern_cherry", new LandmarkMeta("Blossom Tavern", "Frontier Rest · Wayfarer Inn", 1));
        EXACT_LANDMARKS.put("nova_structures:tavern_dark_oak", new LandmarkMeta("Darkwood Tavern", "Frontier Rest · Wayfarer Inn", 1));
        EXACT_LANDMARKS.put("nova_structures:tavern_desert", new LandmarkMeta("Oasis Tavern", "Frontier Rest · Wayfarer Inn", 1));
        EXACT_LANDMARKS.put("nova_structures:tavern_jungle", new LandmarkMeta("Canopy Tavern", "Frontier Rest · Wayfarer Inn", 1));
        EXACT_LANDMARKS.put("nova_structures:tavern_mangrove", new LandmarkMeta("Bayou Tavern", "Frontier Rest · Wayfarer Inn", 1));
        EXACT_LANDMARKS.put("nova_structures:tavern_oak", new LandmarkMeta("Oakwood Tavern", "Frontier Rest · Wayfarer Inn", 1));
        EXACT_LANDMARKS.put("nova_structures:tavern_snowy", new LandmarkMeta("Frosthearth Tavern", "Frontier Rest · Wayfarer Inn", 1));
        EXACT_LANDMARKS.put("nova_structures:tavern_spruce", new LandmarkMeta("Pinewood Tavern", "Frontier Rest · Wayfarer Inn", 1));
        EXACT_LANDMARKS.put("nova_structures:tavern_swamp", new LandmarkMeta("Mire Tavern", "Frontier Rest · Wayfarer Inn", 1));
        EXACT_LANDMARKS.put("nova_structures:underground_house", new LandmarkMeta("Hidden Cellar", "Overworld · Subterranean Dwelling", 1));
        EXACT_LANDMARKS.put("nova_structures:wild_ruin", new LandmarkMeta("Wildland Ruins", "Overworld · Ancient Outpost", 1));
        EXACT_LANDMARKS.put("nova_structures:illager_manor", new LandmarkMeta("Illager Manor", "Frontier Citadel · Pillager Stronghold", 2));
        EXACT_LANDMARKS.put("nova_structures:illager_hideout", new LandmarkMeta("Illager Hideout", "Frontier Bastion · Pillager Lair", 2));
        EXACT_LANDMARKS.put("nova_structures:stray_fort", new LandmarkMeta("Stray Fort", "Frozen Frontier · Frostbound Bastion", 2));
        EXACT_LANDMARKS.put("nova_structures:lone_citadel", new LandmarkMeta("Lone Citadel", "Frozen Frontier · Frostbound Fortress", 2));
        EXACT_LANDMARKS.put("nova_structures:donjon", new LandmarkMeta("Stone Donjon", "Frontier Keep · Fortified Dungeon", 2));
        EXACT_LANDMARKS.put("nova_structures:conduit_ruin", new LandmarkMeta("Conduit Ruin", "Sunken Sanctum · Abyssal Relic", 2));
        EXACT_LANDMARKS.put("nova_structures:shrine_combat_tier_3", new LandmarkMeta("Champion's Combat Shrine", "Frontier Trial · Battle Sanctum", 2));
        EXACT_LANDMARKS.put("nova_structures:shrine_tower", new LandmarkMeta("Trial Shrine Tower", "Frontier Spire · Gauntlet Keep", 2));
        EXACT_LANDMARKS.put("nova_structures:toxic_lair", new LandmarkMeta("Toxic Lair", "Swamp Dungeon · Venomous Den", 2));
        EXACT_LANDMARKS.put("nova_structures:trident_trial_monument", new LandmarkMeta("Trident Trial Monument", "Abyssal Vault · Ocean Trials", 2));
        EXACT_LANDMARKS.put("nova_structures:shrine_combat_tier_4", new LandmarkMeta("Warlord's Combat Shrine", "Highland Trial · Scorched Sanctum", 3));
        EXACT_LANDMARKS.put("nova_structures:shrine_combat_tier_5", new LandmarkMeta("Apex Combat Shrine", "Highland Trial · Grand Gauntlet", 3));
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!SynotaConfig.SERVER.enableStructureDiscoveryBanners.get()) return;
        if (!player.isAlive() || player.isSpectator()) return;
        if (((player.tickCount + player.getId()) % CHECK_INTERVAL_TICKS) != 0) return;

        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();
        Map<Structure, ?> structuresAt = level.structureManager().getAllStructuresAt(pos);
        if (structuresAt.isEmpty()) return;

        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        CompoundTag discovered = getOrMigrateDiscovered(player);

        for (Structure structure : structuresAt.keySet()) {
            ResourceLocation structId = registry.getKey(structure);
            if (structId == null) continue;

            String key = structId.toString();
            if (discovered.getBoolean(key)) continue;

            LandmarkMeta meta = resolveLandmark(level, structure, structId);
            if (meta == null) continue;

            // Confirm player is genuinely inside the structure bounding pieces (O(1) chunk-cached check)
            StructureStart start = level.structureManager().getStructureAt(pos, structure);
            if (start == null || !start.isValid()) continue;

            discovered.putBoolean(key, true);
            LifeSkillXpHandler.onStructureDiscovered(player, meta.recommendedTier());
            SynotaNetwork.sendToPlayer(player, new ShowBannerPacket(
                    ShowBannerPacket.Style.BIOME_PREVIEW,
                    meta.recommendedTier(),
                    meta.displayName(),
                    meta.regionSubtitle()
            ));
            return;
        }
    }

    @Nullable
    private static LandmarkMeta resolveLandmark(ServerLevel level, Structure structure, ResourceLocation structId) {
        String full = structId.toString().toLowerCase(Locale.ROOT);
        LandmarkMeta exact = EXACT_LANDMARKS.get(full);
        if (exact != null) return exact;

        String ns = structId.getNamespace().toLowerCase(Locale.ROOT);
        String path = structId.getPath().toLowerCase(Locale.ROOT);
        if ("mowziesmobs".equals(ns) && path.contains("frostmaw")) {
            return new LandmarkMeta("Frostmaw's Den", "Frozen Boss Lair · Frostmaw", 2);
        }
        if ("cataclysm".equals(ns)) {
            if (path.contains("soul_black_smith")) return EXACT_LANDMARKS.get("cataclysm:soul_black_smith");
            if (path.contains("burning_arena")) return EXACT_LANDMARKS.get("cataclysm:burning_arena");
            if (path.contains("ruined_citadel")) return EXACT_LANDMARKS.get("cataclysm:ruined_citadel");
            if (path.contains("ancient_factory")) return EXACT_LANDMARKS.get("cataclysm:ancient_factory");
            if (path.contains("sunken_city")) return EXACT_LANDMARKS.get("cataclysm:sunken_city");
            if (path.contains("cursed_pyramid")) return EXACT_LANDMARKS.get("cataclysm:cursed_pyramid");
            if (path.contains("frosted_prison")) return EXACT_LANDMARKS.get("cataclysm:frosted_prison");
            if (path.contains("acropolis")) return EXACT_LANDMARKS.get("cataclysm:acropolis");
        }

        // Smart readable fallback for any tiered structure (e.g. Dungeons Arise, Structory Towers,
        // Explorify, Valhelsia, Towers of the Wild, or datapack-tagged #synota:tier_1..4 landmarks)
        // so raw modid:structure_name strings can NEVER appear on screen.
        int tier = StructureTierRegistry.getTierForStructure(level, structure, structId);
        if (tier > 0 && !isMinorCosmeticProp(path)) {
            ResourceLocation dimId = level != null ? level.dimension().location() : null;
            return new LandmarkMeta(
                    formatReadableName(structId),
                    formatNamespaceSubtitle(ns, dimId, tier),
                    tier
            );
        }
        return null;
    }

    private static boolean isMinorCosmeticProp(String path) {
        return path.contains("village")
                || path.contains("bridge")
                || path.contains("guide_post")
                || path.contains("supply_cache")
                || path.contains("mineshaft")
                || path.contains("shipwreck")
                || path.contains("buried_treasure")
                || path.contains("ruined_portal")
                || path.contains("trail_ruins")
                || path.contains("ocean_ruin")
                || path.contains("fossil")
                || path.contains("campsite")
                || path.equals("igloo")
                || path.equals("well")
                || path.equals("boat");
    }

    /**
     * Converts any structure {@link ResourceLocation} into clean Valheim-style Title Case,
     * stripping path prefixes and trailing variant numbers so raw IDs never render on screen.
     */
    public static String formatReadableName(ResourceLocation id) {
        if (id == null) return "Uncharted Landmark";
        String path = id.getPath();
        if (path.contains("/")) {
            path = path.substring(path.lastIndexOf('/') + 1);
        }
        String[] parts = path.split("[_\\-]+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) continue;
            // Drop purely numeric trailing variant suffixes (e.g. manor_1 -> Manor)
            if (i == parts.length - 1 && part.chars().allMatch(Character::isDigit) && !sb.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.isEmpty() ? "Uncharted Landmark" : sb.toString();
    }

    private static String formatNamespaceSubtitle(String ns, @Nullable ResourceLocation dimId, int tier) {
        String dimLabel = "Overworld";
        if (dimId != null) {
            String dim = dimId.toString().toLowerCase(Locale.ROOT);
            if ("minecraft:the_nether".equals(dim)) dimLabel = "The Nether";
            else if ("minecraft:the_end".equals(dim)) dimLabel = "The End";
            else if (dim.contains("eternal_starlight")) dimLabel = "Eternal Starlight";
            else if (dim.contains("aether")) dimLabel = "The Aether";
        }
        String modLabel = switch (ns) {
            case "dungeons_arise" -> "Grand Dungeon";
            case "dungeons_arise_seven_seas" -> "High Seas Vessel";
            case "structory", "structory_towers" -> "Frontier Spire";
            case "totw_modded" -> "Wayfarer Tower";
            case "explorify" -> "Uncharted Ruins";
            case "valhelsia_structures" -> "Frontier Keep";
            case "nova_structures" -> "Dungeons & Taverns";
            case "aether" -> "The Aether";
            case "deep_aether" -> "Deep Aether";
            case "incendium" -> "Incendium";
            case "nullscape" -> "Nullscape";
            case "eternal_starlight" -> "Eternal Starlight";
            case "cataclysm" -> "Cataclysm Citadel";
            case "scguns" -> "Scorched Guns";
            case "irons_spellbooks" -> "Iron's Spells";
            case "born_in_chaos_v1" -> "Born in Chaos";
            default -> dimLabel;
        };
        if (modLabel.equals(dimLabel)) {
            FrontierTier ft = FrontierTier.byLevel(tier);
            return dimLabel + " · " + ft.displayName;
        }
        return dimLabel + " · " + modLabel;
    }

    private static CompoundTag getOrMigrateDiscovered(ServerPlayer player) {
        CompoundTag discovered = player.getData(SynotaAttachments.DISCOVERED_STRUCTURES);
        CompoundTag legacy = player.getPersistentData();
        if (legacy.contains(LEGACY_NBT_DISCOVERED, Tag.TAG_COMPOUND)) {
            CompoundTag oldTag = legacy.getCompound(LEGACY_NBT_DISCOVERED);
            for (String k : oldTag.getAllKeys()) {
                if (oldTag.getBoolean(k)) {
                    discovered.putBoolean(k, true);
                }
            }
            legacy.remove(LEGACY_NBT_DISCOVERED);
        }
        return discovered;
    }
}
