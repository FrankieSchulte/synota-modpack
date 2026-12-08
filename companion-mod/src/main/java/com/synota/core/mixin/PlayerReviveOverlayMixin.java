package com.synota.core.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.synota.core.client.FrontierTheme;
import com.synota.core.client.PlayerReviveClientFixes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Replaces PlayerRevive's {@code ReviveEventClient.render(GuiGraphics, List<Component>)} which
 * disables OpenGL blending (causing blocky text glyphs) and draws raw {@code "0/100.0"} text
 * directly on top of the center crosshair.
 *
 * <p>Renders a crisp, Frontier-styled translucent panel positioned cleanly above the crosshair
 * with human-readable revive percentage formatting and proper blend state restoration.
 */
@Pseudo
@Mixin(targets = "team.creative.playerrevive.client.ReviveEventClient", remap = false)
public abstract class PlayerReviveOverlayMixin {
    private static final Pattern RAW_PROGRESS_PATTERN = Pattern.compile("^\\s*([0-9]+(?:\\.[0-9]+)?)\\s*/\\s*([0-9]+(?:\\.[0-9]+)?)\\s*$");

    @Inject(method = "tick(Lnet/neoforged/neoforge/client/event/RenderGuiLayerEvent$Post;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void synota$renderOneHudLayer(RenderGuiLayerEvent.Post event, CallbackInfo ci) {
        if (!VanillaGuiLayers.SLEEP_OVERLAY.equals(event.getName())) {
            ci.cancel();
            return;
        }
        PlayerReviveClientFixes.sanitizeStaleHelpHud(Minecraft.getInstance());
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private static void synota$renderCleanBleedingOverlay(GuiGraphics gg, List<Component> list, CallbackInfo ci) {
        ci.cancel();
        if (gg == null || list == null || list.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) {
            return;
        }
        Font font = mc.font;

        List<String> formattedLines = new ArrayList<>(list.size());
        int maxTextW = 0;
        for (Component comp : list) {
            if (comp == null) continue;
            String raw = comp.getString();
            if (raw == null) continue;
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) continue;

            Matcher m = RAW_PROGRESS_PATTERN.matcher(trimmed);
            String display;
            if (m.matches()) {
                try {
                    double cur = Double.parseDouble(m.group(1));
                    double max = Double.parseDouble(m.group(2));
                    int pct = max > 0.0 ? (int) Math.round(Math.max(0.0, Math.min(100.0, (cur / max) * 100.0))) : 0;
                    display = "Revive Progress: " + pct + "%";
                } catch (NumberFormatException ignored) {
                    display = trimmed;
                }
            } else {
                display = trimmed;
            }
            formattedLines.add(display);
            maxTextW = Math.max(maxTextW, font.width(display));
        }
        if (formattedLines.isEmpty()) {
            return;
        }

        int lineStep = 13;
        int padX = 10;
        int padY = 6;
        int boxW = maxTextW + padX * 2;
        int boxH = formattedLines.size() * lineStep - 3 + padY * 2;

        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        int cx = screenW / 2;
        int boxX = cx - boxW / 2;
        // Position cleanly above the center crosshair with comfortable breathing room
        int boxY = Math.max(24, (screenH / 2) - 28 - boxH);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        // Translucent dark crimson-bordered card matching Synota's Frontier theme
        gg.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0xC8120B0E);
        gg.fill(boxX, boxY, boxX + boxW, boxY + 1, FrontierTheme.withAlpha(FrontierTheme.DANGER_RED, 0.90f));
        gg.fill(boxX, boxY + boxH - 1, boxX + boxW, boxY + boxH, FrontierTheme.withAlpha(FrontierTheme.DANGER_RED, 0.70f));
        gg.fill(boxX, boxY + 1, boxX + 1, boxY + boxH - 1, FrontierTheme.withAlpha(FrontierTheme.DANGER_RED, 0.80f));
        gg.fill(boxX + boxW - 1, boxY + 1, boxX + boxW, boxY + boxH - 1, FrontierTheme.withAlpha(FrontierTheme.DANGER_RED, 0.80f));

        int y = boxY + padY;
        for (int i = 0; i < formattedLines.size(); i++) {
            String line = formattedLines.get(i);
            int color;
            if (line.startsWith("Revive Progress:")) {
                color = 0xFF9CF5BD;
            } else if (line.toLowerCase().contains("time left")) {
                color = 0xFFFFD27D;
            } else {
                color = 0xFFF2ECE6;
            }
            gg.drawCenteredString(font, line, cx, y, color);
            y += lineStep;
        }
    }
}
