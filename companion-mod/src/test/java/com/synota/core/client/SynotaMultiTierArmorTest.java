package com.synota.core.client;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class SynotaMultiTierArmorTest {

    @Test
    void tierMappingCoversEightRowsAndWrapsWithoutReturningToSteel() {
        assertEquals(0, SynotaMultiTierArmorHelper.tierForRow(0)); // Row 1: Steel (1-20)
        assertEquals(1, SynotaMultiTierArmorHelper.tierForRow(1)); // Row 2: Diamond (21-40)
        assertEquals(2, SynotaMultiTierArmorHelper.tierForRow(2)); // Row 3: Gold (41-60)
        assertEquals(3, SynotaMultiTierArmorHelper.tierForRow(3)); // Row 4: Emerald (61-80)
        assertEquals(4, SynotaMultiTierArmorHelper.tierForRow(4)); // Row 5: Sapphire (81-100)
        assertEquals(5, SynotaMultiTierArmorHelper.tierForRow(5)); // Row 6: Amethyst (101-120)
        assertEquals(6, SynotaMultiTierArmorHelper.tierForRow(6)); // Row 7: Crimson (121-140)
        assertEquals(7, SynotaMultiTierArmorHelper.tierForRow(7)); // Row 8: Quantum Pearl (141-160)
        // Row 9 (161-180) wraps to Diamond (1), keeping Steel uniquely Row 1
        assertEquals(1, SynotaMultiTierArmorHelper.tierForRow(8));
    }

    @Test
    void slotPlanHandlesRowTransitionsHalfSplitsAndSkipEmpty() {
        // 9 pts with skipEmpty=true -> 4 full Steel, 1 half Steel over empty, 5 skipped
        assertEquals(new SynotaMultiTierArmorHelper.SlotRenderPlan(-2, 0, false),
                SynotaMultiTierArmorHelper.planSlot(3, 9, true, true));
        assertEquals(new SynotaMultiTierArmorHelper.SlotRenderPlan(-1, 0, true),
                SynotaMultiTierArmorHelper.planSlot(4, 9, true, true));
        assertEquals(new SynotaMultiTierArmorHelper.SlotRenderPlan(-2, -1, false),
                SynotaMultiTierArmorHelper.planSlot(5, 9, true, true));

        // Same 9 pts with skipEmpty=false -> trailing slots show empty container (-1)
        assertEquals(new SynotaMultiTierArmorHelper.SlotRenderPlan(-1, -1, false),
                SynotaMultiTierArmorHelper.planSlot(5, 9, true, false));

        // 25 pts (Diamond over Steel): slots 0-1 full Diamond, slot 2 half Diamond over Steel, slots 3-9 full Steel
        assertEquals(new SynotaMultiTierArmorHelper.SlotRenderPlan(-2, 1, false),
                SynotaMultiTierArmorHelper.planSlot(1, 25, true, true));
        assertEquals(new SynotaMultiTierArmorHelper.SlotRenderPlan(0, 1, true),
                SynotaMultiTierArmorHelper.planSlot(2, 25, true, true));
        assertEquals(new SynotaMultiTierArmorHelper.SlotRenderPlan(-2, 0, false),
                SynotaMultiTierArmorHelper.planSlot(3, 25, true, true));

        // 161 pts -> Half Diamond over Full Quantum Pearl on slot 0
        assertEquals(new SynotaMultiTierArmorHelper.SlotRenderPlan(7, 1, true),
                SynotaMultiTierArmorHelper.planSlot(0, 161, true, true));
        assertEquals(new SynotaMultiTierArmorHelper.SlotRenderPlan(-2, 7, false),
                SynotaMultiTierArmorHelper.planSlot(1, 161, true, true));
    }

    @Test
    void allFiftyArmorAndShieldSpritesExistWithExactDimensions() throws Exception {
        ClassLoader cl = SynotaMultiTierArmorHelper.class.getClassLoader();
        verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/armor/armor_empty.png", 9, 9);
        verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/armor/shield_empty.png", 9, 9);
        for (String tier : SynotaMultiTierArmorHelper.TIER_NAMES) {
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/armor/armor_" + tier + "_full.png", 9, 9);
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/armor/armor_" + tier + "_half_left.png", 9, 9);
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/armor/armor_" + tier + "_half_right.png", 9, 9);
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/armor/shield_" + tier + "_full.png", 9, 9);
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/armor/shield_" + tier + "_half_left.png", 9, 9);
            verifyPng(cl, "assets/synota_core/textures/gui/sprites/hud/armor/shield_" + tier + "_half_right.png", 9, 9);
        }
    }

    private static void verifyPng(ClassLoader cl, String path, int w, int h) throws Exception {
        try (InputStream in = cl.getResourceAsStream(path)) {
            assertNotNull(in, "Missing sprite: " + path);
            BufferedImage img = ImageIO.read(in);
            assertNotNull(img, "Unreadable PNG: " + path);
            assertEquals(w, img.getWidth(), "Width mismatch for " + path);
            assertEquals(h, img.getHeight(), "Height mismatch for " + path);
        }
    }
}
