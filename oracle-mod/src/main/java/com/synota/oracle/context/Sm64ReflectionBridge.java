package com.synota.oracle.context;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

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
 * Zero-dependency reflection bridge for optional {@code mario64_dimension:mushroom_kingdom} awareness.
 *
 * <p>Safely reads {@code com.synota.mario64.dimension.Sm64SavedData} when installed so Verity knows
 * Mario's exact collected Power Stars, Coins, Red Coins, and world landmarks without introducing any
 * compile-time or runtime mod dependency.
 */
public final class Sm64ReflectionBridge {
    public static final String MUSHROOM_KINGDOM_DIM = "mario64_dimension:mushroom_kingdom";
    public static final String TERRAIN_PROXY_BLOCK = "mario64_dimension:sm64_terrain_proxy";
    public static final int TOTAL_STARS = 6;

    private static final Map<String, String> STAR_TITLES = buildStarTitles();

    private static volatile boolean reflectionInitialized = false;
    private static volatile boolean reflectionAvailable = false;
    private static Method mGetSavedData;
    private static Method mGetPlayerStars;
    private static Method mGetCoins;
    private static Method mGetRedCoinCount;
    private static Method mIsChainChompFreed;
    private static Method mIsSunCarpetStarSpawned;
    private static Method mIsRedCoinStarSpawned;

    private Sm64ReflectionBridge() {}

    public static boolean isMushroomKingdom(String dimensionId) {
        return MUSHROOM_KINGDOM_DIM.equals(dimensionId);
    }

    public static String resolveAreaName(int z) {
        if (z < 160) {
            return "Peach's Castle Courtyard";
        }
        if (z < 480) {
            return "Peach's Castle Grand Lobby";
        }
        return "Course 1: Bob-omb Battlefield";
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
            case "mario64_dimension:yellow_coin", "mario64_dimension:coin" -> "Yellow Coin";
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
        if (blockId == null) {
            return null;
        }
        return switch (blockId) {
            case "mario64_dimension:sun_carpet" -> "Sun Carpet";
            case "mario64_dimension:painting_bobomb_portal" -> "Bob-omb Battlefield Painting";
            case "mario64_dimension:castle_painting_portal" -> "Peach's Castle Painting";
            case "mario64_dimension:star_door" -> "Star Door";
            case "mario64_dimension:exclamation_block" -> "Yellow Exclamation Box";
            case "mario64_dimension:green_warp_pipe" -> "Green Warp Pipe";
            case "mario64_dimension:return_warp_pipe" -> "Golden Return Warp Pipe";
            default -> null;
        };
    }

    public static WorldContextSnapshot.MushroomKingdomContext inspect(ServerLevel level, ServerPlayer player) {
        String area = resolveAreaName(player.blockPosition().getZ());
        initReflectionOnce();

        Set<String> collectedIds = new LinkedHashSet<>();
        int coins = 0;
        int redCoins = 0;
        boolean chainChompFreed = false;
        boolean sunCarpetStarSpawned = false;
        boolean redCoinStarSpawned = false;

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
                    Object redObj = mGetRedCoinCount.invoke(savedData, uuid);
                    if (redObj instanceof Number n) {
                        redCoins = n.intValue();
                    }
                    Object chompObj = mIsChainChompFreed.invoke(savedData);
                    if (chompObj instanceof Boolean b) {
                        chainChompFreed = b;
                    }
                    Object sunObj = mIsSunCarpetStarSpawned.invoke(savedData);
                    if (sunObj instanceof Boolean b) {
                        sunCarpetStarSpawned = b;
                    }
                    Object redStarObj = mIsRedCoinStarSpawned.invoke(savedData);
                    if (redStarObj instanceof Boolean b) {
                        redCoinStarSpawned = b;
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
        // Include any extra future Star IDs not in the base 6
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
                redCoinStarSpawned
        );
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
                mGetRedCoinCount = cls.getMethod("getRedCoinCount", UUID.class);
                mIsChainChompFreed = cls.getMethod("isChainChompFreed");
                mIsSunCarpetStarSpawned = cls.getMethod("isSunCarpetStarSpawned");
                mIsRedCoinStarSpawned = cls.getMethod("isRedCoinStarSpawned");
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
        m.put("chain_chomp_freed", "Behind Chain Chomp's Gate");
        m.put("eight_red_coins", "Find the 8 Red Coins");
        m.put("floating_sky_island", "Mario Wings to the Sky");
        m.put("castle_sun_carpet", "Tower of the Sun Carpet");
        m.put("courtyard_moat_secret", "Secret of the Castle Moat");
        return m;
    }

    public static boolean isSm64EntityId(String entityId) {
        return entityId != null && entityId.toLowerCase(Locale.ROOT).startsWith("mario64_dimension:");
    }
}
