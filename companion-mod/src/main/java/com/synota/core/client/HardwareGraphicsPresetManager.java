package com.synota.core.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.core.SynotaCore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hardware-aware client graphics preset manager for ScrubNub Synota's Suite.
 *
 * Detects the player's GPU (via OpenGL GL_RENDERER), CPU thread count, and JVM heap
 * on first launch to automatically choose LOW / MEDIUM / HIGH settings across:
 *   - Oculus shaders (OFF / MakeUp Ultra Fast / Bliss v2.1.2)
 *   - Distant Horizons (radius, quality, threads, DH fog, generic rendering)
 *   - Embeddium (advanced staging buffers, macOS-safe)
 *   - Particular (ambient particle density)
 *
 * Persists state to config/synota-graphics-preset.json so manual tweaks are never
 * overwritten on subsequent launches, while letting players cycle tiers anytime via
 * the Video Settings screen button.
 */
public final class HardwareGraphicsPresetManager {
    public enum Preset {
        LOW("Low", ChatFormatting.YELLOW,
                false, "MakeUp-UltraFast-9.6a.zip",
                96, "LOW", "LOW", 2, true, false,
                false, false),
        MEDIUM("Medium", ChatFormatting.AQUA,
                true, "MakeUp-UltraFast-9.6a.zip",
                128, "MEDIUM", "MEDIUM", 3, false, true,
                true, true),
        HIGH("High", ChatFormatting.GREEN,
                true, "Bliss_v2.1.2_(Chocapic13_Shaders_edit).zip",
                144, "MEDIUM", "MEDIUM", 4, false, true,
                true, true);

        public final String displayName;
        public final ChatFormatting color;
        public final boolean enableShaders;
        public final String shaderPack;
        public final int dhRadius;
        public final String dhHorizontalQuality;
        public final String dhVerticalQuality;
        public final int dhThreads;
        public final boolean dhFog;
        public final boolean dhGenericRendering;
        public final boolean embeddiumStagingBuffers;
        public final boolean particularExtraEffects;

        Preset(String displayName, ChatFormatting color,
               boolean enableShaders, String shaderPack,
               int dhRadius, String dhHorizontalQuality, String dhVerticalQuality,
               int dhThreads, boolean dhFog, boolean dhGenericRendering,
               boolean embeddiumStagingBuffers, boolean particularExtraEffects) {
            this.displayName = displayName;
            this.color = color;
            this.enableShaders = enableShaders;
            this.shaderPack = shaderPack;
            this.dhRadius = dhRadius;
            this.dhHorizontalQuality = dhHorizontalQuality;
            this.dhVerticalQuality = dhVerticalQuality;
            this.dhThreads = dhThreads;
            this.dhFog = dhFog;
            this.dhGenericRendering = dhGenericRendering;
            this.embeddiumStagingBuffers = embeddiumStagingBuffers;
            this.particularExtraEffects = particularExtraEffects;
        }

        public Preset next() {
            return switch (this) {
                case LOW -> MEDIUM;
                case MEDIUM -> HIGH;
                case HIGH -> LOW;
            };
        }

        public static Preset fromName(String raw) {
            if (raw == null) return HIGH;
            for (Preset p : values()) {
                if (p.name().equalsIgnoreCase(raw.trim())) return p;
            }
            return HIGH;
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String MARKER_FILENAME = "synota-graphics-preset.json";

    private static volatile boolean firstLaunchChecked = false;
    private static volatile Preset currentPreset = Preset.HIGH;
    private static volatile Preset detectedPreset = Preset.HIGH;
    private static volatile String detectedGpu = "Unknown GPU";
    private static volatile int detectedThreads = 0;
    private static volatile long detectedHeapMb = 0;

    private HardwareGraphicsPresetManager() {}

    public static Preset getCurrentPreset() {
        ensureLoaded();
        return currentPreset;
    }

    public static Preset getDetectedPreset() {
        ensureLoaded();
        return detectedPreset;
    }

    public static String getDetectedGpu() {
        ensureLoaded();
        return detectedGpu;
    }

    /**
     * Called once on TitleScreen init (when OpenGL is guaranteed active).
     * If no marker exists yet, classifies hardware and auto-applies the right preset.
     */
    public static void runFirstLaunchAutoTuneIfNeeded() {
        if (firstLaunchChecked) return;
        firstLaunchChecked = true;

        ensureCurseForgeProfileIcon();
        detectHardware();
        Path markerPath = getConfigDir().resolve(MARKER_FILENAME);

        if (Files.exists(markerPath)) {
            loadMarker(markerPath);
            SynotaSettingsMigration.runLiveOptionsSyncIfPending();
            SynotaCore.LOGGER.info("[Synota] Graphics preset loaded: {} (GPU: {}, recommended: {})",
                    currentPreset.displayName, detectedGpu, detectedPreset.displayName);
            return;
        }

        // First launch on this instance: auto-select tier for this machine
        currentPreset = detectedPreset;
        saveMarker(markerPath, true);
        SynotaCore.LOGGER.info("[Synota] First-launch hardware auto-tune: GPU='{}', threads={}, heap={}MB -> {} preset",
                detectedGpu, detectedThreads, detectedHeapMb, detectedPreset.displayName);

        // Pack ships with HIGH defaults; apply immediately if machine is LOW or MEDIUM (or macOS staging buffer fix)
        boolean isMac = isMacOs();
        if (detectedPreset != Preset.HIGH || isMac) {
            applyPreset(detectedPreset, false);
        }
        SynotaSettingsMigration.runLiveOptionsSyncIfPending();

        showToast(
                Component.literal("Synota Graphics: " + detectedPreset.displayName),
                Component.literal("Auto-tuned for " + shortenGpuName(detectedGpu))
        );
    }

    /**
     * User-initiated preset change from the Video Settings screen button.
     */
    public static Preset cyclePreset() {
        ensureLoaded();
        Preset next = currentPreset.next();
        applyPreset(next, true);
        return next;
    }

    public static void applyPreset(Preset preset, boolean userTriggered) {
        detectHardware();
        currentPreset = preset;
        saveMarker(getConfigDir().resolve(MARKER_FILENAME), !userTriggered);

        Path cfgDir = getConfigDir();
        updateOculusConfig(cfgDir.resolve("oculus.properties"), preset);
        updateDistantHorizonsConfig(cfgDir.resolve("DistantHorizons.toml"), preset);
        updateEmbeddiumConfig(cfgDir.resolve("embeddium-options.json"), preset);
        updateParticularConfig(cfgDir.resolve("particular-common.toml"), preset);

        // Live-reload DH & Oculus so players see the change immediately without restarting
        applyDistantHorizonsLive(preset);
        Minecraft mc = Minecraft.getInstance();
        if (userTriggered && mc != null) {
            // Defer shader pipeline reload until Embeddium's applyChanges() click handler returns cleanly
            mc.execute(() -> applyOculusLive(preset));
        } else {
            applyOculusLive(preset);
        }

        SynotaCore.LOGGER.info("[Synota] Applied graphics preset: {} (userTriggered={})",
                preset.displayName, userTriggered);

        if (userTriggered) {
            String subtitle = switch (preset) {
                case LOW -> "Shaders OFF · DH 96 (Low)";
                case MEDIUM -> "MakeUp Ultra Fast · DH 128 (Med)";
                case HIGH -> "Bliss Shaders · DH 144 (Med)";
            };
            showToast(
                    Component.literal("Synota Graphics: " + preset.displayName),
                    Component.literal(subtitle)
            );
        }
    }

    private static void ensureLoaded() {
        if (!firstLaunchChecked) {
            detectHardware();
            Path markerPath = getConfigDir().resolve(MARKER_FILENAME);
            if (Files.exists(markerPath)) {
                loadMarker(markerPath);
            } else {
                currentPreset = detectedPreset;
            }
        }
    }

    private static void detectHardware() {
        if (detectedThreads <= 0) {
            detectedThreads = Math.max(1, Runtime.getRuntime().availableProcessors());
        }
        if (detectedHeapMb <= 0) {
            detectedHeapMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L);
        }
        if ("Unknown GPU".equals(detectedGpu)) {
            try {
                String renderer = GL11.glGetString(GL11.GL_RENDERER);
                if (renderer != null && !renderer.isBlank()) {
                    detectedGpu = renderer.trim();
                }
            } catch (Throwable ignored) {
                // GL context not ready yet
            }
        }
        detectedPreset = classifyHardware(detectedGpu, detectedThreads, detectedHeapMb);
    }

    /**
     * Classifies GPU + CPU + JVM heap into LOW / MEDIUM / HIGH.
     */
    static Preset classifyHardware(String gpuRaw, int threads, long heapMb) {
        String gpu = gpuRaw == null ? "" : gpuRaw.toLowerCase(Locale.ROOT);

        // Hard floor on JVM RAM or CPU cores
        if (heapMb > 0 && heapMb < 5200) {
            return Preset.LOW;
        }
        if (threads < 4) {
            return Preset.LOW;
        }

        // Software / integrated GPUs -> LOW
        if (gpu.contains("llvmpipe") || gpu.contains("swiftshader") || gpu.contains("microsoft basic")
                || gpu.contains("intel") && !gpu.contains("arc")
                || gpu.contains("radeon(tm) graphics") || gpu.contains("vega ")
                || gpu.contains("radeon 610m") || gpu.contains("radeon 660m") || gpu.contains("radeon 680m")
                || gpu.contains("radeon 740m") || gpu.contains("radeon 760m") || gpu.contains("radeon 780m")) {
            return Preset.LOW;
        }

        // Apple Silicon
        if (gpu.contains("apple")) {
            if (gpu.contains("max") || gpu.contains("ultra")) {
                return (threads >= 10 && heapMb >= 7000) ? Preset.HIGH : Preset.MEDIUM;
            }
            if (gpu.contains("pro")) {
                return Preset.MEDIUM;
            }
            // Base M1/M2/M3/M4 Air/MacBook -> LOW (Bliss + DH 256 is heavy on base Apple GPU over OpenGL)
            return Preset.LOW;
        }

        // NVIDIA RTX / GTX
        Matcher rtx = Pattern.compile("rtx\\s*([2-9]\\d{3})").matcher(gpu);
        if (rtx.find()) {
            int model = Integer.parseInt(rtx.group(1));
            int tier = model % 100; // 50, 60, 70, 80, 90
            boolean isLaptop = gpu.contains("laptop") || gpu.contains("max-q");
            if (model >= 3070 && tier >= 70 && (!isLaptop || model >= 4080)) {
                return (threads >= 8 && heapMb >= 6500) ? Preset.HIGH : Preset.MEDIUM;
            }
            if (model >= 2060 && tier >= 60) {
                return Preset.MEDIUM;
            }
            return Preset.LOW; // RTX 2050 / 3050 / 4050
        }

        Matcher gtx = Pattern.compile("gtx\\s*(\\d{3,4})").matcher(gpu);
        if (gtx.find()) {
            int model = Integer.parseInt(gtx.group(1));
            if (model >= 1070 && model != 1650) {
                return Preset.MEDIUM;
            }
            return Preset.LOW;
        }

        // AMD Radeon RX
        Matcher rx = Pattern.compile("rx\\s*([5-9]\\d{3})").matcher(gpu);
        if (rx.find()) {
            int model = Integer.parseInt(rx.group(1));
            int tier = (model % 1000) / 100; // 5, 6, 7, 8, 9
            if ((model >= 6800 && tier >= 8) || (model >= 7800 && tier >= 8) || model >= 9070) {
                return (threads >= 8 && heapMb >= 6500) ? Preset.HIGH : Preset.MEDIUM;
            }
            if (model >= 6600 || (model >= 5700 && model < 6000)) {
                return Preset.MEDIUM;
            }
            return Preset.LOW;
        }

        // Intel Arc discrete
        if (gpu.contains("arc")) {
            if (gpu.contains("a770") || gpu.contains("b580") || gpu.contains("b570")) {
                return (threads >= 8 && heapMb >= 6500) ? Preset.HIGH : Preset.MEDIUM;
            }
            return Preset.MEDIUM;
        }

        // Fallback by CPU + RAM if GPU string is unrecognized
        if (threads >= 12 && heapMb >= 7500) {
            return Preset.HIGH;
        }
        if (threads >= 6 && heapMb >= 5500) {
            return Preset.MEDIUM;
        }
        return Preset.LOW;
    }

    private static void updateOculusConfig(Path path, Preset preset) {
        try {
            String content = Files.exists(path)
                    ? Files.readString(path, StandardCharsets.UTF_8)
                    : "colorSpace=SRGB\ndisableUpdateMessage=false\nenableDebugOptions=false\nmaxShadowRenderDistance=8\n";
            content = upsertProperty(content, "shaderPack", preset.shaderPack);
            content = upsertProperty(content, "enableShaders", Boolean.toString(preset.enableShaders));
            content = upsertProperty(content, "maxShadowRenderDistance", "8");
            Files.createDirectories(path.getParent());
            Files.writeString(path, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            SynotaCore.LOGGER.warn("[Synota] Failed updating oculus.properties: {}", e.getMessage());
        }
    }

    private static void updateDistantHorizonsConfig(Path path, Preset preset) {
        if (!Files.exists(path)) return;
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            content = replaceTomlValue(content, "numberOfThreads", Integer.toString(preset.dhThreads));
            content = replaceTomlValue(content, "lodChunkRenderDistanceRadius", Integer.toString(preset.dhRadius));
            content = replaceTomlValue(content, "horizontalQuality", "\"" + preset.dhHorizontalQuality + "\"");
            content = replaceTomlValue(content, "verticalQuality", "\"" + preset.dhVerticalQuality + "\"");
            content = replaceTomlValue(content, "enableDhFog", Boolean.toString(preset.dhFog));
            content = replaceTomlValue(content, "enableGenericRendering", Boolean.toString(preset.dhGenericRendering));
            Files.writeString(path, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            SynotaCore.LOGGER.warn("[Synota] Failed updating DistantHorizons.toml: {}", e.getMessage());
        }
    }

    private static void updateEmbeddiumConfig(Path path, Preset preset) {
        if (!Files.exists(path)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject advanced = root.has("advanced") && root.get("advanced").isJsonObject()
                    ? root.getAsJsonObject("advanced")
                    : new JsonObject();
            // Always keep false on macOS to avoid OpenGL 4.1 staging-buffer incompatibilities
            boolean staging = preset.embeddiumStagingBuffers && !isMacOs();
            advanced.addProperty("use_advanced_staging_buffers", staging);
            root.add("advanced", advanced);
            Files.writeString(path, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable e) {
            SynotaCore.LOGGER.warn("[Synota] Failed updating embeddium-options.json: {}", e.getMessage());
        }
    }

    private static void updateParticularConfig(Path path, Preset preset) {
        if (!Files.exists(path)) return;
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            String val = Boolean.toString(preset.particularExtraEffects);
            content = replaceTomlValue(content, "fireflies", val);
            content = replaceTomlValue(content, "fallingLeaves", val);
            content = replaceTomlValue(content, "rainRipples", val);
            content = replaceTomlValue(content, "cascadeMist", val);
            content = replaceTomlValue(content, "footstepDust", val);
            Files.writeString(path, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            SynotaCore.LOGGER.warn("[Synota] Failed updating particular-common.toml: {}", e.getMessage());
        }
    }

    private static void applyOculusLive(Preset preset) {
        String[] irisClasses = {"net.irisshaders.iris.Iris", "net.coderbot.iris.Iris"};
        for (String clsName : irisClasses) {
            try {
                Class<?> irisCls = Class.forName(clsName);
                Object irisCfg = irisCls.getMethod("getIrisConfig").invoke(null);
                if (irisCfg != null) {
                    try {
                        irisCfg.getClass().getMethod("setShaderPackName", String.class).invoke(irisCfg, preset.shaderPack);
                    } catch (NoSuchMethodException ignored) {}
                    try {
                        irisCfg.getClass().getMethod("setShadersEnabled", boolean.class).invoke(irisCfg, preset.enableShaders);
                    } catch (NoSuchMethodException ignored) {}
                    try {
                        irisCfg.getClass().getMethod("setMaxShadowRenderDistance", int.class).invoke(irisCfg, 8);
                    } catch (NoSuchMethodException ignored) {}
                    try {
                        irisCfg.getClass().getMethod("save").invoke(irisCfg);
                    } catch (NoSuchMethodException ignored) {}
                }
                irisCls.getMethod("reload").invoke(null);
                return;
            } catch (ClassNotFoundException ignored) {
                // Try next package name
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] Live Oculus reload skipped ({}): {}", clsName, t.getMessage());
                return;
            }
        }
    }

    private static void applyDistantHorizonsLive(Preset preset) {
        try {
            // Distant Horizons 3.x Config singleton reflection
            setDhConfigEntry("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality",
                    "lodChunkRenderDistanceRadius", preset.dhRadius);
            setDhConfigEntry("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Fog",
                    "enableDhFog", preset.dhFog);
            setDhConfigEntry("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$GenericRendering",
                    "enableGenericRendering", preset.dhGenericRendering);
            setDhConfigEntry("com.seibel.distanthorizons.core.config.Config$Common$MultiThreading",
                    "numberOfThreads", preset.dhThreads);

            setDhEnumConfigEntry("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality",
                    "horizontalQuality", preset.dhHorizontalQuality);
            setDhEnumConfigEntry("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality",
                    "verticalQuality", preset.dhVerticalQuality);
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Live DH config sync skipped (TOML still saved): {}", t.getMessage());
        }
    }

    private static void setDhConfigEntry(String className, String fieldName, Object value) {
        try {
            Class<?> cls = Class.forName(className);
            Field f = cls.getField(fieldName);
            Object entry = f.get(null);
            if (entry == null) return;
            for (Method m : entry.getClass().getMethods()) {
                if ("set".equals(m.getName()) && m.getParameterCount() == 1) {
                    m.invoke(entry, value);
                    return;
                }
            }
        } catch (Throwable ignored) {
            // Safe fallback: TOML file on disk is already updated
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void setDhEnumConfigEntry(String className, String fieldName, String enumConstName) {
        try {
            Class<?> cls = Class.forName(className);
            Field f = cls.getField(fieldName);
            Object entry = f.get(null);
            if (entry == null) return;
            Method getMethod = entry.getClass().getMethod("get");
            Object cur = getMethod.invoke(entry);
            if (cur != null && cur.getClass().isEnum()) {
                Enum<?> target = Enum.valueOf((Class<? extends Enum>) cur.getClass(), enumConstName);
                for (Method m : entry.getClass().getMethods()) {
                    if ("set".equals(m.getName()) && m.getParameterCount() == 1) {
                        m.invoke(entry, target);
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {
            // Safe fallback: TOML file on disk is already updated
        }
    }

    private static void loadMarker(Path markerPath) {
        try {
            JsonObject obj = JsonParser.parseString(Files.readString(markerPath, StandardCharsets.UTF_8)).getAsJsonObject();
            if (obj.has("preset")) {
                currentPreset = Preset.fromName(obj.get("preset").getAsString());
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Could not read graphics preset marker: {}", t.getMessage());
            currentPreset = detectedPreset;
        }
    }

    private static void saveMarker(Path markerPath, boolean autoTuned) {
        try {
            JsonObject obj = new JsonObject();
            obj.addProperty("preset", currentPreset.name());
            obj.addProperty("detectedTier", detectedPreset.name());
            obj.addProperty("gpu", detectedGpu);
            obj.addProperty("cpuThreads", detectedThreads);
            obj.addProperty("jvmMaxMemoryMb", detectedHeapMb);
            obj.addProperty("autoTuned", autoTuned);
            Files.createDirectories(markerPath.getParent());
            Files.writeString(markerPath, GSON.toJson(obj) + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            SynotaCore.LOGGER.warn("[Synota] Could not save graphics preset marker: {}", e.getMessage());
        }
    }

    private static String upsertProperty(String content, String key, String value) {
        Pattern p = Pattern.compile("(?m)^" + Pattern.quote(key) + "=.*$");
        Matcher m = p.matcher(content);
        if (m.find()) {
            return m.replaceFirst(Matcher.quoteReplacement(key + "=" + value));
        }
        String sep = content.endsWith("\n") || content.isEmpty() ? "" : "\n";
        return content + sep + key + "=" + value + "\n";
    }

    private static String replaceTomlValue(String content, String key, String value) {
        Pattern p = Pattern.compile("(?m)^(\\s*" + Pattern.quote(key) + "\\s*=\\s*).*$");
        Matcher m = p.matcher(content);
        if (m.find()) {
            return m.replaceFirst(Matcher.quoteReplacement(m.group(1) + value));
        }
        return content;
    }

    private static void showToast(Component title, Component body) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.getToasts() != null) {
                mc.execute(() -> mc.getToasts().addToast(
                        new SystemToast(SystemToast.SystemToastIds.PERIODIC_NOTIFICATION, title, body)
                ));
            }
        } catch (Throwable ignored) {}
    }

    public static String shortenGpuName(String gpu) {
        if (gpu == null || gpu.isBlank()) return "Unknown GPU";
        String s = gpu.replace("/PCIe/SSE2", "").replace("(TM)", "").replace("(R)", "").trim();
        return s.length() > 34 ? s.substring(0, 31) + "..." : s;
    }

    private static boolean isMacOs() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
    }

    private static Path getConfigDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    /**
     * If running inside a CurseForge instance that has icon.png and no custom profileImagePath yet,
     * populate profileImagePath in minecraftinstance.json so the CurseForge app shows the pack icon.
     */
    private static void ensureCurseForgeProfileIcon() {
        try {
            Path gameDir = FMLPaths.GAMEDIR.get();
            Path iconPath = gameDir.resolve("icon.png");
            Path instanceJson = gameDir.resolve("minecraftinstance.json");
            if (!Files.exists(iconPath) || !Files.exists(instanceJson)) {
                return;
            }
            String raw = Files.readString(instanceJson, StandardCharsets.UTF_8);
            JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
            boolean hasExisting = obj.has("profileImagePath")
                    && !obj.get("profileImagePath").isJsonNull()
                    && !obj.get("profileImagePath").getAsString().isBlank();
            if (hasExisting) {
                return;
            }
            String absIcon = iconPath.toAbsolutePath().normalize().toString();
            obj.addProperty("profileImagePath", absIcon);
            Files.writeString(instanceJson, GSON.toJson(obj), StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Set CurseForge profileImagePath to {}", absIcon);
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Skipped CurseForge profileImagePath update: {}", t.getMessage());
        }
    }
}
