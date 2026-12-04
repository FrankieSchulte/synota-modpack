package com.synota.core.client.graphics;

import com.synota.core.SynotaCore;
import com.synota.core.client.HardwareGraphicsPresetManager.Preset;
import com.synota.core.client.graphics.HardwareProfile.GraphicsBudget;
import net.neoforged.fml.ModList;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Optional Particular visual-effects config adapter ({@code config/particular-common.toml}).
 * Toggles {@code fireflies}, {@code fallingLeaves}, {@code rainRipples}, {@code cascadeMist},
 * and {@code footstepDust} off on LOW and on for MEDIUM/HIGH. Silently no-ops if absent.
 */
public final class ParticularConfigAdapter implements GraphicsBackendAdapter {
    private static final Set<String> EXTRA_EFFECT_KEYS = Set.of(
            "fireflies",
            "fallingLeaves",
            "rainRipples",
            "cascadeMist",
            "footstepDust"
    );

    private static final Set<String> ALWAYS_OFF_MOB_KEYS = Set.of(
            "mobBreath",
            "mobDust"
    );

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
    public void applyPreset(Path gameDir, Preset preset, HardwareProfile profile, GraphicsBudget budget) {
        if (!isAvailable(gameDir)) return;
        Path tomlPath = gameDir.resolve("config/particular-common.toml");
        boolean enableExtraEffects = preset != Preset.LOW;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(tomlPath, StandardCharsets.UTF_8));
            boolean changed = false;
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                String rawKey = line.substring(0, eq);
                String trimmedKey = rawKey.trim();
                if (EXTRA_EFFECT_KEYS.contains(trimmedKey) || ALWAYS_OFF_MOB_KEYS.contains(trimmedKey)) {
                    int indentEnd = 0;
                    while (indentEnd < line.length() && Character.isWhitespace(line.charAt(indentEnd))) {
                        indentEnd++;
                    }
                    String indent = line.substring(0, indentEnd);
                    boolean value = !ALWAYS_OFF_MOB_KEYS.contains(trimmedKey) && enableExtraEffects;
                    String updated = indent + trimmedKey + " = " + value;
                    if (!updated.equals(line)) {
                        lines.set(i, updated);
                        changed = true;
                    }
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
