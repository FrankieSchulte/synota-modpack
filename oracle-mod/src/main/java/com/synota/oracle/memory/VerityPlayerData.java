package com.synota.oracle.memory;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Per-player persistent Verity companion profile stored directly in the player's Forge persistent NBT
 * ({@code synota_verity_profile}) and copied across death/End-portal respawn via {@code PlayerEvent.Clone}.
 *
 * <p>Tracks:
 * <ul>
 *   <li><b>Karma / Affinity (0–20, default 10):</b> Gently shifts on kind vs rude messages or punching Verity;
 *       strictly dialogue-only (never triggers griefing, attacks, kicks, or destructive behavior).</li>
 *   <li><b>Remembered Facts:</b> Up to 24 persistent key=value memories (base coords, player goals, preferences).</li>
 *   <li><b>Companion Mode:</b> Follow vs Stay preference and recent-punch timestamp.</li>
 * </ul>
 */
public final class VerityPlayerData {
    public static final String ROOT_TAG = "synota_verity_profile";
    private static final String KEY_KARMA = "karma";
    private static final String KEY_FACTS = "facts";
    private static final String KEY_STAYING = "staying";
    private static final String KEY_LAST_PUNCH_MS = "lastPunchMs";
    private static final String KEY_INTERACTIONS = "interactions";

    public static final int DEFAULT_KARMA = 10;
    public static final int MIN_KARMA = 0;
    public static final int MAX_KARMA = 20;
    public static final int MAX_FACTS = 24;
    private static final long PUNCH_KARMA_COOLDOWN_MS = 6_000L;
    private static final long RECENT_PUNCH_WINDOW_MS = 120_000L;

    private static final String[] KIND_PHRASES = {
            "thank you", "thanks", "thx", "appreciate", "good job", "great job",
            "well done", "nice work", "my friend", "you're the best", "youre the best",
            "love you", "glad you", "sorry", "apologize", "my bad", "missed you",
            "good boy", "helpful", "awesome", "cheers"
    };

    private static final String[] HOSTILE_PHRASES = {
            "shut up", "be quiet", "stupid", "idiot", "dumb", "useless", "worthless",
            "hate you", "go away", "leave me alone", "annoying", "trash", "garbage",
            "ugly", "worst", "kill yourself", "die"
    };

    private VerityPlayerData() {}

    public record ProfileSnapshot(
            int karma,
            String affinityBand,
            boolean staying,
            boolean recentlyPunched,
            int interactions,
            Map<String, String> facts
    ) {}

    public static ProfileSnapshot snapshot(ServerPlayer player) {
        CompoundTag root = getOrCreateRoot(player);
        int karma = clampKarma(root.contains(KEY_KARMA, Tag.TAG_INT) ? root.getInt(KEY_KARMA) : DEFAULT_KARMA);
        boolean staying = root.getBoolean(KEY_STAYING);
        long lastPunch = root.getLong(KEY_LAST_PUNCH_MS);
        boolean recentlyPunched = lastPunch > 0L && (System.currentTimeMillis() - lastPunch) <= RECENT_PUNCH_WINDOW_MS;
        int interactions = root.getInt(KEY_INTERACTIONS);
        Map<String, String> facts = readFactsMap(root);
        return new ProfileSnapshot(karma, describeAffinityBand(karma), staying, recentlyPunched, interactions, facts);
    }

    public static int getKarma(ServerPlayer player) {
        CompoundTag root = getOrCreateRoot(player);
        return clampKarma(root.contains(KEY_KARMA, Tag.TAG_INT) ? root.getInt(KEY_KARMA) : DEFAULT_KARMA);
    }

    public static int adjustKarma(ServerPlayer player, int delta) {
        CompoundTag root = getOrCreateRoot(player);
        int current = root.contains(KEY_KARMA, Tag.TAG_INT) ? root.getInt(KEY_KARMA) : DEFAULT_KARMA;
        int updated = clampKarma(current + delta);
        root.putInt(KEY_KARMA, updated);
        return updated;
    }

    /**
     * Evaluates a player's chat message for clear kindness or hostility and shifts Karma gently (±1 max).
     */
    public static int evaluateMessageKarma(ServerPlayer player, String message) {
        CompoundTag root = getOrCreateRoot(player);
        root.putInt(KEY_INTERACTIONS, root.getInt(KEY_INTERACTIONS) + 1);

        int current = root.contains(KEY_KARMA, Tag.TAG_INT) ? root.getInt(KEY_KARMA) : DEFAULT_KARMA;
        if (message == null || message.isBlank()) {
            return clampKarma(current);
        }
        String low = message.toLowerCase(Locale.ROOT);
        int delta = 0;
        for (String bad : HOSTILE_PHRASES) {
            if (low.contains(bad)) {
                delta = -1;
                break;
            }
        }
        if (delta == 0) {
            for (String good : KIND_PHRASES) {
                if (low.contains(good)) {
                    delta = 1;
                    break;
                }
            }
        }
        if (delta != 0) {
            current = clampKarma(current + delta);
            root.putInt(KEY_KARMA, current);
        }
        return clampKarma(current);
    }

    /**
     * Records a punch against Verity, dipping Karma by 1 at most once every 6 seconds.
     *
     * @return {@code true} if Karma dipped on this punch (cooldown elapsed).
     */
    public static boolean recordPunch(ServerPlayer player) {
        CompoundTag root = getOrCreateRoot(player);
        long now = System.currentTimeMillis();
        long prev = root.getLong(KEY_LAST_PUNCH_MS);
        root.putLong(KEY_LAST_PUNCH_MS, now);
        if (prev == 0L || (now - prev) >= PUNCH_KARMA_COOLDOWN_MS) {
            adjustKarma(player, -1);
            return true;
        }
        return false;
    }

    public static boolean isStaying(ServerPlayer player) {
        return getOrCreateRoot(player).getBoolean(KEY_STAYING);
    }

    public static void setStaying(ServerPlayer player, boolean staying) {
        getOrCreateRoot(player).putBoolean(KEY_STAYING, staying);
    }

    public static String rememberFact(ServerPlayer player, String rawKey, String rawValue) {
        String key = sanitizeKey(rawKey);
        String val = sanitizeValue(rawValue);
        if (key.isEmpty() || val.isEmpty()) {
            return "";
        }
        CompoundTag root = getOrCreateRoot(player);
        CompoundTag factsTag = root.contains(KEY_FACTS, Tag.TAG_COMPOUND)
                ? root.getCompound(KEY_FACTS)
                : new CompoundTag();

        if (!factsTag.contains(key) && factsTag.size() >= MAX_FACTS) {
            // Evict oldest key if full
            String first = factsTag.getAllKeys().iterator().next();
            factsTag.remove(first);
        }
        factsTag.putString(key, val);
        root.put(KEY_FACTS, factsTag);
        return key;
    }

    public static boolean forgetFact(ServerPlayer player, String rawKey) {
        String key = sanitizeKey(rawKey);
        if (key.isEmpty()) {
            return false;
        }
        CompoundTag root = getOrCreateRoot(player);
        if (!root.contains(KEY_FACTS, Tag.TAG_COMPOUND)) {
            return false;
        }
        CompoundTag factsTag = root.getCompound(KEY_FACTS);
        if (factsTag.contains(key)) {
            factsTag.remove(key);
            return true;
        }
        // Case-insensitive fallback match
        for (String existing : factsTag.getAllKeys()) {
            if (existing.equalsIgnoreCase(key) || existing.toLowerCase(Locale.ROOT).contains(key)) {
                factsTag.remove(existing);
                return true;
            }
        }
        return false;
    }

    public static Map<String, String> getFacts(ServerPlayer player) {
        return readFactsMap(getOrCreateRoot(player));
    }

    public static void copyOnClone(ServerPlayer original, ServerPlayer replacement) {
        CompoundTag origPers = original.getPersistentData();
        if (origPers.contains(ROOT_TAG, Tag.TAG_COMPOUND)) {
            replacement.getPersistentData().put(ROOT_TAG, origPers.getCompound(ROOT_TAG).copy());
        }
    }

    public static String describeAffinityBand(int karma) {
        if (karma <= 4) {
            return "guarded_distant";
        }
        if (karma <= 8) {
            return "cool_reserved";
        }
        if (karma <= 13) {
            return "steady_attached";
        }
        if (karma <= 17) {
            return "warmly_bonded";
        }
        return "deeply_devoted";
    }

    private static CompoundTag getOrCreateRoot(ServerPlayer player) {
        CompoundTag pers = player.getPersistentData();
        if (!pers.contains(ROOT_TAG, Tag.TAG_COMPOUND)) {
            CompoundTag fresh = new CompoundTag();
            fresh.putInt(KEY_KARMA, DEFAULT_KARMA);
            fresh.putBoolean(KEY_STAYING, false);
            fresh.put(KEY_FACTS, new CompoundTag());
            pers.put(ROOT_TAG, fresh);
        }
        return pers.getCompound(ROOT_TAG);
    }

    private static Map<String, String> readFactsMap(CompoundTag root) {
        if (!root.contains(KEY_FACTS, Tag.TAG_COMPOUND)) {
            return Map.of();
        }
        CompoundTag factsTag = root.getCompound(KEY_FACTS);
        if (factsTag.isEmpty()) {
            return Map.of();
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (String k : factsTag.getAllKeys()) {
            String v = factsTag.getString(k);
            if (!k.isBlank() && !v.isBlank()) {
                out.put(k, v);
            }
        }
        return Collections.unmodifiableMap(out);
    }

    private static int clampKarma(int val) {
        return Math.max(MIN_KARMA, Math.min(MAX_KARMA, val));
    }

    private static String sanitizeKey(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9_\\- ]", "")
                .replaceAll("\\s+", "_");
        if (cleaned.length() > 32) {
            cleaned = cleaned.substring(0, 32);
        }
        return cleaned;
    }

    private static String sanitizeValue(String raw) {
        if (raw == null) return "";
        String cleaned = raw.replace('\r', ' ').replace('\n', ' ').trim();
        if (cleaned.length() > 140) {
            cleaned = cleaned.substring(0, 140).trim();
        }
        return cleaned;
    }
}
