package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.neoforged.fml.ModList;

/**
 * Hooks Synota's Graphics Preset selector cleanly into Sodium 0.6+ / NeoForge 1.21.1 Video Settings.
 *
 * <p>On NeoForge 1.21.1, Sodium 0.6+ replaces Embeddium's custom page-registration event.
 * {@link GraphicsPresetScreenButton} renders a non-intrusive Synota Preset button directly onto
 * both Sodium's {@code SodiumOptionsGUI} and Vanilla's {@code VideoSettingsScreen} (auto-skipping
 * if a dedicated native Sodium Options API tab is ever registered in the future).
 */
public final class VideoSettingsSynotaTab {
    private static volatile boolean nativeTabRegistered = false;

    private VideoSettingsSynotaTab() {}

    public static boolean isNativeTabRegistered() {
        return nativeTabRegistered;
    }

    public static void register() {
        boolean hasSodium = ModList.get().isLoaded("sodium");
        boolean hasIris = ModList.get().isLoaded("iris");
        boolean hasVoxy = ModList.get().isLoaded("voxy");
        nativeTabRegistered = false;
        SynotaCore.LOGGER.info(
                "[Synota] Video Settings Graphics Preset UI active (Sodium={}, Iris={}, Voxy={}).",
                hasSodium, hasIris, hasVoxy
        );
    }
}
