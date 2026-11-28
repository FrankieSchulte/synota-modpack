package com.synota.mario64.client.sm64;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.dimension.Sm64Dimension;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads exact 1996 SM64 dynamic level object placements (climbable billboard bubbly trees &
 * readable wooden signposts with their authentic US dialog text!) from level_objects.json.
 */
public final class Sm64LevelObjects {
    private static final ResourceLocation OBJECTS_JSON_ID =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64/level_objects.json");

    public record TreeSpot(double relX, double relY, double relZ) {
        public Vec3 worldPos(Sm64Dimension.Zone zone) {
            return new Vec3(zone.origin.x + relX, zone.origin.y + relY, zone.origin.z + relZ);
        }
    }

    public record Signpost(double relX, double relY, double relZ, float yaw, String dialogId, List<String> lines) {
        public Vec3 worldPos(Sm64Dimension.Zone zone) {
            return new Vec3(zone.origin.x + relX, zone.origin.y + relY, zone.origin.z + relZ);
        }
    }

    public record DoorSpot(
            String model,
            double relX, double relY, double relZ,
            float yaw,
            int stars,
            boolean doubleDoor,
            String warpTo
    ) {
        public Vec3 worldPos(Sm64Dimension.Zone zone) {
            return new Vec3(zone.origin.x + relX, zone.origin.y + relY, zone.origin.z + relZ);
        }
    }

    public record ZoneObjects(List<TreeSpot> trees, List<Signpost> signposts, List<DoorSpot> doors, List<Vec3> flags) {}

    private static boolean loaded = false;
    private static final Map<String, ZoneObjects> ZONES = new HashMap<>();
    private static final ZoneObjects EMPTY = new ZoneObjects(
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList());

    private Sm64LevelObjects() {}

    public static ZoneObjects getForZone(Sm64Dimension.Zone zone) {
        ensureLoaded();
        return ZONES.getOrDefault(zone.meshId, EMPTY);
    }

    private static void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        try (InputStream stream = Sm64RomTextureLoader.openModResource(
                OBJECTS_JSON_ID, "/assets/mario64_dimension/sm64/level_objects.json")) {
            if (stream == null) {
                return;
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                    JsonObject obj = entry.getValue().getAsJsonObject();
                    List<TreeSpot> trees = new ArrayList<>();
                    if (obj.has("trees")) {
                        for (JsonElement te : obj.getAsJsonArray("trees")) {
                            JsonArray arr = te.getAsJsonArray();
                            if (arr.size() >= 3) {
                                trees.add(new TreeSpot(arr.get(0).getAsDouble(), arr.get(1).getAsDouble(), arr.get(2).getAsDouble()));
                            }
                        }
                    }
                    List<Signpost> signs = new ArrayList<>();
                    if (obj.has("signposts")) {
                        for (JsonElement se : obj.getAsJsonArray("signposts")) {
                            JsonObject so = se.getAsJsonObject();
                            List<String> lines = new ArrayList<>();
                            if (so.has("lines")) {
                                for (JsonElement le : so.getAsJsonArray("lines")) {
                                    lines.add(le.getAsString());
                                }
                            }
                            signs.add(new Signpost(
                                    so.get("x").getAsDouble(),
                                    so.get("y").getAsDouble(),
                                    so.get("z").getAsDouble(),
                                    so.get("yaw").getAsFloat(),
                                    so.get("dialogId").getAsString(),
                                    Collections.unmodifiableList(lines)
                            ));
                        }
                    }
                    List<DoorSpot> doors = new ArrayList<>();
                    if (obj.has("doors")) {
                        for (JsonElement de : obj.getAsJsonArray("doors")) {
                            JsonObject doObj = de.getAsJsonObject();
                            doors.add(new DoorSpot(
                                    doObj.get("model").getAsString(),
                                    doObj.get("x").getAsDouble(),
                                    doObj.get("y").getAsDouble(),
                                    doObj.get("z").getAsDouble(),
                                    doObj.get("yaw").getAsFloat(),
                                    doObj.get("stars").getAsInt(),
                                    doObj.get("doubleDoor").getAsBoolean(),
                                    doObj.has("warpTo") ? doObj.get("warpTo").getAsString() : ""
                            ));
                        }
                    }
                    List<Vec3> flags = new ArrayList<>();
                    if (obj.has("flags")) {
                        for (JsonElement fe : obj.getAsJsonArray("flags")) {
                            JsonArray arr = fe.getAsJsonArray();
                            if (arr.size() >= 3) {
                                flags.add(new Vec3(arr.get(0).getAsDouble(), arr.get(1).getAsDouble(), arr.get(2).getAsDouble()));
                            }
                        }
                    }
                    ZONES.put(entry.getKey(), new ZoneObjects(
                            Collections.unmodifiableList(trees),
                            Collections.unmodifiableList(signs),
                            Collections.unmodifiableList(doors),
                            Collections.unmodifiableList(flags)
                    ));
                }
            }
        } catch (Exception ex) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Could not load level_objects.json: {}", ex.getMessage());
        }
    }
}
