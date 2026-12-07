package com.synota.core.client.graphics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IrisMushroomSeamFixTest {

    @Test
    void identifiesMushroomAndFungusRegistryPaths() {
        assertTrue(IrisMushroomSeamFix.isMushroomOrFungusPath("red_mushroom"));
        assertTrue(IrisMushroomSeamFix.isMushroomOrFungusPath("brown_mushroom"));
        assertTrue(IrisMushroomSeamFix.isMushroomOrFungusPath("crimson_fungus"));
        assertTrue(IrisMushroomSeamFix.isMushroomOrFungusPath("warped_fungus"));
        assertTrue(IrisMushroomSeamFix.isMushroomOrFungusPath("green_mushroom"));
        assertFalse(IrisMushroomSeamFix.isMushroomOrFungusPath("short_grass"));
        assertFalse(IrisMushroomSeamFix.isMushroomOrFungusPath("dandelion"));
        assertFalse(IrisMushroomSeamFix.isMushroomOrFungusPath("oak_sapling"));
    }

    @Test
    void resolvesPhotonSafeTargetAndLeavesSolasUntouched() {
        // Photon: short_grass=10002, dandelion=10002, red_mushroom=10002, red_mushroom_block=10014
        assertTrue(IrisMushroomSeamFix.isWavingPlantId(10002, 10002, 10002));
        assertEquals(10014, IrisMushroomSeamFix.resolveSafeTargetId(10014, 10014, 10002, 10002));

        // Solas: short_grass=10304, dandelion=10037, red_mushroom=10317 (already non-waving)
        assertFalse(IrisMushroomSeamFix.isWavingPlantId(10317, 10304, 10037));

        // Shader with no mushroom_block ID falls back to -1 (remove waving ID)
        assertEquals(-1, IrisMushroomSeamFix.resolveSafeTargetId(-1, -1, 10002, 10002));
        assertEquals(-1, IrisMushroomSeamFix.resolveSafeTargetId(10002, 10002, 10002, 10002));
    }
}
