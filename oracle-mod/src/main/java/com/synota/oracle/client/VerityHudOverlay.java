package com.synota.oracle.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.synota.oracle.SynotaOracle;
import com.synota.oracle.config.OracleClientConfig;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.List;
import java.util.Locale;

/**
 * Verity HUD overlay:
 * <ul>
 *   <li><b>When 3D Verity is present nearby:</b> Automatically hides the 2D bottom-right face and shows
 *       ONLY the optional subtle subtitle caption pill while thinking/speaking.</li>
 *   <li><b>Fallback when Verity isn't summoned (or is tucked in your bag):</b> Displays the 2D animated
 *       yellow orb with live RMS lip-sync and status label.</li>
 * </ul>
 */
@EventBusSubscriber(modid = SynotaOracle.MOD_ID, value = Dist.CLIENT)
public final class VerityHudOverlay {
    private static final ResourceLocation VERITY_SPRITES =
            ResourceLocation.fromNamespaceAndPath(SynotaOracle.MOD_ID, "textures/gui/verity_sprites.png");
    private static final ResourceLocation LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(SynotaOracle.MOD_ID, "verity_companion");
    private static final int SHEET_W = 640;
    private static final int SHEET_H = 128;
    private static final int FRAME_SIZE = 128;

    private static float smoothedVisibility = 0.0f;
    private static long lastRenderMs = 0L;

    private VerityHudOverlay() {}

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, LAYER_ID, VerityHudOverlay::renderVerityHud);
    }

    private static void renderVerityHud(GuiGraphics gg, DeltaTracker deltaTracker) {
        if (!OracleClientConfig.CLIENT.enableVerityHud.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) {
            return;
        }
        if (mc.screen != null && !(mc.screen instanceof ChatScreen)) {
            return;
        }
        int screenW = gg.guiWidth();
        int screenH = gg.guiHeight();

        long now = Util.getMillis();
        float dt = lastRenderMs == 0L ? 0.016f : Math.min(0.1f, Math.max(0.001f, (now - lastRenderMs) / 1000.0f));
        lastRenderMs = now;

        VerityClientState.Mood mood = VerityClientState.getEffectiveMood(now);
        float targetVis = (mood == VerityClientState.Mood.HIDDEN) ? 0.0f : 1.0f;
        if (mood == VerityClientState.Mood.LINGER) {
            long elapsed = now - VerityClientState.getStateChangedAtMs();
            long fadeStart = VerityClientState.getLingerDurationMs() - 750L;
            if (elapsed > fadeStart) {
                targetVis = Math.max(0.0f, 1.0f - (elapsed - fadeStart) / 750.0f);
            }
        }
        smoothedVisibility += (targetVis - smoothedVisibility) * Math.min(1.0f, dt * 10.0f);
        if (smoothedVisibility < 0.02f) {
            return;
        }

        Font font = mc.font;

        // Auto-hide 2D bottom-right face whenever the physical 3D Verity sphere is present nearby!
        if (VerityClientState.is3dVerityNearby()) {
            if (mood == VerityClientState.Mood.LISTENING) {
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                renderListeningMicPill(gg, font, screenW, screenH, now, smoothedVisibility);
                RenderSystem.disableBlend();
                return;
            }
            if (OracleClientConfig.CLIENT.showSubtitleBubble.get()
                    && (mood == VerityClientState.Mood.SPEAKING || mood == VerityClientState.Mood.THINKING)) {
                String sub = VerityClientState.getActiveSubtitle();
                if (sub != null && !sub.isBlank()) {
                    RenderSystem.enableBlend();
                    RenderSystem.defaultBlendFunc();
                    renderBottomCaptionPill(gg, font, sub, screenW, screenH, smoothedVisibility);
                    RenderSystem.disableBlend();
                }
            }
            return;
        }

        // Fallback 2D corner smiley orb when Verity is not summoned or is tucked inside the player's bag
        int size = OracleClientConfig.CLIENT.faceSizePx.get();
        OracleClientConfig.HudCorner corner = OracleClientConfig.CLIENT.hudCorner.get();
        int pad = 12;
        boolean onRight = (corner == OracleClientConfig.HudCorner.BOTTOM_RIGHT || corner == OracleClientConfig.HudCorner.TOP_RIGHT);
        boolean onBottom = (corner == OracleClientConfig.HudCorner.BOTTOM_RIGHT || corner == OracleClientConfig.HudCorner.BOTTOM_LEFT);

        int baseX = onRight ? (screenW - size - pad) : pad;
        int baseY = onBottom ? (screenH - size - pad - 14) : (pad + 6);
        baseX += OracleClientConfig.CLIENT.hudXOffset.get();
        baseY += OracleClientConfig.CLIENT.hudYOffset.get();

        float tSec = now / 1000.0f;
        float amplitude = (mood == VerityClientState.Mood.SPEAKING)
                ? VerityClientState.getMouthOpenness(now)
                : (mood == VerityClientState.Mood.LISTENING ? VerityClientState.getListeningMicLevel() * 0.45f : 0.0f);
        float bobPx = (float) Math.sin(tSec * ((mood == VerityClientState.Mood.THINKING || mood == VerityClientState.Mood.LISTENING) ? 5.0 : 2.6)) * 2.2f;
        float slideOffset = (1.0f - smoothedVisibility) * (onRight ? 18.0f : -18.0f);
        float popScale = 0.82f + 0.18f * smoothedVisibility + (amplitude * 0.055f);

        int frameIndex = pickFrameIndex(mood, amplitude, now);

        float cx = baseX + slideOffset + (size * 0.5f);
        float cy = baseY + bobPx + (size * 0.5f);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (mood == VerityClientState.Mood.SPEAKING || mood == VerityClientState.Mood.THINKING || mood == VerityClientState.Mood.LISTENING) {
            float pulse = mood == VerityClientState.Mood.SPEAKING
                    ? (0.28f + amplitude * 0.45f)
                    : (mood == VerityClientState.Mood.LISTENING
                            ? (0.25f + VerityClientState.getListeningMicLevel() * 0.40f)
                            : (0.20f + 0.14f * (float) (0.5 + 0.5 * Math.sin(tSec * 6.0))));
            int auraAlpha = clampByte((int) (pulse * smoothedVisibility * 255));
            int auraRadius = Math.round((size * 0.5f) * popScale) + 3 + Math.round(amplitude * 4.0f);
            int auraColor = (mood == VerityClientState.Mood.LISTENING) ? 0xFF9F43 : 0xFFE548;
            drawSoftAuraRing(gg, Math.round(cx), Math.round(cy), auraRadius, (auraAlpha << 24) | auraColor);
        }

        gg.pose().pushPose();
        gg.pose().translate(cx, cy, 0.0f);
        gg.pose().scale(popScale, popScale, 1.0f);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, smoothedVisibility);
        int half = size / 2;
        gg.blit(
                VERITY_SPRITES,
                -half, -half,
                size, size,
                (float) (frameIndex * FRAME_SIZE), 0.0f,
                FRAME_SIZE, FRAME_SIZE,
                SHEET_W, SHEET_H
        );
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        gg.pose().popPose();

        String label = buildStatusLabel(mood, now);
        int labelW = font.width(label);
        int pillW = labelW + 10;
        int pillH = 12;
        int pillX = Math.round(cx - pillW * 0.5f);
        int pillY = Math.round(cy + (size * 0.5f) * popScale) + 3;
        int bgAlpha = clampByte((int) (185 * smoothedVisibility));
        int borderAlpha = clampByte((int) (220 * smoothedVisibility));
        int textAlpha = clampByte((int) (255 * smoothedVisibility));

        gg.fill(pillX, pillY, pillX + pillW, pillY + pillH, (bgAlpha << 24) | 0x14171F);
        gg.fill(pillX, pillY, pillX + pillW, pillY + 1, (borderAlpha << 24) | 0xFACC15);
        gg.fill(pillX, pillY + pillH - 1, pillX + pillW, pillY + pillH, (borderAlpha << 24) | 0xA16207);
        gg.drawString(font, label, pillX + 5, pillY + 2, (textAlpha << 24) | 0xFEF08A, true);

        if (mood == VerityClientState.Mood.LISTENING) {
            renderListeningMicPill(gg, font, screenW, screenH, now, smoothedVisibility);
        } else if (OracleClientConfig.CLIENT.showSubtitleBubble.get()
                && (mood == VerityClientState.Mood.SPEAKING || mood == VerityClientState.Mood.THINKING)) {
            String sub = VerityClientState.getActiveSubtitle();
            if (sub != null && !sub.isBlank()) {
                renderSubtitleBubble(gg, font, sub, Math.round(cx), Math.round(cy), size, onRight, screenW, smoothedVisibility);
            }
        }

        RenderSystem.disableBlend();
    }

    private static void renderListeningMicPill(
            GuiGraphics gg,
            Font font,
            int screenW,
            int screenH,
            long nowMs,
            float alpha
    ) {
        float elapsed = VerityClientState.getListeningElapsedSec();
        int maxSec = VerityClientState.getListeningMaxSec();
        float micLevel = VerityClientState.getListeningMicLevel();

        String timer = String.format(Locale.ROOT, "%.1fs/%ds", Math.min(elapsed, (float) maxSec), maxSec);
        String label = "Listening to Verity... " + timer;
        int textW = font.width(label);
        int dotSpace = 12;
        int meterW = 28;
        int boxW = dotSpace + textW + meterW + 18;
        int boxH = 18;
        int boxX = (screenW - boxW) / 2;
        int boxY = screenH - 58 - boxH;

        int bgA = clampByte((int) (185 * alpha));
        int borderA = clampByte((int) (220 * alpha));
        int txtA = clampByte((int) (250 * alpha));

        gg.fill(boxX, boxY, boxX + boxW, boxY + boxH, (bgA << 24) | 0x11151E);
        gg.fill(boxX, boxY, boxX + boxW, boxY + 1, (borderA << 24) | 0xFACC15);
        gg.fill(boxX, boxY + boxH - 1, boxX + boxW, boxY + boxH, (borderA << 24) | 0xA16207);

        // Pulsing warm red/amber recording dot
        float blink = 0.55f + 0.45f * (float) Math.sin((nowMs / 1000.0) * 8.0);
        int dotA = clampByte((int) (blink * alpha * 255));
        int dotX = boxX + 6;
        int dotY = boxY + 6;
        gg.fill(dotX, dotY, dotX + 6, dotY + 6, (dotA << 24) | 0xEF4444);

        gg.drawString(font, label, boxX + 6 + dotSpace, boxY + 5, (txtA << 24) | 0xFEF08A, true);

        // Compact live mic RMS meter bar
        int barX = boxX + 6 + dotSpace + textW + 6;
        int barY = boxY + 6;
        int barH = 6;
        gg.fill(barX, barY, barX + meterW, barY + barH, (clampByte((int) (130 * alpha)) << 24) | 0x1E293B);
        int filled = Math.max(2, Math.min(meterW, Math.round(micLevel * meterW)));
        int barColor = micLevel > 0.65f ? 0xFACC15 : 0x4ADE80;
        gg.fill(barX, barY, barX + filled, barY + barH, (txtA << 24) | barColor);
    }

    private static void renderBottomCaptionPill(
            GuiGraphics gg,
            Font font,
            String subtitle,
            int screenW,
            int screenH,
            float alpha
    ) {
        int maxW = Math.min(280, Math.max(150, screenW / 2));
        List<FormattedCharSequence> lines = font.split(Component.literal("Verity: " + subtitle), maxW - 14);
        if (lines.isEmpty()) {
            return;
        }
        int showLines = Math.min(lines.size(), 2);
        int textW = 0;
        for (int i = 0; i < showLines; i++) {
            textW = Math.max(textW, font.width(lines.get(i)));
        }
        int boxW = textW + 14;
        int boxH = showLines * 10 + 8;
        int boxX = (screenW - boxW) / 2;
        int boxY = screenH - 58 - boxH;

        int bgA = clampByte((int) (165 * alpha));
        int borderA = clampByte((int) (195 * alpha));
        int txtA = clampByte((int) (240 * alpha));

        gg.fill(boxX, boxY, boxX + boxW, boxY + boxH, (bgA << 24) | 0x11151E);
        gg.fill(boxX, boxY, boxX + boxW, boxY + 1, (borderA << 24) | 0xFACC15);
        gg.fill(boxX, boxY + boxH - 1, boxX + boxW, boxY + boxH, (borderA << 24) | 0x854D0E);
        for (int i = 0; i < showLines; i++) {
            gg.drawString(font, lines.get(i), boxX + 7, boxY + 5 + i * 10, (txtA << 24) | 0xF8FAFC, true);
        }
    }

    private static int pickFrameIndex(VerityClientState.Mood mood, float amplitude, long nowMs) {
        if (mood == VerityClientState.Mood.THINKING || mood == VerityClientState.Mood.LISTENING) {
            return 4;
        }
        if (mood == VerityClientState.Mood.SPEAKING) {
            if (amplitude > 0.34f) {
                return 3;
            }
            if (amplitude > 0.11f) {
                return 2;
            }
            return shouldBlink(nowMs) ? 1 : 0;
        }
        return shouldBlink(nowMs) ? 1 : 0;
    }

    private static boolean shouldBlink(long nowMs) {
        long cycle = nowMs % 3_800L;
        return cycle >= 3_620L;
    }

    private static String buildStatusLabel(VerityClientState.Mood mood, long nowMs) {
        if (mood == VerityClientState.Mood.LISTENING) {
            return "Listening...";
        }
        if (mood == VerityClientState.Mood.THINKING) {
            int dots = (int) ((nowMs / 350L) % 4L);
            return "Verity" + ".".repeat(dots);
        }
        if (VerityClientState.isMuffledInBag()) {
            return "Verity (in bag)";
        }
        if (mood == VerityClientState.Mood.SPEAKING && VerityClientState.isMuted()) {
            return "Verity (Muted)";
        }
        return "Verity";
    }

    private static void renderSubtitleBubble(
            GuiGraphics gg,
            Font font,
            String subtitle,
            int orbCx,
            int orbCy,
            int orbSize,
            boolean onRight,
            int screenW,
            float alpha
    ) {
        int maxBubbleW = Math.min(200, Math.max(110, screenW / 3));
        List<FormattedCharSequence> lines = font.split(Component.literal(subtitle), maxBubbleW - 12);
        if (lines.isEmpty()) {
            return;
        }
        int showLines = Math.min(lines.size(), 3);
        int textW = 0;
        for (int i = 0; i < showLines; i++) {
            textW = Math.max(textW, font.width(lines.get(i)));
        }
        int boxW = textW + 12;
        int boxH = showLines * 10 + 8;
        int gap = orbSize / 2 + 8;
        int boxX = onRight ? (orbCx - gap - boxW) : (orbCx + gap);
        int boxY = orbCy - boxH / 2;

        boxX = Math.max(6, Math.min(screenW - boxW - 6, boxX));

        int bgA = clampByte((int) (185 * alpha));
        int borderA = clampByte((int) (210 * alpha));
        int txtA = clampByte((int) (245 * alpha));

        gg.fill(boxX, boxY, boxX + boxW, boxY + boxH, (bgA << 24) | 0x11151E);
        gg.fill(boxX, boxY, boxX + boxW, boxY + 1, (borderA << 24) | 0xFACC15);
        gg.fill(boxX, boxY + boxH - 1, boxX + boxW, boxY + boxH, (borderA << 24) | 0x854D0E);
        gg.fill(boxX, boxY, boxX + 1, boxY + boxH, (borderA << 24) | 0xCA8A04);
        gg.fill(boxX + boxW - 1, boxY, boxX + boxW, boxY + boxH, (borderA << 24) | 0xCA8A04);

        for (int i = 0; i < showLines; i++) {
            gg.drawString(font, lines.get(i), boxX + 6, boxY + 5 + i * 10, (txtA << 24) | 0xF8FAFC, true);
        }
    }

    private static void drawSoftAuraRing(GuiGraphics gg, int cx, int cy, int r, int argb) {
        int step = 2;
        for (int dy = -r; dy <= r; dy += step) {
            int dx = (int) Math.sqrt(Math.max(0, r * r - dy * dy));
            gg.fill(cx - dx, cy + dy, cx + dx, cy + dy + step, argb);
        }
    }

    private static int clampByte(int val) {
        return Math.max(0, Math.min(255, val));
    }
}
