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
     * Rolls 3 distinct perk offers for a level-up, reroll, or respec draft.
     *
     * <p>Passing {@code null} for both {@code weaponSubcategory} and {@code pickedSubcategory}
     * disables subcategory affinity weighting so all eligible perks in each rolled rarity bucket
     * are chosen uniformly at random across every subtrack (used for targeted rerolls and respecs).
     *
     * @param category          Combat track being rolled
     * @param levelReached      1..50; every 5th level guarantees 3 Legendary choices
     * @param currentRanks      Player's current perk ranks (maxed perks are skipped)
     * @param weaponSubcategory Optional strong affinity signal from held/recently used weapon, spell, or shield ({@code null} for unweighted random)
     * @param pickedSubcategory Optional mild affinity signal from the player's most recently picked perk ({@code null} for unweighted random)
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

        // Fallback if player somehow maxed nearly all Legendaries in this track:
        // pull from unmaxed Epics first, then any remaining unmaxed perks in this category.
        // NEVER re-add perks that are already at maxRank!
        if (legendaryDraft && pool.size() < 3) {
            for (SkillPerk perk : allCat) {
                if (excludePerkId != null && !excludePerkId.isEmpty() && perk.id.equals(excludePerkId)) continue;
                int rank = currentRanks.getOrDefault(perk.id, 0);
                if (rank < perk.maxRank && perk.rarity == SkillRarity.EPIC && !pool.contains(perk)) {
                    pool.add(perk);
                }
            }
        }

        if (pool.size() < 3) {
            for (SkillPerk perk : allCat) {
                if (excludePerkId != null && !excludePerkId.isEmpty() && perk.id.equals(excludePerkId)) continue;
                int rank = currentRanks.getOrDefault(perk.id, 0);
                if (rank < perk.maxRank && !pool.contains(perk)) {
                    pool.add(perk);
                }
            }
        }

        if (pool.isEmpty()) {
            return Collections.emptyList();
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
        if (weaponSub == null && pickedSub == null) {
            return candidates.get(rng.nextInt(candidates.size()));
        }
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
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Melee Damage.")
                .build());
        reg(SkillPerk.builder("melee_swift_hands", "Swift Hands", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.COMMON)
                .icon("minecraft:golden_sword").maxRank(6)
                .attrMultBase("minecraft:generic.attack_speed", 0.03)
                .desc(r -> "+" + (r * 3) + "% Attack Speed.")
                .build());
        reg(SkillPerk.builder("melee_heavy_blow", "Weighted Swing", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.COMMON)
                .icon("minecraft:iron_axe").maxRank(5)
                .attrMultBase("epicfight:impact", 0.04)
                .desc(r -> "+" + (r * 4) + "% Stagger Impact & +" + (r * 3) + "% Heavy Weapon dmg.")
                .build());
        reg(SkillPerk.builder("melee_reach_poise", "Longarm Balance", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.COMMON)
                .icon("minecraft:trident").maxRank(5)
                .attrMultBase("puffish_attributes:armor_shred", 0.025)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Armor Shred & +" + (r * 3) + "% Polearm/Scythe dmg.")
                .build());
        reg(SkillPerk.builder("melee_battle_stride", "Battle Stride", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:leather_boots").maxRank(5)
                .attrMultBase("puffish_attributes:sprinting_speed", 0.025)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Sprint Speed.")
                .build());
        reg(SkillPerk.builder("melee_steady_stamina", "Combat Breathing", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:feather").maxRank(5)
                .attrMultBase("epicfight:stamina_regen", 0.05)
                .desc(r -> "+" + (r * 5) + "% Epic Fight Stamina Regen.")
                .build());
        reg(SkillPerk.builder("melee_heavy_poise", "Iron Grip", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.COMMON)
                .icon("minecraft:iron_block").maxRank(5)
                .attrAdd("minecraft:generic.knockback_resistance", 0.05)
                .desc(r -> "+" + (r * 3) + "% Heavy Weapon dmg & +" + (r * 5) + "% Knockback Res.")
                .build());
        reg(SkillPerk.builder("melee_fast_footwork", "Duelist's Step", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.COMMON)
                .icon("minecraft:feather").maxRank(5)
                .attrMultBase("minecraft:generic.movement_speed", 0.025)
                .desc(r -> "+" + (r * 3) + "% Fast Blade/Fist dmg & +" + String.format("%.1f", r * 2.5) + "% Move Spd.")
                .build());
        reg(SkillPerk.builder("melee_reach_stride", "Lancer's Reach", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.COMMON)
                .icon("minecraft:stick").maxRank(5)
                .attrAdd("minecraft:player.entity_interaction_range", 0.12)
                .desc(r -> "+" + String.format("%.2f", r * 0.12) + "b Attack Reach & +" + String.format("%.1f", r * 2.5) + "% Polearm dmg.")
                .build());
        reg(SkillPerk.builder("melee_spellblade_edge", "Runic Edge", SkillCategory.MELEE, PerkSubcategory.MELEE_SPELLBLADE, SkillRarity.COMMON)
                .icon("minecraft:amethyst_shard").maxRank(5)
                .attrMultBase("irons_spellbooks:max_mana", 0.04)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.max_mana", 0.04)
                .desc(r -> "+" + (r * 3) + "% Spellblade dmg & +" + (r * 4) + "% Max Mana.")
                .build());
        reg(SkillPerk.builder("melee_spellblade_flow", "Channeling Strikes", SkillCategory.MELEE, PerkSubcategory.MELEE_SPELLBLADE, SkillRarity.COMMON)
                .icon("minecraft:lapis_lazuli").maxRank(5)
                .desc(r -> "Spellblade hits restore " + (r * 2) + "% Mana (1.5s CD) & +" + (r * 2) + "% dmg.")
                .build());

        // Uncommon (30%)
        reg(SkillPerk.builder("melee_heavy_heft", "Sundering Heft", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.UNCOMMON)
                .icon("minecraft:diamond_axe").maxRank(5)
                .attrMultBase("puffish_attributes:armor_shred", 0.03)
                .desc(r -> "+" + (r * 5) + "% Heavy Weapon dmg & +" + (r * 3) + "% Armor Shred.")
                .build());
        reg(SkillPerk.builder("melee_heavy_breaker", "Guard Breaker", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.UNCOMMON)
                .icon("minecraft:iron_pickaxe").maxRank(4)
                .attrMultBase("puffish_attributes:toughness_shred", 0.04)
                .desc(r -> "+" + (r * 5) + "% Heavy dmg vs armored foes & +" + (r * 4) + "% Toughness Shred.")
                .build());
        reg(SkillPerk.builder("melee_fast_edge", "Razor Tempo", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.UNCOMMON)
                .icon("minecraft:shears").maxRank(5)
                .attrMultBase("minecraft:generic.attack_speed", 0.04)
                .desc(r -> "+" + (r * 5) + "% Fast Blade/Gauntlet dmg & +" + (r * 4) + "% Atk Speed.")
                .build());
        reg(SkillPerk.builder("melee_fast_flurry", "Relentless Flurry", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.UNCOMMON)
                .icon("minecraft:sugar").maxRank(5)
                .attrMultBase("epicfight:stamina_regen", 0.05)
                .desc(r -> "+" + (r * 4) + "% Fast Blade/Fist dmg & +" + (r * 5) + "% Stamina Regen.")
                .build());
        reg(SkillPerk.builder("melee_reach_thrust", "Piercing Thrust", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.UNCOMMON)
                .icon("minecraft:arrow").maxRank(5)
                .attrAdd("epicfight:armor_negation", 3.5)
                .desc(r -> "+" + (r * 5) + "% Polearm/Scythe dmg & +" + String.format("%.1f", r * 3.5) + "% Armor Negation.")
                .build());
        reg(SkillPerk.builder("melee_reach_reap", "Reaping Arc", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.UNCOMMON)
                .icon("minecraft:iron_hoe").maxRank(4)
                .attrAdd("minecraft:generic.sweeping_damage_ratio", 0.08)
                .desc(r -> "+" + (r * 4) + "% Polearm/Scythe dmg & +" + (r * 8) + "% Sweeping Ratio.")
                .build());
        reg(SkillPerk.builder("melee_spellblade_power", "Arcane Bladework", SkillCategory.MELEE, PerkSubcategory.MELEE_SPELLBLADE, SkillRarity.UNCOMMON)
                .icon("minecraft:enchanted_book").maxRank(5)
                .attrMultBase("irons_spellbooks:spell_power", 0.02)
                .attrAdd("ars_nouveau:ars_nouveau.perk.spell_damage", 0.25)
                .desc(r -> "+" + (r * 4) + "% Spellblade dmg & +" + (r * 2) + "% Spell Power.")
                .build());
        reg(SkillPerk.builder("melee_vampiric_strikes", "Vampiric Edge", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:redstone").maxRank(4)
                .attrMultBase("puffish_attributes:life_steal", 0.008)
                .desc(r -> "+" + String.format("%.1f", r * 0.8) + "% Melee Life Steal.")
                .build());
        reg(SkillPerk.builder("melee_savage_edge", "Tempered Steel", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:diamond_sword").maxRank(5)
                .attrMultBase("puffish_attributes:melee_damage", 0.045)
                .desc(r -> "+" + String.format("%.1f", r * 4.5) + "% Melee Damage.")
                .build());

        // Rare (20%)
        reg(SkillPerk.builder("melee_executioner", "Executioner", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.RARE)
                .icon("minecraft:netherite_axe").maxRank(4)
                .desc(r -> "+" + (r * 10) + "% Melee dmg vs enemies below 35% HP.")
                .build());
        reg(SkillPerk.builder("melee_berserker_blood", "Bloodlust", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.RARE)
                .icon("minecraft:crimson_fungus").maxRank(4)
                .desc(r -> "Up to +" + (r * 8) + "% Melee dmg as your HP drops below 70%.")
                .build());
        reg(SkillPerk.builder("melee_serrated_bleed", "Serrated Wounds", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.RARE)
                .icon("minecraft:flint").maxRank(4)
                .desc(r -> (14 + r * 8) + "% hit chance (2x Fast Blades) to Bleed (" + (2 + r * 2) + " dmg/3s).")
                .build());
        reg(SkillPerk.builder("melee_fast_backstab", "Shadowstep Strike", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.RARE)
                .icon("minecraft:ender_pearl").maxRank(4)
                .desc(r -> "+" + (r * 10) + "% Fast Blade/Fist dmg while sprinting or from behind.")
                .build());
        reg(SkillPerk.builder("melee_heavy_crush", "Crushing Blows", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.RARE)
                .icon("minecraft:anvil").maxRank(4)
                .attrMultBase("puffish_attributes:toughness_shred", 0.04)
                .desc(r -> "Heavy hits: +" + (r * 7) + "% dmg & " + (15 + r * 10) + "% Slow/Weaken (2.5s).")
                .build());
        reg(SkillPerk.builder("melee_heavy_quake", "Seismic Follow-Through", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.RARE)
                .icon("minecraft:deepslate").maxRank(4)
                .desc(r -> "Heavy kills unleash 3.2b tremor (" + (3 + r * 2) + " dmg & Slow II 2.5s).")
                .build());
        reg(SkillPerk.builder("melee_reach_zone", "Keep At Bay", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.RARE)
                .icon("minecraft:trident").maxRank(4)
                .desc(r -> "Long Reach: +" + (r * 9) + "% dmg at 2.4+ blocks & knockback.")
                .build());
        reg(SkillPerk.builder("melee_reach_phalanx", "Phalanx Brace", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.RARE)
                .icon("minecraft:iron_chestplate").maxRank(4)
                .desc(r -> "Holding a Polearm/Scythe: -" + (r * 3) + "% damage taken from nearby foes.")
                .build());
        reg(SkillPerk.builder("melee_spellblade_rend", "Runic Sundering", SkillCategory.MELEE, PerkSubcategory.MELEE_SPELLBLADE, SkillRarity.RARE)
                .icon("minecraft:amethyst_cluster").maxRank(4)
                .desc(r -> "Spellblade hits deal +" + (r * 6) + "% dmg & apply Arcane Scorch (" + (2 + r * 2) + " dmg/3s).")
                .build());
        reg(SkillPerk.builder("melee_giant_slayer", "Giant Slayer", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.RARE)
                .icon("minecraft:wither_skeleton_skull").maxRank(4)
                .desc(r -> "+" + (r * 9) + "% Melee dmg vs Bosses & 80+ max HP foes.")
                .build());

        // Epic (5%)
        reg(SkillPerk.builder("melee_sweeping_cleave", "Sweeping Cleave", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.EPIC)
                .icon("minecraft:netherite_sword").maxRank(4)
                .desc(r -> "Melee cleaves " + (20 + r * 9) + "% dmg in 2.8b (3.4b Heavy/Reach).")
                .build());
        reg(SkillPerk.builder("melee_heavy_juggernaut", "Juggernaut's Swing", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.EPIC)
                .icon("minecraft:netherite_axe").maxRank(3)
                .desc(r -> "Heavy hits: +" + (r * 6) + "% dmg & grant +" + (r * 2) + " Abs HP (4s CD).")
                .build());
        reg(SkillPerk.builder("melee_brutal_crit", "Brutal Criticals", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.EPIC)
                .icon("minecraft:blaze_powder").maxRank(4)
                .desc(r -> (8 + r * 6) + "% melee crit chance for 1.60x damage.")
                .build());
        reg(SkillPerk.builder("melee_fast_hemorrhage", "Crimson Rupture", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.EPIC)
                .icon("minecraft:redstone_block").maxRank(3)
                .desc(r -> "Fast Blades vs Bleeding foes: +" + (r * 10) + "% dmg & heal 0.5h (2s CD).")
                .build());
        reg(SkillPerk.builder("melee_momentum", "Relentless Momentum", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.EPIC)
                .icon("minecraft:sugar").maxRank(3)
                .desc(r -> "Melee kills grant Speed II & Strength I (" + (2 + r * 2) + "s).")
                .build());
        reg(SkillPerk.builder("melee_reach_impale", "Impaling Sweep", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.EPIC)
                .icon("minecraft:iron_sword").maxRank(3)
                .desc(r -> "Polearms: +" + (r * 8) + "% armor shred, heal " + String.format("%.1f", r * 0.5) + " hearts on crit/multi-hit.")
                .build());
        reg(SkillPerk.builder("melee_reach_vortex", "Scythe Tempest", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.EPIC)
                .icon("minecraft:diamond_hoe").maxRank(3)
                .attrMultBase("epicfight:stamina_regen", 0.08)
                .desc(r -> "Polearm kills grant Haste I (" + (3 + r) + "s) & +" + (r * 8) + "% Stamina Regen.")
                .build());
        reg(SkillPerk.builder("melee_spellblade_surge", "Spellstrike Surge", SkillCategory.MELEE, PerkSubcategory.MELEE_SPELLBLADE, SkillRarity.EPIC)
                .icon("minecraft:ender_eye").maxRank(3)
                .desc(r -> "Every 4th Spellblade hit: 3.2b arcane burst (" + (35 + r * 12) + "% magic AoE).")
                .build());
        reg(SkillPerk.builder("melee_spellblade_flux", "Arcane Flux", SkillCategory.MELEE, PerkSubcategory.MELEE_SPELLBLADE, SkillRarity.EPIC)
                .icon("minecraft:amethyst_shard").maxRank(3)
                .attrMultBase("irons_spellbooks:spell_power", 0.04)
                .attrAdd("ars_nouveau:ars_nouveau.perk.spell_damage", 0.45)
                .attrMultBase("minecraft:generic.attack_speed", 0.04)
                .desc(r -> "+" + (r * 4) + "% Spell Power, +" + String.format("%.2f", r * 0.45) + " Ars Dmg & +" + (r * 4) + "% Atk Spd.")
                .build());

        // Legendary (1% normal / Guaranteed 3-card draft every 5 levels!)
        reg(SkillPerk.builder("melee_leg_double_strike", "Twin Echo Strike", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.LEGENDARY)
                .icon("minecraft:netherite_sword").maxRank(3)
                .desc(r -> (12 + (r - 1) * 8) + "% chance to echo a second melee hit (" + (40 + (r - 1) * 10) + "% dmg).")
                .build());
        reg(SkillPerk.builder("melee_leg_colossus_slam", "Colossus Shatter", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.LEGENDARY)
                .icon("minecraft:netherite_axe").maxRank(3)
                .desc(r -> "Every 3rd Heavy hit: 3.8b shockwave (" + (50 + r * 15) + "% AoE + Slow II).")
                .build());
        reg(SkillPerk.builder("melee_leg_titan_cleaver", "Worldbreaker Cleave", SkillCategory.MELEE, PerkSubcategory.MELEE_HEAVY, SkillRarity.LEGENDARY)
                .icon("minecraft:mace").maxRank(3)
                .attrAdd("epicfight:armor_negation", 10.0)
                .desc(r -> "Heavy weapons: +" + (r * 12) + "% dmg vs bosses & +" + (r * 10) + "% Armor Negation.")
                .build());
        reg(SkillPerk.builder("melee_leg_phantom_flurry", "Blade Dance", SkillCategory.MELEE, PerkSubcategory.MELEE_FAST, SkillRarity.LEGENDARY)
                .icon("minecraft:diamond_sword").maxRank(3)
                .desc(r -> "Fast Blade hits stack up to +" + (r * 8) + "% Atk Spd & +" + (r * 7) + "% dmg (4s).")
                .build());
        reg(SkillPerk.builder("melee_leg_spear_tempest", "Longarm Skewer", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.LEGENDARY)
                .icon("minecraft:trident").maxRank(3)
                .desc(r -> "Polearms/Scythes pierce 4.5b ahead for +" + (r * 14) + "% line dmg.")
                .build());
        reg(SkillPerk.builder("melee_leg_spellblade_overload", "Aetheric Overdrive", SkillCategory.MELEE, PerkSubcategory.MELEE_SPELLBLADE, SkillRarity.LEGENDARY)
                .icon("minecraft:amethyst_block").maxRank(3)
                .attrMultBase("irons_spellbooks:spell_power", 0.04)
                .desc(r -> "Spellblades deal +" + (r * 12) + "% bonus dmg scaled by Mana & restore " + (r * 6) + "% Mana on kill.")
                .build());
        reg(SkillPerk.builder("melee_leg_reaper_harvest", "Reaper's Harvest", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:netherite_hoe").maxRank(3)
                .desc(r -> "Melee deals +" + String.format("%.1f", r * 3.5) + "% missing HP & heals " + r + (r == 1 ? " heart" : " hearts") + " on kill.")
                .build());
        reg(SkillPerk.builder("melee_leg_grandmaster", "Grandmaster's Tempo", SkillCategory.MELEE, PerkSubcategory.MELEE_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:nether_star").maxRank(3)
                .attrMultBase("puffish_attributes:melee_damage", 0.10)
                .attrMultBase("minecraft:generic.attack_speed", 0.08)
                .attrAdd("epicfight:armor_negation", 8.0)
                .desc(r -> "+" + (r * 10) + "% Melee Dmg, +" + (r * 8) + "% Atk Spd & +" + (r * 8) + "% Armor Negation.")
                .build());
        reg(SkillPerk.builder("melee_leg_runeblade_sovereign", "Runeblade Sovereign", SkillCategory.MELEE, PerkSubcategory.MELEE_SPELLBLADE, SkillRarity.LEGENDARY)
                .icon("minecraft:echo_shard").maxRank(3)
                .attrMultBase("puffish_attributes:melee_damage", 0.06)
                .attrMultBase("irons_spellbooks:spell_power", 0.06)
                .attrMultBase("irons_spellbooks:max_mana", 0.08)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.max_mana", 0.08)
                .desc(r -> "+" + (r * 6) + "% Melee Dmg, +" + (r * 6) + "% Spell Power & +" + (r * 8) + "% Max Mana.")
                .build());
        reg(SkillPerk.builder("melee_leg_horizon_lance", "Horizon Lancer", SkillCategory.MELEE, PerkSubcategory.MELEE_REACH, SkillRarity.LEGENDARY)
                .icon("minecraft:breeze_rod").maxRank(3)
                .attrAdd("minecraft:player.entity_interaction_range", 0.18)
                .attrMultBase("puffish_attributes:melee_damage", 0.06)
                .attrMultBase("puffish_attributes:armor_shred", 0.05)
                .desc(r -> "+" + String.format("%.2f", r * 0.18) + " Reach, +" + (r * 6) + "% Melee Dmg & +" + (r * 5) + "% Armor Shred.")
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
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Ranged Damage (all ranged weapons).")
                .build());
        reg(SkillPerk.builder("ranged_quick_draw", "Quick Draw", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.COMMON)
                .icon("minecraft:bow").maxRank(6)
                .desc(r -> "+" + (r * 6) + "% Bow & Crossbow charge speed.")
                .build());
        reg(SkillPerk.builder("ranged_rifled_barrel", "Rifled Barrel", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.COMMON)
                .icon("minecraft:iron_nugget").maxRank(6)
                .attrMultBase("puffish_attributes:ranged_resistance_shred", 0.025)
                .desc(r -> "+" + (r * 3) + "% Firearm/Cannon dmg & +" + String.format("%.1f", r * 2.5) + "% Ranged Shred.")
                .build());
        reg(SkillPerk.builder("ranged_balanced_grip", "Balanced Throw", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.COMMON)
                .icon("minecraft:flint").maxRank(5)
                .desc(r -> "+" + (r * 4) + "% Thrown Weapon damage.")
                .build());
        reg(SkillPerk.builder("ranged_high_velocity", "High Velocity", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.COMMON)
                .icon("minecraft:spectral_arrow").maxRank(5)
                .attrMultBase("puffish_attributes:bow_projectile_speed", 0.06)
                .attrMultBase("puffish_attributes:crossbow_projectile_speed", 0.06)
                .desc(r -> "+" + (r * 6) + "% Bow & Crossbow projectile speed.")
                .build());
        reg(SkillPerk.builder("ranged_light_step", "Ranger's Stride", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:rabbit_foot").maxRank(5)
                .attrMultBase("minecraft:generic.movement_speed", 0.025)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Movement Speed.")
                .build());
        reg(SkillPerk.builder("ranged_firearm_recoil", "Compensated Muzzle", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.COMMON)
                .icon("minecraft:iron_ingot").maxRank(5)
                .attrMultBase("minecraft:generic.movement_speed", 0.02)
                .desc(r -> "+" + (r * 3) + "% Ballistic Firearm dmg & +" + (r * 2) + "% Move Speed.")
                .build());
        reg(SkillPerk.builder("ranged_energy_capacitor", "Overclocked Cell", SkillCategory.RANGED, PerkSubcategory.RANGED_ENERGY_HEAVY, SkillRarity.COMMON)
                .icon("minecraft:redstone").maxRank(5)
                .desc(r -> "+" + String.format("%.1f", r * 3.5) + "% Heavy Ordnance & Laser damage.")
                .build());
        reg(SkillPerk.builder("ranged_energy_cooling", "Thermal Venting", SkillCategory.RANGED, PerkSubcategory.RANGED_ENERGY_HEAVY, SkillRarity.COMMON)
                .icon("minecraft:copper_ingot").maxRank(5)
                .attrMultBase("puffish_attributes:ranged_resistance_shred", 0.025)
                .desc(r -> "-" + (r * 6) + "% Ordnance/Laser cooldown & +" + String.format("%.1f", r * 2.5) + "% Ranged Shred.")
                .build());
        reg(SkillPerk.builder("ranged_thrown_velocity", "Aerodynamic Spin", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.COMMON)
                .icon("minecraft:feather").maxRank(5)
                .attrMultBase("puffish_attributes:sprinting_speed", 0.025)
                .desc(r -> "+" + (r * 4) + "% Thrown dmg & +" + String.format("%.1f", r * 2.5) + "% Sprint Speed.")
                .build());

        // Uncommon (30%)
        reg(SkillPerk.builder("ranged_heavy_bolts", "Marksman's Caliber", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:crossbow").maxRank(5)
                .attrMultBase("puffish_attributes:ranged_damage", 0.045)
                .desc(r -> "+" + String.format("%.1f", r * 4.5) + "% Ranged Damage.")
                .build());
        reg(SkillPerk.builder("ranged_skirmisher", "Skirmisher's Grace", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:leather_boots").maxRank(4)
                .attrMultBase("puffish_attributes:sprinting_speed", 0.03)
                .desc(r -> "+" + (r * 4) + "% Ranged dmg while moving/kiting & +" + (r * 3) + "% Sprint Spd.")
                .build());
        reg(SkillPerk.builder("ranged_ammo_saver", "Quiver Conservation", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.UNCOMMON)
                .icon("minecraft:bundle").maxRank(5)
                .desc(r -> (r * 10) + "% chance on bow shot to refund the arrow.")
                .build());
        reg(SkillPerk.builder("ranged_firearm_haste", "Quick Reloader", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.UNCOMMON)
                .icon("minecraft:gunpowder").maxRank(5)
                .desc(r -> "-" + (r * 8) + "% Firearm cooldown & +" + (r * 4) + "% Ballistic dmg.")
                .build());
        reg(SkillPerk.builder("ranged_firearm_hollow", "Hollow-Point Rounds", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.UNCOMMON)
                .icon("minecraft:gold_nugget").maxRank(4)
                .desc(r -> "Firearms: " + (16 + r * 8) + "% hit chance to Bleed (" + (2 + r * 2) + " dmg/3s).")
                .build());
        reg(SkillPerk.builder("ranged_energy_focus", "Focused Beam", SkillCategory.RANGED, PerkSubcategory.RANGED_ENERGY_HEAVY, SkillRarity.UNCOMMON)
                .icon("minecraft:blaze_powder").maxRank(5)
                .desc(r -> "+" + (r * 5) + "% Heavy Ordnance/Laser dmg & ignites targets 3s.")
                .build());
        reg(SkillPerk.builder("ranged_thrown_bleed", "Jagged Chakrams", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.UNCOMMON)
                .icon("minecraft:shears").maxRank(4)
                .desc(r -> "Thrown hits: +" + (r * 5) + "% dmg & " + (18 + r * 10) + "% chance to Bleed.")
                .build());
        reg(SkillPerk.builder("ranged_deadeye_charge", "Deadeye Tension", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.UNCOMMON)
                .icon("minecraft:spyglass").maxRank(4)
                .desc(r -> "+" + (r * 11) + "% Bow & Crossbow charge speed.")
                .build());

        // Rare (20%)
        reg(SkillPerk.builder("ranged_frost_tips", "Cryo Rounds", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.RARE)
                .icon("minecraft:packed_ice").maxRank(4)
                .desc(r -> (15 + r * 10) + "% ranged chill (Slow II 3s) for +" + (r * 2) + " bonus dmg.")
                .build());
        reg(SkillPerk.builder("ranged_longshot", "Long-Range Precision", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.RARE)
                .icon("minecraft:target").maxRank(4)
                .desc(r -> "Up to +" + (r * 10) + "% Ranged dmg by distance (max 24b).")
                .build());
        reg(SkillPerk.builder("ranged_hunter_mark", "Hunter's Mark", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.RARE)
                .icon("minecraft:glow_ink_sac").maxRank(3)
                .desc(r -> "Ranged hits mark foes 5s: +" + (5 + r * 4) + "% dmg from all allies.")
                .build());
        reg(SkillPerk.builder("ranged_point_blank", "Point-Blank Buckshot", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.RARE)
                .icon("minecraft:fire_charge").maxRank(4)
                .desc(r -> "Ballistic Firearms: +" + (r * 10) + "% dmg & knockback within 8b.")
                .build());
        reg(SkillPerk.builder("ranged_firearm_gunslinger", "Gunslinger's Rhythm", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.RARE)
                .icon("minecraft:clock").maxRank(4)
                .desc(r -> "Firearm kills grant Speed I (" + (2 + r * 2) + "s) & boost reload rhythm.")
                .build());
        reg(SkillPerk.builder("ranged_energy_melt", "Armor Meltdown", SkillCategory.RANGED, PerkSubcategory.RANGED_ENERGY_HEAVY, SkillRarity.RARE)
                .icon("minecraft:magma_cream").maxRank(4)
                .attrMultBase("puffish_attributes:ranged_resistance_shred", 0.04)
                .desc(r -> "Ordnance/Lasers: +" + (r * 8) + "% dmg vs armored/boss foes & Weakness I.")
                .build());
        reg(SkillPerk.builder("ranged_piercing_volley", "Piercing Shafts", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.RARE)
                .icon("minecraft:trident").maxRank(3)
                .desc(r -> "Arrows & bolts pierce +" + r + " extra target" + (r > 1 ? "s" : "") + ".")
                .build());
        reg(SkillPerk.builder("ranged_archery_barbed", "Barbed Broadheads", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.RARE)
                .icon("minecraft:flint").maxRank(4)
                .desc(r -> "Bow/Crossbow hits: " + (20 + r * 10) + "% chance to Bleed & Slow I (2.5s).")
                .build());
        reg(SkillPerk.builder("ranged_thrown_cripple", "Hamstring Toss", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.RARE)
                .icon("minecraft:cobweb").maxRank(4)
                .desc(r -> "Thrown hits inflict Slow II (2.5s) & +" + (r * 7) + "% dmg vs slowed foes.")
                .build());
        reg(SkillPerk.builder("ranged_thrown_recall", "Momentum Return", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.RARE)
                .icon("minecraft:ender_pearl").maxRank(4)
                .desc(r -> "Consecutive Thrown hits stack up to +" + (r * 6) + "% dmg (4s).")
                .build());

        // Epic (5%)
        reg(SkillPerk.builder("ranged_explosive_heads", "Explosive Payload", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.EPIC)
                .icon("minecraft:tnt").maxRank(4)
                .desc(r -> (12 + r * 7) + "% projectile chance for safe blast (" + (30 + r * 10) + "% splash).")
                .build());
        reg(SkillPerk.builder("ranged_pinpoint_crit", "Pinpoint Focus", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.EPIC)
                .icon("minecraft:ender_eye").maxRank(4)
                .desc(r -> (9 + r * 6) + "% ranged crit chance for 1.65x damage.")
                .build());
        reg(SkillPerk.builder("ranged_vampiric_quiver", "Siphoning Shots", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.EPIC)
                .icon("minecraft:glistering_melon_slice").maxRank(3)
                .desc(r -> "Ranged hits heal " + String.format("%.1f", r * 0.5) + " hearts (1s cooldown).")
                .build());
        reg(SkillPerk.builder("ranged_archery_eagle_eye", "Eagle-Eye Draw", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.EPIC)
                .icon("minecraft:spyglass").maxRank(3)
                .desc(r -> "Archery hits: +" + (r * 9) + "% dmg & +" + (r * 6) + "% crit chance.")
                .build());
        reg(SkillPerk.builder("ranged_archery_wind_step", "Gale Quiver", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.EPIC)
                .icon("minecraft:feather").maxRank(3)
                .desc(r -> "Bow/Crossbow kills grant Speed II & Jump I (" + (2 + r * 2) + "s).")
                .build());
        reg(SkillPerk.builder("ranged_armor_pierce_rounds", "Tungsten Rounds", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.EPIC)
                .icon("minecraft:netherite_ingot").maxRank(3)
                .attrMultBase("puffish_attributes:ranged_resistance_shred", 0.06)
                .desc(r -> "Firearms: +" + (r * 10) + "% dmg vs high-HP & +" + (r * 6) + "% Ranged Shred.")
                .build());
        reg(SkillPerk.builder("ranged_firearm_deadman", "Six-Shooter Showdown", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.EPIC)
                .icon("minecraft:gold_ingot").maxRank(3)
                .desc(r -> "Every 6th Ballistic hit crits for +" + (r * 18) + "% bonus damage.")
                .build());
        reg(SkillPerk.builder("ranged_energy_arc", "Arc Discharge", SkillCategory.RANGED, PerkSubcategory.RANGED_ENERGY_HEAVY, SkillRarity.EPIC)
                .icon("minecraft:lightning_rod").maxRank(3)
                .desc(r -> (16 + r * 8) + "% Ordnance/Laser hit chance to arc to 2 foes (45% dmg).")
                .build());
        reg(SkillPerk.builder("ranged_thrown_storm", "Whirling Cyclone", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.EPIC)
                .icon("minecraft:wind_charge").maxRank(3)
                .desc(r -> "Thrown hits cleave " + (28 + r * 8) + "% AoE dmg within 3.2b.")
                .build());
        reg(SkillPerk.builder("ranged_thrown_vampire", "Bloodstained Edge", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.EPIC)
                .icon("minecraft:redstone").maxRank(3)
                .desc(r -> "Thrown hits heal " + String.format("%.1f", r * 0.5) + "h (1.5s CD) & +" + (r * 8) + "% vs Bleeding.")
                .build());
        reg(SkillPerk.builder("ranged_energy_overdrive", "Plasma Overdrive", SkillCategory.RANGED, PerkSubcategory.RANGED_ENERGY_HEAVY, SkillRarity.EPIC)
                .icon("minecraft:glowstone_dust").maxRank(3)
                .attrMultBase("puffish_attributes:ranged_damage", 0.05)
                .attrMultBase("puffish_attributes:ranged_resistance_shred", 0.06)
                .desc(r -> "+" + (r * 5) + "% Ranged Dmg & +" + (r * 6) + "% Ranged Armor Shred.")
                .build());

        // Legendary (1% normal / Guaranteed 3-card draft every 5 levels!)
        reg(SkillPerk.builder("ranged_leg_rail_pierce", "Skewering Lance", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:spectral_arrow").maxRank(3)
                .desc(r -> "Arrows pierce +" + (r * 2) + " foes; all projectiles +" + (r * 12) + "% pierce dmg.")
                .build());
        reg(SkillPerk.builder("ranged_leg_twin_volley", "Twin Volley", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.LEGENDARY)
                .icon("minecraft:crossbow").maxRank(3)
                .desc(r -> (r >= 3 ? "100%" : (35 * r) + "%") + " bow/crossbow chance to fire 2 bonus split arrows.")
                .build());
        reg(SkillPerk.builder("ranged_leg_skyfall_rain", "Skyfall Barrage", SkillCategory.RANGED, PerkSubcategory.RANGED_ARCHERY, SkillRarity.LEGENDARY)
                .icon("minecraft:glowstone_dust").maxRank(3)
                .desc(r -> (22 + r * 12) + "% archery hit chance to rain starlight volley (3.5b AoE).")
                .build());
        reg(SkillPerk.builder("ranged_leg_ricochet", "Ricochet Barrage", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.LEGENDARY)
                .icon("minecraft:gold_nugget").maxRank(3)
                .desc(r -> (35 + (r - 1) * 30) + "% ranged hit chance to ricochet to a nearby foe (70% dmg).")
                .build());
        reg(SkillPerk.builder("ranged_leg_ordnance", "Cluster Ordnance", SkillCategory.RANGED, PerkSubcategory.RANGED_ENERGY_HEAVY, SkillRarity.LEGENDARY)
                .icon("minecraft:firework_rocket").maxRank(3)
                .desc(r -> (22 + r * 14) + "% Ordnance/Firearm/Thrown chance for safe cluster blast (60% AoE).")
                .build());
        reg(SkillPerk.builder("ranged_leg_ion_overcharge", "Hypernova Payload", SkillCategory.RANGED, PerkSubcategory.RANGED_ENERGY_HEAVY, SkillRarity.LEGENDARY)
                .icon("minecraft:beacon").maxRank(3)
                .desc(r -> "Every 4th Ordnance/Laser hit triggers 4.2b energy nova (" + (60 + r * 15) + "% AoE).")
                .build());
        reg(SkillPerk.builder("ranged_leg_phantom_return", "Phantom Volley", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.LEGENDARY)
                .icon("minecraft:trident").maxRank(3)
                .desc(r -> "Thrown: +" + (r * 16) + "% dmg & " + (35 + r * 20) + "% echo hit on a nearby foe.")
                .build());
        reg(SkillPerk.builder("ranged_leg_deadeye", "Apex Deadeye", SkillCategory.RANGED, PerkSubcategory.RANGED_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:nether_star").maxRank(3)
                .attrMultBase("puffish_attributes:ranged_damage", 0.10)
                .desc(r -> "+" + (r * 10) + "% Ranged Dmg, +" + (r * 15) + "% Reload Spd & +" + (r * 8) + "% Crit.")
                .build());
        reg(SkillPerk.builder("ranged_leg_ironclad_barrage", "Ironclad Barrage", SkillCategory.RANGED, PerkSubcategory.RANGED_FIREARMS, SkillRarity.LEGENDARY)
                .icon("minecraft:iron_nugget").maxRank(3)
                .attrMultBase("puffish_attributes:ranged_damage", 0.06)
                .attrMultBase("puffish_attributes:ranged_resistance_shred", 0.06)
                .attrMultBase("puffish_attributes:sprinting_speed", 0.04)
                .desc(r -> "+" + (r * 6) + "% Ranged Dmg, +" + (r * 6) + "% Ranged Shred & +" + (r * 4) + "% Sprint Spd.")
                .build());
        reg(SkillPerk.builder("ranged_leg_storm_javelin", "Storm Javelin", SkillCategory.RANGED, PerkSubcategory.RANGED_THROWN, SkillRarity.LEGENDARY)
                .icon("minecraft:heart_of_the_sea").maxRank(3)
                .attrMultBase("puffish_attributes:ranged_damage", 0.07)
                .attrMultBase("puffish_attributes:ranged_resistance_shred", 0.05)
                .attrMultBase("minecraft:generic.movement_speed", 0.04)
                .desc(r -> "+" + (r * 7) + "% Ranged Dmg, +" + (r * 5) + "% Ranged Shred & +" + (r * 4) + "% Move Spd.")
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
                .desc(r -> "+" + (r * 5) + "% Max Mana (Iron's Spells & Ars).")
                .build());
        reg(SkillPerk.builder("magic_arcane_flow", "Arcane Flow", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:amethyst_shard").maxRank(6)
                .attrMultBase("irons_spellbooks:mana_regen", 0.05)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.mana_regen", 0.05)
                .desc(r -> "+" + (r * 5) + "% Mana Regeneration.")
                .build());
        reg(SkillPerk.builder("magic_spell_weave", "Spell Weave", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.COMMON)
                .icon("minecraft:blaze_rod").maxRank(6)
                .attrMultBase("irons_spellbooks:spell_power", 0.015)
                .attrAdd("ars_nouveau:ars_nouveau.perk.spell_damage", 0.20)
                .desc(r -> "+" + String.format("%.1f", r * 1.5) + "% Spell Power & Magic Damage.")
                .build());
        reg(SkillPerk.builder("magic_mending_grace", "Mending Grace", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.COMMON)
                .icon("minecraft:glistering_melon_slice").maxRank(6)
                .attrMultBase("puffish_attributes:healing", 0.04)
                .desc(r -> "+" + (r * 6) + "% Healing Spell power & +" + (r * 4) + "% Healing received.")
                .build());
        reg(SkillPerk.builder("magic_summon_bond", "Conjurer's Bond", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.COMMON)
                .icon("minecraft:bone").maxRank(6)
                .attrMultBase("irons_spellbooks:summon_damage", 0.04)
                .desc(r -> "+" + (r * 4) + "% Summon & Minion Damage.")
                .build());
        reg(SkillPerk.builder("magic_ward_cadence", "Support Cadence", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.COMMON)
                .icon("minecraft:prismarine_crystals").maxRank(5)
                .attrAdd("irons_spellbooks:cooldown_reduction", 0.03)
                .desc(r -> "+" + (r * 3) + "% Spell CDR & +" + (r * 8) + "% Support buff duration.")
                .build());
        reg(SkillPerk.builder("magic_spell_haste", "Arcane Tempo", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.COMMON)
                .icon("minecraft:clock").maxRank(5)
                .attrAdd("irons_spellbooks:cast_time_reduction", 0.03)
                .attrAdd("irons_spellbooks:cooldown_reduction", 0.025)
                .desc(r -> "+" + (r * 3) + "% Cast Speed & +" + String.format("%.1f", r * 2.5) + "% Spell CDR.")
                .build());
        reg(SkillPerk.builder("magic_offense_pierce", "Aether Penetration", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.COMMON)
                .icon("minecraft:prismarine_shard").maxRank(5)
                .attrMultBase("irons_spellbooks:spell_power", 0.015)
                .attrMultBase("puffish_attributes:magic_resistance_shred", 0.025)
                .desc(r -> "+" + String.format("%.1f", r * 1.5) + "% Spell Power & +" + String.format("%.1f", r * 2.5) + "% Magic Shred.")
                .build());
        reg(SkillPerk.builder("magic_heal_efficiency", "Gentle Conduit", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.COMMON)
                .icon("minecraft:sweet_berries").maxRank(5)
                .attrMultBase("irons_spellbooks:mana_regen", 0.04)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.mana_regen", 0.04)
                .desc(r -> "+" + (r * 4) + "% Mana Regen & +" + (r * 5) + "% Healing Spell power.")
                .build());
        reg(SkillPerk.builder("magic_summon_haste", "Call of the Swarm", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.COMMON)
                .icon("minecraft:rotten_flesh").maxRank(5)
                .attrAdd("irons_spellbooks:cooldown_reduction", 0.035)
                .attrMultBase("irons_spellbooks:summon_damage", 0.03)
                .desc(r -> "+" + String.format("%.1f", r * 3.5) + "% Spell CDR & +" + (r * 3) + "% Summon dmg.")
                .build());
        reg(SkillPerk.builder("magic_support_stride", "Herald's March", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.COMMON)
                .icon("minecraft:feather").maxRank(5)
                .attrMultBase("minecraft:generic.movement_speed", 0.025)
                .attrAdd("irons_spellbooks:cooldown_reduction", 0.025)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Move Speed & +" + String.format("%.1f", r * 2.5) + "% Spell CDR.")
                .build());

        // Uncommon (30%)
        reg(SkillPerk.builder("magic_quick_chant", "Quick Chant", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:clock").maxRank(5)
                .attrAdd("irons_spellbooks:cast_time_reduction", 0.045)
                .desc(r -> "+" + String.format("%.1f", r * 4.5) + "% Spell Cast Speed.")
                .build());
        reg(SkillPerk.builder("magic_deep_reservoir", "Deep Reservoir", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:lapis_block").maxRank(5)
                .attrMultBase("irons_spellbooks:max_mana", 0.10)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.max_mana", 0.10)
                .desc(r -> "+" + (r * 10) + "% Max Mana.")
                .build());
        reg(SkillPerk.builder("magic_mana_shield", "Arcane Barrier", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.UNCOMMON)
                .icon("minecraft:amethyst_shard").maxRank(4)
                .attrMultBase("puffish_attributes:magic_resistance", 0.015)
                .attrMultBase("irons_spellbooks:max_mana", 0.06)
                .desc(r -> "+" + String.format("%.1f", r * 1.5) + "% Magic Res & +" + (r * 6) + "% Max Mana.")
                .build());
        reg(SkillPerk.builder("magic_archmage_focus", "Archmage Focus", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.UNCOMMON)
                .icon("minecraft:enchanted_book").maxRank(5)
                .attrMultBase("irons_spellbooks:spell_power", 0.025)
                .attrAdd("ars_nouveau:ars_nouveau.perk.spell_damage", 0.35)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Spell Power & Magic Damage.")
                .build());
        reg(SkillPerk.builder("magic_offense_frostbite", "Rime Conduit", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.UNCOMMON)
                .icon("minecraft:blue_ice").maxRank(4)
                .desc(r -> (16 + r * 8) + "% spell hit chance to chill foes (Slow II 3s & +" + (r * 2) + " dmg).")
                .build());
        reg(SkillPerk.builder("magic_soothing_light", "Soothing Light", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.UNCOMMON)
                .icon("minecraft:golden_apple").maxRank(4)
                .desc(r -> "Healing spells: +" + (r * 10) + "% HP & grant Speed I (4s).")
                .build());
        reg(SkillPerk.builder("magic_heal_vitality", "Blessed Vessel", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.UNCOMMON)
                .icon("minecraft:apple").maxRank(4)
                .attrAdd("minecraft:generic.max_health", 1.0)
                .attrMultBase("puffish_attributes:healing", 0.04)
                .desc(r -> "+" + r + " Max HP & +" + (r * 4) + "% Healing received.")
                .build());
        reg(SkillPerk.builder("magic_summon_vigor", "Minion Vigor", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.UNCOMMON)
                .icon("minecraft:golden_carrot").maxRank(4)
                .attrMultBase("irons_spellbooks:summon_damage", 0.06)
                .desc(r -> "Summons spawn with Speed I, Res I & +" + (r * 6) + "% dmg.")
                .build());
        reg(SkillPerk.builder("magic_summon_thorns", "Spiteful Minions", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.UNCOMMON)
                .icon("minecraft:cactus").maxRank(4)
                .desc(r -> "Summon hits: " + (18 + r * 8) + "% chance to Bleed (" + (2 + r * 2) + " dmg/3s).")
                .build());
        reg(SkillPerk.builder("magic_boon_echo", "Lingering Blessing", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.UNCOMMON)
                .icon("minecraft:bell").maxRank(4)
                .desc(r -> "Buff spells grant allies in 10b Speed I (" + (3 + r * 2) + "s).")
                .build());
        reg(SkillPerk.builder("magic_support_clarity", "Inspiring Aura", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.UNCOMMON)
                .icon("minecraft:lapis_lazuli").maxRank(4)
                .desc(r -> "Support spells restore " + (r * 6) + "% Mana to nearby allies (10b).")
                .build());

        // Rare (20%)
        reg(SkillPerk.builder("magic_mana_siphon", "Soul Siphon", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.RARE)
                .icon("minecraft:soul_lantern").maxRank(4)
                .desc(r -> "Magic/summon kills restore " + (r * 10) + "% Mana & " + String.format("%.1f", r * 0.5) + " hearts.")
                .build());
        reg(SkillPerk.builder("magic_overflow_focus", "Full-Well Surge", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.RARE)
                .icon("minecraft:experience_bottle").maxRank(4)
                .desc(r -> "Above 70% Mana: spells deal +" + (r * 7) + "% bonus damage.")
                .build());
        reg(SkillPerk.builder("magic_elemental_burn", "Arcane Scorch", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.RARE)
                .icon("minecraft:magma_cream").maxRank(4)
                .desc(r -> "Magic hits scorch 3s for +" + (r * 7) + "% DoT damage.")
                .build());
        reg(SkillPerk.builder("magic_offense_execute", "Arcane Shatter", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.RARE)
                .icon("minecraft:amethyst_cluster").maxRank(4)
                .desc(r -> "+" + (r * 9) + "% Magic dmg vs enemies below 40% HP.")
                .build());
        reg(SkillPerk.builder("magic_offense_giant", "Eldritch Ruin", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.RARE)
                .icon("minecraft:wither_skeleton_skull").maxRank(4)
                .desc(r -> "+" + (r * 8) + "% Magic dmg vs Bosses & 80+ max HP foes.")
                .build());
        reg(SkillPerk.builder("magic_radiant_pulse", "Radiant Overflow", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.RARE)
                .icon("minecraft:glowstone_dust").maxRank(4)
                .desc(r -> "Healing spells pulse 7b aura restoring " + (r * 2) + " HP to allies.")
                .build());
        reg(SkillPerk.builder("magic_heal_mend_ally", "Mercy's Reach", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.RARE)
                .icon("minecraft:golden_apple").maxRank(4)
                .desc(r -> "Healing spells also restore +" + (r * 2) + " HP to the lowest-HP ally within 12b.")
                .build());
        reg(SkillPerk.builder("magic_summon_siphon", "Soul-Link Pact", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.RARE)
                .icon("minecraft:soul_torch").maxRank(4)
                .desc(r -> (18 + r * 10) + "% summon hit chance to restore 4% Mana & 0.5 hearts.")
                .build());
        reg(SkillPerk.builder("magic_summon_fortitude", "Undying Minions", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.RARE)
                .icon("minecraft:iron_chestplate").maxRank(4)
                .desc(r -> "Summon hits grant summons Res I & +" + (r * 6) + "% dmg vs bosses.")
                .build());
        reg(SkillPerk.builder("magic_support_ward", "Aegis Chant", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.RARE)
                .icon("minecraft:heart_of_the_sea").maxRank(4)
                .desc(r -> "Support spells grant you & allies " + (r * 2) + " Abs HP (8s CD).")
                .build());
        reg(SkillPerk.builder("magic_support_bulwark", "Sanctified Chant", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.RARE)
                .icon("minecraft:shield").maxRank(4)
                .desc(r -> "Support spells grant nearby allies Resistance I (" + (3 + r * 2) + "s).")
                .build());

        // Epic (5%)
        reg(SkillPerk.builder("magic_chain_spark", "Chain Conduit", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.EPIC)
                .icon("minecraft:lightning_rod").maxRank(4)
                .desc(r -> (16 + r * 8) + "% spell chance to chain to 2 foes (" + (32 + r * 9) + "% dmg).")
                .build());
        reg(SkillPerk.builder("magic_spell_crit", "Astral Surge", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.EPIC)
                .icon("minecraft:amethyst_cluster").maxRank(4)
                .desc(r -> (9 + r * 6) + "% spell crit chance for 1.60x damage.")
                .build());
        reg(SkillPerk.builder("magic_spell_echo_lvl", "Amplified Sigil", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.EPIC)
                .icon("minecraft:experience_bottle").maxRank(3)
                .desc(r -> (r * 8) + "% Iron's Spell cast chance for +1 Spell Level.")
                .build());
        reg(SkillPerk.builder("magic_arcane_momentum", "Spellweaver's Cadence", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.EPIC)
                .icon("minecraft:sugar").maxRank(3)
                .desc(r -> "Magic kills grant Speed I (" + (3 + r * 2) + "s) & restore " + (r * 6) + "% Mana.")
                .build());
        reg(SkillPerk.builder("magic_healing_cleanse", "Purifying Light", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.EPIC)
                .icon("minecraft:milk_bucket").maxRank(3)
                .desc(r -> "Healing grants Res I (" + (3 + r * 2) + "s) & cleanses Poison/Wither/Slow.")
                .build());
        reg(SkillPerk.builder("magic_heal_martyr_ward", "Divine Grace", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.EPIC)
                .icon("minecraft:totem_of_undying").maxRank(3)
                .desc(r -> "Casting a heal grants +" + (r * 3) + " Absorption HP for 6s (6s CD).")
                .build());
        reg(SkillPerk.builder("magic_summon_frenzy", "Pack Commander", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.EPIC)
                .icon("minecraft:totem_of_undying").maxRank(3)
                .attrMultBase("irons_spellbooks:summon_damage", 0.09)
                .desc(r -> "Summons deal +" + (r * 9) + "% dmg & inflict Weakness I (3s).")
                .build());
        reg(SkillPerk.builder("magic_summon_execution", "Ravenous Horde", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.EPIC)
                .icon("minecraft:wither_skeleton_skull").maxRank(3)
                .desc(r -> "Summons deal +" + (r * 11) + "% bonus dmg to enemies below 50% HP.")
                .build());
        reg(SkillPerk.builder("magic_support_haste_aura", "Warhorn Resonance", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.EPIC)
                .icon("minecraft:goat_horn").maxRank(3)
                .desc(r -> "Support spells grant nearby allies Strength I & Haste I (" + (4 + r * 2) + "s).")
                .build());
        reg(SkillPerk.builder("magic_support_sanctified_hymn", "Sanctified Hymn", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.EPIC)
                .icon("minecraft:bell").maxRank(3)
                .attrAdd("irons_spellbooks:cooldown_reduction", 0.05)
                .attrMultBase("irons_spellbooks:mana_regen", 0.08)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.mana_regen", 0.08)
                .desc(r -> "+" + (r * 5) + "% Spell CDR & +" + (r * 8) + "% Mana Regen (Iron's & Ars).")
                .build());

        // Legendary (1% normal / Guaranteed 3-card draft every 5 levels!)
        reg(SkillPerk.builder("magic_leg_free_cast", "Zero-Cost Conduit", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:nether_star").maxRank(3)
                .desc(r -> Math.round(10 + (r - 1) * 7.5) + "% chance for spells to cast FREE of Mana.")
                .build());
        reg(SkillPerk.builder("magic_leg_astral_echo", "Astral Echo", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.LEGENDARY)
                .icon("minecraft:ender_pearl").maxRank(3)
                .desc(r -> (20 + (r - 1) * 15) + "% spell hit chance for delayed AoE echo (" + (40 + r * 12) + "% dmg).")
                .build());
        reg(SkillPerk.builder("magic_leg_cataclysm_nova", "Supernova Convergence", SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE, SkillRarity.LEGENDARY)
                .icon("minecraft:fire_charge").maxRank(3)
                .desc(r -> "Every 5th spell hit erupts in a 4.5b arcane nova (" + (55 + r * 15) + "% AoE).")
                .build());
        reg(SkillPerk.builder("magic_leg_overheal_sanctuary", "Sanctuary Light", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.LEGENDARY)
                .icon("minecraft:enchanted_golden_apple").maxRank(3)
                .desc(r -> "Heals +" + (r * 16) + "%; overheal gives up to " + (4 + r * 2) + " Abs HP + Regen I.")
                .build());
        reg(SkillPerk.builder("magic_leg_sovereign_legion", "Sovereign Legion", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.LEGENDARY)
                .icon("minecraft:wither_skeleton_skull").maxRank(3)
                .attrMultBase("irons_spellbooks:summon_damage", 0.12)
                .desc(r -> "Summons: +" + (r * 12) + "% dmg, Res II & heal " + r + (r == 1 ? " heart" : " hearts") + " per kill.")
                .build());
        reg(SkillPerk.builder("magic_leg_soul_detonation", "Soul Detonation", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING, SkillRarity.LEGENDARY)
                .icon("minecraft:soul_lantern").maxRank(3)
                .desc(r -> (18 + r * 10) + "% summon hit chance for 3.5b nova (" + (4 + r * 3) + " magic dmg).")
                .build());
        reg(SkillPerk.builder("magic_leg_rallying_hymn", "Archon's Chorus", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.LEGENDARY)
                .icon("minecraft:beacon").maxRank(3)
                .desc(r -> "Buffs grant allies (12b) Res I, Speed II & " + (2 + r * 2) + " Abs HP (8s).")
                .build());
        reg(SkillPerk.builder("magic_leg_leyline_heart", "Leyline Heart", SkillCategory.MAGIC, PerkSubcategory.MAGIC_GENERAL, SkillRarity.LEGENDARY)
                .icon("minecraft:amethyst_block").maxRank(3)
                .attrMultBase("irons_spellbooks:max_mana", 0.14)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.max_mana", 0.14)
                .attrMultBase("irons_spellbooks:mana_regen", 0.12)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.mana_regen", 0.12)
                .attrMultBase("irons_spellbooks:spell_power", 0.04)
                .attrAdd("ars_nouveau:ars_nouveau.perk.spell_damage", 0.45)
                .desc(r -> "+" + (r * 14) + "% Mana, +" + (r * 12) + "% Regen, +" + (r * 4) + "% Spell Pwr, +" + (r * 3) + "% Free Cast.")
                .build());
        reg(SkillPerk.builder("magic_leg_celestial_choir", "Celestial Choir", SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT, SkillRarity.LEGENDARY)
                .icon("minecraft:golden_apple").maxRank(3)
                .attrMultBase("puffish_attributes:healing", 0.06)
                .attrAdd("irons_spellbooks:cooldown_reduction", 0.06)
                .attrMultBase("irons_spellbooks:max_mana", 0.10)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.max_mana", 0.10)
                .desc(r -> "+" + (r * 6) + "% Healing, +" + (r * 6) + "% Spell CDR & +" + (r * 10) + "% Max Mana.")
                .build());
        reg(SkillPerk.builder("magic_leg_font_of_life", "Font of Life", SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING, SkillRarity.LEGENDARY)
                .icon("minecraft:glistering_melon_slice").maxRank(3)
                .attrMultBase("puffish_attributes:healing", 0.09)
                .attrAdd("minecraft:generic.max_health", 1.5)
                .attrMultBase("irons_spellbooks:mana_regen", 0.08)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.mana_regen", 0.08)
                .desc(r -> "+" + (r * 9) + "% Healing, +" + String.format("%.1f", r * 1.5) + " Max HP & +" + (r * 8) + "% Mana Regen.")
                .build());
    }

    // =========================================================================
    // 4. DEFENSE (Armor & Vitality, Shieldcraft, Agility & Evasion) — Hardened Curve
    // =========================================================================
    private static void registerDefense() {
        // Common (44%) — trimmed passive HP/Armor so gear & dodging stay decisive
        reg(SkillPerk.builder("def_vitality", "Hardy Constitution", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.COMMON)
                .icon("minecraft:apple").maxRank(5)
                .attrAdd("minecraft:generic.max_health", 0.5)
                .desc(r -> "+" + String.format("%.1f", r * 0.5) + " Max Health.")
                .build());
        reg(SkillPerk.builder("def_reinforced_plate", "Reinforced Plating", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.COMMON)
                .icon("minecraft:iron_chestplate").maxRank(5)
                .attrAdd("minecraft:generic.armor", 0.3)
                .desc(r -> "+" + String.format("%.1f", r * 0.3) + " flat Armor.")
                .build());
        reg(SkillPerk.builder("def_tempered_steel", "Tempered Steel", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.COMMON)
                .icon("minecraft:iron_ingot").maxRank(4)
                .attrAdd("minecraft:generic.armor_toughness", 0.25)
                .desc(r -> "+" + String.format("%.2f", r * 0.25) + " Armor Toughness.")
                .build());
        reg(SkillPerk.builder("def_firm_footing", "Firm Footing", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.COMMON)
                .icon("minecraft:iron_boots").maxRank(5)
                .attrAdd("minecraft:generic.knockback_resistance", 0.05)
                .desc(r -> "+" + (r * 5) + "% Knockback Resistance.")
                .build());
        reg(SkillPerk.builder("def_shield_poise", "Sturdy Guard", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.COMMON)
                .icon("minecraft:shield").maxRank(5)
                .attrAdd("minecraft:generic.knockback_resistance", 0.04)
                .desc(r -> "Shield blocks reflect " + (r * 2) + " dmg; +" + (r * 4) + "% Knockback Res.")
                .build());
        reg(SkillPerk.builder("def_mending_blood", "Mending Blood", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.COMMON)
                .icon("minecraft:golden_carrot").maxRank(5)
                .attrMultBase("puffish_attributes:natural_regeneration", 0.04)
                .desc(r -> "+" + (r * 4) + "% Natural Health Regen.")
                .build());
        reg(SkillPerk.builder("def_fireproof", "Cinderproof Mail", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.COMMON)
                .icon("minecraft:magma_cream").maxRank(5)
                .desc(r -> "-" + (r * 5) + "% Fire, Lava & Explosion damage taken.")
                .build());
        reg(SkillPerk.builder("def_shield_fortify", "Tower Guard", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.COMMON)
                .icon("minecraft:iron_ingot").maxRank(5)
                .attrAdd("minecraft:generic.armor", 0.25)
                .desc(r -> "+" + String.format("%.2f", r * 0.25) + " Armor & +" + (r * 4) + "% Shield knockback.")
                .build());
        reg(SkillPerk.builder("def_evasion_stride", "Fleetfoot", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_EVASION, SkillRarity.COMMON)
                .icon("minecraft:feather").maxRank(5)
                .attrMultBase("minecraft:generic.movement_speed", 0.025)
                .attrMultBase("epicfight:stamina_regen", 0.04)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Move Spd & +" + (r * 4) + "% Stamina Regen.")
                .build());
        reg(SkillPerk.builder("def_evasion_feather", "Acrobat's Balance", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_EVASION, SkillRarity.COMMON)
                .icon("minecraft:rabbit_foot").maxRank(5)
                .attrAdd("minecraft:generic.fall_damage_multiplier", -0.10)
                .attrMultBase("puffish_attributes:sprinting_speed", 0.025)
                .desc(r -> "-" + (r * 10) + "% Fall Damage & +" + String.format("%.1f", r * 2.5) + "% Sprint Speed.")
                .build());

        // Uncommon (30%)
        reg(SkillPerk.builder("def_iron_heart", "Iron Heart", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.UNCOMMON)
                .icon("minecraft:golden_apple").maxRank(4)
                .attrAdd("minecraft:generic.max_health", 1.0)
                .desc(r -> "+" + r + " Max Health.")
                .build());
        reg(SkillPerk.builder("def_bulwark_plate", "Steelmail", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.UNCOMMON)
                .icon("minecraft:diamond_chestplate").maxRank(4)
                .attrAdd("minecraft:generic.armor", 0.5)
                .attrAdd("minecraft:generic.armor_toughness", 0.3)
                .desc(r -> "+" + String.format("%.1f", r * 0.5) + " Armor & +" + String.format("%.1f", r * 0.3) + " Toughness.")
                .build());
        reg(SkillPerk.builder("def_warding_weave", "Warding Weave", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.UNCOMMON)
                .icon("minecraft:prismarine_shard").maxRank(5)
                .attrMultBase("puffish_attributes:magic_resistance", 0.015)
                .desc(r -> "+" + String.format("%.1f", r * 1.5) + "% Magic Resistance.")
                .build());
        reg(SkillPerk.builder("def_projectile_plate", "Deflective Plate", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.UNCOMMON)
                .icon("minecraft:arrow").maxRank(4)
                .attrAdd("minecraft:generic.armor", 0.3)
                .desc(r -> "-" + (r * 4) + "% Projectile dmg taken & +" + String.format("%.1f", r * 0.3) + " Armor.")
                .build());
        reg(SkillPerk.builder("def_shield_mending", "Bulwark Mending", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.UNCOMMON)
                .icon("minecraft:shield").maxRank(4)
                .desc(r -> "Shield blocks heal " + String.format("%.1f", r * 0.5) + " hearts (1.5s CD).")
                .build());
        reg(SkillPerk.builder("def_shield_push", "Shield Repulse", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.UNCOMMON)
                .icon("minecraft:piston").maxRank(4)
                .desc(r -> "Shield blocks knock foes back & deal " + (2 + r * 2) + " bash dmg.")
                .build());
        reg(SkillPerk.builder("def_shield_stamina", "Steady Stance", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.UNCOMMON)
                .icon("minecraft:feather").maxRank(4)
                .attrMultBase("epicfight:stamina_regen", 0.06)
                .attrAdd("minecraft:generic.armor_toughness", 0.25)
                .desc(r -> "+" + (r * 6) + "% Stamina Regen & +" + String.format("%.2f", r * 0.25) + " Toughness.")
                .build());
        reg(SkillPerk.builder("def_evasion_stamina", "Second Wind", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_EVASION, SkillRarity.UNCOMMON)
                .icon("minecraft:sugar").maxRank(4)
                .attrMultBase("epicfight:max_stamina", 0.07)
                .attrMultBase("epicfight:stamina_regen", 0.04)
                .desc(r -> "+" + (r * 7) + "% Epic Fight Max Stamina & +" + (r * 4) + "% Stamina Regen.")
                .build());
        reg(SkillPerk.builder("def_evasion_graze", "Glancing Blows", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_EVASION, SkillRarity.UNCOMMON)
                .icon("minecraft:phantom_membrane").maxRank(4)
                .desc(r -> (5 + r * 3) + "% chance when hit to graze for 40% reduced damage.")
                .build());

        // Rare (20%)
        reg(SkillPerk.builder("def_titan_heart", "Titan Heart", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.RARE)
                .icon("minecraft:enchanted_golden_apple").maxRank(3)
                .attrAdd("minecraft:generic.max_health", 1.5)
                .desc(r -> "+" + String.format("%.1f", r * 1.5) + " Max Health.")
                .build());
        reg(SkillPerk.builder("def_spiked_mail", "Spiked Mail", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.RARE)
                .icon("minecraft:cactus").maxRank(4)
                .attrMultBase("puffish_attributes:damage_reflection", 0.05)
                .desc(r -> "Reflect +" + (r * 5) + "% incoming melee damage.")
                .build());
        reg(SkillPerk.builder("def_stone_skin", "Stoneskin", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.RARE)
                .icon("minecraft:obsidian").maxRank(4)
                .attrMultBase("puffish_attributes:resistance", 0.015)
                .desc(r -> "+" + String.format("%.1f", r * 1.5) + "% All-Damage Resistance.")
                .build());
        reg(SkillPerk.builder("def_elemental_ward", "Runic Ward", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.RARE)
                .icon("minecraft:amethyst_shard").maxRank(4)
                .attrMultBase("puffish_attributes:magic_resistance", 0.02)
                .desc(r -> "+" + (r * 2) + "% Magic Res & -" + (r * 6) + "% Poison/Wither dmg.")
                .build());
        reg(SkillPerk.builder("def_juggernaut_regen", "Battle Hardened", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.RARE)
                .icon("minecraft:cooked_beef").maxRank(4)
                .desc(r -> "Kills heal " + String.format("%.1f", r * 0.5) + " hearts (2s CD).")
                .build());
        reg(SkillPerk.builder("def_shield_bash", "Counter-Guard", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.RARE)
                .icon("minecraft:iron_sword").maxRank(4)
                .desc(r -> "Blocks inflict Weak I (3s), " + (3 + r * 3) + " dmg & +25% durability.")
                .build());
        reg(SkillPerk.builder("def_shield_brace", "Shield Brace", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.RARE)
                .icon("minecraft:netherite_chestplate").maxRank(4)
                .desc(r -> "Holding a shield: -" + (3 + r * 2) + "% damage taken.")
                .build());
        reg(SkillPerk.builder("def_shield_retaliate", "Aegis Riposte", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.RARE)
                .icon("minecraft:diamond_sword").maxRank(4)
                .desc(r -> "After blocking, your next attack within 3s deals +" + (r * 12) + "% dmg.")
                .build());
        reg(SkillPerk.builder("def_evasion_adrenaline", "Adrenaline Rush", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_EVASION, SkillRarity.RARE)
                .icon("minecraft:blaze_powder").maxRank(4)
                .desc(r -> "Taking a hit grants Speed II (" + (2 + r) + "s, 6s CD).")
                .build());
        reg(SkillPerk.builder("def_evasion_cleanse", "Quicksilver Blood", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_EVASION, SkillRarity.RARE)
                .icon("minecraft:milk_bucket").maxRank(4)
                .desc(r -> (20 + r * 15) + "% chance on hit to cleanse Poison, Wither or Slowness.")
                .build());

        // Epic (5%)
        reg(SkillPerk.builder("def_reactive_shield", "Reactive Aegis", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.EPIC)
                .icon("minecraft:netherite_chestplate").maxRank(3)
                .desc(r -> "Heavy hits grant " + (r * 3) + " Absorption HP for 6s (12s CD).")
                .build());
        reg(SkillPerk.builder("def_last_stand", "Last Stand", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.EPIC)
                .icon("minecraft:totem_of_undying").maxRank(3)
                .desc(r -> "Below 40% HP: -" + (9 + r * 5) + "% damage taken & Regen I.")
                .build());
        reg(SkillPerk.builder("def_iron_will", "Iron Will", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.EPIC)
                .icon("minecraft:iron_block").maxRank(3)
                .desc(r -> "Above 75% HP: -" + (8 + r * 6) + "% damage from heavy hits (8s CD).")
                .build());
        reg(SkillPerk.builder("def_guardian_aura", "Vanguard Aura", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.EPIC)
                .icon("minecraft:bell").maxRank(3)
                .desc(r -> "Allies within 10b take " + (4 + r * 3) + "% less damage.")
                .build());
        reg(SkillPerk.builder("def_shield_shockwave", "Shockwave Parry", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.EPIC)
                .icon("minecraft:shield").maxRank(3)
                .desc(r -> "Blocks release 4b slow wave (Slow II 3s) & +" + (r * 2) + " Abs HP.")
                .build());
        reg(SkillPerk.builder("def_shield_sanctuary", "Phalanx Banner", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.EPIC)
                .icon("minecraft:white_banner").maxRank(3)
                .desc(r -> "Shield blocks grant allies (8b) +" + (r * 2) + " Abs HP (6s CD).")
                .build());
        reg(SkillPerk.builder("def_unstoppable", "Unstoppable", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.EPIC)
                .icon("minecraft:netherite_boots").maxRank(3)
                .attrAdd("minecraft:generic.armor_toughness", 0.5)
                .desc(r -> "Slowness immune above 50% HP & +" + String.format("%.1f", r * 0.5) + " Toughness.")
                .build());
        reg(SkillPerk.builder("def_evasion_projectile_dodge", "Windwalker", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_EVASION, SkillRarity.EPIC)
                .icon("minecraft:wind_charge").maxRank(3)
                .desc(r -> (5 + r * 3) + "% chance to sidestep incoming projectiles cleanly.")
                .build());
        reg(SkillPerk.builder("def_evasion_counterstep", "Shadow Counterstep", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_EVASION, SkillRarity.EPIC)
                .icon("minecraft:ender_pearl").maxRank(3)
                .desc(r -> "Dodging/grazing deals " + (5 + r * 3) + " counter dmg & grants Strength I (3s).")
                .build());

        // Legendary (1% normal / Guaranteed 3-card draft every 5 levels!)
        reg(SkillPerk.builder("def_leg_ghost_step", "Ghost Step", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_EVASION, SkillRarity.LEGENDARY)
                .icon("minecraft:chorus_fruit").maxRank(3)
                .desc(r -> (r * 4) + "% chance when struck to negate all damage (15% cap).")
                .build());
        reg(SkillPerk.builder("def_leg_phantom_stride", "Mirage Step", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_EVASION, SkillRarity.LEGENDARY)
                .icon("minecraft:ender_eye").maxRank(3)
                .desc(r -> "+" + (r * 2) + "% dodge chance; dodging heals " + String.format("%.1f", r * 0.5) + " hearts & Speed II.")
                .build());
        reg(SkillPerk.builder("def_leg_undying_resolve", "Undying Resolve", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.LEGENDARY)
                .icon("minecraft:totem_of_undying").maxRank(3)
                .desc(r -> "Cheat death (" + (330 - r * 30) + "s CD): 4 HP, Res III (2.5s) & 6 Abs HP.")
                .build());
        reg(SkillPerk.builder("def_leg_mirror_aegis", "Mirror Aegis", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.LEGENDARY)
                .icon("minecraft:shield").maxRank(3)
                .desc(r -> "Blocks reflect " + (80 + r * 35) + "% dmg in 4b blast & +4 Abs HP.")
                .build());
        reg(SkillPerk.builder("def_leg_bastion_wall", "Unbreakable Bastion", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.LEGENDARY)
                .icon("minecraft:diamond_block").maxRank(3)
                .desc(r -> "Shield: +" + (r * 3) + "% DR; blocks heal " + String.format("%.1f", r * 0.5) + " hearts & grant allies Res I.")
                .build());
        reg(SkillPerk.builder("def_leg_immortal_bulwark", "Immortal Bulwark", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.LEGENDARY)
                .icon("minecraft:nether_star").maxRank(3)
                .attrAdd("minecraft:generic.max_health", 1.5)
                .attrAdd("minecraft:generic.armor", 0.75)
                .attrMultBase("puffish_attributes:resistance", 0.015)
                .desc(r -> "+" + String.format("%.1f", r * 1.5) + " HP, +" + String.format("%.2f", r * 0.75) + " Armor, +" + String.format("%.1f", r * 1.5) + "% Res & +" + r + "% Dodge.")
                .build());
        reg(SkillPerk.builder("def_leg_vanguard_oath", "Vanguard's Oath", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_ARMOR, SkillRarity.LEGENDARY)
                .icon("minecraft:beacon").maxRank(3)
                .desc(r -> "Allies (12b) -" + (6 + r * 4) + "% dmg; heavy hits give both Regen II (4s).")
                .build());
        reg(SkillPerk.builder("def_leg_tempest_bulwark", "Tempest Bulwark", SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD, SkillRarity.LEGENDARY)
                .icon("minecraft:heavy_core").maxRank(3)
                .attrAdd("minecraft:generic.armor", 0.75)
                .attrAdd("minecraft:generic.armor_toughness", 0.5)
                .attrAdd("minecraft:generic.knockback_resistance", 0.08)
                .attrMultBase("puffish_attributes:damage_reflection", 0.08)
                .desc(r -> "+" + String.format("%.2f", r * 0.75) + " Armor, +" + String.format("%.1f", r * 0.5) + " Toughness, +" + (r * 8) + "% KB Res & +" + (r * 8) + "% Reflect.")
                .build());
    }
}
