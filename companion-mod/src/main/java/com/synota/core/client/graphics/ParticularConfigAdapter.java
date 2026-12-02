package com.synota.core.client.graphics;

import com.synota.core.SynotaCore;
import com.synota.core.client.HardwareGraphicsPresetManager.Preset;
import net.neoforged.fml.ModList;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Optional Particular visual-effects config adapter ({@code config/particular-common.toml}).
 * Silently no-ops if Particular is not installed.
 */
public final class ParticularConfigAdapter implements GraphicsBackendAdapter {
    @Override
    public String id() {
        return "particular";
    }

    @Override
    public String displayName() {
        return "Particular";
    }

    @Override
    public boolean isAvailable(Path gameDir) {
        return ModList.get().isLoaded("particular")
                && Files.exists(gameDir.resolve("config/particular-common.toml"));
    }

    @Override
    public void applyPreset(Path gameDir, Preset preset, boolean isMacOs, boolean isAppleSilicon) {
        if (!isAvailable(gameDir)) return;
        Path tomlPath = gameDir.resolve("config/particular-common.toml");
        boolean enableHeavy = preset == Preset.HIGH;
        boolean enableMedium = preset != Preset.LOW;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(tomlPath, StandardCharsets.UTF_8));
            boolean changed = false;
            for (int i = 0; i < lines.size(); i++) {
                String trimmed = lines.get(i).trim();
                if (trimmed.startsWith("fallingLeaves =")) {
                    lines.set(i, "fallingLeaves = " + enableMedium);
                    changed = true;
                } else if (trimmed.startsWith("waterSplash =") || trimmed.startsWith("cascades =")) {
                    String key = trimmed.substring(0, trimmed.indexOf('=')).trim();
                    lines.set(i, key + " = " + enableHeavy);
                    changed = true;
                }
            }
            if (changed) {
                Files.write(tomlPath, lines, StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Optional Particular preset update skipped: {}", t.getMessage());
        }
    }
}
