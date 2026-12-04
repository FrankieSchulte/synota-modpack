package com.synota.core.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.synota.core.SynotaCore;
import com.synota.core.client.graphics.GraphicsBackendAdapter;
import com.synota.core.client.graphics.HardwareProfile;
import com.synota.core.client.graphics.HardwareProfile.GraphicsBudget;
import com.synota.core.client.graphics.IrisConfigAdapter;
import com.synota.core.client.graphics.ParticularConfigAdapter;
import com.synota.core.client.graphics.SodiumConfigAdapter;
import com.synota.core.client.graphics.VoxyConfigAdapter;
import com.synota.core.client.graphics.VssConfigAdapter;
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
import org.lwjgl.opengl.ATIMeminfo;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.opengl.NVXGPUMemoryInfo;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * First-launch Hardware Graphics Auto-Tuner &amp; Live Preset Manager for NeoForge 1.21.1
 * (Sodium 0.8.13 / Iris 1.8.14 / Voxy 0.2.16 via Roxy / Voxy Server Side / Particular).
 *
 * <p>Probes GPU renderer &amp; vendor, GPU VRAM (OpenGL NVX/ATI extensions + model-name floor),
 * total physical system RAM, JVM heap, logical CPU thread count, and OS/architecture to enforce
 * multi-dimensional anti-OOM, VRAM, CPU thread-budget, and AMD OpenGL safety guardrails across
 * the player hardware fleet. Persists user overrides cleanly in
 * {@code config/synota_graphics_profile.properties}.
 */
@EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class HardwareGraphicsPresetManager {
    private static final String PROFILE_FILE = "config/synota_graphics_profile.properties";
    // v7 = v6 guardrails + switched primary HIGH shader from Bliss to optimized Photon Shaders v1.4
    // (VL_RENDER_SCALE=0.50 fix, clear water, no grass specular/puddles, 10-chunk shadowDistance 160m)
    private static final int PROFILE_SCHEMA_VERSION = 7;

    public enum Preset {
        LOW("Low (Performance)", 8, 6, 0.75, GraphicsStatus.FAST, CloudStatus.OFF, ParticleStatus.DECREASED, false, 0,
                "Shaders OFF · Voxy 16ch · Fast Graphics (8ch)",
                "Shaders OFF · Vanilla 8 chunks · Fast Graphics"),
        MEDIUM("Medium (Balanced)", 12, 8, 1.00, GraphicsStatus.FANCY, CloudStatus.FANCY, ParticleStatus.ALL, true, 2,
                "Solas Shaders · Voxy 24ch · Fancy Graphics (10ch)",
                "Solas Shaders · Vanilla 12 chunks · Fancy Graphics"),
        HIGH("High (Photon + Voxy)", 14, 10, 1.25, GraphicsStatus.FANCY, CloudStatus.FANCY, ParticleStatus.ALL, true, 4,
                "Photon Shaders · Voxy 32ch · Max Visuals (10ch)",
                "Photon Shaders · Vanilla 14 chunks · Max Visuals");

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
            new VssConfigAdapter(),
            new ParticularConfigAdapter()
    );

    private static volatile boolean initialized = false;
    private static volatile Preset activePreset = Preset.MEDIUM;
    private static volatile Preset recommendedPreset = Preset.MEDIUM;
    private static volatile HardwareProfile detectedProfile = HardwareProfile.of(
            "Detecting...", "", false, false, 0L, 0L, Runtime.getRuntime().availableProcessors(), -1, "Unknown"
    );
    private static volatile GraphicsBudget activeBudget = detectedProfile.resolveBudget(Preset.MEDIUM);
    private static volatile int initDelayTicks = 15;

    private HardwareGraphicsPresetManager() {}

    public static Preset getActivePreset() {
        return activePreset;
    }

    public static Preset getRecommendedPreset() {
        return recommendedPreset;
    }

    public static String getDetectedGpu() {
        return detectedProfile.gpuRenderer();
    }

    public static HardwareProfile getDetectedProfile() {
        return detectedProfile;
    }

    public static GraphicsBudget getActiveBudget() {
        return activeBudget;
    }

    public static String getDetectedHardwareSummary() {
        return detectedProfile.gpuRenderer() + " (" + detectedProfile.formatSpecsLine() + ")";
    }

    public static String getActiveGuardrailSummary() {
        GraphicsBudget b = activeBudget;
        return b != null ? b.guardrailSummary() : "Default";
    }

    public static String describePreset(Preset preset) {
        if (preset == null) return "";
        boolean voxyAvailable = VoxyConfigAdapter.isVoxyRuntimeAvailable();
        GraphicsBudget resolved = detectedProfile.resolveBudget(preset, voxyAvailable);
        return resolved.describeForUi(voxyAvailable);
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
        HardwareProfile profile = probeHardwareProfile();
        detectedProfile = profile;
        recommendedPreset = profile.recommendPreset();

        if (profile.isAmdGpu()) {
            SynotaCore.LOGGER.info("[Synota] AMD GPU detected ({} / {}); enabling Adrenalin OpenGL safety guardrails.",
                    profile.gpuRenderer(), profile.gpuVendor());
        }

        Path profilePath = FMLPaths.GAMEDIR.get().resolve(PROFILE_FILE);
        Properties saved = loadProfile(profilePath);
        int savedSchema = parseInt(saved.getProperty("schema"), 0);
        String savedPresetName = saved.getProperty("preset", "");
        boolean userLocked = Boolean.parseBoolean(saved.getProperty("user_selected", "false"));

        if (savedSchema >= PROFILE_SCHEMA_VERSION && !savedPresetName.isEmpty()) {
            activePreset = parsePreset(savedPresetName, recommendedPreset);
            activeBudget = profile.resolveBudget(activePreset, VoxyConfigAdapter.isVoxyRuntimeAvailable());
            SynotaCore.LOGGER.info("[Synota] Graphics preset loaded: {} (GPU: {}, {}, guardrails: [{}], userLocked={})",
                    activePreset, profile.gpuRenderer(), profile.formatSpecsLine(),
                    activeBudget.guardrailSummary(), userLocked);
            warnIfHeapExceedsHostSafety(mc, profile, activeBudget);
            return;
        }

        // First launch on v4 guardrail schema (or upgrade from v3): apply preset + guardrails once while preserving user lock
        Preset toApply = userLocked ? parsePreset(savedPresetName, recommendedPreset) : recommendedPreset;
        applyPreset(toApply, userLocked, !userLocked);
    }

    /**
     * Applies the chosen graphics preset intersected with the detected hardware guardrails
     * across Vanilla options.txt + all active 1.21.1 backend adapters (Sodium, Iris/Bliss,
     * Voxy, VSS, Particular, and Epic Fight AMD guard) and persists the profile.
     */
    public static void applyPreset(Preset preset, boolean userSelected, boolean showToast) {
        if (preset == null) return;
        HardwareProfile profile = detectedProfile;
        boolean voxyAvailable = VoxyConfigAdapter.isVoxyRuntimeAvailable();
        GraphicsBudget budget = profile.resolveBudget(preset, voxyAvailable);
        activePreset = preset;
        activeBudget = budget;

        Minecraft mc = Minecraft.getInstance();
        Options opts = mc.options;
        if (opts != null) {
            opts.renderDistance().set(budget.renderDistance());
            opts.simulationDistance().set(budget.simulationDistance());
            opts.entityDistanceScaling().set(budget.entityDistanceScaling());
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
                    adapter.applyPreset(gameDir, preset, profile, budget);
                }
            } catch (Throwable t) {
                SynotaCore.LOGGER.warn("[Synota] Graphics adapter '{}' failed: {}", adapter.id(), t.getMessage());
            }
        }

        if (budget.epicFightForceDisableComputeShader()) {
            enforceEpicFightAmdGuard(gameDir.resolve("config/epicfight-client.toml"));
        }

        saveProfile(gameDir.resolve(PROFILE_FILE), preset, userSelected, profile, budget);
        SynotaCore.LOGGER.info(
                "[Synota] Applied graphics preset {} (GPU: {}, {}, builders={}, voxy={}ch/{}t, vss={}col/s, shader={}px/{}m/ssrt{}, guardrails=[{}], userSelected={})",
                preset.displayName,
                profile.gpuRenderer(),
                profile.formatSpecsLine(),
                budget.sodiumChunkBuilderThreads(),
                Math.round(budget.voxySectionRenderDistance()),
                budget.voxyServiceThreads(),
                budget.vssMaxColumnsPerSecond(),
                budget.shaderShadowMapResolution(),
                Math.round(budget.shaderShadowDistance()),
                budget.photonSsrtSteps(),
                budget.guardrailSummary(),
                userSelected
        );

        if (showToast && mc.getToasts() != null) {
            mc.getToasts().addToast(SystemToast.multiline(
                    mc,
                    SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.literal("Synota Graphics: " + preset.displayName),
                    Component.literal(budget.describeForUi(VoxyConfigAdapter.isVoxyRuntimeAvailable()))
            ));
        }

        warnIfHeapExceedsHostSafety(mc, profile, budget);
    }

    private static void warnIfHeapExceedsHostSafety(Minecraft mc, HardwareProfile profile, GraphicsBudget budget) {
        if (!budget.heapTooHighForHostRam()) {
            return;
        }
        long heapGb = Math.round(profile.maxHeapMb() / 1024.0);
        long ramGb = Math.round(profile.totalSystemRamMb() / 1024.0);
        SynotaCore.LOGGER.warn(
                "[Synota] High JVM heap detected on {} GB host ({} GB -Xmx). Recommend setting 6-7 GB max heap in Prism Launcher so native LWJGL/Voxy buffers stay inside system memory.",
                ramGb, heapGb
        );
        if (mc != null && mc.getToasts() != null) {
            mc.getToasts().addToast(SystemToast.multiline(
                    mc,
                    SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.literal("Synota Memory Warning (" + ramGb + " GB RAM)"),
                    Component.literal("JVM max heap is " + heapGb + " GB. Lower Prism -Xmx to 6-7 GB to prevent crashes.")
            ));
        }
    }

    private static void enforceEpicFightAmdGuard(Path epicFightClientToml) {
        if (!Files.exists(epicFightClientToml)) return;
        try {
            String content = Files.readString(epicFightClientToml, StandardCharsets.UTF_8);
            String updated = content.replaceAll("use_compute_shader\\s*=\\s*true\\b", "use_compute_shader = false");
            if (!updated.equals(content)) {
                Files.writeString(epicFightClientToml, updated, StandardCharsets.UTF_8);
                SynotaCore.LOGGER.info("[Synota] Enforced epicfight-client.toml use_compute_shader = false for AMD OpenGL safety.");
            }
        } catch (Throwable ignored) {
        }
    }

    private static HardwareProfile probeHardwareProfile() {
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String osArch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        boolean macOs = osName.contains("mac");
        boolean appleSilicon = macOs && (osArch.contains("aarch64") || osArch.contains("arm64"));

        String renderer = queryGlString(GL11.GL_RENDERER, appleSilicon ? "Apple Silicon GPU" : "Unknown GPU");
        String vendor = queryGlString(GL11.GL_VENDOR, "");
        long totalRamMb = queryTotalSystemRamMb();
        long maxHeapMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L);
        int logicalCores = Runtime.getRuntime().availableProcessors();

        VramProbe vram = queryGlVramMb();
        return HardwareProfile.of(
                renderer, vendor, macOs, appleSilicon,
                totalRamMb, maxHeapMb, logicalCores,
                vram.vramMb, vram.source
        );
    }

    private static String queryGlString(int pname, String fallback) {
        try {
            if (RenderSystem.isOnRenderThread()) {
                String val = GL11.glGetString(pname);
                if (val != null && !val.isBlank()) return val.trim();
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private static long queryTotalSystemRamMb() {
        try {
            OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();
            if (bean instanceof com.sun.management.OperatingSystemMXBean sunBean) {
                long bytes = sunBean.getTotalMemorySize();
                if (bytes > 0L) {
                    return bytes / (1024L * 1024L);
                }
            }
        } catch (Throwable ignored) {
        }
        return 0L;
    }

    private record VramProbe(int vramMb, String source) {}

    private static VramProbe queryGlVramMb() {
        try {
            if (!RenderSystem.isOnRenderThread()) {
                return new VramProbe(-1, "Unknown");
            }
            GLCapabilities caps = GL.getCapabilities();
            if (caps == null) {
                return new VramProbe(-1, "Unknown");
            }
            if (caps.GL_NVX_gpu_memory_info) {
                int totalKb = GL11.glGetInteger(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_TOTAL_AVAILABLE_MEMORY_NVX);
                drainGlErrors();
                if (totalKb > 262_144) { // > 256 MB sanity floor
                    return new VramProbe(totalKb / 1024, "GL_NVX");
                }
            }
            if (caps.GL_ATI_meminfo) {
                int[] info = new int[4];
                GL11.glGetIntegerv(ATIMeminfo.GL_TEXTURE_FREE_MEMORY_ATI, info);
                drainGlErrors();
                if (info[0] > 262_144) {
                    return new VramProbe(info[0] / 1024, "GL_ATI");
                }
            }
        } catch (Throwable ignored) {
        }
        return new VramProbe(-1, "Unknown");
    }

    private static void drainGlErrors() {
        try {
            int guard = 0;
            while (GL11.glGetError() != GL11.GL_NO_ERROR && guard++ < 8) {
                // drain any extension query errors cleanly
            }
        } catch (Throwable ignored) {
        }
    }

    static Preset classifyHardware(String gpuRaw, boolean macOs, boolean appleSilicon) {
        long maxHeapMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L);
        return HardwareProfile.of(
                gpuRaw, "", macOs, appleSilicon, 0L, maxHeapMb,
                Runtime.getRuntime().availableProcessors(), -1, "Unknown"
        ).recommendPreset();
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

    private static void saveProfile(
            Path path,
            Preset preset,
            boolean userSelected,
            HardwareProfile profile,
            GraphicsBudget budget
    ) {
        try {
            Files.createDirectories(path.getParent());
            Properties props = new Properties();
            props.setProperty("schema", String.valueOf(PROFILE_SCHEMA_VERSION));
            props.setProperty("preset", preset.name());
            props.setProperty("recommended", recommendedPreset.name());
            props.setProperty("user_selected", String.valueOf(userSelected));
            props.setProperty("gpu", profile.gpuRenderer());
            props.setProperty("gpu_vendor", profile.gpuVendor());
            props.setProperty("ram_mb", String.valueOf(profile.totalSystemRamMb()));
            props.setProperty("heap_mb", String.valueOf(profile.maxHeapMb()));
            props.setProperty("vram_mb", String.valueOf(profile.vramMb()));
            props.setProperty("vram_source", profile.vramSource());
            props.setProperty("cpu_threads", String.valueOf(profile.logicalCores()));
            props.setProperty("amd_guardrails", String.valueOf(profile.isAmdGpu()));
            props.setProperty("guardrails", budget.guardrailSummary());
            try (var writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                props.store(writer, "Synota Frontier Core Hardware Graphics Profile v7 (NeoForge 1.21.1)");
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
