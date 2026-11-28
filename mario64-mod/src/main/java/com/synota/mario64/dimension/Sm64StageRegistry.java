package com.synota.mario64.dimension;

import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data-driven 2D Grid Stage Registry for all Super Mario 64 levels, sub-areas, Bowser stages,
 * and Cap/Secret courses inside mario64_dimension:mushroom_kingdom!
 *
 * Replaces 1D Z-band slicing so 30+ stages sit cleanly on non-overlapping 2D cells without
 * hardcoding switches across renderers, warpers, cameras, HUD, or music controllers.
 */
public final class Sm64StageRegistry {
    public record StageDef(
            String id,
            int courseNum,
            String meshId,
            String nbtTemplate,
            String displayName,
            Vec3 origin,
            Vec3 spawnPos,
            float spawnYaw,
            String skyboxId,       // "water", "cloud_floor", "ccm", "clouds", "bbh", "ssl", "bidw", "bitfs", "bits", "wdw", or "" (indoor)
            String bgmSeqId,       // Retro64 SeqId enum name or "" for outdoor ambient
            double deathPlaneY,
            Vec3 exitReturnPos,    // Where EXIT COURSE / Star Exit warps Mario in Grand Lobby
            float exitReturnYaw,
            boolean isMainCourse,
            boolean isSecretCourse,
            List<Sm64Stars> actStars,
            Sm64Stars hundredCoinStar
    ) {
        public Vec3 fromSm64(double sx, double sy, double sz) {
            return Sm64Dimension.fromSm64(origin, sx, sy, sz);
        }

        public boolean isCourse() {
            return isMainCourse || isSecretCourse;
        }
    }

    private static final Map<String, StageDef> BY_ID = new LinkedHashMap<>();
    private static final Map<String, StageDef> BY_MESH = new LinkedHashMap<>();

    public static final StageDef COURTYARD = register(new StageDef(
            "courtyard", 0, "castle_grounds", "courtyard",
            "Peach's Castle Courtyard",
            Sm64Dimension.ORIGIN_COURTYARD,
            Sm64Dimension.COURTYARD_SPAWN, Sm64Dimension.COURTYARD_SPAWN_YAW,
            "water", "",
            42.0,
            Sm64Dimension.COURTYARD_SPAWN, Sm64Dimension.COURTYARD_SPAWN_YAW,
            false, false,
            List.of(Sm64Stars.COURTYARD_MOAT_SECRET), null
    ));

    public static final StageDef LOBBY = register(new StageDef(
            "lobby", 0, "castle_inside", "lobby",
            "Peach's Castle Grand Lobby",
            Sm64Dimension.ORIGIN_LOBBY,
            Sm64Dimension.LOBBY_SPAWN, Sm64Dimension.LOBBY_SPAWN_YAW,
            "", "SEQ_LEVEL_INSIDE_CASTLE",
            42.0,
            Sm64Dimension.LOBBY_SPAWN, Sm64Dimension.LOBBY_SPAWN_YAW,
            false, false,
            List.of(Sm64Stars.TOAD_LOBBY_SECRET), null
    ));

    public static final StageDef BOB = register(new StageDef(
            "bob", 1, "bob", "bobomb_battlefield",
            "Bob-omb Battlefield",
            Sm64Dimension.ORIGIN_BOBOMB,
            Sm64Dimension.BOBOMB_SPAWN, Sm64Dimension.BOBOMB_SPAWN_YAW,
            "water", "SEQ_LEVEL_GRASS",
            42.0,
            Sm64Dimension.LOBBY_PAINTING_EXIT_POS, -90.0f,
            true, false,
            List.of(
                    Sm64Stars.KING_BOBOMB_SUMMIT,
                    Sm64Stars.FOOTRACE_WITH_KOOPA,
                    Sm64Stars.FLOATING_SKY_ISLAND,
                    Sm64Stars.EIGHT_RED_COINS,
                    Sm64Stars.MARIO_WINGS_TO_SKY,
                    Sm64Stars.CHAIN_CHOMP_FREED
            ),
            Sm64Stars.ONE_HUNDRED_COINS
    ));

    // Exact 1996 Tower of the Wing Cap (levels/totwc, cell (512, 80, 0), cloud_floor skybox!)
    public static final StageDef TOTWC = register(new StageDef(
            "totwc", 0, "totwc", "totwc",
            "Tower of the Wing Cap",
            Sm64Dimension.ORIGIN_TOTWC,
            Sm64Dimension.TOTWC_SPAWN, Sm64Dimension.TOTWC_SPAWN_YAW,
            "cloud_floor", "SEQ_EVENT_POWERUP",
            48.0, // Falling below the clouds warps cleanly back onto the Lobby Sun Carpet (WARP_NODE_WARP_FLOOR)!
            Sm64Dimension.LOBBY_SUN_CARPET.add(0.0, 0.4, 0.0), 180.0f,
            false, true,
            List.of(Sm64Stars.CASTLE_SUN_CARPET), null
    ));

    private Sm64StageRegistry() {}

    private static StageDef register(StageDef def) {
        BY_ID.put(def.id(), def);
        BY_MESH.put(def.meshId(), def);
        return def;
    }

    public static StageDef byId(String id) {
        if (id == null) {
            return COURTYARD;
        }
        return BY_ID.getOrDefault(id, COURTYARD);
    }

    public static StageDef byMeshId(String meshId) {
        if (meshId == null) {
            return COURTYARD;
        }
        return BY_MESH.getOrDefault(meshId, COURTYARD);
    }

    public static Collection<StageDef> allStages() {
        return Collections.unmodifiableCollection(BY_ID.values());
    }

    /**
     * 2D spatial stage lookup! Supports 30+ stages arranged on a 2D cell grid while remaining
     * 100% compatible with our original 3-zone coordinates (0,0), (0,300), (0,650), plus (512,0) etc.
     */
    public static StageDef detectStage(double x, double z) {
        StageDef best = COURTYARD;
        double bestDistSq = Double.MAX_VALUE;
        for (StageDef st : BY_ID.values()) {
            double dx = x - st.origin().x;
            double dz = z - st.origin().z;
            double dSq = dx * dx + dz * dz;
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = st;
            }
        }
        return best;
    }

    public static StageDef detectStage(Vec3 pos) {
        return detectStage(pos.x, pos.z);
    }
}
