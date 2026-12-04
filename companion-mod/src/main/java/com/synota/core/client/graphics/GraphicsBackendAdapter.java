package com.synota.core.client.graphics;

import com.synota.core.client.HardwareGraphicsPresetManager.Preset;
import com.synota.core.client.graphics.HardwareProfile.GraphicsBudget;

import java.nio.file.Path;

/**
 * Clean pluggable adapter contract for 1.21.1 NeoForge rendering backends
 * (Sodium 0.8+, Iris + Bliss Shaders, Voxy LODs, Voxy Server Side, and Particular).
 */
public interface GraphicsBackendAdapter {
    /** Short stable identifier (e.g. "sodium", "iris", "voxy", "vss", "particular"). */
    String id();

    /** Human-readable backend name for logs and tooltips. */
    String displayName();

    /** Returns true if the corresponding mod is loaded (or its config file exists). */
    boolean isAvailable(Path gameDir);

    /** Applies the selected Synota graphics preset with multi-dimensional hardware guardrails. */
    void applyPreset(Path gameDir, Preset preset, HardwareProfile profile, GraphicsBudget budget);
}
