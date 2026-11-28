package com.synota.mario64.client.sm64;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Authentic 1996 Super Mario 64 ROM Bitmap Font Renderer!
 * Renders directly using the real textures extracted at runtime from local baserom.us.z64:
 *  1. drawHudString: Colorful 16x16 RGBA16 chunky HUD letters & digits (used for "COURSE 1", scores, counters)
 *  2. drawMenuString: Crisp 8x16 IA4 US dialog/menu font (used for Peach's Letter, Star Select Act names & numbers)
 * Gracefully falls back to Minecraft Font if no local baserom.us.z64 is present.
 */
public final class Sm64FontRenderer {
    private Sm64FontRenderer() {}

    /** Renders a string centered at (cx, y) using the iconic 1996 SM64 colorful chunky 16x16 HUD font! */
    public static void drawHudStringCentered(GuiGraphics gg, Font fallback, String text, int cx, int y, float scale) {
        if (!Sm64RomTextureLoader.isRomLoaded()) {
            gg.drawCenteredString(fallback, text, cx, y + 3, 0xFF1E3A8A);
            return;
        }
        int step = Math.round(13.0f * scale);
        int glyphSize = Math.round(16.0f * scale);
        int totalW = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            totalW += (c == ' ') ? Math.round(9.0f * scale) : step;
        }
        int x = cx - totalW / 2;
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                x += Math.round(9.0f * scale);
                continue;
            }
            ResourceLocation tex = Sm64RomTextureLoader.getHudSprite(String.valueOf(c));
            if (tex != null) {
                gg.blit(tex, x, y, 0, 0, glyphSize, glyphSize, glyphSize, glyphSize);
            } else {
                // Letters absent from US HUD LUT (J, Q, V, X, Z) cleanly draw via menu_font in gold/orange!
                ResourceLocation mf = Sm64RomTextureLoader.getMenuFontGlyph(String.valueOf(Character.toUpperCase(c)));
                if (mf != null) {
                    RenderSystem.setShaderColor(1.0f, 0.78f, 0.18f, 1.0f);
                    gg.blit(mf, x + 2, y, 0, 0, Math.round(10 * scale), glyphSize, Math.round(10 * scale), glyphSize);
                    RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                } else {
                    gg.drawString(fallback, String.valueOf(c), x + 2, y + 3, 0xFFFFB703, true);
                }
            }
            x += step;
        }
    }

    /** Measures pixel width of a string rendered in the 1996 8x16 IA4 US menu/dialog font. */
    public static int measureMenuString(String text, float scale) {
        int w = 0;
        for (int i = 0; i < text.length(); i++) {
            w += charAdvance(text.charAt(i), scale);
        }
        return w;
    }

    /** Renders a string left-aligned at (x, y) in the authentic 1996 SM64 8x16 IA4 US menu/dialog font! */
    public static void drawMenuString(
            GuiGraphics gg, Font fallback, String text,
            int x, int y, float scale,
            float r, float g, float b, float alpha
    ) {
        if (alpha <= 0.01f) {
            return;
        }
        if (!Sm64RomTextureLoader.isRomLoaded()) {
            int argb = ((int) (alpha * 255) << 24)
                    | ((int) (r * 255) << 16)
                    | ((int) (g * 255) << 8)
                    | ((int) (b * 255));
            gg.drawString(fallback, text, x, y + 2, argb, false);
            return;
        }
        int gw = Math.max(1, Math.round(8.0f * scale));
        int gh = Math.max(1, Math.round(16.0f * scale));
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(r, g, b, alpha);
        int curX = x;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                curX += charAdvance(' ', scale);
                continue;
            }
            String key = switch (c) {
                case '★' -> "star_filled";
                case '☆' -> "star_hollow";
                case '×' -> "multiply";
                default -> String.valueOf(c);
            };
            ResourceLocation tex = Sm64RomTextureLoader.getMenuFontGlyph(key);
            if (tex != null) {
                gg.blit(tex, curX, y, 0, 0, gw, gh, gw, gh);
            } else {
                RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
                int argb = ((int) (alpha * 255) << 24) | ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | ((int) (b * 255));
                gg.drawString(fallback, String.valueOf(c), curX, y + 3, argb, false);
                RenderSystem.setShaderColor(r, g, b, alpha);
            }
            curX += charAdvance(c, scale);
        }
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    /** Renders a string centered at (cx, y) in the authentic 1996 SM64 8x16 IA4 US menu/dialog font! */
    public static void drawMenuStringCentered(
            GuiGraphics gg, Font fallback, String text,
            int cx, int y, float scale,
            float r, float g, float b, float alpha
    ) {
        int w = measureMenuString(text, scale);
        drawMenuString(gg, fallback, text, cx - w / 2, y, scale, r, g, b, alpha);
    }

    private static int charAdvance(char c, float scale) {
        float px = switch (c) {
            case ' ' -> 5.0f;
            case 'i', 'l', '!', '.', ',', ':', '\'' -> 5.0f;
            case 'I', '1', 'f', 't', 'r', '(', ')' -> 6.0f;
            case 'M', 'W', 'm', 'w', '★', '☆' -> 8.5f;
            default -> 7.2f;
        };
        return Math.max(1, Math.round(px * scale));
    }
}
