package com.synota.core.client.graphics;

import com.synota.core.SynotaCore;
import com.synota.core.client.HardwareGraphicsPresetManager.Preset;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Iris Shaders (NeoForge 1.21.1) backend adapter targeting {@code config/iris.properties}
 * and live runtime reload via {@code net.irisshaders.iris.Iris}.
 *
 * <ul>
 *   <li>LOW: Shaders disabled ({@code enableShaders=false})</li>
 *   <li>MEDIUM: Lightweight shaderpack (auto-detects MakeUp-UltraFast or Bliss in {@code shaderpacks/})</li>
 *   <li>HIGH: Full Bliss Shaders (auto-detects {@code Bliss*.zip} in {@code shaderpacks/})</li>
 * </ul>
 */
public final class IrisConfigAdapter implements GraphicsBackendAdapter {
    private static final String DEFAULT_HIGH_PACK = "Bliss_v2.1.1_(Chocapic13_Shaders_edit).zip";
    private static final String DEFAULT_MEDIUM_PACK = "MakeUp-UltraFast-9.4a.zip";

    @Override
    public String id() {
        return "iris";
    }

    @Override
    public String displayName() {
        return "Iris Shaders";
    }

    @Override
    public boolean isAvailable(Path gameDir) {
        return ModList.get().isLoaded("iris")
                || Files.exists(gameDir.resolve("config/iris.properties"));
    }

    @Override
    public void applyPreset(Path gameDir, Preset preset, boolean isMacOs, boolean isAppleSilicon) {
        Path propsPath = gameDir.resolve("config/iris.properties");
        boolean enableShaders = preset != Preset.LOW;
        String chosenPack = resolveShaderPackName(gameDir, preset);

        try {
            Files.createDirectories(propsPath.getParent());
            List<String> lines = Files.exists(propsPath)
                    ? new ArrayList<>(Files.readAllLines(propsPath, StandardCharsets.UTF_8))
                    : new ArrayList<>();

            setProperty(lines, "enableShaders", String.valueOf(enableShaders));
            if (chosenPack != null && !chosenPack.isEmpty()) {
                setProperty(lines, "shaderPack", chosenPack);
            }
            // Keep Iris update nag quiet cleanly
            setPropertyIfAbsent(lines, "disableUpdateMessage", "true");

            Files.write(propsPath, lines, StandardCharsets.UTF_8);
            reloadIrisLive();
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed updating iris.properties: {}", t.getMessage());
        }
    }

    private static String resolveShaderPackName(Path gameDir, Preset preset) {
        Path shaderDir = gameDir.resolve("shaderpacks");
        if (preset == Preset.LOW) {
            return null;
        }
        String bliss = findShaderPack(shaderDir, "bliss");
        String makeup = findShaderPack(shaderDir, "makeup");
        if (preset == Preset.HIGH) {
            return bliss != null ? bliss : (makeup != null ? makeup : DEFAULT_HIGH_PACK);
        }
        // MEDIUM prefers lightweight MakeUp if installed, otherwise falls back to Bliss
        return makeup != null ? makeup : (bliss != null ? bliss : DEFAULT_MEDIUM_PACK);
    }

    private static String findShaderPack(Path shaderDir, String needleLower) {
        if (!Files.isDirectory(shaderDir)) return null;
        try (Stream<Path> stream = Files.list(shaderDir)) {
            return stream
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.toLowerCase(Locale.ROOT).contains(needleLower)
                            && (name.endsWith(".zip") || !name.contains(".")))
                    .sorted()
                    .findFirst()
                    .orElse(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void setProperty(List<String> lines, String key, String value) {
        String prefix = key + "=";
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(prefix)) {
                lines.set(i, prefix + value);
                return;
            }
        }
        lines.add(prefix + value);
    }

    private static void setPropertyIfAbsent(List<String> lines, String key, String value) {
        String prefix = key + "=";
        for (String line : lines) {
            if (line.startsWith(prefix)) return;
        }
        lines.add(prefix + value);
    }

    private static void reloadIrisLive() {
        if (!ModList.get().isLoaded("iris")) return;
        try {
            Class<?> irisCls = Class.forName("net.irisshaders.iris.Iris");
            try {
                Method getConfig = irisCls.getMethod("getIrisConfig");
                Object cfg = getConfig.invoke(null);
                if (cfg != null) {
                    cfg.getClass().getMethod("load").invoke(cfg);
                }
            } catch (Throwable ignored) {
            }
            Method reload = irisCls.getMethod("reload");
            reload.invoke(null);
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Live Iris reload skipped (applies on next reload): {}", t.getMessage());
        }
    }
}
