package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 1. Triggers first-launch hardware auto-tuning once TitleScreen initializes (OpenGL active).
 * 2. Injects a fallback "Synota: Low / Medium / High" preset button onto Vanilla
 *    VideoSettingsScreen (when Embeddium is installed, the dedicated "Graphics & Tweaks"
 *    tab in {@link EmbeddiumSynotaTab} handles it natively inside Embeddium's Video Settings).
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class GraphicsPresetScreenButton {
    private GraphicsPresetScreenButton() {}

    @SubscribeEvent
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();

        if (screen instanceof TitleScreen) {
            HardwareGraphicsPresetManager.runFirstLaunchAutoTuneIfNeeded();
            return;
        }

        if (!(screen instanceof VideoSettingsScreen)) {
            return;
        }

        HardwareGraphicsPresetManager.Preset current = HardwareGraphicsPresetManager.getCurrentPreset();
        int btnW = 122;
        int btnH = 20;
        int x = Math.max(8, screen.width - btnW - 10);
        int y = 6;

        Button presetButton = Button.builder(buildLabel(current), btn -> {
                    HardwareGraphicsPresetManager.Preset next = HardwareGraphicsPresetManager.cyclePreset();
                    btn.setMessage(buildLabel(next));
                    btn.setTooltip(buildTooltip(next));
                })
                .bounds(x, y, btnW, btnH)
                .tooltip(buildTooltip(current))
                .build();

        event.addListener(presetButton);
    }

    private static Component buildLabel(HardwareGraphicsPresetManager.Preset preset) {
        return Component.literal("Synota: ")
                .withStyle(ChatFormatting.WHITE)
                .append(Component.literal(preset.displayName).withStyle(preset.color, ChatFormatting.BOLD));
    }

    private static Tooltip buildTooltip(HardwareGraphicsPresetManager.Preset current) {
        HardwareGraphicsPresetManager.Preset rec = HardwareGraphicsPresetManager.getDetectedPreset();
        String gpu = HardwareGraphicsPresetManager.shortenGpuName(HardwareGraphicsPresetManager.getDetectedGpu());

        String text = "Click to cycle Synota visual preset (Low / Medium / High)\n"
                + "Current: " + current.displayName + "  |  Recommended: " + rec.displayName + "\n"
                + "Detected GPU: " + gpu + "\n\n"
                + "• Low: Shaders OFF, DH 96 (Low), fewer particles\n"
                + "• Medium: MakeUp Ultra Fast, DH 128 (Med)\n"
                + "• High: Bliss Shaders, DH 256 (High), full effects\n\n"
                + "Shaders & Distant Horizons apply live immediately.";
        return Tooltip.create(Component.literal(text));
    }
}
