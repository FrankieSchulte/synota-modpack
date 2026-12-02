package com.synota.core.client;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Cleanly guarded placeholder for Retro64 / Mario 64 dimension camera fix.
 *
 * <p>Retro64 is intentionally skipped on the initial NeoForge 1.21.1 migration; this handler
 * remains dormant with zero overhead unless {@code retro64} is installed in a future wave.
 */
public final class Retro64CameraFix {
    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        if (!ModList.get().isLoaded("retro64")) return;
        // Reserved for future 1.21.1 Retro64 camera integration.
    }
}
