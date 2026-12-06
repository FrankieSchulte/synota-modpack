package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.lang.reflect.Field;
import java.util.Set;

/**
 * Fixes two issues on the Death Screen:
 * <ol>
 *   <li>Re-binds Undertale Death Screen's client-only {@code DeferredHolder<SoundEvent>} fields
 *       ({@code HEART_SHATTER_NOISES} and {@code DETERMINATION}) to direct {@link Holder}s when
 *       connecting to a multiplayer server that does not install the client-only mod, AND provides
 *       a clean looping BGM fallback if the screen mixin still fails to start {@code determination}.</li>
 *   <li>Removes {@link DeathScreen} from TipsMod's {@code TipsAPI.DEFAULT_SCREENS} so loading-screen
 *       tips never clutter the bottom-left corner of the Undertale Death Screen.</li>
 * </ol>
 */
@EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class UndertaleDeathScreenMultiplayerFix {
    private static final String MOD_ID = "undertale_death_screen";
    private static final ResourceLocation DETERMINATION_ID =
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "determination");
    private static final String[] SOUND_FIELDS = {
            "HEART_SHATTER_NOISES",
            "DETERMINATION"
    };

    private static volatile boolean loggedRebindOnce = false;
    private static volatile boolean tipsDeathScreenRemoved = false;

    private static int deathScreenTicks = 0;
    private static SoundInstance fallbackMusic = null;

    private UndertaleDeathScreenMultiplayerFix() {}

    @EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
    public static final class ModBusEvents {
        private ModBusEvents() {}

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(UndertaleDeathScreenMultiplayerFix::removeDeathScreenFromTips);
        }
    }

    @SubscribeEvent
    public static void onClientLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        ensureSoundRegistryHoldersPresent();
        removeDeathScreenFromTips();
        stopFallbackMusic();
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        stopFallbackMusic();
    }

    public static boolean isSilencingNonDeathAudio() {
        if (!ModList.get().isLoaded(MOD_ID)) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.screen instanceof DeathScreen;
    }

    public static boolean isAllowedOnDeathScreen(SoundInstance sound) {
        if (sound == null) {
            return false;
        }
        ResourceLocation loc = sound.getLocation();
        return loc != null && MOD_ID.equals(loc.getNamespace());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getScreen() instanceof DeathScreen) {
            ensureSoundRegistryHoldersPresent();
            removeDeathScreenFromTips();
            deathScreenTicks = 0;
            // Immediately stop all currently playing music (boss themes, ambient tracks) and world audio
            // before DeathScreen starts its shatter/determination audio; SoundEngine mixin blocks any
            // boss-music tick loops from restarting while DeathScreen remains open.
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && ModList.get().isLoaded(MOD_ID)) {
                mc.getMusicManager().stopPlaying();
                mc.getSoundManager().stop();
            }
        } else {
            stopFallbackMusic();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenInitPre(ScreenEvent.Init.Pre event) {
        if (event.getScreen() instanceof DeathScreen) {
            removeDeathScreenFromTips();
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof DeathScreen)) {
            if (fallbackMusic != null || deathScreenTicks > 0) {
                deathScreenTicks = 0;
                stopFallbackMusic();
            }
            return;
        }

        if (!ModList.get().isLoaded(MOD_ID)) {
            return;
        }

        deathScreenTicks++;
        // Guarantee vanilla music manager stays stopped on tick 1 in case anything started during
        // the exact frame DeathScreen was being constructed before mc.screen was assigned.
        if (deathScreenTicks == 1) {
            mc.getMusicManager().stopPlaying();
        }
        // Only intervene as a safety fallback well after Undertale Death Screen's shatter animation
        // has finished (5s / 100 ticks), and ONLY if DeathScreenMixin already passed its BGM trigger
        // (bgmProgress == -1) without creating a BGMSoundInstance — preventing double playback.
        if (deathScreenTicks == 100) {
            tryStartFallbackMusicIfSilent(mc);
        }
    }

    private static void tryStartFallbackMusicIfSilent(Minecraft mc) {
        if (fallbackMusic != null && mc.getSoundManager().isActive(fallbackMusic)) {
            return;
        }
        try {
            if (mc.screen != null) {
                // If DeathScreenMixin already created its own BGMSoundInstance, NEVER play a second one
                Field bgmField = findDeclaredField(mc.screen.getClass(), "undertale_death_animation$bgmSoundInstance");
                if (bgmField != null) {
                    bgmField.setAccessible(true);
                    Object existing = bgmField.get(mc.screen);
                    if (existing != null) {
                        return;
                    }
                }
                // If DeathScreenMixin hasn't reached its BGM trigger point yet (bgmProgress != -1),
                // let it start its own BGM naturally so we never overlap with it.
                Field progressField = findDeclaredField(mc.screen.getClass(), "undertale_death_animation$bgmProgress");
                if (progressField != null) {
                    progressField.setAccessible(true);
                    int bgmProgress = progressField.getInt(mc.screen);
                    if (bgmProgress != -1) {
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {
            return;
        }

        try {
            mc.getMusicManager().stopPlaying();
            SoundEvent detEvent = SoundEvent.createVariableRangeEvent(DETERMINATION_ID);
            SoundInstance instance = new SimpleSoundInstance(
                    detEvent.getLocation(),
                    SoundSource.MUSIC,
                    0.55f,
                    1.0f,
                    SoundInstance.createUnseededRandom(),
                    true,
                    0,
                    SoundInstance.Attenuation.NONE,
                    0.0, 0.0, 0.0,
                    true
            );
            mc.getSoundManager().play(instance);
            fallbackMusic = instance;
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Undertale Death Screen BGM fallback skipped: {}", t.toString());
        }
    }

    private static void stopFallbackMusic() {
        SoundInstance cur = fallbackMusic;
        fallbackMusic = null;
        if (cur != null) {
            try {
                Minecraft.getInstance().getSoundManager().stop(cur);
            } catch (Throwable ignored) {
            }
        }
    }

    public static void ensureSoundRegistryHoldersPresent() {
        if (!ModList.get().isLoaded(MOD_ID)) {
            return;
        }
        try {
            Class<?> soundRegCls = Class.forName("org.rhm.undertale_death_screen.registry.SoundEventRegistry");
            Field internalHolderField = DeferredHolder.class.getDeclaredField("holder");
            internalHolderField.setAccessible(true);

            for (String fieldName : SOUND_FIELDS) {
                Field f = soundRegCls.getField(fieldName);
                Object holderObj = f.get(null);
                if (holderObj instanceof DeferredHolder<?, ?> deferred && !deferred.isBound()) {
                    ResourceLocation id = deferred.getId();
                    if (id != null) {
                        Holder<SoundEvent> direct = Holder.direct(SoundEvent.createVariableRangeEvent(id));
                        internalHolderField.set(deferred, direct);
                        if (!loggedRebindOnce) {
                            loggedRebindOnce = true;
                            SynotaCore.LOGGER.info(
                                    "[Synota] Re-bound client-only Undertale Death Screen SoundEvent holders ({}) for multiplayer playback.",
                                    id
                            );
                        }
                    }
                }
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Undertale Death Screen sound holder rebind skipped: {}", t.toString());
        }
    }

    public static void removeDeathScreenFromTips() {
        if (tipsDeathScreenRemoved || !ModList.get().isLoaded("tipsmod")) {
            return;
        }
        try {
            Class<?> apiCls = Class.forName("net.darkhax.tipsmod.common.api.TipsAPI");
            Field screensField = apiCls.getDeclaredField("DEFAULT_SCREENS");
            screensField.setAccessible(true);
            Object obj = screensField.get(null);
            if (obj instanceof Set<?> set && set.remove(DeathScreen.class)) {
                tipsDeathScreenRemoved = true;
                SynotaCore.LOGGER.info("[Synota] Removed DeathScreen from TipsMod default screens.");
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] TipsMod DeathScreen removal skipped: {}", t.toString());
        }
    }

    private static Field findDeclaredField(Class<?> cls, String name) {
        Class<?> cur = cls;
        while (cur != null && cur != Object.class) {
            try {
                return cur.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                cur = cur.getSuperclass();
            }
        }
        return null;
    }
}
