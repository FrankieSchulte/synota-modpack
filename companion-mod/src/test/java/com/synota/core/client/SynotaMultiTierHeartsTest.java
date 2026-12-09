package com.synota.core.client;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SynotaMultiTierHeartsTest {

    @Test
    void tierMappingCoversNineRowsAndWrapsWithoutReturningToRed() {
        assertEquals(0, SynotaMultiTierHeartsHelper.tierForRow(0)); // Row 1: Red (1-20)
        assertEquals(1, SynotaMultiTierHeartsHelper.tierForRow(1)); // Row 2: Orange (21-40)
        assertEquals(2, SynotaMultiTierHeartsHelper.tierForRow(2)); // Row 3: Yellow (41-60)
        assertEquals(3, SynotaMultiTierHeartsHelper.tierForRow(3)); // Row 4: Green (61-80)
        assertEquals(4, SynotaMultiTierHeartsHelper.tierForRow(4)); // Row 5: Cyan (81-100)
        assertEquals(5, SynotaMultiTierHeartsHelper.tierForRow(5)); // Row 6: Blue (101-120)
        assertEquals(6, SynotaMultiTierHeartsHelper.tierForRow(6)); // Row 7: Purple (121-140)
        assertEquals(7, SynotaMultiTierHeartsHelper.tierForRow(7)); // Row 8: Magenta (141-160)
        assertEquals(8, SynotaMultiTierHeartsHelper.tierForRow(8)); // Row 9: White (161-180)
        // Row 10 (181-200) wraps to Orange (1) so Red (0) stays strictly reserved for critical 1-20 HP
        assertEquals(1, SynotaMultiTierHeartsHelper.tierForRow(9));
        assertEquals(2, SynotaMultiTierHeartsHelper.tierForRow(10));
    }

    @Test
    void slotPlanImplementsOptionAStackedHalfHeartOverLowerTier() {
        // 9 HP (4.5 Red hearts)
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(-1, 0, false), SynotaMultiTierHeartsHelper.planSlot(3, 9));
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(-1, 0, true), SynotaMultiTierHeartsHelper.planSlot(4, 9));
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(-1, -1, false), SynotaMultiTierHeartsHelper.planSlot(5, 9));

        // 21 HP (0.5 Orange peeking over Full Red on slot 0; Full Red on slots 1-9)
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(0, 1, true), SynotaMultiTierHeartsHelper.planSlot(0, 21));
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(-1, 0, false), SynotaMultiTierHeartsHelper.planSlot(1, 21));
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(-1, 0, false), SynotaMultiTierHeartsHelper.planSlot(9, 21));

        // 69 HP (4 Full Green, 1 Half Green over Full Yellow on slot 4, 5 Full Yellow on slots 5-9)
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(-1, 3, false), SynotaMultiTierHeartsHelper.planSlot(3, 69));
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(2, 3, true), SynotaMultiTierHeartsHelper.planSlot(4, 69));
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(-1, 2, false), SynotaMultiTierHeartsHelper.planSlot(5, 69));

        // 180 HP (10 Full White hearts)
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(-1, 8, false), SynotaMultiTierHeartsHelper.planSlot(9, 180));

        // 181 HP (Half Orange stacked over Full White on slot 0; Full White on slots 1-9)
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(8, 1, true), SynotaMultiTierHeartsHelper.planSlot(0, 181));
        assertEquals(new SynotaMultiTierHeartsHelper.SlotRenderPlan(-1, 8, false), SynotaMultiTierHeartsHelper.planSlot(1, 181));
    }

    @Test
    void allSixtyFourHeartSpritesAndAnimationMcmetaExistWithExactDimensions() throws Exception {
        ClassLoader cl = SynotaMultiTierHeartsHelper.class.getClassLoader();
        for (int tier = 1; tier <= SynotaMultiTierHeartsHelper.OVERFLOW_TIER_NAMES.length; tier++) {
            String name = SynotaMultiTierHeartsHelper.OVERFLOW_TIER_NAMES[tier - 1];
            SynotaMultiTierHeartsHelper.SpriteSet set = SynotaMultiTierHeartsHelper.overflowSpritesForTier(tier);
            assertNotNull(set);

            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/heart/" + name + "_full.png", 9, 9);
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/heart/" + name + "_half.png", 9, 18);
            verifyResourceExists(cl, "assets/synota_core/textures/gui/sprites/hud/heart/" + name + "_half.png.mcmeta");
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/heart/" + name + "_full_blinking.png", 9, 9);
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/heart/" + name + "_half_blinking.png", 9, 9);
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/heart/" + name + "_hardcore_full.png", 9, 18);
            verifyResourceExists(cl, "assets/synota_core/textures/gui/sprites/hud/heart/" + name + "_hardcore_full.png.mcmeta");
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/heart/" + name + "_hardcore_half.png", 9, 18);
            verifyResourceExists(cl, "assets/synota_core/textures/gui/sprites/hud/heart/" + name + "_hardcore_half.png.mcmeta");
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/heart/" + name + "_hardcore_full_blinking.png", 9, 9);
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/heart/" + name + "_hardcore_half_blinking.png", 9, 9);
        }
    }

    private static void verifyPng(ClassLoader cl, String path, int expectedW, int expectedH) throws Exception {
        try (InputStream in = cl.getResourceAsStream(path)) {
            assertNotNull(in, "Missing heart sprite: " + path);
            BufferedImage img = ImageIO.read(in);
            assertNotNull(img, "Unreadable PNG: " + path);
            assertEquals(expectedW, img.getWidth(), "Width mismatch for " + path);
            assertEquals(expectedH, img.getHeight(), "Height mismatch for " + path);
        }
    }

    private static void verifyResourceExists(ClassLoader cl, String path) throws Exception {
        try (InputStream in = cl.getResourceAsStream(path)) {
            assertNotNull(in, "Missing mcmeta: " + path);
            assertTrue(in.readAllBytes().length > 10, "Empty mcmeta: " + path);
        }
    }
}
