package com.synota.core.compat;

import net.neoforged.fml.event.config.ModConfigEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmallShipsConfigGuardTest {

    @Test
    void skipsNullEventAndNullConfig() {
        assertTrue(SmallShipsConfigGuard.shouldSkipConfigEvent(null));
        assertFalse(SmallShipsConfigGuard.hasBackingFilePath(null));
    }

    @Test
    void skipsUnloadingEvent() {
        ModConfigEvent.Unloading unloading = new ModConfigEvent.Unloading(null);
        assertTrue(SmallShipsConfigGuard.shouldSkipConfigEvent(unloading));
    }

    @Test
    void skipsLoadingAndReloadingWhenConfigMissing() {
        ModConfigEvent.Loading loading = new ModConfigEvent.Loading(null);
        ModConfigEvent.Reloading reloading = new ModConfigEvent.Reloading(null);
        assertTrue(SmallShipsConfigGuard.shouldSkipConfigEvent(loading));
        assertTrue(SmallShipsConfigGuard.shouldSkipConfigEvent(reloading));
    }
}
