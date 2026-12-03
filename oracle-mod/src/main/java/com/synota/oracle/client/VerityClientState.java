package com.synota.oracle.client;

import com.synota.oracle.config.OracleClientConfig;
import com.synota.oracle.entity.VerityEntity;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;

import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side animation state machine, mute flag, active expression, subtitle text, audio chunk
 * reassembly, and thread-safe 3D spatial / muffled-bag audio snapshot for Verity.
 */
public final class VerityClientState {
    public enum Mood {
        HIDDEN,
        IDLE,
        LISTENING,
        THINKING,
        SPEAKING,
        LINGER
    }

    /**
     * Thread-safe snapshot updated on {@code ClientTickEvent} and read by {@link VerityAudioPlayer}
     * at 50 Hz without touching Minecraft's non-thread-safe entity list from the audio thread.
     */
    public record SpatialAudioState(
            boolean entityNearby,
            boolean muffledInBag,
            float distanceAtten,
            float stereoPan
    ) {
        public static final SpatialAudioState CENTER_CLEAR = new SpatialAudioState(false, false, 1.0f, 0.0f);
    }

    private static final long LINGER_DURATION_MS = 4_200L;
    private static final long THINKING_TIMEOUT_MS = 45_000L;

    private static volatile Mood mood = Mood.HIDDEN;
    private static volatile String activeExpression = "happy";
    private static volatile long stateChangedAtMs = 0L;
    private static volatile long simulatedTalkUntilMs = 0L;
    private static volatile String activeSubtitle = "";
    private static volatile boolean sessionMuted = false;
    private static volatile SpatialAudioState spatialState = SpatialAudioState.CENTER_CLEAR;
    private static volatile float listeningElapsedSec = 0.0f;
    private static volatile int listeningMaxSec = 15;
    private static volatile float listeningMicLevel = 0.0f;

    private static final Object CHUNK_LOCK = new Object();
    private static int assemblingStreamId = -1;
    private static int expectedTotalChunks = 0;
    private static int assemblingSampleRate = 16000;
    private static final Map<Integer, byte[]> pendingChunks = new ConcurrentHashMap<>();

    private VerityClientState() {}

    public static void updateSpatialAudioState(SpatialAudioState next) {
        spatialState = next != null ? next : SpatialAudioState.CENTER_CLEAR;
    }

    public static SpatialAudioState getSpatialAudioState() {
        return spatialState;
    }

    public static boolean is3dVerityNearby() {
        return spatialState.entityNearby();
    }

    public static boolean isMuffledInBag() {
        return spatialState.muffledInBag();
    }

    public static String getActiveExpression() {
        return activeExpression;
    }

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

    public static void onListening(float elapsedSec, int maxSec, float micLevel) {
        mood = Mood.LISTENING;
        activeExpression = "curious";
        stateChangedAtMs = Util.getMillis();
        simulatedTalkUntilMs = 0L;
        listeningElapsedSec = Math.max(0.0f, elapsedSec);
        listeningMaxSec = Math.max(3, maxSec);
        listeningMicLevel = Math.max(0.0f, Math.min(1.0f, micLevel));
        activeSubtitle = "Listening to Verity...";
    }

    public static void onCancelListening() {
        listeningElapsedSec = 0.0f;
        listeningMicLevel = 0.0f;
        if (mood == Mood.LISTENING) {
            mood = Mood.HIDDEN;
            activeSubtitle = "";
            stateChangedAtMs = Util.getMillis();
        }
    }

    public static float getListeningElapsedSec() {
        return listeningElapsedSec;
    }

    public static int getListeningMaxSec() {
        return listeningMaxSec;
    }

    public static float getListeningMicLevel() {
        return listeningMicLevel;
    }

    public static void onThinking(int streamId, String subtitle) {
        VerityAudioPlayer.stop();
        clearChunks();
        mood = Mood.THINKING;
        activeExpression = "curious";
        listeningElapsedSec = 0.0f;
        listeningMicLevel = 0.0f;
        stateChangedAtMs = Util.getMillis();
        simulatedTalkUntilMs = 0L;
        activeSubtitle = (subtitle == null || subtitle.isBlank()) ? "Thinking..." : subtitle;
    }

    public static void onSpeakingText(int streamId, String subtitle, boolean expectsAudio, String expression) {
        long now = Util.getMillis();
        mood = Mood.SPEAKING;
        activeExpression = VerityEntity.normalizeExpression(expression);
        stateChangedAtMs = now;
        activeSubtitle = subtitle == null ? "" : subtitle;
        if (!expectsAudio || isMuted()) {
            long simMs = Math.max(3_200L, Math.min(8_500L, 1_600L + (activeSubtitle.length() * 28L)));
            simulatedTalkUntilMs = now + simMs;
        } else {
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
        activeExpression = "happy";
        activeSubtitle = "";
        listeningElapsedSec = 0.0f;
        listeningMicLevel = 0.0f;
        simulatedTalkUntilMs = 0L;
        stateChangedAtMs = 0L;
        spatialState = SpatialAudioState.CENTER_CLEAR;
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
            return syntheticCadence(nowMs);
        }
        return 0.0f;
    }

    /**
     * Live speech amplitude for a specific 3D {@link VerityEntity}: uses real 50 Hz RMS for the local
     * owner's Verity, and falls back to server-synced {@code isTalking()} cadence for other players' Verities.
     */
    public static float getSpeechAmplitudeForEntity(VerityEntity entity, long nowMs) {
        if (isOwnedByLocalPlayer(entity)) {
            float localAmp = getMouthOpenness(nowMs);
            if (localAmp > 0.01f) {
                return localAmp;
            }
        }
        if (entity.isTalking()) {
            return syntheticCadence(nowMs);
        }
        return 0.0f;
    }

    public static boolean isThinkingForEntity(VerityEntity entity, long nowMs) {
        if (isOwnedByLocalPlayer(entity)) {
            Mood m = getEffectiveMood(nowMs);
            if (m == Mood.THINKING || m == Mood.LISTENING) {
                return true;
            }
        }
        return "curious".equals(entity.getExpression());
    }

    public static String resolveExpressionForEntity(VerityEntity entity) {
        if (isOwnedByLocalPlayer(entity)) {
            Mood m = getEffectiveMood(Util.getMillis());
            if (m == Mood.SPEAKING || m == Mood.LINGER) {
                return activeExpression;
            }
        }
        return entity.getExpression();
    }

    private static boolean isOwnedByLocalPlayer(VerityEntity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return false;
        }
        UUID localId = mc.player.getUUID();
        return entity.getOwnerUuid().map(localId::equals).orElse(false);
    }

    private static float syntheticCadence(long nowMs) {
        double t = nowMs / 1000.0;
        double wave = 0.5 + 0.5 * Math.sin(t * 16.5) * Math.cos(t * 6.3);
        return (float) Math.max(0.0, Math.min(1.0, wave));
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
