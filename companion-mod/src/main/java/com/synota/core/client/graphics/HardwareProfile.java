package com.synota.core.client.graphics;

import com.synota.core.client.HardwareGraphicsPresetManager.Preset;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Multi-dimensional client hardware profile (GPU renderer/vendor, VRAM, total system RAM,
 * JVM heap, logical CPU threads, OS/arch) and deterministic guardrail resolver for
 * {@code HardwareGraphicsPresetManager} v4+.
 *
 * <p>Kept free of LWJGL/Minecraft singletons so every fleet configuration can be unit-tested
 * offline in pure Java.
 */
public record HardwareProfile(
        String gpuRenderer,
        String gpuVendor,
        boolean isMacOs,
        boolean isAppleSilicon,
        boolean isAmdGpu,
        boolean isNvidiaGpu,
        boolean isIntelGpu,
        long totalSystemRamMb,
        long maxHeapMb,
        int logicalCores,
        int vramMb,
        String vramSource
) {
    public static final long RAM_16GB_CEILING_MB = 18_432L;   // <= 18 GB -> 16 GB tier (anti-OOM cap)
    public static final long RAM_24GB_CEILING_MB = 28_672L;   // 19-28 GB -> 24 GB tier (e.g. VM 115)
    public static final long HEAP_WARN_16GB_MB = 8_192L;      // Warn if -Xmx > 8 GB on <= 18 GB host
    public static final int VRAM_8GB_CEILING_MB = 8_704;      // <= 8.5 GB -> 8 GB VRAM tier (2080 / 3070)
    public static final int VRAM_10GB_CEILING_MB = 10_752;    // <= 10.5 GB -> 10 GB VRAM tier (3080)

    /**
     * Resolved, hardware-clamped graphics settings applied across Vanilla, Sodium, Iris/Bliss,
     * Voxy, Voxy Server Side (VSS), and Epic Fight adapters.
     */
    public record GraphicsBudget(
            Preset preset,
            int renderDistance,
            int simulationDistance,
            double entityDistanceScaling,
            int sodiumChunkBuilderThreads,
            boolean sodiumAlwaysDeferChunkUpdatesV2,
            boolean sodiumUseAdvancedStagingBuffers,
            boolean sodiumUseNoErrorGlContext,
            float voxySectionRenderDistance,
            float voxySubDivisionSize,
            int voxyServiceThreads,
            boolean voxyUseEnvironmentalFog,
            boolean voxyDontUseSodiumBuilderThreads,
            String voxySsaoMode,
            int vssMaxColumnsPerSecond,
            boolean vssIngestBackpressure,
            boolean vssSlowStartOnJoin,
            int irisMaxShadowRenderDistance,
            int shaderShadowMapResolution,
            float shaderShadowDistance,
            int photonSsrtSteps,
            int photonPcfMaxSteps,
            boolean epicFightForceDisableComputeShader,
            boolean heapTooHighForHostRam,
            String guardrailSummary
    ) {
        public String describeForUi(boolean voxyAvailable) {
            if (!voxyAvailable) {
                return preset.noVoxySummary;
            }
            String shaderLabel = switch (preset) {
                case LOW -> "Shaders OFF";
                case MEDIUM -> "Solas Shaders";
                case HIGH -> shaderShadowMapResolution <= 1024 ? "Photon Shaders (1024px)" : "Photon Shaders";
            };
            return shaderLabel
                    + " · Voxy " + Math.round(voxySectionRenderDistance * 2.0f) + "ch"
                    + " · RD " + renderDistance + "ch";
        }
    }

    public static HardwareProfile of(
            String gpuRenderer,
            String gpuVendor,
            boolean isMacOs,
            boolean isAppleSilicon,
            long totalSystemRamMb,
            long maxHeapMb,
            int logicalCores,
            int probedVramMb,
            String probedVramSource
    ) {
        String r = gpuRenderer == null ? "Unknown GPU" : gpuRenderer.trim();
        String v = gpuVendor == null ? "" : gpuVendor.trim();
        boolean amd = detectAmd(v, r);
        boolean nvidia = detectNvidia(v, r);
        boolean intel = !amd && !nvidia && detectIntel(v, r);
        int cores = Math.max(1, logicalCores);

        int modelVramMb = estimateVramFromModelMb(r, isAppleSilicon, totalSystemRamMb);
        int finalVramMb;
        String finalVramSource;
        if (probedVramMb > 0 && "GL_ATI".equals(probedVramSource)) {
            // GL_TEXTURE_FREE_MEMORY_ATI reports currently FREE memory, not total VRAM.
            // Combine with model-name floor so an RX 9070 XT 16 GB with active apps is never under-tiered.
            if (modelVramMb > 0) {
                finalVramMb = Math.max(probedVramMb, modelVramMb);
                finalVramSource = "GL_ATI+Model";
            } else {
                finalVramMb = probedVramMb;
                finalVramSource = "GL_ATI";
            }
        } else if (probedVramMb > 0) {
            finalVramMb = probedVramMb;
            finalVramSource = (probedVramSource == null || probedVramSource.isBlank()) ? "GL" : probedVramSource;
        } else if (modelVramMb > 0) {
            finalVramMb = modelVramMb;
            finalVramSource = isAppleSilicon ? "Unified" : "Model";
        } else {
            finalVramMb = -1;
            finalVramSource = "Unknown";
        }

        return new HardwareProfile(
                r, v, isMacOs, isAppleSilicon, amd, nvidia, intel,
                Math.max(0L, totalSystemRamMb), Math.max(0L, maxHeapMb),
                cores, finalVramMb, finalVramSource
        );
    }

    public static boolean detectAmd(String vendor, String renderer) {
        String combined = ((vendor == null ? "" : vendor) + " " + (renderer == null ? "" : renderer)).toLowerCase(Locale.ROOT);
        return combined.contains("amd")
                || combined.contains("radeon")
                || combined.contains("ati technologies")
                || combined.startsWith("ati ");
    }

    public static boolean detectNvidia(String vendor, String renderer) {
        String combined = ((vendor == null ? "" : vendor) + " " + (renderer == null ? "" : renderer)).toLowerCase(Locale.ROOT);
        return combined.contains("nvidia")
                || combined.contains("geforce")
                || combined.contains("rtx ")
                || combined.contains("gtx ")
                || combined.contains("quadro");
    }

    public static boolean detectIntel(String vendor, String renderer) {
        String combined = ((vendor == null ? "" : vendor) + " " + (renderer == null ? "" : renderer)).toLowerCase(Locale.ROOT);
        return combined.contains("intel") || combined.contains("arc a") || combined.contains("arc b");
    }

    /**
     * Model-name VRAM lookup table (in MiB) used as fallback when OpenGL memory-info extensions
     * are unavailable and as a floor for AMD's free-memory-only {@code GL_ATI_meminfo} query.
     */
    public static int estimateVramFromModelMb(String gpuRaw, boolean appleSilicon, long totalSystemRamMb) {
        if (appleSilicon) {
            if (totalSystemRamMb > 0) {
                return (int) Math.min(totalSystemRamMb / 2L, 32_768L);
            }
            return -1;
        }
        String g = gpuRaw == null ? "" : gpuRaw.toLowerCase(Locale.ROOT);
        if (g.isEmpty()) return -1;

        // 24 GB tier
        if (g.contains("rtx 3090") || g.contains("rtx 4090") || g.contains("rtx 5090")
                || g.contains("rx 7900 xtx") || g.contains("titan rtx")) {
            return 24_576;
        }
        // 20 GB tier
        if (g.contains("rx 7900 xt")) {
            return 20_480;
        }
        // 16 GB tier (check specific Ti/Super variants BEFORE shorter prefixes)
        if (g.contains("rtx 4080") || g.contains("rtx 5080")
                || g.contains("rtx 4070 ti super") || g.contains("rtx 5070 ti")
                || g.contains("rtx 4060 ti 16")
                || g.contains("rx 9070") || g.contains("rx 7900 gre") || g.contains("rx 7800")
                || g.contains("rx 6950") || g.contains("rx 6900") || g.contains("rx 6800")
                || g.contains("arc a770 16")) {
            return 16_384;
        }
        // 12 GB tier (check 3080 Ti / 3060 non-Ti before 3080 / 3060 Ti)
        if (g.contains("rtx 4070") || g.contains("rtx 5070")
                || g.contains("rtx 3080 ti") || g.contains("rtx 3080 12")
                || (g.contains("rtx 3060") && !g.contains("3060 ti") && !g.contains("laptop"))
                || g.contains("rx 7700") || g.contains("rx 6750") || g.contains("rx 6700")
                || g.contains("arc b580")) {
            return 12_288;
        }
        // 11 GB tier
        if (g.contains("rtx 2080 ti") || g.contains("gtx 1080 ti")) {
            return 11_264;
        }
        // 10 GB tier
        if (g.contains("rtx 3080") || g.contains("arc b570")) {
            return 10_240;
        }
        // 8 GB tier
        if (g.contains("rtx 2080") || g.contains("rtx 2070")
                || g.contains("rtx 3070") || g.contains("rtx 3060 ti") || g.contains("rtx 3050")
                || g.contains("rtx 4060") || g.contains("rtx 5060")
                || g.contains("rx 7600") || g.contains("rx 6650") || g.contains("rx 6600")
                || g.contains("rx 5700") || g.contains("gtx 1080") || g.contains("gtx 1070")
                || g.contains("arc a750") || g.contains("arc a770")) {
            return 8_192;
        }
        // 6 GB tier
        if (g.contains("rtx 2060") || g.contains("gtx 1660") || g.contains("gtx 1060")
                || g.contains("rtx 3060")) {
            return 6_144;
        }
        // 4 GB tier
        if (g.contains("gtx 1650") || g.contains("gtx 1050")
                || g.contains("rx 6500") || g.contains("rx 6400") || g.contains("rx 5500")) {
            return 4_096;
        }
        return -1;
    }

    public Preset recommendPreset() {
        String g = gpuRenderer == null ? "" : gpuRenderer.toLowerCase(Locale.ROOT);

        // Low-memory JVM safety floor
        if (maxHeapMb > 0 && maxHeapMb < 4500L) {
            return Preset.LOW;
        }

        // Apple Silicon classification
        if (isAppleSilicon || g.contains("apple m")) {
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

        // Modern high-tier discrete GPUs -> HIGH (with RAM/VRAM/CPU/AMD guardrails enforced in resolveBudget)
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

    /**
     * Intersects the selected {@link Preset} with hard multi-dimensional guardrails across
     * System RAM, GPU VRAM, CPU logical thread count, and AMD OpenGL safety (assuming Voxy
     * distant LODs are available).
     */
    public GraphicsBudget resolveBudget(Preset preset) {
        return resolveBudget(preset, true);
    }

    /**
     * Intersects the selected {@link Preset} with hard multi-dimensional guardrails across
     * System RAM, GPU VRAM, CPU logical thread count, and AMD OpenGL safety.
     *
     * <p>When {@code voxyAvailable} is {@code true}, vanilla Render Distance is capped to 10
     * chunks (with Simulation Distance 8 and Entity Distance Scaling 1.0) because Voxy
     * seamlessly fills distant terrain from 10 to 32+ chunks at a fraction of vanilla chunk
     * meshing and shadow-pass CPU cost.
     */
    public GraphicsBudget resolveBudget(Preset preset, boolean voxyAvailable) {
        Preset effective = preset == null ? Preset.MEDIUM : preset;

        int rd = effective.renderDistance;
        int simDist = effective.simulationDistance;
        double entityDistScale = effective.entityDistanceScaling;
        if (voxyAvailable) {
            if (effective == Preset.HIGH) {
                rd = Math.min(rd, 10);
                simDist = Math.min(simDist, 8);
                entityDistScale = Math.min(entityDistScale, 1.00);
            } else if (effective == Preset.MEDIUM) {
                rd = Math.min(rd, 10);
                simDist = Math.min(simDist, 8);
            }
        }
        float voxyRd;
        float voxySubDiv;
        int voxyThreads;
        boolean voxyEnvFog;
        String voxySsao;
        int vssRate;
        int irisMaxShadow;

        switch (effective) {
            case LOW -> {
                voxyRd = 16.0f;
                voxySubDiv = 96.0f;
                voxyThreads = 1;
                voxyEnvFog = true;
                voxySsao = "basic";
                vssRate = 150;
                irisMaxShadow = 8;
            }
            case MEDIUM -> {
                voxyRd = 24.0f;
                voxySubDiv = 64.0f;
                voxyThreads = 2;
                voxyEnvFog = false;
                voxySsao = "auto";
                vssRate = 400;
                irisMaxShadow = 8;
            }
            case HIGH -> {
                voxyRd = 48.0f;
                voxySubDiv = 64.0f;
                voxyThreads = 3;
                voxyEnvFog = false;
                voxySsao = "auto";
                vssRate = 600;
                // Matches Photon default shadowDistance=128.0 (8 chunks) with smooth lightmap fade into Voxy
                irisMaxShadow = 8;
            }
            default -> throw new IllegalStateException("Unexpected preset: " + effective);
        }

        List<String> notes = new ArrayList<>(4);

        // 1. CPU Thread Budget Guardrail (never leave chunk_builder_threads = 0)
        int sodiumBuilders;
        int cpuMaxVoxyThreads;
        if (logicalCores <= 8) {
            sodiumBuilders = 2;
            cpuMaxVoxyThreads = 1;
            notes.add(logicalCores + "T CPU Cap");
        } else if (logicalCores <= 12) {
            sodiumBuilders = 3;
            cpuMaxVoxyThreads = 2;
            notes.add(logicalCores + "T CPU Cap");
        } else {
            sodiumBuilders = 4;
            cpuMaxVoxyThreads = 3;
        }
        if (effective == Preset.LOW) {
            sodiumBuilders = Math.min(sodiumBuilders, 2);
            cpuMaxVoxyThreads = 1;
        }
        voxyThreads = Math.min(voxyThreads, cpuMaxVoxyThreads);

        // 2. System RAM Guardrail (Mandatory Anti-OOM Cap; never overridden by a strong GPU)
        boolean heapTooHigh = false;
        if (totalSystemRamMb > 0 && totalSystemRamMb <= RAM_16GB_CEILING_MB) {
            sodiumBuilders = Math.min(sodiumBuilders, 2);
            voxyThreads = 1;
            voxyRd = Math.min(voxyRd, effective == Preset.LOW ? 16.0f : 20.0f);
            vssRate = Math.min(vssRate, effective == Preset.LOW ? 150 : 250);
            rd = Math.min(rd, 10);
            simDist = Math.min(simDist, 8);
            heapTooHigh = maxHeapMb > HEAP_WARN_16GB_MB;
            notes.add("16 GB RAM Cap");
        } else if (totalSystemRamMb > RAM_16GB_CEILING_MB && totalSystemRamMb <= RAM_24GB_CEILING_MB) {
            sodiumBuilders = Math.min(sodiumBuilders, 4);
            voxyThreads = Math.min(voxyThreads, 2);
            voxyRd = Math.min(voxyRd, 40.0f);
            vssRate = Math.min(vssRate, 400);
            notes.add("24 GB RAM Cap");
        }
        // >= 29 GB RAM (32 GB tier): full preset Voxy RD (48 sections = 96ch) & VSS rate (600 cols/s), gated by VRAM & CPU

        // 3. GPU VRAM Guardrail (Photon shadow map + Voxy sectionRenderDistance)
        int shaderShadowRes = 2048;
        float shaderShadowDist = 128.0f;
        int photonSsrtSteps = 10;
        int photonPcfMaxSteps = 12;
        if (vramMb > 0 && vramMb <= VRAM_8GB_CEILING_MB) {
            shaderShadowRes = 1024;
            shaderShadowDist = 96.0f;
            photonSsrtSteps = 8;
            photonPcfMaxSteps = 8;
            voxyRd = Math.min(voxyRd, 20.0f);
            irisMaxShadow = Math.min(irisMaxShadow, 8);
            notes.add("8 GB VRAM Cap");
        } else if (vramMb > VRAM_8GB_CEILING_MB && vramMb <= VRAM_10GB_CEILING_MB) {
            voxyRd = Math.min(voxyRd, 28.0f);
            notes.add("10 GB VRAM Cap");
        }

        // 4. AMD OpenGL / RDNA 4 Compatibility Guardrail
        boolean useAdvancedStagingBuffers = false; // Always false for v4 anti-OOM + AMD Adrenalin stability
        boolean useNoErrorGlContext = !isAmdGpu;   // false on AMD Windows Adrenalin, true on NVIDIA/other
        boolean epicFightDisableCompute = isAmdGpu;
        if (isAmdGpu) {
            notes.add("AMD GL Safe Mode");
        }

        String summary = notes.isEmpty() ? "Full Hardware Budget" : String.join(" · ", notes);

        return new GraphicsBudget(
                effective,
                rd,
                simDist,
                entityDistScale,
                Math.max(1, sodiumBuilders),
                false, // always_defer_chunk_updates_v2 MUST stay false (v4 chunk-hole fix)
                useAdvancedStagingBuffers,
                useNoErrorGlContext,
                voxyRd,
                voxySubDiv,
                Math.max(1, voxyThreads),
                voxyEnvFog,
                true,  // dontUseSodiumBuilderThreads MUST stay true (v4 Sodium builder starvation fix)
                voxySsao,
                vssRate,
                true,  // ingest_backpressure MUST stay true
                false, // slow_start_on_join disabled so new players stream pregenned LODs immediately on join
                irisMaxShadow,
                shaderShadowRes,
                shaderShadowDist,
                photonSsrtSteps,
                photonPcfMaxSteps,
                epicFightDisableCompute,
                heapTooHigh,
                summary
        );
    }

    public String formatSpecsLine() {
        String ramStr = totalSystemRamMb > 0 ? Math.round(totalSystemRamMb / 1024.0) + " GB RAM" : "RAM ?";
        String vramStr = vramMb > 0 ? Math.round(vramMb / 1024.0) + " GB VRAM" : "VRAM ?";
        return ramStr + " · " + vramStr + " · " + logicalCores + "T CPU";
    }
}
