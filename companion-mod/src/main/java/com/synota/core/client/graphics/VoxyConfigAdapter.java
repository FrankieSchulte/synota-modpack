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
 * Voxy LOD Renderer (NeoForge 1.21.1) backend adapter targeting {@code config/voxy-config.json}.
 *
 * <p>Isolated in its own adapter file so Agent 5's finalized Voxy config keys from
 * {@code docs/handoffs/from_visuals_perf_nf21.md} can be dropped in cleanly without touching
 * {@link com.synota.core.client.HardwareGraphicsPresetManager}.
 */
public final class VoxyConfigAdapter implements GraphicsBackendAdapter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    @Override
    public String id() {
        return "voxy";
    }

    @Override
    public String displayName() {
        return "Voxy LODs";
    }

    @Override
    public boolean isAvailable(Path gameDir) {
        return ModList.get().isLoaded("voxy")
                || Files.exists(gameDir.resolve("config/voxy-config.json"));
    }

    @Override
    public void applyPreset(Path gameDir, Preset preset, boolean isMacOs, boolean isAppleSilicon) {
        if (!isAvailable(gameDir)) return;

        Path cfgPath = gameDir.resolve("config/voxy-config.json");
        try {
            Files.createDirectories(cfgPath.getParent());
            JsonObject root = Files.exists(cfgPath)
                    ? parseObject(Files.readString(cfgPath, StandardCharsets.UTF_8))
                    : new JsonObject();

            int cores = Math.max(2, Runtime.getRuntime().availableProcessors());
            switch (preset) {
                case LOW -> {
                    root.addProperty("enabled", false);
                    root.addProperty("sectionRenderDistance", 8);
                    root.addProperty("serviceThreads", Math.min(2, cores / 2));
                }
                case MEDIUM -> {
                    root.addProperty("enabled", true);
                    root.addProperty("sectionRenderDistance", isAppleSilicon ? 20 : 16);
                    root.addProperty("serviceThreads", Math.max(2, Math.min(4, cores / 2)));
                }
                case HIGH -> {
                    root.addProperty("enabled", true);
                    root.addProperty("sectionRenderDistance", 32);
                    root.addProperty("serviceThreads", Math.max(3, Math.min(6, cores / 2)));
                }
            }

            Files.writeString(cfgPath, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed updating voxy-config.json: {}", t.getMessage());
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
