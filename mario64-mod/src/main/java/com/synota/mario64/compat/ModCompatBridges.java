package com.synota.mario64.compat;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.dimension.Sm64Dimension;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Pure-reflection, zero-mixin client compatibility bridges for Synota pack mods:
 *  1. Dynamic FPS: pauses unfocused frame-rate throttling while inside Mushroom Kingdom so Retro64
 *     Mario never jitters when the window loses focus, and cleanly restores the user's state on exit.
 *  2. Diorama Minimap: adds mario64_dimension:mushroom_kingdom to Diorama's in-memory mapOffDimensions
 *     so the minimap hides cleanly inside Mushroom Kingdom without conflicting with the SM64 HUD.
 *  3. Absolute AFK Cinema: syncs AFK Cinema's idle timer with Mario's exact SM64 sleep animation
 *     (ACT_START_SLEEPING / ACT_SLEEPING) so the cinematic camera kicks in right as Mario curls up to nap!
 *  4. Jade HUD: hides block/entity tooltips in-memory inside Mushroom Kingdom and restores cleanly on exit!
 *  5. Distant Horizons: pauses LOD chunk rendering in-memory inside Mushroom Kingdom (never saves to config)
 *     and restores cleanly on exit!
 *  6. CinematicZoom & Epic Fight: suppresses zoom / combat / dodge / guard / lock-on keybinds inside MK!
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

    // 4. Jade HUD tooltip handles
    private static boolean jadeInit = false;
    private static boolean jadeAvail = false;
    private static Object jadeConfigObj;
    private static Method jadeConfigGetMethod;
    private static Method jadeGetGeneralMethod;
    private static Method jadeShouldDisplayMethod;
    private static Method jadeSetDisplayMethod;
    private static boolean weDisabledJade = false;

    // 5. Distant Horizons LOD rendering handles (in-memory only, zero config file writes!)
    private static boolean dhInit = false;
    private static boolean dhAvail = false;
    private static Object dhQuickEnableEntry;
    private static Method dhEntryGetMethod;
    private static Method dhEntrySetMethod;
    private static boolean weDisabledDh = false;

    // 6. Conflicting keybinds (CinematicZoom + Epic Fight) suppressed inside Mushroom Kingdom
    private static boolean keysInit = false;
    private static final List<KeyMapping> SUPPRESSED_KEYS = new ArrayList<>();

    private ModCompatBridges() {}

    /** Called at HIGHEST priority in ClientTickEvent (PRE) inside Mushroom Kingdom to eat conflicting keys first! */
    public static void suppressConflictingModKeys() {
        initConflictingKeys();
        for (KeyMapping km : SUPPRESSED_KEYS) {
            if (km == null) {
                continue;
            }
            km.setDown(false);
            while (km.consumeClick()) {
                // Drain queued presses so CinematicZoom & Epic Fight stay completely quiet in SM64!
            }
        }
    }

    /** Called every client tick inside mario64_dimension:mushroom_kingdom. */
    public static void tickInsideMushroomKingdom(boolean marioActive, int marioAction) {
        ensureDioramaHiddenInMushroomKingdom();
        updateDynamicFps(true);
        updateJade(true);
        updateDistantHorizons(true);
        suppressConflictingModKeys();
        if (marioActive) {
            syncAfkCinemaWithMarioSleep(marioAction);
        }
    }

    /** Called when outside Mushroom Kingdom or disconnecting from a server/world. */
    public static void tickOutsideMushroomKingdom() {
        updateDynamicFps(false);
        updateJade(false);
        updateDistantHorizons(false);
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

    // =========================================================================
    // 4. Jade HUD — silently hide block/entity tooltips inside Mushroom Kingdom
    // =========================================================================
    private static void initJade() {
        if (jadeInit) {
            return;
        }
        jadeInit = true;
        if (!ModList.get().isLoaded("jade")) {
            return;
        }
        try {
            Class<?> jadeCls = Class.forName("snownee.jade.Jade");
            jadeConfigObj = jadeCls.getField("CONFIG").get(null);
            if (jadeConfigObj == null) {
                return;
            }
            jadeConfigGetMethod = jadeConfigObj.getClass().getMethod("get");
            Object wailaCfg = jadeConfigGetMethod.invoke(jadeConfigObj);
            if (wailaCfg == null) {
                return;
            }
            jadeGetGeneralMethod = wailaCfg.getClass().getMethod("getGeneral");
            Object general = jadeGetGeneralMethod.invoke(wailaCfg);
            if (general == null) {
                return;
            }
            jadeShouldDisplayMethod = general.getClass().getMethod("shouldDisplayTooltip");
            jadeSetDisplayMethod = general.getClass().getMethod("setDisplayTooltip", boolean.class);
            jadeAvail = true;
            Mario64Mod.LOGGER.info("[mario64_dimension] Jade HUD bridge ready (hides tooltips inside Mushroom Kingdom).");
        } catch (Throwable ignored) {
        }
    }

    private static void updateJade(boolean inMushroomKingdom) {
        initJade();
        if (!jadeAvail) {
            return;
        }
        try {
            Object wailaCfg = jadeConfigGetMethod.invoke(jadeConfigObj);
            if (wailaCfg == null) {
                return;
            }
            Object general = jadeGetGeneralMethod.invoke(wailaCfg);
            if (general == null) {
                return;
            }
            boolean showing = Boolean.TRUE.equals(jadeShouldDisplayMethod.invoke(general));
            if (inMushroomKingdom) {
                if (showing) {
                    jadeSetDisplayMethod.invoke(general, false);
                    weDisabledJade = true;
                }
            } else if (weDisabledJade) {
                if (!showing) {
                    jadeSetDisplayMethod.invoke(general, true);
                }
                weDisabledJade = false;
            }
        } catch (Throwable ignored) {
        }
    }

    // =========================================================================
    // 5. Distant Horizons — pause LOD rendering in-memory inside Mushroom Kingdom
    //    (NEVER calls save(), so pack/config/** stays 100% untouched!)
    // =========================================================================
    private static void initDistantHorizons() {
        if (dhInit) {
            return;
        }
        dhInit = true;
        if (!ModList.get().isLoaded("distanthorizons")) {
            return;
        }
        try {
            Class<?> clientCfgCls = Class.forName("com.seibel.distanthorizons.core.config.Config$Client");
            dhQuickEnableEntry = clientCfgCls.getField("quickEnableRendering").get(null);
            if (dhQuickEnableEntry == null) {
                return;
            }
            dhEntryGetMethod = dhQuickEnableEntry.getClass().getMethod("get");
            dhEntrySetMethod = dhQuickEnableEntry.getClass().getMethod("set", Object.class);
            dhAvail = true;
            Mario64Mod.LOGGER.info("[mario64_dimension] Distant Horizons bridge ready (in-memory LOD pause inside Mushroom Kingdom).");
        } catch (Throwable ignored) {
        }
    }

    private static void updateDistantHorizons(boolean inMushroomKingdom) {
        initDistantHorizons();
        if (!dhAvail) {
            return;
        }
        try {
            boolean enabled = Boolean.TRUE.equals(dhEntryGetMethod.invoke(dhQuickEnableEntry));
            if (inMushroomKingdom) {
                if (enabled) {
                    dhEntrySetMethod.invoke(dhQuickEnableEntry, Boolean.FALSE);
                    weDisabledDh = true;
                }
            } else if (weDisabledDh) {
                if (!enabled) {
                    dhEntrySetMethod.invoke(dhQuickEnableEntry, Boolean.TRUE);
                }
                weDisabledDh = false;
            }
        } catch (Throwable ignored) {
        }
    }

    // =========================================================================
    // 6. CinematicZoom & Epic Fight — suppress conflicting keybinds inside MK
    // =========================================================================
    private static void initConflictingKeys() {
        if (keysInit) {
            return;
        }
        keysInit = true;
        // CinematicZoom ZOOM_KEY
        try {
            Class<?> czCls = Class.forName("com.kubepixel.cinematiczoom.CinematicZoomNEO1211Client");
            Object obj = czCls.getField("ZOOM_KEY").get(null);
            if (obj instanceof KeyMapping km) {
                SUPPRESSED_KEYS.add(km);
            }
        } catch (Throwable ignored) {
        }
        // Epic Fight combat/dodge/guard/lock-on keys
        try {
            Class<?> efCls = Class.forName("yesman.epicfight.client.input.EpicFightKeyMappings");
            String[] fields = new String[]{
                    "DODGE", "GUARD", "SWITCH_MODE",
                    "WEAPON_INNATE_SKILL", "MOVER_SKILL", "LOCK_ON"
            };
            for (String f : fields) {
                try {
                    Object obj = efCls.getField(f).get(null);
                    if (obj instanceof KeyMapping km) {
                        SUPPRESSED_KEYS.add(km);
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
