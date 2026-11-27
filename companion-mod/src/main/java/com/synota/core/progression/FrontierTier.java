package com.synota.core.progression;

public enum FrontierTier {
    TIER_0(
            0, "0",
            "Primitive Homestead",
            "Complete Guild Initiation",
            0xDEC078, // Warm antique parchment gold
            0x9BE0A8, // Soft homestead sage-emerald
            0xFFF5DC
    ),
    TIER_1(
            1, "I",
            "The Frontier & Forges",
            "Defeat a Tier I Frontier Guardian",
            0xE8964A, // Burnished copper/forge amber
            0xFFD17A, // Forge flame gold
            0xFFEBD2
    ),
    TIER_2(
            2, "II",
            "Sky & Steel",
            "Defeat the Aether Sun Spirit",
            0x6FD8FF, // Celestial sky cyan
            0xD6EEFF, // Aether silver
            0xEAF8FF
    ),
    TIER_3(
            3, "III",
            "Scorched Depths",
            "Conquer Tier III Nether Bosses",
            0xF25C43, // Molten crimson
            0xFFA94D, // Ember gold
            0xFFE2D6
    ),
    TIER_4(
            4, "IV",
            "Void & Mastery",
            "Conquer Tier IV Cataclysm Guardians",
            0xB97BFF, // Astral violet
            0xE0C3FF, // Starlight lilac
            0xF3E8FF
    ),
    TIER_5(
            5, "V",
            "Magitech Convergence",
            "Apex Frontier Guild Mastery",
            0xFFE26A, // Prismatic solar gold
            0x5CEBFF, // Arcane convergence cyan
            0xFFFBE0
    );

    public final int level;
    public final String roman;
    public final String displayName;
    public final String nextGateHint;
    public final int primaryRgb;
    public final int accentRgb;
    public final int titleRgb;

    FrontierTier(int level, String roman, String displayName, String nextGateHint, int primaryRgb, int accentRgb, int titleRgb) {
        this.level = level;
        this.roman = roman;
        this.displayName = displayName;
        this.nextGateHint = nextGateHint;
        this.primaryRgb = primaryRgb;
        this.accentRgb = accentRgb;
        this.titleRgb = titleRgb;
    }

    public static FrontierTier byLevel(int level) {
        int clamped = Math.max(0, Math.min(values().length - 1, level));
        return values()[clamped];
    }

    public String unlockRequirementHint() {
        return switch (this) {
            case TIER_0 -> "Open from Day 1";
            case TIER_1 -> "Complete Guild Initiation (Tier 0 Capstone)";
            case TIER_2 -> "Defeat a Tier I Frontier Guardian";
            case TIER_3 -> "Defeat the Aether Sun Spirit";
            case TIER_4 -> "Conquer Tier III Nether Bosses";
            case TIER_5 -> "Unite Tech & Magic Mastery";
        };
    }
}
