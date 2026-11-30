package com.synota.core.skills;

/**
 * Rarity tiers for roguelike combat upgrades.
 * Regular level-ups roll weighted across Common / Rare / Epic / Legendary;
 * every 5th level guarantees a 3-card Mythic Capstone / Activatable Ability draft.
 */
public enum SkillRarity {
    COMMON("Common", 0x9AA5B8, 0xE2E7F0, 58, false),
    RARE("Rare", 0x3D8BF2, 0x8CCBFF, 27, false),
    EPIC("Epic", 0xA252F2, 0xDDA8FF, 11, false),
    LEGENDARY("Legendary", 0xE69A28, 0xFFE37D, 4, true),
    MYTHIC("Mythic", 0xE64565, 0xFFD97D, 0, true);

    public final String displayName;
    public final int primaryRgb;
    public final int accentRgb;
    public final int baseWeight;
    public final boolean hasMotes;

    SkillRarity(String displayName, int primaryRgb, int accentRgb, int baseWeight, boolean hasMotes) {
        this.displayName = displayName;
        this.primaryRgb = primaryRgb;
        this.accentRgb = accentRgb;
        this.baseWeight = baseWeight;
        this.hasMotes = hasMotes;
    }

    /**
     * Slightly improves higher-rarity odds as the party advances into harder tiers.
     */
    public int weightForTier(int partyTier) {
        int bonusTier = Math.max(0, partyTier - 1);
        return switch (this) {
            case COMMON -> Math.max(38, baseWeight - bonusTier * 4);
            case RARE -> baseWeight + bonusTier;
            case EPIC -> baseWeight + bonusTier * 2;
            case LEGENDARY -> baseWeight + bonusTier;
            case MYTHIC -> 0;
        };
    }
}
