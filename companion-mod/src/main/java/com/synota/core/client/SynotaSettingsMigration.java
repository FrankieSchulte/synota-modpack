package com.synota.core.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.core.SynotaCore;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One-time versioned client settings migrations for NeoForge 1.21.1 installs
 * (runs early on client startup before video/audio/keybind initialization).
 *
 * <p>Migrates safe defaults into protected client config files once per schema bump
 * without clobbering user preferences on subsequent launches.
 */
public final class SynotaSettingsMigration {
    private static final String MARKER_V1 = "config/synota_nf21_migration_v1.marker";
    private static final String MARKER_V2 = "config/synota_nf21_migration_v2.marker";
    private static final String MARKER_V3 = "config/synota_nf21_migration_v3.marker";
    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();

    private SynotaSettingsMigration() {}

    public static void runEarlyFileMigrations() {
        Path gameDir = FMLPaths.GAMEDIR.get();
        runMigrationV1(gameDir);
        runMigrationV2(gameDir);
        runMigrationV3(gameDir);
    }

    private static void runMigrationV1(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V1);
        if (Files.exists(marker)) return;

        try {
            migrateVanillaOptions(gameDir.resolve("options.txt"));
            migrateIrisDefaults(gameDir.resolve("config/iris.properties"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v1\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v1.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v1 skipped: {}", t.getMessage());
        }
    }

    /**
     * v2 polish migration (applies cleanly once on existing Prism installs whose protected configs
     * were seeded during alpha1):
     * - Suppresses Dusty Decorations 2.0 update popup (configSchemaVersion = 1)
     * - Hides Streams Reflowing loading notice that overlapped bottom-left Tips
     * - Disables FTB Chunks minimap so Diorama is the sole top-right minimap
     * - Disables Epic Fight first_person_model (eliminates corner shoulder/arm clipping)
     * - Smooths Atmospherics biome_fog.json distances, transition tau, and disables airHaze
     */
    private static void runMigrationV2(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V2);
        if (Files.exists(marker)) return;

        try {
            migrateDustyDecorations(gameDir.resolve("config/dustydecorations-client.toml"));
            migrateStreamsReflowing(gameDir.resolve("config/streamsreflowing-client.properties"));
            migrateFtbChunksMinimap(gameDir.resolve("config/ftbchunks-client.snbt"), true);
            migrateFtbChunksMinimap(gameDir.resolve("local/ftbchunks-client.snbt"), false);
            migrateEpicFightFirstPerson(gameDir.resolve("config/epicfight-client.toml"));
            migrateAmbientFog(gameDir.resolve("config/ambientfog/biome_fog.json"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v2\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v2.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v2 skipped: {}", t.getMessage());
        }
    }

    /**
     * v3 polish & stability migration:
     * - Disables Diorama experimental gpuBaking (fixes GPU mismatch notice + native LWJGL OOM crash)
     * - Excludes CuriosScreen / CuriosScreenV2 from Inventory Tabs (fixes Curios cosmetics click NPE)
     * - Disables Valhelsia Structures missing-Furniture popup (furniture_warning = false)
     * - Disables 1st-person Cold Breath (Particular) and restricts underwater drowning bubbles to 3rd-person
     *   (Subtle Effects) so near-camera translucent particles don't clip Bliss Shaders' hand depth check
     * - Ensures Silent Gear & Enigmatic Legacy+ starter inventory items stay disabled on existing profiles
     */
    private static void runMigrationV3(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V3);
        if (Files.exists(marker)) return;

        try {
            migrateDioramaGpuBaking(gameDir.resolve("diorama/config.json"));
            migrateInventoryTabsCuriosExclusion(gameDir.resolve("config/inventory_tabs.json"));
            migrateValhelsiaWarning(gameDir.resolve("config/valhelsia_structures-client.toml"));
            migrateParticularFirstPersonBreath(gameDir.resolve("config/particular-common.toml"));
            migrateSubtleEffectsDrowningBubbles(gameDir.resolve("config/subtle_effects/entities.toml"));
            migrateSilentGearStarterItems(gameDir.resolve("config/silentgear-common.toml"));
            migrateEnigmaticStarterItems(gameDir.resolve("config/enigmaticlegacyplus-server.toml"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v3\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v3.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v3 skipped: {}", t.getMessage());
        }
    }

    private static void migrateDioramaGpuBaking(Path file) {
        if (!Files.exists(file)) return;
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonElement parsed = JsonParser.parseString(raw);
            if (!parsed.isJsonObject()) return;
            JsonObject doc = parsed.getAsJsonObject();
            if (!doc.has("gpuBaking") || doc.get("gpuBaking").getAsBoolean()) {
                doc.addProperty("gpuBaking", false);
                Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateInventoryTabsCuriosExclusion(Path file) {
        if (!Files.exists(file)) return;
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonElement parsed = JsonParser.parseString(raw);
            if (!parsed.isJsonObject()) return;
            JsonObject doc = parsed.getAsJsonObject();
            JsonArray arr = (doc.has("excludeScreens") && doc.get("excludeScreens").isJsonArray())
                    ? doc.getAsJsonArray("excludeScreens")
                    : new JsonArray();
            boolean changed = !doc.has("excludeScreens");
            for (String cls : new String[]{
                    "top.theillusivec4.curios.client.gui.CuriosScreen",
                    "top.theillusivec4.curios.client.gui.CuriosScreenV2"
            }) {
                boolean present = false;
                for (JsonElement el : arr) {
                    if (el.isJsonPrimitive() && cls.equals(el.getAsString())) {
                        present = true;
                        break;
                    }
                }
                if (!present) {
                    arr.add(cls);
                    changed = true;
                }
            }
            if (changed) {
                doc.add("excludeScreens", arr);
                Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateValhelsiaWarning(Path file) {
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, "furniture_warning = false\n", StandardCharsets.UTF_8);
                return;
            }
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content.replaceAll("furniture_warning\\s*=\\s*true\\b", "furniture_warning = false");
            if (!updated.contains("furniture_warning")) {
                updated = updated + (updated.endsWith("\n") ? "" : "\n") + "furniture_warning = false\n";
            }
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateParticularFirstPersonBreath(Path file) {
        if (!Files.exists(file)) return;
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content.replaceAll("firstPersonBreath\\s*=\\s*true\\b", "firstPersonBreath = false");
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateSubtleEffectsDrowningBubbles(Path file) {
        if (!Files.exists(file)) return;
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content;
            if (updated.contains("drowningBubblesDisplayType")) {
                updated = updated.replaceAll(
                        "drowningBubblesDisplayType\\s*=\\s*\"DEFAULT\"",
                        "drowningBubblesDisplayType = \"THIRD_PERSON_ONLY\""
                );
            } else if (updated.contains("[humanoids]")) {
                updated = updated.replace(
                        "[humanoids]",
                        "[humanoids]\ndrowningBubblesDisplayType = \"THIRD_PERSON_ONLY\""
                );
            } else {
                updated = updated + (updated.endsWith("\n") ? "" : "\n")
                        + "\n[humanoids]\ndrowningBubblesDisplayType = \"THIRD_PERSON_ONLY\"\n";
            }
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateSilentGearStarterItems(Path file) {
        if (!Files.exists(file)) return;
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content
                    .replaceAll("spawn_with_starter_blueprints\\s*=\\s*true\\b", "spawn_with_starter_blueprints = false")
                    .replaceAll("spawn_with_material_book\\s*=\\s*true\\b", "spawn_with_material_book = false");
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateEnigmaticStarterItems(Path file) {
        if (!Files.exists(file)) return;
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content.replaceAll("giveStarterGear\\s*=\\s*true\\b", "giveStarterGear = false");
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateDustyDecorations(Path file) {
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, "configSchemaVersion = 1\n", StandardCharsets.UTF_8);
                return;
            }
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content.replaceAll("configSchemaVersion\\s*=\\s*0\\b", "configSchemaVersion = 1");
            if (!updated.contains("configSchemaVersion")) {
                updated = updated + (updated.endsWith("\n") ? "" : "\n") + "configSchemaVersion = 1\n";
            }
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateStreamsReflowing(Path file) {
        if (!Files.exists(file)) return;
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content.replace("loadingNotice=true", "loadingNotice=false");
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateFtbChunksMinimap(Path file, boolean createIfMissing) {
        try {
            if (!Files.exists(file)) {
                if (!createIfMissing) return;
                Files.createDirectories(file.getParent());
                Files.writeString(file, "{\n\tminimap: {\n\t\tenabled: false\n\t}\n}\n", StandardCharsets.UTF_8);
                return;
            }
            String content = Files.readString(file, StandardCharsets.UTF_8);
            // Flip minimap -> enabled: true to enabled: false inside minimap block
            String updated = content.replaceAll(
                    "(minimap\\s*:\\s*\\{[^{}]*?enabled\\s*:\\s*)true\\b",
                    "$1false"
            );
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateEpicFightFirstPerson(Path file) {
        if (!Files.exists(file)) return;
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content.replaceAll("first_person_model\\s*=\\s*true\\b", "first_person_model = false");
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateAmbientFog(Path file) {
        if (!Files.exists(file)) return;
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonElement parsed = JsonParser.parseString(raw);
            if (!parsed.isJsonObject()) return;
            JsonObject doc = parsed.getAsJsonObject();

            doc.addProperty("transitionColorTau", 4.0);
            doc.addProperty("transitionDistanceTau", 4.0);
            doc.addProperty("airHazeEnabled", false);
            if (doc.has("globalFogStartDistance") && doc.get("globalFogStartDistance").isJsonPrimitive()) {
                doc.addProperty("globalFogStartDistance", Math.max(56.0, doc.get("globalFogStartDistance").getAsDouble()));
            }
            if (doc.has("globalFogEndDistance") && doc.get("globalFogEndDistance").isJsonPrimitive()) {
                doc.addProperty("globalFogEndDistance", Math.max(320.0, doc.get("globalFogEndDistance").getAsDouble()));
            }

            if (doc.has("biomes") && doc.get("biomes").isJsonObject()) {
                JsonObject biomes = doc.getAsJsonObject("biomes");
                for (Map.Entry<String, JsonElement> entry : biomes.entrySet()) {
                    if (!entry.getValue().isJsonObject()) continue;
                    JsonObject b = entry.getValue().getAsJsonObject();
                    String bl = entry.getKey().toLowerCase(Locale.ROOT);

                    boolean isJungle = bl.contains("jungle") || bl.contains("rainforest") || bl.contains("tropical") || bl.contains("bamboo") || bl.contains("guiana");
                    boolean isArid = bl.contains("badland") || bl.contains("mesa") || bl.contains("desert") || bl.contains("savanna") || bl.contains("outback") || bl.contains("dunes") || bl.contains("canyon") || bl.contains("red_rock") || bl.contains("atacama") || bl.contains("mojave");
                    boolean isMoody = bl.contains("swamp") || bl.contains("bayou") || bl.contains("marsh") || bl.contains("bog") || bl.contains("fen") || bl.contains("nether") || bl.contains("basalt") || bl.contains("crimson") || bl.contains("warped") || bl.contains("soul") || bl.contains("incendium") || bl.contains("deep_dark") || bl.contains("sculk") || bl.contains("witch") || bl.contains("pale") || bl.contains("undergarden") || bl.contains("dark_forest");

                    double origSd = getDouble(b, "startDistance", 56.0);
                    double origEd = getDouble(b, "endDistance", 320.0);
                    double origFd = getDouble(b, "fogDensity", 0.7);

                    double newSd;
                    double newEd;
                    double newFd;
                    if (isJungle) {
                        newSd = Math.max(52.0, Math.min(72.0, 52.0 + Math.max(0.0, origSd) * 0.45));
                        newEd = Math.max(320.0, origEd);
                        newFd = Math.min(origFd, 0.58);
                    } else if (isArid) {
                        newSd = Math.max(62.0, Math.min(88.0, 62.0 + Math.max(0.0, origSd) * 0.4));
                        newEd = Math.max(310.0, origEd);
                        newFd = Math.min(origFd, 0.55);
                    } else if (isMoody) {
                        newSd = Math.max(44.0, Math.min(68.0, 44.0 + Math.max(0.0, origSd) * 0.45));
                        newEd = Math.max(250.0, origEd);
                        newFd = Math.min(origFd, 0.68);
                    } else {
                        newSd = Math.max(58.0, origSd);
                        newEd = Math.max(320.0, origEd);
                        newFd = Math.min(origFd, 0.60);
                    }

                    b.addProperty("startDistance", Math.round(newSd * 100.0) / 100.0);
                    b.addProperty("endDistance", Math.round(Math.max(newEd, newSd + 180.0) * 100.0) / 100.0);
                    b.addProperty("fogDensity", Math.round(newFd * 1000.0) / 1000.0);

                    double nsd = getDouble(b, "nightStartDistance", 32.0);
                    double ned = getDouble(b, "nightEndDistance", 200.0);
                    double nfd = getDouble(b, "nightFogDensity", 0.75);
                    b.addProperty("nightStartDistance", Math.round(Math.max(32.0, nsd) * 100.0) / 100.0);
                    b.addProperty("nightEndDistance", Math.round(Math.max(200.0, ned) * 100.0) / 100.0);
                    b.addProperty("nightFogDensity", Math.round(Math.min(nfd, 0.72) * 1000.0) / 1000.0);

                    if (b.has("airHaze") && b.get("airHaze").isJsonObject()) {
                        b.getAsJsonObject("airHaze").addProperty("enabled", false);
                    }
                }
            }

            Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    private static double getDouble(JsonObject obj, String key, double fallback) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
            try {
                return obj.get(key).getAsDouble();
            } catch (Throwable ignored) {
            }
        }
        return fallback;
    }

    private static void migrateVanillaOptions(Path optionsTxt) {
        if (!Files.exists(optionsTxt)) return;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(optionsTxt, StandardCharsets.UTF_8));
            boolean changed = false;
            changed |= setOptionIfKeyMatches(lines, "tutorialStep", "none");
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
            boolean hasUpdateFlag = false;
            for (String line : lines) {
                if (line.startsWith("disableUpdateMessage=")) {
                    hasUpdateFlag = true;
                    break;
                }
            }
            if (!hasUpdateFlag) {
                lines.add("disableUpdateMessage=true");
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
