package com.synota.core.client;

import net.minecraft.client.gui.Font;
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
    public static final int SYNERGY_CYAN = 0x5CEBFF;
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
     * Draws a smooth horizontally AND vertically feathered dark atmospheric veil (zero hard box edges!).
     */
    public static void drawFeatheredVeil(
            GuiGraphics gg,
            int centerX,
            int yTop,
            int yBottom,
            int halfWidth,
            float alpha,
            int rgb,
            float peakOpacity
    ) {
        if (alpha <= 0.01f || halfWidth <= 4 || yBottom <= yTop) return;
        int midY = (yTop + yBottom) / 2;
        int layers = 6;
        for (int i = 0; i < layers; i++) {
            float frac = (i + 1) / (float) layers;
            int w = Math.max(4, Math.round(halfWidth * frac));
            float sliceAlpha = alpha * (peakOpacity / layers) * (1.25f - 0.35f * frac);
            gg.fillGradient(
                    centerX - w, yTop,
                    centerX + w, midY,
                    withAlpha(rgb, 0.0f),
                    withAlpha(rgb, sliceAlpha)
            );
            gg.fillGradient(
                    centerX - w, midY,
                    centerX + w, yBottom,
                    withAlpha(rgb, sliceAlpha),
                    withAlpha(rgb, 0.0f)
            );
        }
    }

    /**
     * Draws a centered title with a subtle multi-offset metallic glow halo for cinematic readability.
     */
    public static void drawBloomCenteredString(
            GuiGraphics gg,
            Font font,
            String text,
            int cx,
            int y,
            float scale,
            int titleRgb,
            int glowRgb,
            float alpha
    ) {
        if (alpha <= 0.01f || text.isEmpty()) return;
        gg.pose().pushPose();
        gg.pose().translate(cx, y, 0.0f);
        gg.pose().scale(scale, scale, 1.0f);
        if (alpha > 0.12f) {
            int bloomCol = withAlpha(glowRgb, alpha * 0.24f);
            gg.drawCenteredString(font, text, -1, 0, bloomCol);
            gg.drawCenteredString(font, text, 1, 0, bloomCol);
            gg.drawCenteredString(font, text, 0, 1, bloomCol);
        }
        gg.drawCenteredString(font, text, 0, 0, withAlpha(titleRgb, alpha));
        gg.pose().popPose();
    }

    /**
     * Draws a crisp 15x15 chamfered Frontier Guild medallion with an 11x11 recessed inner well
     * and auto-scaled centered numeral/glyph so "0", "I".."V", and "✦" always have generous breathing room.
     */
    public static void drawDiamondEmblem(
            GuiGraphics gg,
            Font font,
            int cx,
            int cy,
            String glyph,
            float alpha,
            int primaryRgb,
            int accentRgb,
            float flareIntensity
    ) {
        if (alpha <= 0.01f) return;
        if (flareIntensity > 0.02f) {
            int r = 8 + Math.round(flareIntensity * 4.0f);
            gg.fill(cx - r, cy - r, cx + r + 1, cy + r + 1, withAlpha(accentRgb, alpha * flareIntensity * 0.24f));
        }

        // Chamfered outer metallic bezel (15x15 minus the 4 extreme 1px corner pixels)
        int bezelCol = withAlpha(primaryRgb, alpha * 0.90f);
        gg.fill(cx - 6, cy - 7, cx + 7, cy + 8, bezelCol);
        gg.fill(cx - 7, cy - 6, cx + 8, cy + 7, bezelCol);

        // Dark recessed inner bevel (13x13)
        gg.fill(cx - 6, cy - 6, cx + 7, cy + 7, withAlpha(0x090C12, alpha * 0.96f));

        // Subtle inner obsidian well (11x11)
        gg.fillGradient(
                cx - 5, cy - 5, cx + 6, cy + 6,
                withAlpha(0x131824, alpha * 0.98f),
                withAlpha(0x0D1119, alpha * 0.98f)
        );

        // Top-left subtle metallic sheen on inner bezel edge
        int sheen = withAlpha(lerpRgb(primaryRgb, 0xFFFFFF, 0.45f), alpha * 0.72f);
        gg.fill(cx - 5, cy - 7, cx + 6, cy - 6, sheen);
        gg.fill(cx - 7, cy - 5, cx - 6, cy + 2, sheen);

        // Auto-scaled centered glyph with crisp padding on all sides (no border clipping!)
        float scale = glyph.length() >= 3 ? 0.62f : (glyph.length() == 2 ? 0.78f : 0.88f);
        int textW = font.width(glyph);
        gg.pose().pushPose();
        gg.pose().translate(cx + 0.5f, cy + 0.5f, 0.0f);
        gg.pose().scale(scale, scale, 1.0f);
        gg.drawString(font, glyph, Math.round(-textW / 2.0f), -4, withAlpha(accentRgb, alpha), false);
        gg.pose().popPose();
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
        float sweepPos = (shimmerPhase % 1.0f) * 2.4f - 1.2f;
        int glintX = centerX + Math.round(sweepPos * innerHalf);
        int glintHalf = Math.max(6, innerHalf / 5);
        int gx1 = Math.max(centerX - innerHalf, glintX - glintHalf);
        int gx2 = Math.min(centerX + innerHalf, glintX + glintHalf);
        if (gx2 > gx1) {
            gg.fill(gx1, y, gx2, y + 1, withAlpha(accentRgb, alpha * 0.88f));
        }

        // Flanking diamond pips
        if (innerHalf >= 26) {
            int pipOffset = innerHalf / 2;
            gg.fill(centerX - pipOffset - 1, y - 1, centerX - pipOffset + 1, y + 2, withAlpha(accentRgb, alpha * 0.72f));
            gg.fill(centerX + pipOffset - 1, y - 1, centerX + pipOffset + 1, y + 2, withAlpha(accentRgb, alpha * 0.72f));
        }

        // Central glowing Frontier diamond emblem
        gg.fill(centerX - 3, y, centerX + 4, y + 1, withAlpha(accentRgb, alpha));
        gg.fill(centerX - 2, y - 1, centerX + 3, y + 2, withAlpha(primaryRgb, alpha));
        gg.fill(centerX - 1, y - 2, centerX + 2, y + 3, withAlpha(accentRgb, alpha * 0.95f));
        gg.fill(centerX, y - 1, centerX + 1, y + 2, withAlpha(0xFFFFFF, alpha * 0.95f));
    }

    /**
     * Draws a dark obsidian glass panel framed with a cohesive metallic bezel, subtle inner recess,
     * matching corner studs, and a continuous closed-perimeter metallic glint loop.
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
        drawFrontierPanel(gg, x, y, w, h, alpha, primaryRgb, accentRgb, shimmerPhase, false);
    }

    public static void drawFrontierPanel(
            GuiGraphics gg,
            int x,
            int y,
            int w,
            int h,
            float alpha,
            int primaryRgb,
            int accentRgb,
            float shimmerPhase,
            boolean showLeftAccentStripe
    ) {
        if (alpha <= 0.01f) return;

        // Soft drop shadow
        gg.fill(x + 2, y + 2, x + w + 2, y + h + 2, withAlpha(0x000000, alpha * 0.40f));

        // Clean uniform obsidian glass vertical gradient (no hard vertical wash seam)
        gg.fillGradient(
                x, y, x + w, y + h,
                withAlpha(OBSIDIAN_TOP, alpha * 0.90f),
                withAlpha(OBSIDIAN_BOTTOM, alpha * 0.94f)
        );

        // Subtle inner dark groove just inside the metallic rim for crisp beveled depth
        int innerDark = withAlpha(0x080B11, alpha * 0.72f);
        gg.fill(x + 1, y + 1, x + w - 1, y + 2, innerDark);
        gg.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, innerDark);
        gg.fill(x + 1, y + 1, x + 2, y + h - 1, innerDark);
        gg.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, innerDark);

        // Outer metallic hairline border
        int borderCol = withAlpha(primaryRgb, alpha * 0.82f);
        gg.fill(x, y, x + w, y + 1, borderCol);
        gg.fill(x, y + h - 1, x + w, y + h, borderCol);
        gg.fill(x, y, x + 1, y + h, borderCol);
        gg.fill(x + w - 1, y, x + w, y + h, borderCol);

        // Optional sleek 1px inner accent strip (used on Toasts & Locked Pill, omitted on Tier Crest)
        if (showLeftAccentStripe) {
            gg.fill(x + 2, y + 2, x + 3, y + h - 2, withAlpha(accentRgb, alpha * 0.92f));
        }

        // Cohesive subtle metallic corner studs matching the bezel
        int rivet = withAlpha(lerpRgb(primaryRgb, 0xFFFFFF, 0.32f), alpha * 0.90f);
        gg.fill(x, y, x + 2, y + 2, rivet);
        gg.fill(x + w - 2, y, x + w, y + 2, rivet);
        gg.fill(x, y + h - 2, x + 2, y + h, rivet);
        gg.fill(x + w - 2, y + h - 2, x + w, y + h, rivet);

        // Continuous closed-perimeter metallic shimmer glint (top -> right -> bottom -> left -> top)
        int metallicHighlight = lerpRgb(primaryRgb, 0xFFF8E1, 0.72f);
        drawPerimeterShimmer(gg, x, y, w, h, shimmerPhase, metallicHighlight, alpha);
    }

    /**
     * Smoothly loops a tapered metallic highlight glint around the entire closed 1px perimeter
     * of a panel (top-left -> top-right -> bottom-right -> bottom-left -> top-left) with zero cutoff or snap.
     */
    public static void drawPerimeterShimmer(
            GuiGraphics gg,
            int x,
            int y,
            int w,
            int h,
            float shimmerPhase,
            int highlightRgb,
            float alpha
    ) {
        if (w < 4 || h < 4 || alpha <= 0.01f) return;

        int topLen = w - 1;
        int rightLen = h - 1;
        int bottomLen = w - 1;
        int leftLen = h - 1;
        int perimeter = topLen + rightLen + bottomLen + leftLen;
        if (perimeter <= 0) return;

        float wrappedPhase = shimmerPhase - (float) Math.floor(shimmerPhase);
        int headPos = Math.floorMod(Math.round(wrappedPhase * perimeter), perimeter);
        int halfArc = Math.max(10, Math.min(26, perimeter / 10));

        for (int offset = -halfArc; offset <= halfArc; offset++) {
            float t = 1.0f - Math.abs(offset) / (float) (halfArc + 1);
            float intensity = t * t;
            if (intensity <= 0.02f) continue;

            int p = Math.floorMod(headPos + offset, perimeter);
            int px;
            int py;
            if (p < topLen) {
                px = x + p;
                py = y;
            } else if (p < topLen + rightLen) {
                px = x + w - 1;
                py = y + (p - topLen);
            } else if (p < topLen + rightLen + bottomLen) {
                px = x + w - 1 - (p - topLen - rightLen);
                py = y + h - 1;
            } else {
                px = x;
                py = y + h - 1 - (p - topLen - rightLen - bottomLen);
            }
            gg.fill(px, py, px + 1, py + 1, withAlpha(highlightRgb, alpha * 0.94f * intensity));
        }
    }

    /**
     * Renders gentle upward-drifting glowing motes in HUD space during Milestone, Boss, and Title visuals.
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
            float seed = i * 1.6180339f;
            float phase = (elapsedSec * (0.34f + (i % 4) * 0.09f) + seed) % 1.0f;
            float xNorm = (float) Math.sin(seed * 7.3f + elapsedSec * 0.65f);
            int mx = centerX + Math.round(xNorm * spreadX);
            int my = centerY + Math.round((0.5f - phase) * spreadY * 2.0f);
            float moteAlpha = alpha * (float) Math.sin(phase * Math.PI) * 0.80f;
            int col = (i % 3 == 0) ? 0xFFFFFF : ((i % 2 == 0) ? accentRgb : primaryRgb);
            int size = (i % 3 == 0) ? 2 : 1;
            gg.fill(mx, my, mx + size, my + size, withAlpha(col, moteAlpha));
        }
    }

    /**
     * Subtle crimson atmospheric top/side danger vignette when stepping into an under-tiered biome or sealed portal.
     */
    public static void drawDangerEdgePulse(GuiGraphics gg, int screenW, int screenH, float intensity) {
        if (intensity <= 0.01f) return;
        int topH = Math.max(20, screenH / 11);
        gg.fillGradient(
                0, 0, screenW, topH,
                withAlpha(DANGER_RED, intensity * 0.25f),
                withAlpha(DANGER_RED, 0.0f)
        );
        // Soft bottom corner warning glow
        int botH = Math.max(12, screenH / 18);
        gg.fillGradient(
                0, screenH - botH, screenW, screenH,
                withAlpha(DANGER_RED, 0.0f),
                withAlpha(DANGER_RED, intensity * 0.14f)
        );
    }
}
