package com.synota.oracle.context;

import com.synota.oracle.config.OracleConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Zero-dependency reflection bridge for optional {@code mario64_dimension:mushroom_kingdom} awareness (SM64 v8).
 *
 * <p>Safely reads {@code com.synota.mario64.dimension.Sm64SavedData} when installed so Verity knows
 * Mario's exact collected Power Stars (out of 10), Coins, Red Coins, Wing Cap/Cannon unlock flags,
 * active Act, and world landmarks without introducing any compile-time or runtime mod dependency.
 */
public final class Sm64ReflectionBridge {
    public static final String MUSHROOM_KINGDOM_DIM = "mario64_dimension:mushroom_kingdom";
    public static final String TERRAIN_PROXY_BLOCK = "mario64_dimension:sm64_terrain_proxy";
    public static final String WATER_PROXY_BLOCK = "mario64_dimension:sm64_water_proxy";
    public static final int TOTAL_STARS = 10;

    private static final Map<String, String> STAR_TITLES = buildStarTitles();

    private static volatile boolean reflectionInitialized = false;
    private static volatile boolean reflectionAvailable = false;
    private static Method mGetSavedData;
    private static Method mGetPlayerStars;
    private static Method mGetCoins;
    private static Method mGetRedCoinCount;
    private static Method mGetCourseRedCoinCount;
    private static Method mIsChainChompFreed;
    private static Method mIsSunCarpetStarSpawned;
    private static Method mIsRedCoinStarSpawned;
    private static Method mIsRedCoinStarSpawnedByCourse;
    private static Method mIsWingCapUnlocked;
    private static Method mAreCourseCannonsUnlocked;
    private static Method mGetActiveCourseAct;

    private Sm64ReflectionBridge() {}

    public static boolean isImmersionEnabled() {
        try {
            return OracleConfig.SERVER.enableMushroomKingdomImmersion.get();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isMushroomKingdom(String dimensionId) {
        return isImmersionEnabled() && MUSHROOM_KINGDOM_DIM.equals(dimensionId);
    }

    public static String resolveAreaName(int x, int z) {
        if (x >= 256 && z < 256) {
            return "Tower of the Wing Cap";
        }
        if (z < 160) {
            return "Peach's Castle Courtyard";
        }
        if (z < 480) {
            return "Peach's Castle Grand Lobby";
        }
        return "Course 1: Bob-omb Battlefield";
    }

    public static String resolveCourseId(int x, int z) {
        if (x >= 256 && z < 256) {
            return "totwc";
        }
        return "bob";
    }

    /**
     * Maps {@code mario64_dimension:*} entity registry IDs to crisp, in-universe human names.
     */
    public static String friendlyEntityName(String entityId, String rawDisplayName) {
        if (entityId == null) {
            return rawDisplayName != null ? rawDisplayName : "Unknown";
        }
        return switch (entityId) {
            case "mario64_dimension:king_bob_omb" -> "King Bob-omb";
            case "mario64_dimension:chain_chomp" -> "Chain Chomp";
            case "mario64_dimension:bob_omb" -> "Bob-omb";
            case "mario64_dimension:goomba" -> "Goomba";
            case "mario64_dimension:launch_cannon" -> "Launch Cannon";
            case "mario64_dimension:red_coin" -> "Red Coin";
            case "mario64_dimension:blue_coin" -> "Blue Coin";
            case "mario64_dimension:yellow_coin", "mario64_dimension:coin" -> "Yellow Coin";
            case "mario64_dimension:toad" -> "Toad";
            case "mario64_dimension:bobomb_buddy" -> "Pink Bob-omb Buddy";
            case "mario64_dimension:koopa_quick" -> "Koopa the Quick";
            case "mario64_dimension:koopa_flag" -> "Summit Finish Flag";
            case "mario64_dimension:bowling_ball" -> "Rolling Iron Boulder";
            case "mario64_dimension:blue_fish" -> "Blue Fish";
            case "mario64_dimension:blue_coin_switch" -> "Blue Coin Switch";
            case "mario64_dimension:cap_switch" -> "Red Wing Cap Switch";
            case "mario64_dimension:sm64_door" -> "Castle Door";
            case "mario64_dimension:water_bomb" -> "Water Bomb";
            case "mario64_dimension:wooden_post" -> "Wooden Post";
            case "mario64_dimension:sky_coin_ring" -> "Sky Coin Ring";
            case "mario64_dimension:checkerboard_platform" -> "Checkerboard Elevator";
            case "mario64_dimension:seesaw_platform" -> "Seesaw Bridge";
            case "mario64_dimension:chain_chomp_gate" -> "Chain Chomp's Gate";
            case "mario64_dimension:power_star" -> {
                if (rawDisplayName != null && !rawDisplayName.isBlank()) {
                    String cleaned = rawDisplayName.replace("★", "").trim();
                    if (!cleaned.isEmpty() && !cleaned.equalsIgnoreCase("Power Star")) {
                        yield "Power Star (" + cleaned + ")";
                    }
                }
                yield "Power Star";
            }
            default -> rawDisplayName != null && !rawDisplayName.isBlank() ? rawDisplayName : entityId;
        };
    }

    /**
     * Maps notable SM64 interactive landmark blocks to clean in-universe names (never exposing Minecraft IDs).
     */
    public static String friendlyLandmarkName(String blockId) {
        return friendlyLandmarkName(blockId, null);
    }

    public static String friendlyLandmarkName(String blockId, BlockState state) {
        if (blockId == null) {
            return null;
        }
        return switch (blockId) {
            case "mario64_dimension:sun_carpet" -> "Sun Carpet";
            case "mario64_dimension:painting_bobomb_portal" -> "Bob-omb Battlefield Painting";
            case "mario64_dimension:castle_painting_portal" -> "Peach's Castle Painting";
            case "mario64_dimension:star_door" -> "Star Door";
            case "mario64_dimension:exclamation_block" -> isRedExclamationBlock(state)
                    ? "Red Wing Cap Box"
                    : "Yellow Exclamation Box";
            case "mario64_dimension:green_warp_pipe" -> "Green Warp Pipe";
            case "mario64_dimension:return_warp_pipe" -> "Golden Return Warp Pipe";
            default -> null;
        };
    }

    private static boolean isRedExclamationBlock(BlockState state) {
        if (state == null) {
            return false;
        }
        for (Property<?> prop : state.getProperties()) {
            if ("red".equals(prop.getName())) {
                return Boolean.TRUE.equals(state.getValue(prop));
            }
        }
        return false;
    }

    public static WorldContextSnapshot.MushroomKingdomContext inspect(ServerLevel level, ServerPlayer player) {
        int px = player.blockPosition().getX();
        int pz = player.blockPosition().getZ();
        String area = resolveAreaName(px, pz);
        String activeCourseId = resolveCourseId(px, pz);
        initReflectionOnce();

        Set<String> collectedIds = new LinkedHashSet<>();
        int coins = 0;
        int redCoins = 0;
        boolean chainChompFreed = false;
        boolean sunCarpetStarSpawned = false;
        boolean redCoinStarSpawned = false;
        boolean wingCapUnlocked = false;
        boolean cannonsUnlocked = false;
        int activeCourseAct = 0;

        if (reflectionAvailable && level != null && player != null) {
            try {
                Object savedData = mGetSavedData.invoke(null, level);
                if (savedData != null) {
                    UUID uuid = player.getUUID();
                    Object starsObj = mGetPlayerStars.invoke(savedData, uuid);
                    if (starsObj instanceof Iterable<?> iter) {
                        for (Object item : iter) {
                            if (item != null) {
                                collectedIds.add(String.valueOf(item));
                            }
                        }
                    }
                    Object coinsObj = mGetCoins.invoke(savedData, uuid);
                    if (coinsObj instanceof Number n) {
                        coins = n.intValue();
                    }
                    if (mGetCourseRedCoinCount != null) {
                        Object redObj = mGetCourseRedCoinCount.invoke(savedData, activeCourseId);
                        if (redObj instanceof Number n) {
                            redCoins = n.intValue();
                        }
                    } else if (mGetRedCoinCount != null) {
                        Object redObj = mGetRedCoinCount.invoke(savedData, uuid);
                        if (redObj instanceof Number n) {
                            redCoins = n.intValue();
                        }
                    }
                    if (mIsChainChompFreed != null) {
                        Object chompObj = mIsChainChompFreed.invoke(savedData);
                        if (chompObj instanceof Boolean b) {
                            chainChompFreed = b;
                        }
                    }
                    if (mIsSunCarpetStarSpawned != null) {
                        Object sunObj = mIsSunCarpetStarSpawned.invoke(savedData);
                        if (sunObj instanceof Boolean b) {
                            sunCarpetStarSpawned = b;
                        }
                    }
                    if (mIsRedCoinStarSpawnedByCourse != null) {
                        Object redStarObj = mIsRedCoinStarSpawnedByCourse.invoke(savedData, activeCourseId);
                        if (redStarObj instanceof Boolean b) {
                            redCoinStarSpawned = b;
                        }
                    } else if (mIsRedCoinStarSpawned != null) {
                        Object redStarObj = mIsRedCoinStarSpawned.invoke(savedData);
                        if (redStarObj instanceof Boolean b) {
                            redCoinStarSpawned = b;
                        }
                    }
                    if (mIsWingCapUnlocked != null) {
                        Object wingObj = mIsWingCapUnlocked.invoke(savedData);
                        if (wingObj instanceof Boolean b) {
                            wingCapUnlocked = b;
                        }
                    }
                    if (mAreCourseCannonsUnlocked != null) {
                        Object cannonObj = mAreCourseCannonsUnlocked.invoke(savedData, "bob");
                        if (cannonObj instanceof Boolean b) {
                            cannonsUnlocked = b;
                        }
                    }
                    if (mGetActiveCourseAct != null && "Course 1: Bob-omb Battlefield".equals(area)) {
                        Object actObj = mGetActiveCourseAct.invoke(savedData, "bob");
                        if (actObj instanceof Number n) {
                            activeCourseAct = n.intValue();
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Gracefully degrade if SM64 mod internals change
            }
        }

        List<String> collectedTitles = new ArrayList<>();
        List<String> remainingTitles = new ArrayList<>();
        for (Map.Entry<String, String> entry : STAR_TITLES.entrySet()) {
            if (collectedIds.contains(entry.getKey())) {
                collectedTitles.add(entry.getValue());
            } else {
                remainingTitles.add(entry.getValue());
            }
        }
        // Include any extra future Star IDs not in the base 10
        for (String id : collectedIds) {
            if (!STAR_TITLES.containsKey(id)) {
                collectedTitles.add(id.replace('_', ' '));
            }
        }

        return new WorldContextSnapshot.MushroomKingdomContext(
                area,
                collectedIds.size(),
                TOTAL_STARS,
                List.copyOf(collectedTitles),
                List.copyOf(remainingTitles),
                coins,
                redCoins,
                chainChompFreed,
                sunCarpetStarSpawned,
                redCoinStarSpawned,
                wingCapUnlocked,
                cannonsUnlocked,
                activeCourseAct
        );
    }

    private static Method findOptionalMethod(Class<?> cls, String name, Class<?>... params) {
        try {
            return cls.getMethod(name, params);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private static void initReflectionOnce() {
        if (reflectionInitialized) {
            return;
        }
        synchronized (Sm64ReflectionBridge.class) {
            if (reflectionInitialized) {
                return;
            }
            try {
                Class<?> cls = Class.forName("com.synota.mario64.dimension.Sm64SavedData");
                mGetSavedData = cls.getMethod("get", ServerLevel.class);
                mGetPlayerStars = cls.getMethod("getPlayerStars", UUID.class);
                mGetCoins = cls.getMethod("getCoins", UUID.class);
                mGetRedCoinCount = findOptionalMethod(cls, "getRedCoinCount", UUID.class);
                mGetCourseRedCoinCount = findOptionalMethod(cls, "getCourseRedCoinCount", String.class);
                mIsChainChompFreed = findOptionalMethod(cls, "isChainChompFreed");
                mIsSunCarpetStarSpawned = findOptionalMethod(cls, "isSunCarpetStarSpawned");
                mIsRedCoinStarSpawned = findOptionalMethod(cls, "isRedCoinStarSpawned");
                mIsRedCoinStarSpawnedByCourse = findOptionalMethod(cls, "isRedCoinStarSpawned", String.class);
                mIsWingCapUnlocked = findOptionalMethod(cls, "isWingCapUnlocked");
                mAreCourseCannonsUnlocked = findOptionalMethod(cls, "areCourseCannonsUnlocked", String.class);
                mGetActiveCourseAct = findOptionalMethod(cls, "getActiveCourseAct", String.class);
                reflectionAvailable = true;
            } catch (Throwable ignored) {
                reflectionAvailable = false;
            } finally {
                reflectionInitialized = true;
            }
        }
    }

    private static Map<String, String> buildStarTitles() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("king_bobomb_summit", "Big Bob-omb on the Summit");
        m.put("footrace_with_koopa", "Footrace with Koopa the Quick");
        m.put("floating_sky_island", "Shoot to the Island in the Sky");
        m.put("eight_red_coins", "Find the 8 Red Coins");
        m.put("mario_wings_to_sky", "Mario Wings to the Sky");
        m.put("chain_chomp_freed", "Behind Chain Chomp's Gate");
        m.put("one_hundred_coins", "100-Coin Power Star");
        m.put("castle_sun_carpet", "Tower of the Wing Cap");
        m.put("courtyard_moat_secret", "Secret of the Castle Moat");
        m.put("toad_lobby_secret", "Toad's Castle Secret Star");
        return m;
    }

    public static boolean isSm64EntityId(String entityId) {
        return entityId != null && entityId.toLowerCase(Locale.ROOT).startsWith("mario64_dimension:");
    }
}
