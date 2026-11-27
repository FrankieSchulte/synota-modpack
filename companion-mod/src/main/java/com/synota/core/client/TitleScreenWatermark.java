package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Adds a sleek animated Frontier Guild crest badge to the Title Screen with shared diamond emblem
 * and gentle floating golden motes so the pack's visual identity greets players immediately on launch.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class TitleScreenWatermark {
    private static Screen lastTitleScreen = null;
    private static long titleOpenedMs = 0L;

    private TitleScreenWatermark() {}

    @SubscribeEvent
    public static void onTitleRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof TitleScreen screen)) return;
        if (!SynotaConfig.CLIENT.enableTitleWatermark.get()) return;

        long now = Util.getMillis();
        if (screen != lastTitleScreen) {
            lastTitleScreen = screen;
            titleOpenedMs = now;
        }

        float elapsed = (now - titleOpenedMs) / 1000.0f;
        float fade = FrontierTheme.easeOutCubic(elapsed / 0.85f);
        if (fade <= 0.02f) return;

        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        GuiGraphics gg = event.getGuiGraphics();

        String line1 = SynotaCore.PACK_DISPLAY_NAME;
        String line2 = "Frontier Core · Tiers 0–V · Parallel Tech & Magic";

        int textW = Math.max(font.width(line1), Math.round(font.width(line2) * 0.80f));
        int w = textW + 38;
        int h = 28;
        int x = 8 - Math.round((1.0f - fade) * 14.0f);
        int y = 8;
        float shimmer = (now % 7000L) / 7000.0f;

        FrontierTheme.drawFrontierPanel(gg, x, y, w, h, fade * 0.90f, FrontierTheme.BRASS_MID, FrontierTheme.BRASS_BRIGHT, shimmer, false);
        FrontierTheme.drawFloatingMotes(gg, x + w / 2, y + h / 2, w / 2 - 4, h / 2 - 2, elapsed, fade * 0.48f, FrontierTheme.BRASS_MID, FrontierTheme.BRASS_BRIGHT, 6);
        FrontierTheme.drawDiamondEmblem(gg, font, x + 14, y + 14, "✦", fade, FrontierTheme.BRASS_MID, FrontierTheme.BRASS_BRIGHT, Math.max(0.0f, 1.0f - elapsed * 0.7f));

        gg.drawString(font, line1, x + 28, y + 5, FrontierTheme.withAlpha(FrontierTheme.BRASS_BRIGHT, fade * 0.98f), true);

        gg.pose().pushPose();
        gg.pose().translate(x + 28, y + 17, 0.0f);
        gg.pose().scale(0.80f, 0.80f, 1.0f);
        gg.drawString(font, line2, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, fade * 0.92f), false);
        gg.pose().popPose();
    }
}
