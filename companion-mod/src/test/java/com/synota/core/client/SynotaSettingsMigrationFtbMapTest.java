package com.synota.core.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SynotaSettingsMigrationFtbMapTest {

    @Test
    void enablesFtbChunksMinimapInExistingSnbtAndCreatesMissingDefault(@TempDir Path tmp) throws Exception {
        Path existing = tmp.resolve("local/ftbchunks-client.snbt");
        Files.createDirectories(existing.getParent());
        Files.writeString(existing, """
                {
                \tappearance: {
                \t\tchunk_grid: false
                \t}
                \tminimap: {
                \t\tenabled: false
                \t\tposition: "top_right"
                \t\tscale: 1.0d
                \t}
                }
                """, StandardCharsets.UTF_8);

        assertTrue(SynotaSettingsMigration.enableFtbChunksMinimapV17(existing, false));
        String updated = Files.readString(existing, StandardCharsets.UTF_8);
        assertTrue(updated.contains("enabled: true"), "minimap.enabled should flip to true");
        assertTrue(updated.contains("chunk_grid: false"), "Unrelated appearance keys must remain untouched");
        assertFalse(SynotaSettingsMigration.enableFtbChunksMinimapV17(existing, false), "Second pass must be a no-op");

        Path created = tmp.resolve("config/ftbchunks-client.snbt");
        assertTrue(SynotaSettingsMigration.enableFtbChunksMinimapV17(created, true));
        assertTrue(Files.readString(created, StandardCharsets.UTF_8).contains("enabled: true"));
    }

    @Test
    void restoresFtbChunksKeybindsPrunesDioramaAndPreservesCustomBinds(@TempDir Path tmp) throws Exception {
        Path options = tmp.resolve("options.txt");
        Files.write(options, List.of(
                "key_key.diorama.open_map:key.keyboard.m",
                "key_key.diorama.zoom_in:key.keyboard.keypad.add",
                "key_key.ftbchunks.map:key.keyboard.unknown",
                "key_key.ftbchunks.claim_manager:key.keyboard.keypad.enter",
                "key_key.ftbchunks.toggle_minimap:key.keyboard.z",
                "key_key.ftbchunks.add_waypoint:key.keyboard.unknown"
        ), StandardCharsets.UTF_8);

        assertTrue(SynotaSettingsMigration.migrateFtbChunksKeybindsV17(options));
        List<String> lines = Files.readAllLines(options, StandardCharsets.UTF_8);

        assertTrue(lines.stream().noneMatch(l -> l.startsWith("key_key.diorama.")), "Stale Diorama keybinds must be pruned");
        assertTrue(lines.contains("key_key.ftbchunks.map:key.keyboard.m"), "Map key should bind to M");
        assertTrue(lines.contains("key_key.ftbchunks.claim_manager:key.keyboard.keypad.enter"));
        assertTrue(lines.contains("key_key.ftbchunks.toggle_minimap:key.keyboard.z"), "Custom player bind must be preserved");
        assertTrue(lines.contains("key_key.ftbchunks.add_waypoint:key.keyboard.keypad.decimal"));
        assertTrue(lines.contains("key_key.ftbchunks.minimap.zoomIn:key.keyboard.keypad.add"));
        assertTrue(lines.contains("key_key.ftbchunks.minimap.zoomOut:key.keyboard.keypad.subtract"));
        assertTrue(lines.contains("key_key.ftbchunks.waypoint_manager:key.keyboard.keypad.multiply"));
    }
}
