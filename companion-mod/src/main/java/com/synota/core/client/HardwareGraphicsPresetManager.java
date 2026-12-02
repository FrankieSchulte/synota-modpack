package com.synota.core.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.synota.core.SynotaCore;
import com.synota.core.client.graphics.GraphicsBackendAdapter;
import com.synota.core.client.graphics.IrisConfigAdapter;
import com.synota.core.client.graphics.ParticularConfigAdapter;
import com.synota.core.client.graphics.SodiumConfigAdapter;
import com.synota.core.client.graphics.VoxyConfigAdapter;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.opengl.GL11;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * First-launch Hardware Graphics Auto-Tuner &amp; Live Preset Manager for NeoForge 1.21.1
 * (Sodium 0.8.13 / Iris 1.8.14 / Voxy 0.2.16 via Roxy / Particular).
 *
 * <p>On first client launch, probes the real OpenGL GPU renderer string, OS/architecture
 * (including Apple Silicon detection), and JVM heap to pick the ideal Low / Medium / High
 * preset automatically. Persists user overrides cleanly in
 * {@code config/synota_graphics_profile.properties} so manual changes are never overwritten.
 */
@EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class HardwareGraphicsPresetManager {
    private static final String PROFILE_FILE = "config/synota_graphics_profile.properties";
    private static final int PROFILE_SCHEMA_VERSION = 3; // v3 = NeoForge 1.21.1 verified Sodium 0.8 / Iris 1.8 / Voxy 0.2.16 stack

    public enum Preset {
        LOW("Low (Performance)", 8, 6, 0.75, GraphicsStatus.FAST, CloudStatus.OFF, ParticleStatus.DECREASED, false, 0,
                "Shaders OFF · Voxy 16ch · Fast Graphics (8ch)",
                "Shaders OFF · Vanilla 8 chunks · Fast Graphics"),
        MEDIUM("Medium (Balanced)", 12, 8, 1.00, GraphicsStatus.FANCY, CloudStatus.FANCY, ParticleStatus.ALL, true, 2,
                "Solas Shaders · Voxy 24ch · Fancy Graphics (12ch)",
                "Solas Shaders · Vanilla 12 chunks · Fancy Graphics"),
        HIGH("High (Bliss + Voxy)", 14, 10, 1.25, GraphicsStatus.FANCY, CloudStatus.FANCY, ParticleStatus.ALL, true, 4,
                "Bliss Shaders · Voxy 32ch · Max Visuals (14ch)",
                "Bliss Shaders · Vanilla 14 chunks · Max Visuals");

        public final String displayName;
        public final int renderDistance;
        public final int simulationDistance;
        public final double entityDistanceScaling;
        public final GraphicsStatus graphicsMode;
        public final CloudStatus cloudStatus;
        public final ParticleStatus particles;
        public final boolean entityShadows;
        public final int mipmapLevels;
        public final String summary;
        public final String noVoxySummary;

        Preset(String displayName, int renderDistance, int simulationDistance, double entityDistanceScaling,
               GraphicsStatus graphicsMode, CloudStatus cloudStatus, ParticleStatus particles,
               boolean entityShadows, int mipmapLevels, String summary, String noVoxySummary) {
            this.displayName = displayName;
            this.renderDistance = renderDistance;
            this.simulationDistance = simulationDistance;
            this.entityDistanceScaling = entityDistanceScaling;
            this.graphicsMode = graphicsMode;
            this.cloudStatus = cloudStatus;
            this.particles = particles;
            this.entityShadows = entityShadows;
            this.mipmapLevels = mipmapLevels;
            this.summary = summary;
            this.noVoxySummary = noVoxySummary;
        }

        public Preset next() {
            Preset[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    private static final List<GraphicsBackendAdapter> ADAPTERS = List.of(
            new SodiumConfigAdapter(),
            new IrisConfigAdapter(),
            new VoxyConfigAdapter(),
            new ParticularConfigAdapter()
    );

    private static volatile boolean initialized = false;
    private static volatile Preset activePreset = Preset.MEDIUM;
    private static volatile Preset recommendedPreset = Preset.MEDIUM;
    private static volatile String detectedGpu = "Detecting...";
    private static volatile boolean isMacOs = false;
    private static volatile boolean isAppleSilicon = false;
    private static volatile int initDelayTicks = 15;

    private HardwareGraphicsPresetManager() {}

    public static Preset getActivePreset() {
        return activePreset;
    }

    public static Preset getRecommendedPreset() {
        return recommendedPreset;
    }

    public static String getDetectedGpu() {
        return detectedGpu;
    }

    public static String describePreset(Preset preset) {
        if (preset == null) return "";
        return VoxyConfigAdapter.isVoxyRuntimeAvailable() ? preset.summary : preset.noVoxySummary;
    }

    public static List<GraphicsBackendAdapter> getAdapters() {
        return ADAPTERS;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (initialized) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) return;
        if (initDelayTicks > 0) {
            initDelayTicks--;
            return;
        }
        initialized = true;
        detectAndAutoTuneIfFirstLaunch(mc);
    }

    private static void detectAndAutoTuneIfFirstLaunch(Minecraft mc) {
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String osArch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        isMacOs = osName.contains("mac");
        isAppleSilicon = isMacOs && (osArch.contains("aarch64") || osArch.contains("arm64"));

        String gpu = queryGlRenderer();
        detectedGpu = gpu;
        recommendedPreset = classifyHardware(gpu, isMacOs, isAppleSilicon);

        Path profilePath = FMLPaths.GAMEDIR.get().resolve(PROFILE_FILE);
        Properties saved = loadProfile(profilePath);
        int savedSchema = parseInt(saved.getProperty("schema"), 0);
        String savedPresetName = saved.getProperty("preset", "");
        boolean userLocked = Boolean.parseBoolean(saved.getProperty("user_selected", "false"));

        if (savedSchema >= PROFILE_SCHEMA_VERSION && !savedPresetName.isEmpty()) {
            activePreset = parsePreset(savedPresetName, recommendedPreset);
            SynotaCore.LOGGER.info("[Synota] Graphics preset loaded: {} (GPU: {}, recommended: {}, userLocked={})",
                    activePreset, gpu, recommendedPreset, userLocked);
            return;
        }

        // First launch on NeoForge 1.21.1 v3 stack (or schema upgrade): apply preset once while preserving user lock
        Preset toApply = userLocked ? parsePreset(savedPresetName, recommendedPreset) : recommendedPreset;
        applyPreset(toApply, userLocked, !userLocked);
    }

    /**
     * Applies the chosen graphics preset to Vanilla options.txt + all active 1.21.1 backend adapters
     * (Sodium 0.8.13, Iris 1.8.14, Voxy 0.2.16, Particular) and persists the user's choice.
     */
    public static void applyPreset(Preset preset, boolean userSelected, boolean showToast) {
        if (preset == null) return;
        activePreset = preset;

        Minecraft mc = Minecraft.getInstance();
        Options opts = mc.options;
        if (opts != null) {
            opts.renderDistance().set(preset.renderDistance);
            opts.simulationDistance().set(preset.simulationDistance);
            opts.entityDistanceScaling().set(preset.entityDistanceScaling);
            opts.graphicsMode().set(preset.graphicsMode);
            opts.cloudStatus().set(preset.cloudStatus);
            opts.particles().set(preset.particles);
            opts.entityShadows().set(preset.entityShadows);
            opts.mipmapLevels().set(preset.mipmapLevels);
            opts.save();
        }

        Path gameDir = FMLPaths.GAMEDIR.get();
        for (GraphicsBackendAdapter adapter : ADAPTERS) {
            try {
                if (adapter.isAvailable(gameDir)) {
                    adapter.applyPreset(gameDir, preset, isMacOs, isAppleSilicon);
                }
            } catch (Throwable t) {
                SynotaCore.LOGGER.warn("[Synota] Graphics adapter '{}' failed: {}", adapter.id(), t.getMessage());
            }
        }

        saveProfile(gameDir.resolve(PROFILE_FILE), preset, userSelected);
        SynotaCore.LOGGER.info("[Synota] Applied graphics preset {} (GPU: {}, userSelected={})",
                preset.displayName, detectedGpu, userSelected);

        if (showToast && mc.getToasts() != null) {
            mc.getToasts().addToast(SystemToast.multiline(
                    mc,
                    SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.literal("Synota Graphics: " + preset.displayName),
                    Component.literal(describePreset(preset))
            ));
        }
    }

    private static String queryGlRenderer() {
        try {
            if (RenderSystem.isOnRenderThread()) {
                String r = GL11.glGetString(GL11.GL_RENDERER);
                if (r != null && !r.isBlank()) return r.trim();
            }
        } catch (Throwable ignored) {
        }
        return isAppleSilicon ? "Apple Silicon GPU" : "Unknown GPU";
    }

    static Preset classifyHardware(String gpuRaw, boolean macOs, boolean appleSilicon) {
        String g = gpuRaw == null ? "" : gpuRaw.toLowerCase(Locale.ROOT);
        long maxHeapMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L);

        // Low-memory JVM safety floor
        if (maxHeapMb > 0 && maxHeapMb < 4500L) {
            return Preset.LOW;
        }

        // Apple Silicon classification
        if (appleSilicon || g.contains("apple m")) {
            if (g.contains("max") || g.contains("ultra") || g.contains("m3 pro") || g.contains("m4")) {
                return Preset.HIGH;
            }
            return Preset.MEDIUM;
        }

        // Software / integrated / entry-level GPUs
        if (g.contains("llvmpipe") || g.contains("swiftshader") || g.contains("microsoft basic")
                || g.contains("intel(r) uhd") || g.contains("intel(r) hd") || g.contains("intel iris")
                || g.contains("vega 8") || g.contains("vega 7") || g.contains("vega 3")
                || g.contains("radeon(tm) graphics") || g.contains("gt 1030") || g.contains("mx")) {
            return Preset.LOW;
        }

        // Modern high-tier discrete GPUs -> HIGH (Bliss + Voxy 32ch)
        if (g.contains("rtx 30") || g.contains("rtx 40") || g.contains("rtx 50")
                || g.contains("rtx 2080") || g.contains("rtx 2070")
                || g.contains("rx 67") || g.contains("rx 68") || g.contains("rx 69")
                || g.contains("rx 77") || g.contains("rx 78") || g.contains("rx 79")
                || g.contains("rx 90") || g.contains("arc a7") || g.contains("arc b5")) {
            return Preset.HIGH;
        }

        // Mid-tier discrete GPUs -> MEDIUM
        if (g.contains("rtx 2060") || g.contains("gtx 16") || g.contains("gtx 10")
                || g.contains("rx 66") || g.contains("rx 65") || g.contains("rx 57")
                || g.contains("rx 56") || g.contains("rx 76")) {
            return Preset.MEDIUM;
        }

        return Preset.MEDIUM;
    }

    private static Properties loadProfile(Path path) {
        Properties props = new Properties();
        if (!Files.exists(path)) return props;
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            props.load(reader);
        } catch (Throwable ignored) {
        }
        return props;
    }

    private static void saveProfile(Path path, Preset preset, boolean userSelected) {
        try {
            Files.createDirectories(path.getParent());
            Properties props = new Properties();
            props.setProperty("schema", String.valueOf(PROFILE_SCHEMA_VERSION));
            props.setProperty("preset", preset.name());
            props.setProperty("recommended", recommendedPreset.name());
            props.setProperty("user_selected", String.valueOf(userSelected));
            props.setProperty("gpu", detectedGpu);
            try (var writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                props.store(writer, "Synota Frontier Core Hardware Graphics Profile (NeoForge 1.21.1)");
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Could not save graphics profile: {}", t.getMessage());
        }
    }

    private static Preset parsePreset(String raw, Preset fallback) {
        try {
            return Preset.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static int parseInt(String raw, int fallback) {
        if (raw == null) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
