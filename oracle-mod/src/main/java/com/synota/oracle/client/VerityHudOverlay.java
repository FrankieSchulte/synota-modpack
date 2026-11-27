package com.synota.oracle.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.synota.oracle.SynotaOracle;
import com.synota.oracle.config.OracleClientConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Renders Verity's animated lemon-yellow smiley face circle HUD overlay:
 * <ul>
 *   <li>Real-time lip-sync mouth frames driven by live audio RMS amplitude</li>
 *   <li>Natural blinking, friendly gentle hover bob, and pulsing lemon-gold speaking halo</li>
 *   <li>Compact status badge &amp; optional 2-line speech subtitle bubble</li>
 *   <li>Automatically hides on pause/inventory screens to prevent UI collisions</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = SynotaOracle.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VerityHudOverlay {
    private static final ResourceLocation VERITY_SPRITES =
            ResourceLocation.fromNamespaceAndPath(SynotaOracle.MOD_ID, "textures/gui/verity_sprites.png");
    private static final int SHEET_W = 640;
    private static final int SHEET_H = 128;
    private static final int FRAME_SIZE = 128;

    private static float smoothedVisibility = 0.0f;
    private static long lastRenderMs = 0L;

    private VerityHudOverlay() {}

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "verity_companion", VerityHudOverlay::renderVerityHud);
    }

    private static void renderVerityHud(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        if (!OracleClientConfig.CLIENT.enableVerityHud.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) {
            return;
        }
        // Stay cleanly clear of Pause/Inventory/Quest/Skill screens (allow live ChatScreen so players see Verity while chatting!)
        if (mc.screen != null && !(mc.screen instanceof ChatScreen)) {
            return;
        }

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

        int size = OracleClientConfig.CLIENT.faceSizePx.get();
        OracleClientConfig.HudCorner corner = OracleClientConfig.CLIENT.hudCorner.get();
        int pad = 12;
        boolean onRight = (corner == OracleClientConfig.HudCorner.BOTTOM_RIGHT || corner == OracleClientConfig.HudCorner.TOP_RIGHT);
        boolean onBottom = (corner == OracleClientConfig.HudCorner.BOTTOM_RIGHT || corner == OracleClientConfig.HudCorner.BOTTOM_LEFT);

        int baseX = onRight ? (screenW - size - pad) : pad;
        int baseY = onBottom ? (screenH - size - pad - 14) : (pad + 6);
        baseX += OracleClientConfig.CLIENT.hudXOffset.get();
        baseY += OracleClientConfig.CLIENT.hudYOffset.get();

        // Friendly floating hover bob & smooth entrance glide
        float tSec = now / 1000.0f;
        float amplitude = (mood == VerityClientState.Mood.SPEAKING) ? VerityClientState.getMouthOpenness(now) : 0.0f;
        float bobPx = (float) Math.sin(tSec * (mood == VerityClientState.Mood.THINKING ? 5.0 : 2.6)) * 2.2f;
        float slideOffset = (1.0f - smoothedVisibility) * (onRight ? 18.0f : -18.0f);
        float popScale = 0.82f + 0.18f * smoothedVisibility + (amplitude * 0.055f);

        int frameIndex = pickFrameIndex(mood, amplitude, now);

        float cx = baseX + slideOffset + (size * 0.5f);
        float cy = baseY + bobPx + (size * 0.5f);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // Soft pulsing speaking/thinking aura behind the yellow smiley orb
        if (mood == VerityClientState.Mood.SPEAKING || mood == VerityClientState.Mood.THINKING) {
            float pulse = mood == VerityClientState.Mood.SPEAKING
                    ? (0.28f + amplitude * 0.45f)
                    : (0.20f + 0.14f * (float) (0.5 + 0.5 * Math.sin(tSec * 6.0)));
            int auraAlpha = clampByte((int) (pulse * smoothedVisibility * 255));
            int auraRadius = Math.round((size * 0.5f) * popScale) + 3 + Math.round(amplitude * 4.0f);
            drawSoftAuraRing(gg, Math.round(cx), Math.round(cy), auraRadius, (auraAlpha << 24) | 0xFFE548);
        }

        // Draw crisp 128x128 antialiased Verity smiley sprite frame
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

        // Compact golden status pill below Verity's face ("Verity · Speaking" / "Thinking..." / "Muted")
        Font font = mc.font;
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

        // Optional compact 2-line speech subtitle bubble beside Verity while thinking or speaking
        if (OracleClientConfig.CLIENT.showSubtitleBubble.get()
                && (mood == VerityClientState.Mood.SPEAKING || mood == VerityClientState.Mood.THINKING)) {
            String sub = VerityClientState.getActiveSubtitle();
            if (sub != null && !sub.isBlank()) {
                renderSubtitleBubble(gg, font, sub, Math.round(cx), Math.round(cy), size, onRight, screenW, smoothedVisibility);
            }
        }

        RenderSystem.disableBlend();
    }

    private static int pickFrameIndex(VerityClientState.Mood mood, float amplitude, long nowMs) {
        if (mood == VerityClientState.Mood.THINKING) {
            return 4; // Curious upward-glancing thinking smile
        }
        if (mood == VerityClientState.Mood.SPEAKING) {
            if (amplitude > 0.34f) {
                return 3; // Wide cheerful talking mouth
            }
            if (amplitude > 0.11f) {
                return 2; // Mid talking mouth
            }
            // Brief natural pause between words -> warm smile (or occasional blink)
            return shouldBlink(nowMs) ? 1 : 0;
        }
        // IDLE / LINGER -> warm classic Verity smile with natural blink every ~3.8s
        return shouldBlink(nowMs) ? 1 : 0;
    }

    private static boolean shouldBlink(long nowMs) {
        long cycle = nowMs % 3_800L;
        return cycle >= 3_620L;
    }

    private static String buildStatusLabel(VerityClientState.Mood mood, long nowMs) {
        if (mood == VerityClientState.Mood.THINKING) {
            int dots = (int) ((nowMs / 350L) % 4L);
            return "Verity" + ".".repeat(dots);
        }
        if (mood == VerityClientState.Mood.SPEAKING) {
            return VerityClientState.isMuted() ? "Verity (Muted)" : "Verity";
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

        // Clamp inside viewport cleanly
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
        // Lightweight octant horizontal-span circle aura (zero GL shader overhead)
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
