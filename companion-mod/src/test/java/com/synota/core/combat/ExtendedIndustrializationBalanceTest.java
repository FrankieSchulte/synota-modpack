package com.synota.core.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExtendedIndustrializationBalanceTest {

    @Test
    void electricToolsFitTier4DpsEnvelope() {
        var saber = CombatBalanceTable.MELEE_OVERRIDES.get("extended_industrialization:nano_saber");
        assertNotNull(saber, "Nano Saber must be rebalanced from its default 4.0 attack-speed 64 DPS");
        double saberRawDps = saber.targetTotalDamage() * saber.targetAttackSpeed();
        double saberAbility = CombatBalanceTable.MELEE_ABILITIES.get("extended_industrialization:nano_saber").bonusDps();
        assertTrue(saberRawDps + saberAbility >= 20.0 && saberRawDps + saberAbility <= 27.5,
                "Nano Saber Est. DPS should sit inside Tier 4 (20.0-27.5), was " + (saberRawDps + saberAbility));

        var laserDrill = CombatBalanceTable.MELEE_OVERRIDES.get("extended_industrialization:ultimate_laser_drill");
        assertNotNull(laserDrill, "Ultimate Laser Drill must be rebalanced from its default 84 DPS");
        double drillRawDps = laserDrill.targetTotalDamage() * laserDrill.targetAttackSpeed();
        double drillAbility = CombatBalanceTable.MELEE_ABILITIES.get("extended_industrialization:ultimate_laser_drill").bonusDps();
        assertTrue(drillRawDps + drillAbility >= 18.0 && drillRawDps + drillAbility <= 25.0,
                "Ultimate Laser Drill Est. DPS should stay below Tier 4 apex swords, was " + (drillRawDps + drillAbility));

        var chainsaw = CombatBalanceTable.MELEE_OVERRIDES.get("extended_industrialization:electric_chainsaw");
        assertNotNull(chainsaw);
        assertTrue(chainsaw.targetTotalDamage() * chainsaw.targetAttackSpeed() <= 18.0);

        var miningDrill = CombatBalanceTable.MELEE_OVERRIDES.get("extended_industrialization:electric_mining_drill");
        assertNotNull(miningDrill);
        assertTrue(miningDrill.targetTotalDamage() * miningDrill.targetAttackSpeed() <= 14.0);
    }

    @Test
    void nanoArmorMatchesTier4ProgressionAndQuantumStaysExempt() {
        double totalArmor = 0.0;
        double totalTough = 0.0;
        for (String piece : new String[]{
                "extended_industrialization:nano_helmet",
                "extended_industrialization:nano_chestplate",
                "extended_industrialization:nano_leggings",
                "extended_industrialization:nano_boots"
        }) {
            var target = CombatBalanceTable.ARMOR_OVERRIDES.get(piece);
            assertNotNull(target, "Missing Tier 4 armor override for " + piece);
            totalArmor += target.armor();
            totalTough += target.toughness();
        }
        assertTrue(totalArmor >= 26.0 && totalArmor <= 30.0, "Nano Suit armor should fit Tier 4 (26-30), was " + totalArmor);
        assertTrue(totalTough >= 14.0 && totalTough <= 18.0, "Nano Suit toughness should fit Tier 4 (14-18), was " + totalTough);
        assertEquals(
                CombatBalanceTable.ARMOR_OVERRIDES.get("extended_industrialization:nano_helmet"),
                CombatBalanceTable.ARMOR_OVERRIDES.get("extended_industrialization:nyano_helmet"),
                "Nyano Helmet should match Nano Helmet stats"
        );

        // Tier 5 Quantum Nano gear must never be capped
        assertNull(CombatBalanceTable.MELEE_OVERRIDES.get("extended_industrialization:nano_quantum_saber"));
        assertNull(CombatBalanceTable.ARMOR_OVERRIDES.get("extended_industrialization:nano_quantum_helmet"));
        assertNull(CombatBalanceTable.ARMOR_OVERRIDES.get("extended_industrialization:nyano_quantum_helmet"));
        assertNull(CombatBalanceTable.ARMOR_OVERRIDES.get("extended_industrialization:nano_quantum_chestplate"));
        assertNull(CombatBalanceTable.ARMOR_OVERRIDES.get("extended_industrialization:nano_quantum_leggings"));
        assertNull(CombatBalanceTable.ARMOR_OVERRIDES.get("extended_industrialization:nano_quantum_boots"));
    }
}
