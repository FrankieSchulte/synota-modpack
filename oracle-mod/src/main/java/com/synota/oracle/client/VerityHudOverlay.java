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
    private static final ResourceLocation VERITY_AURA =
            ResourceLocation.fromNamespaceAndPath(SynotaOracle.MOD_ID, "textures/gui/verity_aura.png");
    private static final ResourceLocation LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(SynotaOracle.MOD_ID, "verity_companion");
    private static final int SHEET_W = 1280;
    private static final int SHEET_H = 256;
    private static final int FRAME_SIZE = 256;
    private static final int AURA_TEX_SIZE = 256;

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

        // 1. Subtle offset drop shadow beneath the floating sphere (clean depth against bright skies or grass)
        float shadowSize = size * popScale * 1.24f;
        drawSmoothRadialGlow(gg, cx, cy + 2.5f, shadowSize, 0.0f, 0.0f, 0.0f, 0.30f * smoothedVisibility);

        // 2. Silky-smooth radial feathered halo (zero blocky rectangle stair-stepping!)
        if (mood == VerityClientState.Mood.SPEAKING || mood == VerityClientState.Mood.THINKING || mood == VerityClientState.Mood.LISTENING) {
            float pulse = mood == VerityClientState.Mood.SPEAKING
                    ? (0.26f + amplitude * 0.38f)
                    : (mood == VerityClientState.Mood.LISTENING
                            ? (0.24f + VerityClientState.getListeningMicLevel() * 0.36f)
                            : (0.18f + 0.12f * (float) (0.5 + 0.5 * Math.sin(tSec * 5.2))));
            float auraSize = size * popScale * (1.68f + amplitude * 0.24f);
            if (mood == VerityClientState.Mood.LISTENING) {
                drawSmoothRadialGlow(gg, cx, cy, auraSize, 1.0f, 0.67f, 0.22f, pulse * smoothedVisibility);
            } else {
                drawSmoothRadialGlow(gg, cx, cy, auraSize, 1.0f, 0.89f, 0.20f, pulse * smoothedVisibility);
            }
        } else {
            // Very gentle warm ambient shimmer when lingering/idle
            float idlePulse = 0.10f + 0.05f * (float) (0.5 + 0.5 * Math.sin(tSec * 2.4));
            drawSmoothRadialGlow(gg, cx, cy, size * popScale * 1.48f, 1.0f, 0.89f, 0.20f, idlePulse * smoothedVisibility);
        }

        // 3. Crisp HiDPI 256x256 3D-shaded Verity orb sprite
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

        // 4. Refined rounded-corner status badge pill
        String label = buildStatusLabel(mood, now);
        int labelW = font.width(label);
        int pillW = labelW + 14;
        int pillH = 14;
        int pillX = Math.round(cx - pillW * 0.5f);
        int pillY = Math.round(cy + (size * 0.5f) * popScale) + 4;
        int textAlpha = clampByte((int) (255 * smoothedVisibility));

        drawRoundedPill(gg, pillX, pillY, pillW, pillH, smoothedVisibility, true);
        gg.drawString(font, label, pillX + 7, pillY + 3, (textAlpha << 24) | 0xFEF08A, true);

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

        int txtA = clampByte((int) (250 * alpha));

        drawRoundedPill(gg, boxX, boxY, boxW, boxH, alpha, true);

        // Pulsing warm red/amber rounded recording indicator dot
        float blink = 0.55f + 0.45f * (float) Math.sin((nowMs / 1000.0) * 8.0);
        int dotA = clampByte((int) (blink * alpha * 255));
        int dotX = boxX + 6;
        int dotY = boxY + 6;
        gg.fill(dotX + 1, dotY, dotX + 5, dotY + 6, (dotA << 24) | 0xEF4444);
        gg.fill(dotX, dotY + 1, dotX + 6, dotY + 5, (dotA << 24) | 0xEF4444);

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
        List<FormattedCharSequence> lines = font.split(Component.literal("Verity: " + subtitle), maxW - 18);
        if (lines.isEmpty()) {
            return;
        }
        int showLines = Math.min(lines.size(), 2);
        int textW = 0;
        for (int i = 0; i < showLines; i++) {
            textW = Math.max(textW, font.width(lines.get(i)));
        }
        int boxW = textW + 18;
        int boxH = showLines * 10 + 10;
        int boxX = (screenW - boxW) / 2;
        int boxY = screenH - 58 - boxH;

        int txtA = clampByte((int) (245 * alpha));

        drawRoundedPill(gg, boxX, boxY, boxW, boxH, alpha, true);
        for (int i = 0; i < showLines; i++) {
            gg.drawString(font, lines.get(i), boxX + 9, boxY + 6 + i * 10, (txtA << 24) | 0xF8FAFC, true);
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
        int boxW = textW + 16;
        int boxH = showLines * 10 + 10;
        int gap = orbSize / 2 + 10;
        int boxX = onRight ? (orbCx - gap - boxW) : (orbCx + gap);
        int boxY = orbCy - boxH / 2;

        boxX = Math.max(6, Math.min(screenW - boxW - 6, boxX));

        int txtA = clampByte((int) (245 * alpha));

        drawRoundedPill(gg, boxX, boxY, boxW, boxH, alpha, true);

        for (int i = 0; i < showLines; i++) {
            gg.drawString(font, lines.get(i), boxX + 8, boxY + 6 + i * 10, (txtA << 24) | 0xF8FAFC, true);
        }
    }

    /**
     * Draws a smooth radial Gaussian glow quad using {@code textures/gui/verity_aura.png} —
     * completely eliminating the jagged 2px horizontal rectangle stripes of the old aura ring.
     */
    private static void drawSmoothRadialGlow(
            GuiGraphics gg,
            float cx,
            float cy,
            float diameter,
            float r,
            float g,
            float b,
            float alpha
    ) {
        if (alpha <= 0.005f || diameter <= 1.0f) {
            return;
        }
        int drawSize = Math.max(2, Math.round(diameter));
        int half = drawSize / 2;
        gg.pose().pushPose();
        gg.pose().translate(cx, cy, 0.0f);
        RenderSystem.setShaderColor(r, g, b, Math.max(0.0f, Math.min(1.0f, alpha)));
        gg.blit(
                VERITY_AURA,
                -half, -half,
                drawSize, drawSize,
                0.0f, 0.0f,
                AURA_TEX_SIZE, AURA_TEX_SIZE,
                AURA_TEX_SIZE, AURA_TEX_SIZE
        );
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        gg.pose().popPose();
    }

    /**
     * Draws a crisp rounded-corner dark-slate glass pill with a subtle offset drop shadow
     * and restrained warm-gold top hairline accent (no harsh boxy 4-sided borders).
     */
    private static void drawRoundedPill(
            GuiGraphics gg,
            int x,
            int y,
            int w,
            int h,
            float alpha,
            boolean goldAccent
    ) {
        if (w < 6 || h < 6) {
            return;
        }
        int shadowA = clampByte((int) (78 * alpha));
        int bgA = clampByte((int) (204 * alpha));
        int rimA = clampByte((int) (95 * alpha));
        int accentA = clampByte((int) (215 * alpha));

        // Soft 1px offset drop shadow
        gg.fill(x + 2, y + h, x + w - 1, y + h + 1, (shadowA << 24) | 0x05070B);
        gg.fill(x + w, y + 2, x + w + 1, y + h - 1, (shadowA << 24) | 0x05070B);

        // Rounded corner body (1px corner cutouts)
        gg.fill(x + 1, y, x + w - 1, y + h, (bgA << 24) | 0x0E121B);
        gg.fill(x, y + 1, x + 1, y + h - 1, (bgA << 24) | 0x0E121B);
        gg.fill(x + w - 1, y + 1, x + w, y + h - 1, (bgA << 24) | 0x0E121B);

        // Subtle inner rim highlight & warm-gold top accent hairline
        if (goldAccent) {
            gg.fill(x + 2, y, x + w - 2, y + 1, (accentA << 24) | 0xF6D93A);
        } else {
            gg.fill(x + 2, y, x + w - 2, y + 1, (rimA << 24) | 0x334155);
        }
        gg.fill(x + 2, y + h - 1, x + w - 2, y + h, (rimA << 24) | 0x263042);
    }

    private static int clampByte(int val) {
        return Math.max(0, Math.min(255, val));
    }
}
