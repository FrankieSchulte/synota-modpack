package com.synota.core.skills;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SkillRegistryRerollTest {

    @Test
    void unweightedRerollDistributesAcrossAllSubtracksAndExcludesReplacedPerk() {
        RandomSource rng = RandomSource.create(123456789L);
        String excluded = "melee_swift_hands";
        Map<PerkSubcategory, Integer> unweightedCounts = new EnumMap<>(PerkSubcategory.class);
        Map<PerkSubcategory, Integer> weightedCounts = new EnumMap<>(PerkSubcategory.class);

        int trials = 1500;
        for (int i = 0; i < trials; i++) {
            List<String> unweighted = SkillRegistry.rollThreeOffers(
                    SkillCategory.MELEE, 3, Map.of(), null, null, excluded, rng
            );
            assertEquals(3, unweighted.size());
            assertEquals(3, new HashSet<>(unweighted).size(), "Offers must be distinct");
            assertFalse(unweighted.contains(excluded), "Replaced perk must be excluded");
            for (String id : unweighted) {
                SkillPerk perk = SkillRegistry.get(id);
                assertNotNull(perk);
                unweightedCounts.merge(perk.subcategory, 1, Integer::sum);
            }

            List<String> weighted = SkillRegistry.rollThreeOffers(
                    SkillCategory.MELEE, 3, Map.of(), PerkSubcategory.MELEE_FAST, PerkSubcategory.MELEE_FAST, excluded, rng
            );
            for (String id : weighted) {
                SkillPerk perk = SkillRegistry.get(id);
                assertNotNull(perk);
                weightedCounts.merge(perk.subcategory, 1, Integer::sum);
            }
        }

        // Every Melee subtrack should receive substantial unweighted picks
        for (PerkSubcategory sub : List.of(
                PerkSubcategory.MELEE_GENERAL,
                PerkSubcategory.MELEE_HEAVY,
                PerkSubcategory.MELEE_FAST,
                PerkSubcategory.MELEE_REACH,
                PerkSubcategory.MELEE_SPELLBLADE
        )) {
            assertTrue(unweightedCounts.getOrDefault(sub, 0) >= 350,
                    "Expected unweighted rerolls to offer " + sub + " freely, got " + unweightedCounts);
        }

        // Non-active subtracks (e.g. Heavy & Spellblade) must appear much more often in unweighted rerolls
        // than in Fast-weighted normal level-ups.
        int unweightedOfftrack = unweightedCounts.getOrDefault(PerkSubcategory.MELEE_HEAVY, 0)
                + unweightedCounts.getOrDefault(PerkSubcategory.MELEE_SPELLBLADE, 0);
        int weightedOfftrack = weightedCounts.getOrDefault(PerkSubcategory.MELEE_HEAVY, 0)
                + weightedCounts.getOrDefault(PerkSubcategory.MELEE_SPELLBLADE, 0);
        assertTrue(unweightedOfftrack > weightedOfftrack * 2,
                "Expected unweighted off-track rolls (" + unweightedOfftrack + ") >> weighted (" + weightedOfftrack + ")");
    }

    @Test
    void unweightedRerollPreservesGuaranteedLegendaryMilestones() {
        RandomSource rng = RandomSource.create(42L);
        Set<PerkSubcategory> seenSubs = new HashSet<>();
        for (int i = 0; i < 60; i++) {
            List<String> offers = SkillRegistry.rollThreeOffers(
                    SkillCategory.MELEE, 5, Map.of(), null, null, null, rng
            );
            assertEquals(3, offers.size());
            assertEquals(3, new HashSet<>(offers).size());
            for (String id : offers) {
                SkillPerk p = SkillRegistry.get(id);
                assertNotNull(p);
                assertEquals(SkillRarity.LEGENDARY, p.rarity);
                seenSubs.add(p.subcategory);
            }
        }
        assertTrue(seenSubs.size() >= 4, "Unweighted legendary rerolls should cover diverse subtracks: " + seenSubs);
    }
}
