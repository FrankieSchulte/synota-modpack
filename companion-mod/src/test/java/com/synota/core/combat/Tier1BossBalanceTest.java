package com.synota.core.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Tier1BossBalanceTest {

    private static double netDamageAfterArmor(double rawDamage, double armor, double toughness) {
        double effArmor = Math.min(20.0, Math.max(armor / 5.0, armor - (4.0 * rawDamage) / (toughness + 8.0)));
        return rawDamage * (1.0 - effArmor / 25.0);
    }

    @Test
    void tier1BossesDoNotOneShotFullTier1IronArmorSoloOrTwoPlayerCoop() {
        double ironArmor = 15.0;
        double ironToughness = 0.0;
        double coop2pMult = 1.08; // +8% per extra player

        // Ferrous Wroughtnaut vertical slam (30.0 base)
        double wroughtMult = CombatBalanceTable.bossDamageMultiplier("mowziesmobs:ferrous_wroughtnaut", 1);
        double wroughtSolo = netDamageAfterArmor(30.0 * wroughtMult, ironArmor, ironToughness);
        double wrought2p = netDamageAfterArmor(30.0 * wroughtMult * coop2pMult, ironArmor, ironToughness);
        assertTrue(wroughtSolo < 16.0, "Wroughtnaut solo vertical slam should not one-shot full Iron (" + wroughtSolo + " HP)");
        assertTrue(wroughtSolo >= 10.0, "Wroughtnaut solo vertical slam should still feel heavy (" + wroughtSolo + " HP)");
        assertTrue(wrought2p < 18.0, "Wroughtnaut 2p co-op vertical slam should not one-shot full Iron (" + wrought2p + " HP)");

        // Frostmaw slam (~22.0 base)
        double frostMult = CombatBalanceTable.bossDamageMultiplier("mowziesmobs:frostmaw", 1);
        double frostSolo = netDamageAfterArmor(22.0 * frostMult, ironArmor, ironToughness);
        double frost2p = netDamageAfterArmor(22.0 * frostMult * coop2pMult, ironArmor, ironToughness);
        assertTrue(frostSolo < 15.0, "Frostmaw solo slam should not one-shot full Iron (" + frostSolo + " HP)");
        assertTrue(frost2p < 17.0, "Frostmaw 2p co-op slam should not one-shot full Iron (" + frost2p + " HP)");

        // Umvuthi supernova (30.0 base)
        double umvuthiMult = CombatBalanceTable.bossDamageMultiplier("mowziesmobs:umvuthi", 1);
        double umvuthiSolo = netDamageAfterArmor(30.0 * umvuthiMult, ironArmor, ironToughness);
        double umvuthi2p = netDamageAfterArmor(30.0 * umvuthiMult * coop2pMult, ironArmor, ironToughness);
        assertTrue(umvuthiSolo < 18.0, "Umvuthi solo supernova should not one-shot full Iron (" + umvuthiSolo + " HP)");
        assertTrue(umvuthi2p < 19.5, "Umvuthi 2p co-op supernova should not one-shot full Iron (" + umvuthi2p + " HP)");

        // Void Blossom floor spike (12.0 base)
        double blossomMult = CombatBalanceTable.bossDamageMultiplier("bosses_of_mass_destruction:void_blossom", 1);
        double blossomSolo = netDamageAfterArmor(12.0 * blossomMult, ironArmor, ironToughness);
        assertTrue(blossomSolo < 9.0, "Void Blossom spike should deal reasonable Tier 1 damage (" + blossomSolo + " HP)");
    }

    @Test
    void tier1BossHpAndArmorSitCleanlyBelowTier2() {
        assertEquals(110.0, CombatBalanceTable.BOSS_TARGET_MAX_HP.get("mowziesmobs:ferrous_wroughtnaut"));
        assertEquals(200.0, CombatBalanceTable.BOSS_TARGET_MAX_HP.get("mowziesmobs:umvuthi"));
        assertEquals(260.0, CombatBalanceTable.BOSS_TARGET_MAX_HP.get("mowziesmobs:frostmaw"));
        assertEquals(260.0, CombatBalanceTable.BOSS_TARGET_MAX_HP.get("bosses_of_mass_destruction:void_blossom"));

        assertEquals(1.00, CombatBalanceTable.bossDamageMultiplierForTier(1));
        assertEquals(2.0, CombatBalanceTable.bossBonusArmorForTier(1));

        // Tier 2+ bosses retain their tier scaling when no per-boss override exists
        assertEquals(1.25, CombatBalanceTable.bossDamageMultiplier("aether:slider", 2));
        assertEquals(1.40, CombatBalanceTable.bossDamageMultiplier("cataclysm:ignis", 3));
        assertEquals(1.55, CombatBalanceTable.bossDamageMultiplier("cataclysm:the_leviathan", 4));
    }
}
