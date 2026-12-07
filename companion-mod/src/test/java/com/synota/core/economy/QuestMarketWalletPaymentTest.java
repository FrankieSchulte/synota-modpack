package com.synota.core.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuestMarketWalletPaymentTest {

    @Test
    void deductsFromEquippedWalletFirstWithExactChange() {
        // Equipped wallet has 1 Gold (10,000c), carried wallet has 5 Silver (500c), loose has 20 Silver (2,000c)
        // Market item costs 12 Silver (1,200c)
        long[] pools = {10_000L, 500L, 2_000L};
        QuestMarketWalletPayment.PoolDeductionPlan plan =
                QuestMarketWalletPayment.planPoolDeductions(pools, 1_200L);

        assertTrue(plan.affordable());
        assertEquals(12_500L, plan.totalAvailable());
        assertArrayEquals(new long[]{1_200L, 0L, 0L}, plan.deductFromPool());
        // Remaining in equipped wallet = 8,800c = 88 Silver (exact 100:1 change)
        assertEquals("88s", TerrariaCoinHelper.formatTerrariaCoins(pools[0] - plan.deductFromPool()[0]));
    }

    @Test
    void spansAcrossEquippedCarriedAndLooseCoinsLosslessly() {
        // Equipped wallet: 5s (500c), Carried wallet: 4s (400c), Loose: 10s (1,000c) -> total 19s
        // Market item costs 12s (1,200c)
        long[] pools = {500L, 400L, 1_000L};
        QuestMarketWalletPayment.PoolDeductionPlan plan =
                QuestMarketWalletPayment.planPoolDeductions(pools, 1_200L);

        assertTrue(plan.affordable());
        assertEquals(1_900L, plan.totalAvailable());
        assertArrayEquals(new long[]{500L, 400L, 300L}, plan.deductFromPool());
        long remaining = (pools[0] - plan.deductFromPool()[0])
                + (pools[1] - plan.deductFromPool()[1])
                + (pools[2] - plan.deductFromPool()[2]);
        assertEquals(700L, remaining);
    }

    @Test
    void rejectsUnaffordablePurchaseWithoutDeductingAnyCoins() {
        long[] pools = {500L, 200L, 100L}; // 8s total
        QuestMarketWalletPayment.PoolDeductionPlan plan =
                QuestMarketWalletPayment.planPoolDeductions(pools, 1_200L); // 12s needed

        assertFalse(plan.affordable());
        assertEquals(800L, plan.totalAvailable());
        assertArrayEquals(new long[]{0L, 0L, 0L}, plan.deductFromPool());
    }

    @Test
    void worksWithNoWalletUsingLooseCoinsOnly() {
        long[] pools = {10_000L}; // 1 Gold loose, no wallet
        QuestMarketWalletPayment.PoolDeductionPlan plan =
                QuestMarketWalletPayment.planPoolDeductions(pools, 2_500L); // 25 Silver

        assertTrue(plan.affordable());
        assertArrayEquals(new long[]{2_500L}, plan.deductFromPool());
        assertEquals("75s", TerrariaCoinHelper.formatTerrariaCoins(pools[0] - plan.deductFromPool()[0]));
    }
}
