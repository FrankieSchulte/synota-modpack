package com.synota.core.perf;

import com.synota.core.SynotaCore;
import com.synota.core.client.graphics.HardwareProfile;
import com.synota.core.config.SynotaConfig;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;

/**
 * Caps Diorama's hardcoded {@code MapLevel.BAKER_COUNT} thread pool
 * ({@code Math.max(1, Math.min(4, availableProcessors / 3))}) based on host RAM and CPU
 * threads so 4 background baker threads cannot saturate CPU cores or bloat Windows virtual
 * memory commit during rapid flight alongside Sodium and Voxy workers.
 */
public final class SynotaDioramaBakerCap {
    private SynotaDioramaBakerCap() {}

    /**
     * Pure deterministic cap resolver (unit-testable offline).
     *
     * @param configuredCap 0 = auto hardware cap; 1..4 = explicit manual cap.
     * @param totalSystemRamMb detected host physical RAM in MiB (0 if unknown).
     * @param logicalCores logical CPU threads.
     * @return capped maximum baker thread count in {@code [1, 4]}.
     */
    public static int resolveMaxBakers(int configuredCap, long totalSystemRamMb, int logicalCores) {
        if (configuredCap >= 1 && configuredCap <= 4) {
            return configuredCap;
        }
        int cores = Math.max(1, logicalCores);
        if ((totalSystemRamMb > 0 && totalSystemRamMb <= HardwareProfile.RAM_16GB_CEILING_MB) || cores <= 8) {
            return 1;
        }
        return 2;
    }

    /**
     * Replaces {@code Math.min(4, availableProcessors / 3)} inside {@code dev.diorama.render.MapLevel.<clinit>}.
     */
    public static int computeCappedBakers(int originalMax, int coresDiv3) {
        int configured = 0;
        try {
            if (SynotaConfig.CLIENT_SPEC.isLoaded()) {
                configured = SynotaConfig.CLIENT.dioramaMaxBakerThreads.get();
            }
        } catch (Throwable ignored) {
            configured = 0;
        }

        long ramMb = probeTotalSystemRamMb();
        int cores = Runtime.getRuntime().availableProcessors();
        int cap = Math.min(Math.max(1, originalMax), resolveMaxBakers(configured, ramMb, cores));
        int uncapped = Math.max(1, Math.min(originalMax, coresDiv3));
        int result = Math.max(1, Math.min(cap, coresDiv3));

        SynotaCore.LOGGER.info(
                "[Synota] Diorama baker thread pool capped: {} -> {} threads (RAM={} MiB, cores={}, configCap={}).",
                uncapped, result, ramMb, cores, configured
        );
        return result;
    }

    private static long probeTotalSystemRamMb() {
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
}
