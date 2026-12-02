package com.synota.core.client.graphics;

import com.synota.core.client.HardwareGraphicsPresetManager.Preset;

import java.nio.file.Path;

/**
 * Clean pluggable adapter contract for 1.21.1 NeoForge rendering backends
 * (Sodium 0.6+, Iris + Bliss Shaders, Voxy LODs, and optional visual enhancers).
 * Allows exact pack config keys from Agent 5's visual/performance tuning pass
 * to be updated in a single adapter file without touching the Hardware Auto-Tuner core.
 */
public interface GraphicsBackendAdapter {
    /** Short stable identifier (e.g. "sodium", "iris", "voxy"). */
    String id();

    /** Human-readable backend name for logs and tooltips. */
    String displayName();

    /** Returns true if the corresponding mod is loaded (or its config file exists). */
    boolean isAvailable(Path gameDir);

    /** Applies the selected Synota graphics preset to this backend's config (and live runtime if supported). */
    void applyPreset(Path gameDir, Preset preset, boolean isMacOs, boolean isAppleSilicon);
}
