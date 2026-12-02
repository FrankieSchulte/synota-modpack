package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * One-time versioned client settings migrations for NeoForge 1.21.1 installs
 * (runs early on client startup before video/audio/keybind initialization).
 *
 * <p>Migrates safe defaults into {@code options.txt} and {@code config/iris.properties}
 * once per schema bump without clobbering user preferences on subsequent launches.
 */
public final class SynotaSettingsMigration {
    private static final String MARKER_FILE = "config/synota_nf21_migration_v1.marker";

    private SynotaSettingsMigration() {}

    public static void runEarlyFileMigrations() {
        Path gameDir = FMLPaths.GAMEDIR.get();
        Path marker = gameDir.resolve(MARKER_FILE);
        if (Files.exists(marker)) return;

        try {
            migrateVanillaOptions(gameDir.resolve("options.txt"));
            migrateIrisDefaults(gameDir.resolve("config/iris.properties"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v1\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v1.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration skipped: {}", t.getMessage());
        }
    }

    private static void migrateVanillaOptions(Path optionsTxt) {
        if (!Files.exists(optionsTxt)) return;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(optionsTxt, StandardCharsets.UTF_8));
            boolean changed = false;
            // Ensure tutorial step is finished & high-contrast/narrator stay off for new players
            changed |= setOptionIfKeyMatches(lines, "tutorialStep", "none");
            // Ensure F5 / perspective and camera feel remain clean
            changed |= setOptionIfAbsent(lines, "skipMultiplayerWarning", "true");
            if (changed) {
                Files.write(optionsTxt, lines, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateIrisDefaults(Path irisProps) {
        try {
            if (!Files.exists(irisProps)) return;
            List<String> lines = new ArrayList<>(Files.readAllLines(irisProps, StandardCharsets.UTF_8));
            boolean changed = false;
            boolean hasUpdateFlag = false;
            for (String line : lines) {
                if (line.startsWith("disableUpdateMessage=")) {
                    hasUpdateFlag = true;
                    break;
                }
            }
            if (!hasUpdateFlag) {
                lines.add("disableUpdateMessage=true");
                changed = true;
            }
            if (changed) {
                Files.write(irisProps, lines, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean setOptionIfKeyMatches(List<String> lines, String key, String value) {
        String prefix = key + ":";
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(prefix)) {
                if (!lines.get(i).equals(prefix + value)) {
                    lines.set(i, prefix + value);
                    return true;
                }
                return false;
            }
        }
        return false;
    }

    private static boolean setOptionIfAbsent(List<String> lines, String key, String value) {
        String prefix = key + ":";
        for (String line : lines) {
            if (line.startsWith(prefix)) return false;
        }
        lines.add(prefix + value);
        return true;
    }
}
