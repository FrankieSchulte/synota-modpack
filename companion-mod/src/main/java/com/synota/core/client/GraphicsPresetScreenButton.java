package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.Locale;

/**
 * Injects a clean one-click Synota Graphics Preset button onto Sodium 0.6+ ({@code SodiumOptionsGUI})
 * and Vanilla {@link VideoSettingsScreen} when no native Video Settings tab is registered.
 */
@EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class GraphicsPresetScreenButton {
    private GraphicsPresetScreenButton() {}

    @SubscribeEvent
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        if (VideoSettingsSynotaTab.isNativeTabRegistered()) return;
        Screen screen = event.getScreen();
        if (!isVideoSettingsScreen(screen)) return;

        int btnW = 148;
        int btnH = 20;
        int btnX = screen.width - btnW - 8;
        int btnY = 6;

        Button presetBtn = Button.builder(buildLabel(), btn -> {
                    HardwareGraphicsPresetManager.Preset next = HardwareGraphicsPresetManager.getActivePreset().next();
                    HardwareGraphicsPresetManager.applyPreset(next, true, true);
                    btn.setMessage(buildLabel());
                    btn.setTooltip(buildTooltip());
                })
                .bounds(btnX, btnY, btnW, btnH)
                .tooltip(buildTooltip())
                .build();

        event.addListener(presetBtn);
    }

    private static boolean isVideoSettingsScreen(Screen screen) {
        if (screen instanceof VideoSettingsScreen) return true;
        String cls = screen.getClass().getName().toLowerCase(Locale.ROOT);
        return cls.contains("sodiumoptionsgui")
                || cls.contains("embeddiumvideooptionsscreen")
                || cls.contains("videooptionsscreen");
    }

    private static Component buildLabel() {
        var preset = HardwareGraphicsPresetManager.getActivePreset();
        return Component.literal("Synota: " + shortName(preset));
    }

    private static Tooltip buildTooltip() {
        var active = HardwareGraphicsPresetManager.getActivePreset();
        var rec = HardwareGraphicsPresetManager.getRecommendedPreset();
        return Tooltip.create(Component.literal(
                "Synota Graphics Preset: " + active.displayName + "\n"
                        + HardwareGraphicsPresetManager.describePreset(active) + "\n"
                        + "Detected: " + HardwareGraphicsPresetManager.getDetectedHardwareSummary() + "\n"
                        + "Guardrails: " + HardwareGraphicsPresetManager.getActiveGuardrailSummary()
                        + " (Recommended: " + shortName(rec) + ")\n"
                        + "Click to cycle Low / Medium / High."
        ));
    }

    private static String shortName(HardwareGraphicsPresetManager.Preset p) {
        return switch (p) {
            case LOW -> "Low";
            case MEDIUM -> "Medium";
            case HIGH -> "High";
        };
    }
}
