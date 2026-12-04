package com.synota.core.perf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SynotaDioramaBakerCapTest {

    @Test
    void caps16GbAndLowCoreRigsToOneBaker() {
        assertEquals(1, SynotaDioramaBakerCap.resolveMaxBakers(0, 16_384L, 16));
        assertEquals(1, SynotaDioramaBakerCap.resolveMaxBakers(0, 32_768L, 8));
        assertEquals(1, SynotaDioramaBakerCap.resolveMaxBakers(0, 16_384L, 6));
    }

    @Test
    void caps24GbAnd32GbHighCoreRigsToTwoBakers() {
        assertEquals(2, SynotaDioramaBakerCap.resolveMaxBakers(0, 24_576L, 12));
        assertEquals(2, SynotaDioramaBakerCap.resolveMaxBakers(0, 32_768L, 16));
    }

    @Test
    void respectsExplicitManualOverride() {
        assertEquals(1, SynotaDioramaBakerCap.resolveMaxBakers(1, 32_768L, 16));
        assertEquals(3, SynotaDioramaBakerCap.resolveMaxBakers(3, 16_384L, 6));
        assertEquals(4, SynotaDioramaBakerCap.resolveMaxBakers(4, 24_576L, 12));
    }
}
