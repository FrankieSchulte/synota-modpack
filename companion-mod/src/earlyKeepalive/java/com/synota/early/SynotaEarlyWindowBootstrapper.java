package com.synota.early;

import net.neoforged.fml.loading.FMLConfig;
import net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Objects;

/**
 * Early {@link GraphicsBootstrapper} that promotes NeoForge's early window provider to
 * {@link SynotaEarlyWindowProvider} when using Drippy's early window or stock FML early display,
 * preserving any other user-selected custom provider untouched.
 */
public final class SynotaEarlyWindowBootstrapper implements GraphicsBootstrapper {
    private static final Logger LOGGER = LogManager.getLogger();

    @Override
    public String name() {
        return "synota_early_window_bootstrap";
    }

    @Override
    public void bootstrap(String[] arguments) {
        if (!FMLConfig.getBoolConfigValue(FMLConfig.ConfigValue.EARLY_WINDOW_CONTROL)) {
            return;
        }
        String current = FMLConfig.getConfigValue(FMLConfig.ConfigValue.EARLY_WINDOW_PROVIDER);
        if (SynotaEarlyWindowProvider.PROVIDER_NAME.equals(current)) {
            return;
        }
        if (Objects.equals(current, "drippy_early_window") || Objects.equals(current, "fmlearlywindow")) {
            FMLConfig.updateConfig(FMLConfig.ConfigValue.EARLY_WINDOW_PROVIDER, SynotaEarlyWindowProvider.PROVIDER_NAME);
            LOGGER.info("[Synota Early KeepAlive] Switched early window provider '{}' -> '{}' (wrapping Drippy with honest Windows event pumping).",
                    current, SynotaEarlyWindowProvider.PROVIDER_NAME);
        }
    }
}
