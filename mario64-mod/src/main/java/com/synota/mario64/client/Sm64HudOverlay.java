package com.synota.mario64.client;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.config.Mario64Config;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.network.Sm64TransitionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Minimal N64 HUD rendered cleanly in the TOP-RIGHT (zero overlap with synota_core's top-left Tier Crest!),
 * ONLY while inside mario64_dimension:mushroom_kingdom, plus the "COURSE CLEAR! YOU GOT A STAR!" banner
 * and SM64 Liquid Painting / Pipe Screen-Wipe transition overlay.
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class Sm64HudOverlay {
    private Sm64HudOverlay() {}

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "sm64_hud", Sm64HudOverlay::renderHud);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "sm64_course_clear", Sm64HudOverlay::renderCourseClearBanner);
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "sm64_transition", Sm64HudOverlay::renderTransition);
    }

    private static void renderHud(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.level == null) {
            return;
        }
        if (!Sm64Dimension.isMushroomKingdom(mc.level) || !Mario64Config.COMMON.showN64HudInDimension.get()) {
            return;
        }

        Font font = mc.font;
        long now = System.currentTimeMillis();

        // Compact N64 top-right counter pill (never overlaps synota_core's top-left HUD!)
        String starsText = "★ " + ClientSm64State.getStarCount() + "/" + Sm64Stars.TOTAL_STARS;
        String coinsText = "● " + ClientSm64State.getCourseCoins();
        String redText = ClientSm64State.isInCourseOne() ? ("♦ " + ClientSm64State.getRedCoins() + "/8") : "";
        String zoneText = ClientSm64State.getZoneName();

        int rowW = font.width(starsText) + 12 + font.width(coinsText) + (redText.isEmpty() ? 0 : 12 + font.width(redText));
        int panelW = Math.max(rowW + 18, font.width(zoneText) + 18);
        int panelH = 34;
        int x = screenW - panelW - 10;
        int y = 10;

        // Crisp N64 retro dark royal-navy translucent card with gold border
        gg.fill(x, y, x + panelW, y + panelH, 0xB810182E);
        gg.fill(x, y, x + panelW, y + 1, 0xFFF2C94C);
        gg.fill(x, y + panelH - 1, x + panelW, y + panelH, 0xFF9C721A);
        gg.fill(x, y, x + 1, y + panelH, 0xFFD4A024);
        gg.fill(x + panelW - 1, y, x + panelW, y + panelH, 0xFFD4A024);

        // Top row: Stars, Coins, (Red Coins in Course 1)
        int tx = x + 9;
        int ty = y + 6;
        gg.drawString(font, starsText, tx, ty, 0xFFFFD84D, true);
        tx += font.width(starsText) + 12;
        gg.drawString(font, coinsText, tx, ty, 0xFFFFE066, true);
        if (!redText.isEmpty()) {
            tx += font.width(coinsText) + 12;
            gg.drawString(font, redText, tx, ty, 0xFFFF5A5F, true);
        }

        // Bottom subtle zone label
        gg.drawString(font, zoneText, x + 9, y + 20, 0xFFBDD4F5, true);

        // Active SM64 Move Combo indicator pill directly below the top-right card!
        String moveLabel = ClientSm64State.getActiveMoveLabel(now);
        if (!moveLabel.isEmpty()) {
            float prog = ClientSm64State.getActiveMoveProgress(now);
            float alpha = prog < 0.72f ? 1.0f : Mth.clamp(1.0f - (prog - 0.72f) / 0.28f, 0.0f, 1.0f);
            int a = (int) (alpha * 255.0f) << 24;
            int bgA = (int) (alpha * 195.0f) << 24;

            int mw = font.width(moveLabel) + 16;
            int mx = screenW - mw - 10;
            int my = y + panelH + 6 - Math.round((1.0f - Math.min(1.0f, prog * 6.0f)) * 4.0f);
            int accent = ClientSm64State.getActiveMoveColor() & 0x00FFFFFF;

            gg.fill(mx, my, mx + mw, my + 16, bgA | 0x00131C32);
            gg.fill(mx, my, mx + 3, my + 16, a | accent);
            gg.drawString(font, moveLabel, mx + 9, my + 4, a | accent, true);
        }
    }

    private static void renderCourseClearBanner(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!ClientSm64State.isStarBannerActive(now)) {
            return;
        }

        float p = ClientSm64State.getStarBannerProgress(now);
        float fadeIn = Mth.clamp(p / 0.12f, 0.0f, 1.0f);
        float fadeOut = Mth.clamp((1.0f - p) / 0.18f, 0.0f, 1.0f);
        float alpha = Math.min(fadeIn, fadeOut);
        if (alpha <= 0.02f) {
            return;
        }

        Font font = mc.font;
        String header = ClientSm64State.isStarBannerNew()
                ? "★ COURSE CLEAR! YOU GOT A STAR! ★"
                : "★ POWER STAR REVISITED! (+5 COINS) ★";
        String sub = ClientSm64State.getStarBannerTitle();

        int bw = Math.max(font.width(header), font.width(sub)) + 36;
        int bh = 42;
        int cx = screenW / 2;
        int bx = cx - bw / 2;
        int by = 48 - Math.round((1.0f - fadeIn) * 14.0f);

        int bgAlpha = (int) (alpha * 215.0f) << 24;
        int fgAlpha = (int) (alpha * 255.0f) << 24;

        gg.fill(bx, by, bx + bw, by + bh, bgAlpha | 0x00121933);
        gg.fill(bx, by, bx + bw, by + 2, fgAlpha | 0x00FFD93D);
        gg.fill(bx, by + bh - 2, bx + bw, by + bh, fgAlpha | 0x00F2A900);
        gg.fill(bx, by, bx + 2, by + bh, fgAlpha | 0x00FFD93D);
        gg.fill(bx + bw - 2, by, bx + bw, by + bh, fgAlpha | 0x00FFD93D);

        gg.drawCenteredString(font, header, cx, by + 9, fgAlpha | 0x00FFE14D);
        gg.drawCenteredString(font, sub, cx, by + 24, fgAlpha | 0x00FFFFFF);
    }

    private static void renderTransition(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        long now = System.currentTimeMillis();
        if (!ClientSm64State.isTransitionActive(now)) {
            return;
        }

        float p = ClientSm64State.getTransitionProgress(now);
        // Quick bright peak in the first 35%, then crisp open reveal!
        float intensity = p < 0.32f
                ? Mth.sin((p / 0.32f) * (Mth.PI * 0.5f))
                : Mth.clamp(1.0f - ((p - 0.32f) / 0.68f), 0.0f, 1.0f);

        byte type = ClientSm64State.getTransitionType();
        if (type == Sm64TransitionPacket.PAINTING_SPLASH) {
            // Iconic aquatic blue-white rippling SM64 Painting Splash screen wipe!
            int veilAlpha = (int) (intensity * 225.0f) << 24;
            gg.fill(0, 0, screenW, screenH, veilAlpha | 0x004DA6FF);

            // Animated horizontal liquid shimmer bands
            int waveAlpha = (int) (intensity * 130.0f) << 24;
            for (int row = 0; row < screenH; row += 10) {
                int shift = (int) (Math.sin(row * 0.08 + p * 18.0) * 18.0);
                int y2 = Math.min(screenH, row + 4);
                gg.fill(Math.max(0, shift), row, Math.min(screenW, screenW + shift), y2, waveAlpha | 0x00D8F3FF);
            }
        } else if (type == Sm64TransitionPacket.PIPE_CIRCLE) {
            // Classic N64 circular iris wipe (4 crisp closing shutters around center!)
            float radiusFrac = 1.0f - intensity * 0.96f;
            int holeW = Math.round(screenW * radiusFrac * 0.5f);
            int holeH = Math.round(screenH * radiusFrac * 0.5f);
            int cx = screenW / 2;
            int cy = screenH / 2;
            int black = 0xF2050812;
            gg.fill(0, 0, screenW, Math.max(0, cy - holeH), black);
            gg.fill(0, Math.min(screenH, cy + holeH), screenW, screenH, black);
            gg.fill(0, Math.max(0, cy - holeH), Math.max(0, cx - holeW), Math.min(screenH, cy + holeH), black);
            gg.fill(Math.min(screenW, cx + holeW), Math.max(0, cy - holeH), screenW, Math.min(screenH, cy + holeH), black);
        } else {
            // Warm golden-black castle door transition
            int fadeAlpha = (int) (intensity * 235.0f) << 24;
            gg.fill(0, 0, screenW, screenH, fadeAlpha | 0x000A0D18);
        }

        String sub = ClientSm64State.getTransitionSubtitle();
        if (!sub.isEmpty() && intensity > 0.2f) {
            Minecraft mc = Minecraft.getInstance();
            int textAlpha = (int) (Math.min(1.0f, intensity * 1.4f) * 255.0f) << 24;
            gg.drawCenteredString(mc.font, "★ " + sub + " ★", screenW / 2, screenH / 2 - 4, textAlpha | 0x00FFE14D);
        }
    }
}
