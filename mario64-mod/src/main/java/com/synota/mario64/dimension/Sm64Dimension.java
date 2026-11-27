package com.synota.mario64.dimension;

import com.synota.mario64.Mario64Mod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Coordinates, zone definitions, and ResourceKeys for mario64_dimension:mushroom_kingdom.
 */
public final class Sm64Dimension {
    public static final ResourceLocation DIMENSION_ID =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "mushroom_kingdom");
    public static final ResourceKey<Level> MUSHROOM_KINGDOM =
            ResourceKey.create(Registries.DIMENSION, DIMENSION_ID);

    // Exact spawn/warp positions matching generate_sm64_structures.py
    public static final Vec3 COURTYARD_SPAWN = new Vec3(0.5, 65.2, -33.5);
    public static final float COURTYARD_SPAWN_YAW = 0.0f; // Faces South (+Z) straight at Peach's Castle!

    public static final Vec3 COURTYARD_FRONT_STEPS = new Vec3(0.5, 66.2, -6.5);
    public static final float COURTYARD_FRONT_STEPS_YAW = 180.0f; // Faces North (-Z) back across the bridge

    public static final Vec3 LOBBY_SPAWN = new Vec3(0.5, 65.2, 221.5);
    public static final float LOBBY_SPAWN_YAW = 0.0f; // Faces South (+Z) into the Grand Lobby!

    public static final Vec3 LOBBY_NEAR_PAINTING = new Vec3(-10.5, 65.2, 240.5);
    public static final float LOBBY_NEAR_PAINTING_YAW = -90.0f; // Faces East (+X) back toward hall

    public static final Vec3 BOBOMB_SPAWN = new Vec3(0.5, 65.2, 560.5);
    public static final float BOBOMB_SPAWN_YAW = 0.0f; // Faces South (+Z) toward Bob-omb Mountain!

    // Landmark anchors
    public static final BlockPos CHAIN_CHOMP_STAKE_BASE = new BlockPos(-20, 65, 595);
    public static final Vec3 CHAIN_CHOMP_STAR_POS = new Vec3(-20.0, 67.2, 591.0);
    public static final Vec3 RED_COIN_STAR_POS = new Vec3(0.5, 68.0, 594.5);
    public static final Vec3 SKY_ISLAND_STAR_POS = new Vec3(31.5, 92.2, 605.5);
    public static final Vec3 SUMMIT_ARENA_CENTER = new Vec3(0.5, 97.2, 622.5);
    public static final Vec3 LAUNCH_CANNON_POS = new Vec3(22.5, 65.0, 578.5);
    public static final Vec3 MOAT_SECRET_STAR_POS = new Vec3(23.5, 62.5, -13.0);
    public static final Vec3 SUN_CARPET_STAR_POS = new Vec3(0.5, 66.8, 240.5);

    // 8 Red Coins in Course 1: Bob-omb Battlefield (matching generate_sm64_structures.py landmarks!)
    public static final Vec3[] BOBOMB_RED_COINS = new Vec3[]{
            new Vec3(-9.5, 71.2, 573.5),  // #1 Twin stone ruin pillars
            new Vec3(0.5, 68.2, 587.5),   // #2 Overhead wooden bridge gate
            new Vec3(-19.5, 69.5, 595.5), // #3 Atop Chain Chomp's wooden stake
            new Vec3(34.5, 92.2, 605.5),  // #4 Floating Sky Island
            new Vec3(14.5, 71.2, 606.5),  // #5 Seesaw wooden plank bridge
            new Vec3(23.5, 74.5, 616.5),  // #6 Grassy hillside bluff
            new Vec3(0.5, 67.2, 610.5),   // #7 Inside Bob-omb Mountain shortcut tunnel
            new Vec3(14.5, 81.8, 631.5)   // #8 Mid-mountain spiral path overlook ledge
    };

    private Sm64Dimension() {}

    public static boolean isMushroomKingdom(Level level) {
        return level != null && MUSHROOM_KINGDOM.equals(level.dimension());
    }

    public static Zone detectZone(double z) {
        if (z < 120.0) {
            return Zone.COURTYARD;
        }
        if (z < 420.0) {
            return Zone.LOBBY;
        }
        return Zone.BOBOMB;
    }

    public enum Zone {
        COURTYARD("courtyard", "Peach's Castle Courtyard", COURTYARD_SPAWN, COURTYARD_SPAWN_YAW),
        LOBBY("lobby", "Peach's Castle Grand Lobby", LOBBY_SPAWN, LOBBY_SPAWN_YAW),
        BOBOMB("bobomb", "Course 1: Bob-omb Battlefield", BOBOMB_SPAWN, BOBOMB_SPAWN_YAW);

        public final String key;
        public final String displayName;
        public final Vec3 spawnPos;
        public final float spawnYaw;

        Zone(String key, String displayName, Vec3 spawnPos, float spawnYaw) {
            this.key = key;
            this.displayName = displayName;
            this.spawnPos = spawnPos;
            this.spawnYaw = spawnYaw;
        }
    }
}
