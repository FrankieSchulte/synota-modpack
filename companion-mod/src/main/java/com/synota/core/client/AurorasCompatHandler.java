package com.synota.core.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import org.joml.Matrix4f;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Reflection-only client compatibility bridge for the Auroras mod (1.6.2) under Atmospherics.
 *
 * Why this is needed:
 * - Atmospherics' WorldRendererSkyMixin cancels LevelRenderer.renderSky at HEAD, bypassing
 *   Auroras' LevelRendererMixin.inject$renderSky whenever shaders are OFF.
 * - Auroras' AuroraRenderer.checkBiome only steps deltaBrightness by 0.0001/frame (~2.7 min fade-in).
 *
 * This handler renders Auroras cleanly at RenderLevelStageEvent.Stage.AFTER_SKY when shaders are OFF,
 * ramps deltaBrightness smoothly (+/-0.008/frame, ~2s fade-in/out), and gates temperate rare configs
 * (auroraAmountOctaves == 1) to a deterministic per-night 8% roll synced across all multiplayer clients.
 */
public final class AurorasCompatHandler {
    private static final double BRIGHTNESS_STEP = 0.008;
    private static final int TEMPERATE_RARE_NIGHT_CHANCE_PCT = 8;

    private static volatile boolean reflectionChecked = false;
    private static volatile boolean reflectionReady = false;
    private static volatile boolean loggedRenderError = false;

    private static Method areShadersEnabledMethod;
    private static Method getDataListMethod;
    private static Field allowedDimensionsField;
    private static Field allowedBiomesField;
    private static Field auroraAmountOctavesField;
    private static Object auroraRendererInstance;
    private static Field deltaBrightnessField;
    private static Method auroraRenderMethod;

    private Object lastMatchedData = null;

    @SubscribeEvent
    public void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        lastMatchedData = null;
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        if (!ModList.get().isLoaded("auroras")) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        ensureReflection();
        if (!reflectionReady) return;

        try {
            // When Iris/Oculus shaders are ON, Auroras' own inject$renderLevel renders natively
            if (Boolean.TRUE.equals(areShadersEnabledMethod.invoke(null))) {
                return;
            }

            @SuppressWarnings("unchecked")
            List<Object> dataList = (List<Object>) getDataListMethod.invoke(null, mc.level);
            if (dataList == null || dataList.isEmpty()) return;

            String dimId = mc.level.dimension().location().toString();
            Biome biome = mc.level.getBiome(mc.player.blockPosition()).value();
            ResourceLocation biomeKey = mc.level.registryAccess().registryOrThrow(Registries.BIOME).getKey(biome);
            String biomeId = biomeKey != null ? biomeKey.toString() : "";

            Object matched = findMatchingAuroraData(dataList, dimId, biomeId, mc.level);
            float partialTick = event.getPartialTick();
            boolean clearNight = mc.level.getStarBrightness(partialTick) > 0.05f
                    && mc.level.getRainLevel(partialTick) < 0.85f;

            double curBrightness = deltaBrightnessField.getDouble(auroraRendererInstance);

            if (matched != null && clearNight) {
                lastMatchedData = matched;
                double nextBrightness = Math.min(1.0, curBrightness + BRIGHTNESS_STEP);
                deltaBrightnessField.setDouble(auroraRendererInstance, nextBrightness);
                invokeRenderSafe(matched, mc, event);
            } else {
                double nextBrightness = Math.max(0.0, curBrightness - BRIGHTNESS_STEP);
                deltaBrightnessField.setDouble(auroraRendererInstance, nextBrightness);
                if (nextBrightness > 0.01 && lastMatchedData != null) {
                    invokeRenderSafe(lastMatchedData, mc, event);
                } else if (nextBrightness <= 0.01) {
                    lastMatchedData = null;
                }
            }
        } catch (Throwable t) {
            logRenderErrorOnce(t);
        }
    }

    @SuppressWarnings("unchecked")
    private static Object findMatchingAuroraData(List<Object> dataList, String dimId, String biomeId, Level level)
            throws IllegalAccessException {
        for (Object data : dataList) {
            if (data == null) continue;
            List<String> allowedDims = (List<String>) allowedDimensionsField.get(data);
            if (allowedDims == null || !allowedDims.contains(dimId)) continue;

            List<String> allowedBiomes = (List<String>) allowedBiomesField.get(data);
            boolean hasBiomeWhitelist = allowedBiomes != null && !allowedBiomes.isEmpty();
            if (hasBiomeWhitelist && !allowedBiomes.contains(biomeId)) continue;

            int octaves = auroraAmountOctavesField.getInt(data);
            if (octaves == 1 && hasBiomeWhitelist) {
                // Rare Temperate night config (overworld_temperate_rare.json): deterministic per-night 8% roll
                long day = level.getDayTime() / 24000L;
                long hash = (day * 2654435761L) ^ (day >>> 16);
                boolean rareNight = Math.floorMod(hash, 100) < TEMPERATE_RARE_NIGHT_CHANCE_PCT;
                if (!rareNight) {
                    continue;
                }
            }
            return data;
        }
        return null;
    }

    private static void invokeRenderSafe(Object auroraData, Minecraft mc, RenderLevelStageEvent event) {
        try {
            auroraRenderMethod.invoke(
                    auroraRendererInstance,
                    auroraData,
                    mc,
                    mc.level,
                    event.getPoseStack(),
                    event.getProjectionMatrix(),
                    event.getPartialTick()
            );
        } catch (Throwable t) {
            logRenderErrorOnce(t);
        } finally {
            // Guarantee clean GL state so clouds, terrain, and HUD never inherit stray aurora state
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
        }
    }

    private static void logRenderErrorOnce(Throwable t) {
        if (!loggedRenderError) {
            loggedRenderError = true;
            SynotaCore.LOGGER.warn("[Synota] AurorasCompatHandler render invocation failed (suppressing further logs): {}", t.toString());
        }
    }

    private static void ensureReflection() {
        if (reflectionChecked) return;
        synchronized (AurorasCompatHandler.class) {
            if (reflectionChecked) return;
            reflectionChecked = true;
            if (!ModList.get().isLoaded("auroras")) return;
            try {
                Class<?> helpersCls = Class.forName("auroras.util.AHelpers");
                Class<?> dataCls = Class.forName("auroras.util.AuroraData");
                Class<?> clientEventsCls = Class.forName("auroras.ClientEventHandler");
                Class<?> rendererCls = Class.forName("auroras.util.AuroraRenderer");

                areShadersEnabledMethod = helpersCls.getMethod("areShadersEnabled");
                getDataListMethod = dataCls.getMethod("getDataList", Level.class);
                allowedDimensionsField = dataCls.getField("allowedDimensions");
                allowedBiomesField = dataCls.getField("allowedBiomes");
                auroraAmountOctavesField = dataCls.getField("auroraAmountOctaves");

                Field auroraField = clientEventsCls.getField("AURORA");
                auroraRendererInstance = auroraField.get(null);
                if (auroraRendererInstance == null) {
                    SynotaCore.LOGGER.warn("[Synota] Auroras ClientEventHandler.AURORA is null.");
                    return;
                }

                deltaBrightnessField = rendererCls.getField("deltaBrightness");
                auroraRenderMethod = rendererCls.getMethod(
                        "render",
                        dataCls,
                        Minecraft.class,
                        Level.class,
                        PoseStack.class,
                        Matrix4f.class,
                        float.class
                );

                reflectionReady = true;
                SynotaCore.LOGGER.info("[Synota] Auroras AFTER_SKY compatibility renderer active (smooth fade-in + synced rare temperate nights).");
            } catch (Throwable t) {
                SynotaCore.LOGGER.warn("[Synota] Auroras reflection setup skipped: {}", t.toString());
            }
        }
    }
}
