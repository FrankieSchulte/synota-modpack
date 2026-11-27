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

    public static final int CURRENT_SCHEMA_VERSION = 2;

    private boolean structuresPlaced = false;
    private int schemaVersion = 0;
    private boolean sunCarpetStarSpawned = false;
    private boolean redCoinStarSpawned = false;
    private boolean chainChompFreed = false;
    private int courseResetVersion = 0;

    private final Map<UUID, Set<String>> playerStars = new HashMap<>();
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
        this.chainChompFreed = false;
        this.playerRedCoins.clear();
        this.courseResetVersion++;
        setDirty();
    }

    public Set<String> getPlayerStars(UUID uuid) {
        return Collections.unmodifiableSet(playerStars.getOrDefault(uuid, Collections.emptySet()));
    }

    public boolean hasStar(UUID uuid, String starId) {
        return playerStars.getOrDefault(uuid, Collections.emptySet()).contains(starId);
    }

    public boolean grantStar(UUID uuid, String starId) {
        Set<String> set = playerStars.computeIfAbsent(uuid, k -> new HashSet<>());
        boolean added = set.add(starId);
        if (added) {
            setDirty();
        }
        return added;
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
        tag.putBoolean("chainChompFreed", chainChompFreed);
        tag.putInt("courseResetVersion", courseResetVersion);

        CompoundTag starsTag = new CompoundTag();
        for (Map.Entry<UUID, Set<String>> entry : playerStars.entrySet()) {
            ListTag list = new ListTag();
            for (String s : entry.getValue()) {
                list.add(StringTag.valueOf(s));
            }
            starsTag.put(entry.getKey().toString(), list);
        }
        tag.put("playerStars", starsTag);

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
        data.chainChompFreed = tag.getBoolean("chainChompFreed");
        data.courseResetVersion = tag.getInt("courseResetVersion");

        CompoundTag starsTag = tag.getCompound("playerStars");
        for (String key : starsTag.getAllKeys()) {
            try {
                UUID uuid = UUID.fromString(key);
                ListTag list = starsTag.getList(key, Tag.TAG_STRING);
                Set<String> set = new HashSet<>();
                for (int i = 0; i < list.size(); i++) {
                    set.add(list.getString(i));
                }
                data.playerStars.put(uuid, set);
            } catch (IllegalArgumentException ignored) {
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
