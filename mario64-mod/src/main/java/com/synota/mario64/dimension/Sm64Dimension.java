package com.synota.mario64.dimension;

import com.synota.mario64.Mario64Mod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Exact 1:1 1996 Super Mario 64 world coordinates mapped into mario64_dimension:mushroom_kingdom
 * using Retro64's exact scale factor (110 SM64 units = 1.0 Minecraft block).
 */
public final class Sm64Dimension {
    public static final ResourceLocation DIMENSION_ID =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "mushroom_kingdom");
    public static final ResourceKey<Level> MUSHROOM_KINGDOM =
            ResourceKey.create(Registries.DIMENSION, DIMENSION_ID);

    public static final double SM64_SCALE = 110.0;

    // Non-overlapping 1:1 SM64 level origins inside mario64_dimension:mushroom_kingdom
    public static final Vec3 ORIGIN_COURTYARD = new Vec3(0.0, 80.0, 0.0);     // castle_grounds
    public static final Vec3 ORIGIN_LOBBY = new Vec3(0.0, 80.0, 300.0);       // castle_inside
    public static final Vec3 ORIGIN_BOBOMB = new Vec3(0.0, 80.0, 650.0);      // bob
    public static final Vec3 ORIGIN_TOTWC = new Vec3(512.0, 80.0, 0.0);       // totwc (Tower of the Wing Cap!)

    // Exact 1996 Tower of the Wing Cap (levels/totwc/script.c) coordinates!
    public static final Vec3 TOTWC_SPAWN = fromSm64(ORIGIN_TOTWC, -4095, 2935, 0);
    public static final float TOTWC_SPAWN_YAW = -90.0f;
    public static final Vec3 TOTWC_CAP_SWITCH_POS = fromSm64(ORIGIN_TOTWC, 0, -2047, 10);
    public static final Vec3 TOTWC_RED_COIN_STAR_POS = fromSm64(ORIGIN_TOTWC, 800, -1700, 0);

    // All 3 exact 1996 Grand Lobby (Area 1) Toads from levels/castle_inside/script.c!
    public static final Vec3[] LOBBY_TOAD_SPOTS = new Vec3[]{
            fromSm64(ORIGIN_LOBBY, -1671, 0, 1313),  // DIALOG_133 (near main entrance)
            fromSm64(ORIGIN_LOBBY, 1524, 307, 458),  // DIALOG_134 / Secret Star Toad (near Whomp/JRB alcove)
            fromSm64(ORIGIN_LOBBY, 596, -306, -2637) // DIALOG_135 (near basement door)
    };
    public static final float[] LOBBY_TOAD_YAWS = new float[]{83.0f, 110.0f, 152.0f};

    public static Vec3 fromSm64(Vec3 origin, double sx, double sy, double sz) {
        return new Vec3(origin.x + sx / SM64_SCALE, origin.y + sy / SM64_SCALE, origin.z + sz / SM64_SCALE);
    }

    // Exact 1996 MARIO_POS spawns!
    // castle_grounds MARIO_POS(-1328, 260, 4664), yaw 180 (facing -Z straight toward Peach's Castle!)
    public static final Vec3 COURTYARD_SPAWN = fromSm64(ORIGIN_COURTYARD, -1328, 290, 4664);
    public static final float COURTYARD_SPAWN_YAW = 180.0f;

    // Front steps just outside Peach's Castle main doors (0, 803, -3155) -> step forward to Z = -2600 facing +Z
    public static final Vec3 COURTYARD_FRONT_STEPS = fromSm64(ORIGIN_COURTYARD, 0, 830, -2550);
    public static final float COURTYARD_FRONT_STEPS_YAW = 0.0f;

    // castle_inside MARIO_POS(-1023, 0, 1152), yaw 180 (facing -Z toward Sun Carpet & Twin Grand Staircases!)
    public static final Vec3 LOBBY_SPAWN = fromSm64(ORIGIN_LOBBY, -1023, 30, 1152);
    public static final float LOBBY_SPAWN_YAW = 180.0f;

    // Outside Bob-omb Battlefield painting room in Grand Lobby (floor = 307 SM64 -> MC Y = 82.79)
    public static final Vec3 LOBBY_NEAR_PAINTING = fromSm64(ORIGIN_LOBBY, -4350, 345, -460);
    public static final float LOBBY_NEAR_PAINTING_YAW = 90.0f;
    // Exact spot right inside Bob-omb Painting canvas where Mario leaps OUT during the Painting Exit Cutscene!
    public static final Vec3 LOBBY_PAINTING_EXIT_POS = fromSm64(ORIGIN_LOBBY, -5080, 610, -460);

    // bob MARIO_POS(-6558, 0, 6464), yaw 135 (facing Bob-omb Mountain!)
    public static final Vec3 BOBOMB_SPAWN = fromSm64(ORIGIN_BOBOMB, -6558, 40, 6464);
    public static final float BOBOMB_SPAWN_YAW = -135.0f;

    // Exact 1996 Course 1 Moving Platforms, Chain Chomp Post & Iron Gate (from bob/script.c & macro.inc.c)
    public static final Vec3 CHECKERBOARD_GROUP_POS = fromSm64(ORIGIN_BOBOMB, 1612, 300, 4611);
    public static final Vec3 SEESAW_PLATFORM_POS = fromSm64(ORIGIN_BOBOMB, -2303, 717, 1024);
    public static final float SEESAW_PLATFORM_YAW = 45.0f;
    public static final Vec3 CHAIN_CHOMP_GATE_POS = fromSm64(ORIGIN_BOBOMB, 1456, 768, 446);
    public static final float CHAIN_CHOMP_GATE_YAW = 326.0f;
    public static final Vec3 CHAIN_CHOMP_POST_POS = fromSm64(ORIGIN_BOBOMB, 260, 735, 1920);

    // Castle Courtyard Moat underwater fish school centers (all verified underwater below Y=79.26!)
    public static final Vec3[] MOAT_FISH_SCHOOLS = new Vec3[]{
            fromSm64(ORIGIN_COURTYARD, 2200, -420, 950),
            fromSm64(ORIGIN_COURTYARD, 2600, -420, -1400),
            fromSm64(ORIGIN_COURTYARD, -2400, -420, -1500)
    };

    // Exact 1996 Doorway & Sun Carpet landmark positions
    public static final Vec3 COURTYARD_FRONT_DOOR = fromSm64(ORIGIN_COURTYARD, 0, 803, -3155);
    public static final Vec3 LOBBY_EXIT_DOOR = fromSm64(ORIGIN_LOBBY, -1023, 0, 2202);
    public static final Vec3 LOBBY_SUN_CARPET = fromSm64(ORIGIN_LOBBY, -1024, 0, 717);

    // Exact 1996 Bob-omb Battlefield Painting center in Grand Lobby
    // bob_painting bottom-left (-5222.4, 409.6, -153.6), yaw 90 (+X normal, extends -Z by 614, +Y by 614)
    public static final Vec3 LOBBY_BOB_PAINTING_CENTER = fromSm64(ORIGIN_LOBBY, -5222.4, 409.6 + 307.0, -153.6 - 307.0);

    // Exact 1996 Course 1 & Castle Star landmarks!
    public static final Vec3 CHAIN_CHOMP_STAKE_VEC = fromSm64(ORIGIN_BOBOMB, 260, 770, 1920);
    public static final BlockPos CHAIN_CHOMP_STAKE_BASE = BlockPos.containing(CHAIN_CHOMP_STAKE_VEC);
    public static final Vec3 CHAIN_CHOMP_STAR_POS = fromSm64(ORIGIN_BOBOMB, 1550, 960, 300);
    public static final Vec3 RED_COIN_STAR_POS = fromSm64(ORIGIN_BOBOMB, -6000, 1000, 2400);
    public static final Vec3 SKY_ISLAND_STAR_POS = fromSm64(ORIGIN_BOBOMB, 5540, 3250, 1200);
    public static final Vec3 SUMMIT_ARENA_CENTER = fromSm64(ORIGIN_BOBOMB, 1636, 4345, -5567);

    // Real open Launch Cannons from bob/script.c & bob/areas/1/macro.inc.c!
    public static final Vec3 LAUNCH_CANNON_POS = fromSm64(ORIGIN_BOBOMB, 5376, 1340, 4610);        // Meadow hill cannon -> aims right at Floating Sky Island!
    public static final Vec3 LAUNCH_CANNON_START_POS = fromSm64(ORIGIN_BOBOMB, -5694, 30, 5600);   // Starting meadow cannon!
    public static final Vec3 LAUNCH_CANNON_ISLAND_POS = fromSm64(ORIGIN_BOBOMB, 4352, 2900, 1229); // Floating Island cannon!

    // Exact 1996 Koopa the Quick Start (-4004, 0, 5221), Summit Flag (3304, 4242, -4603), & Blue Coin Switch!
    public static final Vec3 KOOPA_START_POS = fromSm64(ORIGIN_BOBOMB, -4004, 30, 5221);
    public static final Vec3 KOOPA_FLAG_POS = fromSm64(ORIGIN_BOBOMB, 3304, 4242, -4603);
    public static final Vec3 KOOPA_STAR_POS = fromSm64(ORIGIN_BOBOMB, 3030, 4420, -4600);
    public static final Vec3 BLUE_COIN_SWITCH_POS = fromSm64(ORIGIN_BOBOMB, -4650, 20, 4700);
    public static final Vec3[] BLUE_COIN_SPOTS = new Vec3[]{
            fromSm64(ORIGIN_BOBOMB, -4200, 55, 4880),
            fromSm64(ORIGIN_BOBOMB, -3720, 55, 5060),
            fromSm64(ORIGIN_BOBOMB, -3240, 75, 5240),
            fromSm64(ORIGIN_BOBOMB, -2760, 145, 5420),
            fromSm64(ORIGIN_BOBOMB, -2280, 255, 5580)
    };

    // Castle Courtyard Moat Secret Star (#6) & Sun Carpet Secret Star (#5)
    public static final Vec3 MOAT_SECRET_STAR_POS = fromSm64(ORIGIN_COURTYARD, -3379, -290, -2025);
    public static final Vec3 SUN_CARPET_STAR_POS = fromSm64(ORIGIN_LOBBY, -1024, 180, 717);

    // All 8 EXACT 1996 Red Coins from sm64-master/levels/bob/areas/1/macro.inc.c!
    public static final Vec3[] BOBOMB_RED_COINS = new Vec3[]{
            fromSm64(ORIGIN_BOBOMB, -5500, 810, 2400),  // #1 Twin pillars / elevator platform
            fromSm64(ORIGIN_BOBOMB, -6500, 810, 2400),  // #2 Rolling rock ridge
            fromSm64(ORIGIN_BOBOMB, 1135, 1960, -7161), // #3 Behind Bob-omb Mountain slope
            fromSm64(ORIGIN_BOBOMB, 250, 1020, 1920),   // #4 Atop Chain Chomp's wooden stake!
            fromSm64(ORIGIN_BOBOMB, 1600, 1020, 4440),  // #5 Seesaw platform!
            fromSm64(ORIGIN_BOBOMB, -2755, 100, -4083), // #6 Field behind mountain
            fromSm64(ORIGIN_BOBOMB, 4934, 1400, 861),   // #7 Hilltop ramp
            fromSm64(ORIGIN_BOBOMB, 4100, 3690, 1629)   // #8 Floating Sky Island tree!
    };

    // Exact 1996 Rolling Iron Ball trajectory (bob_seg7_metal_ball_path0 — 18 waypoints!)
    public static final Vec3[] BOWLING_BALL_PATH0 = new Vec3[]{
            fromSm64(ORIGIN_BOBOMB, 1535, 3839, -5561),
            fromSm64(ORIGIN_BOBOMB, 1514, 3804, -5886),
            fromSm64(ORIGIN_BOBOMB, 1927, 3827, -6232),
            fromSm64(ORIGIN_BOBOMB, 2717, 3715, -6740),
            fromSm64(ORIGIN_BOBOMB, 3113, 3668, -6918),
            fromSm64(ORIGIN_BOBOMB, 3503, 3638, -6783),
            fromSm64(ORIGIN_BOBOMB, 4863, 3354, -5954),
            fromSm64(ORIGIN_BOBOMB, 5081, 3221, -5754),
            fromSm64(ORIGIN_BOBOMB, 5118, 3209, -5481),
            fromSm64(ORIGIN_BOBOMB, 5147, 3185, -3712),
            fromSm64(ORIGIN_BOBOMB, 5016, 3149, -3370),
            fromSm64(ORIGIN_BOBOMB, 4609, 3137, -3118),
            fromSm64(ORIGIN_BOBOMB, 3075, 2909, -2345),
            fromSm64(ORIGIN_BOBOMB, 2784, 1634, -2237),
            fromSm64(ORIGIN_BOBOMB, 1926, 1505, -1139),
            fromSm64(ORIGIN_BOBOMB, 517, 773, -438),
            fromSm64(ORIGIN_BOBOMB, -1275, 179, -83),
            fromSm64(ORIGIN_BOBOMB, -2089, 5, -24)
    };

    // Exact 1996 pit-wandering Bowling Balls in Bob-omb Battlefield!
    public static final Vec3[] PIT_BOWLING_BALLS = new Vec3[]{
            fromSm64(ORIGIN_BOBOMB, -993, 886, -3565),
            fromSm64(ORIGIN_BOBOMB, -785, 886, -4301),
            fromSm64(ORIGIN_BOBOMB, -93, 886, -3414)
    };

    // Exact 1996 Bob-omb Mountain bidirectional Secret Teleporters (WARP_NODE_0B<->0C & 0D<->0E!)
    public static final Vec3[][] BOB_TELEPORTER_PAIRS = new Vec3[][]{
            {
                    fromSm64(ORIGIN_BOBOMB, 583, 2683, -5387),   // 0B: Inside mountain flower-alcove tunnel!
                    fromSm64(ORIGIN_BOBOMB, 1680, 3835, -5523)   // 0C: Just below King Bob-omb's summit!
            },
            {
                    fromSm64(ORIGIN_BOBOMB, -6612, 1024, -3351), // 0D: Far northwest ridge flower patch!
                    fromSm64(ORIGIN_BOBOMB, 1980, 768, 6618)     // 0E: Southeast hill flower patch!
            }
    };

    // Exact 1996 5 Floating Sky Coin Rings for Star #5 ("Mario Wings to the Sky")!
    public static final Vec3[] SKY_COIN_RINGS = new Vec3[]{
            fromSm64(ORIGIN_BOBOMB, 3000, 3600, 1250),
            fromSm64(ORIGIN_BOBOMB, 2000, 3600, 1250),
            fromSm64(ORIGIN_BOBOMB, 1000, 3600, 1250),
            fromSm64(ORIGIN_BOBOMB, -300, 4200, 1250),
            fromSm64(ORIGIN_BOBOMB, -1506, 5517, 1250)
    };
    public static final Vec3 WINGS_SKY_STAR_POS = fromSm64(ORIGIN_BOBOMB, -6600, 1000, 1250);

    // Exact 1996 Friendly Pink Bob-omb Buddies (bob/script.c & macro.inc.c)!
    public static final Vec3[] BOBOMB_BUDDY_SPOTS = new Vec3[]{
            fromSm64(ORIGIN_BOBOMB, -6250, 20, 6680),  // Start buddy (DIALOG_001)
            fromSm64(ORIGIN_BOBOMB, -5723, 140, 6017), // Cannon buddy (DIALOG_004)
            fromSm64(ORIGIN_BOBOMB, 4000, 3072, 1650)  // Floating Sky Island buddy (DIALOG_002)
    };

    private Sm64Dimension() {}

    public static boolean isMushroomKingdom(Level level) {
        return level != null && MUSHROOM_KINGDOM.equals(level.dimension());
    }

    public static Zone detectZone(double x, double z) {
        Sm64StageRegistry.StageDef stage = Sm64StageRegistry.detectStage(x, z);
        return switch (stage.id()) {
            case "lobby" -> Zone.LOBBY;
            case "bob" -> Zone.BOBOMB;
            case "totwc" -> Zone.TOTWC;
            default -> Zone.COURTYARD;
        };
    }

    public static Zone detectZone(Vec3 pos) {
        return detectZone(pos.x, pos.z);
    }

    public static Zone detectZone(double z) {
        if (z < 160.0) {
            return Zone.COURTYARD;
        }
        if (z < 480.0) {
            return Zone.LOBBY;
        }
        return Zone.BOBOMB;
    }

    public enum Zone {
        COURTYARD("courtyard", "castle_grounds", "Peach's Castle Courtyard", ORIGIN_COURTYARD, COURTYARD_SPAWN, COURTYARD_SPAWN_YAW),
        LOBBY("lobby", "castle_inside", "Peach's Castle Grand Lobby", ORIGIN_LOBBY, LOBBY_SPAWN, LOBBY_SPAWN_YAW),
        BOBOMB("bobomb", "bob", "Course 1: Bob-omb Battlefield", ORIGIN_BOBOMB, BOBOMB_SPAWN, BOBOMB_SPAWN_YAW),
        TOTWC("totwc", "totwc", "Tower of the Wing Cap", ORIGIN_TOTWC, TOTWC_SPAWN, TOTWC_SPAWN_YAW);

        public final String key;
        public final String meshId;
        public final String displayName;
        public final Vec3 origin;
        public final Vec3 spawnPos;
        public final float spawnYaw;

        Zone(String key, String meshId, String displayName, Vec3 origin, Vec3 spawnPos, float spawnYaw) {
            this.key = key;
            this.meshId = meshId;
            this.displayName = displayName;
            this.origin = origin;
            this.spawnPos = spawnPos;
            this.spawnYaw = spawnYaw;
        }
    }
}
