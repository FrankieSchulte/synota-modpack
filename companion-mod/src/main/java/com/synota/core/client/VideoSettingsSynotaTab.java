package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.client.graphics.VoxyConfigAdapter;
import net.neoforged.fml.ModList;

/**
 * Coordinates Synota's Graphics Preset UI between Sodium 0.8.13's native Config API
 * ({@link SodiumSynotaTab}, registered via {@code "sodium:config_api_user"} in
 * {@code META-INF/neoforge.mods.toml}) and the fallback {@link GraphicsPresetScreenButton}
 * on vanilla {@code VideoSettingsScreen}.
 */
public final class VideoSettingsSynotaTab {
    private static volatile boolean nativeTabRegistered = false;

    private VideoSettingsSynotaTab() {}

    public static boolean isNativeTabRegistered() {
        return nativeTabRegistered;
    }

    public static void markNativeTabRegistered() {
        nativeTabRegistered = true;
    }

    public static void register() {
        boolean hasSodium = ModList.get().isLoaded("sodium");
        boolean hasIris = ModList.get().isLoaded("iris");
        boolean hasVoxy = ModList.get().isLoaded("voxy") && VoxyConfigAdapter.isVoxyRuntimeAvailable();
        SynotaCore.LOGGER.info(
                "[Synota] Video Settings Graphics Preset UI active (Sodium={}, NativeTab={}, Iris={}, VoxyAvailable={}).",
                hasSodium, nativeTabRegistered, hasIris, hasVoxy
        );
    }
}
