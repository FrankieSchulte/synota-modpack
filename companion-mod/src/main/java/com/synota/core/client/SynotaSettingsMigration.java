package com.synota.core.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraftforge.fml.loading.FMLPaths;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Versioned one-time client settings migration for ScrubNub Synota's Suite.
 *
 * <p>When a modpack update adjusts specific performance or bugfix settings inside
 * protected user config files (such as {@code options.txt}, {@code oculus.properties},
 * {@code DistantHorizons.toml}, Bliss shader settings, Streams Reflowing, or
 * Absolute AFK Cinema), bumping {@link #CURRENT_MIGRATION_VERSION} force-updates ONLY
 * those targeted keys once per version while preserving all unrelated player tweaks.
 *
 * <p>On subsequent launches at the same migration version, nothing is touched so players
 * remain free to customize their settings manually.
 */
public final class SynotaSettingsMigration {
    public static final int CURRENT_MIGRATION_VERSION = 4; // v0.9.36 DH verticalQuality=HIGH (fixes sky-island ocean pillars)

    private static final String[] DH_IGNORED_LANTERNVINE_BLOCKS = {
            "eternal_starlight:hanging_sacred_lanternvine",
            "eternal_starlight:hanging_sacred_lanternvine_plant",
            "eternal_starlight:sacred_lanternvine",
            "eternal_starlight:sacred_lanternvine_plant"
    };

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String STAMP_FILENAME = "synota-migrations.json";

    private static volatile boolean pendingLiveSync = false;
    private static volatile boolean blissUpdatedThisLaunch = false;
    private static volatile int appliedFromVersion = 0;

    private SynotaSettingsMigration() {
    }

    /**
     * Phase 1: Called early during client mod construction (before most mods read their
     * config files from disk) so Streams Reflowing, AFK Cinema, Oculus, and DH
     * immediately pick up migrated values on the very first launch after an update.
     */
    public static void runEarlyFileMigrations() {
        int current = readMigrationVersion();
        if (current >= CURRENT_MIGRATION_VERSION) {
            return;
        }
        appliedFromVersion = current;
        pendingLiveSync = true;
        Path gameDir = FMLPaths.GAMEDIR.get();
        Path cfgDir = FMLPaths.CONFIGDIR.get();

        SynotaCore.LOGGER.info(
                "[Synota] Running one-time client settings migration v{} -> v{}...",
                current, CURRENT_MIGRATION_VERSION
        );

        if (current < 1) {
            migrateV1Files(gameDir, cfgDir);
        }
        if (current < 2) {
            migrateV2Files(gameDir, cfgDir);
        }
        if (current < 3) {
            migrateV3Files(cfgDir);
        }
        if (current < 4) {
            migrateV4Files(cfgDir);
        }
    }

    /**
     * Phase 2: Called once on TitleScreen init (after Minecraft has loaded options.txt and
     * initialized OpenGL / Oculus / Distant Horizons) to sync live in-memory options and
     * stamp the migration as complete.
     */
    public static void runLiveOptionsSyncIfPending() {
        if (!pendingLiveSync) {
            return;
        }
        pendingLiveSync = false;

        try {
            if (appliedFromVersion < 1) {
                migrateV1Live();
            }
            if (appliedFromVersion < 3) {
                migrateV3Live();
            }
            if (appliedFromVersion < 4) {
                migrateV4Live();
            }
            if (blissUpdatedThisLaunch) {
                reloadBlissIfActive();
            }
            writeMigrationVersion(CURRENT_MIGRATION_VERSION);
            SynotaCore.LOGGER.info("[Synota] Client settings migration v{} complete.", CURRENT_MIGRATION_VERSION);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Live settings migration encountered an issue: {}", t.toString());
        }
    }

    private static void migrateV1Files(Path gameDir, Path cfgDir) {
        // 1. Vanilla options.txt (also synced live in Phase 2 since MC loads options.txt early)
        updateColonOptions(gameDir.resolve("options.txt"), new String[][]{
                {"enableVsync", "false"},
                {"renderDistance", "8"},
                {"simulationDistance", "8"},
        });

        // 2. Oculus shadow distance cap
        updateEqualsProperties(cfgDir.resolve("oculus.properties"), new String[][]{
                {"maxShadowRenderDistance", "8"},
        }, false);

        // 3. Bliss shader volumetric fog / cloud quality / DH shadowmap tuning
        blissUpdatedThisLaunch = updateEqualsProperties(
                gameDir.resolve("shaderpacks").resolve("Bliss_v2.1.2_(Chocapic13_Shaders_edit).zip.txt"),
                new String[][]{
                        {"VL_SAMPLES", "8"},
                        {"CLOUDS_QUALITY", "0.5"},
                        {"DISTANT_HORIZONS_SHADOWMAP", "false"},
                },
                false
        );

        // 4. Distant Horizons zoom quality + sensible HIGH radius/quality cap
        migrateDhTomlV1(cfgDir.resolve("DistantHorizons.toml"));

        // 5. Streams Reflowing bubbles re-enabled
        updateEqualsProperties(cfgDir.resolve("streamsreflowing-client.properties"), new String[][]{
                {"streamBubbles", "2"},
        }, false);

        // 6. Absolute AFK Cinema safer defaults (regex-safe for JSONC files with // comments)
        migrateAfkCinemaV1(cfgDir.resolve("absoluteafkcinema-client.json"));

        // 7. Local PlayerRevive client/SP config if present
        migratePlayerReviveV1(cfgDir.resolve("playerrevive.json"));
    }

    private static void migrateV2Files(Path gameDir, Path cfgDir) {
        // 1. Bliss shader ~2x underwater visibility (preserves blue-green R:G:B ratio, clears murky dirt scatter)
        boolean updatedBliss = updateEqualsProperties(
                gameDir.resolve("shaderpacks").resolve("Bliss_v2.1.2_(Chocapic13_Shaders_edit).zip.txt"),
                new String[][]{
                        {"Dirt_Amount", "0.04"},
                        {"Water_Absorb_R", "0.13"},
                        {"Water_Absorb_G", "0.0275"},
                        {"Water_Absorb_B", "0.005"},
                },
                false
        );
        if (updatedBliss) {
            blissUpdatedThisLaunch = true;
        }

        // 2. AmbientFog ~2x underwater visibility for players with shaders off
        migrateAmbientFogUnderwaterV2(cfgDir.resolve("ambientfog").resolve("biome_fog.json"));
        migrateAmbientFogUnderwaterV2(cfgDir.resolve("ambientfog").resolve("presets").resolve("Synota Frontier.json"));
    }

    private static void migrateV3Files(Path cfgDir) {
        // Append Eternal Starlight sacred lanternvine blocks to DH ignoredRenderBlockCsv
        Path dhPath = cfgDir.resolve("DistantHorizons.toml");
        if (!Files.exists(dhPath)) return;
        try {
            String content = Files.readString(dhPath, StandardCharsets.UTF_8);
            Pattern p = Pattern.compile("(?m)^(\\s*ignoredRenderBlockCsv\\s*=\\s*\")([^\"]*)(\")");
            Matcher m = p.matcher(content);
            if (m.find()) {
                String merged = appendMissingCsvEntries(m.group(2), DH_IGNORED_LANTERNVINE_BLOCKS);
                if (!merged.equals(m.group(2))) {
                    String updated = m.replaceFirst(Matcher.quoteReplacement(m.group(1) + merged + m.group(3)));
                    Files.writeString(dhPath, updated, StandardCharsets.UTF_8);
                }
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed migrating DistantHorizons.toml ignoredRenderBlockCsv: {}", t.getMessage());
        }
    }

    private static void migrateV3Live() {
        String cur = getDhStringConfigEntry(
                "com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Culling",
                "ignoredRenderBlockCsv"
        );
        if (cur != null) {
            String merged = appendMissingCsvEntries(cur, DH_IGNORED_LANTERNVINE_BLOCKS);
            if (!merged.equals(cur)) {
                setDhConfigEntry(
                        "com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Culling",
                        "ignoredRenderBlockCsv",
                        merged
                );
            }
        }
    }

    private static void migrateV4Files(Path cfgDir) {
        // Upgrade DH verticalQuality to HIGH (if currently HEIGHT_MAP / LOW / MEDIUM) so hollow
        // floating sky islands (terralith:skylands_winter) never stretch down into the ocean at low LOD.
        Path dhPath = cfgDir.resolve("DistantHorizons.toml");
        if (!Files.exists(dhPath)) return;
        try {
            String content = Files.readString(dhPath, StandardCharsets.UTF_8);
            Matcher m = Pattern.compile("(?m)^\\s*verticalQuality\\s*=\\s*\"([^\"]+)\"").matcher(content);
            if (m.find()) {
                String cur = m.group(1).trim();
                if ("HEIGHT_MAP".equalsIgnoreCase(cur) || "LOW".equalsIgnoreCase(cur) || "MEDIUM".equalsIgnoreCase(cur)) {
                    String updated = replaceTomlValue(content, "verticalQuality", "\"HIGH\"");
                    if (!updated.equals(content)) {
                        Files.writeString(dhPath, updated, StandardCharsets.UTF_8);
                    }
                }
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed migrating DistantHorizons.toml verticalQuality: {}", t.getMessage());
        }
    }

    private static void migrateV4Live() {
        String cur = getDhEnumConfigName(
                "com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality",
                "verticalQuality"
        );
        if ("HEIGHT_MAP".equalsIgnoreCase(cur) || "LOW".equalsIgnoreCase(cur) || "MEDIUM".equalsIgnoreCase(cur)) {
            setDhEnumConfigEntry(
                    "com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality",
                    "verticalQuality",
                    "HIGH"
            );
        }
    }

    private static String getDhEnumConfigName(String className, String fieldName) {
        try {
            Class<?> cls = Class.forName(className);
            Object entry = cls.getField(fieldName).get(null);
            if (entry == null) return null;
            Object val = entry.getClass().getMethod("get").invoke(entry);
            return (val instanceof Enum<?> e) ? e.name() : (val != null ? val.toString() : null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String appendMissingCsvEntries(String csv, String[] additions) {
        StringBuilder sb = new StringBuilder(csv == null ? "" : csv.trim());
        for (String item : additions) {
            if (sb.indexOf(item) == -1) {
                if (!sb.isEmpty()) sb.append(',');
                sb.append(item);
            }
        }
        return sb.toString();
    }

    private static String getDhStringConfigEntry(String className, String fieldName) {
        try {
            Class<?> cls = Class.forName(className);
            Object entry = cls.getField(fieldName).get(null);
            if (entry == null) return null;
            Object val = entry.getClass().getMethod("get").invoke(entry);
            return (val instanceof String s) ? s : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void migrateAmbientFogUnderwaterV2(Path path) {
        if (!Files.exists(path)) return;
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            String updated = content
                    .replace("\"underwaterFogDensity\": 1.0,", "\"underwaterFogDensity\": 0.5,")
                    .replace("\"underwaterFogEndDistance\": 96.0,", "\"underwaterFogEndDistance\": 192.0,");
            if (!updated.equals(content)) {
                Files.writeString(path, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed migrating {}: {}", path.getFileName(), t.getMessage());
        }
    }

    private static void migrateV1Live() {
        // Sync live Minecraft Options so the very first session uses VSync OFF + Render/Sim 8
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.options != null) {
            Options opts = mc.options;
            opts.enableVsync().set(false);
            opts.renderDistance().set(8);
            opts.simulationDistance().set(8);
            opts.save();
        }

        // Sync live Distant Horizons entries
        setDhConfigEntry("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality",
                "maxZoomQualityIncrease", 6);
        setDhConfigEntry("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Texture",
                "maxTexturedLodDetailLevel", 4);
        Integer curDhRadius = getDhIntConfigEntry(
                "com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality",
                "lodChunkRenderDistanceRadius"
        );
        if (curDhRadius != null && curDhRadius > 160) {
            setDhConfigEntry("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality",
                    "lodChunkRenderDistanceRadius", 144);
            setDhEnumConfigEntry("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality",
                    "horizontalQuality", "MEDIUM");
            setDhEnumConfigEntry("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality",
                    "verticalQuality", "MEDIUM");
        }

        // Sync live Oculus maxShadowRenderDistance = 8
        syncOculusLiveV1();
    }

    private static void syncOculusLiveV1() {
        String[] irisClasses = {"net.irisshaders.iris.Iris", "net.coderbot.iris.Iris"};
        for (String clsName : irisClasses) {
            try {
                Class<?> irisCls = Class.forName(clsName);
                Object irisCfg = irisCls.getMethod("getIrisConfig").invoke(null);
                if (irisCfg != null) {
                    try {
                        irisCfg.getClass().getMethod("setMaxShadowRenderDistance", int.class).invoke(irisCfg, 8);
                    } catch (NoSuchMethodException ignored) {
                    }
                    try {
                        irisCfg.getClass().getMethod("save").invoke(irisCfg);
                    } catch (NoSuchMethodException ignored) {
                    }
                }
                return;
            } catch (ClassNotFoundException ignored) {
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] Live Oculus migration sync skipped: {}", t.toString());
                return;
            }
        }
    }

    private static void reloadBlissIfActive() {
        String[] irisClasses = {"net.irisshaders.iris.Iris", "net.coderbot.iris.Iris"};
        for (String clsName : irisClasses) {
            try {
                Class<?> irisCls = Class.forName(clsName);
                Object irisCfg = irisCls.getMethod("getIrisConfig").invoke(null);
                if (irisCfg != null) {
                    Object enabled = irisCfg.getClass().getMethod("areShadersEnabled").invoke(irisCfg);
                    Object packOpt = irisCfg.getClass().getMethod("getShaderPackName").invoke(irisCfg);
                    if (Boolean.TRUE.equals(enabled) && packOpt != null && packOpt.toString().contains("Bliss")) {
                        irisCls.getMethod("reload").invoke(null);
                    }
                }
                return;
            } catch (ClassNotFoundException ignored) {
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] Live Bliss shader reload skipped: {}", t.toString());
                return;
            }
        }
    }

    private static void migrateDhTomlV1(Path path) {
        if (!Files.exists(path)) return;
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            String updated = replaceTomlValue(content, "maxZoomQualityIncrease", "6");
            updated = replaceTomlValue(updated, "maxTexturedLodDetailLevel", "4");

            // Only scale down players who were on the heavy 256 / HIGH / HIGH tier
            Matcher rm = Pattern.compile("(?m)^\\s*lodChunkRenderDistanceRadius\\s*=\\s*(\\d+)").matcher(updated);
            if (rm.find()) {
                int radius = Integer.parseInt(rm.group(1));
                if (radius > 160) {
                    updated = replaceTomlValue(updated, "lodChunkRenderDistanceRadius", "144");
                    updated = replaceTomlValue(updated, "horizontalQuality", "\"MEDIUM\"");
                    updated = replaceTomlValue(updated, "verticalQuality", "\"MEDIUM\"");
                }
            }
            if (!updated.equals(content)) {
                Files.writeString(path, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed migrating DistantHorizons.toml: {}", t.getMessage());
        }
    }

    private static void migrateAfkCinemaV1(Path path) {
        if (!Files.exists(path)) return;
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            String updated = content;
            updated = updated.replaceFirst("(?m)(\"idleSeconds\"\\s*:\\s*)\\d+", "${1}180");
            updated = updated.replaceFirst("(?m)(\"onDamage\"\\s*:\\s*)\"[^\"]+\"", "${1}\"STOP\"");
            updated = updated.replaceFirst("(?m)(\"interruptOnMonster\"\\s*:\\s*)(true|false)", "${1}true");
            if (!updated.equals(content)) {
                Files.writeString(path, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed migrating absoluteafkcinema-client.json: {}", t.getMessage());
        }
    }

    private static void migratePlayerReviveV1(Path path) {
        if (!Files.exists(path)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.has("bleeding") && root.get("bleeding").isJsonObject()) {
                root.getAsJsonObject("bleeding").addProperty("hasShaderEffect", false);
            }
            if (root.has("sounds") && root.get("sounds").isJsonObject()) {
                JsonObject sounds = root.getAsJsonObject("sounds");
                if (sounds.has("death") && sounds.get("death").isJsonObject()) {
                    sounds.getAsJsonObject("death").addProperty("volume", 0.0);
                }
            }
            Files.writeString(path, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed migrating playerrevive.json: {}", t.getMessage());
        }
    }

    private static void updateColonOptions(Path path, String[][] pairs) {
        if (!Files.exists(path)) return;
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            String updated = content;
            for (String[] kv : pairs) {
                Pattern p = Pattern.compile("(?m)^" + Pattern.quote(kv[0]) + ":.*$");
                Matcher m = p.matcher(updated);
                if (m.find()) {
                    updated = m.replaceFirst(Matcher.quoteReplacement(kv[0] + ":" + kv[1]));
                } else {
                    String sep = updated.endsWith("\n") || updated.isEmpty() ? "" : "\n";
                    updated = updated + sep + kv[0] + ":" + kv[1] + "\n";
                }
            }
            if (!updated.equals(content)) {
                Files.writeString(path, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed migrating options.txt: {}", t.getMessage());
        }
    }

    private static boolean updateEqualsProperties(Path path, String[][] pairs, boolean createIfMissing) {
        if (!Files.exists(path) && !createIfMissing) return false;
        try {
            String content = Files.exists(path) ? Files.readString(path, StandardCharsets.UTF_8) : "";
            String updated = content;
            for (String[] kv : pairs) {
                Pattern p = Pattern.compile("(?m)^" + Pattern.quote(kv[0]) + "=.*$");
                Matcher m = p.matcher(updated);
                if (m.find()) {
                    updated = m.replaceFirst(Matcher.quoteReplacement(kv[0] + "=" + kv[1]));
                } else {
                    String sep = updated.endsWith("\n") || updated.isEmpty() ? "" : "\n";
                    updated = updated + sep + kv[0] + "=" + kv[1] + "\n";
                }
            }
            if (!updated.equals(content)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, updated, StandardCharsets.UTF_8);
                return true;
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed migrating {}: {}", path.getFileName(), t.getMessage());
        }
        return false;
    }

    private static String replaceTomlValue(String content, String key, String value) {
        Pattern p = Pattern.compile("(?m)^(\\s*" + Pattern.quote(key) + "\\s*=\\s*).*$");
        Matcher m = p.matcher(content);
        if (m.find()) {
            return m.replaceFirst(Matcher.quoteReplacement(m.group(1) + value));
        }
        return content;
    }

    private static Integer getDhIntConfigEntry(String className, String fieldName) {
        try {
            Class<?> cls = Class.forName(className);
            Object entry = cls.getField(fieldName).get(null);
            if (entry == null) return null;
            Object val = entry.getClass().getMethod("get").invoke(entry);
            return (val instanceof Number n) ? n.intValue() : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void setDhConfigEntry(String className, String fieldName, Object value) {
        try {
            Class<?> cls = Class.forName(className);
            Object entry = cls.getField(fieldName).get(null);
            if (entry == null) return;
            for (Method m : entry.getClass().getMethods()) {
                if ("set".equals(m.getName()) && m.getParameterCount() == 1) {
                    m.invoke(entry, value);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void setDhEnumConfigEntry(String className, String fieldName, String enumConstName) {
        try {
            Class<?> cls = Class.forName(className);
            Object entry = cls.getField(fieldName).get(null);
            if (entry == null) return;
            Object cur = entry.getClass().getMethod("get").invoke(entry);
            if (cur != null && cur.getClass().isEnum()) {
                Enum<?> target = Enum.valueOf((Class<? extends Enum>) cur.getClass(), enumConstName);
                for (Method m : entry.getClass().getMethods()) {
                    if ("set".equals(m.getName()) && m.getParameterCount() == 1) {
                        m.invoke(entry, target);
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static int readMigrationVersion() {
        Path stamp = FMLPaths.CONFIGDIR.get().resolve(STAMP_FILENAME);
        if (!Files.exists(stamp)) return 0;
        try {
            JsonObject obj = JsonParser.parseString(Files.readString(stamp, StandardCharsets.UTF_8)).getAsJsonObject();
            if (obj.has("perfMigrationVersion") && obj.get("perfMigrationVersion").isJsonPrimitive()) {
                return obj.get("perfMigrationVersion").getAsInt();
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private static void writeMigrationVersion(int version) {
        Path stamp = FMLPaths.CONFIGDIR.get().resolve(STAMP_FILENAME);
        try {
            JsonObject obj = new JsonObject();
            obj.addProperty("perfMigrationVersion", version);
            Files.createDirectories(stamp.getParent());
            Files.writeString(stamp, GSON.toJson(obj) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed saving migration stamp: {}", t.getMessage());
        }
    }
}
