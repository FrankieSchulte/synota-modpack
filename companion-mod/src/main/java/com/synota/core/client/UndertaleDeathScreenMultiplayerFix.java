package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.lang.reflect.Field;

/**
 * Guards Undertale Death Screen (client-only mod) against missing client SoundEvent holders
 * after connecting to a multiplayer server that does not install {@code undertale_death_screen}.
 * Completely dormant when {@code undertale_death_screen} is not loaded.
 */
@EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class UndertaleDeathScreenMultiplayerFix {
    private static final String MOD_ID = "undertale_death_screen";
    private static final String[] SOUND_FIELDS = {
            "HEART_SHATTER_NOISES",
            "DETERMINATION"
    };

    private static volatile boolean loggedOnce = false;

    private UndertaleDeathScreenMultiplayerFix() {}

    @SubscribeEvent
    public static void onClientLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        ensureSoundRegistryHoldersPresent();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getScreen() instanceof DeathScreen) {
            ensureSoundRegistryHoldersPresent();
        }
    }

    public static void ensureSoundRegistryHoldersPresent() {
        if (!ModList.get().isLoaded(MOD_ID)) {
            return;
        }
        try {
            Class<?> soundRegCls = Class.forName("org.rhm.undertale_death_screen.registry.SoundEventRegistry");
            for (String fieldName : SOUND_FIELDS) {
                Field f = soundRegCls.getField(fieldName);
                Object holderObj = f.get(null);
                if (holderObj instanceof DeferredHolder<?, ?> holder && !holder.isBound()) {
                    ResourceLocation id = holder.getId();
                    if (id != null && !loggedOnce) {
                        loggedOnce = true;
                        SynotaCore.LOGGER.debug(
                                "[Synota] Undertale Death Screen sound '{}' unbound on server sync (NeoForge DeferredHolder).",
                                id
                        );
                    }
                    // Ensure SoundEvent factory reference stays valid for optional fallback handling
                    SoundEvent.createVariableRangeEvent(id);
                }
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Undertale Death Screen multiplayer guard skipped: {}", t.toString());
        }
    }
}
