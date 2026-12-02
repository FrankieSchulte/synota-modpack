package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Automatically pauses Atmospherics' sky, colored star layers, comets, and horizon haze
 * in-memory while an Oculus/Iris shaderpack is active, and restores the player's exact
 * settings when shaders are turned off.
 *
 * <p>Why: Bliss Shaders completely replaces the skybox, yet Atmospherics 2.6.8.1 still runs
 * {@code atmospherics$drawColoredStarLayers()} twice per frame (normal sky + Ars Nouveau sky),
 * burning ~18% of the client render thread drawing invisible stars.
 *
 * <p>Never writes to Atmospherics' config file on disk, so player preferences stay intact.
 */
public final class AtmosphericsShaderCompatHandler {
    private static final int CHECK_INTERVAL_TICKS = 10;

    private boolean reflectionChecked = false;
    private boolean reflectionReady = false;
    private int tickCounter = 0;

    private Method isShaderPackActiveMethod;
    private Method irisGetInstanceMethod;
    private Method irisIsShaderPackInUseMethod;
    private Method getConfigMethod;
    private Field starsField;
    private Field cometsField;
    private Field hazeField;
    private Field backHazeField;
    private Field skyField;

    private boolean suppressed = false;
    private Boolean savedStarsEnabled = null;
    private Boolean savedCometsEnabled = null;
    private Boolean savedHazeEnabled = null;
    private Boolean savedBackHazeEnabled = null;
    private Boolean savedSkyEnabled = null;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (++tickCounter < CHECK_INTERVAL_TICKS) return;
        tickCounter = 0;

        if (!ModList.get().isLoaded("atmospherics")) return;
        ensureReflection();
        if (!reflectionReady) return;

        try {
            boolean shadersActive = isShaderPackActive();
            Object cfg = getConfigMethod.invoke(null);
            if (cfg == null) return;

            if (shadersActive) {
                if (!suppressed) {
                    savedStarsEnabled = getEnabledFlag(starsField.get(cfg));
                    savedCometsEnabled = getEnabledFlag(cometsField.get(cfg));
                    savedHazeEnabled = getEnabledFlag(hazeField.get(cfg));
                    savedBackHazeEnabled = getEnabledFlag(backHazeField.get(cfg));
                    savedSkyEnabled = getEnabledFlag(skyField.get(cfg));
                    suppressed = true;
                    SynotaCore.LOGGER.info(
                            "[Synota] Oculus shaders active — paused Atmospherics sky/stars/comets/haze passes to eliminate redundant CPU sky rendering."
                    );
                }
                setEnabledFlag(starsField.get(cfg), false);
                setEnabledFlag(cometsField.get(cfg), false);
                setEnabledFlag(hazeField.get(cfg), false);
                setEnabledFlag(backHazeField.get(cfg), false);
                setEnabledFlag(skyField.get(cfg), false);
            } else if (suppressed) {
                restoreSavedFlags(cfg);
                SynotaCore.LOGGER.info(
                        "[Synota] Oculus shaders inactive — restored Atmospherics sky/stars/comets/haze passes."
                );
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Atmospherics shader toggle check skipped: {}", t.toString());
        }
    }

    @SubscribeEvent
    public void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (!suppressed || !reflectionReady) return;
        try {
            Object cfg = getConfigMethod.invoke(null);
            if (cfg != null) {
                restoreSavedFlags(cfg);
            }
        } catch (Throwable ignored) {
        }
    }

    private void restoreSavedFlags(Object cfg) throws IllegalAccessException {
        if (savedStarsEnabled != null) setEnabledFlag(starsField.get(cfg), savedStarsEnabled);
        if (savedCometsEnabled != null) setEnabledFlag(cometsField.get(cfg), savedCometsEnabled);
        if (savedHazeEnabled != null) setEnabledFlag(hazeField.get(cfg), savedHazeEnabled);
        if (savedBackHazeEnabled != null) setEnabledFlag(backHazeField.get(cfg), savedBackHazeEnabled);
        if (savedSkyEnabled != null) setEnabledFlag(skyField.get(cfg), savedSkyEnabled);
        suppressed = false;
        savedStarsEnabled = null;
        savedCometsEnabled = null;
        savedHazeEnabled = null;
        savedBackHazeEnabled = null;
        savedSkyEnabled = null;
    }

    private boolean isShaderPackActive() {
        // Check Oculus/Iris API first — Atmospherics 2.6.8.1's own isShaderPackActive()
        // returns false under Oculus 1.8.0 (net.irisshaders.iris package), which previously
        // left its star/sky passes running behind Bliss Shaders.
        try {
            if (irisGetInstanceMethod != null && irisIsShaderPackInUseMethod != null) {
                Object inst = irisGetInstanceMethod.invoke(null);
                if (inst != null && Boolean.TRUE.equals(irisIsShaderPackInUseMethod.invoke(inst))) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            if (isShaderPackActiveMethod != null) {
                return Boolean.TRUE.equals(isShaderPackActiveMethod.invoke(null));
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static Boolean getEnabledFlag(Object subCfg) {
        if (subCfg == null) return null;
        try {
            Field f = subCfg.getClass().getField("enabled");
            return f.getBoolean(subCfg);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void setEnabledFlag(Object subCfg, boolean value) {
        if (subCfg == null) return;
        try {
            Field f = subCfg.getClass().getField("enabled");
            if (f.getBoolean(subCfg) != value) {
                f.setBoolean(subCfg, value);
            }
        } catch (Throwable ignored) {
        }
    }

    private void ensureReflection() {
        if (reflectionChecked) return;
        reflectionChecked = true;
        try {
            Class<?> clientCls = Class.forName("com.beash.atmospherics.AtmosphericsClient");
            Class<?> cfgCls = Class.forName("com.beash.atmospherics.config.FogConfig");
            getConfigMethod = clientCls.getMethod("getConfig");
            try {
                isShaderPackActiveMethod = clientCls.getMethod("isShaderPackActive");
            } catch (NoSuchMethodException ignored) {
                isShaderPackActiveMethod = null;
            }
            for (String irisApiName : new String[]{
                    "net.irisshaders.iris.api.v0.IrisApi",
                    "net.coderbot.iris.api.v0.IrisApi"
            }) {
                try {
                    Class<?> irisApiCls = Class.forName(irisApiName);
                    irisGetInstanceMethod = irisApiCls.getMethod("getInstance");
                    irisIsShaderPackInUseMethod = irisApiCls.getMethod("isShaderPackInUse");
                    break;
                } catch (Throwable ignored) {
                }
            }
            starsField = cfgCls.getField("stars");
            cometsField = cfgCls.getField("comets");
            hazeField = cfgCls.getField("haze");
            backHazeField = cfgCls.getField("backHaze");
            skyField = cfgCls.getField("sky");
            reflectionReady = true;
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Atmospherics shader compat reflection setup skipped: {}", t.toString());
        }
    }
}
