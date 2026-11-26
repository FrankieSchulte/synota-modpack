package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Adds a sleek Frontier Guild crest watermark to the Title Screen so the pack's
 * visual identity greets players immediately on launch.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class TitleScreenWatermark {
    private TitleScreenWatermark() {}

    @SubscribeEvent
    public static void onTitleRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof TitleScreen)) return;
        if (!SynotaConfig.CLIENT.enableTitleWatermark.get()) return;

        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        GuiGraphics gg = event.getGuiGraphics();

        String line1 = "✦ " + SynotaCore.PACK_DISPLAY_NAME;
        String line2 = "Frontier Core · Tiers 0–V · Parallel Tech & Magic";

        int w = Math.max(font.width(line1), Math.round(font.width(line2) * 0.82f)) + 18;
        int h = 28;
        int x = 8;
        int y = 8;
        float shimmer = (Util.getMillis() % 7000L) / 7000.0f;

        FrontierTheme.drawFrontierPanel(gg, x, y, w, h, 0.88f, FrontierTheme.BRASS_MID, FrontierTheme.BRASS_BRIGHT, shimmer);
        gg.drawString(font, line1, x + 8, y + 5, FrontierTheme.withAlpha(FrontierTheme.BRASS_BRIGHT, 0.98f), true);

        gg.pose().pushPose();
        gg.pose().translate(x + 8, y + 17, 0.0f);
        gg.pose().scale(0.82f, 0.82f, 1.0f);
        gg.drawString(font, line2, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.92f), false);
        gg.pose().popPose();
    }
}
