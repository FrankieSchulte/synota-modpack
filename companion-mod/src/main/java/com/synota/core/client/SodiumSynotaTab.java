package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.client.HardwareGraphicsPresetManager.Preset;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Native Sodium 0.8.13+ Video Settings integration registered via
 * {@code "sodium:config_api_user"} in {@code META-INF/neoforge.mods.toml}.
 *
 * <p>Loaded exclusively by Sodium's {@code ConfigLoaderForge}; never referenced directly
 * by core mod code so {@code synota_core} remains 100% crash-free if Sodium is absent.
 */
public final class SodiumSynotaTab implements ConfigEntryPoint {
    private static final ResourceLocation OPT_PRESET =
            ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "graphics_preset");
    private static final ResourceLocation OPT_APPLY_RECOMMENDED =
            ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "apply_recommended_preset");

    private volatile Preset pendingPreset = null;

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        VideoSettingsSynotaTab.markNativeTabRegistered();

        builder.registerOwnModOptions()
                .setName("Synota")
                .setColorTheme(builder.createColorTheme().setBaseThemeRGB(0xD4AF37))
                .addPage(builder.createOptionPage()
                        .setName(Component.literal("Graphics"))
                        .addOptionGroup(builder.createOptionGroup()
                                .setName(Component.literal("Synota Graphics Preset"))
                                .addOption(builder.createEnumOption(OPT_PRESET, Preset.class)
                                        .setName(Component.literal("Graphics Profile"))
                                        .setElementNameProvider(preset -> Component.literal(shortLabel(preset)))
                                        .setTooltip(preset -> Component.literal(
                                                "Synota Preset: " + preset.displayName + "\n"
                                                        + HardwareGraphicsPresetManager.describePreset(preset) + "\n\n"
                                                        + "Detected: " + HardwareGraphicsPresetManager.getDetectedHardwareSummary() + "\n"
                                                        + "Guardrails: " + HardwareGraphicsPresetManager.getDetectedProfile().resolveBudget(preset).guardrailSummary() + "\n"
                                                        + "Recommended: " + shortLabel(HardwareGraphicsPresetManager.getRecommendedPreset())
                                        ))
                                        .setImpact(OptionImpact.HIGH)
                                        .setDefaultValue(Preset.MEDIUM)
                                        .setBinding(
                                                val -> pendingPreset = val,
                                                HardwareGraphicsPresetManager::getActivePreset
                                        )
                                        .setStorageHandler(() -> {
                                            Preset chosen = pendingPreset;
                                            pendingPreset = null;
                                            if (chosen != null) {
                                                Minecraft mc = Minecraft.getInstance();
                                                mc.execute(() -> HardwareGraphicsPresetManager.applyPreset(chosen, true, true));
                                            }
                                        }))
                                .addOption(builder.createExternalButtonOption(OPT_APPLY_RECOMMENDED)
                                        .setName(Component.literal("Auto-Detect Recommended"))
                                        .setTooltip(Component.literal(
                                                "Re-applies the hardware-recommended preset for "
                                                        + HardwareGraphicsPresetManager.getDetectedGpu()
                                                        + " (" + HardwareGraphicsPresetManager.getRecommendedPreset().displayName + ")."
                                        ))
                                        .setScreenConsumer(parent -> {
                                            Preset rec = HardwareGraphicsPresetManager.getRecommendedPreset();
                                            Minecraft mc = Minecraft.getInstance();
                                            mc.execute(() -> HardwareGraphicsPresetManager.applyPreset(rec, false, true));
                                        }))));

        SynotaCore.LOGGER.info("[Synota] Registered native Sodium 0.8 Video Settings tab.");
    }

    private static String shortLabel(Preset preset) {
        return switch (preset) {
            case LOW -> "Low";
            case MEDIUM -> "Medium";
            case HIGH -> "High";
        };
    }
}
