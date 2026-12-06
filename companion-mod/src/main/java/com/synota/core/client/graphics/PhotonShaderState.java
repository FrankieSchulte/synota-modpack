package com.synota.core.client.graphics;

import com.synota.core.SynotaCore;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Optional;

/**
 * Lightweight cached runtime detector for whether Iris currently has a Photon shader pack active
 * or is currently executing its shadow map pass.
 */
public final class PhotonShaderState {
    private static final long CACHE_TTL_NANOS = 500_000_000L;

    private static volatile long lastCheckNanos = 0L;
    private static volatile boolean cachedPhotonActive = false;
    private static volatile boolean irisPresentChecked = false;
    private static volatile boolean irisPresent = false;
    private static volatile boolean reflectionErrorLogged = false;

    private static volatile boolean shadowFieldChecked = false;
    private static volatile Field shadowActiveField = null;

    private PhotonShaderState() {}

    public static boolean isPhotonActive() {
        long now = System.nanoTime();
        if (now - lastCheckNanos < CACHE_TTL_NANOS) {
            return cachedPhotonActive;
        }
        lastCheckNanos = now;
        cachedPhotonActive = probePhotonActive();
        return cachedPhotonActive;
    }

    /**
     * Returns {@code true} while Iris is rendering its shadow pass ({@code ShadowRenderer.ACTIVE}).
     * Field handle is cached once so per-entity render checks cost only a single static field read.
     */
    public static boolean isIrisShadowPassActive() {
        if (!ensureIrisPresent()) {
            return false;
        }
        if (!shadowFieldChecked) {
            shadowFieldChecked = true;
            try {
                Class<?> shadowCls = Class.forName("net.irisshaders.iris.shadows.ShadowRenderer");
                Field f = shadowCls.getField("ACTIVE");
                shadowActiveField = f;
            } catch (Throwable ignored) {
                shadowActiveField = null;
            }
        }
        Field f = shadowActiveField;
        if (f == null) {
            return false;
        }
        try {
            return f.getBoolean(null);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean ensureIrisPresent() {
        if (!irisPresentChecked) {
            irisPresent = ModList.get().isLoaded("iris");
            irisPresentChecked = true;
        }
        return irisPresent;
    }

    private static boolean probePhotonActive() {
        if (!ensureIrisPresent()) {
            return false;
        }

        try {
            if (!isIrisShaderPackInUse()) {
                return false;
            }
            String packName = resolveActiveShaderPackName();
            return packName != null && packName.toLowerCase(Locale.ROOT).contains("photon");
        } catch (Throwable t) {
            if (!reflectionErrorLogged) {
                reflectionErrorLogged = true;
                SynotaCore.LOGGER.debug("[Synota] Photon shader state probe unavailable: {}", t.getMessage());
            }
            return false;
        }
    }

    private static boolean isIrisShaderPackInUse() throws Exception {
        try {
            Class<?> apiCls = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object api = apiCls.getMethod("getInstance").invoke(null);
            if (api != null) {
                Object inUse = apiCls.getMethod("isShaderPackInUse").invoke(api);
                if (inUse instanceof Boolean b) {
                    return b;
                }
            }
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
            // Fall through to IrisConfig check below
        }

        Class<?> irisCls = Class.forName("net.irisshaders.iris.Iris");
        Object cfg = irisCls.getMethod("getIrisConfig").invoke(null);
        if (cfg != null) {
            Method areEnabled = cfg.getClass().getMethod("areShadersEnabled");
            return Boolean.TRUE.equals(areEnabled.invoke(cfg));
        }
        return false;
    }

    private static String resolveActiveShaderPackName() throws Exception {
        Class<?> irisCls = Class.forName("net.irisshaders.iris.Iris");

        // Primary: Iris.getCurrentPackName() (returns live loaded pack name)
        try {
            Object current = irisCls.getMethod("getCurrentPackName").invoke(null);
            String unwrapped = unwrapPackName(current);
            if (unwrapped != null && !unwrapped.isBlank()) {
                return unwrapped;
            }
        } catch (NoSuchMethodException ignored) {
        }

        // Fallback: Iris.getIrisConfig().getShaderPackName() (Optional<String> or String)
        Object cfg = irisCls.getMethod("getIrisConfig").invoke(null);
        if (cfg != null) {
            Object configured = cfg.getClass().getMethod("getShaderPackName").invoke(cfg);
            return unwrapPackName(configured);
        }
        return null;
    }

    private static String unwrapPackName(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Optional<?> opt) {
            Object inner = opt.orElse(null);
            return inner != null ? inner.toString() : null;
        }
        return raw.toString();
    }
}
