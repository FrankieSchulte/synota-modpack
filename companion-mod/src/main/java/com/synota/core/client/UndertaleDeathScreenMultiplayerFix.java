package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

import java.lang.reflect.Field;

/**
 * Prevents Undertale Death Screen (client-only mod) from crashing Forge 1.20.1 multiplayer clients
 * on death, PlayerRevive bleed-out, or rejoining while dead.
 *
 * <p>Undertale Death Screen registers two SoundEvents via Forge's DeferredRegister
 * (undertale_death_screen:heart_shatter_noises and undertale_death_screen:determination).
 * When a client connects to a multiplayer server that does not have undertale_death_screen
 * installed, Forge's server-to-client SOUND_EVENTS registry sync clears those client-only
 * RegistryObjects to null, causing DeathScreenMixin.tick() (tick 25) and render() to throw
 * NullPointerException("Registry Object not present") — and crash again immediately on rejoin.
 *
 * <p>Restoring the RegistryObject's backing SoundEvent on login (and as a safety net whenever
 * DeathScreen opens) fixes the crash completely while keeping both the Undertale death animation
 * and its audio working in multiplayer.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class UndertaleDeathScreenMultiplayerFix {
    private static final String MOD_ID = "undertale_death_screen";
    private static final String[] SOUND_FIELDS = {
            "HEART_SHATTER_NOISES",
            "DETERMINATION"
    };

    private static volatile Field registryObjectValueField = null;
    private static volatile boolean fieldLookupFailed = false;

    private UndertaleDeathScreenMultiplayerFix() {
    }

    @SubscribeEvent
    public static void onClientLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        ensureSoundRegistryObjectsPresent();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getScreen() instanceof DeathScreen) {
            ensureSoundRegistryObjectsPresent();
        }
    }

    public static void ensureSoundRegistryObjectsPresent() {
        if (fieldLookupFailed || !ModList.get().isLoaded(MOD_ID)) {
            return;
        }
        try {
            Field valueField = getRegistryObjectValueField();
            if (valueField == null) {
                return;
            }
            Class<?> soundRegCls = Class.forName("org.rhm.undertale_death_screen.registry.SoundEventRegistry");
            int restored = 0;
            for (String fieldName : SOUND_FIELDS) {
                Field f = soundRegCls.getField(fieldName);
                Object supplier = f.get(null);
                if (supplier instanceof RegistryObject<?> regObj && !regObj.isPresent()) {
                    ResourceLocation id = regObj.getId();
                    if (id != null) {
                        valueField.set(regObj, SoundEvent.createVariableRangeEvent(id));
                        restored++;
                    }
                }
            }
            if (restored > 0) {
                SynotaCore.LOGGER.info(
                        "[Synota] Restored {} client-only Undertale Death Screen SoundEvent RegistryObject(s) after multiplayer registry sync.",
                        restored
                );
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Could not guard Undertale Death Screen multiplayer sounds: {}", t.toString());
        }
    }

    private static Field getRegistryObjectValueField() {
        Field cached = registryObjectValueField;
        if (cached != null) {
            return cached;
        }
        try {
            Field f = RegistryObject.class.getDeclaredField("value");
            f.setAccessible(true);
            registryObjectValueField = f;
            return f;
        } catch (Throwable t) {
            fieldLookupFailed = true;
            SynotaCore.LOGGER.warn("[Synota] RegistryObject.value field unavailable: {}", t.toString());
            return null;
        }
    }
}
