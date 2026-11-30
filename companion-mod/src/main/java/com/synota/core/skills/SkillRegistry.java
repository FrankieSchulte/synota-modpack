package com.synota.core.skills;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central registry of all 84 roguelike perks, legendary procs, and Mythic every-5-level
 * activatable/capstone abilities across Melee, Ranged, Magic, and Armor.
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
        registerArmor();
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

    /**
     * Rolls up to 3 distinct perk offers for a player's level-up draft.
     * Every 5th level guarantees 3 Mythic Major Ability / Capstone choices.
     */
    public static List<String> rollThreeOffers(
            SkillCategory category,
            int levelReached,
            int partyTier,
            Map<String, Integer> currentRanks,
            RandomSource rng
    ) {
        boolean mythicDraft = isMythicLevel(levelReached);
        List<SkillPerk> pool = new ArrayList<>();
        for (SkillPerk perk : BY_CATEGORY.get(category)) {
            int rank = currentRanks.getOrDefault(perk.id, 0);
            if (rank >= perk.maxRank) continue;
            if (mythicDraft) {
                if (perk.rarity == SkillRarity.MYTHIC) pool.add(perk);
            } else {
                if (perk.rarity != SkillRarity.MYTHIC) pool.add(perk);
            }
        }

        // Fallback if all Mythic perks are maxed out: roll from Epic/Legendary non-mythic perks
        if (pool.size() < 3 && mythicDraft) {
            for (SkillPerk perk : BY_CATEGORY.get(category)) {
                int rank = currentRanks.getOrDefault(perk.id, 0);
                if (rank < perk.maxRank && perk.rarity != SkillRarity.MYTHIC && !pool.contains(perk)) {
                    if (perk.rarity == SkillRarity.LEGENDARY || perk.rarity == SkillRarity.EPIC) {
                        pool.add(perk);
                    }
                }
            }
        }

        // Last-resort fallback if player maxed nearly everything in a category
        if (pool.isEmpty()) {
            for (SkillPerk perk : BY_CATEGORY.get(category)) {
                if (perk.rarity != SkillRarity.MYTHIC) pool.add(perk);
            }
        }

        List<String> chosen = new ArrayList<>(3);
        List<SkillPerk> remaining = new ArrayList<>(pool);
        int targetCount = Math.min(3, remaining.size());

        for (int pick = 0; pick < targetCount; pick++) {
            SkillPerk selected;
            if (mythicDraft) {
                // Prefer unowned active abilities slightly on early Mythic drafts
                int totalW = 0;
                int[] weights = new int[remaining.size()];
                for (int i = 0; i < remaining.size(); i++) {
                    SkillPerk candidate = remaining.get(i);
                    int owned = currentRanks.getOrDefault(candidate.id, 0);
                    int w = (candidate.rarity == SkillRarity.MYTHIC) ? (owned == 0 ? 16 : 9) : 5;
                    weights[i] = w;
                    totalW += w;
                }
                selected = pickWeighted(remaining, weights, totalW, rng);
            } else {
                // Roll a rarity bucket first from rarities actually present in remaining, then uniform inside bucket
                Map<SkillRarity, List<SkillPerk>> buckets = new EnumMap<>(SkillRarity.class);
                for (SkillPerk candidate : remaining) {
                    buckets.computeIfAbsent(candidate.rarity, k -> new ArrayList<>()).add(candidate);
                }
                List<SkillRarity> availRarities = new ArrayList<>(buckets.keySet());
                int totalW = 0;
                int[] weights = new int[availRarities.size()];
                for (int i = 0; i < availRarities.size(); i++) {
                    int w = Math.max(1, availRarities.get(i).weightForTier(partyTier));
                    weights[i] = w;
                    totalW += w;
                }
                SkillRarity rolledRarity = pickWeighted(availRarities, weights, totalW, rng);
                List<SkillPerk> bucket = buckets.get(rolledRarity);
                selected = bucket.get(rng.nextInt(bucket.size()));
            }
            chosen.add(selected.id);
            remaining.remove(selected);
        }
        return chosen;
    }

    public static boolean isMythicLevel(int level) {
        return level > 0 && level % 5 == 0;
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
    // 1. MELEE (17 Regular + 4 Mythic)
    // =========================================================================
    private static void registerMelee() {
        // Common (6)
        reg(SkillPerk.builder("melee_keen_edge", "Keen Edge", SkillCategory.MELEE, SkillRarity.COMMON)
                .icon("minecraft:iron_sword").maxRank(6)
                .attrMultBase("puffish_attributes:melee_damage", 0.04)
                .desc(r -> "+" + (r * 4) + "% Melee Damage across all melee weapons.")
                .build());
        reg(SkillPerk.builder("melee_swift_hands", "Swift Hands", SkillCategory.MELEE, SkillRarity.COMMON)
                .icon("minecraft:golden_sword").maxRank(6)
                .attrMultBase("minecraft:generic.attack_speed", 0.04)
                .desc(r -> "+" + (r * 4) + "% Attack Speed for faster melee swings.")
                .build());
        reg(SkillPerk.builder("melee_heavy_blow", "Heavy Blow", SkillCategory.MELEE, SkillRarity.COMMON)
                .icon("minecraft:iron_axe").maxRank(5)
                .attrMultBase("epicfight:impact", 0.06)
                .desc(r -> "+" + (r * 6) + "% Epic Fight Stagger Impact on melee hits.")
                .build());
        reg(SkillPerk.builder("melee_rend_armor", "Armor Rend", SkillCategory.MELEE, SkillRarity.COMMON)
                .icon("minecraft:flint").maxRank(5)
                .attrAdd("puffish_attributes:armor_shred", 0.04)
                .desc(r -> "+" + (r * 4) + "% Armor Shred, cutting through enemy defense.")
                .build());
        reg(SkillPerk.builder("melee_battle_stride", "Battle Stride", SkillCategory.MELEE, SkillRarity.COMMON)
                .icon("minecraft:leather_boots").maxRank(5)
                .attrMultBase("puffish_attributes:sprinting_speed", 0.04)
                .desc(r -> "+" + (r * 4) + "% Sprint Speed to close the gap in combat.")
                .build());
        reg(SkillPerk.builder("melee_steady_stamina", "Combat Breathing", SkillCategory.MELEE, SkillRarity.COMMON)
                .icon("minecraft:feather").maxRank(5)
                .attrMultBase("epicfight:stamina_regen", 0.07)
                .desc(r -> "+" + (r * 7) + "% Epic Fight Stamina Regeneration.")
                .build());

        // Rare (5)
        reg(SkillPerk.builder("melee_savage_edge", "Savage Edge", SkillCategory.MELEE, SkillRarity.RARE)
                .icon("minecraft:diamond_sword").maxRank(5)
                .attrMultBase("puffish_attributes:melee_damage", 0.08)
                .desc(r -> "+" + (r * 8) + "% Melee Damage with all close-quarters weapons.")
                .build());
        reg(SkillPerk.builder("melee_vampiric_strikes", "Vampiric Strikes", SkillCategory.MELEE, SkillRarity.RARE)
                .icon("minecraft:redstone").maxRank(4)
                .attrAdd("puffish_attributes:life_steal", 0.025)
                .desc(r -> "+" + String.format("%.1f", r * 2.5) + "% Life Steal on melee attacks.")
                .build());
        reg(SkillPerk.builder("melee_executioner", "Executioner", SkillCategory.MELEE, SkillRarity.RARE)
                .icon("minecraft:diamond_axe").maxRank(4)
                .desc(r -> "+" + (r * 12) + "% Melee Damage against enemies below 35% health.")
                .build());
        reg(SkillPerk.builder("melee_serrated_bleed", "Serrated Edge", SkillCategory.MELEE, SkillRarity.RARE)
                .icon("minecraft:shears").maxRank(4)
                .desc(r -> (15 + r * 10) + "% chance on melee hit to inflict Bleed (" + (2 + r * 2) + " dmg over 3s).")
                .build());
        reg(SkillPerk.builder("melee_crushing_pen", "Crushing Force", SkillCategory.MELEE, SkillRarity.RARE)
                .icon("minecraft:anvil").maxRank(4)
                .attrAdd("epicfight:armor_negation", 5.0)
                .attrAdd("puffish_attributes:toughness_shred", 0.05)
                .desc(r -> "+" + (r * 5) + "% Armor Negation and +" + (r * 5) + "% Toughness Shred.")
                .build());

        // Epic (4)
        reg(SkillPerk.builder("melee_sweeping_cleave", "Sweeping Cleave", SkillCategory.MELEE, SkillRarity.EPIC)
                .icon("minecraft:netherite_axe").maxRank(4)
                .desc(r -> "Melee strikes cleave " + (24 + r * 10) + "% damage to enemies within 2.8 blocks.")
                .build());
        reg(SkillPerk.builder("melee_brutal_crit", "Brutal Criticals", SkillCategory.MELEE, SkillRarity.EPIC)
                .icon("minecraft:blaze_powder").maxRank(4)
                .desc(r -> (8 + r * 8) + "% chance for melee hits to critically strike for 1.65x damage.")
                .build());
        reg(SkillPerk.builder("melee_momentum", "Relentless Momentum", SkillCategory.MELEE, SkillRarity.EPIC)
                .icon("minecraft:sugar").maxRank(3)
                .desc(r -> "Melee kills grant Speed II and Strength I for " + (2 + r * 2) + " seconds.")
                .build());
        reg(SkillPerk.builder("melee_giant_slayer", "Giant Slayer", SkillCategory.MELEE, SkillRarity.EPIC)
                .icon("minecraft:wither_skeleton_skull").maxRank(4)
                .desc(r -> "+" + (r * 12) + "% Melee Damage against Bosses and enemies with 80+ max HP.")
                .build());

        // Legendary (2)
        reg(SkillPerk.builder("melee_double_strike", "Twin Echo Strike", SkillCategory.MELEE, SkillRarity.LEGENDARY)
                .icon("minecraft:netherite_sword").maxRank(3)
                .desc(r -> (r >= 3 ? "100%" : (35 * r) + "%") + " chance on every melee hit to trigger an instant phantom double strike for " + (55 + r * 10) + "% damage.")
                .build());
        reg(SkillPerk.builder("melee_reaper_harvest", "Reaper's Harvest", SkillCategory.MELEE, SkillRarity.LEGENDARY)
                .icon("minecraft:netherite_hoe").maxRank(3)
                .desc(r -> "Melee hits deal +" + (r * 4) + "% of target's missing HP (boss-capped) and heal " + r + " heart on kill.")
                .build());

        // Mythic / Every-5-Levels Majors (4)
        reg(SkillPerk.builder("active_whirlwind_cleave", "Whirlwind Cleave", SkillCategory.MELEE, SkillRarity.MYTHIC)
                .active(14).maxRank(3).icon("minecraft:netherite_sword")
                .desc(r -> "[ACTIVE] Spin in a 4.5-block blade vortex dealing " + (200 + r * 40) + "% melee weapon damage and Bleed to all nearby foes.")
                .build());
        reg(SkillPerk.builder("active_titan_slam", "Titan's Earthshatter", SkillCategory.MELEE, SkillRarity.MYTHIC)
                .active(18).maxRank(3).icon("minecraft:netherite_axe")
                .desc(r -> "[ACTIVE] Slam the earth in a 5.5-block radius for " + (220 + r * 45) + "% weapon damage, launching and staggering foes for 3s.")
                .build());
        reg(SkillPerk.builder("active_bloodlust_frenzy", "Bloodlust Frenzy", SkillCategory.MELEE, SkillRarity.MYTHIC)
                .active(26).maxRank(3).icon("minecraft:redstone_block")
                .desc(r -> "[ACTIVE] Enter a " + (5 + r * 2) + "s battle frenzy: +35% Attack Speed, +25% Melee Damage, +10% Life Steal, and guaranteed Double Strikes.")
                .build());
        reg(SkillPerk.builder("capstone_blade_mastery", "Grandmaster's Tempo", SkillCategory.MELEE, SkillRarity.MYTHIC)
                .maxRank(3).icon("minecraft:nether_star")
                .attrMultBase("puffish_attributes:melee_damage", 0.14)
                .attrMultBase("minecraft:generic.attack_speed", 0.10)
                .desc(r -> "[CAPSTONE] Permanently +" + (r * 14) + "% Melee Damage, +" + (r * 10) + "% Attack Speed, and -" + (r * 12) + "% Active Skill cooldowns.")
                .build());
    }

    // =========================================================================
    // 2. RANGED (17 Regular + 4 Mythic)
    // =========================================================================
    private static void registerRanged() {
        // Common (6)
        reg(SkillPerk.builder("ranged_broadheads", "Broadhead Arrows", SkillCategory.RANGED, SkillRarity.COMMON)
                .icon("minecraft:arrow").maxRank(6)
                .attrMultBase("puffish_attributes:ranged_damage", 0.04)
                .desc(r -> "+" + (r * 4) + "% Ranged Damage with bows, crossbows, tridents, and firearms.")
                .build());
        reg(SkillPerk.builder("ranged_quick_draw", "Quick Draw", SkillCategory.RANGED, SkillRarity.COMMON)
                .icon("minecraft:bow").maxRank(6)
                .desc(r -> "+" + (r * 8) + "% Ranged Charge Speed when drawing bows and loading crossbows.")
                .build());
        reg(SkillPerk.builder("ranged_high_velocity", "High Velocity", SkillCategory.RANGED, SkillRarity.COMMON)
                .icon("minecraft:spectral_arrow").maxRank(5)
                .attrMultBase("puffish_attributes:bow_projectile_speed", 0.08)
                .attrMultBase("puffish_attributes:crossbow_projectile_speed", 0.08)
                .desc(r -> "+" + (r * 8) + "% Bow and Crossbow projectile speed for flatter arcs.")
                .build());
        reg(SkillPerk.builder("ranged_bodkin_tips", "Bodkin Tips", SkillCategory.RANGED, SkillRarity.COMMON)
                .icon("minecraft:iron_nugget").maxRank(5)
                .attrAdd("puffish_attributes:ranged_resistance_shred", 0.05)
                .desc(r -> "+" + (r * 5) + "% Ranged Resistance Shred against armored targets.")
                .build());
        reg(SkillPerk.builder("ranged_light_step", "Ranger's Stride", SkillCategory.RANGED, SkillRarity.COMMON)
                .icon("minecraft:rabbit_foot").maxRank(5)
                .attrMultBase("minecraft:generic.movement_speed", 0.035)
                .desc(r -> "+" + String.format("%.1f", r * 3.5) + "% Movement Speed for better kiting and positioning.")
                .build());
        reg(SkillPerk.builder("ranged_ammo_saver", "Quiver Conservation", SkillCategory.RANGED, SkillRarity.COMMON)
                .icon("minecraft:bundle").maxRank(5)
                .desc(r -> (r * 12) + "% chance on bow shot to refund the fired arrow back to your inventory.")
                .build());

        // Rare (5)
        reg(SkillPerk.builder("ranged_heavy_bolts", "Heavy Draw", SkillCategory.RANGED, SkillRarity.RARE)
                .icon("minecraft:crossbow").maxRank(5)
                .attrMultBase("puffish_attributes:ranged_damage", 0.08)
                .desc(r -> "+" + (r * 8) + "% Ranged Damage across all projectile weapons.")
                .build());
        reg(SkillPerk.builder("ranged_deadeye_charge", "Deadeye Tension", SkillCategory.RANGED, SkillRarity.RARE)
                .icon("minecraft:spyglass").maxRank(4)
                .desc(r -> "+" + (r * 15) + "% Ranged Charge Speed for rapid bow draws.")
                .build());
        reg(SkillPerk.builder("ranged_frost_tips", "Frostbite Tips", SkillCategory.RANGED, SkillRarity.RARE)
                .icon("minecraft:packed_ice").maxRank(4)
                .desc(r -> (15 + r * 12) + "% chance on ranged hit to chill targets (Slowness II 3s) for +" + (r * 2) + " bonus damage.")
                .build());
        reg(SkillPerk.builder("ranged_longshot", "Marksman's Distance", SkillCategory.RANGED, SkillRarity.RARE)
                .icon("minecraft:target").maxRank(4)
                .desc(r -> "Deal up to +" + (r * 12) + "% bonus Ranged Damage based on distance to target (max at 24 blocks).")
                .build());
        reg(SkillPerk.builder("ranged_hunter_mark", "Hunter's Mark", SkillCategory.RANGED, SkillRarity.RARE)
                .icon("minecraft:glow_ink_sac").maxRank(3)
                .desc(r -> "Ranged hits mark enemies for 5s, making them take +" + (6 + r * 4) + "% damage from all party members.")
                .build());

        // Epic (4)
        reg(SkillPerk.builder("ranged_piercing_volley", "Piercing Shafts", SkillCategory.RANGED, SkillRarity.EPIC)
                .icon("minecraft:trident").maxRank(3)
                .desc(r -> "Arrows and bolts pierce +" + r + " extra target" + (r > 1 ? "s" : "") + ".")
                .build());
        reg(SkillPerk.builder("ranged_explosive_heads", "Blast Arrows", SkillCategory.RANGED, SkillRarity.EPIC)
                .icon("minecraft:fire_charge").maxRank(4)
                .desc(r -> (12 + r * 8) + "% chance on projectile hit to trigger a terrain-safe blast for " + (35 + r * 10) + "% splash damage.")
                .build());
        reg(SkillPerk.builder("ranged_pinpoint_crit", "Pinpoint Focus", SkillCategory.RANGED, SkillRarity.EPIC)
                .icon("minecraft:ender_eye").maxRank(4)
                .desc(r -> (10 + r * 8) + "% chance for ranged hits to critically strike for 1.7x damage.")
                .build());
        reg(SkillPerk.builder("ranged_vampiric_quiver", "Siphoning Shots", SkillCategory.RANGED, SkillRarity.EPIC)
                .icon("minecraft:glistering_melon_slice").maxRank(3)
                .desc(r -> "Landing ranged hits restores " + String.format("%.1f", r * 0.5) + " hearts (0.8s cooldown).")
                .build());

        // Legendary (2)
        reg(SkillPerk.builder("ranged_rail_pierce", "Skewering Lance", SkillCategory.RANGED, SkillRarity.LEGENDARY)
                .icon("minecraft:spectral_arrow").maxRank(3)
                .desc(r -> "Shots pierce +" + (r * 2) + " extra targets and deal +" + (r * 12) + "% bonus piercing damage.")
                .build());
        reg(SkillPerk.builder("ranged_multishot_fan", "Twin Volley", SkillCategory.RANGED, SkillRarity.LEGENDARY)
                .icon("minecraft:crossbow").maxRank(3)
                .desc(r -> (r >= 3 ? "100%" : (40 * r) + "%") + " chance on every bow shot to launch 2 bonus split arrows in a tight fan.")
                .build());

        // Mythic / Every-5-Levels Majors (4)
        reg(SkillPerk.builder("active_arrow_barrage", "Arrow Barrage", SkillCategory.RANGED, SkillRarity.MYTHIC)
                .active(16).maxRank(3).icon("minecraft:bow")
                .desc(r -> "[ACTIVE] Instantly fire a fan of " + (5 + r * 2) + " high-velocity piercing arrows with emerald trails.")
                .build());
        reg(SkillPerk.builder("active_piercing_railshot", "Starlight Railshot", SkillCategory.RANGED, SkillRarity.MYTHIC)
                .active(18).maxRank(3).icon("minecraft:end_rod")
                .desc(r -> "[ACTIVE] Fire a 36-block instant hitscan beam piercing every enemy in a line for " + (14 + r * 6) + " scaled ranged damage.")
                .build());
        reg(SkillPerk.builder("active_hawkeye_overdrive", "Hawkeye Overdrive", SkillCategory.RANGED, SkillRarity.MYTHIC)
                .active(24).maxRank(3).icon("minecraft:spyglass")
                .desc(r -> "[ACTIVE] For " + (5 + r * 2) + "s: +60% Charge Speed, +30% Ranged Damage, guaranteed Twin Volley, and free arrows.")
                .build());
        reg(SkillPerk.builder("capstone_phantom_quiver", "Apex Deadeye", SkillCategory.RANGED, SkillRarity.MYTHIC)
                .maxRank(3).icon("minecraft:nether_star")
                .attrMultBase("puffish_attributes:ranged_damage", 0.14)
                .desc(r -> "[CAPSTONE] Permanently +" + (r * 14) + "% Ranged Damage, +" + (r * 20) + "% Charge Speed, and +" + r + " innate arrow pierce.")
                .build());
    }

    // =========================================================================
    // 3. MAGIC (17 Regular + 4 Mythic)
    // =========================================================================
    private static void registerMagic() {
        // Common (6)
        reg(SkillPerk.builder("magic_mana_well", "Mana Well", SkillCategory.MAGIC, SkillRarity.COMMON)
                .icon("minecraft:lapis_lazuli").maxRank(6)
                .attrMultBase("irons_spellbooks:max_mana", 0.08)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.max_mana", 0.08)
                .desc(r -> "+" + (r * 8) + "% Max Mana for Iron's Spells and Ars Nouveau.")
                .build());
        reg(SkillPerk.builder("magic_arcane_flow", "Arcane Flow", SkillCategory.MAGIC, SkillRarity.COMMON)
                .icon("minecraft:amethyst_shard").maxRank(6)
                .attrMultBase("irons_spellbooks:mana_regen", 0.08)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.mana_regen", 0.08)
                .desc(r -> "+" + (r * 8) + "% Mana Regeneration across magic systems.")
                .build());
        reg(SkillPerk.builder("magic_spell_weave", "Spell Weave", SkillCategory.MAGIC, SkillRarity.COMMON)
                .icon("minecraft:blaze_rod").maxRank(6)
                .attrMultBase("irons_spellbooks:spell_power", 0.04)
                .attrMultBase("puffish_attributes:magic_damage", 0.04)
                .attrAdd("ars_nouveau:ars_nouveau.perk.spell_damage", 0.5)
                .desc(r -> "+" + (r * 4) + "% Spell Power & Magic Damage across all schools.")
                .build());
        reg(SkillPerk.builder("magic_quick_chant", "Quick Chant", SkillCategory.MAGIC, SkillRarity.COMMON)
                .icon("minecraft:clock").maxRank(5)
                .attrAdd("irons_spellbooks:cast_time_reduction", 0.05)
                .desc(r -> "+" + (r * 5) + "% faster Spell Cast Speed.")
                .build());
        reg(SkillPerk.builder("magic_haste_runes", "Runic Cadence", SkillCategory.MAGIC, SkillRarity.COMMON)
                .icon("minecraft:prismarine_crystals").maxRank(5)
                .attrAdd("irons_spellbooks:cooldown_reduction", 0.04)
                .desc(r -> "+" + (r * 4) + "% Spell Cooldown Reduction.")
                .build());
        reg(SkillPerk.builder("magic_aether_shred", "Ward Breaker", SkillCategory.MAGIC, SkillRarity.COMMON)
                .icon("minecraft:echo_shard").maxRank(5)
                .attrAdd("puffish_attributes:magic_resistance_shred", 0.05)
                .desc(r -> "+" + (r * 5) + "% Magic Resistance Shred against warded foes.")
                .build());

        // Rare (5)
        reg(SkillPerk.builder("magic_deep_reservoir", "Deep Reservoir", SkillCategory.MAGIC, SkillRarity.RARE)
                .icon("minecraft:lapis_block").maxRank(5)
                .attrMultBase("irons_spellbooks:max_mana", 0.16)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.max_mana", 0.16)
                .desc(r -> "+" + (r * 16) + "% Max Mana for extended spellcasting.")
                .build());
        reg(SkillPerk.builder("magic_archmage_focus", "Archmage Focus", SkillCategory.MAGIC, SkillRarity.RARE)
                .icon("minecraft:enchanted_book").maxRank(5)
                .attrMultBase("irons_spellbooks:spell_power", 0.08)
                .attrMultBase("puffish_attributes:magic_damage", 0.08)
                .attrAdd("ars_nouveau:ars_nouveau.perk.spell_damage", 1.0)
                .desc(r -> "+" + (r * 8) + "% Spell Power and Magic Damage.")
                .build());
        reg(SkillPerk.builder("magic_mana_siphon", "Soul Siphon", SkillCategory.MAGIC, SkillRarity.RARE)
                .icon("minecraft:soul_lantern").maxRank(4)
                .desc(r -> "Killing enemies with magic restores " + (r * 12) + "% Mana and " + String.format("%.1f", r * 0.5) + " hearts.")
                .build());
        reg(SkillPerk.builder("magic_elemental_burn", "Arcane Scorch", SkillCategory.MAGIC, SkillRarity.RARE)
                .icon("minecraft:magma_cream").maxRank(4)
                .desc(r -> "Magic hits scorch targets for 3s, dealing +" + (r * 8) + "% bonus magic damage over time.")
                .build());
        reg(SkillPerk.builder("magic_summon_empower", "Sovereign Pact", SkillCategory.MAGIC, SkillRarity.RARE)
                .icon("minecraft:totem_of_undying").maxRank(4)
                .attrMultBase("irons_spellbooks:summon_damage", 0.14)
                .attrAdd("puffish_attributes:magic_resistance", 0.05)
                .desc(r -> "+" + (r * 14) + "% Summon Damage and +" + (r * 5) + "% Magic Resistance.")
                .build());

        // Epic (4)
        reg(SkillPerk.builder("magic_chain_spark", "Chain Conduit", SkillCategory.MAGIC, SkillRarity.EPIC)
                .icon("minecraft:lightning_rod").maxRank(4)
                .desc(r -> (18 + r * 10) + "% chance on spell damage to arc lightning to 2 nearby foes for " + (35 + r * 10) + "% damage.")
                .build());
        reg(SkillPerk.builder("magic_spell_crit", "Astral Surge", SkillCategory.MAGIC, SkillRarity.EPIC)
                .icon("minecraft:amethyst_cluster").maxRank(4)
                .desc(r -> (10 + r * 8) + "% chance for spells and magic attacks to Crit for 1.65x damage.")
                .build());
        reg(SkillPerk.builder("magic_mana_barrier", "Runic Barrier", SkillCategory.MAGIC, SkillRarity.EPIC)
                .icon("minecraft:heart_of_the_sea").maxRank(3)
                .desc(r -> "Casting a spell grants " + (r * 2) + " Absorption hearts for 6s (8s cooldown).")
                .build());
        reg(SkillPerk.builder("magic_spell_echo_lvl", "Amplified Sigil", SkillCategory.MAGIC, SkillRarity.EPIC)
                .icon("minecraft:experience_bottle").maxRank(3)
                .desc(r -> (14 + r * 10) + "% chance when casting an Iron's Spell to empower it by +1 Spell Level.")
                .build());

        // Legendary (2)
        reg(SkillPerk.builder("magic_free_cast", "Zero-Cost Conduit", SkillCategory.MAGIC, SkillRarity.LEGENDARY)
                .icon("minecraft:nether_star").maxRank(3)
                .desc(r -> (10 + r * 12) + "% chance for Iron's Spells and Ars Nouveau spells to cast completely FREE of Mana.")
                .build());
        reg(SkillPerk.builder("magic_twin_resonance", "Astral Echo", SkillCategory.MAGIC, SkillRarity.LEGENDARY)
                .icon("minecraft:ender_pearl").maxRank(3)
                .desc(r -> (15 + r * 12) + "% chance on spell hit to detonate a delayed Arcane Echo (0.4s later) for " + (45 + r * 15) + "% AoE damage.")
                .build());

        // Mythic / Every-5-Levels Majors (4)
        reg(SkillPerk.builder("active_arcane_nova", "Arcane Supernova", SkillCategory.MAGIC, SkillRarity.MYTHIC)
                .active(16).maxRank(3).icon("minecraft:amethyst_cluster")
                .desc(r -> "[ACTIVE] Detonate a 6-block violet nova dealing " + (12 + r * 6) + " scaled magic damage, knocking back and slowing foes.")
                .build());
        reg(SkillPerk.builder("active_mana_overcharge", "Astral Overcharge", SkillCategory.MAGIC, SkillRarity.MYTHIC)
                .active(28).maxRank(3).icon("minecraft:beacon")
                .desc(r -> "[ACTIVE] Instantly restore 50% Mana and gain " + (5 + r * 2) + "s of 100% FREE Spell Casts and +30% Spell Power.")
                .build());
        reg(SkillPerk.builder("active_gravity_singularity", "Void Singularity", SkillCategory.MAGIC, SkillRarity.MYTHIC)
                .active(20).maxRank(3).icon("minecraft:ender_eye")
                .desc(r -> "[ACTIVE] Summon a 2.5s gravity vortex ahead that drags nearby enemies inward before imploding for " + (14 + r * 6) + " magic damage.")
                .build());
        reg(SkillPerk.builder("capstone_leyline_heart", "Leyline Heart", SkillCategory.MAGIC, SkillRarity.MYTHIC)
                .maxRank(3).icon("minecraft:nether_star")
                .attrMultBase("irons_spellbooks:max_mana", 0.22)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.max_mana", 0.22)
                .attrMultBase("irons_spellbooks:mana_regen", 0.18)
                .attrMultBase("ars_nouveau:ars_nouveau.perk.mana_regen", 0.18)
                .attrMultBase("irons_spellbooks:spell_power", 0.10)
                .attrMultBase("puffish_attributes:magic_damage", 0.10)
                .desc(r -> "[CAPSTONE] Permanently +" + (r * 22) + "% Max Mana, +" + (r * 18) + "% Mana Regen, +" + (r * 10) + "% Spell Power, and +" + (r * 8) + "% Free Cast chance.")
                .build());
    }

    // =========================================================================
    // 4. ARMOR / DEFENSE (17 Regular + 4 Mythic)
    // =========================================================================
    private static void registerArmor() {
        // Common (6)
        reg(SkillPerk.builder("armor_vitality", "Iron Vitality", SkillCategory.ARMOR, SkillRarity.COMMON)
                .icon("minecraft:apple").maxRank(6)
                .attrAdd("minecraft:generic.max_health", 2.0)
                .desc(r -> "+" + (r * 2) + " Max Health (+" + r + " full heart" + (r > 1 ? "s" : "") + ").")
                .build());
        reg(SkillPerk.builder("armor_reinforced_plate", "Reinforced Plating", SkillCategory.ARMOR, SkillRarity.COMMON)
                .icon("minecraft:iron_chestplate").maxRank(6)
                .attrAdd("minecraft:generic.armor", 1.5)
                .desc(r -> "+" + String.format("%.1f", r * 1.5) + " flat Armor.")
                .build());
        reg(SkillPerk.builder("armor_tempered_steel", "Tempered Steel", SkillCategory.ARMOR, SkillRarity.COMMON)
                .icon("minecraft:iron_ingot").maxRank(5)
                .attrAdd("minecraft:generic.armor_toughness", 1.0)
                .desc(r -> "+" + r + " Armor Toughness to blunt heavy boss attacks.")
                .build());
        reg(SkillPerk.builder("armor_firm_footing", "Firm Footing", SkillCategory.ARMOR, SkillRarity.COMMON)
                .icon("minecraft:iron_boots").maxRank(5)
                .attrAdd("minecraft:generic.knockback_resistance", 0.10)
                .desc(r -> "+" + (r * 10) + "% Knockback Resistance.")
                .build());
        reg(SkillPerk.builder("armor_mending_blood", "Mending Blood", SkillCategory.ARMOR, SkillRarity.COMMON)
                .icon("minecraft:golden_carrot").maxRank(5)
                .attrMultBase("puffish_attributes:natural_regeneration", 0.08)
                .attrMultBase("puffish_attributes:healing", 0.06)
                .desc(r -> "+" + (r * 8) + "% Natural Regeneration and +" + (r * 6) + "% Healing received.")
                .build());
        reg(SkillPerk.builder("armor_warding_weave", "Warding Weave", SkillCategory.ARMOR, SkillRarity.COMMON)
                .icon("minecraft:prismarine_shard").maxRank(5)
                .attrAdd("puffish_attributes:magic_resistance", 0.04)
                .desc(r -> "+" + (r * 4) + "% Magic Damage Resistance.")
                .build());

        // Rare (5)
        reg(SkillPerk.builder("armor_titan_heart", "Titan Heart", SkillCategory.ARMOR, SkillRarity.RARE)
                .icon("minecraft:golden_apple").maxRank(5)
                .attrAdd("minecraft:generic.max_health", 4.0)
                .desc(r -> "+" + (r * 4) + " Max Health (+" + (r * 2) + " full hearts).")
                .build());
        reg(SkillPerk.builder("armor_bulwark_plating", "Bulwark Plating", SkillCategory.ARMOR, SkillRarity.RARE)
                .icon("minecraft:diamond_chestplate").maxRank(4)
                .attrAdd("minecraft:generic.armor", 3.0)
                .attrAdd("minecraft:generic.armor_toughness", 1.5)
                .desc(r -> "+" + (r * 3) + " Armor and +" + String.format("%.1f", r * 1.5) + " Armor Toughness.")
                .build());
        reg(SkillPerk.builder("armor_spiked_mail", "Spiked Mail", SkillCategory.ARMOR, SkillRarity.RARE)
                .icon("minecraft:cactus").maxRank(4)
                .attrAdd("puffish_attributes:damage_reflection", 0.12)
                .desc(r -> "Reflects +" + (r * 12) + "% of incoming melee damage back at attackers.")
                .build());
        reg(SkillPerk.builder("armor_shield_bash", "Counter-Guard", SkillCategory.ARMOR, SkillRarity.RARE)
                .icon("minecraft:shield").maxRank(4)
                .desc(r -> "Blocking an attack with a shield deals " + (4 + r * 3) + " counter damage, knocks back foes, and heals " + String.format("%.1f", r * 0.5) + " hearts.")
                .build());
        reg(SkillPerk.builder("armor_stone_skin", "Stoneskin", SkillCategory.ARMOR, SkillRarity.RARE)
                .icon("minecraft:obsidian").maxRank(4)
                .attrAdd("puffish_attributes:resistance", 0.05)
                .desc(r -> "+" + (r * 5) + "% Damage Resistance against all damage types.")
                .build());

        // Epic (4)
        reg(SkillPerk.builder("armor_reactive_shield", "Reactive Aegis", SkillCategory.ARMOR, SkillRarity.EPIC)
                .icon("minecraft:netherite_chestplate").maxRank(3)
                .desc(r -> "Taking a heavy hit grants " + (r * 4) + " Absorption HP for 6s (12s cooldown).")
                .build());
        reg(SkillPerk.builder("armor_last_stand", "Last Stand", SkillCategory.ARMOR, SkillRarity.EPIC)
                .icon("minecraft:enchanted_golden_apple").maxRank(3)
                .desc(r -> "While below 40% HP, take " + (14 + r * 8) + "% less damage and gain Regeneration I.")
                .build());
        reg(SkillPerk.builder("armor_guardian_aura", "Vanguard Aura", SkillCategory.ARMOR, SkillRarity.EPIC)
                .icon("minecraft:bell").maxRank(3)
                .desc(r -> "Nearby allies within 10 blocks take " + (6 + r * 4) + "% less damage while you stand near them.")
                .build());
        reg(SkillPerk.builder("armor_juggernaut_stride", "Unstoppable", SkillCategory.ARMOR, SkillRarity.EPIC)
                .icon("minecraft:netherite_boots").maxRank(3)
                .attrAdd("minecraft:generic.armor_toughness", 2.0)
                .desc(r -> "Immune to Slowness while above 50% HP and +" + (r * 2) + " Armor Toughness.")
                .build());

        // Legendary (2)
        reg(SkillPerk.builder("armor_phase_dodge", "Ghost Step", SkillCategory.ARMOR, SkillRarity.LEGENDARY)
                .icon("minecraft:chorus_fruit").maxRank(3)
                .desc(r -> (6 + r * 8) + "% chance when struck to phase through the hit and take ZERO damage.")
                .build());
        reg(SkillPerk.builder("armor_undying_resolve", "Undying Resolve", SkillCategory.ARMOR, SkillRarity.LEGENDARY)
                .icon("minecraft:totem_of_undying").maxRank(2)
                .desc(r -> "Once every " + (140 - r * 25) + "s, lethal damage leaves you at 4 HP with 3s of invulnerability and Absorption.")
                .build());

        // Mythic / Every-5-Levels Majors (4)
        reg(SkillPerk.builder("active_aegis_dome", "Aegis Dome", SkillCategory.ARMOR, SkillRarity.MYTHIC)
                .active(24).maxRank(3).icon("minecraft:shield")
                .desc(r -> "[ACTIVE] Project a 7-block sanctuary for " + (5 + r) + "s granting you and nearby allies Resistance II and " + (4 + r * 2) + " Absorption HP.")
                .build());
        reg(SkillPerk.builder("active_shockwave_taunt", "Bastion Shockwave", SkillCategory.ARMOR, SkillRarity.MYTHIC)
                .active(16).maxRank(3).icon("minecraft:netherite_chestplate")
                .desc(r -> "[ACTIVE] Emit a golden shockwave that taunts nearby foes onto you, inflicts Weakness II for 5s, and grants " + (6 + r * 2) + " Absorption HP.")
                .build());
        reg(SkillPerk.builder("active_vengeful_pulse", "Vengeful Nova", SkillCategory.ARMOR, SkillRarity.MYTHIC)
                .active(20).maxRank(3).icon("minecraft:magma_block")
                .desc(r -> "[ACTIVE] Release 50% of damage taken in the last 8s (plus armor bonus) as a 6-block blast and heal " + (15 + r * 5) + "% Max HP.")
                .build());
        reg(SkillPerk.builder("capstone_immortal_bulwark", "Immortal Bulwark", SkillCategory.ARMOR, SkillRarity.MYTHIC)
                .maxRank(3).icon("minecraft:nether_star")
                .attrAdd("minecraft:generic.max_health", 6.0)
                .attrAdd("minecraft:generic.armor", 3.0)
                .attrAdd("puffish_attributes:resistance", 0.06)
                .desc(r -> "[CAPSTONE] Permanently +" + (r * 6) + " Max Health, +" + (r * 3) + " Armor, +" + (r * 6) + "% Resistance, and +" + (r * 5) + "% Hit Negation chance.")
                .build());
    }
}
