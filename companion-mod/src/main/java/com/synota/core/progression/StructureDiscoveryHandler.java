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
 * or signature adventure landmark (Vanilla 1.21 Trial Chambers, Aether Dungeons, Cataclysm Citadels,
 * Mowzie's/BoMD Boss Lairs, Incendium Fortresses, Strongholds, Ancient Cities, etc.).
 * Persists per-player via NeoForge Data Attachment {@code synota_core:discovered_structures}.
 */
public final class StructureDiscoveryHandler {
    private static final String LEGACY_NBT_DISCOVERED = "synota_core_discovered_structures";
    private static final int CHECK_INTERVAL_TICKS = 40;

    private record LandmarkMeta(String displayName, String regionSubtitle, int recommendedTier) {}

    private static final Map<String, LandmarkMeta> EXACT_LANDMARKS = new LinkedHashMap<>();

    static {
        // The Aether & Deep Aether (Tier II)
        EXACT_LANDMARKS.put("aether:bronze_dungeon", new LandmarkMeta("Bronze Dungeon", "The Aether · Slider's Sanctum", 2));
        EXACT_LANDMARKS.put("aether:silver_dungeon", new LandmarkMeta("Silver Dungeon", "The Aether · Valkyrie Citadel", 2));
        EXACT_LANDMARKS.put("aether:gold_dungeon", new LandmarkMeta("Gold Dungeon", "The Aether · Sun Spirit's Vault", 2));
        EXACT_LANDMARKS.put("deep_aether:brass_dungeon", new LandmarkMeta("Brass Dungeon", "Deep Aether · Eye of the Storm", 2));

        // Hexerei & Ars Elemental Arcane Landmarks (Tiers I–II)
        EXACT_LANDMARKS.put("hexerei:baba_yaga_hut", new LandmarkMeta("Baba Yaga's Hut", "Hexerei · Witchwood Sanctuary", 1));
        EXACT_LANDMARKS.put("hexerei:dark_coven", new LandmarkMeta("Dark Coven", "Hexerei · Occult Enclave", 2));
        EXACT_LANDMARKS.put("hexerei:nature_coven", new LandmarkMeta("Nature Coven", "Hexerei · Druidic Enclave", 1));
        EXACT_LANDMARKS.put("ars_elemental:starbuncle_shrine", new LandmarkMeta("Starbuncle Shrine", "Ars Elemental · Arcane Grove", 1));

        // Dungeons and Taverns Major Landmarks (Tiers I–II)
        EXACT_LANDMARKS.put("nova_structures:illager_manor", new LandmarkMeta("Illager Manor", "Frontier Citadel · Pillager Stronghold", 2));
        EXACT_LANDMARKS.put("nova_structures:undead_crypt", new LandmarkMeta("Undead Crypt", "Frontier Dungeon · Restless Catacombs", 1));
        EXACT_LANDMARKS.put("nova_structures:witch_villa", new LandmarkMeta("Witch Villa", "Frontier Estate · Coven Manor", 1));
        EXACT_LANDMARKS.put("nova_structures:stray_fort", new LandmarkMeta("Stray Fort", "Frozen Frontier · Frostbound Bastion", 2));
        EXACT_LANDMARKS.put("nova_structures:ruin_town", new LandmarkMeta("Ruined Town", "Forgotten Settlement · Ancient Ruins", 1));
        EXACT_LANDMARKS.put("nova_structures:donjon", new LandmarkMeta("Stone Donjon", "Frontier Keep · Fortified Dungeon", 2));
        EXACT_LANDMARKS.put("nova_structures:conduit_ruin", new LandmarkMeta("Conduit Ruin", "Sunken Sanctum · Abyssal Relic", 2));

        // Mowzie's Mobs & Bosses of Mass Destruction (Tiers I–IV)
        EXACT_LANDMARKS.put("mowziesmobs:wrought_chamber", new LandmarkMeta("Wrought Chamber", "Frontier Boss Lair · Ferrous Wroughtnaut", 1));
        EXACT_LANDMARKS.put("mowziesmobs:umvuthana_grove", new LandmarkMeta("Umvuthana Grove", "Frontier Boss Lair · Umvuthi's Domain", 1));
        EXACT_LANDMARKS.put("bosses_of_mass_destruction:lich_tower", new LandmarkMeta("Lich Tower", "Arcane Spire · Night Lich", 2));
        EXACT_LANDMARKS.put("bosses_of_mass_destruction:void_blossom", new LandmarkMeta("Void Blossom Cavern", "Frontier Boss Lair · Void Blossom", 1));
        EXACT_LANDMARKS.put("bosses_of_mass_destruction:gauntlet_arena", new LandmarkMeta("Gauntlet Arena", "Nether Boss Sanctum", 3));
        EXACT_LANDMARKS.put("bosses_of_mass_destruction:obsidilith_arena", new LandmarkMeta("Obsidilith Arena", "End Boss Sanctum", 4));

        // L_Ender's Cataclysm Citadels (Tiers III–IV)
        EXACT_LANDMARKS.put("cataclysm:soul_black_smith", new LandmarkMeta("Soul Blacksmith", "Cataclysm Citadel · Netherite Monstrosity", 3));
        EXACT_LANDMARKS.put("cataclysm:burning_arena", new LandmarkMeta("Burning Arena", "Cataclysm Citadel · Ignis", 3));
        EXACT_LANDMARKS.put("cataclysm:ruined_citadel", new LandmarkMeta("Ruined Citadel", "Cataclysm Citadel · Ender Guardian", 4));
        EXACT_LANDMARKS.put("cataclysm:ancient_factory", new LandmarkMeta("Ancient Factory", "Cataclysm Citadel · The Harbinger", 4));
        EXACT_LANDMARKS.put("cataclysm:sunken_city", new LandmarkMeta("Sunken City", "Cataclysm Citadel · The Leviathan", 4));
        EXACT_LANDMARKS.put("cataclysm:cursed_pyramid", new LandmarkMeta("Cursed Pyramid", "Cataclysm Citadel · Ancient Remnant", 4));
        EXACT_LANDMARKS.put("cataclysm:frosted_prison", new LandmarkMeta("Frosted Prison", "Cataclysm Citadel · Maledictus", 4));
        EXACT_LANDMARKS.put("cataclysm:acropolis", new LandmarkMeta("Sunken Acropolis", "Cataclysm Citadel · Scylla", 4));

        // Incendium Nether Fortresses (Tier III)
        EXACT_LANDMARKS.put("incendium:forbidden_castle", new LandmarkMeta("Forbidden Castle", "Incendium · Scorched Fortress", 3));
        EXACT_LANDMARKS.put("incendium:sanctum", new LandmarkMeta("Piglin Sanctum", "Incendium · Scorched Bastion", 3));
        EXACT_LANDMARKS.put("incendium:infernal_altar", new LandmarkMeta("Infernal Altar", "Incendium · Cursed Shrine", 3));
        EXACT_LANDMARKS.put("incendium:pipeline", new LandmarkMeta("Nether Pipeline", "Incendium · Industrial Ruins", 3));
        EXACT_LANDMARKS.put("incendium:reactor", new LandmarkMeta("Nether Reactor", "Incendium · Molten Core", 3));

        // Terramity Major Dungeons & Boss Citadels (Tiers II–III)
        EXACT_LANDMARKS.put("terramity:court_of_gnomes", new LandmarkMeta("Court of Gnomes", "Terramity · Gnome King's Domain", 2));
        EXACT_LANDMARKS.put("terramity:trial_spire", new LandmarkMeta("Trial Spire", "Terramity · Trial Guardian's Tower", 3));
        EXACT_LANDMARKS.put("terramity:chthonic_cathedral", new LandmarkMeta("Chthonic Cathedral", "Terramity · Shadow Sanctum", 3));
        EXACT_LANDMARKS.put("terramity:chthonic_dungeon", new LandmarkMeta("Chthonic Dungeon", "Terramity · Subterranean Vault", 3));
        EXACT_LANDMARKS.put("terramity:chthonian_breach", new LandmarkMeta("Chthonian Breach", "Terramity · Abyssal Rift", 3));
        EXACT_LANDMARKS.put("terramity:infested_laboratory", new LandmarkMeta("Infested Laboratory", "Terramity · Overgrown Complex", 2));
        EXACT_LANDMARKS.put("terramity:overgrown_facility", new LandmarkMeta("Overgrown Facility", "Terramity · Forgotten Ruins", 2));
        EXACT_LANDMARKS.put("terramity:mausoleum", new LandmarkMeta("Ancient Mausoleum", "Terramity · Cursed Crypt", 2));
        EXACT_LANDMARKS.put("terramity:subterranean_shrine", new LandmarkMeta("Subterranean Shrine", "Terramity · Deep Sanctum", 2));
        EXACT_LANDMARKS.put("terramity:sword_shrine", new LandmarkMeta("Sword Shrine", "Terramity · Relic Monument", 2));
        EXACT_LANDMARKS.put("terramity:prismatic_pond", new LandmarkMeta("Prismatic Pond", "Terramity · Iridescent Spring", 2));
        EXACT_LANDMARKS.put("terramity:fairy_fountain", new LandmarkMeta("Fairy Fountain", "Terramity · Arcane Spring", 2));

        // Skarrier Mobs Major Boss Lairs (Tiers II–III)
        EXACT_LANDMARKS.put("skarrier_mobs:tunnel_gore_lair_x", new LandmarkMeta("Tunnel Gore Lair", "Skarrier Mobs · Predator Den", 3));
        EXACT_LANDMARKS.put("skarrier_mobs:stone_golem_circle", new LandmarkMeta("Stone Golem Circle", "Skarrier Mobs · Ancient Monolith Ring", 2));

        // Iconic Vanilla 1.21 & YUNG's Landmarks
        EXACT_LANDMARKS.put("minecraft:trial_chambers", new LandmarkMeta("Trial Chambers", "Overworld · Copper Vaults", 2));
        EXACT_LANDMARKS.put("minecraft:ancient_city", new LandmarkMeta("Ancient City", "Deep Dark · Sculk Ruins", 2));
        EXACT_LANDMARKS.put("minecraft:stronghold", new LandmarkMeta("Ancient Stronghold", "End Portal Vault", 4));
        EXACT_LANDMARKS.put("betterstrongholds:stronghold", new LandmarkMeta("Ancient Stronghold", "End Portal Vault", 4));
        EXACT_LANDMARKS.put("minecraft:monument", new LandmarkMeta("Ocean Monument", "Abyssal Temple", 1));
        EXACT_LANDMARKS.put("betteroceanmonuments:ocean_monument", new LandmarkMeta("Ocean Monument", "Abyssal Temple", 1));
        EXACT_LANDMARKS.put("minecraft:mansion", new LandmarkMeta("Woodland Mansion", "Illager Estate", 1));
        EXACT_LANDMARKS.put("minecraft:fortress", new LandmarkMeta("Nether Fortress", "Scorched Stronghold", 3));
        EXACT_LANDMARKS.put("betterfortresses:fortress", new LandmarkMeta("Nether Fortress", "Scorched Stronghold", 3));
        EXACT_LANDMARKS.put("minecraft:bastion_remnant", new LandmarkMeta("Bastion Remnant", "Piglin Vault", 3));
        EXACT_LANDMARKS.put("minecraft:end_city", new LandmarkMeta("End City", "The Outer Void", 4));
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

            LandmarkMeta meta = resolveLandmark(structId);
            if (meta == null) continue;

            // Confirm player is genuinely inside the structure bounding pieces (O(1) chunk-cached check)
            StructureStart start = level.structureManager().getStructureAt(pos, structure);
            if (start == null || !start.isValid()) continue;

            discovered.putBoolean(key, true);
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
    private static LandmarkMeta resolveLandmark(ResourceLocation structId) {
        String full = structId.toString().toLowerCase(Locale.ROOT);
        LandmarkMeta exact = EXACT_LANDMARKS.get(full);
        if (exact != null) return exact;

        String ns = structId.getNamespace().toLowerCase(Locale.ROOT);
        String path = structId.getPath().toLowerCase(Locale.ROOT);
        if ("mowziesmobs".equals(ns) && path.contains("frostmaw")) {
            return new LandmarkMeta("Frostmaw's Den", "Frontier Boss Lair · Frostmaw", 1);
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
        return null;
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
