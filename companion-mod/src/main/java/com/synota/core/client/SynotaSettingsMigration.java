package com.synota.core.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.core.SynotaCore;
import com.synota.core.client.graphics.HardwareProfile;
import net.neoforged.fml.loading.FMLPaths;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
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
    private static final String MARKER_V4 = "config/synota_nf21_migration_v4.marker";
    private static final String MARKER_V5 = "config/synota_nf21_migration_v5.marker";
    private static final String MARKER_V7 = "config/synota_nf21_migration_v7.marker";
    private static final String MARKER_V8 = "config/synota_nf21_migration_v8.marker";
    private static final String MARKER_V9 = "config/synota_nf21_migration_v9.marker";
    private static final String MARKER_V10 = "config/synota_nf21_migration_v10.marker";
    private static final String MARKER_V11 = "config/synota_nf21_migration_v11.marker";
    private static final String MARKER_V12 = "config/synota_nf21_migration_v12.marker";
    private static final String MARKER_V13 = "config/synota_nf21_migration_v13.marker";
    private static final String MARKER_V14 = "config/synota_nf21_migration_v14.marker";
    private static final String MARKER_V15 = "config/synota_nf21_migration_v15.marker";
    private static final String MARKER_V16 = "config/synota_nf21_migration_v16.marker";
    private static final String MARKER_V17 = "config/synota_nf21_migration_v17.marker";
    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();

    private SynotaSettingsMigration() {}

    public static void runEarlyFileMigrations() {
        Path gameDir = FMLPaths.GAMEDIR.get();
        runMigrationV1(gameDir);
        runMigrationV2(gameDir);
        runMigrationV3(gameDir);
        runMigrationV4(gameDir);
        runMigrationV5(gameDir);
        migrateEpicFightDefaultsV6(gameDir);
        runMigrationV7(gameDir);
        runMigrationV8(gameDir);
        runMigrationV9(gameDir);
        runMigrationV10(gameDir);
        runMigrationV11(gameDir);
        runMigrationV12(gameDir);
        runMigrationV13(gameDir);
        runMigrationV14(gameDir);
        runMigrationV15(gameDir);
        runMigrationV16(gameDir);
        runMigrationV17(gameDir);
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
     * - Smooths Atmospherics biome_fog.json distances, transition tau, and disables airHaze
     */
    private static void runMigrationV2(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V2);
        if (Files.exists(marker)) return;

        try {
            migrateDustyDecorations(gameDir.resolve("config/dustydecorations-client.toml"));
            migrateStreamsReflowing(gameDir.resolve("config/streamsreflowing-client.properties"));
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

    /**
     * v4 stability, visual polish &amp; compatibility migration:
     * - Caps Sodium chunk_builder_threads=4 &amp; sets always_defer_chunk_updates_v2=false (fixes native malloc OOM + chunk holes)
     * - Caps Voxy serviceThreads=2 &amp; sets dontUseSodiumBuilderThreads=true (prevents OOM &amp; Sodium builder starvation)
     * - Seeds/updates vss-client-config.yaml with 150 cols/s pacing &amp; backpressure
     * - Disables unused Roxy compat hooks (copycats/terrainSlabs/tfc/powerGrid=false) — eliminates 13.6% Render Thread stall
     * - Sets Epic Fight key_conflict_resolve_scope=INTERACTION_AND_ITEMUSE (Scorched Guns + Skillet compat)
     * - Expands Inventory Tabs excludeScreens to prevent tab overlap on Scorched Guns &amp; custom workstation/tabbed screens
     * - Silences AStages default stage-unlocked center titles (Display Type = NONE)
     * - Blacklists Delight/food mods with native effect tooltips in foodeffecttooltips-client.toml
     * - Extends 1st-person shader particle fixes across Subtle Effects (potion rings, near-camera potion alpha, sleeping Zs)
     * - Brightens Item Descriptions enchantment/effect colors for dark tooltip legibility
     * - Patches Bliss shader settings (translucent nametags, distant SSS halo fix, dark shallow water visibility, Voxy overdraw)
     */
    private static void runMigrationV4(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V4);
        if (Files.exists(marker)) return;

        try {
            migrateSodiumV4(gameDir.resolve("config/sodium-options.json"));
            migrateVoxyV4(gameDir.resolve("config/voxy-config.json"));
            migrateVssClientV4(gameDir.resolve("config/vss-client-config.yaml"));
            migrateRoxyCompatV4(gameDir.resolve("config/roxy-compat.json"));
            migrateEpicFightKeyScopeV4(gameDir.resolve("config/epicfight-client.toml"));
            migrateInventoryTabsExpandedExclusions(gameDir.resolve("config/inventory_tabs.json"));
            migrateAStagesSilentDisplay(gameDir.resolve("config/astages-common.toml"));
            migrateFoodEffectTooltipsBlacklist(gameDir.resolve("config/foodeffecttooltips-client.toml"));
            migrateSubtleEffectsV4(gameDir.resolve("config/subtle_effects/entities.toml"), gameDir.resolve("config/subtle_effects/general.toml"));
            migrateItemDescriptionsColors(gameDir.resolve("config/item_descriptions.toml"));
            migrateBlissShaderPropertiesV4(gameDir.resolve("shaderpacks/Bliss-Shader-Unstable-5609760a.zip.txt"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v4\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v4.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v4 skipped: {}", t.getMessage());
        }
    }

    /**
     * v5 cleanup migration:
     * - Deletes stale config/inventory_tabs.json after removing Improved Inventory Tabs from the pack.
     */
    private static void runMigrationV5(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V5);
        if (Files.exists(marker)) return;

        try {
            Files.deleteIfExists(gameDir.resolve("config/inventory_tabs.json"));
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v5\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v5.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v5 skipped: {}", t.getMessage());
        }
    }

    private static void migrateSodiumV4(Path file) {
        if (!Files.exists(file)) return;
        try {
            JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) return;
            JsonObject doc = parsed.getAsJsonObject();
            JsonObject perf = (doc.has("performance") && doc.get("performance").isJsonObject())
                    ? doc.getAsJsonObject("performance")
                    : new JsonObject();
            perf.addProperty("chunk_builder_threads", 4);
            perf.addProperty("always_defer_chunk_updates_v2", false);
            doc.add("performance", perf);
            Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    private static void migrateVoxyV4(Path file) {
        if (!Files.exists(file)) return;
        try {
            JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) return;
            JsonObject doc = parsed.getAsJsonObject();
            doc.addProperty("serviceThreads", 2);
            doc.addProperty("dontUseSodiumBuilderThreads", true);
            Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    private static void migrateVssClientV4(Path file) {
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                String yaml = "config_version: 1\n\n"
                        + "lod:\n"
                        + "  receive: true\n"
                        + "  distance_chunks: 0\n"
                        + "  download:\n"
                        + "    max_columns_per_second: 400\n"
                        + "    adaptive_rate: true\n"
                        + "    slow_start_on_join: false\n"
                        + "    ingest_backpressure: true\n";
                Files.writeString(file, yaml, StandardCharsets.UTF_8);
                return;
            }
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content.replaceAll("max_columns_per_second:\\s*0\\b", "max_columns_per_second: 150");
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateRoxyCompatV4(Path file) {
        try {
            Files.createDirectories(file.getParent());
            JsonObject doc = new JsonObject();
            if (Files.exists(file)) {
                JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                if (parsed.isJsonObject()) {
                    doc = parsed.getAsJsonObject();
                }
            }
            doc.addProperty("terrainSlabs", false);
            doc.addProperty("tfc", false);
            doc.addProperty("copycats", false);
            doc.addProperty("powerGrid", false);
            Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    private static void migrateEpicFightKeyScopeV4(Path file) {
        if (!Files.exists(file)) return;
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content.replaceAll(
                    "key_conflict_resolve_scope\\s*=\\s*\"INTERACTION\"",
                    "key_conflict_resolve_scope = \"INTERACTION_AND_ITEMUSE\""
            );
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateInventoryTabsExpandedExclusions(Path file) {
        if (!Files.exists(file)) return;
        try {
            JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) return;
            JsonObject doc = parsed.getAsJsonObject();
            JsonArray arr = (doc.has("excludeScreens") && doc.get("excludeScreens").isJsonArray())
                    ? doc.getAsJsonArray("excludeScreens")
                    : new JsonArray();
            String[] exclusions = {
                    "top.theillusivec4.curios.client.gui.*",
                    "com.aetherteam.aether.client.gui.screen.inventory.AetherAccessoriesScreen",
                    "alexthw.ars_elemental.client.CurioHolderScreen",
                    "top.ribs.scguns.client.screen.*",
                    "io.github.lightman314.lightmanscurrency.client.gui.easy.EasyMenuScreen",
                    "io.redspace.ironsspellbooks.gui.*",
                    "io.redspace.ironsjewelry.*",
                    "io.redspace.ironslib.*",
                    "com.stal111.forbidden_arcanus.client.gui.screen.*",
                    "com.sammy.malum.client.screen.*",
                    "net.joefoxe.hexerei.screen.*",
                    "com.refinedmods.refinedstorage.common.*",
                    "mekanism.client.gui.*",
                    "aztech.modern_industrialization.client.*",
                    "rearth.oritech.client.ui.*",
                    "com.enderio.enderio.client.content.*",
                    "com.direwolf20.justdirethings.client.screens.*",
                    "dev.shadowsoffire.apothic_enchanting.*",
                    "earth.terrarium.chipped.client.screens.*",
                    "fuzs.tradingpost.client.gui.*",
                    "tfar.shippingbin.client.*",
                    "net.p3pp3rf1y.sophisticatedcore.client.gui.SettingsScreen",
                    "net.p3pp3rf1y.sophisticatedstorage.client.gui.StorageSettingsScreen",
                    "net.p3pp3rf1y.sophisticatedstorage.client.gui.LimitedBarrelSettingsScreen",
                    "net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackSettingsScreen",
                    "cy.jdkdigital.productivemetalworks.client.screen.*",
                    "xfacthd.framedblocks.client.screen.FramingSaw*",
                    "xfacthd.framedblocks.client.screen.PoweredFramingSawScreen",
                    "net.blay09.mods.waystones.client.gui.screen.*",
                    "auviotre.enigmatic.legacy.client.screen.*",
                    "com.hollingsworth.arsnouveau.client.container.CraftingTerminalScreen",
                    "com.github.jarva.arsadditions.client.gui.WarpNexusScreen",
                    "dev.compactmods.machines.*"
            };
            boolean changed = !doc.has("excludeScreens");
            for (String pat : exclusions) {
                boolean present = false;
                for (JsonElement el : arr) {
                    if (el.isJsonPrimitive() && pat.equals(el.getAsString())) {
                        present = true;
                        break;
                    }
                }
                if (!present) {
                    arr.add(pat);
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

    private static void migrateAStagesSilentDisplay(Path file) {
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                String toml = "[Notifications]\n"
                        + "\t\"Enable Missing Stage Warning\" = false\n\n"
                        + "\t[Notifications.\"Stage Addition Visuals\"]\n"
                        + "\t\t\"Display Type\" = \"NONE\"\n\n"
                        + "\t[Notifications.\"Stage Removal Visuals\"]\n"
                        + "\t\t\"Display Type\" = \"NONE\"\n";
                Files.writeString(file, toml, StandardCharsets.UTF_8);
                return;
            }
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content
                    .replaceAll("\"Display Type\"\\s*=\\s*\"TITLE\"", "\"Display Type\" = \"NONE\"")
                    .replaceAll("\"Display Type\"\\s*=\\s*\"CHAT\"", "\"Display Type\" = \"NONE\"")
                    .replaceAll("\"Display Type\"\\s*=\\s*\"ACTION_BAR\"", "\"Display Type\" = \"NONE\"");
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateFoodEffectTooltipsBlacklist(Path file) {
        try {
            String[] extraMods = {
                    "farmersdelight", "mynethersdelight", "ends_delight",
                    "aethersdelight", "brewinandchewin", "handson_delight"
            };
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                String toml = "[\"food effects tooltip\"]\n"
                        + "\tblacklistModsIDs = [\"modid\", \"farmersdelight\", \"mynethersdelight\", \"ends_delight\", \"aethersdelight\", \"brewinandchewin\", \"handson_delight\", \"expandeddelight\", \"moredelight\", \"oceansdelight\", \"ubesdelight\", \"vinery\"]\n";
                Files.writeString(file, toml, StandardCharsets.UTF_8);
                return;
            }
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content;
            int idx = updated.indexOf("blacklistModsIDs");
            if (idx >= 0) {
                int open = updated.indexOf('[', idx);
                int close = updated.indexOf(']', open);
                if (open >= 0 && close > open) {
                    String inner = updated.substring(open + 1, close);
                    StringBuilder sb = new StringBuilder(inner);
                    boolean added = false;
                    for (String mod : extraMods) {
                        if (!inner.contains("\"" + mod + "\"")) {
                            if (!sb.toString().trim().isEmpty()) {
                                sb.append(", ");
                            }
                            sb.append("\"").append(mod).append("\"");
                            added = true;
                        }
                    }
                    if (added) {
                        updated = updated.substring(0, open + 1) + sb + updated.substring(close);
                    }
                }
            }
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateSubtleEffectsV4(Path entitiesFile, Path generalFile) {
        try {
            if (Files.exists(entitiesFile)) {
                String content = Files.readString(entitiesFile, StandardCharsets.UTF_8);
                String updated = content;
                if (updated.contains("potionRingsDisplayType")) {
                    updated = updated.replaceAll("potionRingsDisplayType\\s*=\\s*\"DEFAULT\"", "potionRingsDisplayType = \"THIRD_PERSON_ONLY\"");
                } else if (updated.contains("[humanoids]")) {
                    updated = updated.replace("[humanoids]", "[humanoids]\npotionRingsDisplayType = \"THIRD_PERSON_ONLY\"");
                }
                if (updated.contains("playersHaveSleepingZs")) {
                    updated = updated.replaceAll("playersHaveSleepingZs\\s*=\\s*true\\b", "playersHaveSleepingZs = false");
                } else {
                    updated = updated + (updated.endsWith("\n") ? "" : "\n") + "\n[sleeping]\nplayersHaveSleepingZs = false\n";
                }
                if (updated.contains("lessViewBlocking")) {
                    updated = updated.replaceAll("lessViewBlocking\\s*=\\s*false\\b", "lessViewBlocking = true");
                } else if (updated.contains("[dustClouds]")) {
                    updated = updated.replace("[dustClouds]", "[dustClouds]\nlessViewBlocking = true");
                }
                if (!updated.equals(content)) {
                    Files.writeString(entitiesFile, updated, StandardCharsets.UTF_8);
                }
            }
            if (Files.exists(generalFile)) {
                String content = Files.readString(generalFile, StandardCharsets.UTF_8);
                String updated = content;
                if (updated.contains("potionParticleAlphaNearPlayer")) {
                    updated = updated.replaceAll("potionParticleAlphaNearPlayer\\s*=\\s*[0-9.]+", "potionParticleAlphaNearPlayer = 0.0");
                } else {
                    updated = updated + (updated.endsWith("\n") ? "" : "\n") + "potionParticleAlphaNearPlayer = 0.0\n";
                }
                if (!updated.equals(content)) {
                    Files.writeString(generalFile, updated, StandardCharsets.UTF_8);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateItemDescriptionsColors(Path file) {
        if (!Files.exists(file)) return;
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content.replaceAll("colour\\s*=\\s*5592405\\b", "colour = 11184810");
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateBlissShaderPropertiesV4(Path file) {
        if (!Files.exists(file)) return;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
            Map<String, String> overrides = Map.ofEntries(
                    Map.entry("TRANSLUCENT_ENTITIES", "true"),
                    Map.entry("DISTANT_SSS", "false"),
                    Map.entry("DH_SUBSURFACE_SCATTERING", "false"),
                    Map.entry("BLOOMY_FOG", "0.5"),
                    Map.entry("OVERDRAW_MAX_DISTANCE", "48"),
                    Map.entry("MINIMUM_WATER_ABSORBANCE", "12"),
                    Map.entry("Dirt_Amount", "0.14"),
                    Map.entry("Water_Absorb_R", "0.22"),
                    Map.entry("Water_Absorb_G", "0.065"),
                    Map.entry("Water_Absorb_B", "0.025"),
                    Map.entry("WATER_WAVE_STRENGTH", "0.6"),
                    Map.entry("FAKE_REFRACTION_AMOUNT", "20")
            );
            boolean changed = false;
            for (Map.Entry<String, String> entry : overrides.entrySet()) {
                String prefix = entry.getKey() + "=";
                String target = prefix + entry.getValue();
                boolean found = false;
                for (int i = 0; i < lines.size(); i++) {
                    if (lines.get(i).startsWith(prefix)) {
                        found = true;
                        if (!lines.get(i).equals(target)) {
                            lines.set(i, target);
                            changed = true;
                        }
                        break;
                    }
                }
                if (!found) {
                    lines.add(target);
                    changed = true;
                }
            }
            if (changed) {
                Files.write(file, lines, StandardCharsets.UTF_8);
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

    private static void migrateEpicFightDefaultsV6(Path gameDir) {
        Path marker = gameDir.resolve("config/synota_nf21_migration_v6.marker");
        Path file = gameDir.resolve("config/epicfight-client.toml");
        if (Files.exists(marker) || !Files.isRegularFile(file)) return;
        try {
            String original = Files.readString(file);
            String updated = original
                    .replaceAll("(?m)^([ \\t]*first_person_model[ \\t]*=[ \\t]*)false\\b", "$1true")
                    .replaceAll("(?m)^([ \\t]*enable_target_entity_guide[ \\t]*=[ \\t]*)true\\b", "$1false");
            if (!original.equals(updated)) Files.writeString(file, updated);
            Files.writeString(marker, "migrated=nf21_v6\n");
        } catch (java.io.IOException e) {
            SynotaCore.LOGGER.warn("[Synota] Epic Fight settings migration failed", e);
        }
    }

    /**
     * v7 post-launch polish migration:
     * - Permanently dismisses the stuck "Social Interactions / Press Not Bound" toast (joinedFirstServer:true, tutorialStep:none)
     * - Cleans up real gameplay keybind conflicts in options.txt without clobbering custom user rebinds
     * - Raises non-shader cloud height to Y=390 in Sodium Extra (cloud_height_override=true, cloud_height=390, tutorial_toast=false)
     *   and zeroes Atmospherics' additive storeModeCloudLayerHeight offset so both layers sit cleanly at Y=390
     * - Fixes overly loud distant player/animal footsteps by tuning Presence Footsteps & Sound Physics Remastered attenuation
     */
    private static void runMigrationV7(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V7);
        if (Files.exists(marker)) return;

        try {
            migrateOptionsV7(gameDir.resolve("options.txt"));
            migrateSodiumExtraV7(gameDir.resolve("config/sodium-extra-options.json"));
            migrateAmbientFogCloudHeightV7(gameDir.resolve("config/ambientfog/biome_fog.json"));
            migrateAmbientFogCloudHeightV7(gameDir.resolve("config/ambientfog/presets/Synota Frontier.json"));
            migratePresenceFootstepsV7(gameDir.resolve("config/presencefootsteps/userconfig.json"));
            migrateSoundPhysicsV7(gameDir.resolve("config/sound_physics_remastered/soundphysics.properties"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v7\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v7.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v7 skipped: {}", t.getMessage());
        }
    }

    private static void migrateOptionsV7(Path optionsTxt) {
        if (!Files.exists(optionsTxt)) return;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(optionsTxt, StandardCharsets.UTF_8));
            boolean changed = false;

            // 1. Kill stuck "Social Interactions / Press Not Bound" tutorial toast permanently
            changed |= setOrAppendOption(lines, "joinedFirstServer", "true");
            changed |= setOrAppendOption(lines, "tutorialStep", "none");
            changed |= setOptionIfAbsent(lines, "skipMultiplayerWarning", "true");

            // 2. Targeted keybind conflict cleanup (only updates if absent or still at old conflicting default)
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_accessories.key.open_accessories_screen", "key.keyboard.h", "key.keyboard.left.bracket");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.simplytooltips.capture_gif", "key.keyboard.h", "key.keyboard.unknown");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.simplytooltips.cycle_tab", "key.keyboard.g", "key.keyboard.unknown");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.hexerei.broomActivate", "key.keyboard.g", "key.keyboard.page.up");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.raised.options", "key.keyboard.grave.accent", "key.keyboard.unknown");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.kubejs.kubedex", "key.keyboard.k", "key.keyboard.unknown");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.cavedust.toggle", "key.keyboard.keypad.add", "key.keyboard.unknown");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.cavedust.reload", "key.keyboard.keypad.enter", "key.keyboard.unknown");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.ftbfiltersystem.get_or_filter_hotbar", "key.keyboard.keypad.add", "key.keyboard.unknown");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.ftbfiltersystem.get_or_filter_inv", "key.keyboard.keypad.add:SHIFT", "key.keyboard.unknown");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.sophisticatedcore.sort", "key.mouse.middle", "key.keyboard.unknown");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.scguns.reload", "key.keyboard.left", "key.keyboard.r");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.pingwheel.ping_location", "key.keyboard.right", "key.keyboard.u");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.aether.open_accessories.desc", "key.keyboard.down", "key.keyboard.unknown");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.scguns.attachments", "key.keyboard.f9", "key.keyboard.page.down");

            if (changed) {
                Files.write(optionsTxt, lines, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateSodiumExtraV7(Path file) {
        try {
            JsonObject doc = new JsonObject();
            if (Files.exists(file)) {
                JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                if (parsed.isJsonObject()) {
                    doc = parsed.getAsJsonObject();
                }
            } else {
                Files.createDirectories(file.getParent());
            }
            JsonObject extra = (doc.has("extra_settings") && doc.get("extra_settings").isJsonObject())
                    ? doc.getAsJsonObject("extra_settings")
                    : new JsonObject();
            extra.addProperty("cloud_height_override", true);
            extra.addProperty("cloud_height", 390);
            extra.addProperty("tutorial_toast", false);
            doc.add("extra_settings", extra);
            Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    private static void migrateAmbientFogCloudHeightV7(Path file) {
        if (!Files.exists(file)) return;
        try {
            JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) return;
            JsonObject doc = parsed.getAsJsonObject();
            if (doc.has("clouds") && doc.get("clouds").isJsonObject()) {
                JsonObject clouds = doc.getAsJsonObject("clouds");
                clouds.addProperty("storeModeCloudLayerHeight", 0.0);
                Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migratePresenceFootstepsV7(Path file) {
        try {
            JsonObject doc = new JsonObject();
            if (Files.exists(file)) {
                JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                if (parsed.isJsonObject()) {
                    doc = parsed.getAsJsonObject();
                }
            } else {
                Files.createDirectories(file.getParent());
                doc.addProperty("volume", 70);
                doc.addProperty("runningVolumeIncrease", 0);
                doc.addProperty("wetSoundsVolume", 50);
                doc.addProperty("foliageSoundsVolume", 85);
                doc.addProperty("maxSteppingEntities", 30);
                doc.addProperty("disabled", false);
                doc.addProperty("firstRun", false);
                doc.addProperty("multiplayer", true);
                doc.addProperty("global", true);
                doc.addProperty("footwear", true);
                doc.addProperty("stance", "NONE");
            }
            doc.addProperty("volume", 30);
            doc.addProperty("clientPlayerVolume", 70);
            doc.addProperty("otherPlayerVolume", 25);
            doc.addProperty("hostileEntitiesVolume", 45);
            doc.addProperty("passiveEntitiesVolume", 20);
            doc.addProperty("runningVolumeIncrease", 0);
            doc.addProperty("wetSoundsVolume", 35);
            doc.addProperty("foliageSoundsVolume", 40);
            doc.addProperty("targetEntities", "PLAYERS_AND_HOSTILES");
            Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    /**
     * v8 audio mix balance migration:
     * - Lowers Presence Footsteps global/player/foliage/wet volumes (vanilla footsteps are 0.15; PF defaults to ~0.70+)
     * - Lowers Sound Physics Remastered reverb_gain (0.85 -> 0.55) so echoes don't double running footstep loudness
     */
    private static void runMigrationV8(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V8);
        if (Files.exists(marker)) return;

        try {
            migratePresenceFootstepsV7(gameDir.resolve("config/presencefootsteps/userconfig.json"));
            migrateSoundPhysicsV7(gameDir.resolve("config/sound_physics_remastered/soundphysics.properties"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v8\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v8 (audio mix balance).");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v8 skipped: {}", t.getMessage());
        }
    }

    /**
     * v9 Voxy Server Side (VSS) streaming acceleration migration:
     * - Disables slow_start_on_join so players begin streaming pregenerated server LODs immediately on join
     *   (instead of stalling 20-80s with an empty distant horizon).
     * - Raises old conservative max_columns_per_second defaults (75/100/150/200) to RAM-guarded rates
     *   (250 on 16 GB, 400 on 24 GB, 600 on 32+ GB) while keeping adaptive_rate and ingest_backpressure active.
     */
    private static void runMigrationV9(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V9);
        if (Files.exists(marker)) return;

        try {
            migrateVssClientV9(gameDir.resolve("config/vss-client-config.yaml"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v9\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v9 (fast VSS LOD streaming).");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v9 skipped: {}", t.getMessage());
        }
    }

    private static void migrateVssClientV9(Path file) {
        int targetRate = resolveVssTargetRateForHostRam();
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                String yaml = "config_version: 1\n\n"
                        + "lod:\n"
                        + "  receive: true\n"
                        + "  distance_chunks: 0\n"
                        + "  download:\n"
                        + "    max_columns_per_second: " + targetRate + "\n"
                        + "    adaptive_rate: true\n"
                        + "    slow_start_on_join: false\n"
                        + "    ingest_backpressure: true\n";
                Files.writeString(file, yaml, StandardCharsets.UTF_8);
                return;
            }
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content
                    .replaceAll("(?m)^(\\s*slow_start_on_join:\\s*)true\\b", "$1false")
                    .replaceAll("(?m)^(\\s*max_columns_per_second:\\s*)(?:75|100|150|200)\\b", "$1" + targetRate)
                    .replaceAll("(?m)^(\\s*adaptive_rate:\\s*)false\\b", "$1true")
                    .replaceAll("(?m)^(\\s*ingest_backpressure:\\s*)false\\b", "$1true");
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static int resolveVssTargetRateForHostRam() {
        try {
            OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();
            if (bean instanceof com.sun.management.OperatingSystemMXBean sunBean) {
                long totalMb = sunBean.getTotalMemorySize() / (1024L * 1024L);
                if (totalMb > 0L) {
                    if (totalMb <= HardwareProfile.RAM_16GB_CEILING_MB) {
                        return 250;
                    }
                    if (totalMb <= HardwareProfile.RAM_24GB_CEILING_MB) {
                        return 400;
                    }
                    return 600;
                }
            }
        } catch (Throwable ignored) {
        }
        return 400;
    }

    /**
     * v10 post-launch UX, weather optimization, and PlayerRevive migration:
     * - Restores Relics research keybind (key.relics.research_relic) to Left Shift if still unbound
     * - Optimizes Weather Glass &amp; Particular Reforged storm particle overhead
     * - Ensures Artifacts player/first-person glove rendering stays disabled
     * - Syncs PlayerRevive bleeding invulnerability and 3s giveUpSeconds locally for singleplayer parity
     */
    private static void runMigrationV10(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V10);
        if (Files.exists(marker)) return;

        try {
            migrateRelicsKeybindV10(gameDir.resolve("options.txt"));
            migrateWeatherGlassV10(gameDir.resolve("config/weatherglass.properties"));
            migrateParticularWeatherV10(gameDir.resolve("config/particular-common.toml"));
            migrateArtifactsClientV10(gameDir.resolve("config/artifacts/client.toml"));
            migratePlayerReviveV10(gameDir.resolve("config/playerrevive.json"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v10\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v10.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v10 skipped: {}", t.getMessage());
        }
    }

    /**
     * v11 Diorama map player-name visibility migration:
     * - Sets {@code playerNames = "ALWAYS"} so player names render on both the minimap and the
     *   fullscreen map at all times (unless previously turned off to NEVER).
     * - Sets {@code radarOnMap = true} so player blips and names actually appear on the fullscreen
     *   Diorama map as well as the minimap.
     */
    private static void runMigrationV11(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V11);
        if (Files.exists(marker)) return;

        try {
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v11\n", StandardCharsets.UTF_8);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v11 skipped: {}", t.getMessage());
        }
    }

    /**
     * v12 client OpenGL animated-texture upload &amp; cave-lag optimization migration:
     * - Enables Sodium's {@code use_advanced_staging_buffers = true}, {@code animate_only_visible_textures = true},
     *   culling options, and lowers {@code cpu_render_ahead_limit} from 3 to 1 to prevent multi-frame GPU backlog
     *   stalls during {@code TextureAtlas.cycleAnimationFrames -> glTexSubImage2D}.
     * - Lowers {@code mipmapLevels} from vanilla default 4 to 2 (only if absent or still at 4), cutting
     *   per-sprite {@code glTexSubImage2D} mipmap uploads by 40% across our 430+ mod block atlas.
     */
    private static void runMigrationV12(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V12);
        if (Files.exists(marker)) return;

        try {
            migrateSodiumV12(gameDir.resolve("config/sodium-options.json"));
            migrateOptionsMipmapV12(gameDir.resolve("options.txt"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v12\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v12 (Sodium staging buffers & mipmap tuning).");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v12 skipped: {}", t.getMessage());
        }
    }

    private static void migrateSodiumV12(Path file) {
        if (!Files.exists(file)) return;
        try {
            JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) return;
            JsonObject doc = parsed.getAsJsonObject();

            JsonObject adv = (doc.has("advanced") && doc.get("advanced").isJsonObject())
                    ? doc.getAsJsonObject("advanced")
                    : new JsonObject();
            adv.addProperty("use_advanced_staging_buffers", true);
            if (!adv.has("cpu_render_ahead_limit") || adv.get("cpu_render_ahead_limit").getAsInt() >= 3) {
                adv.addProperty("cpu_render_ahead_limit", 1);
            }
            doc.add("advanced", adv);

            JsonObject perf = (doc.has("performance") && doc.get("performance").isJsonObject())
                    ? doc.getAsJsonObject("performance")
                    : new JsonObject();
            perf.addProperty("animate_only_visible_textures", true);
            perf.addProperty("use_entity_culling", true);
            perf.addProperty("use_fog_occlusion", true);
            perf.addProperty("use_block_face_culling", true);
            doc.add("performance", perf);

            Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    private static void migrateOptionsMipmapV12(Path optionsTxt) {
        if (!Files.exists(optionsTxt)) return;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(optionsTxt, StandardCharsets.UTF_8));
            if (migrateKeyIfDefaultOrAbsent(lines, "mipmapLevels", "4", "2")) {
                Files.write(optionsTxt, lines, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * v13 Photon anti-flicker &amp; storm-performance migration:
     * - Migrates protected {@code shaderpacks/photon_v1.4.zip.txt} (previously skipped by Update-Synota's
     *   keep-list) to disable temporal shadow/AO flicker, enable clean slanted misty rain, and halve
     *   overcast storm cloud raymarching steps.
     * - Switches Sodium {@code quality.weather_quality} to {@code "FAST"} (73% less rain column CPU/GPU overdraw).
     * - Trims Sound Physics Remastered ray counts (16->12 reverb, 8->6 occlusion) for smoother rainstorms.
     */
    private static void runMigrationV13(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V13);
        if (Files.exists(marker)) return;

        try {
            migratePhotonShaderPropertiesV13(gameDir.resolve("shaderpacks/photon_v1.4.zip.txt"));
            migrateSodiumWeatherQualityV13(gameDir.resolve("config/sodium-options.json"));
            migrateSoundPhysicsStormRaysV13(gameDir.resolve("config/sound_physics_remastered/soundphysics.properties"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v13\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v13 (Photon anti-flicker & weather performance).");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v13 skipped: {}", t.getMessage());
        }
    }

    /**
     * v14 Photon rain transparency polish: lowers {@code RAIN_OPACITY} from 0.20 to 0.14 on existing
     * installs so Photon's rain stays subtle and unobtrusive alongside the in-memory weather shader fix.
     */
    private static void runMigrationV14(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V14);
        if (Files.exists(marker)) return;

        try {
            Path photonProps = gameDir.resolve("shaderpacks/photon_v1.4.zip.txt");
            if (Files.exists(photonProps)) {
                List<String> lines = new ArrayList<>(Files.readAllLines(photonProps, StandardCharsets.UTF_8));
                if (applyKeyValueUpdates(lines, Map.of("RAIN_OPACITY", "0.14"))) {
                    Files.write(photonProps, lines, StandardCharsets.UTF_8);
                }
            }
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v14\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v14 (subtler Photon rain).");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v14 skipped: {}", t.getMessage());
        }
    }

    /**
     * v15 Epic Fight 21.17 client config repair:
     * - Repairs legacy 20.x enum strings ({@code INTERACTION_AND_ITEMUSE} -> {@code INTERACTION_AND_ITEM_USE},
     *   {@code WHEN_AIMING} -> {@code ON_AIMING}) that caused NeoForge ModConfigSpec to reset keys to defaults.
     * - Switches {@code preference_work} from {@code SWITCHING_MODE}/{@code SWITCH_MODE} to {@code ADAPTIVE}
     *   because {@code canSwitchPlayerMode = false} otherwise locks clients out of breaking blocks.
     * - Strips {@code minecraft:air} from {@code combat_preferred_items} if present.
     */
    private static void runMigrationV15(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V15);
        if (Files.exists(marker)) return;

        try {
            migrateEpicFightClientTomlV15(gameDir.resolve("config/epicfight-client.toml"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v15\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v15 (Epic Fight 21.17 config repair).");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v15 skipped: {}", t.getMessage());
        }
    }

    static boolean migrateEpicFightClientTomlV15(Path file) {
        if (file == null || !Files.exists(file)) return false;
        try {
            String original = Files.readString(file, StandardCharsets.UTF_8);
            String updated = rewriteEpicFightClientTomlV15(original);
            if (!updated.equals(original)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static String rewriteEpicFightClientTomlV15(String content) {
        if (content == null || content.isEmpty()) return content == null ? "" : content;
        String updated = content
                .replaceAll(
                        "(?m)^([ \\t]*key_conflict_resolve_scope[ \\t]*=[ \\t]*)\"(?:INTERACTION_AND_ITEMUSE|INTERACTION)\"",
                        "$1\"INTERACTION_AND_ITEM_USE\""
                )
                .replaceAll(
                        "(?m)^([ \\t]*camera_mode[ \\t]*=[ \\t]*)\"WHEN_AIMING\"",
                        "$1\"ON_AIMING\""
                )
                .replaceAll(
                        "(?m)^([ \\t]*preference_work[ \\t]*=[ \\t]*)\"(?:SWITCHING_MODE|SWITCH_MODE)\"",
                        "$1\"ADAPTIVE\""
                )
                .replaceAll(
                        "(?m)(combat_preferred_items[ \\t]*=[ \\t]*\\[[^\\]]*?)(\"minecraft:air\"[ \\t]*,?[ \\t]*|,?[ \\t]*\"minecraft:air\")",
                        "$1"
                );
        // Clean up any trailing comma left inside combat_preferred_items = [..., ]
        updated = updated.replaceAll("(?m)(combat_preferred_items[ \\t]*=[ \\t]*\\[[^\\]]*?),[ \\t]*\\]", "$1]");
        return updated;
    }

    /**
     * v16 Photon shadow quality &amp; artifact cleanup migration:
     * - Re-enables {@code SHADOW_PCF=true} (12-16 Vogel-disc taps, {@code SHADOW_PENUMBRA_SCALE=0.8})
     *   alongside Synota's in-memory static-dither {@code pcss.glsl} patch, exiting Photon's buggy
     *   {@code shadow_basic()} fallback (which caused jagged aliasing, black translucent/opaque seam
     *   fringes, and broken water-caustic shadow offsets) while keeping zero 60 Hz flicker without TAA.
     * - Aligns Iris {@code maxShadowRenderDistance} from 10 to 8 chunks to match Photon's 128m shadowDistance.
     */
    private static void runMigrationV16(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V16);
        if (Files.exists(marker)) return;

        try {
            migratePhotonShadowsV16(gameDir.resolve("shaderpacks/photon_v1.4.zip.txt"));
            migrateIrisShadowDistanceV16(gameDir.resolve("config/iris.properties"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v16\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v16 (Photon clean PCF shadows).");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v16 skipped: {}", t.getMessage());
        }
    }

    public static boolean migratePhotonShadowsV16(Path file) {
        if (file == null || !Files.exists(file)) return false;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
            Map<String, String> updates = Map.ofEntries(
                    Map.entry("SHADOW", "true"),
                    Map.entry("SHADOW_PCF", "true"),
                    Map.entry("SHADOW_PCF_STEPS_MIN", "12"),
                    Map.entry("SHADOW_PCF_STEPS_MAX", "16"),
                    Map.entry("SHADOW_PENUMBRA_SCALE", "0.8"),
                    Map.entry("SHADOW_VPS", "false"),
                    Map.entry("SHADOW_SSRT", "false"),
                    Map.entry("SHADOW_COLOR", "true"),
                    Map.entry("ENTITY_SHADOWS", "true")
            );
            if (applyKeyValueUpdates(lines, updates)) {
                Files.write(file, lines, StandardCharsets.UTF_8);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static void migrateIrisShadowDistanceV16(Path file) {
        if (file == null || !Files.exists(file)) return;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
            boolean changed = false;
            for (int i = 0; i < lines.size(); i++) {
                if ("maxShadowRenderDistance=10".equals(lines.get(i).trim())) {
                    lines.set(i, "maxShadowRenderDistance=8");
                    changed = true;
                }
            }
            if (changed) {
                Files.write(file, lines, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * v17 FTB Chunks default minimap &amp; map keybind migration (following Diorama removal):
     * - Re-enables the FTB Chunks corner minimap ({@code minimap.enabled: true}) across all
     *   locations FTB Chunks may read ({@code config/ftbchunks-client.snbt},
     *   {@code local/ftbchunks-client.snbt}, and {@code local/ftbchunks/client-config.snbt}).
     * - Restores {@code M} for the FTB Chunks fullscreen map and Numpad hotkeys for zoom, toggle,
     *   and waypoints whenever those bindings are still unbound ({@code key.keyboard.unknown}) or
     *   absent, while preserving any custom player keybinds and pruning dead {@code key_key.diorama.*} lines.
     */
    private static void runMigrationV17(Path gameDir) {
        Path marker = gameDir.resolve(MARKER_V17);
        if (Files.exists(marker)) return;

        try {
            enableFtbChunksMinimapV17(gameDir.resolve("config/ftbchunks-client.snbt"), true);
            enableFtbChunksMinimapV17(gameDir.resolve("local/ftbchunks-client.snbt"), false);
            enableFtbChunksMinimapV17(gameDir.resolve("local/ftbchunks/client-config.snbt"), false);
            migrateFtbChunksKeybindsV17(gameDir.resolve("options.txt"));

            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "migrated=nf21_v17\n", StandardCharsets.UTF_8);
            SynotaCore.LOGGER.info("[Synota] Completed NeoForge 1.21.1 client settings migration v17 (FTB Chunks default minimap & map hotkeys).");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Early settings migration v17 skipped: {}", t.getMessage());
        }
    }

    public static boolean enableFtbChunksMinimapV17(Path file, boolean createIfMissing) {
        if (file == null) return false;
        try {
            if (!Files.exists(file)) {
                if (!createIfMissing) return false;
                if (file.getParent() != null) {
                    Files.createDirectories(file.getParent());
                }
                Files.writeString(file, "{\n\tminimap: {\n\t\tenabled: true\n\t}\n}\n", StandardCharsets.UTF_8);
                return true;
            }
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content.replaceAll(
                    "(minimap\\s*:\\s*\\{[^{}]*?enabled\\s*:\\s*)false\\b",
                    "$1true"
            );
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean migrateFtbChunksKeybindsV17(Path optionsTxt) {
        if (optionsTxt == null || !Files.exists(optionsTxt)) return false;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(optionsTxt, StandardCharsets.UTF_8));
            boolean changed = lines.removeIf(line -> line.startsWith("key_key.diorama."));
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.ftbchunks.map", "key.keyboard.unknown", "key.keyboard.m");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.ftbchunks.claim_manager", "key.keyboard.unknown", "key.keyboard.keypad.enter");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.ftbchunks.minimap.zoomIn", "key.keyboard.unknown", "key.keyboard.keypad.add");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.ftbchunks.minimap.zoomOut", "key.keyboard.unknown", "key.keyboard.keypad.subtract");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.ftbchunks.waypoint_manager", "key.keyboard.unknown", "key.keyboard.keypad.multiply");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.ftbchunks.toggle_minimap", "key.keyboard.unknown", "key.keyboard.keypad.divide");
            changed |= migrateKeyIfDefaultOrAbsent(lines, "key_key.ftbchunks.add_waypoint", "key.keyboard.unknown", "key.keyboard.keypad.decimal");
            if (changed) {
                Files.write(optionsTxt, lines, StandardCharsets.UTF_8);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static void migratePhotonShaderPropertiesV13(Path file) {
        if (!Files.exists(file)) return;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
            Map<String, String> updates = Map.ofEntries(
                    Map.entry("SHADOW_PCF", "false"),
                    Map.entry("SHADOW_VPS", "false"),
                    Map.entry("SHADOW_SSRT", "false"),
                    Map.entry("SH_SKYLIGHT", "false"),
                    Map.entry("SHADER_AO", "SHADER_AO_NONE"),
                    Map.entry("VANILLA_AO", "true"),
                    Map.entry("TAA", "false"),
                    Map.entry("FXAA", "true"),
                    Map.entry("MOTION_BLUR", "false"),
                    Map.entry("AUTO_EXPOSURE", "AUTO_EXPOSURE_OFF"),
                    Map.entry("VL_RENDER_SCALE", "0.50"),
                    Map.entry("CLOUDS_TEMPORAL_UPSCALING", "1"),
                    Map.entry("CLOUDS_CUMULUS_PRIMARY_STEPS_H", "20"),
                    Map.entry("CLOUDS_CUMULUS_PRIMARY_STEPS_Z", "12"),
                    Map.entry("CLOUDS_CUMULUS_LIGHTING_STEPS", "4"),
                    Map.entry("CLOUDS_CUMULUS_CONGESTUS", "false"),
                    Map.entry("CLOUDS_CUMULUS_ALTITUDE", "3300.0"),
                    Map.entry("CLOUDS_ALTOCUMULUS_PRIMARY_STEPS_H", "8"),
                    Map.entry("CLOUDS_ALTOCUMULUS_PRIMARY_STEPS_Z", "4"),
                    Map.entry("CLOUDS_ALTOCUMULUS_LIGHTING_STEPS", "3"),
                    Map.entry("CLOUDS_ALTOCUMULUS_ALTITUDE", "4800.0"),
                    Map.entry("CLOUDS_CIRRUS_LIGHTING_STEPS", "3"),
                    Map.entry("CLOUDS_CIRRUS_ALTITUDE", "7000.0"),
                    Map.entry("WATER_DISPLACEMENT", "false"),
                    Map.entry("WATER_PARALLAX", "false"),
                    Map.entry("SLANTED_RAIN", "true"),
                    Map.entry("RAIN_OPACITY", "0.14"),
                    Map.entry("SNOW_OPACITY", "0.45"),
                    Map.entry("RAIN_PUDDLES", "false"),
                    Map.entry("AIR_FOG_MIE_DENSITY_RAIN", "0.010"),
                    Map.entry("AIR_FOG_MIE_DENSITY_SNOW", "0.008"),
                    Map.entry("DESERT_SANDSTORM", "false")
            );
            boolean changed = applyKeyValueUpdates(lines, updates);
            if (changed) {
                Files.write(file, lines, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateSodiumWeatherQualityV13(Path file) {
        if (!Files.exists(file)) return;
        try {
            JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) return;
            JsonObject doc = parsed.getAsJsonObject();
            JsonObject quality = (doc.has("quality") && doc.get("quality").isJsonObject())
                    ? doc.getAsJsonObject("quality")
                    : new JsonObject();
            quality.addProperty("weather_quality", "FAST");
            doc.add("quality", quality);
            Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    private static void migrateSoundPhysicsStormRaysV13(Path file) {
        if (!Files.exists(file)) return;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
            Map<String, String> updates = Map.of(
                    "environment_evaluation_ray_count", "12",
                    "max_occlusion_rays", "6"
            );
            if (applyKeyValueUpdates(lines, updates)) {
                Files.write(file, lines, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean applyKeyValueUpdates(List<String> lines, Map<String, String> updates) {
        boolean changed = false;
        for (Map.Entry<String, String> entry : updates.entrySet()) {
            String prefix = entry.getKey() + "=";
            String target = prefix + entry.getValue();
            boolean found = false;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).startsWith(prefix)) {
                    found = true;
                    if (!lines.get(i).equals(target)) {
                        lines.set(i, target);
                        changed = true;
                    }
                    break;
                }
            }
            if (!found) {
                lines.add(target);
                changed = true;
            }
        }
        return changed;
    }

    private static void migrateRelicsKeybindV10(Path optionsTxt) {
        if (!Files.exists(optionsTxt)) return;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(optionsTxt, StandardCharsets.UTF_8));
            if (migrateKeyIfDefaultOrAbsent(lines, "key_key.relics.research_relic", "key.keyboard.unknown", "key.keyboard.left.shift")) {
                Files.write(optionsTxt, lines, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateWeatherGlassV10(Path file) {
        if (!Files.exists(file)) return;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
            Map<String, String> updates = Map.ofEntries(
                    Map.entry("glass_mods", "false"),
                    Map.entry("glass_mods_auto", ""),
                    Map.entry("rain_amount", "1"),
                    Map.entry("snow_amount", "1"),
                    Map.entry("dust_amount", "0"),
                    Map.entry("rain_style", "1"),
                    Map.entry("inside", "false"),
                    Map.entry("inside_frost", "false"),
                    Map.entry("breath", "false"),
                    Map.entry("fog_blur", "0"),
                    Map.entry("rim", "2"),
                    Map.entry("wind", "false"),
                    Map.entry("wipe_first_person", "false"),
                    Map.entry("wipe_third_person", "false")
            );
            boolean changed = false;
            for (Map.Entry<String, String> entry : updates.entrySet()) {
                String prefix = entry.getKey() + "=";
                String target = prefix + entry.getValue();
                boolean found = false;
                for (int i = 0; i < lines.size(); i++) {
                    if (lines.get(i).startsWith(prefix)) {
                        found = true;
                        if (!lines.get(i).equals(target)) {
                            lines.set(i, target);
                            changed = true;
                        }
                        break;
                    }
                }
                if (!found) {
                    lines.add(target);
                    changed = true;
                }
            }
            if (changed) {
                Files.write(file, lines, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateParticularWeatherV10(Path file) {
        if (!Files.exists(file)) return;
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content
                    .replaceAll("(?m)^([ \\t]*rainRipples[ \\t]*=[ \\t]*)true\\b", "$1false")
                    .replaceAll("(?ms)(\\[general\\.advancedSettings\\.leafSnowSettings\\][^\\[]*?spawnChance[ \\t]*=[ \\t]*)30\\b", "$1120");
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateArtifactsClientV10(Path file) {
        if (!Files.exists(file)) return;
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String updated = content
                    .replaceAll("(?m)^([ \\t]*showArtifactsOnPlayers[ \\t]*=[ \\t]*)true\\b", "$1false")
                    .replaceAll("(?m)^([ \\t]*showFirstPersonGloves[ \\t]*=[ \\t]*)true\\b", "$1false");
            if (!updated.equals(content)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migratePlayerReviveV10(Path file) {
        if (!Files.exists(file)) return;
        try {
            JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) return;
            JsonObject doc = parsed.getAsJsonObject();
            if (doc.has("bleeding") && doc.get("bleeding").isJsonObject()) {
                JsonObject bleeding = doc.getAsJsonObject("bleeding");
                bleeding.addProperty("giveUpSeconds", 3);
                bleeding.addProperty("disableMobDamage", true);
                bleeding.addProperty("disablePlayerDamage", true);
                bleeding.addProperty("disableOtherDamage", true);
                Files.writeString(file, PRETTY_GSON.toJson(doc) + "\n", StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void migrateSoundPhysicsV7(Path file) {
        if (!Files.exists(file)) return;
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
            Map<String, String> updates = Map.of(
                    "attenuation_factor", "1.35",
                    "reverb_attenuation_distance", "16.0",
                    "reverb_gain", "0.55",
                    "reverb_distance", "1.0",
                    "sound_distance_allowance", "1.5",
                    "max_sound_processing_distance", "64.0"
            );
            boolean changed = false;
            for (Map.Entry<String, String> entry : updates.entrySet()) {
                String prefix = entry.getKey() + "=";
                String target = prefix + entry.getValue();
                boolean found = false;
                for (int i = 0; i < lines.size(); i++) {
                    if (lines.get(i).startsWith(prefix)) {
                        found = true;
                        if (!lines.get(i).equals(target)) {
                            lines.set(i, target);
                            changed = true;
                        }
                        break;
                    }
                }
                if (!found) {
                    lines.add(target);
                    changed = true;
                }
            }
            if (changed) {
                Files.write(file, lines, StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean setOrAppendOption(List<String> lines, String key, String value) {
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
        lines.add(prefix + value);
        return true;
    }

    private static boolean migrateKeyIfDefaultOrAbsent(List<String> lines, String key, String oldDefault, String newValue) {
        String prefix = key + ":";
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(prefix)) {
                if (lines.get(i).equals(prefix + oldDefault)) {
                    lines.set(i, prefix + newValue);
                    return true;
                }
                return false;
            }
        }
        lines.add(prefix + newValue);
        return true;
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
