package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * Multi-tier Reimagined-matched health bar renderer integrated cleanly into Overflowing Bars'
 * {@code HealthBarRenderer#renderHearts}.
 *
 * <p>Replaces Overflowing Bars' single flat vanilla-styled orange overflow row with 9 crisp
 * Reimagined-matched jewel-shaded tiers (Row 1 native Reimagined Red → Orange → Yellow → Green →
 * Cyan → Blue → Purple → Magenta → White/Pearl, cycling Orange..White above 180 HP so Red always
 * uniquely signals the critical bottom 1–20 HP row).
 *
 * <p>Half-hearts on upper rows use Option A: the previous tier's full heart is drawn underneath and
 * the current tier's animated shrunk-down 7×7 pulsing half-heart is layered cleanly on top so a
 * subtle lower-tier corner rim peeks through.
 */
public final class SynotaMultiTierHeartsHelper {
    public static final String[] OVERFLOW_TIER_NAMES = {
            "orange",  // Row 2 (21-40 HP)
            "yellow",  // Row 3 (41-60 HP)
            "green",   // Row 4 (61-80 HP)
            "cyan",    // Row 5 (81-100 HP)
            "blue",    // Row 6 (101-120 HP)
            "purple",  // Row 7 (121-140 HP)
            "magenta", // Row 8 (141-160 HP)
            "white"    // Row 9 (161-180 HP)
    };

    private static final SpriteSet[] OVERFLOW_SPRITES = buildSpriteSets();

    private SynotaMultiTierHeartsHelper() {}

    public record SpriteSet(
            ResourceLocation full,
            ResourceLocation fullBlinking,
            ResourceLocation half,
            ResourceLocation halfBlinking,
            ResourceLocation hardcoreFull,
            ResourceLocation hardcoreFullBlinking,
            ResourceLocation hardcoreHalf,
            ResourceLocation hardcoreHalfBlinking
    ) {
        public ResourceLocation get(boolean hardcore, boolean halfHeart, boolean blinking) {
            if (hardcore) {
                if (halfHeart) {
                    return blinking ? hardcoreHalfBlinking : hardcoreHalf;
                }
                return blinking ? hardcoreFullBlinking : hardcoreFull;
            }
            if (halfHeart) {
                return blinking ? halfBlinking : half;
            }
            return blinking ? fullBlinking : full;
        }
    }

    /**
     * Pure deterministic resolution of what to draw for one heart slot (0..9) at a given HP value.
     *
     * @param underTier tier index for the underneath full heart (-1 = none / empty container, 0 = Red, 1..8 = Orange..White)
     * @param topTier   tier index for the top heart (-1 = none, 0 = Red, 1..8 = Orange..White)
     * @param topHalf   whether {@code topTier} should render as a half-heart
     */
    public record SlotRenderPlan(int underTier, int topTier, boolean topHalf) {}

    /**
     * Maps a 0-based health row index (0 = 1-20 HP, 1 = 21-40 HP, ..., 8 = 161-180 HP, 9 = 181-200 HP)
     * to a tier index: 0 = native Reimagined Red, 1..8 = Orange..White.
     *
     * <p>Row 0 is exclusively Red; rows >= 1 cycle 1..8 (Orange..White) so high-HP rows above 180 HP
     * never visually look like low-HP Red.
     */
    public static int tierForRow(int row) {
        if (row <= 0) {
            return 0;
        }
        return 1 + ((row - 1) % OVERFLOW_TIER_NAMES.length);
    }

    /**
     * Computes the exact under-layer and top-layer heart tiers for slot {@code slotIndex} (0..9)
     * given {@code hp} points (20 points per row).
     */
    public static SlotRenderPlan planSlot(int slotIndex, int hp) {
        if (hp <= 0 || slotIndex < 0 || slotIndex >= 10) {
            return new SlotRenderPlan(-1, -1, false);
        }
        int topRow = (hp - 1) / 20;
        int rem = ((hp - 1) % 20) + 1; // 1..20 filled in topRow
        int slotFullHp = slotIndex * 2 + 2;
        int slotHalfHp = slotIndex * 2 + 1;

        int topTier = tierForRow(topRow);
        if (slotFullHp <= rem) {
            return new SlotRenderPlan(-1, topTier, false);
        }
        if (slotHalfHp == rem) {
            int underTier = topRow > 0 ? tierForRow(topRow - 1) : -1;
            return new SlotRenderPlan(underTier, topTier, true);
        }
        // Slot is past rem in topRow -> filled by previous row if topRow > 0, else empty container
        if (topRow > 0) {
            return new SlotRenderPlan(-1, tierForRow(topRow - 1), false);
        }
        return new SlotRenderPlan(-1, -1, false);
    }

    public static SpriteSet overflowSpritesForTier(int tier) {
        if (tier < 1 || tier > OVERFLOW_SPRITES.length) {
            return null;
        }
        return OVERFLOW_SPRITES[tier - 1];
    }

    /**
     * Renders the complete stacked health + absorption heart rows using Reimagined-matched multi-tier
     * sprites. Invoked from {@link com.synota.core.mixin.OverflowingBarsHeartsMixin}.
     */
    public static boolean renderHearts(
            GuiGraphics guiGraphics,
            Player player,
            RandomSource random,
            int posX,
            int posY,
            int regenHeartIndex,
            float maxHealth,
            int currentHealth,
            int displayHealth,
            int absorptionAmount,
            boolean renderHighlight
    ) {
        if (guiGraphics == null || player == null) {
            return false;
        }

        boolean hardcore = player.level().getLevelData().isHardcore();
        int maxRowHearts = Math.min(10, Mth.ceil(maxHealth / 2.0));
        int maxAbsorptionSlots = 20 - maxRowHearts;
        int absorptionHearts = Math.min(maxAbsorptionSlots, Mth.ceil(absorptionAmount / 2.0));

        Gui.HeartType statusOverride = resolveStatusHeart(player);

        for (int i = 0; i < maxRowHearts + absorptionHearts; i++) {
            int heartX = posX + (i % 10) * 8;
            int heartY = posY - (i / 10) * 10;

            if (currentHealth + absorptionAmount <= 4 && random != null) {
                heartY += random.nextInt(2);
            }
            if (i < maxRowHearts && i == regenHeartIndex) {
                heartY -= 2;
            }

            guiGraphics.pose().pushPose();

            // 1. Base container
            blitVanillaHeart(guiGraphics, Gui.HeartType.CONTAINER, heartX, heartY, hardcore, false, renderHighlight);

            // 2. Absorption row slots
            if (i >= maxRowHearts) {
                renderAbsorptionSlot(guiGraphics, i - maxRowHearts, maxAbsorptionSlots, absorptionAmount, heartX, heartY, hardcore);
            } else {
                // 3. Damage highlight / blink pass (displayHealth)
                if (renderHighlight && displayHealth > 0) {
                    renderHealthSlot(guiGraphics, i, displayHealth, statusOverride, heartX, heartY, hardcore, true);
                }
                // 4. Current live health pass
                if (currentHealth > 0) {
                    renderHealthSlot(guiGraphics, i, currentHealth, statusOverride, heartX, heartY, hardcore, false);
                }
            }

            guiGraphics.pose().popPose();
        }
        return true;
    }

    private static void renderHealthSlot(
            GuiGraphics guiGraphics,
            int slotIndex,
            int hp,
            Gui.HeartType statusOverride,
            int x,
            int y,
            boolean hardcore,
            boolean blinking
    ) {
        SlotRenderPlan plan = planSlot(slotIndex, hp);
        if (plan.topTier() < 0) {
            return;
        }

        if (statusOverride != null) {
            if (plan.underTier() >= 0) {
                blitVanillaHeart(guiGraphics, statusOverride, x, y, hardcore, false, blinking);
            }
            blitVanillaHeart(guiGraphics, statusOverride, x, y, hardcore, plan.topHalf(), blinking);
            return;
        }

        if (plan.underTier() >= 0) {
            blitTierHeart(guiGraphics, plan.underTier(), x, y, hardcore, false, blinking);
        }
        blitTierHeart(guiGraphics, plan.topTier(), x, y, hardcore, plan.topHalf(), blinking);
    }

    private static void renderAbsorptionSlot(
            GuiGraphics guiGraphics,
            int absSlotIndex,
            int maxAbsorptionSlots,
            int absorptionAmount,
            int x,
            int y,
            boolean hardcore
    ) {
        if (absorptionAmount <= 0 || maxAbsorptionSlots <= 0) {
            return;
        }
        int rowCap = maxAbsorptionSlots * 2;
        int absRow = (absorptionAmount - 1) / rowCap;
        int rem = ((absorptionAmount - 1) % rowCap) + 1;
        int slotFull = absSlotIndex * 2 + 2;
        int slotHalf = absSlotIndex * 2 + 1;

        if (absRow == 0) {
            if (slotFull <= rem) {
                blitVanillaHeart(guiGraphics, Gui.HeartType.ABSORBING, x, y, hardcore, false, false);
            } else if (slotHalf == rem) {
                blitVanillaHeart(guiGraphics, Gui.HeartType.ABSORBING, x, y, hardcore, true, false);
            }
            return;
        }

        // Stacked absorption above 1 full row: Row 0 = native Absorption gold, Row 1+ = Reimagined overflow tiers
        int topTier = tierForRow(absRow);
        int underRow = absRow - 1;
        if (slotFull <= rem) {
            blitTierHeart(guiGraphics, topTier, x, y, hardcore, false, false);
        } else if (slotHalf == rem) {
            if (underRow == 0) {
                blitVanillaHeart(guiGraphics, Gui.HeartType.ABSORBING, x, y, hardcore, false, false);
            } else {
                blitTierHeart(guiGraphics, tierForRow(underRow), x, y, hardcore, false, false);
            }
            blitTierHeart(guiGraphics, topTier, x, y, hardcore, true, false);
        } else {
            if (underRow == 0) {
                blitVanillaHeart(guiGraphics, Gui.HeartType.ABSORBING, x, y, hardcore, false, false);
            } else {
                blitTierHeart(guiGraphics, tierForRow(underRow), x, y, hardcore, false, false);
            }
        }
    }

    private static void blitTierHeart(
            GuiGraphics guiGraphics,
            int tier,
            int x,
            int y,
            boolean hardcore,
            boolean halfHeart,
            boolean blinking
    ) {
        if (tier <= 0) {
            blitVanillaHeart(guiGraphics, Gui.HeartType.NORMAL, x, y, hardcore, halfHeart, blinking);
            return;
        }
        SpriteSet set = overflowSpritesForTier(tier);
        if (set == null) {
            blitVanillaHeart(guiGraphics, Gui.HeartType.NORMAL, x, y, hardcore, halfHeart, blinking);
            return;
        }
        guiGraphics.pose().translate(0.0f, 0.0f, 0.03f);
        guiGraphics.blitSprite(set.get(hardcore, halfHeart, blinking), x, y, 9, 9);
    }

    private static void blitVanillaHeart(
            GuiGraphics guiGraphics,
            Gui.HeartType type,
            int x,
            int y,
            boolean hardcore,
            boolean halfHeart,
            boolean blinking
    ) {
        guiGraphics.pose().translate(0.0f, 0.0f, 0.03f);
        guiGraphics.blitSprite(type.getSprite(hardcore, halfHeart, blinking), x, y, 9, 9);
    }

    private static Gui.HeartType resolveStatusHeart(Player player) {
        if (player.hasEffect(MobEffects.WITHER)) {
            return Gui.HeartType.WITHERED;
        }
        if (player.hasEffect(MobEffects.POISON)) {
            return Gui.HeartType.POISIONED;
        }
        if (player.isFullyFrozen()) {
            return Gui.HeartType.FROZEN;
        }
        return null;
    }

    private static SpriteSet[] buildSpriteSets() {
        SpriteSet[] sets = new SpriteSet[OVERFLOW_TIER_NAMES.length];
        for (int i = 0; i < OVERFLOW_TIER_NAMES.length; i++) {
            String name = OVERFLOW_TIER_NAMES[i];
            sets[i] = new SpriteSet(
                    spriteId(name + "_full"),
                    spriteId(name + "_full_blinking"),
                    spriteId(name + "_half"),
                    spriteId(name + "_half_blinking"),
                    spriteId(name + "_hardcore_full"),
                    spriteId(name + "_hardcore_full_blinking"),
                    spriteId(name + "_hardcore_half"),
                    spriteId(name + "_hardcore_half_blinking")
            );
        }
        return sets;
    }

    private static ResourceLocation spriteId(String suffix) {
        return ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "hud/heart/" + suffix);
    }
}
