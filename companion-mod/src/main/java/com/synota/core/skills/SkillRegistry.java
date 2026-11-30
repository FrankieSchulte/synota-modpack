package com.synota.core.skills;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central registry of all rebalanced roguelike combat perks across Melee, Ranged, Magic, and Defense.
 * Roll odds on regular levels: 44% Common, 30% Uncommon, 20% Rare, 5% Epic, 1% Legendary.
 * Every 5th level (5, 10, 15, ... 50) guarantees 3 distinct Legendary choices!
 * Within each rolled rarity, perks are weighted strongly toward the player's held/most-recent weapon
 * or spell subcategory (x3.6) and slightly toward their most-recently-picked perk subcategory (x1.55).
 */
public final class SkillRegistry {
    private static final Map<String, SkillPerk> BY_ID = new LinkedHashMap<>();
    private static final Map<SkillCategory, List<SkillPerk>> BY_CATEGORY = new EnumMap<>(SkillCategory.class);

    static {
        for (SkillCategory c : SkillCategory.values()) {
            BY_CATEGORY.put(c, new ArrayList<>());
        }
        registerMelee();
        registerRanged();
        registerMagic();
        registerDefense();
    }

    private SkillRegistry() {}

    private static void reg(SkillPerk perk) {
        BY_ID.put(perk.id, perk);
        BY_CATEGORY.get(perk.category).add(perk);
    }

    public static SkillPerk get(String id) {
        return id == null ? null : BY_ID.get(id);
    }

    public static List<SkillPerk> allForCategory(SkillCategory category) {
        return Collections.unmodifiableList(BY_CATEGORY.getOrDefault(category, List.of()));
    }

    public static List<SkillPerk> allPerks() {
        return Collections.unmodifiableList(new ArrayList<>(BY_ID.values()));
    }

    public static boolean isGuaranteedLegendaryLevel(int level) {
        return level > 0 && level % 5 == 0;
    }

    /**
     * Rolls 3 distinct perk offers for a level-up or reroll draft.
     *
     * @param category          Combat track being rolled
     * @param levelReached      1..50; every 5th level guarantees 3 Legendary choices
     * @param currentRanks      Player's current perk ranks (maxed perks are skipped)
     * @param weaponSubcategory Strong affinity signal from held/recently used weapon, spell, or shield
     * @param pickedSubcategory Mild affinity signal from the player's most recently picked perk
     * @param excludePerkId     Optional perk ID to exclude (used during level rerolls)
     * @param rng               Random source
     */
    public static List<String> rollThreeOffers(
            SkillCategory category,
            int levelReached,
            Map<String, Integer> currentRanks,
            PerkSubcategory weaponSubcategory,
            PerkSubcategory pickedSubcategory,
            String excludePerkId,
            RandomSource rng
    ) {
        boolean legendaryDraft = isGuaranteedLegendaryLevel(levelReached);
        List<SkillPerk> allCat = BY_CATEGORY.get(category);
        List<SkillPerk> pool = new ArrayList<>();

        for (SkillPerk perk : allCat) {
            if (excludePerkId != null && !excludePerkId.isEmpty() && perk.id.equals(excludePerkId)) continue;
            int rank = currentRanks.getOrDefault(perk.id, 0);
            if (rank >= perk.maxRank) continue;
            if (legendaryDraft) {
                if (perk.rarity == SkillRarity.LEGENDARY) pool.add(perk);
            } else {
                pool.add(perk);
            }
        }

        // Fallback if player somehow maxed nearly all Legendaries in this track
        if (legendaryDraft && pool.size() < 3) {
            for (SkillPerk perk : allCat) {
                if (excludePerkId != null && perk.id.equals(excludePerkId)) continue;
                int rank = currentRanks.getOrDefault(perk.id, 0);
                if (rank < perk.maxRank && perk.rarity == SkillRarity.EPIC && !pool.contains(perk)) {
                    pool.add(perk);
                }
            }
        }

        if (pool.size() < 3) {
            for (SkillPerk perk : allCat) {
                if (!pool.contains(perk) && (excludePerkId == null || !perk.id.equals(excludePerkId))) {
                    pool.add(perk);
                }
            }
        }

        List<String> chosen = new ArrayList<>(3);
        List<SkillPerk> remaining = new ArrayList<>(pool);
        int targetCount = Math.min(3, remaining.size());

        for (int pick = 0; pick < targetCount; pick++) {
            SkillPerk selected;
            if (legendaryDraft) {
                selected = pickWeightedByAffinity(remaining, weaponSubcategory, pickedSubcategory, rng);
            } else {
                // Step 1: Roll rarity bucket using exact 44 / 30 / 20 / 5 / 1 odds among available rarities
                Map<SkillRarity, List<SkillPerk>> buckets = new EnumMap<>(SkillRarity.class);
                for (SkillPerk candidate : remaining) {
                    buckets.computeIfAbsent(candidate.rarity, k -> new ArrayList<>()).add(candidate);
                }
                List<SkillRarity> availRarities = new ArrayList<>(buckets.keySet());
                int totalRarityW = 0;
                int[] rWeights = new int[availRarities.size()];
                for (int i = 0; i < availRarities.size(); i++) {
                    int w = Math.max(1, availRarities.get(i).rollWeight);
                    rWeights[i] = w;
                    totalRarityW += w;
                }
                SkillRarity rolledRarity = pickWeighted(availRarities, rWeights, totalRarityW, rng);
                // Step 2: Pick a perk inside that rarity weighted by weapon & recent-pick affinity
                List<SkillPerk> bucket = buckets.get(rolledRarity);
                selected = pickWeightedByAffinity(bucket, weaponSubcategory, pickedSubcategory, rng);
            }
            chosen.add(selected.id);
            remaining.remove(selected);
        }
        return chosen;
    }

    private static SkillPerk pickWeightedByAffinity(
            List<SkillPerk> candidates,
            PerkSubcategory weaponSub,
            PerkSubcategory pickedSub,
            RandomSource rng
    ) {
        if (candidates.size() == 1) return candidates.get(0);
        int[] weights = new int[candidates.size()];
        int total = 0;
        boolean hasSpecializedWeapon = weaponSub != null && !weaponSub.isGeneral;

        for (int i = 0; i < candidates.size(); i++) {
            SkillPerk p = candidates.get(i);
            double w = 100.0;

            // Strong affinity toward the weapon / spell / shield currently held or most recently used
            if (hasSpecializedWeapon) {
                if (p.subcategory == weaponSub) {
                    w *= 3.6;
                } else if (p.subcategory.isGeneral) {
                    w *= 1.2;
                } else {
                    w *= 0.30;
                }
            } else if (weaponSub != null && p.subcategory == weaponSub) {
                w *= 1.5;
            }

            // Mild affinity toward the subcategory of the player's most recently picked perk
            if (pickedSub != null && p.subcategory == pickedSub) {
                w *= 1.55;
            }

            int wi = Math.max(5, (int) Math.round(w));
            weights[i] = wi;
            total += wi;
        }
        return pickWeighted(candidates, weights, total, rng);
    }

    private static <T> T pickWeighted(List<T> items, int[] weights, int totalWeight, RandomSource rng) {
        if (totalWeight <= 0) return items.get(rng.nextInt(items.size()));
        int roll = rng.nextInt(totalWeight);
        int acc = 0;
        for (int i = 0; i < items.size(); i++) {
            acc += weights[i];
            if (roll < acc) return items.get(i);
        }
        return items.get(items.size() - 1);
    }

    // =========================================================================
    // 1. MELEE (General, Heavy Weapons, Fast Blades & Fists, Long Reach)
    // =========================================================================
    private static void registerMelee() {
        // Common (44%) — modest foundational bonuses
        reg(SkillPerk.builder("melee_keen_edge", "Keen Edge", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:iron_sword").maxRank(6)
                .attrMultBase("puffish_attributes:melee_damage", 0.025)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Melee Damage across all melee weapons.")
                .build());
        reg(SkillPerk.builder("melee_swift_hands", "Swift Hands", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.COMMON)
                .icon("minecraft:golden_sword").maxRank(6)
                .attrMultBase("minecraft:generic.attack_speed", 0.03)
                .desc(r -> "+" + (r * 3) + "% Attack Speed for faster strikes and combos.")
                .build());
        reg(SkillPerk.builder("melee_heavy_blow", "Weighted Swing", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.COMMON)
                .icon("minecraft:iron_axe").maxRank(5)
                .attrMultBase("epicfight:impact", 0.04)
                .desc(r -> "+" + (r * 4) + "% Stagger Impact and +3% Heavy Weapon damage per rank.")
                .build());
        reg(SkillPerk.builder("melee_reach_poise", "Longarm Balance", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.COMMON)
                .icon("minecraft:trident").maxRank(5)
                .attrAdd("puffish_attributes:armor_shred", 0.025)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Armor Shred and +" + (r * 3) + "% Polearm & Scythe damage.")
                .build());
        reg(SkillPerk.builder("melee_battle_stride", "Battle Stride", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:leather_boots").maxRank(5)
                .attrMultBase("puffish_attributes:sprinting_speed", 0.025)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Sprint Speed to close distance in combat.")
                .build());
        reg(SkillPerk.builder("melee_steady_stamina", "Combat Breathing", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:feather").maxRank(5)
                .attrMultBase("epicfight:stamina_regen", 0.05)
                .desc(r -> "+" + (r * 5) + "% Epic Fight Stamina Regeneration.")
                .build());

        // Uncommon (30%)
        reg(SkillPerk.builder("melee_heavy_heft", "Sundering Heft", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.UNCOMMON)
                .icon("minecraft:diamond_axe").maxRank(5)
                .attrAdd("puffish_attributes:armor_shred", 0.03)
                .desc(r -> "+" + (r * 5) + "% damage with Heavy Weapons (Greatswords, Axes, Hammers) and +" + (r * 3) + "% Armor Shred.")
                .build());
        reg(SkillPerk.builder("melee_fast_edge", "Razor Tempo", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.UNCOMMON)
                .icon("minecraft:shears").maxRank(5)
                .attrMultBase("minecraft:generic.attack_speed", 0.04)
                .desc(r -> "+" + (r * 5) + "% damage with Fast Blades & Gauntlets and +" + (r * 4) + "% Attack Speed.")
                .build());
        reg(SkillPerk.builder("melee_reach_thrust", "Piercing Thrust", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.UNCOMMON)
                .icon("minecraft:arrow").maxRank(5)
                .attrAdd("epicfight:armor_negation", 3.5)
                .desc(r -> "+" + (r * 5) + "% damage with Polearms, Spears & Scythes and +" + String.format("%.1f", r * 3.5) + "% Armor Negation.")
                .build());
        reg(SkillPerk.builder("melee_vampiric_strikes", "Vampiric Edge", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:redstone").maxRank(4)
                .attrAdd("puffish_attributes:life_steal", 0.015)
                .desc(r -> "+" + String.format("%.1f", r * 1.5) + "% Life Steal on melee hits.")
                .build());
        reg(SkillPerk.builder("melee_savage_edge", "Tempered Steel", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:diamond_sword").maxRank(5)
                .attrMultBase("puffish_attributes:melee_damage", 0.045)
                .desc(r -> "+" + String.format("%.1f", r * 4.5) + "% Melee Damage across all melee weapons.")
                .build());

        // Rare (20%)
        reg(SkillPerk.builder("melee_executioner", "Executioner", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.RARE)
                .icon("minecraft:netherite_axe").maxRank(4)
                .desc(r -> "+" + (r * 10) + "% Melee Damage against enemies below 35% health.")
                .build());
        reg(SkillPerk.builder("melee_serrated_bleed", "Serrated Wounds", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.RARE)
                .icon("minecraft:flint").maxRank(4)
                .desc(r -> (14 + r * 8) + "% chance on melee hit (doubled for Fast Blades) to inflict Bleed (" + (2 + r * 2) + " dmg over 3s).")
                .build());
        reg(SkillPerk.builder("melee_heavy_crush", "Crushing Blows", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.RARE)
                .icon("minecraft:anvil").maxRank(4)
                .attrAdd("puffish_attributes:toughness_shred", 0.05)
                .desc(r -> "Heavy Weapon hits deal +" + (r * 7) + "% damage and have a " + (15 + r * 10) + "% chance to Slow & Weaken targets for 2.5s.")
                .build());
        reg(SkillPerk.builder("melee_reach_zone", "Keep At Bay", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.RARE)
                .icon("minecraft:trident").maxRank(4)
                .desc(r -> "Long Reach hits deal +" + (r * 9) + "% bonus damage to targets at least 2.4 blocks away and push foes back.")
                .build());
        reg(SkillPerk.builder("melee_giant_slayer", "Giant Slayer", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.RARE)
                .icon("minecraft:wither_skeleton_skull").maxRank(4)
                .desc(r -> "+" + (r * 9) + "% Melee Damage against Bosses and enemies with 80+ max HP.")
                .build());

        // Epic (5%)
        reg(SkillPerk.builder("melee_sweeping_cleave", "Sweeping Cleave", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.EPIC)
                .icon("minecraft:netherite_sword").maxRank(4)
                .desc(r -> "Melee strikes cleave " + (20 + r * 9) + "% damage to enemies within 2.8 blocks (3.4 blocks for Heavy/Reach).")
                .build());
        reg(SkillPerk.builder("melee_brutal_crit", "Brutal Criticals", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.EPIC)
                .icon("minecraft:blaze_powder").maxRank(4)
                .desc(r -> (8 + r * 6) + "% chance for melee hits to critically strike for 1.60x damage.")
                .build());
        reg(SkillPerk.builder("melee_momentum", "Relentless Momentum", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.EPIC)
                .icon("minecraft:sugar").maxRank(3)
                .desc(r -> "Melee kills grant Speed II and Strength I for " + (2 + r * 2) + " seconds.")
                .build());
        reg(SkillPerk.builder("melee_reach_impale", "Impaling Sweep", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.EPIC)
                .icon("minecraft:iron_sword").maxRank(3)
                .desc(r -> "Polearms & Scythes shred +" + (r * 8) + "% armor and heal " + String.format("%.1f", r * 0.5) + " hearts on multi-hit or crit.")
                .build());

        // Legendary (1% normal / Guaranteed 3-card draft every 5 levels!)
        reg(SkillPerk.builder("melee_leg_double_strike", "Twin Echo Strike", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.LEGENDARY)
                .icon("minecraft:netherite_sword").maxRank(3)
                .desc(r -> (r >= 3 ? "100%" : (32 * r) + "%") + " chance on every melee hit to echo a phantom second strike for " + (50 + r * 10) + "% damage.")
                .build());
        reg(SkillPerk.builder("melee_leg_colossus_slam", "Colossus Shatter", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.LEGENDARY)
                .icon("minecraft:netherite_axe").maxRank(3)
                .desc(r -> "Every 3rd Heavy Weapon strike triggers a 3.8-block earth shockwave dealing " + (50 + r * 15) + "% AoE damage and Slowness II.")
                .build());
        reg(SkillPerk.builder("melee_leg_phantom_flurry", "Blade Dance", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.LEGENDARY)
                .icon("minecraft:diamond_sword").maxRank(3)
                .desc(r -> "Consecutive Fast Blade or Gauntlet hits build up to +" + (r * 8) + "% Attack Speed and +" + (r * 7) + "% bonus damage for 4s.")
                .build());
        reg(SkillPerk.builder("melee_leg_spear_tempest", "Longarm Skewer", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.LEGENDARY)
                .icon("minecraft:trident").maxRank(3)
                .desc(r -> "Polearms & Scythes lance straight through foes up to 4.5 blocks ahead, hitting lined-up targets for +" + (r * 14) + "% damage.")
                .build());
        reg(SkillPerk.builder("melee_leg_reaper_harvest", "Reaper's Harvest", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:netherite_hoe").maxRank(3)
                .desc(r -> "Melee hits deal +" + String.format("%.1f", r * 3.5) + "% of target's missing HP (boss-capped) and heal " + r + " heart on kill.")
                .build());
        reg(SkillPerk.builder("melee_leg_grandmaster", "Grandmaster's Tempo", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:nether_star").maxRank(3)
                .attrMultBase("puffish_attributes:melee_damage", 0.10)
                .attrMultBase("minecraft:generic.attack_speed", 0.08)
                .attrAdd("epicfight:armor_negation", 8.0)
                .desc(r -> "Permanently +" + (r * 10) + "% Melee Damage, +" + (r * 8) + "% Attack Speed, and +" + (r * 8) + "% Armor Negation.")
                .build());
    }

    // =========================================================================
    // 2. RANGED (General, Archery, Firearms & Cannons, Thrown & Ordnance)
    // =========================================================================
    private static void registerRanged() {
        // Common (44%)
        reg(SkillPerk.builder("ranged_steady_aim", "Steady Aim", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:arrow").maxRank(6)
                .attrMultBase("puffish_attributes:ranged_damage", 0.025)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Ranged Damage with bows, crossbows, firearms, cannons, and thrown weapons.")
                .build());
        reg(SkillPerk.builder("ranged_quick_draw", "Quick Draw", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.COMMON)
                .icon("minecraft:bow").maxRank(6)
                .desc(r -> "+" + (r * 6) + "% Ranged Charge Speed when drawing bows and loading crossbows.")
                .build());
        reg(SkillPerk.builder("ranged_rifled_barrel", "Rifled Barrel", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.COMMON)
                .icon("minecraft:iron_nugget").maxRank(6)
                .attrAdd("puffish_attributes:ranged_resistance_shred", 0.03)
                .desc(r -> "+" + (r * 3) + "% Firearm & Cannon damage and +" + (r * 3) + "% Ranged Resistance Shred.")
                .build());
        reg(SkillPerk.builder("ranged_balanced_grip", "Balanced Throw", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.COMMON)
                .icon("minecraft:flint").maxRank(5)
                .desc(r -> "+" + (r * 4) + "% damage with Thrown Weapons (Shurikens, Chakrams, Daggers, Tridents, Bombs).")
                .build());
        reg(SkillPerk.builder("ranged_high_velocity", "High Velocity", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.COMMON)
                .icon("minecraft:spectral_arrow").maxRank(5)
                .attrMultBase("puffish_attributes:bow_projectile_speed", 0.06)
                .attrMultBase("puffish_attributes:crossbow_projectile_speed", 0.06)
                .desc(r -> "+" + (r * 6) + "% Bow and Crossbow projectile speed for flatter arcs.")
                .build());
        reg(SkillPerk.builder("ranged_light_step", "Ranger's Stride", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:rabbit_foot").maxRank(5)
                .attrMultBase("minecraft:generic.movement_speed", 0.025)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Movement Speed for better kiting and spacing.")
                .build());

        // Uncommon (30%)
        reg(SkillPerk.builder("ranged_heavy_bolts", "Marksman's Caliber", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:crossbow").maxRank(5)
                .attrMultBase("puffish_attributes:ranged_damage", 0.045)
                .desc(r -> "+" + String.format("%.1f", r * 4.5) + "% Ranged Damage across all ranged weapons and projectiles.")
                .build());
        reg(SkillPerk.builder("ranged_ammo_saver", "Quiver Conservation", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.UNCOMMON)
                .icon("minecraft:bundle").maxRank(5)
                .desc(r -> (r * 10) + "% chance on bow shot to refund the fired arrow back to your inventory.")
                .build());
        reg(SkillPerk.builder("ranged_firearm_haste", "Quick Reloader", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.UNCOMMON)
                .icon("minecraft:gunpowder").maxRank(5)
                .desc(r -> "Reduces firearm & cannon item cooldowns by " + (r * 8) + "% and adds +" + (r * 4) + "% firearm damage.")
                .build());
        reg(SkillPerk.builder("ranged_thrown_bleed", "Jagged Chakrams", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.UNCOMMON)
                .icon("minecraft:shears").maxRank(4)
                .desc(r -> "Thrown hits deal +" + (r * 5) + "% damage and have a " + (18 + r * 10) + "% chance to inflict Bleed.")
                .build());
        reg(SkillPerk.builder("ranged_deadeye_charge", "Deadeye Tension", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.UNCOMMON)
                .icon("minecraft:spyglass").maxRank(4)
                .desc(r -> "+" + (r * 11) + "% Ranged Charge Speed when drawing bows and crossbows.")
                .build());

        // Rare (20%)
        reg(SkillPerk.builder("ranged_frost_tips", "Cryo Rounds", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.RARE)
                .icon("minecraft:packed_ice").maxRank(4)
                .desc(r -> (15 + r * 10) + "% chance on any ranged hit to chill targets (Slowness II 3s) for +" + (r * 2) + " bonus damage.")
                .build());
        reg(SkillPerk.builder("ranged_longshot", "Long-Range Precision", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.RARE)
                .icon("minecraft:target").maxRank(4)
                .desc(r -> "Deal up to +" + (r * 10) + "% bonus Ranged Damage based on distance to target (max at 24 blocks).")
                .build());
        reg(SkillPerk.builder("ranged_hunter_mark", "Hunter's Mark", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.RARE)
                .icon("minecraft:glow_ink_sac").maxRank(3)
                .desc(r -> "Any ranged hit marks enemies for 5s, making them take +" + (5 + r * 4) + "% damage from all teammates.")
                .build());
        reg(SkillPerk.builder("ranged_point_blank", "Point-Blank Buckshot", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.RARE)
                .icon("minecraft:fire_charge").maxRank(4)
                .desc(r -> "Firearms & Cannons deal +" + (r * 10) + "% bonus damage and knock back foes within 8 blocks.")
                .build());
        reg(SkillPerk.builder("ranged_piercing_volley", "Piercing Shafts", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.RARE)
                .icon("minecraft:trident").maxRank(3)
                .desc(r -> "Arrows and bolts pierce +" + r + " extra target" + (r > 1 ? "s" : "") + ".")
                .build());

        // Epic (5%)
        reg(SkillPerk.builder("ranged_explosive_heads", "Explosive Payload", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.EPIC)
                .icon("minecraft:tnt").maxRank(4)
                .desc(r -> (12 + r * 7) + "% chance on any projectile hit to trigger a terrain-safe blast for " + (30 + r * 10) + "% splash damage.")
                .build());
        reg(SkillPerk.builder("ranged_pinpoint_crit", "Pinpoint Focus", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.EPIC)
                .icon("minecraft:ender_eye").maxRank(4)
                .desc(r -> (9 + r * 6) + "% chance for any ranged shot to critically strike for 1.65x damage.")
                .build());
        reg(SkillPerk.builder("ranged_vampiric_quiver", "Siphoning Shots", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.EPIC)
                .icon("minecraft:glistering_melon_slice").maxRank(3)
                .desc(r -> "Landing ranged hits restores " + String.format("%.1f", r * 0.5) + " hearts (1.0s cooldown).")
                .build());
        reg(SkillPerk.builder("ranged_armor_pierce_rounds", "Tungsten Rounds", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.EPIC)
                .icon("minecraft:netherite_ingot").maxRank(3)
                .attrAdd("puffish_attributes:ranged_resistance_shred", 0.08)
                .desc(r -> "Firearms & Cannons deal +" + (r * 11) + "% damage vs high-HP targets and shred +" + (r * 8) + "% Ranged Resistance.")
                .build());

        // Legendary (1% normal / Guaranteed 3-card draft every 5 levels!)
        reg(SkillPerk.builder("ranged_leg_rail_pierce", "Skewering Lance", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:spectral_arrow").maxRank(3)
                .desc(r -> "Arrows/bolts pierce +" + (r * 2) + " extra targets, and ALL ranged projectiles deal +" + (r * 12) + "% armor-piercing damage.")
                .build());
        reg(SkillPerk.builder("ranged_leg_twin_volley", "Twin Volley", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.LEGENDARY)
                .icon("minecraft:crossbow").maxRank(3)
                .desc(r -> (r >= 3 ? "100%" : (35 * r) + "%") + " chance on every bow/crossbow shot to fire 2 bonus split arrows in a tight fan.")
                .build());
        reg(SkillPerk.builder("ranged_leg_ricochet", "Ricochet Barrage", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.LEGENDARY)
                .icon("minecraft:gold_nugget").maxRank(3)
                .desc(r -> (35 + (r - 1) * 30) + "% chance on any ranged hit (firearms, bows, thrown) to ricochet a glowing shot to a nearby foe for 70% damage.")
                .build());
        reg(SkillPerk.builder("ranged_leg_ordnance", "Cluster Ordnance", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.LEGENDARY)
                .icon("minecraft:firework_rocket").maxRank(3)
                .desc(r -> (22 + r * 14) + "% chance on firearm, cannon, or thrown hit to detonate a terrain-safe cluster blast (60% AoE dmg + Weakness).")
                .build());
        reg(SkillPerk.builder("ranged_leg_phantom_return", "Phantom Volley", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.LEGENDARY)
                .icon("minecraft:trident").maxRank(3)
                .desc(r -> "Thrown weapons deal +" + (r * 16) + "% damage and have a " + (35 + r * 20) + "% chance to strike a second nearby enemy with a spectral echo.")
                .build());
        reg(SkillPerk.builder("ranged_leg_deadeye", "Apex Deadeye", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:nether_star").maxRank(3)
                .attrMultBase("puffish_attributes:ranged_damage", 0.10)
                .desc(r -> "Permanently +" + (r * 10) + "% Ranged Damage, +" + (r * 15) + "% Charge/Reload Speed, and +" + (r * 8) + "% Ranged Crit chance.")
                .build());
    }

    // =========================================================================
    // 3. MAGIC (General, Arcane Offense, Healing, Summoning, Party Buffs)
    // =========================================================================
    private static void registerMagic() {
        // Common (44%)
        reg(SkillPerk.builder("magic_mana_well", "Mana Well", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:lapis_lazuli").maxRank(6)
                .attrMultBase("irons_spellbooks:max_mana", 0.05)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.max_mana", 0.05)
                .desc(r -> "+" + (r * 5) + "% Max Mana for Iron's Spells and Ars Nouveau.")
                .build());
        reg(SkillPerk.builder("magic_arcane_flow", "Arcane Flow", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:amethyst_shard").maxRank(6)
                .attrMultBase("irons_spellbooks:mana_regen", 0.05)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.mana_regen", 0.05)
                .desc(r -> "+" + (r * 5) + "% Mana Regeneration across magic schools.")
                .build());
        reg(SkillPerk.builder("magic_spell_weave", "Spell Weave", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.COMMON)
                .icon("minecraft:blaze_rod").maxRank(6)
                .attrMultBase("irons_spellbooks:spell_power", 0.025)
                .attrMultBase("puffish_attributes:magic_damage", 0.025)
                .attrAdd("ars_nouveau:ars_nouveau.perk.spell_damage", 0.35)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Spell Power & Magic Damage.")
                .build());
        reg(SkillPerk.builder("magic_mending_grace", "Mending Grace", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.COMMON)
                .icon("minecraft:glistering_melon_slice").maxRank(6)
                .attrMultBase("puffish_attributes:healing", 0.04)
                .desc(r -> "+" + (r * 6) + "% Healing Spell power and +" + (r * 4) + "% Healing received.")
                .build());
        reg(SkillPerk.builder("magic_summon_bond", "Conjurer's Bond", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.COMMON)
                .icon("minecraft:bone").maxRank(6)
                .attrMultBase("irons_spellbooks:summon_damage", 0.05)
                .desc(r -> "+" + (r * 5) + "% Summon & Minion Damage across all summoned allies.")
                .build());
        reg(SkillPerk.builder("magic_ward_cadence", "Support Cadence", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.COMMON)
                .icon("minecraft:prismarine_crystals").maxRank(5)
                .attrAdd("irons_spellbooks:cooldown_reduction", 0.03)
                .desc(r -> "+" + (r * 3) + "% Spell Cooldown Reduction and +" + (r * 8) + "% Support buff duration.")
                .build());

        // Uncommon (30%)
        reg(SkillPerk.builder("magic_quick_chant", "Quick Chant", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:clock").maxRank(5)
                .attrAdd("irons_spellbooks:cast_time_reduction", 0.045)
                .desc(r -> "+" + String.format("%.1f", r * 4.5) + "% faster Spell Cast Speed.")
                .build());
        reg(SkillPerk.builder("magic_deep_reservoir", "Deep Reservoir", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:lapis_block").maxRank(5)
                .attrMultBase("irons_spellbooks:max_mana", 0.10)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.max_mana", 0.10)
                .desc(r -> "+" + (r * 10) + "% Max Mana for sustained spellcasting.")
                .build());
        reg(SkillPerk.builder("magic_archmage_focus", "Archmage Focus", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.UNCOMMON)
                .icon("minecraft:enchanted_book").maxRank(5)
                .attrMultBase("irons_spellbooks:spell_power", 0.05)
                .attrMultBase("puffish_attributes:magic_damage", 0.05)
                .attrAdd("ars_nouveau:ars_nouveau.perk.spell_damage", 0.75)
                .desc(r -> "+" + (r * 5) + "% Spell Power and Magic Damage.")
                .build());
        reg(SkillPerk.builder("magic_soothing_light", "Soothing Light", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.UNCOMMON)
                .icon("minecraft:golden_apple").maxRank(4)
                .desc(r -> "Healing spells restore +" + (r * 10) + "% more HP and grant the healed target Speed I for 4s.")
                .build());
        reg(SkillPerk.builder("magic_summon_vigor", "Minion Vigor", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.UNCOMMON)
                .icon("minecraft:golden_carrot").maxRank(4)
                .attrMultBase("irons_spellbooks:summon_damage", 0.08)
                .desc(r -> "Newly summoned minions gain Speed I, Resistance I, and +" + (r * 8) + "% Summon Damage.")
                .build());
        reg(SkillPerk.builder("magic_boon_echo", "Lingering Blessing", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.UNCOMMON)
                .icon("minecraft:bell").maxRank(4)
                .desc(r -> "Casting any buff or support spell grants nearby teammates within 10 blocks Speed I for " + (3 + r * 2) + "s.")
                .build());

        // Rare (20%)
        reg(SkillPerk.builder("magic_mana_siphon", "Soul Siphon", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.RARE)
                .icon("minecraft:soul_lantern").maxRank(4)
                .desc(r -> "Killing enemies with magic or summons restores " + (r * 10) + "% Mana and " + String.format("%.1f", r * 0.5) + " hearts.")
                .build());
        reg(SkillPerk.builder("magic_elemental_burn", "Arcane Scorch", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.RARE)
                .icon("minecraft:magma_cream").maxRank(4)
                .desc(r -> "Offensive magic hits scorch targets for 3s, dealing +" + (r * 7) + "% bonus magic damage over time.")
                .build());
        reg(SkillPerk.builder("magic_radiant_pulse", "Radiant Overflow", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.RARE)
                .icon("minecraft:glowstone_dust").maxRank(4)
                .desc(r -> "Casting a healing spell pulses a 7-block aura restoring " + (r * 2) + " HP to all nearby teammates.")
                .build());
        reg(SkillPerk.builder("magic_summon_siphon", "Soul-Link Pact", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.RARE)
                .icon("minecraft:soul_torch").maxRank(4)
                .desc(r -> "Your summons' hits have a " + (18 + r * 10) + "% chance to restore 4% Mana and 0.5 hearts to you.")
                .build());
        reg(SkillPerk.builder("magic_support_ward", "Aegis Chant", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.RARE)
                .icon("minecraft:heart_of_the_sea").maxRank(4)
                .desc(r -> "Casting any support/buff spell grants you and nearby teammates " + (r * 2) + " Absorption HP (8s cooldown).")
                .build());

        // Epic (5%)
        reg(SkillPerk.builder("magic_chain_spark", "Chain Conduit", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.EPIC)
                .icon("minecraft:lightning_rod").maxRank(4)
                .desc(r -> (16 + r * 8) + "% chance on spell damage to arc lightning to 2 nearby foes for " + (32 + r * 9) + "% damage.")
                .build());
        reg(SkillPerk.builder("magic_spell_crit", "Astral Surge", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.EPIC)
                .icon("minecraft:amethyst_cluster").maxRank(4)
                .desc(r -> (9 + r * 6) + "% chance for spells and magic attacks to critically strike for 1.60x damage.")
                .build());
        reg(SkillPerk.builder("magic_spell_echo_lvl", "Amplified Sigil", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.EPIC)
                .icon("minecraft:experience_bottle").maxRank(3)
                .desc(r -> (12 + r * 9) + "% chance when casting an Iron's Spell to empower it by +1 Spell Level.")
                .build());
        reg(SkillPerk.builder("magic_healing_cleanse", "Purifying Light", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.EPIC)
                .icon("minecraft:milk_bucket").maxRank(3)
                .desc(r -> "Healing spells grant Resistance I for " + (3 + r * 2) + "s and cleanse Poison, Wither, or Slowness from targets.")
                .build());
        reg(SkillPerk.builder("magic_summon_frenzy", "Pack Commander", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.EPIC)
                .icon("minecraft:totem_of_undying").maxRank(3)
                .attrMultBase("irons_spellbooks:summon_damage", 0.14)
                .desc(r -> "Summons deal +" + (r * 14) + "% damage and inflict Weakness I for 3s on hit.")
                .build());
        reg(SkillPerk.builder("magic_support_haste_aura", "Warhorn Resonance", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.EPIC)
                .icon("minecraft:goat_horn").maxRank(3)
                .desc(r -> "Casting any buff/support spell or warhorn grants nearby teammates Strength I and Haste I for " + (4 + r * 2) + "s.")
                .build());

        // Legendary (1% normal / Guaranteed 3-card draft every 5 levels!)
        reg(SkillPerk.builder("magic_leg_free_cast", "Zero-Cost Conduit", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:nether_star").maxRank(3)
                .desc(r -> (16 + (r - 1) * 14) + "% chance for Iron's Spells and Ars Nouveau spells to cast completely FREE of Mana.")
                .build());
        reg(SkillPerk.builder("magic_leg_astral_echo", "Astral Echo", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.LEGENDARY)
                .icon("minecraft:ender_pearl").maxRank(3)
                .desc(r -> (20 + (r - 1) * 15) + "% chance on spell hit to detonate a delayed Arcane Echo (0.4s later) for " + (40 + r * 12) + "% AoE damage.")
                .build());
        reg(SkillPerk.builder("magic_leg_overheal_sanctuary", "Sanctuary Light", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.LEGENDARY)
                .icon("minecraft:enchanted_golden_apple").maxRank(3)
                .desc(r -> "Healing spells heal +" + (r * 16) + "% more and convert excess healing on you or allies into up to " + (4 + r * 2) + " Absorption HP + Regen I.")
                .build());
        reg(SkillPerk.builder("magic_leg_sovereign_legion", "Sovereign Legion", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.LEGENDARY)
                .icon("minecraft:wither_skeleton_skull").maxRank(3)
                .attrMultBase("irons_spellbooks:summon_damage", 0.22)
                .desc(r -> "Summons deal +" + (r * 22) + "% damage, gain Resistance II, and heal you for " + r + " heart whenever a summon gets a kill.")
                .build());
        reg(SkillPerk.builder("magic_leg_soul_detonation", "Soul Detonation", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.LEGENDARY)
                .icon("minecraft:soul_lantern").maxRank(3)
                .desc(r -> "Your summons' hits have a " + (18 + r * 10) + "% chance to unleash a 3.5-block arcane nova dealing " + (4 + r * 3) + " magic damage.")
                .build());
        reg(SkillPerk.builder("magic_leg_rallying_hymn", "Archon's Chorus", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.LEGENDARY)
                .icon("minecraft:beacon").maxRank(3)
                .desc(r -> "Casting any buff/support spell or warhorn grants teammates within 12 blocks Resistance I, Speed II, and " + (2 + r * 2) + " Absorption HP for 8s.")
                .build());
        reg(SkillPerk.builder("magic_leg_leyline_heart", "Leyline Heart", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:amethyst_block").maxRank(3)
                .attrMultBase("irons_spellbooks:max_mana", 0.16)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.max_mana", 0.16)
                .attrMultBase("irons_spellbooks:mana_regen", 0.14)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.mana_regen", 0.14)
                .attrMultBase("irons_spellbooks:spell_power", 0.08)
                .attrMultBase("puffish_attributes:magic_damage", 0.08)
                .desc(r -> "Permanently +" + (r * 16) + "% Max Mana, +" + (r * 14) + "% Mana Regen, +" + (r * 8) + "% Spell Power, and +" + (r * 6) + "% Free Cast chance.")
                .build());
    }

    // =========================================================================
    // 4. DEFENSE (Armor & Vitality, Shieldcraft) — Carefully Rebalanced Commons!
    // =========================================================================
    private static void registerDefense() {
        // Common (44%) — balanced modest bumps (0.5 heart Vitality, 0.75 armor, etc.)
        reg(SkillPerk.builder("def_vitality", "Hardy Constitution", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.COMMON)
                .icon("minecraft:apple").maxRank(6)
                .attrAdd("minecraft:generic.max_health", 1.0)
                .desc(r -> "+" + r + " Max Health (+" + String.format("%.1f", r * 0.5) + " hearts).")
                .build());
        reg(SkillPerk.builder("def_reinforced_plate", "Reinforced Plating", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.COMMON)
                .icon("minecraft:iron_chestplate").maxRank(6)
                .attrAdd("minecraft:generic.armor", 0.75)
                .desc(r -> "+" + String.format("%.2f", r * 0.75) + " flat Armor.")
                .build());
        reg(SkillPerk.builder("def_tempered_steel", "Tempered Steel", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.COMMON)
                .icon("minecraft:iron_ingot").maxRank(5)
                .attrAdd("minecraft:generic.armor_toughness", 0.5)
                .desc(r -> "+" + String.format("%.1f", r * 0.5) + " Armor Toughness.")
                .build());
        reg(SkillPerk.builder("def_firm_footing", "Firm Footing", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.COMMON)
                .icon("minecraft:iron_boots").maxRank(5)
                .attrAdd("minecraft:generic.knockback_resistance", 0.06)
                .desc(r -> "+" + (r * 6) + "% Knockback Resistance.")
                .build());
        reg(SkillPerk.builder("def_shield_poise", "Sturdy Guard", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.COMMON)
                .icon("minecraft:shield").maxRank(5)
                .attrAdd("minecraft:generic.knockback_resistance", 0.05)
                .desc(r -> "Blocking with a shield reflects " + (r * 2) + " damage and grants +" + (r * 5) + "% Knockback Resistance.")
                .build());
        reg(SkillPerk.builder("def_mending_blood", "Mending Blood", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.COMMON)
                .icon("minecraft:golden_carrot").maxRank(5)
                .attrMultBase("puffish_attributes:natural_regeneration", 0.05)
                .desc(r -> "+" + (r * 5) + "% Natural Health Regeneration.")
                .build());

        // Uncommon (30%)
        reg(SkillPerk.builder("def_iron_heart", "Iron Heart", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.UNCOMMON)
                .icon("minecraft:golden_apple").maxRank(5)
                .attrAdd("minecraft:generic.max_health", 1.5)
                .desc(r -> "+" + String.format("%.1f", r * 1.5) + " Max Health.")
                .build());
        reg(SkillPerk.builder("def_bulwark_plate", "Steelmail", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.UNCOMMON)
                .icon("minecraft:diamond_chestplate").maxRank(5)
                .attrAdd("minecraft:generic.armor", 1.5)
                .attrAdd("minecraft:generic.armor_toughness", 0.75)
                .desc(r -> "+" + String.format("%.1f", r * 1.5) + " Armor and +" + String.format("%.2f", r * 0.75) + " Toughness.")
                .build());
        reg(SkillPerk.builder("def_warding_weave", "Warding Weave", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.UNCOMMON)
                .icon("minecraft:prismarine_shard").maxRank(5)
                .attrAdd("puffish_attributes:magic_resistance", 0.035)
                .desc(r -> "+" + String.format("%.1f", r * 3.5) + "% Magic Damage Resistance.")
                .build());
        reg(SkillPerk.builder("def_shield_mending", "Bulwark Mending", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.UNCOMMON)
                .icon("minecraft:shield").maxRank(4)
                .desc(r -> "Blocking an enemy hit with a shield restores " + String.format("%.1f", r * 0.5) + " hearts (1.5s cooldown).")
                .build());
        reg(SkillPerk.builder("def_shield_push", "Shield Repulse", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.UNCOMMON)
                .icon("minecraft:piston").maxRank(4)
                .desc(r -> "Blocking an attack knocks attackers back sharply and deals " + (2 + r * 2) + " bash damage.")
                .build());

        // Rare (20%)
        reg(SkillPerk.builder("def_titan_heart", "Titan Heart", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.RARE)
                .icon("minecraft:enchanted_golden_apple").maxRank(4)
                .attrAdd("minecraft:generic.max_health", 2.0)
                .desc(r -> "+" + (r * 2) + " Max Health (+" + r + " full heart" + (r > 1 ? "s" : "") + ").")
                .build());
        reg(SkillPerk.builder("def_spiked_mail", "Spiked Mail", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.RARE)
                .icon("minecraft:cactus").maxRank(4)
                .attrAdd("puffish_attributes:damage_reflection", 0.10)
                .desc(r -> "Reflects +" + (r * 10) + "% of incoming melee damage back at attackers.")
                .build());
        reg(SkillPerk.builder("def_stone_skin", "Stoneskin", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.RARE)
                .icon("minecraft:obsidian").maxRank(4)
                .attrAdd("puffish_attributes:resistance", 0.035)
                .desc(r -> "+" + String.format("%.1f", r * 3.5) + "% Damage Resistance against all damage types.")
                .build());
        reg(SkillPerk.builder("def_shield_bash", "Counter-Guard", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.RARE)
                .icon("minecraft:iron_sword").maxRank(4)
                .desc(r -> "Blocking with a shield inflicts Weakness I for 3s, deals " + (3 + r * 3) + " counter damage, and restores 25% shield durability.")
                .build());
        reg(SkillPerk.builder("def_shield_brace", "Shield Brace", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.RARE)
                .icon("minecraft:netherite_chestplate").maxRank(4)
                .desc(r -> "While holding a shield in either hand, take " + (4 + r * 3) + "% less damage from all sources.")
                .build());

        // Epic (5%)
        reg(SkillPerk.builder("def_reactive_shield", "Reactive Aegis", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.EPIC)
                .icon("minecraft:netherite_chestplate").maxRank(3)
                .desc(r -> "Taking a heavy hit grants " + (r * 3) + " Absorption HP for 6s (12s cooldown).")
                .build());
        reg(SkillPerk.builder("def_last_stand", "Last Stand", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.EPIC)
                .icon("minecraft:totem_of_undying").maxRank(3)
                .desc(r -> "While below 40% HP, take " + (12 + r * 7) + "% less damage and gain Regeneration I.")
                .build());
        reg(SkillPerk.builder("def_guardian_aura", "Vanguard Aura", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.EPIC)
                .icon("minecraft:bell").maxRank(3)
                .desc(r -> "Nearby teammates within 10 blocks take " + (5 + r * 3) + "% less damage while standing near you.")
                .build());
        reg(SkillPerk.builder("def_shield_shockwave", "Shockwave Parry", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.EPIC)
                .icon("minecraft:shield").maxRank(3)
                .desc(r -> "Blocking an attack releases a 4-block shockwave slowing nearby foes (Slowness II 3s) and granting " + (r * 2) + " Absorption HP.")
                .build());
        reg(SkillPerk.builder("def_unstoppable", "Unstoppable", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.EPIC)
                .icon("minecraft:netherite_boots").maxRank(3)
                .attrAdd("minecraft:generic.armor_toughness", 1.5)
                .desc(r -> "Immune to Slowness while above 50% HP and +" + String.format("%.1f", r * 1.5) + " Armor Toughness.")
                .build());

        // Legendary (1% normal / Guaranteed 3-card draft every 5 levels!)
        reg(SkillPerk.builder("def_leg_ghost_step", "Ghost Step", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.LEGENDARY)
                .icon("minecraft:chorus_fruit").maxRank(3)
                .desc(r -> (8 + (r - 1) * 8) + "% chance when struck to phase through the hit and take ZERO damage.")
                .build());
        reg(SkillPerk.builder("def_leg_undying_resolve", "Undying Resolve", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.LEGENDARY)
                .icon("minecraft:totem_of_undying").maxRank(3)
                .desc(r -> "Once every " + (155 - r * 20) + "s, lethal damage leaves you at 4 HP with 3s of Resistance IV and 8 Absorption HP.")
                .build());
        reg(SkillPerk.builder("def_leg_mirror_aegis", "Mirror Aegis", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.LEGENDARY)
                .icon("minecraft:shield").maxRank(3)
                .desc(r -> "Blocking an attack with a shield reflects " + (80 + r * 35) + "% of the blocked damage in a 4-block blast and grants 4 Absorption HP.")
                .build());
        reg(SkillPerk.builder("def_leg_bastion_wall", "Unbreakable Bastion", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.LEGENDARY)
                .icon("minecraft:diamond_block").maxRank(3)
                .desc(r -> "While holding a shield: +" + (r * 6) + "% All Resistance, and blocking heals " + r + " heart and grants nearby allies Resistance I (5s).")
                .build());
        reg(SkillPerk.builder("def_leg_immortal_bulwark", "Immortal Bulwark", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.LEGENDARY)
                .icon("minecraft:nether_star").maxRank(3)
                .attrAdd("minecraft:generic.max_health", 4.0)
                .attrAdd("minecraft:generic.armor", 2.0)
                .attrAdd("puffish_attributes:resistance", 0.045)
                .desc(r -> "Permanently +" + (r * 4) + " Max Health, +" + (r * 2) + " Armor, +" + String.format("%.1f", r * 4.5) + "% Resistance, and +" + (r * 4) + "% Hit Negation.")
                .build());
        reg(SkillPerk.builder("def_leg_vanguard_oath", "Vanguard's Oath", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.LEGENDARY)
                .icon("minecraft:beacon").maxRank(3)
                .desc(r -> "Allies within 12 blocks take " + (6 + r * 4) + "% less damage; when an ally takes a heavy hit, you both gain Regen II for 4s (8s CD).")
                .build());
    }
}
