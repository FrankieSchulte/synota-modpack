package com.synota.core.compat;

import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;

/**
 * Guard helper for {@link com.synota.core.mixin.SmallShipsConfigUnloadMixin}.
 *
 * <p>Small Ships ({@code smallships@2.0.2}) subscribes {@code CommonModBus.initRegisterConfigs} to
 * the base {@link ModConfigEvent} and unconditionally calls {@link ModConfig#getFullPath()}, which
 * throws {@link IllegalStateException} during {@link ModConfigEvent.Unloading} (every dedicated
 * server shutdown and singleplayer world exit) or for in-memory synced configs without a file path.
 */
public final class SmallShipsConfigGuard {
    private SmallShipsConfigGuard() {}

    public static boolean shouldSkipConfigEvent(ModConfigEvent event) {
        if (event == null || event instanceof ModConfigEvent.Unloading) {
            return true;
        }
        return !hasBackingFilePath(event.getConfig());
    }

    static boolean hasBackingFilePath(ModConfig config) {
        if (config == null || config.getLoadedConfig() == null) {
            return false;
        }
        try {
            return config.getFullPath() != null;
        } catch (IllegalStateException ignored) {
            return false;
        }
    }
}
