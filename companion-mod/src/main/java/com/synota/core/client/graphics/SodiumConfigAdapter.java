package com.synota.core.client.graphics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.core.SynotaCore;
import com.synota.core.client.HardwareGraphicsPresetManager.Preset;
import net.neoforged.fml.ModList;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Sodium 0.8.13 (NeoForge 1.21.1) backend adapter targeting {@code config/sodium-options.json}.
 * Preserves all user/pack keys and never touches {@code config/sodium-mixins.properties}.
 */
public final class SodiumConfigAdapter implements GraphicsBackendAdapter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    @Override
    public String id() {
        return "sodium";
    }

    @Override
    public String displayName() {
        return "Sodium 0.8";
    }

    @Override
    public boolean isAvailable(Path gameDir) {
        return ModList.get().isLoaded("sodium")
                || Files.exists(gameDir.resolve("config/sodium-options.json"));
    }

    @Override
    public void applyPreset(Path gameDir, Preset preset, boolean isMacOs, boolean isAppleSilicon) {
        Path cfgPath = gameDir.resolve("config/sodium-options.json");
        try {
            Files.createDirectories(cfgPath.getParent());
            JsonObject root = Files.exists(cfgPath)
                    ? parseObject(Files.readString(cfgPath, StandardCharsets.UTF_8))
                    : new JsonObject();

            JsonObject quality = getOrCreateObj(root, "quality");
            JsonObject performance = getOrCreateObj(root, "performance");
            JsonObject advanced = getOrCreateObj(root, "advanced");

            // Core Sodium 0.8 performance guards
            performance.addProperty("use_fog_occlusion", true);
            performance.addProperty("use_block_face_culling", true);
            performance.addProperty("use_entity_culling", true);
            performance.addProperty("animate_only_visible_textures", true);
            performance.addProperty("always_defer_chunk_updates_v2", true);

            // Staging buffers: OFF on LOW and always OFF on macOS (OpenGL 4.1 driver stability)
            boolean useStagingBuffers = preset != Preset.LOW && !isMacOs;
            advanced.addProperty("use_advanced_staging_buffers", useStagingBuffers);
            advanced.addProperty("enable_memory_tracing", false);

            switch (preset) {
                case LOW -> {
                    quality.addProperty("weather_quality", "FAST");
                    quality.addProperty("leaves_quality", "FAST");
                    quality.addProperty("enable_vignette", false);
                }
                case MEDIUM -> {
                    quality.addProperty("weather_quality", "DEFAULT");
                    quality.addProperty("leaves_quality", "DEFAULT");
                    quality.addProperty("enable_vignette", true);
                }
                case HIGH -> {
                    quality.addProperty("weather_quality", "FANCY");
                    quality.addProperty("leaves_quality", "FANCY");
                    quality.addProperty("enable_vignette", true);
                }
            }

            if (isMacOs) {
                advanced.addProperty("cpu_render_ahead_limit", isAppleSilicon ? 3 : 2);
            }

            Files.writeString(cfgPath, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed updating sodium-options.json: {}", t.getMessage());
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

    private static JsonObject getOrCreateObj(JsonObject parent, String key) {
        if (parent.has(key) && parent.get(key).isJsonObject()) {
            return parent.getAsJsonObject(key);
        }
        JsonObject child = new JsonObject();
        parent.add(key, child);
        return child;
    }
}
