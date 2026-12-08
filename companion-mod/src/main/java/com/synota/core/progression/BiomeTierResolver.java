package com.synota.core.progression;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Classifies all active NeoForge 1.21.1 biomes across all 5 progression dimensions
 * (Overworld: Vanilla / Terralith / Oh The Biomes We've Gone / Hybrid Aquatic / Ars Nouveau /
 * Ars Elemental / Hexerei / EvilCraft / Streams Reflowing; The Aether &amp; Deep Aether;
 * The Nether &amp; Incendium; The End &amp; Nullscape; Eternal Starlight; plus Compact Machines)
 * into cohesive Frontier Guild Tiers using authoritative {@code #synota:biome_tier_0..4} tags first
 * (with keyword heuristics strictly as fallback for untagged biomes), plus atmospheric palettes,
 * evocative region/flavor tags, and audio cue profiles for Valheim-style Biome Banners.
 */
public final class BiomeTierResolver {
    public static final TagKey<Biome> TAG_BIOME_TIER_0 =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("synota", "biome_tier_0"));
    public static final TagKey<Biome> TAG_BIOME_TIER_1 =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("synota", "biome_tier_1"));
    public static final TagKey<Biome> TAG_BIOME_TIER_2 =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("synota", "biome_tier_2"));
    public static final TagKey<Biome> TAG_BIOME_TIER_3 =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("synota", "biome_tier_3"));
    public static final TagKey<Biome> TAG_BIOME_TIER_4 =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("synota", "biome_tier_4"));
    public enum SoundProfile {
        HOMESTEAD,
        FRONTIER,
        CELESTIAL_AETHER,
        SCORCHED_NETHER,
        SOUL_NETHER,
        TOXIC_NETHER,
        CRYSTAL_VOID,
        ABYSSAL_VOID,
        DANGER
    }

    public record BiomePresentation(
            FrontierTier tier,
            String biomeName,
            String regionLabel,
            String flavorTag,
            int primaryRgb,
            int accentRgb,
            int titleRgb,
            SoundProfile soundProfile
    ) {}

    private static final Set<String> TIER_3_EXACT_PATHS = Set.of(
            "deep_dark",
            "cave/mantle_caves",
            "volcanic_crater",
            "volcanic_peaks",
            "caldera",
            "degraded"
    );

    private static final Set<String> TIER_2_EXACT_PATHS = Set.of(
            "cave/thermal_caves",
            "cave/frostfire_caves",
            "cave/deep_caves"
    );

    private static final Set<String> TIER_2_KEYWORDS = Set.of(
            "frozen_peaks", "jagged_peaks", "stony_peaks", "howling_peaks",
            "ice_spikes", "basalt", "scarlet_mountains", "mirage",
            "skyland", "emerald_peaks", "glacial", "glacier", "alpha_islands", "ancient_sands",
            "bryce", "amethyst", "moonlight", "wintry_lowlands", "snowy_shield",
            "rocky_mountains", "obsidian", "ashen", "crater", "frost", "thermal_caves",
            "dead_sea"
    );

    private static final Set<String> TIER_1_KEYWORDS = Set.of(
            "taiga", "jungle", "rainforest", "swamp", "wetland", "mangrove", "desert",
            "badlands", "savanna", "outback", "chaparral", "canyon", "highland", "steppe",
            "shrubland", "lush_caves", "dripstone", "dark_forest", "black_forest",
            "cold_ocean", "deep_ocean", "frozen_ocean", "windswept", "mountain", "alpine",
            "oasis", "arid", "brushland", "cave", "yosemite", "yellowstone", "siberian",
            "tundra", "snowy", "cliff", "mesa", "gravel", "redwood", "spruce", "shield",
            "marsh", "bog", "bayou", "moor", "crag", "ridge", "spire", "dunes",
            "old_growth", "stony", "valley", "witch", "enchanted", "boreal", "borealis"
    );

    private BiomeTierResolver() {}

    public static FrontierTier resolveTier(ResourceLocation dimensionId, ResourceLocation biomeId, Map<String, Integer> overrides) {
        return resolveTier(dimensionId, null, biomeId, overrides);
    }

    public static FrontierTier resolveTier(
            ResourceLocation dimensionId,
            @Nullable Holder<Biome> biomeHolder,
            ResourceLocation biomeId,
            Map<String, Integer> overrides
    ) {
        if (biomeId != null && overrides != null && !overrides.isEmpty()) {
            Integer exact = overrides.get(biomeId.toString());
            if (exact != null) {
                return FrontierTier.byLevel(exact);
            }
            Integer wildcard = overrides.get(biomeId.getNamespace() + ":*");
            if (wildcard != null) {
                return FrontierTier.byLevel(wildcard);
            }
        }

        // Authoritative data-driven #synota:biome_tier_0..4 biome tags win over heuristics
        // (ensures biomeswevegone:allium_shrubland, compactmachines:machine, Hybrid Aquatic trenches,
        // and all 290+ biomes match their exact curated tier on both client and server).
        if (biomeHolder != null && biomeHolder.isBound()) {
            if (biomeHolder.is(TAG_BIOME_TIER_0)) return FrontierTier.TIER_0;
            if (biomeHolder.is(TAG_BIOME_TIER_1)) return FrontierTier.TIER_1;
            if (biomeHolder.is(TAG_BIOME_TIER_2)) return FrontierTier.TIER_2;
            if (biomeHolder.is(TAG_BIOME_TIER_3)) return FrontierTier.TIER_3;
            if (biomeHolder.is(TAG_BIOME_TIER_4)) return FrontierTier.TIER_4;
        }

        if (dimensionId != null) {
            String dim = dimensionId.toString().toLowerCase(Locale.ROOT);
            if ("minecraft:the_end".equals(dim)) {
                return FrontierTier.TIER_4;
            }
            if ("minecraft:the_nether".equals(dim) || dim.contains("eternal_starlight")) {
                return FrontierTier.TIER_3;
            }
            if (dim.contains("compactmachines")) {
                return FrontierTier.TIER_0;
            }
            if (dim.contains("aether")) {
                return FrontierTier.TIER_2;
            }
        }

        if (biomeId == null) {
            return FrontierTier.TIER_0;
        }

        String ns = biomeId.getNamespace().toLowerCase(Locale.ROOT);
        String path = biomeId.getPath().toLowerCase(Locale.ROOT);

        // Explicit Homestead / Tier 0 fallback guards when Holder is unavailable
        if ("compactmachines".equals(ns)
                || ("biomeswevegone".equals(ns) && "allium_shrubland".equals(path))) {
            return FrontierTier.TIER_0;
        }
        if ("hybrid_aquatic".equals(ns)) {
            if (path.contains("trench") || path.contains("sulfuric")) {
                return FrontierTier.TIER_2;
            }
            if (path.startsWith("deep_") || path.contains("deep_coral")) {
                return FrontierTier.TIER_1;
            }
            return FrontierTier.TIER_0;
        }

        if ("nullscape".equals(ns)) {
            return FrontierTier.TIER_4;
        }
        if ("incendium".equals(ns) || "eternal_starlight".equals(ns) || "evilcraft".equals(ns)) {
            return FrontierTier.TIER_3;
        }
        if ("aether".equals(ns) || "deep_aether".equals(ns)) {
            return FrontierTier.TIER_2;
        }
        if ("ars_elemental".equals(ns) || "ars_nouveau".equals(ns) || "hexerei".equals(ns)) {
            return FrontierTier.TIER_1;
        }

        if (TIER_3_EXACT_PATHS.contains(path) || path.contains("deep_dark")) {
            return FrontierTier.TIER_3;
        }
        if (TIER_2_EXACT_PATHS.contains(path)) {
            return FrontierTier.TIER_2;
        }
        for (String kw : TIER_2_KEYWORDS) {
            if (path.contains(kw)) {
                return FrontierTier.TIER_2;
            }
        }
        if (path.startsWith("deep_") && path.contains("ocean")) {
            return FrontierTier.TIER_1;
        }
        for (String kw : TIER_1_KEYWORDS) {
            if (path.contains(kw)) {
                return FrontierTier.TIER_1;
            }
        }

        return FrontierTier.TIER_0;
    }

    /**
     * Resolves full visual &amp; atmospheric presentation (Tier, palette, region tag, lore flavor, sound profile)
     * across all 5 progression dimensions plus Compact Machines.
     */
    public static BiomePresentation resolvePresentation(
            ResourceLocation dimensionId,
            ResourceLocation biomeId,
            Map<String, Integer> overrides
    ) {
        return resolvePresentation(dimensionId, null, biomeId, overrides);
    }

    public static BiomePresentation resolvePresentation(
            ResourceLocation dimensionId,
            @Nullable Holder<Biome> biomeHolder,
            ResourceLocation biomeId,
            Map<String, Integer> overrides
    ) {
        FrontierTier tier = resolveTier(dimensionId, biomeHolder, biomeId, overrides);
        String name = formatBiomeName(biomeId);
        String ns = biomeId != null ? biomeId.getNamespace().toLowerCase(Locale.ROOT) : "minecraft";
        String path = biomeId != null ? biomeId.getPath().toLowerCase(Locale.ROOT) : "";
        String dim = dimensionId != null ? dimensionId.toString().toLowerCase(Locale.ROOT) : "minecraft:overworld";

        // 1. COMPACT MACHINES POCKET DIMENSION (Tier III)
        if ("compactmachines".equals(ns) || dim.contains("compactmachines")) {
            return new BiomePresentation(tier, "Compact Machine", "Pocket Dimension", "Spatial Chamber", 0x52C4E8, 0xB8F0FF, 0xEBFAFF, SoundProfile.CRYSTAL_VOID);
        }

        // 2. THE AETHER & DEEP AETHER (Tier II — Celestial Skyrealm)
        if (dim.contains("aether") || "aether".equals(ns) || "deep_aether".equals(ns)) {
            String aetherRegion = "deep_aether".equals(ns) ? "Deep Aether" : "The Aether";
            if (path.contains("sacred")) {
                return new BiomePresentation(tier, name, aetherRegion, "Sacred Highlands", 0xF5D26B, 0xFFF3B8, 0xFFFCEB, SoundProfile.CELESTIAL_AETHER);
            }
            if (path.contains("golden") || path.contains("gilded") || path.contains("amber")) {
                return new BiomePresentation(tier, name, aetherRegion, "Sunlit Skyrealm", 0xF2C14E, 0xFFF0A6, 0xFFFCE0, SoundProfile.CELESTIAL_AETHER);
            }
            if (path.contains("lavender") || path.contains("violet")) {
                return new BiomePresentation(tier, name, aetherRegion, "Aerlavender Wilds", 0xB392FF, 0xE6D9FF, 0xF7F2FF, SoundProfile.CELESTIAL_AETHER);
            }
            if (path.contains("yagroot") || path.contains("swamp")) {
                return new BiomePresentation(tier, name, aetherRegion, "Skyroot Marsh", 0x46B89A, 0xA8F5DC, 0xE6FFF7, SoundProfile.CELESTIAL_AETHER);
            }
            if (path.contains("luminescent") || path.contains("aerglow")) {
                return new BiomePresentation(tier, name, aetherRegion, "Luminous Canopy", 0x52D9E6, 0xC2FAFF, 0xEBFEFF, SoundProfile.CELESTIAL_AETHER);
            }
            if (path.contains("cloud")) {
                return new BiomePresentation(tier, name, aetherRegion, "Drifting Aerclouds", 0x8AD8FF, 0xE0F6FF, 0xF5FCFF, SoundProfile.CELESTIAL_AETHER);
            }
            if (path.contains("woodland") || path.contains("forest") || path.contains("grove")) {
                return new BiomePresentation(tier, name, aetherRegion, "Skyroot Canopy", 0x5CC9D6, 0xB8F5EC, 0xE8FFFC, SoundProfile.CELESTIAL_AETHER);
            }
            return new BiomePresentation(tier, name, aetherRegion, "Celestial Skyrealm", 0x6FD8FF, 0xD6F0FF, 0xEFF9FF, SoundProfile.CELESTIAL_AETHER);
        }

        // 3. ETERNAL STARLIGHT (Tier III — All 23 Starlit Biomes)
        if (dim.contains("eternal_starlight") || "eternal_starlight".equals(ns)) {
            if (path.contains("abyss") || path.contains("umbral") || path.contains("dark")) {
                return new BiomePresentation(tier, name, "Eternal Starlight", "Abyssal Starlight", 0x6E5AE6, 0xC4B8FF, 0xEFEBFF, SoundProfile.ABYSSAL_VOID);
            }
            if (path.contains("permafrost") || path.contains("icy")) {
                return new BiomePresentation(tier, name, "Eternal Starlight", "Starlit Permafrost", 0x6EC8F5, 0xC9ECFF, 0xEDF9FF, SoundProfile.CRYSTAL_VOID);
            }
            if (path.contains("scarlet") || path.contains("solaris")) {
                return new BiomePresentation(tier, name, "Eternal Starlight", "Crimson Starfall", 0xE6647A, 0xFFB8C6, 0xFFEDF0, SoundProfile.CRYSTAL_VOID);
            }
            if (path.contains("crystallized") || path.contains("crystal")) {
                return new BiomePresentation(tier, name, "Eternal Starlight", "Crystallized Expanse", 0x9F82FF, 0xDECFFF, 0xF6F0FF, SoundProfile.CRYSTAL_VOID);
            }
            if (path.contains("lucent") || path.contains("glimmer")) {
                return new BiomePresentation(tier, name, "Eternal Starlight", "Luminous Wilds", 0x6BE6C8, 0xC4FFF0, 0xEBFFF9, SoundProfile.CRYSTAL_VOID);
            }
            if (path.contains("sea") || path.contains("kelp") || path.contains("shore") || path.contains("river")) {
                return new BiomePresentation(tier, name, "Eternal Starlight", "Starlit Waters", 0x45B5E6, 0xB3E8FF, 0xE8F8FF, SoundProfile.CRYSTAL_VOID);
            }
            if (path.contains("forest") || path.contains("taiga") || path.contains("torreya")) {
                return new BiomePresentation(tier, name, "Eternal Starlight", "Starlit Canopy", 0x5EC9E8, 0xB8F0FF, 0xEBFAFF, SoundProfile.CRYSTAL_VOID);
            }
            return new BiomePresentation(tier, name, "Eternal Starlight", "Starlit Expanse", 0x5EC9E8, 0xB8F0FF, 0xEBFAFF, SoundProfile.CRYSTAL_VOID);
        }

        // 4. INCENDIUM & VANILLA NETHER (Tier III — Scorched Depths)
        if ("minecraft:the_nether".equals(dim) || "incendium".equals(ns)) {
            String netherRegion = "incendium".equals(ns) ? "Incendium" : "The Nether";
            if (path.contains("toxic_heap")) {
                return new BiomePresentation(tier, name, "Incendium", "Toxic Miasma", 0x7ED957, 0xD6FF8F, 0xEEFFD6, SoundProfile.TOXIC_NETHER);
            }
            if (path.contains("weeping_valley") || path.contains("soul_sand_valley")) {
                return new BiomePresentation(tier, name, netherRegion, "Soulfire Valley", 0x45D9D9, 0xB3FFF9, 0xE8FFFD, SoundProfile.SOUL_NETHER);
            }
            if (path.contains("quartz_flats")) {
                return new BiomePresentation(tier, name, "Incendium", "Quartz Expanse", 0xE8B4C4, 0xFFE6EE, 0xFFF5F8, SoundProfile.CRYSTAL_VOID);
            }
            if (path.contains("inverted_forest") || path.contains("warped_forest")) {
                return new BiomePresentation(tier, name, netherRegion, "Warped Canopy", 0x2EC4B6, 0x9EF0E6, 0xE0FFFB, SoundProfile.SOUL_NETHER);
            }
            if (path.contains("withered_forest")) {
                return new BiomePresentation(tier, name, "Incendium", "Withered Woods", 0xB84A5E, 0xF0A3B0, 0xFCE6EA, SoundProfile.SOUL_NETHER);
            }
            if (path.contains("infernal_dunes")) {
                return new BiomePresentation(tier, name, "Incendium", "Scorching Dunes", 0xF58A38, 0xFFD08A, 0xFFF0D6, SoundProfile.SCORCHED_NETHER);
            }
            if (path.contains("ash_barrens") || path.contains("basalt_deltas")) {
                return new BiomePresentation(tier, name, netherRegion, "Ashen Caldera", 0xC47A5E, 0xF2BFA8, 0xFCEEE6, SoundProfile.SCORCHED_NETHER);
            }
            if (path.contains("volcanic_deltas")) {
                return new BiomePresentation(tier, name, "Incendium", "Molten Deltas", 0xF24B30, 0xFFB04D, 0xFFE8D1, SoundProfile.SCORCHED_NETHER);
            }
            if (path.contains("crimson_forest")) {
                return new BiomePresentation(tier, name, "The Nether", "Crimson Thicket", 0xD93B52, 0xFF9EAB, 0xFFE6EA, SoundProfile.SCORCHED_NETHER);
            }
            return new BiomePresentation(tier, name, netherRegion, "Scorched Depths", tier.primaryRgb, tier.accentRgb, tier.titleRgb, SoundProfile.SCORCHED_NETHER);
        }

        // 5. NULLSCAPE & VANILLA END (Tier IV — Void & Mastery)
        if ("minecraft:the_end".equals(dim) || "nullscape".equals(ns)) {
            String endRegion = "nullscape".equals(ns) ? "Nullscape" : "The End";
            if (path.contains("crystal_peaks")) {
                return new BiomePresentation(tier, name, "Nullscape", "Prismatic Peaks", 0x7CE8FF, 0xE5C7FF, 0xF5F0FF, SoundProfile.CRYSTAL_VOID);
            }
            if (path.contains("shadowlands")) {
                return new BiomePresentation(tier, name, "Nullscape", "Abyssal Shadowlands", 0x6F78D9, 0xC4CCFF, 0xEBEEFF, SoundProfile.ABYSSAL_VOID);
            }
            if (path.contains("void_barrens") || path.contains("end_barrens")) {
                return new BiomePresentation(tier, name, endRegion, "Void Barrens", 0xC45CFF, 0xF2B8FF, 0xFBE8FF, SoundProfile.ABYSSAL_VOID);
            }
            return new BiomePresentation(tier, name, endRegion, "The Outer Void", tier.primaryRgb, tier.accentRgb, tier.titleRgb, SoundProfile.ABYSSAL_VOID);
        }

        // 6. OVERWORLD (Vanilla, Terralith, OTBWG, Ars Nouveau, Ars Elemental, Hexerei, EvilCraft)
        String region = formatRegionSource(dimensionId, biomeId);
        if ("evilcraft".equals(ns)) {
            return new BiomePresentation(tier, "Degraded Wastes", region, "Darkened Soil", 0xB83254, 0xFF9EB5, 0xFFEBF0, SoundProfile.SOUL_NETHER);
        }
        if ("ars_elemental".equals(ns) || "ars_nouveau".equals(ns)) {
            if (path.contains("blazing")) {
                return new BiomePresentation(tier, name, region, "Blazing Archwood", 0xEB6B34, 0xFFC478, 0xFFF0D9, SoundProfile.FRONTIER);
            }
            if (path.contains("cascading")) {
                return new BiomePresentation(tier, name, region, "Cascading Archwood", 0x42A8E8, 0xB5E8FF, 0xEBF8FF, SoundProfile.FRONTIER);
            }
            if (path.contains("flashing")) {
                return new BiomePresentation(tier, name, region, "Flashing Archwood", 0xE6C23C, 0xFFF4A3, 0xFFFCE6, SoundProfile.FRONTIER);
            }
            if (path.contains("flourishing")) {
                return new BiomePresentation(tier, name, region, "Flourishing Archwood", 0x4AC97E, 0xB8FFD1, 0xEBFFF2, SoundProfile.FRONTIER);
            }
            if (path.contains("vexing")) {
                return new BiomePresentation(tier, name, region, "Vexing Archwood Caverns", 0x9E6BFF, 0xDFC4FF, 0xF5EBFF, SoundProfile.CRYSTAL_VOID);
            }
            return new BiomePresentation(tier, name, region, "Arcane Archwood", 0xB478F5, 0xE6CCFF, 0xF7EDFF, SoundProfile.FRONTIER);
        }
        if ("hexerei".equals(ns)) {
            return new BiomePresentation(tier, name, region, "Witchwood Marsh", 0x5BA37A, 0xC2F0CE, 0xEBFFF0, SoundProfile.FRONTIER);
        }
        if (path.contains("deep_dark")) {
            return new BiomePresentation(tier, name, region, "Ancient Sculk Depths", 0x2299A8, 0x78E6F0, 0xD9FCFF, SoundProfile.ABYSSAL_VOID);
        }
        if (path.contains("volcanic") || path.contains("caldera") || path.contains("thermal_caves") || path.contains("mantle_caves")) {
            return new BiomePresentation(tier, name, region, "Volcanic Zone", 0xEB6B38, 0xFFC273, 0xFFECD6, SoundProfile.SCORCHED_NETHER);
        }
        if (path.contains("frozen") || path.contains("glacial") || path.contains("glacier") || path.contains("ice_spikes") || path.contains("frost")) {
            return new BiomePresentation(tier, name, region, "Frozen Peaks", 0x75C8F0, 0xD4F1FF, 0xF0FAFF, SoundProfile.CELESTIAL_AETHER);
        }
        if (path.contains("amethyst") || path.contains("crystal")) {
            return new BiomePresentation(tier, name, region, "Crystal Grotto", 0xB478F5, 0xE6CCFF, 0xF7EDFF, SoundProfile.CRYSTAL_VOID);
        }
        if (path.contains("skyland")) {
            return new BiomePresentation(tier, name, region, "Floating Highlands", 0x7AD4EB, 0xD8F5FF, 0xF0FBFF, SoundProfile.CELESTIAL_AETHER);
        }
        if (path.contains("sakura") || path.contains("cherry") || path.contains("lavender") || path.contains("blooming") || path.contains("allium") || path.contains("rose_fields")) {
            return new BiomePresentation(tier, name, region, "Blossom Meadow", 0xE68FB5, 0xFFD1E6, 0xFFF0F7, SoundProfile.HOMESTEAD);
        }
        if ("hybrid_aquatic".equals(ns)) {
            if (path.contains("trench")) {
                return new BiomePresentation(tier, name, "Overworld", "Abyssal Trench", 0x1D5C8A, 0x7CC7F2, 0xDCF2FF, SoundProfile.ABYSSAL_VOID);
            }
            if (path.contains("sulfuric")) {
                return new BiomePresentation(tier, name, "Overworld", "Sulfuric Vent Caves", 0xC9B444, 0xFFF099, 0xFFFBE0, SoundProfile.TOXIC_NETHER);
            }
            if (path.contains("coral")) {
                return new BiomePresentation(tier, name, "Overworld", path.contains("deep") ? "Deep Coral Reef" : "Sunlit Coral Reef", 0x3AC2C9, 0xA8F7FA, 0xE8FEFF, tier.level <= 0 ? SoundProfile.HOMESTEAD : SoundProfile.FRONTIER);
            }
            return new BiomePresentation(tier, name, "Overworld", "Coastal Waters", 0x3D9AD9, 0xA8DCFF, 0xE6F6FF, tier.level <= 0 ? SoundProfile.HOMESTEAD : SoundProfile.FRONTIER);
        }
        if (path.contains("bog") || path.contains("bayou") || path.contains("swamp") || path.contains("marsh") || path.contains("wetland")) {
            return new BiomePresentation(tier, name, region, "Misty Wetlands", 0x5BA37A, 0xBFE8CC, 0xEAFAF0, SoundProfile.FRONTIER);
        }
        if (path.contains("ocean")) {
            return new BiomePresentation(tier, name, region, path.contains("deep") ? "Abyssal Waters" : "Open Seas", 0x3D9AD9, 0xA8DCFF, 0xE6F6FF, tier.level <= 0 ? SoundProfile.HOMESTEAD : SoundProfile.FRONTIER);
        }

        SoundProfile profile = (tier.level <= 0) ? SoundProfile.HOMESTEAD : SoundProfile.FRONTIER;
        return new BiomePresentation(tier, name, region, tier.displayName, tier.primaryRgb, tier.accentRgb, tier.titleRgb, profile);
    }

    /**
     * Identifies narrow transitional water/shore biomes so players aren't interrupted when crossing a creek.
     */
    public static boolean isMinorWaterBiome(ResourceLocation biomeId) {
        if (biomeId == null) return false;
        String path = biomeId.getPath().toLowerCase(Locale.ROOT);
        return path.equals("river")
                || path.equals("frozen_river")
                || path.equals("stream")
                || path.equals("beach")
                || path.equals("snowy_beach")
                || path.equals("stony_shore")
                || path.endsWith("_river")
                || path.endsWith("_stream")
                || path.endsWith("_beach");
    }

    /**
     * Resolves a clean display title for any biome, gracefully formatting Terralith/modded IDs
     * that lack client-side en_us.json entries so raw {@code modid:biome_name} strings can never display.
     */
    public static String formatBiomeName(ResourceLocation biomeId) {
        if (biomeId == null) {
            return "Unknown Wilds";
        }
        if ("streamsreflowing".equals(biomeId.getNamespace()) && "stream".equals(biomeId.getPath())) {
            return "Flowing Stream";
        }
        Language lang = Language.getInstance();
        String keyNormalized = biomeId.toLanguageKey("biome");
        if (lang.has(keyNormalized)) {
            String translated = lang.getOrDefault(keyNormalized);
            if (isCleanDisplayName(translated, keyNormalized)) {
                return translated;
            }
        }
        String keyRaw = "biome." + biomeId.getNamespace() + "." + biomeId.getPath();
        if (lang.has(keyRaw)) {
            String translated = lang.getOrDefault(keyRaw);
            if (isCleanDisplayName(translated, keyRaw)) {
                return translated;
            }
        }
        return toTitleCase(biomeId.getPath());
    }

    private static boolean isCleanDisplayName(String candidate, String key) {
        return candidate != null
                && !candidate.isBlank()
                && !candidate.equals(key)
                && !candidate.startsWith("biome.")
                && !candidate.contains(":");
    }

    public static String formatRegionSource(ResourceLocation dimensionId, ResourceLocation biomeId) {
        if (dimensionId != null) {
            String dim = dimensionId.toString().toLowerCase(Locale.ROOT);
            if ("minecraft:the_nether".equals(dim)) return "The Nether";
            if ("minecraft:the_end".equals(dim)) return "The End";
            if (dim.contains("eternal_starlight")) return "Eternal Starlight";
            if (dim.contains("compactmachines")) return "Pocket Dimension";
            if (dim.contains("aether")) {
                return (biomeId != null && "deep_aether".equals(biomeId.getNamespace())) ? "Deep Aether" : "The Aether";
            }
        }
        if (biomeId != null) {
            String ns = biomeId.getNamespace().toLowerCase(Locale.ROOT);
            return switch (ns) {
                case "minecraft", "biomeswevegone", "terralith", "streamsreflowing", "evilcraft", "hybrid_aquatic" -> "Overworld";
                case "eternal_starlight" -> "Eternal Starlight";
                case "compactmachines" -> "Pocket Dimension";
                case "ars_elemental", "ars_nouveau" -> "Arcane Wilds";
                case "hexerei" -> "Witchwood";
                case "aether" -> "The Aether";
                case "deep_aether" -> "Deep Aether";
                case "incendium" -> "Incendium";
                case "nullscape" -> "Nullscape";
                default -> toTitleCase(ns);
            };
        }
        return "Overworld";
    }

    private static String toTitleCase(String snakePath) {
        String clean = snakePath.contains("/") ? snakePath.substring(snakePath.lastIndexOf('/') + 1) : snakePath;
        String[] parts = clean.split("[_\\-]+");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.isEmpty() ? "The Frontier" : sb.toString();
    }
}
