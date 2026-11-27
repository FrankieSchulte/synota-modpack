package com.synota.oracle.client;

import com.synota.oracle.config.OracleClientConfig;
import net.minecraft.Util;

import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side animation state machine, mute flag, subtitle text, and audio chunk reassembly for Verity.
 */
public final class VerityClientState {
    public enum Mood {
        HIDDEN,
        IDLE,
        THINKING,
        SPEAKING,
        LINGER
    }

    private static final long LINGER_DURATION_MS = 4_200L;
    private static final long THINKING_TIMEOUT_MS = 45_000L;

    private static volatile Mood mood = Mood.HIDDEN;
    private static volatile long stateChangedAtMs = 0L;
    private static volatile long simulatedTalkUntilMs = 0L;
    private static volatile String activeSubtitle = "";
    private static volatile boolean sessionMuted = false;

    private static final Object CHUNK_LOCK = new Object();
    private static int assemblingStreamId = -1;
    private static int expectedTotalChunks = 0;
    private static int assemblingSampleRate = 16000;
    private static final Map<Integer, byte[]> pendingChunks = new ConcurrentHashMap<>();

    private VerityClientState() {}

    public static boolean isMuted() {
        return sessionMuted || !OracleClientConfig.CLIENT.enableVoice.get();
    }

    public static boolean toggleMute() {
        sessionMuted = !sessionMuted;
        if (sessionMuted) {
            VerityAudioPlayer.stop();
        }
        return sessionMuted;
    }

    public static void onThinking(int streamId, String subtitle) {
        VerityAudioPlayer.stop();
        clearChunks();
        mood = Mood.THINKING;
        stateChangedAtMs = Util.getMillis();
        simulatedTalkUntilMs = 0L;
        activeSubtitle = (subtitle == null || subtitle.isBlank()) ? "Thinking..." : subtitle;
    }

    public static void onSpeakingText(int streamId, String subtitle, boolean expectsAudio) {
        long now = Util.getMillis();
        mood = Mood.SPEAKING;
        stateChangedAtMs = now;
        activeSubtitle = subtitle == null ? "" : subtitle;
        if (!expectsAudio || isMuted()) {
            // Friendly simulated lip-sync window scaled to reply length (3.5s..8.5s) when silent/muted
            long simMs = Math.max(3_500L, Math.min(8_500L, 1_800L + (activeSubtitle.length() * 28L)));
            simulatedTalkUntilMs = now + simMs;
        } else {
            // Wait briefly for incoming audio chunks; fallback if audio doesn't arrive
            simulatedTalkUntilMs = now + 5_000L;
        }
    }

    public static void onAudioChunk(int streamId, int chunkIndex, int totalChunks, int sampleRate, byte[] data) {
        if (totalChunks <= 0 || chunkIndex < 0 || chunkIndex >= totalChunks) {
            return;
        }
        byte[] completeAudio = null;
        int completeRate = sampleRate;
        synchronized (CHUNK_LOCK) {
            if (streamId != assemblingStreamId) {
                assemblingStreamId = streamId;
                expectedTotalChunks = totalChunks;
                assemblingSampleRate = sampleRate;
                pendingChunks.clear();
            }
            pendingChunks.put(chunkIndex, data);
            if (pendingChunks.size() >= expectedTotalChunks) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                for (int i = 0; i < expectedTotalChunks; i++) {
                    byte[] part = pendingChunks.get(i);
                    if (part != null) {
                        out.write(part, 0, part.length);
                    }
                }
                completeAudio = out.toByteArray();
                completeRate = assemblingSampleRate;
                pendingChunks.clear();
            }
        }

        if (completeAudio != null && completeAudio.length > 0 && !isMuted()) {
            mood = Mood.SPEAKING;
            stateChangedAtMs = Util.getMillis();
            simulatedTalkUntilMs = 0L;
            VerityAudioPlayer.playUlawAsync(streamId, completeAudio, completeRate, () -> {
                if (mood == Mood.SPEAKING) {
                    mood = Mood.LINGER;
                    stateChangedAtMs = Util.getMillis();
                }
            });
        }
    }

    public static void onStopAudio() {
        VerityAudioPlayer.stop();
        clearChunks();
        simulatedTalkUntilMs = 0L;
        if (mood == Mood.SPEAKING || mood == Mood.THINKING) {
            mood = Mood.LINGER;
            stateChangedAtMs = Util.getMillis();
        }
    }

    public static void onIdle() {
        VerityAudioPlayer.stop();
        clearChunks();
        simulatedTalkUntilMs = 0L;
        mood = Mood.LINGER;
        stateChangedAtMs = Util.getMillis();
    }

    public static void resetOnDisconnect() {
        VerityAudioPlayer.stop();
        clearChunks();
        mood = Mood.HIDDEN;
        activeSubtitle = "";
        simulatedTalkUntilMs = 0L;
        stateChangedAtMs = 0L;
    }

    public static Mood getEffectiveMood(long nowMs) {
        Mood current = mood;
        if (current == Mood.THINKING && (nowMs - stateChangedAtMs) > THINKING_TIMEOUT_MS) {
            mood = Mood.HIDDEN;
            return defaultIdleOrHidden();
        }
        if (current == Mood.SPEAKING) {
            if (VerityAudioPlayer.isPlaying()) {
                return Mood.SPEAKING;
            }
            if (simulatedTalkUntilMs > 0 && nowMs < simulatedTalkUntilMs) {
                return Mood.SPEAKING;
            }
            mood = Mood.LINGER;
            stateChangedAtMs = nowMs;
            return Mood.LINGER;
        }
        if (current == Mood.LINGER) {
            if ((nowMs - stateChangedAtMs) > LINGER_DURATION_MS) {
                mood = Mood.HIDDEN;
                return defaultIdleOrHidden();
            }
            return Mood.LINGER;
        }
        if (current == Mood.HIDDEN) {
            return defaultIdleOrHidden();
        }
        return current;
    }

    /**
     * Returns smoothed 0..1 mouth openness driven by live PCM RMS audio amplitude (or gentle synthetic cadence when muted).
     */
    public static float getMouthOpenness(long nowMs) {
        if (VerityAudioPlayer.isPlaying()) {
            return VerityAudioPlayer.getLiveAmplitude();
        }
        if (mood == Mood.SPEAKING && simulatedTalkUntilMs > 0 && nowMs < simulatedTalkUntilMs) {
            // Natural syllable-like wave when audio is muted/disabled
            double t = nowMs / 1000.0;
            double wave = 0.5 + 0.5 * Math.sin(t * 16.5) * Math.cos(t * 6.3);
            return (float) Math.max(0.0, Math.min(1.0, wave));
        }
        return 0.0f;
    }

    public static long getStateChangedAtMs() {
        return stateChangedAtMs;
    }

    public static String getActiveSubtitle() {
        return activeSubtitle;
    }

    public static long getLingerDurationMs() {
        return LINGER_DURATION_MS;
    }

    private static Mood defaultIdleOrHidden() {
        return OracleClientConfig.CLIENT.showWhenIdle.get() ? Mood.IDLE : Mood.HIDDEN;
    }

    private static void clearChunks() {
        synchronized (CHUNK_LOCK) {
            assemblingStreamId = -1;
            expectedTotalChunks = 0;
            pendingChunks.clear();
        }
    }
}
