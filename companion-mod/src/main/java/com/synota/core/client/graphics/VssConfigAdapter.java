package com.synota.core.client.graphics;

import com.synota.core.SynotaCore;
import com.synota.core.client.HardwareGraphicsPresetManager.Preset;
import com.synota.core.client.graphics.HardwareProfile.GraphicsBudget;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Voxy Server Side (VSS / {@code lss}) client config adapter targeting
 * {@code config/vss-client-config.yaml}. Enforces per-RAM-tier LOD download pacing
 * ({@code max_columns_per_second}: 75–100 on 16 GB, 150 on 24 GB, 200 on 32 GB) with
 * {@code ingest_backpressure: true} and {@code slow_start_on_join: true}.
 */
public final class VssConfigAdapter implements GraphicsBackendAdapter {
    @Override
    public String id() {
        return "vss";
    }

    @Override
    public String displayName() {
        return "Voxy Server Side";
    }

    @Override
    public boolean isAvailable(Path gameDir) {
        return ModList.get().isLoaded("voxy_server_side")
                || ModList.get().isLoaded("lss")
                || Files.exists(gameDir.resolve("config/vss-client-config.yaml"));
    }

    @Override
    public void applyPreset(Path gameDir, Preset preset, HardwareProfile profile, GraphicsBudget budget) {
        Path cfgPath = gameDir.resolve("config/vss-client-config.yaml");
        try {
            Files.createDirectories(cfgPath.getParent());
            if (!Files.exists(cfgPath)) {
                String yaml = "config_version: 1\n\n"
                        + "lod:\n"
                        + "  receive: true\n"
                        + "  distance_chunks: 0\n"
                        + "  download:\n"
                        + "    max_columns_per_second: " + budget.vssMaxColumnsPerSecond() + "\n"
                        + "    adaptive_rate: true\n"
                        + "    slow_start_on_join: " + budget.vssSlowStartOnJoin() + "\n"
                        + "    ingest_backpressure: " + budget.vssIngestBackpressure() + "\n";
                Files.writeString(cfgPath, yaml, StandardCharsets.UTF_8);
            } else {
                String content = Files.readString(cfgPath, StandardCharsets.UTF_8);
                String updated = replaceYamlKey(content, "max_columns_per_second", String.valueOf(budget.vssMaxColumnsPerSecond()));
                updated = replaceYamlKey(updated, "ingest_backpressure", String.valueOf(budget.vssIngestBackpressure()));
                updated = replaceYamlKey(updated, "slow_start_on_join", String.valueOf(budget.vssSlowStartOnJoin()));
                if (!updated.equals(content)) {
                    Files.writeString(cfgPath, updated, StandardCharsets.UTF_8);
                }
            }
            syncVssLive();
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed updating vss-client-config.yaml: {}", t.getMessage());
        }
    }

    private static String replaceYamlKey(String content, String key, String value) {
        return content.replaceAll("(?m)^(\\s*" + key + ":\\s*)\\S+", "$1" + value);
    }

    private static void syncVssLive() {
        try {
            Class<?> cfgCls = Class.forName("dev.vox.lss.config.LSSClientConfig");
            Field cfgField = cfgCls.getField("CONFIG");
            Object cfg = cfgField.get(null);
            if (cfg != null) {
                Method reload = cfgCls.getMethod("reload", Consumer.class);
                Consumer<Component> noop = msg -> {};
                reload.invoke(cfg, noop);
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Live VSS client config reload skipped: {}", t.getMessage());
        }
    }
}
