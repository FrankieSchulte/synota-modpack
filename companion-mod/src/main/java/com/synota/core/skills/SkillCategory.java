package com.synota.core.skills;

import java.util.Locale;

/**
 * The four combat mastery tracks in Synota's Roguelike Skill System.
 * Each category tracks its own XP and levels independently up to the current Party Tier cap
 * (Tier 0: 5, Tier 1: 10, Tier 2: 20, Tier 3: 30, Tier 4: 40, Tier 5: 50).
 */
public enum SkillCategory {
    MELEE(
            "melee",
            "Melee",
            "Earned by fighting with swords, heavy weapons, fast blades, gauntlets, and polearms",
            0xE05252,
            0xFFB085,
            "minecraft:netherite_sword"
    ),
    RANGED(
            "ranged",
            "Ranged",
            "Earned by landing hits with bows, crossbows, firearms, cannons, and thrown weapons",
            0x46C97D,
            0xA8FFD0,
            "minecraft:bow"
    ),
    MAGIC(
            "magic",
            "Magic",
            "Earned by casting offensive, healing, buff, and summoning spells across magic schools",
            0xA86BFF,
            0xE2C4FF,
            "minecraft:amethyst_shard"
    ),
    DEFENSE(
            "defense",
            "Defense",
            "Earned by enduring enemy hits and blocking attacks with shields",
            0x4FA8E8,
            0xB8E6FF,
            "minecraft:shield"
    );

    public final String id;
    public final String displayName;
    public final String xpHint;
    public final int primaryRgb;
    public final int accentRgb;
    public final String iconItemId;

    SkillCategory(String id, String displayName, String xpHint, int primaryRgb, int accentRgb, String iconItemId) {
        this.id = id;
        this.displayName = displayName;
        this.xpHint = xpHint;
        this.primaryRgb = primaryRgb;
        this.accentRgb = accentRgb;
        this.iconItemId = iconItemId;
    }

    public static SkillCategory byId(String raw) {
        if (raw == null) return MELEE;
        String key = raw.trim().toLowerCase(Locale.ROOT);
        for (SkillCategory c : values()) {
            if (c.id.equals(key)) return c;
        }
        return switch (key) {
            case "bow", "archery", "firearms", "guns" -> RANGED;
            case "arcane", "spell", "spells", "support", "summon", "healing" -> MAGIC;
            case "armor", "shield", "tank", "bulwark" -> DEFENSE;
            default -> MELEE;
        };
    }

    public static SkillCategory byOrdinal(int ord) {
        SkillCategory[] all = values();
        if (ord < 0 || ord >= all.length) return MELEE;
        return all[ord];
    }
}
