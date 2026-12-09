package com.synota.core.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.synota.core.SynotaCore;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Multi-tier Reimagined-matched Armor &amp; Armor Toughness HUD renderer integrated cleanly into
 * Overflowing Bars' {@code ArmorBarRenderer}.
 *
 * <p>Restores Reimagined's sculpted steel chestplate and shield icons on Row 1 (1–20 pts) — which
 * Overflowing Bars normally hides behind flat vanilla textures — and advances cleanly through 8
 * metallic/gemstone tiers: Steel → Diamond → Gold → Emerald → Sapphire → Amethyst → Crimson →
 * Quantum Pearl (cycling Diamond..Pearl above 160 so Steel remains uniquely Row 1).
 */
public final class SynotaMultiTierArmorHelper {
    public static final String[] TIER_NAMES = {
            "steel",    // Row 1 (1-20 pts — native Reimagined metallic steel)
            "diamond",  // Row 2 (21-40 pts)
            "gold",     // Row 3 (41-60 pts)
            "emerald",  // Row 4 (61-80 pts)
            "sapphire", // Row 5 (81-100 pts)
            "amethyst", // Row 6 (101-120 pts)
            "crimson",  // Row 7 (121-140 pts)
            "pearl"     // Row 8 (141-160 pts)
    };

    private static final ResourceLocation ARMOR_EMPTY = spriteId("armor_empty");
    private static final ResourceLocation SHIELD_EMPTY = spriteId("shield_empty");
    private static final TierSprites[] ARMOR_SPRITES = buildSprites("armor");
    private static final TierSprites[] SHIELD_SPRITES = buildSprites("shield");

    // Optional cached reflection handles to read OverflowingBars' skipEmptyArmorPoints config
    private static volatile boolean configReflectionChecked = false;
    private static Object configHolder;
    private static Method configGetMethod;
    private static Class<?> clientConfigClass;
    private static Field armorConfigField;
    private static Field toughnessConfigField;
    private static Field skipEmptyField;

    private SynotaMultiTierArmorHelper() {}

    public record TierSprites(
            ResourceLocation full,
            ResourceLocation halfLeft,
            ResourceLocation halfRight
    ) {
        public ResourceLocation half(boolean leftSide) {
            return leftSide ? halfLeft : halfRight;
        }
    }

    /**
     * Pure deterministic render plan for one armor/toughness slot (0..9).
     *
     * @param underTier -2 = skip drawing completely, -1 = draw empty container, 0..7 = draw full tier underneath
     * @param topTier   -1 = none, 0..7 = draw tier on top
     * @param topHalf   true if {@code topTier} should draw as a half-split overlay
     */
    public record SlotRenderPlan(int underTier, int topTier, boolean topHalf) {}

    /**
     * Maps a 0-based row (0 = 1-20 pts, 1 = 21-40 pts, ..., 7 = 141-160 pts) to tier index 0..7.
     * Row 0 is exclusively Steel; rows >= 1 cycle 1..7 (Diamond..Pearl) so high rows never revert to Steel.
     */
    public static int tierForRow(int row) {
        if (row <= 0) {
            return 0;
        }
        return 1 + ((row - 1) % (TIER_NAMES.length - 1));
    }

    public static SlotRenderPlan planSlot(int slotIndex, int rawPoints, boolean allowLayers, boolean skipEmpty) {
        if (rawPoints <= 0 || slotIndex < 0 || slotIndex >= 10) {
            return new SlotRenderPlan(-2, -1, false);
        }
        int points = allowLayers ? rawPoints : Math.min(20, rawPoints);
        int topRow = (points - 1) / 20;
        int rem = ((points - 1) % 20) + 1; // 1..20
        int slotFull = slotIndex * 2 + 2;
        int slotHalf = slotIndex * 2 + 1;

        int topTier = tierForRow(topRow);
        if (slotFull <= rem) {
            return new SlotRenderPlan(-2, topTier, false);
        }
        if (slotHalf == rem) {
            int under = topRow > 0 ? tierForRow(topRow - 1) : -1;
            return new SlotRenderPlan(under, topTier, true);
        }
        if (topRow > 0) {
            return new SlotRenderPlan(-2, tierForRow(topRow - 1), false);
        }
        return skipEmpty ? new SlotRenderPlan(-2, -1, false) : new SlotRenderPlan(-1, -1, false);
    }

    public static TierSprites armorSpritesForTier(int tier) {
        return (tier >= 0 && tier < ARMOR_SPRITES.length) ? ARMOR_SPRITES[tier] : ARMOR_SPRITES[0];
    }

    public static TierSprites shieldSpritesForTier(int tier) {
        return (tier >= 0 && tier < SHIELD_SPRITES.length) ? SHIELD_SPRITES[tier] : SHIELD_SPRITES[0];
    }

    public static boolean renderArmorBar(
            GuiGraphics guiGraphics,
            int posX,
            int posY,
            Player player,
            ProfilerFiller profiler,
            boolean unfocused
    ) {
        if (guiGraphics == null || player == null) {
            return false;
        }
        if (profiler != null) {
            profiler.push("armor");
        }
        try {
            int armorValue = player.getArmorValue();
            boolean skipEmpty = !unfocused && readSkipEmptyConfig(false);
            renderBarInternal(guiGraphics, posX, posY, armorValue, false, true, !unfocused, skipEmpty);
            return true;
        } finally {
            if (profiler != null) {
                profiler.pop();
            }
        }
    }

    public static boolean renderToughnessBar(
            GuiGraphics guiGraphics,
            int posX,
            int posY,
            Player player,
            ProfilerFiller profiler,
            boolean leftSide,
            boolean unfocused
    ) {
        if (guiGraphics == null || player == null) {
            return false;
        }
        if (profiler != null) {
            profiler.push("toughness");
        }
        try {
            int toughness = Mth.floor(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
            boolean skipEmpty = !unfocused && readSkipEmptyConfig(true);
            renderBarInternal(guiGraphics, posX, posY, toughness, true, leftSide, !unfocused, skipEmpty);
            return true;
        } finally {
            if (profiler != null) {
                profiler.pop();
            }
        }
    }

    private static void renderBarInternal(
            GuiGraphics guiGraphics,
            int posX,
            int posY,
            int points,
            boolean isShield,
            boolean leftSide,
            boolean allowLayers,
            boolean skipEmpty
    ) {
        if (points <= 0) {
            return;
        }
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        ResourceLocation emptySprite = isShield ? SHIELD_EMPTY : ARMOR_EMPTY;
        TierSprites[] sprites = isShield ? SHIELD_SPRITES : ARMOR_SPRITES;

        for (int i = 0; i < 10; i++) {
            SlotRenderPlan plan = planSlot(i, points, allowLayers, skipEmpty);
            if (plan.underTier() == -2 && plan.topTier() < 0) {
                continue;
            }
            int x = posX + (leftSide ? (i * 8) : (-i * 8 - 9));

            guiGraphics.pose().pushPose();
            if (plan.underTier() == -1) {
                guiGraphics.pose().translate(0.0f, 0.0f, 0.03f);
                guiGraphics.blitSprite(emptySprite, x, posY, 9, 9);
            } else if (plan.underTier() >= 0) {
                guiGraphics.pose().translate(0.0f, 0.0f, 0.03f);
                guiGraphics.blitSprite(sprites[plan.underTier()].full(), x, posY, 9, 9);
            }

            if (plan.topTier() >= 0) {
                guiGraphics.pose().translate(0.0f, 0.0f, 0.03f);
                ResourceLocation spr = plan.topHalf()
                        ? sprites[plan.topTier()].half(leftSide)
                        : sprites[plan.topTier()].full();
                guiGraphics.blitSprite(spr, x, posY, 9, 9);
            }
            guiGraphics.pose().popPose();
        }
    }

    private static boolean readSkipEmptyConfig(boolean toughness) {
        initConfigReflectionOnce();
        if (configHolder == null || configGetMethod == null || clientConfigClass == null || skipEmptyField == null) {
            return true;
        }
        try {
            Object cfg = configGetMethod.invoke(configHolder, clientConfigClass);
            if (cfg == null) {
                return true;
            }
            Object rowCfg = (toughness ? toughnessConfigField : armorConfigField).get(cfg);
            if (rowCfg == null) {
                return true;
            }
            return skipEmptyField.getBoolean(rowCfg);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static void initConfigReflectionOnce() {
        if (configReflectionChecked) {
            return;
        }
        configReflectionChecked = true;
        try {
            Class<?> obCls = Class.forName("fuzs.overflowingbars.OverflowingBars");
            Field cfgField = obCls.getField("CONFIG");
            Object holder = cfgField.get(null);
            Class<?> clientCls = Class.forName("fuzs.overflowingbars.config.ClientConfig");
            Method getM = holder.getClass().getMethod("get", Class.class);
            Field armF = clientCls.getField("armor");
            Field tghF = clientCls.getField("toughness");
            Class<?> absCls = Class.forName("fuzs.overflowingbars.config.ClientConfig$AbstractArmorRowConfig");
            Field skipF = absCls.getField("skipEmptyArmorPoints");

            configHolder = holder;
            configGetMethod = getM;
            clientConfigClass = clientCls;
            armorConfigField = armF;
            toughnessConfigField = tghF;
            skipEmptyField = skipF;
        } catch (Throwable ignored) {
            // Safe default: skipEmptyArmorPoints = true (OverflowingBars default)
        }
    }

    private static TierSprites[] buildSprites(String kind) {
        TierSprites[] arr = new TierSprites[TIER_NAMES.length];
        for (int i = 0; i < TIER_NAMES.length; i++) {
            String t = TIER_NAMES[i];
            arr[i] = new TierSprites(
                    spriteId(kind + "_" + t + "_full"),
                    spriteId(kind + "_" + t + "_half_left"),
                    spriteId(kind + "_" + t + "_half_right")
            );
        }
        return arr;
    }

    private static ResourceLocation spriteId(String suffix) {
        return ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "hud/armor/" + suffix);
    }
}
