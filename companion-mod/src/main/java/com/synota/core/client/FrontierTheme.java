package com.synota.core.client;

import net.minecraft.client.gui.GuiGraphics;

/**
 * Shared Frontier Guild visual identity, animation easing math, and procedural HUD rendering helpers.
 * Renders crisp metallic brass/slate vector accents at any GUI scale without blurry texture stretching.
 */
public final class FrontierTheme {
    public static final int OBSIDIAN_TOP = 0x10131B;
    public static final int OBSIDIAN_BOTTOM = 0x191E2A;
    public static final int BRASS_DARK = 0x5E431A;
    public static final int BRASS_MID = 0xC9963B;
    public static final int BRASS_BRIGHT = 0xF7D77E;
    public static final int DANGER_RED = 0xE24848;
    public static final int DANGER_AMBER = 0xFF9F43;
    public static final int TECH_AMBER = 0xF0A442;
    public static final int MAGIC_VIOLET = 0xC27DFF;
    public static final int TEXT_MUTED = 0xB8C0D0;
    public static final int TEXT_LIGHT = 0xF4F6FA;

    private FrontierTheme() {}

    public static float clamp01(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    public static float easeOutCubic(float t) {
        float u = 1.0f - clamp01(t);
        return 1.0f - u * u * u;
    }

    public static float easeInCubic(float t) {
        float x = clamp01(t);
        return x * x * x;
    }

    public static float easeOutBack(float t) {
        float x = clamp01(t);
        float c1 = 1.55f;
        float c3 = c1 + 1.0f;
        float u = x - 1.0f;
        return 1.0f + c3 * u * u * u + c1 * u * u;
    }

    public static int withAlpha(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(clamp01(alpha) * 255.0f)));
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    public static int lerpRgb(int rgbA, int rgbB, float t) {
        float f = clamp01(t);
        int rA = (rgbA >> 16) & 0xFF, gA = (rgbA >> 8) & 0xFF, bA = rgbA & 0xFF;
        int rB = (rgbB >> 16) & 0xFF, gB = (rgbB >> 8) & 0xFF, bB = rgbB & 0xFF;
        int r = Math.round(rA + (rB - rA) * f);
        int g = Math.round(gA + (gB - gA) * f);
        int b = Math.round(bA + (bB - bA) * f);
        return (r << 16) | (g << 8) | b;
    }

    /**
     * Draws a Valheim / Elden Ring style horizontally expanding ornate gilded divider with
     * tapered ends, a glowing central diamond emblem, and an animated metallic shimmer sweep.
     */
    public static void drawOrnateRule(
            GuiGraphics gg,
            int centerX,
            int y,
            int halfWidth,
            float alpha,
            int primaryRgb,
            int accentRgb,
            float shimmerPhase
    ) {
        if (halfWidth <= 4 || alpha <= 0.01f) return;

        // Soft outer tapered wings
        int outerHalf = halfWidth;
        int innerHalf = Math.max(4, (int) (halfWidth * 0.68f));

        // Shadow line underneath
        gg.fill(centerX - outerHalf, y + 1, centerX + outerHalf, y + 2, withAlpha(0x05060A, alpha * 0.55f));

        // Tapered outer line
        gg.fill(centerX - outerHalf, y, centerX - innerHalf, y + 1, withAlpha(primaryRgb, alpha * 0.40f));
        gg.fill(centerX + innerHalf, y, centerX + outerHalf, y + 1, withAlpha(primaryRgb, alpha * 0.40f));

        // Bright core rule
        gg.fill(centerX - innerHalf, y, centerX + innerHalf, y + 1, withAlpha(primaryRgb, alpha * 0.92f));

        // Animated metallic shimmer glint sweeping from left to right
        float sweepPos = (shimmerPhase % 1.0f) * 2.4f - 1.2f; // -1.2 to +1.2
        int glintX = centerX + Math.round(sweepPos * innerHalf);
        int glintHalf = Math.max(6, innerHalf / 5);
        int gx1 = Math.max(centerX - innerHalf, glintX - glintHalf);
        int gx2 = Math.min(centerX + innerHalf, glintX + glintHalf);
        if (gx2 > gx1) {
            gg.fill(gx1, y, gx2, y + 1, withAlpha(accentRgb, alpha * 0.85f));
        }

        // Flanking diamond pips
        if (innerHalf >= 26) {
            int pipOffset = innerHalf / 2;
            gg.fill(centerX - pipOffset - 1, y - 1, centerX - pipOffset + 1, y + 2, withAlpha(accentRgb, alpha * 0.70f));
            gg.fill(centerX + pipOffset - 1, y - 1, centerX + pipOffset + 1, y + 2, withAlpha(accentRgb, alpha * 0.70f));
        }

        // Central glowing Frontier diamond emblem
        gg.fill(centerX - 3, y, centerX + 4, y + 1, withAlpha(accentRgb, alpha));
        gg.fill(centerX - 2, y - 1, centerX + 3, y + 2, withAlpha(primaryRgb, alpha));
        gg.fill(centerX - 1, y - 2, centerX + 2, y + 3, withAlpha(accentRgb, alpha * 0.95f));
        gg.fill(centerX, y - 1, centerX + 1, y + 2, withAlpha(0xFFFFFF, alpha * 0.95f));
    }

    /**
     * Draws a dark obsidian glass panel framed with Frontier brass/tier double hairlines,
     * corner rivets, and a glowing left accent bar.
     */
    public static void drawFrontierPanel(
            GuiGraphics gg,
            int x,
            int y,
            int w,
            int h,
            float alpha,
            int primaryRgb,
            int accentRgb,
            float shimmerPhase
    ) {
        if (alpha <= 0.01f) return;

        // Soft drop shadow
        gg.fill(x + 2, y + 2, x + w + 2, y + h + 2, withAlpha(0x000000, alpha * 0.42f));

        // Obsidian gradient body
        gg.fillGradient(
                x, y, x + w, y + h,
                withAlpha(OBSIDIAN_TOP, alpha * 0.88f),
                withAlpha(OBSIDIAN_BOTTOM, alpha * 0.92f)
        );

        // Subtle colored atmospheric wash from left
        gg.fill(x, y, x + Math.min(w, 28), y + h, withAlpha(primaryRgb, alpha * 0.09f));

        // Outer hairline border
        int borderCol = withAlpha(primaryRgb, alpha * 0.75f);
        gg.fill(x, y, x + w, y + 1, borderCol);
        gg.fill(x, y + h - 1, x + w, y + h, borderCol);
        gg.fill(x, y, x + 1, y + h, borderCol);
        gg.fill(x + w - 1, y, x + w, y + h, borderCol);

        // Animated top highlight sweep
        int shimmerX = x + Math.round((shimmerPhase % 1.0f) * w);
        int sx1 = Math.max(x + 1, shimmerX - 18);
        int sx2 = Math.min(x + w - 1, shimmerX + 18);
        if (sx2 > sx1) {
            gg.fill(sx1, y, sx2, y + 1, withAlpha(accentRgb, alpha * 0.90f));
        }

        // Left glowing accent pillar
        gg.fill(x + 1, y + 1, x + 3, y + h - 1, withAlpha(accentRgb, alpha * 0.95f));

        // Corner brass rivets
        int rivet = withAlpha(accentRgb, alpha * 0.90f);
        gg.fill(x, y, x + 2, y + 2, rivet);
        gg.fill(x + w - 2, y, x + w, y + 2, rivet);
        gg.fill(x, y + h - 2, x + 2, y + h, rivet);
        gg.fill(x + w - 2, y + h - 2, x + w, y + h, rivet);
    }

    /**
     * Renders gentle upward-drifting glowing motes in HUD space during Milestone & Boss fanfares.
     */
    public static void drawFloatingMotes(
            GuiGraphics gg,
            int centerX,
            int centerY,
            int spreadX,
            int spreadY,
            float elapsedSec,
            float alpha,
            int primaryRgb,
            int accentRgb,
            int count
    ) {
        if (alpha <= 0.02f) return;
        for (int i = 0; i < count; i++) {
            // Deterministic pseudo-random seed per mote
            float seed = i * 1.6180339f;
            float phase = (elapsedSec * (0.35f + (i % 4) * 0.09f) + seed) % 1.0f;
            float xNorm = (float) Math.sin(seed * 7.3f + elapsedSec * 0.6f);
            int mx = centerX + Math.round(xNorm * spreadX);
            int my = centerY + Math.round((0.5f - phase) * spreadY * 2.0f);
            float moteAlpha = alpha * (float) Math.sin(phase * Math.PI) * 0.78f;
            int col = (i % 2 == 0) ? accentRgb : primaryRgb;
            int size = (i % 3 == 0) ? 2 : 1;
            gg.fill(mx, my, mx + size, my + size, withAlpha(col, moteAlpha));
        }
    }

    /**
     * Subtle crimson atmospheric top/side danger vignette when stepping into an under-tiered biome.
     */
    public static void drawDangerEdgePulse(GuiGraphics gg, int screenW, int screenH, float intensity) {
        if (intensity <= 0.01f) return;
        int topH = Math.max(18, screenH / 12);
        gg.fillGradient(
                0, 0, screenW, topH,
                withAlpha(DANGER_RED, intensity * 0.24f),
                withAlpha(DANGER_RED, 0.0f)
        );
    }
}
