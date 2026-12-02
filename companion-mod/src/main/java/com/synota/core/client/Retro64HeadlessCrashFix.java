package com.synota.core.client;

import net.neoforged.fml.ModList;

/**
 * Cleanly guarded placeholder for Retro64 / Mario 64 headless/client crash fix.
 *
 * <p>Retro64 is intentionally skipped on the initial NeoForge 1.21.1 migration; this class
 * stays cleanly dormant unless {@code retro64} is installed in a future wave.
 */
public final class Retro64HeadlessCrashFix {
    private Retro64HeadlessCrashFix() {}

    public static void apply() {
        if (!ModList.get().isLoaded("retro64")) return;
        // Reserved for future 1.21.1 Retro64 integration.
    }
}
