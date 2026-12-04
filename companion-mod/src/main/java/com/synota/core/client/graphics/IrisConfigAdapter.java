package com.synota.core.client.graphics;

import com.synota.core.SynotaCore;
import com.synota.core.client.HardwareGraphicsPresetManager.Preset;
import com.synota.core.client.graphics.HardwareProfile.GraphicsBudget;
import net.minecraft.client.Minecraft;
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
 * Iris Shaders 1.8.14 (NeoForge 1.21.1) backend adapter targeting {@code config/iris.properties},
 * Bliss shader VRAM-guarded shadow/VL settings ({@code shaderpacks/Bliss-Shader-*.zip.txt}),
 * and live runtime reload via {@code net.irisshaders.iris.Iris}.
 */
public final class IrisConfigAdapter implements GraphicsBackendAdapter {
    private static final String LOW_PACK = "MakeUp-UltraFast-9.6b.zip";
    private static final String MEDIUM_PACK = "Solas-Shader-V3.9.zip";
    private static final String HIGH_PACK = "Bliss-Shader-Unstable-5609760a.zip";

    @Override
    public String id() {
        return "iris";
    }

    @Override
    public String displayName() {
        return "Iris Shaders 1.8";
    }

    @Override
    public boolean isAvailable(Path gameDir) {
        return ModList.get().isLoaded("iris")
                || Files.exists(gameDir.resolve("config/iris.properties"));
    }

    @Override
    public void applyPreset(Path gameDir, Preset preset, HardwareProfile profile, GraphicsBudget budget) {
        Path propsPath = gameDir.resolve("config/iris.properties");
        boolean enableShaders = preset != Preset.LOW;
        String chosenPack = resolveShaderPackName(gameDir, preset);
        int maxShadowDist = budget.irisMaxShadowRenderDistance();

        try {
            // Apply VRAM guardrails to Bliss & Photon shader properties before triggering Iris reload
            updateBlissVramSettings(gameDir, chosenPack, budget);
            updatePhotonVramSettings(gameDir, budget);

            Files.createDirectories(propsPath.getParent());
            List<String> lines = Files.exists(propsPath)
                    ? new ArrayList<>(Files.readAllLines(propsPath, StandardCharsets.UTF_8))
                    : new ArrayList<>();

            setProperty(lines, "enableShaders", String.valueOf(enableShaders));
            setProperty(lines, "shaderPack", chosenPack);
            setProperty(lines, "maxShadowRenderDistance", String.valueOf(maxShadowDist));
            setPropertyIfAbsent(lines, "colorSpace", "SRGB");

            Files.write(propsPath, lines, StandardCharsets.UTF_8);
            syncIrisLive(enableShaders, chosenPack, maxShadowDist);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed updating iris.properties: {}", t.getMessage());
        }
    }

    private static void updateBlissVramSettings(Path gameDir, String chosenPack, GraphicsBudget budget) {
        Path shaderDir = gameDir.resolve("shaderpacks");
        if (!Files.isDirectory(shaderDir)) return;

        String blissPackName = (chosenPack != null && chosenPack.toLowerCase(Locale.ROOT).contains("bliss"))
                ? chosenPack
                : findShaderPack(shaderDir, "bliss");
        if (blissPackName == null) return;

        Path blissProps = shaderDir.resolve(blissPackName + ".txt");
        if (!Files.exists(blissProps)) return;

        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(blissProps, StandardCharsets.UTF_8));
            setProperty(lines, "shadowMapResolution", String.valueOf(budget.blissShadowMapResolution()));
            setProperty(lines, "shadowDistance", String.format(Locale.ROOT, "%.1f", budget.blissShadowDistance()));
            setProperty(lines, "VL_SAMPLES", String.valueOf(budget.blissVlSamples()));
            setProperty(lines, "VL_RENDERING_RESOLUTION_SCALE", String.format(Locale.ROOT, "%.2f", budget.blissVlRenderScale()));
            Files.write(blissProps, lines, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Could not update Bliss VRAM properties: {}", t.getMessage());
        }
    }

    private static void updatePhotonVramSettings(Path gameDir, GraphicsBudget budget) {
        Path shaderDir = gameDir.resolve("shaderpacks");
        if (!Files.isDirectory(shaderDir)) return;

        String photonPackName = findShaderPack(shaderDir, "photon");
        if (photonPackName == null) return;

        Path photonProps = shaderDir.resolve(photonPackName + ".txt");
        if (!Files.exists(photonProps)) return;

        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(photonProps, StandardCharsets.UTF_8));
            setProperty(lines, "shadowMapResolution", String.valueOf(budget.blissShadowMapResolution()));
            setProperty(lines, "shadowDistance", String.format(Locale.ROOT, "%.1f", budget.blissShadowDistance()));
            setProperty(lines, "VL_RENDER_SCALE", String.format(Locale.ROOT, "%.2f", budget.blissVlRenderScale()));
            Files.write(photonProps, lines, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Could not update Photon VRAM properties: {}", t.getMessage());
        }
    }

    private static String resolveShaderPackName(Path gameDir, Preset preset) {
        Path shaderDir = gameDir.resolve("shaderpacks");
        return switch (preset) {
            case LOW -> {
                String makeup = findShaderPack(shaderDir, "makeup");
                yield makeup != null ? makeup : LOW_PACK;
            }
            case MEDIUM -> {
                String solas = findShaderPack(shaderDir, "solas");
                if (solas != null) yield solas;
                String makeup = findShaderPack(shaderDir, "makeup");
                yield makeup != null ? makeup : MEDIUM_PACK;
            }
            case HIGH -> {
                String bliss = findShaderPack(shaderDir, "bliss");
                if (bliss != null) yield bliss;
                String solas = findShaderPack(shaderDir, "solas");
                yield solas != null ? solas : HIGH_PACK;
            }
        };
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

    private static void syncIrisLive(boolean enableShaders, String shaderPack, int maxShadowDist) {
        if (!ModList.get().isLoaded("iris")) return;
        try {
            Class<?> irisCls = Class.forName("net.irisshaders.iris.Iris");
            Method getConfig = irisCls.getMethod("getIrisConfig");
            Object cfg = getConfig.invoke(null);
            if (cfg != null) {
                Class<?> cfgCls = cfg.getClass();
                tryInvoke(cfgCls, cfg, "setShaderPackName", new Class<?>[]{String.class}, new Object[]{shaderPack});
                tryInvoke(cfgCls, cfg, "setShadersEnabled", new Class<?>[]{boolean.class}, new Object[]{enableShaders});
                tryInvoke(cfgCls, cfg, "setMaxShadowRenderDistance", new Class<?>[]{int.class}, new Object[]{maxShadowDist});
                tryInvoke(cfgCls, cfg, "save", new Class<?>[0], new Object[0]);
            }
            Method reload = irisCls.getMethod("reload");
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> {
                try {
                    reload.invoke(null);
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("[Synota] Deferred Iris reload skipped: {}", t.getMessage());
                }
            });
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Live Iris sync skipped (applies on next reload): {}", t.getMessage());
        }
    }

    private static void tryInvoke(Class<?> cls, Object target, String name, Class<?>[] types, Object[] args) {
        try {
            cls.getMethod(name, types).invoke(target, args);
        } catch (Throwable ignored) {
        }
    }
}
