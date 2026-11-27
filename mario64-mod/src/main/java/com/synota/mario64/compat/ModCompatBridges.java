package com.synota.mario64.compat;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.dimension.Sm64Dimension;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;

/**
 * Pure-reflection, zero-mixin client compatibility bridges for Synota pack mods:
 *  1. Dynamic FPS: pauses unfocused frame-rate throttling while inside Mushroom Kingdom so Retro64
 *     Mario never jitters when the window loses focus, and cleanly restores the user's state on exit.
 *  2. Diorama Minimap: adds mario64_dimension:mushroom_kingdom to Diorama's in-memory mapOffDimensions
 *     so the minimap hides cleanly inside Mushroom Kingdom without conflicting with the SM64 HUD.
 *  3. Absolute AFK Cinema: syncs AFK Cinema's idle timer with Mario's exact SM64 sleep animation
 *     (ACT_START_SLEEPING / ACT_SLEEPING) so the cinematic camera kicks in right as Mario curls up to nap!
 */
public final class ModCompatBridges {
    // SM64 sleep actions from sm64-master/include/sm64.h
    private static final int ACT_START_SLEEPING = 0x0C400203;
    private static final int ACT_SLEEPING = 0x0C000204;
    private static final int ACT_WAKING_UP = 0x0C000205;
    private static final int ACT_SHIVERING = 0x0C40020B;

    // 1. Dynamic FPS silent config handles (never triggers the "Dynamic FPS Disabled" keybind banner!)
    private static boolean dynamicFpsInit = false;
    private static boolean dynamicFpsAvail = false;
    private static Object dfConfigInstance;
    private static Method dfConfigEnabled;
    private static Method dfConfigSetEnabled;
    private static Method dfOnConfigChanged;
    private static boolean weDisabledDynamicFps = false;

    // 2. Diorama Minimap handles
    private static boolean dioramaApplied = false;

    // 3. Absolute AFK Cinema handles
    private static boolean afkInit = false;
    private static boolean afkAvail = false;
    private static Method idleTouchMethod;
    private static Field idleLastInputMsField;
    private static Object cinemaControllerInstance;
    private static Method cinemaIsActiveMethod;
    private static boolean marioWasSleeping = false;

    private ModCompatBridges() {}

    /** Called every client tick inside mario64_dimension:mushroom_kingdom. */
    public static void tickInsideMushroomKingdom(boolean marioActive, int marioAction) {
        ensureDioramaHiddenInMushroomKingdom();
        updateDynamicFps(true);
        if (marioActive) {
            syncAfkCinemaWithMarioSleep(marioAction);
        }
    }

    /** Called when outside Mushroom Kingdom or disconnecting from a server/world. */
    public static void tickOutsideMushroomKingdom() {
        updateDynamicFps(false);
        marioWasSleeping = false;
    }

    // =========================================================================
    // 1. Dynamic FPS — silently pause unfocused throttle inside Mushroom Kingdom
    //    via DynamicFPSConfig.INSTANCE.setEnabled(...) without calling save() or
    //    toggleDisabled(), so ZERO "Dynamic FPS Disabled" banner ever appears!
    // =========================================================================
    private static void initDynamicFps() {
        if (dynamicFpsInit) {
            return;
        }
        dynamicFpsInit = true;
        if (!ModList.get().isLoaded("dynamic_fps")) {
            return;
        }
        try {
            Class<?> cfgCls = Class.forName("dynamic_fps.impl.config.DynamicFPSConfig");
            dfConfigInstance = cfgCls.getField("INSTANCE").get(null);
            dfConfigEnabled = cfgCls.getMethod("enabled");
            dfConfigSetEnabled = cfgCls.getMethod("setEnabled", boolean.class);
            Class<?> modCls = Class.forName("dynamic_fps.impl.DynamicFPSMod");
            dfOnConfigChanged = modCls.getMethod("onConfigChanged");
            dynamicFpsAvail = (dfConfigInstance != null);
            Mario64Mod.LOGGER.info("[mario64_dimension] Dynamic FPS silent bridge ready (zero banner, zero unfocused jitter).");
        } catch (Throwable ignored) {
        }
    }

    private static void updateDynamicFps(boolean inMushroomKingdom) {
        initDynamicFps();
        if (!dynamicFpsAvail) {
            return;
        }
        try {
            boolean currentlyEnabled = Boolean.TRUE.equals(dfConfigEnabled.invoke(dfConfigInstance));
            if (inMushroomKingdom) {
                if (currentlyEnabled) {
                    dfConfigSetEnabled.invoke(dfConfigInstance, false);
                    dfOnConfigChanged.invoke(null);
                    weDisabledDynamicFps = true;
                }
            } else if (weDisabledDynamicFps) {
                if (!currentlyEnabled) {
                    dfConfigSetEnabled.invoke(dfConfigInstance, true);
                    dfOnConfigChanged.invoke(null);
                }
                weDisabledDynamicFps = false;
            }
        } catch (Throwable ignored) {
        }
    }

    // =========================================================================
    // 2. Diorama Minimap — disable cleanly inside mario64_dimension:mushroom_kingdom
    // =========================================================================
    @SuppressWarnings("unchecked")
    private static void ensureDioramaHiddenInMushroomKingdom() {
        if (dioramaApplied) {
            return;
        }
        dioramaApplied = true;
        if (!ModList.get().isLoaded("diorama")) {
            return;
        }
        try {
            Class<?> settingsCls = Class.forName("dev.diorama.Settings");
            Method getSettings = settingsCls.getMethod("get");
            Object settings = getSettings.invoke(null);
            if (settings != null) {
                Field mapOffField = settingsCls.getField("mapOffDimensions");
                Object setObj = mapOffField.get(settings);
                if (setObj instanceof Set<?> rawSet) {
                    ((Set<String>) rawSet).add(Sm64Dimension.DIMENSION_ID.toString());
                    Mario64Mod.LOGGER.info("[mario64_dimension] Hid Diorama minimap inside mario64_dimension:mushroom_kingdom.");
                }
            }
        } catch (Throwable ignored) {
        }
    }

    // =========================================================================
    // 3. Absolute AFK Cinema — sync activation with Mario sitting down to sleep!
    // =========================================================================
    private static void initAfkCinema() {
        if (afkInit) {
            return;
        }
        afkInit = true;
        if (!ModList.get().isLoaded("absolute_afk_cinema") && !ModList.get().isLoaded("absoluteafkcinema")) {
            // Fall through to Class.forName check in case modId differs slightly
            try {
                Class.forName("de.delinked.absoluteafkcinema.client.IdleTracker");
            } catch (Throwable ignored) {
                return;
            }
        }
        try {
            Class<?> trackerCls = Class.forName("de.delinked.absoluteafkcinema.client.IdleTracker");
            idleTouchMethod = trackerCls.getMethod("touch");
            idleLastInputMsField = trackerCls.getDeclaredField("lastInputMs");
            idleLastInputMsField.setAccessible(true);

            Class<?> ctrlCls = Class.forName("de.delinked.absoluteafkcinema.client.CinemaController");
            cinemaControllerInstance = ctrlCls.getField("INSTANCE").get(null);
            cinemaIsActiveMethod = ctrlCls.getMethod("isActive");

            afkAvail = true;
            Mario64Mod.LOGGER.info("[mario64_dimension] Absolute AFK Cinema bridge active — synced to Mario's sleep animation!");
        } catch (Throwable ignored) {
        }
    }

    private static void syncAfkCinemaWithMarioSleep(int action) {
        initAfkCinema();
        if (!afkAvail) {
            return;
        }
        try {
            boolean isSleeping = (action == ACT_START_SLEEPING || action == ACT_SLEEPING);
            boolean isWakingOrShiver = (action == ACT_WAKING_UP || action == ACT_SHIVERING);
            boolean cinemaActive = Boolean.TRUE.equals(cinemaIsActiveMethod.invoke(cinemaControllerInstance));

            if (!isSleeping && !isWakingOrShiver) {
                // Keep AFK Cinema waiting while Mario is awake & standing!
                if (!cinemaActive) {
                    idleTouchMethod.invoke(null);
                }
                marioWasSleeping = false;
            } else if (isSleeping && !marioWasSleeping) {
                // Mario JUST sat down to curl up and sleep -> trigger AFK Cinema immediately!
                marioWasSleeping = true;
                if (!cinemaActive) {
                    long pastMs = System.currentTimeMillis() - 600_000L;
                    idleLastInputMsField.setLong(null, pastMs);
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
