package com.synota.core.skills;

/**
 * Five-tier roguelike rarity curve.
 * Standard level-up odds: 44% Common, 30% Uncommon, 20% Rare, 5% Epic, 1% Legendary.
 * Every 5th level (5, 10, 15, ... 50) guarantees a 3-card Legendary draft!
 */
public enum SkillRarity {
    COMMON("Common", 0x9AA5B8, 0xE2E7F0, 44, false),
    UNCOMMON("Uncommon", 0x3FBF73, 0x9CF5BD, 30, false),
    RARE("Rare", 0x3D8BF2, 0x8CCBFF, 20, false),
    EPIC("Epic", 0xA252F2, 0xDDA8FF, 5, false),
    LEGENDARY("Legendary", 0xE69A28, 0xFFE37D, 1, true);

    public final String displayName;
    public final int primaryRgb;
    public final int accentRgb;
    public final int rollWeight;
    public final boolean hasMotes;

    SkillRarity(String displayName, int primaryRgb, int accentRgb, int rollWeight, boolean hasMotes) {
        this.displayName = displayName;
        this.primaryRgb = primaryRgb;
        this.accentRgb = accentRgb;
        this.rollWeight = rollWeight;
        this.hasMotes = hasMotes;
    }
}
