package com.synota.core.progression;

import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Classifies Vanilla, Terralith, Tectonic, Incendium, Nullscape, Aether, and modded biomes
 * into cohesive Frontier Guild Tiers for Valheim-style Biome Banners and danger warnings.
 */
public final class BiomeTierResolver {
    private static final Set<String> TIER_2_KEYWORDS = Set.of(
            "deep_dark", "frozen_peaks", "jagged_peaks", "stony_peaks", "ice_spikes",
            "volcanic", "caldera", "basalt", "scarlet_mountains", "mirage",
            "skyland", "emerald_peaks", "glacial", "alpha_islands", "ancient_sands",
            "bryce", "amethyst", "moonlight", "wintry_lowlands", "snowy_shield",
            "rocky_mountains", "obsidian", "ash", "crater", "frost"
    );

    private static final Set<String> TIER_1_KEYWORDS = Set.of(
            "taiga", "jungle", "swamp", "mangrove", "desert", "badlands", "savanna",
            "canyon", "highland", "steppe", "shrubland", "lush_caves", "dripstone",
            "dark_forest", "cold_ocean", "deep_ocean", "frozen_ocean", "windswept",
            "mountain", "alpine", "oasis", "arid", "brushland", "cave", "yosemite",
            "yellowstone", "siberian", "tundra", "snowy", "cliff", "mesa", "gravel",
            "redwood", "spruce", "shield", "marsh", "bog", "bayou", "moor", "crag"
    );

    private BiomeTierResolver() {}

    public static FrontierTier resolveTier(ResourceLocation dimensionId, ResourceLocation biomeId, Map<String, Integer> overrides) {
        if (biomeId != null && overrides != null) {
            Integer exact = overrides.get(biomeId.toString());
            if (exact != null) {
                return FrontierTier.byLevel(exact);
            }
        }

        if (dimensionId != null) {
            String dim = dimensionId.toString();
            if ("minecraft:the_end".equals(dim)) {
                return FrontierTier.TIER_4;
            }
            if ("minecraft:the_nether".equals(dim)) {
                return FrontierTier.TIER_3;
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

        if ("nullscape".equals(ns)) {
            return FrontierTier.TIER_4;
        }
        if ("incendium".equals(ns)) {
            return FrontierTier.TIER_3;
        }
        if ("aether".equals(ns)) {
            return FrontierTier.TIER_2;
        }

        for (String kw : TIER_2_KEYWORDS) {
            if (path.contains(kw)) {
                return FrontierTier.TIER_2;
            }
        }
        for (String kw : TIER_1_KEYWORDS) {
            if (path.contains(kw)) {
                return FrontierTier.TIER_1;
            }
        }

        return FrontierTier.TIER_0;
    }

    /**
     * Resolves a clean display title for any biome, gracefully formatting Terralith/modded IDs
     * that lack client-side en_us.json entries (e.g. "terralith:basalt_cliffs" -> "Basalt Cliffs").
     */
    public static String formatBiomeName(ResourceLocation biomeId) {
        if (biomeId == null) {
            return "Unknown Wilds";
        }
        String key = "biome." + biomeId.getNamespace() + "." + biomeId.getPath();
        Language lang = Language.getInstance();
        if (lang.has(key)) {
            String translated = lang.getOrDefault(key);
            if (!translated.equals(key) && !translated.startsWith("biome.")) {
                return translated;
            }
        }
        return toTitleCase(biomeId.getPath());
    }

    public static String formatRegionSource(ResourceLocation dimensionId, ResourceLocation biomeId) {
        if (dimensionId != null) {
            String dim = dimensionId.toString();
            if ("minecraft:the_nether".equals(dim)) return "THE NETHER";
            if ("minecraft:the_end".equals(dim)) return "THE END";
            if (dim.contains("aether")) return "THE AETHER";
        }
        if (biomeId != null && !"minecraft".equals(biomeId.getNamespace())) {
            return biomeId.getNamespace().toUpperCase(Locale.ROOT);
        }
        return "OVERWORLD";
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
