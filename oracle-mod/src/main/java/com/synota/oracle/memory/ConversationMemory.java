package com.synota.oracle.memory;

import com.synota.oracle.config.OracleConfig;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe per-player sliding conversation memory, cooldown tracker, and in-flight request lock.
 */
public final class ConversationMemory {
    public record Turn(String role, String content) {}

    public record RequestSlotResult(boolean allowed, String rejectReason, long retryAfterSeconds) {}

    private static final class PlayerSession {
        final Deque<Turn> turns = new ArrayDeque<>();
        final Deque<String> overflowLines = new ArrayDeque<>();
        long lastActivityMs = 0L;
        long lastRequestStartMs = 0L;
        boolean inFlight = false;
    }

    private final Map<UUID, PlayerSession> sessions = new ConcurrentHashMap<>();

    /**
     * Atomically checks in-flight state and cooldown, reserving the player's request slot if allowed.
     */
    public RequestSlotResult tryAcquireSlot(UUID playerId, long nowMs, boolean bypassCooldown) {
        PlayerSession session = sessions.computeIfAbsent(playerId, ignored -> new PlayerSession());
        long cooldownMs = OracleConfig.SERVER.cooldownSeconds.get() * 1000L;

        synchronized (session) {
            pruneIfExpired(session, nowMs);
            if (session.inFlight) {
                return new RequestSlotResult(false, "Already consulting the Oracle for your previous question — please wait a moment.", 0);
            }
            if (!bypassCooldown && cooldownMs > 0 && session.lastRequestStartMs > 0) {
                long elapsed = nowMs - session.lastRequestStartMs;
                if (elapsed < cooldownMs) {
                    long remainingSec = Math.max(1L, (cooldownMs - elapsed + 999L) / 1000L);
                    return new RequestSlotResult(false, "Oracle cooldown active — try again in " + remainingSec + "s.", remainingSec);
                }
            }
            session.inFlight = true;
            session.lastRequestStartMs = nowMs;
            session.lastActivityMs = nowMs;
            return new RequestSlotResult(true, "", 0);
        }
    }

    /**
     * Releases the player's in-flight lock. If {@code refundCooldown} is true (e.g., transient config error),
     * resets the cooldown timer so the player can retry immediately after fixing config.
     */
    public void releaseSlot(UUID playerId, boolean refundCooldown) {
        PlayerSession session = sessions.get(playerId);
        if (session == null) {
            return;
        }
        synchronized (session) {
            session.inFlight = false;
            if (refundCooldown) {
                session.lastRequestStartMs = 0L;
            }
        }
    }

    /**
     * Returns an immutable snapshot of recent conversation turns for the player.
     */
    public List<Turn> snapshotHistory(UUID playerId, long nowMs) {
        int maxTurns = OracleConfig.SERVER.memoryTurns.get();
        if (maxTurns <= 0) {
            return List.of();
        }
        PlayerSession session = sessions.get(playerId);
        if (session == null) {
            return List.of();
        }
        synchronized (session) {
            pruneIfExpired(session, nowMs);
            return new ArrayList<>(session.turns);
        }
    }

    /**
     * Appends a completed user question and assistant reply to the sliding memory window.
     * Note: We store only the concise user question (not the full world JSON blob) so history stays lean.
     */
    public void recordExchange(UUID playerId, String question, String answer, long nowMs) {
        int maxTurns = OracleConfig.SERVER.memoryTurns.get();
        if (maxTurns <= 0) {
            return;
        }
        PlayerSession session = sessions.computeIfAbsent(playerId, ignored -> new PlayerSession());
        int maxMessages = maxTurns * 2;
        synchronized (session) {
            pruneIfExpired(session, nowMs);
            session.turns.addLast(new Turn("user", truncate(question, 400)));
            session.turns.addLast(new Turn("assistant", truncate(answer, 1200)));
            while (session.turns.size() > maxMessages) {
                session.turns.removeFirst();
            }
            session.lastActivityMs = nowMs;
        }
    }

    public int getTurnCount(UUID playerId, long nowMs) {
        PlayerSession session = sessions.get(playerId);
        if (session == null) {
            return 0;
        }
        synchronized (session) {
            pruneIfExpired(session, nowMs);
            return session.turns.size() / 2;
        }
    }

    public void setOverflowLines(UUID playerId, List<String> remainingLines) {
        PlayerSession session = sessions.computeIfAbsent(playerId, ignored -> new PlayerSession());
        synchronized (session) {
            session.overflowLines.clear();
            if (remainingLines != null) {
                for (String line : remainingLines) {
                    session.overflowLines.addLast(line);
                }
            }
        }
    }

    public List<String> pollOverflowPage(UUID playerId, int pageSize) {
        PlayerSession session = sessions.get(playerId);
        if (session == null) {
            return List.of();
        }
        synchronized (session) {
            if (session.overflowLines.isEmpty()) {
                return List.of();
            }
            List<String> page = new ArrayList<>(Math.min(pageSize, session.overflowLines.size()));
            for (int i = 0; i < pageSize && !session.overflowLines.isEmpty(); i++) {
                page.add(session.overflowLines.removeFirst());
            }
            return List.copyOf(page);
        }
    }

    public int getRemainingOverflowCount(UUID playerId) {
        PlayerSession session = sessions.get(playerId);
        if (session == null) {
            return 0;
        }
        synchronized (session) {
            return session.overflowLines.size();
        }
    }

    public boolean clear(UUID playerId) {
        PlayerSession session = sessions.get(playerId);
        if (session == null) {
            return false;
        }
        synchronized (session) {
            boolean hadAny = !session.turns.isEmpty() || !session.overflowLines.isEmpty();
            session.turns.clear();
            session.overflowLines.clear();
            return hadAny;
        }
    }

    public void onPlayerLogout(UUID playerId) {
        PlayerSession session = sessions.get(playerId);
        if (session == null) {
            return;
        }
        synchronized (session) {
            // Keep brief conversation history across quick reconnects, only ensure inFlight isn't stuck if unused
            if (!session.inFlight && session.turns.isEmpty()) {
                sessions.remove(playerId);
            }
        }
    }

    public void clearAll() {
        sessions.clear();
    }

    private void pruneIfExpired(PlayerSession session, long nowMs) {
        long ttlMs = OracleConfig.SERVER.memoryTtlMinutes.get() * 60_000L;
        if (ttlMs > 0 && session.lastActivityMs > 0 && (nowMs - session.lastActivityMs) > ttlMs) {
            session.turns.clear();
        }
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return "";
        }
        String trimmed = s.trim();
        if (trimmed.length() <= maxLen) {
            return trimmed;
        }
        return trimmed.substring(0, maxLen) + "...";
    }
}
