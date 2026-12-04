package com.synota.core.skills;

import java.util.Locale;

/**
 * Weapon, spell, and defensive subcategories used for build-affinity perk weighting
 * and specialized combat triggers across all 18 combat subclasses.
 */
public enum PerkSubcategory {
    // Melee
    MELEE_GENERAL("melee_general", SkillCategory.MELEE, "All Melee", true),
    MELEE_HEAVY("melee_heavy", SkillCategory.MELEE, "Heavy Weapons", false),
    MELEE_FAST("melee_fast", SkillCategory.MELEE, "Fast Blades & Fists", false),
    MELEE_REACH("melee_reach", SkillCategory.MELEE, "Long Reach", false),
    MELEE_SPELLBLADE("melee_spellblade", SkillCategory.MELEE, "Spellblades & Runic", false),

    // Ranged
    RANGED_GENERAL("ranged_general", SkillCategory.RANGED, "All Ranged", true),
    RANGED_ARCHERY("ranged_archery", SkillCategory.RANGED, "Bows & Crossbows", false),
    RANGED_FIREARMS("ranged_firearms", SkillCategory.RANGED, "Ballistic Firearms", false),
    RANGED_ENERGY_HEAVY("ranged_energy_heavy", SkillCategory.RANGED, "Heavy Ordnance & Lasers", false),
    RANGED_THROWN("ranged_thrown", SkillCategory.RANGED, "Thrown & Boomerangs", false),

    // Magic (includes Offense, Healing, Summoning & Party Support)
    MAGIC_GENERAL("magic_general", SkillCategory.MAGIC, "All Magic", true),
    MAGIC_OFFENSE("magic_offense", SkillCategory.MAGIC, "Arcane Offense", false),
    MAGIC_HEALING("magic_healing", SkillCategory.MAGIC, "Healing", false),
    MAGIC_SUMMONING("magic_summoning", SkillCategory.MAGIC, "Summoning", false),
    MAGIC_SUPPORT("magic_support", SkillCategory.MAGIC, "Party Buffs", false),

    // Defense (Armor, Shields & Evasion)
    DEFENSE_ARMOR("defense_armor", SkillCategory.DEFENSE, "Armor & Vitality", true),
    DEFENSE_SHIELD("defense_shield", SkillCategory.DEFENSE, "Shieldcraft", false),
    DEFENSE_EVASION("defense_evasion", SkillCategory.DEFENSE, "Agility & Evasion", false);

    public final String id;
    public final SkillCategory category;
    public final String displayName;
    public final boolean isGeneral;

    PerkSubcategory(String id, SkillCategory category, String displayName, boolean isGeneral) {
        this.id = id;
        this.category = category;
        this.displayName = displayName;
        this.isGeneral = isGeneral;
    }

    public static PerkSubcategory byId(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String key = raw.trim().toLowerCase(Locale.ROOT);
        for (PerkSubcategory s : values()) {
            if (s.id.equals(key)) return s;
        }
        return null;
    }

    public static PerkSubcategory generalFor(SkillCategory category) {
        return switch (category) {
            case MELEE -> MELEE_GENERAL;
            case RANGED -> RANGED_GENERAL;
            case MAGIC -> MAGIC_GENERAL;
            case DEFENSE -> DEFENSE_ARMOR;
        };
    }
}
