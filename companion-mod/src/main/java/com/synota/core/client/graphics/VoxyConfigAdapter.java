package com.synota.core.client.graphics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.core.SynotaCore;
import com.synota.core.client.HardwareGraphicsPresetManager.Preset;
import com.synota.core.client.graphics.HardwareProfile.GraphicsBudget;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Voxy 0.2.16 LOD Renderer (via Roxy NeoForge Bridge) backend adapter targeting
 * {@code config/voxy-config.json} and live {@code VoxyConfig.CONFIG} runtime updates.
 *
 * <p>Enforces v4+ RAM/VRAM/CPU guardrails: caps {@code sectionRenderDistance} and
 * {@code serviceThreads} per {@link GraphicsBudget} and always keeps
 * {@code dontUseSodiumBuilderThreads = true} so Voxy never starves Sodium's chunk builders.
 */
public final class VoxyConfigAdapter implements GraphicsBackendAdapter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    @Override
    public String id() {
        return "voxy";
    }

    @Override
    public String displayName() {
        return "Voxy 0.2.16 LODs";
    }

    public static boolean isVoxyRuntimeAvailable() {
        if (!ModList.get().isLoaded("voxy") && !ModList.get().isLoaded("roxy")) {
            return false;
        }
        try {
            Class<?> voxyCommonCls = Class.forName("me.cortex.voxy.commonImpl.VoxyCommon");
            Method isAvail = voxyCommonCls.getMethod("isAvailable");
            Object result = isAvail.invoke(null);
            return Boolean.TRUE.equals(result);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public boolean isAvailable(Path gameDir) {
        return isVoxyRuntimeAvailable();
    }

    @Override
    public void applyPreset(Path gameDir, Preset preset, HardwareProfile profile, GraphicsBudget budget) {
        if (!isVoxyRuntimeAvailable()) {
            SynotaCore.LOGGER.debug("[Synota] Voxy runtime unavailable on this GPU/OS; skipping Voxy preset mutation.");
            return;
        }

        float sectionRenderDistance = budget.voxySectionRenderDistance();
        float subDivisionSize = budget.voxySubDivisionSize();
        int serviceThreads = budget.voxyServiceThreads();
        boolean useEnvironmentalFog = budget.voxyUseEnvironmentalFog();
        boolean dontUseSodiumBuilders = budget.voxyDontUseSodiumBuilderThreads();
        String ssaoMode = budget.voxySsaoMode();

        Path cfgPath = gameDir.resolve("config/voxy-config.json");
        try {
            Files.createDirectories(cfgPath.getParent());
            JsonObject root = Files.exists(cfgPath)
                    ? parseObject(Files.readString(cfgPath, StandardCharsets.UTF_8))
                    : new JsonObject();

            root.addProperty("enabled", true);
            root.addProperty("enableRendering", true);
            root.addProperty("ingestEnabled", true);
            root.addProperty("sectionRenderDistance", sectionRenderDistance);
            root.addProperty("subDivisionSize", subDivisionSize);
            root.addProperty("serviceThreads", serviceThreads);
            root.addProperty("useEnvironmentalFog", useEnvironmentalFog);
            root.addProperty("dontUseSodiumBuilderThreads", dontUseSodiumBuilders);
            root.addProperty("ssaoMode", ssaoMode);

            Files.writeString(cfgPath, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed updating voxy-config.json: {}", t.getMessage());
        }

        syncVoxyLive(sectionRenderDistance, subDivisionSize, serviceThreads, useEnvironmentalFog, dontUseSodiumBuilders, ssaoMode);
    }

    private static void syncVoxyLive(
            float sectionRenderDistance,
            float subDivisionSize,
            int serviceThreads,
            boolean useEnvironmentalFog,
            boolean dontUseSodiumBuilders,
            String ssaoMode
    ) {
        if (!isVoxyRuntimeAvailable()) return;
        try {
            Class<?> cfgCls = Class.forName("me.cortex.voxy.client.config.VoxyConfig");
            Object cfg = cfgCls.getField("CONFIG").get(null);
            if (cfg != null) {
                setBooleanField(cfgCls, cfg, "enabled", true);
                setBooleanField(cfgCls, cfg, "enableRendering", true);
                setBooleanField(cfgCls, cfg, "ingestEnabled", true);
                setFloatField(cfgCls, cfg, "sectionRenderDistance", sectionRenderDistance);
                setFloatField(cfgCls, cfg, "subDivisionSize", subDivisionSize);
                setIntField(cfgCls, cfg, "serviceThreads", serviceThreads);
                setBooleanField(cfgCls, cfg, "useEnvironmentalFog", useEnvironmentalFog);
                setBooleanField(cfgCls, cfg, "dontUseSodiumBuilderThreads", dontUseSodiumBuilders);
                applySsaoMode(cfgCls, cfg, ssaoMode);
                try {
                    cfgCls.getMethod("save").invoke(cfg);
                } catch (Throwable ignored) {
                }
            }

            Minecraft mc = Minecraft.getInstance();
            if (mc.levelRenderer != null) {
                try {
                    Method getSys = mc.levelRenderer.getClass().getMethod("voxy$getRenderSystem");
                    Object renderSystem = getSys.invoke(mc.levelRenderer);
                    if (renderSystem != null) {
                        Method setDist = renderSystem.getClass().getMethod("setRenderDistance", float.class);
                        setDist.invoke(renderSystem, sectionRenderDistance);
                    }
                } catch (Throwable ignored) {
                }
            }

            try {
                Class<?> voxyCommonCls = Class.forName("me.cortex.voxy.commonImpl.VoxyCommon");
                Object instance = voxyCommonCls.getMethod("getInstance").invoke(null);
                if (instance != null) {
                    instance.getClass().getMethod("updateDedicatedThreads", int.class).invoke(instance, serviceThreads);
                }
            } catch (Throwable ignored) {
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Live Voxy config sync skipped: {}", t.getMessage());
        }
    }

    private static void applySsaoMode(Class<?> cfgCls, Object cfg, String modeName) {
        try {
            for (Method m : cfgCls.getMethods()) {
                if ("setSSAOMode".equals(m.getName()) && m.getParameterCount() == 1) {
                    Class<?> paramType = m.getParameterTypes()[0];
                    if (paramType.isEnum()) {
                        Object[] constants = paramType.getEnumConstants();
                        if (constants != null) {
                            String target = modeName.toLowerCase(Locale.ROOT);
                            for (Object c : constants) {
                                if (((Enum<?>) c).name().toLowerCase(Locale.ROOT).equals(target)) {
                                    m.invoke(cfg, c);
                                    return;
                                }
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void setBooleanField(Class<?> cls, Object obj, String name, boolean value) {
        try {
            Field f = cls.getField(name);
            f.setBoolean(obj, value);
        } catch (Throwable ignored) {
        }
    }

    private static void setIntField(Class<?> cls, Object obj, String name, int value) {
        try {
            Field f = cls.getField(name);
            f.setInt(obj, value);
        } catch (Throwable ignored) {
        }
    }

    private static void setFloatField(Class<?> cls, Object obj, String name, float value) {
        try {
            Field f = cls.getField(name);
            if (f.getType() == float.class) {
                f.setFloat(obj, value);
            } else if (f.getType() == int.class) {
                f.setInt(obj, Math.round(value));
            }
        } catch (Throwable ignored) {
        }
    }

    private static JsonObject parseObject(String text) {
        try {
            var el = JsonParser.parseString(text);
            return el != null && el.isJsonObject() ? el.getAsJsonObject() : new JsonObject();
        } catch (Throwable ignored) {
            return new JsonObject();
        }
    }
}
