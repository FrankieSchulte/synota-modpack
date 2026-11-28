package com.synota.mario64.dimension;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent world state for mario64_dimension:mushroom_kingdom.
 * Tracks idempotent structure placement, per-player collected Power Stars, Course Coins, and Red Coins.
 */
public final class Sm64SavedData extends SavedData {
    private static final String DATA_NAME = "mario64_dimension_state";

    public static final int CURRENT_SCHEMA_VERSION = 6;

    private boolean structuresPlaced = false;
    private int schemaVersion = 0;
    private boolean sunCarpetStarSpawned = false;
    private boolean redCoinStarSpawned = false;
    private boolean hundredCoinStarSpawned = false;
    private boolean koopaStarSpawned = false;
    private boolean wingsStarSpawned = false;
    private boolean chainChompFreed = false;
    private int courseResetVersion = 0;

    // Server-wide shared Star progression: collecting any Star marks it collected for ALL players!
    private final Set<String> serverStars = new HashSet<>();
    private final Set<String> unlockedDoors = new HashSet<>();
    private final Set<Integer> skyRingsCollected = new HashSet<>();
    private final Map<UUID, Integer> playerCoins = new HashMap<>();
    private final Map<UUID, Set<Integer>> playerRedCoins = new HashMap<>();

    public static Sm64SavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Sm64SavedData::load, Sm64SavedData::new, DATA_NAME);
    }

    public boolean isStructuresPlaced() {
        return structuresPlaced;
    }

    public void setStructuresPlaced(boolean placed) {
        this.structuresPlaced = placed;
        setDirty();
    }

    public int getSchemaVersion() {
        return schemaVersion;
    }

    public void setSchemaVersion(int version) {
        this.schemaVersion = version;
        setDirty();
    }

    public boolean isSunCarpetStarSpawned() {
        return sunCarpetStarSpawned;
    }

    public void setSunCarpetStarSpawned(boolean spawned) {
        this.sunCarpetStarSpawned = spawned;
        setDirty();
    }

    public boolean isRedCoinStarSpawned() {
        return redCoinStarSpawned;
    }

    public void setRedCoinStarSpawned(boolean spawned) {
        this.redCoinStarSpawned = spawned;
        setDirty();
    }

    public boolean isHundredCoinStarSpawned() {
        return hundredCoinStarSpawned;
    }

    public void setHundredCoinStarSpawned(boolean spawned) {
        this.hundredCoinStarSpawned = spawned;
        setDirty();
    }

    public boolean isKoopaStarSpawned() {
        return koopaStarSpawned;
    }

    public void setKoopaStarSpawned(boolean spawned) {
        this.koopaStarSpawned = spawned;
        setDirty();
    }

    public boolean isWingsStarSpawned() {
        return wingsStarSpawned;
    }

    public void setWingsStarSpawned(boolean spawned) {
        this.wingsStarSpawned = spawned;
        setDirty();
    }

    public int collectSkyRing(int ringIndex) {
        if (skyRingsCollected.add(ringIndex)) {
            setDirty();
        }
        return skyRingsCollected.size();
    }

    public boolean isChainChompFreed() {
        return chainChompFreed;
    }

    public void setChainChompFreed(boolean freed) {
        this.chainChompFreed = freed;
        setDirty();
    }

    public int getCourseResetVersion() {
        return courseResetVersion;
    }

    public void resetCourseProgress() {
        this.redCoinStarSpawned = false;
        this.hundredCoinStarSpawned = false;
        this.koopaStarSpawned = false;
        this.wingsStarSpawned = false;
        this.chainChompFreed = false;
        this.skyRingsCollected.clear();
        this.playerRedCoins.clear();
        this.courseResetVersion++;
        setDirty();
    }

    public Set<String> getServerStars() {
        return Collections.unmodifiableSet(serverStars);
    }

    public Set<String> getPlayerStars(UUID uuid) {
        return getServerStars();
    }

    public boolean hasStar(UUID uuid, String starId) {
        return serverStars.contains(starId);
    }

    public boolean grantStar(UUID uuid, String starId) {
        boolean added = serverStars.add(starId);
        if (added) {
            setDirty();
        }
        return added;
    }

    public boolean isDoorUnlocked(String doorKey) {
        return unlockedDoors.contains(doorKey);
    }

    public void unlockDoor(String doorKey) {
        if (unlockedDoors.add(doorKey)) {
            setDirty();
        }
    }

    public int getCoins(UUID uuid) {
        return playerCoins.getOrDefault(uuid, 0);
    }

    public int addCoins(UUID uuid, int delta) {
        int updated = Math.max(0, getCoins(uuid) + delta);
        playerCoins.put(uuid, updated);
        setDirty();
        return updated;
    }

    public int getRedCoinCount(UUID uuid) {
        return playerRedCoins.getOrDefault(uuid, Collections.emptySet()).size();
    }

    public boolean collectRedCoin(UUID uuid, int coinIndex) {
        Set<Integer> set = playerRedCoins.computeIfAbsent(uuid, k -> new HashSet<>());
        boolean added = set.add(coinIndex);
        if (added) {
            setDirty();
        }
        return added;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("structuresPlaced", structuresPlaced);
        tag.putInt("schemaVersion", schemaVersion);
        tag.putBoolean("sunCarpetStarSpawned", sunCarpetStarSpawned);
        tag.putBoolean("redCoinStarSpawned", redCoinStarSpawned);
        tag.putBoolean("hundredCoinStarSpawned", hundredCoinStarSpawned);
        tag.putBoolean("koopaStarSpawned", koopaStarSpawned);
        tag.putBoolean("wingsStarSpawned", wingsStarSpawned);
        tag.putBoolean("chainChompFreed", chainChompFreed);
        tag.putInt("courseResetVersion", courseResetVersion);
        tag.putIntArray("skyRingsCollected", skyRingsCollected.stream().mapToInt(Integer::intValue).toArray());

        ListTag serverStarList = new ListTag();
        for (String s : serverStars) {
            serverStarList.add(StringTag.valueOf(s));
        }
        tag.put("serverStars", serverStarList);

        ListTag doorList = new ListTag();
        for (String d : unlockedDoors) {
            doorList.add(StringTag.valueOf(d));
        }
        tag.put("unlockedDoors", doorList);

        CompoundTag coinsTag = new CompoundTag();
        for (Map.Entry<UUID, Integer> entry : playerCoins.entrySet()) {
            coinsTag.putInt(entry.getKey().toString(), entry.getValue());
        }
        tag.put("playerCoins", coinsTag);

        CompoundTag redTag = new CompoundTag();
        for (Map.Entry<UUID, Set<Integer>> entry : playerRedCoins.entrySet()) {
            int[] arr = entry.getValue().stream().mapToInt(Integer::intValue).toArray();
            redTag.putIntArray(entry.getKey().toString(), arr);
        }
        tag.put("playerRedCoins", redTag);
        return tag;
    }

    public static Sm64SavedData load(CompoundTag tag) {
        Sm64SavedData data = new Sm64SavedData();
        data.structuresPlaced = tag.getBoolean("structuresPlaced");
        data.schemaVersion = tag.getInt("schemaVersion");
        data.sunCarpetStarSpawned = tag.getBoolean("sunCarpetStarSpawned");
        data.redCoinStarSpawned = tag.getBoolean("redCoinStarSpawned");
        data.hundredCoinStarSpawned = tag.getBoolean("hundredCoinStarSpawned");
        data.koopaStarSpawned = tag.getBoolean("koopaStarSpawned");
        data.wingsStarSpawned = tag.getBoolean("wingsStarSpawned");
        data.chainChompFreed = tag.getBoolean("chainChompFreed");
        data.courseResetVersion = tag.getInt("courseResetVersion");
        for (int r : tag.getIntArray("skyRingsCollected")) {
            data.skyRingsCollected.add(r);
        }

        if (tag.contains("serverStars")) {
            ListTag list = tag.getList("serverStars", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                data.serverStars.add(list.getString(i));
            }
        }
        if (tag.contains("unlockedDoors")) {
            ListTag list = tag.getList("unlockedDoors", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                data.unlockedDoors.add(list.getString(i));
            }
        }
        // Migrate any legacy per-player stars into the server-wide shared Star pool
        CompoundTag starsTag = tag.getCompound("playerStars");
        for (String key : starsTag.getAllKeys()) {
            ListTag list = starsTag.getList(key, Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                data.serverStars.add(list.getString(i));
            }
        }

        CompoundTag coinsTag = tag.getCompound("playerCoins");
        for (String key : coinsTag.getAllKeys()) {
            try {
                data.playerCoins.put(UUID.fromString(key), coinsTag.getInt(key));
            } catch (IllegalArgumentException ignored) {
            }
        }

        CompoundTag redTag = tag.getCompound("playerRedCoins");
        for (String key : redTag.getAllKeys()) {
            try {
                UUID uuid = UUID.fromString(key);
                Set<Integer> set = new HashSet<>();
                for (int v : redTag.getIntArray(key)) {
                    set.add(v);
                }
                data.playerRedCoins.put(uuid, set);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return data;
    }
}
