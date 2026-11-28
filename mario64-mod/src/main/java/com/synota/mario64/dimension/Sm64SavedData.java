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
 * Persistent world state for mario64_dimension:mushroom_kingdom (v7 multi-course architecture!).
 *  - Lazy per-stage placement tracking (`placedStages`) so 30+ stages load on-demand with zero lag
 *  - Server-wide shared Stars, Cap Switches (Wing/Metal/Vanish), Unlocked Doors, Unlocked Cannons
 *  - Course-shared Red Coins & Sky Rings (fixes co-op multiplayer Red Coin softlock!)
 *  - Per-course Coin High Scores (`courseBestCoins`) for Star Select `MY SCORE` + live per-run coins
 *    (`playerRunCoins`) that reset cleanly to 0 on course entry & exit!
 *  - Active Act selection (`activeCourseAct`) per course for authentic Act-specific boss/race spawning!
 */
public final class Sm64SavedData extends SavedData {
    private static final String DATA_NAME = "mario64_dimension_state";

    public static final int CURRENT_SCHEMA_VERSION = 7;

    private boolean structuresPlaced = false;
    private int schemaVersion = 0;
    private boolean sunCarpetStarSpawned = false;
    private boolean koopaStarSpawned = false;
    private boolean chainChompFreed = false;
    private boolean wingCapUnlocked = false;
    private boolean metalCapUnlocked = false;
    private boolean vanishCapUnlocked = false;
    private int courseResetVersion = 0;

    // Lazy placed stages (e.g. "courtyard", "lobby", "bob", "totwc", ...)
    private final Set<String> placedStages = new HashSet<>();

    // Server-wide shared progression
    private final Set<String> serverStars = new HashSet<>();
    private final Set<String> unlockedDoors = new HashSet<>();
    private final Set<String> unlockedCannons = new HashSet<>();

    // Per-course shared run state (prevents co-op multiplayer softlocks!)
    private final Map<String, Set<Integer>> courseRedCoins = new HashMap<>();
    private final Set<String> courseRedStarSpawned = new HashSet<>();
    private final Set<String> courseHundredStarSpawned = new HashSet<>();
    private final Set<String> courseWingsStarSpawned = new HashSet<>();
    private final Map<String, Set<Integer>> courseSkyRings = new HashMap<>();
    private final Map<String, Integer> activeCourseAct = new HashMap<>();
    private final Map<String, Integer> courseBestCoins = new HashMap<>();

    // Per-player live run coins (resets to 0 on entering/exiting a course!)
    private final Map<UUID, Integer> playerRunCoins = new HashMap<>();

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

    public boolean isStagePlaced(String stageId) {
        return placedStages.contains(stageId);
    }

    public void markStagePlaced(String stageId) {
        if (placedStages.add(stageId)) {
            setDirty();
        }
    }

    public void clearPlacedStages() {
        placedStages.clear();
        setDirty();
    }

    public boolean isWingCapUnlocked() {
        return wingCapUnlocked;
    }

    public void setWingCapUnlocked(boolean unlocked) {
        if (this.wingCapUnlocked != unlocked) {
            this.wingCapUnlocked = unlocked;
            setDirty();
        }
    }

    public boolean isMetalCapUnlocked() {
        return metalCapUnlocked;
    }

    public void setMetalCapUnlocked(boolean unlocked) {
        if (this.metalCapUnlocked != unlocked) {
            this.metalCapUnlocked = unlocked;
            setDirty();
        }
    }

    public boolean isVanishCapUnlocked() {
        return vanishCapUnlocked;
    }

    public void setVanishCapUnlocked(boolean unlocked) {
        if (this.vanishCapUnlocked != unlocked) {
            this.vanishCapUnlocked = unlocked;
            setDirty();
        }
    }

    public boolean areCourseCannonsUnlocked(String courseId) {
        return unlockedCannons.contains(courseId);
    }

    public boolean unlockCourseCannons(String courseId) {
        if (unlockedCannons.add(courseId)) {
            setDirty();
            return true;
        }
        return false;
    }

    public int getActiveCourseAct(String courseId) {
        return activeCourseAct.getOrDefault(courseId, 1);
    }

    public void setActiveCourseAct(String courseId, int actNum) {
        activeCourseAct.put(courseId, Math.max(1, Math.min(6, actNum)));
        setDirty();
    }

    public boolean isSunCarpetStarSpawned() {
        return sunCarpetStarSpawned;
    }

    public void setSunCarpetStarSpawned(boolean spawned) {
        this.sunCarpetStarSpawned = spawned;
        setDirty();
    }

    public boolean isRedCoinStarSpawned(String courseId) {
        return courseRedStarSpawned.contains(courseId);
    }

    public void setRedCoinStarSpawned(String courseId, boolean spawned) {
        if (spawned) {
            courseRedStarSpawned.add(courseId);
        } else {
            courseRedStarSpawned.remove(courseId);
        }
        setDirty();
    }

    public boolean isRedCoinStarSpawned() {
        return isRedCoinStarSpawned("bob");
    }

    public void setRedCoinStarSpawned(boolean spawned) {
        setRedCoinStarSpawned("bob", spawned);
    }

    public boolean isHundredCoinStarSpawned(String courseId) {
        return courseHundredStarSpawned.contains(courseId);
    }

    public void setHundredCoinStarSpawned(String courseId, boolean spawned) {
        if (spawned) {
            courseHundredStarSpawned.add(courseId);
        } else {
            courseHundredStarSpawned.remove(courseId);
        }
        setDirty();
    }

    public boolean isHundredCoinStarSpawned() {
        return isHundredCoinStarSpawned("bob");
    }

    public void setHundredCoinStarSpawned(boolean spawned) {
        setHundredCoinStarSpawned("bob", spawned);
    }

    public boolean isKoopaStarSpawned() {
        return koopaStarSpawned;
    }

    public void setKoopaStarSpawned(boolean spawned) {
        this.koopaStarSpawned = spawned;
        setDirty();
    }

    public boolean isWingsStarSpawned(String courseId) {
        return courseWingsStarSpawned.contains(courseId);
    }

    public boolean isWingsStarSpawned() {
        return isWingsStarSpawned("bob");
    }

    public void setWingsStarSpawned(String courseId, boolean spawned) {
        if (spawned) {
            courseWingsStarSpawned.add(courseId);
        } else {
            courseWingsStarSpawned.remove(courseId);
        }
        setDirty();
    }

    public void setWingsStarSpawned(boolean spawned) {
        setWingsStarSpawned("bob", spawned);
    }

    public int collectSkyRing(String courseId, int ringIndex) {
        Set<Integer> set = courseSkyRings.computeIfAbsent(courseId, k -> new HashSet<>());
        if (set.add(ringIndex)) {
            setDirty();
        }
        return set.size();
    }

    public int collectSkyRing(int ringIndex) {
        return collectSkyRing("bob", ringIndex);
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

    public void resetCourseProgress(String courseId) {
        courseRedStarSpawned.remove(courseId);
        courseHundredStarSpawned.remove(courseId);
        courseWingsStarSpawned.remove(courseId);
        courseRedCoins.remove(courseId);
        courseSkyRings.remove(courseId);
        if ("bob".equals(courseId)) {
            this.koopaStarSpawned = false;
            this.chainChompFreed = false;
        }
        this.courseResetVersion++;
        setDirty();
    }

    public void resetCourseProgress() {
        resetCourseProgress("bob");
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
        return playerRunCoins.getOrDefault(uuid, 0);
    }

    public void resetRunCoins(UUID uuid) {
        if (playerRunCoins.getOrDefault(uuid, 0) != 0) {
            playerRunCoins.put(uuid, 0);
            setDirty();
        }
    }

    public int addCoins(UUID uuid, int delta, String courseId) {
        int updated = Math.max(0, getCoins(uuid) + delta);
        playerRunCoins.put(uuid, updated);
        if (courseId != null && !courseId.isEmpty() && !"courtyard".equals(courseId) && !"lobby".equals(courseId)) {
            int prevBest = courseBestCoins.getOrDefault(courseId, 0);
            if (updated > prevBest) {
                courseBestCoins.put(courseId, updated);
            }
        }
        setDirty();
        return updated;
    }

    public int addCoins(UUID uuid, int delta) {
        return addCoins(uuid, delta, "bob");
    }

    public int getCourseBestCoins(String courseId) {
        return courseBestCoins.getOrDefault(courseId, 0);
    }

    /** Course-shared Red Coin counter (fixes co-op multiplayer Red Coin split softlock!). */
    public int getCourseRedCoinCount(String courseId) {
        return courseRedCoins.getOrDefault(courseId, Collections.emptySet()).size();
    }

    public boolean collectCourseRedCoin(String courseId, int coinIndex) {
        Set<Integer> set = courseRedCoins.computeIfAbsent(courseId, k -> new HashSet<>());
        boolean added = set.add(coinIndex);
        if (added) {
            setDirty();
        }
        return added;
    }

    public int getRedCoinCount(UUID uuid) {
        return getCourseRedCoinCount("bob");
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("structuresPlaced", structuresPlaced);
        tag.putInt("schemaVersion", schemaVersion);
        tag.putBoolean("sunCarpetStarSpawned", sunCarpetStarSpawned);
        tag.putBoolean("koopaStarSpawned", koopaStarSpawned);
        tag.putBoolean("chainChompFreed", chainChompFreed);
        tag.putBoolean("wingCapUnlocked", wingCapUnlocked);
        tag.putBoolean("metalCapUnlocked", metalCapUnlocked);
        tag.putBoolean("vanishCapUnlocked", vanishCapUnlocked);
        tag.putInt("courseResetVersion", courseResetVersion);

        writeStringSet(tag, "placedStages", placedStages);
        writeStringSet(tag, "serverStars", serverStars);
        writeStringSet(tag, "unlockedDoors", unlockedDoors);
        writeStringSet(tag, "unlockedCannons", unlockedCannons);
        writeStringSet(tag, "courseRedStarSpawned", courseRedStarSpawned);
        writeStringSet(tag, "courseHundredStarSpawned", courseHundredStarSpawned);
        writeStringSet(tag, "courseWingsStarSpawned", courseWingsStarSpawned);

        CompoundTag redTag = new CompoundTag();
        for (Map.Entry<String, Set<Integer>> e : courseRedCoins.entrySet()) {
            redTag.putIntArray(e.getKey(), e.getValue().stream().mapToInt(Integer::intValue).toArray());
        }
        tag.put("courseRedCoins", redTag);

        CompoundTag ringsTag = new CompoundTag();
        for (Map.Entry<String, Set<Integer>> e : courseSkyRings.entrySet()) {
            ringsTag.putIntArray(e.getKey(), e.getValue().stream().mapToInt(Integer::intValue).toArray());
        }
        tag.put("courseSkyRings", ringsTag);

        CompoundTag actsTag = new CompoundTag();
        for (Map.Entry<String, Integer> e : activeCourseAct.entrySet()) {
            actsTag.putInt(e.getKey(), e.getValue());
        }
        tag.put("activeCourseAct", actsTag);

        CompoundTag bestTag = new CompoundTag();
        for (Map.Entry<String, Integer> e : courseBestCoins.entrySet()) {
            bestTag.putInt(e.getKey(), e.getValue());
        }
        tag.put("courseBestCoins", bestTag);

        CompoundTag runCoinsTag = new CompoundTag();
        for (Map.Entry<UUID, Integer> e : playerRunCoins.entrySet()) {
            runCoinsTag.putInt(e.getKey().toString(), e.getValue());
        }
        tag.put("playerRunCoins", runCoinsTag);
        return tag;
    }

    private static void writeStringSet(CompoundTag tag, String key, Set<String> set) {
        ListTag list = new ListTag();
        for (String s : set) {
            list.add(StringTag.valueOf(s));
        }
        tag.put(key, list);
    }

    private static void readStringSet(CompoundTag tag, String key, Set<String> out) {
        if (tag.contains(key)) {
            ListTag list = tag.getList(key, Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                out.add(list.getString(i));
            }
        }
    }

    public static Sm64SavedData load(CompoundTag tag) {
        Sm64SavedData data = new Sm64SavedData();
        data.structuresPlaced = tag.getBoolean("structuresPlaced");
        data.schemaVersion = tag.getInt("schemaVersion");
        data.sunCarpetStarSpawned = tag.getBoolean("sunCarpetStarSpawned");
        data.koopaStarSpawned = tag.getBoolean("koopaStarSpawned");
        data.chainChompFreed = tag.getBoolean("chainChompFreed");
        data.wingCapUnlocked = tag.getBoolean("wingCapUnlocked");
        data.metalCapUnlocked = tag.getBoolean("metalCapUnlocked");
        data.vanishCapUnlocked = tag.getBoolean("vanishCapUnlocked");
        data.courseResetVersion = tag.getInt("courseResetVersion");

        readStringSet(tag, "placedStages", data.placedStages);
        readStringSet(tag, "serverStars", data.serverStars);
        readStringSet(tag, "unlockedDoors", data.unlockedDoors);
        readStringSet(tag, "unlockedCannons", data.unlockedCannons);
        readStringSet(tag, "courseRedStarSpawned", data.courseRedStarSpawned);
        readStringSet(tag, "courseHundredStarSpawned", data.courseHundredStarSpawned);
        readStringSet(tag, "courseWingsStarSpawned", data.courseWingsStarSpawned);

        // Migrate legacy v6 flags smoothly
        if (tag.getBoolean("redCoinStarSpawned")) data.courseRedStarSpawned.add("bob");
        if (tag.getBoolean("hundredCoinStarSpawned")) data.courseHundredStarSpawned.add("bob");
        if (tag.getBoolean("wingsStarSpawned")) data.courseWingsStarSpawned.add("bob");

        CompoundTag redTag = tag.getCompound("courseRedCoins");
        for (String k : redTag.getAllKeys()) {
            Set<Integer> s = new HashSet<>();
            for (int v : redTag.getIntArray(k)) s.add(v);
            data.courseRedCoins.put(k, s);
        }
        CompoundTag ringsTag = tag.getCompound("courseSkyRings");
        for (String k : ringsTag.getAllKeys()) {
            Set<Integer> s = new HashSet<>();
            for (int v : ringsTag.getIntArray(k)) s.add(v);
            data.courseSkyRings.put(k, s);
        }
        CompoundTag actsTag = tag.getCompound("activeCourseAct");
        for (String k : actsTag.getAllKeys()) {
            data.activeCourseAct.put(k, actsTag.getInt(k));
        }
        CompoundTag bestTag = tag.getCompound("courseBestCoins");
        for (String k : bestTag.getAllKeys()) {
            data.courseBestCoins.put(k, bestTag.getInt(k));
        }
        CompoundTag runTag = tag.getCompound("playerRunCoins");
        for (String k : runTag.getAllKeys()) {
            try {
                data.playerRunCoins.put(UUID.fromString(k), runTag.getInt(k));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return data;
    }
}
