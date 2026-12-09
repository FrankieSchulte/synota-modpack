package com.synota.core.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CarryOnRenderFixesTest {

    @Test
    void hermitCrabWithShellNeverClipsCameraOrBlocksCrosshair() {
        // Hybrid Aquatic Hermit Crab: EntityDimensions.fixed(0.5f, 0.3f), variable size up to +5 (1.25x)
        for (float extraScale : new float[]{0.75F, 1.00F, 1.25F}) {
            CarryOnRenderFixes.VisualBounds bounds =
                    CarryOnRenderFixes.estimateVisualBounds(0.5F, 0.3F, extraScale, true);
            CarryOnRenderFixes.FirstPersonTransform fp =
                    CarryOnRenderFixes.computeFirstPersonEntityTransform(bounds);

            assertTrue(bounds.height() >= 0.95F * extraScale - 1e-4F,
                    "Shelled hermit crab visual height must account for shell overhead");
            assertTrue(fp.frontDistance(bounds) >= 0.719F,
                    "Front surface must stay safely ahead of the camera near plane, got " + fp.frontDistance(bounds));
            assertTrue(fp.topViewRatio(bounds) <= -0.159F,
                    "Top of shell must stay cleanly below the crosshair, got " + fp.topViewRatio(bounds));
            assertTrue(fp.midViewRatio(bounds) > -0.68F,
                    "Center of carried mob must stay visible above the bottom edge of 70 deg hand FOV, got " + fp.midViewRatio(bounds));
        }
    }

    @Test
    void allCommonMobSizesStayBelowCrosshairAndVisibleInFirstPerson() {
        float[][] mobs = new float[][]{
                // {rawWidth, rawHeight}
                {0.4F, 0.5F},   // Rabbit
                {0.4F, 0.7F},   // Chicken
                {0.6F, 0.7F},   // Cat
                {0.6F, 0.85F},  // Wolf
                {0.9F, 0.9F},   // Pig
                {0.9F, 1.3F},   // Sheep
                {0.9F, 1.4F},   // Cow
                {0.6F, 1.95F},  // Villager
                {1.4F, 0.9F},   // Spider
                {1.2F, 0.4F},   // Turtle
                {1.5F, 1.5F}    // Max configured Carry On entity size
        };

        for (float[] mob : mobs) {
            CarryOnRenderFixes.VisualBounds bounds =
                    CarryOnRenderFixes.estimateVisualBounds(mob[0], mob[1], 1.0F, false);
            CarryOnRenderFixes.FirstPersonTransform fp =
                    CarryOnRenderFixes.computeFirstPersonEntityTransform(bounds);

            assertTrue(fp.scale() >= CarryOnRenderFixes.FP_MIN_SCALE && fp.scale() <= CarryOnRenderFixes.FP_MAX_SCALE,
                    "Scale out of range for " + mob[0] + "x" + mob[1] + ": " + fp.scale());
            assertTrue(fp.centerDistance() >= CarryOnRenderFixes.FP_MIN_CENTER_DISTANCE - 1e-4F,
                    "Center distance too close for " + mob[0] + "x" + mob[1]);
            assertTrue(fp.frontDistance(bounds) >= CarryOnRenderFixes.FP_MIN_FRONT_CLEARANCE - 1e-4F,
                    "Front clearance too close for " + mob[0] + "x" + mob[1]);
            assertTrue(fp.topViewRatio(bounds) <= -CarryOnRenderFixes.FP_TOP_BELOW_CROSSHAIR_RATIO + 1e-4F,
                    "Mob top too high for " + mob[0] + "x" + mob[1] + ": " + fp.topViewRatio(bounds));
            assertTrue(fp.midViewRatio(bounds) > -0.68F,
                    "Mob center pushed off bottom of screen for " + mob[0] + "x" + mob[1] + ": " + fp.midViewRatio(bounds));
        }
    }

    @Test
    void largeMobsScaleDownProportionallyInFirstPerson() {
        CarryOnRenderFixes.FirstPersonTransform pig = CarryOnRenderFixes.computeFirstPersonEntityTransform(
                CarryOnRenderFixes.estimateVisualBounds(0.9F, 0.9F, 1.0F, false));
        CarryOnRenderFixes.FirstPersonTransform cow = CarryOnRenderFixes.computeFirstPersonEntityTransform(
                CarryOnRenderFixes.estimateVisualBounds(0.9F, 1.4F, 1.0F, false));
        CarryOnRenderFixes.FirstPersonTransform villager = CarryOnRenderFixes.computeFirstPersonEntityTransform(
                CarryOnRenderFixes.estimateVisualBounds(0.6F, 1.95F, 1.0F, false));

        assertTrue(cow.scale() < pig.scale(), "Cow should scale smaller than pig in 1st person");
        assertTrue(villager.scale() < cow.scale(), "Villager should scale smaller than cow in 1st person");
    }

    @Test
    void thirdPersonEntityTransformPlacesMobInFrontOfHands() {
        CarryOnRenderFixes.ThirdPersonEntityTransform hermitCrab =
                CarryOnRenderFixes.computeThirdPersonEntityTransform(0.5F, 0.3F, 1.0F, false, false);
        assertEquals(0.0F, hermitCrab.preScaleYOffset(), 1e-4F);
        assertTrue(hermitCrab.scale() >= 0.70F && hermitCrab.scale() <= 0.78F);
        assertEquals(1.0F, hermitCrab.localYOffset(), 1e-4F);
        assertEquals(0.70F, hermitCrab.localZOffset(), 1e-4F);

        // World-space placement: ~0.78 blocks up and ~0.55 blocks in front of the player
        float worldY = hermitCrab.preScaleYOffset() + hermitCrab.scale() * hermitCrab.localYOffset();
        float worldZ = hermitCrab.scale() * hermitCrab.localZOffset();
        assertTrue(worldY > 0.65F && worldY < 0.90F, "Expected mob around hand height, got " + worldY);
        assertTrue(worldZ > 0.45F && worldZ < 0.75F, "Expected mob in front of torso, got " + worldZ);

        // Sneaking lowers the carried mob to match crouched player hands
        CarryOnRenderFixes.ThirdPersonEntityTransform sneakingPig =
                CarryOnRenderFixes.computeThirdPersonEntityTransform(0.9F, 0.9F, 1.0F, true, false);
        assertEquals(-0.24F, sneakingPig.preScaleYOffset(), 1e-4F);
        assertEquals(0.80F, sneakingPig.localZOffset(), 1e-4F);
    }

    @Test
    void thirdPersonAndFirstPersonGuardsAgainstInvalidDimensions() {
        CarryOnRenderFixes.VisualBounds nanBounds =
                CarryOnRenderFixes.estimateVisualBounds(Float.NaN, -1.0F, Float.POSITIVE_INFINITY, false);
        assertTrue(Float.isFinite(nanBounds.width()) && nanBounds.width() > 0.0F);
        assertTrue(Float.isFinite(nanBounds.height()) && nanBounds.height() > 0.0F);

        CarryOnRenderFixes.FirstPersonTransform fp = CarryOnRenderFixes.computeFirstPersonEntityTransform(nanBounds);
        assertTrue(Float.isFinite(fp.scale()) && Float.isFinite(fp.translateY()) && Float.isFinite(fp.translateZ()));

        CarryOnRenderFixes.ThirdPersonEntityTransform tp =
                CarryOnRenderFixes.computeThirdPersonEntityTransform(0.0F, Float.NaN, 0.0F, false, false);
        assertTrue(Float.isFinite(tp.scale()) && tp.scale() >= 0.35F);
        assertTrue(Float.isFinite(tp.localYOffset()) && Float.isFinite(tp.localZOffset()));
    }
}
