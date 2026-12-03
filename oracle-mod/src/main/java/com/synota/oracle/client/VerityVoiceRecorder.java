package com.synota.oracle.client;

import com.synota.oracle.SynotaOracle;
import com.synota.oracle.audio.PcmAudioCodec;
import com.synota.oracle.config.OracleClientConfig;
import com.synota.oracle.network.OracleNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.TargetDataLine;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pure client-side Push-to-Talk microphone capture state machine for asking Verity aloud.
 *
 * <p>Has ZERO compile-time or runtime references to Simple Voice Chat classes so {@code synota_oracle}
 * loads 100% cleanly even if Simple Voice Chat is absent. When Simple Voice Chat is installed,
 * {@code VerityVoicechatPlugin} pushes live 48 kHz mono PCM frames directly into
 * {@link #acceptSvcPcmFrame(short[])} and cancels proximity broadcast whenever
 * {@code muteNormalVoiceWhileTalkingToVerity} is enabled. If SVC is in Push-to-Talk mode (so SVC
 * does not emit {@code ClientSoundEvent} frames while only the Verity key is held), a lightweight
 * Java Sound {@link TargetDataLine} seamlessly captures 16 kHz mono audio and immediately yields if
 * SVC frames arrive.
 */
public final class VerityVoiceRecorder {
    public static final int SVC_SAMPLE_RATE = 48_000;
    private static final int FALLBACK_SAMPLE_RATE = 16_000;
    private static final long MIN_HOLD_MS = 350L;
    private static final long FALLBACK_GRACE_MS = 180L;
    private static final int MIN_SIGNAL_PEAK = 90;
    private static final float MIN_SIGNAL_RMS = 0.003f;

    private static final AtomicInteger QUERY_ID_GEN = new AtomicInteger(1);

    // State pushed from optional VerityVoicechatPlugin (no direct class link!)
    private static volatile boolean svcPluginRegistered = false;
    private static volatile boolean svcConnected = false;
    private static volatile boolean svcMuted = false;
    private static volatile boolean svcDisabled = false;

    private static final Object BUFFER_LOCK = new Object();
    private static volatile boolean capturing = false;
    private static volatile long captureStartMs = 0L;
    private static volatile boolean receivedSvcFrames = false;
    private static volatile float liveMicLevel = 0.0f;
    private static volatile long lastHintMs = 0L;
    private static volatile boolean keyWasDown = false;
    private static volatile boolean autoStoppedUntilRelease = false;

    private static short[] svcPcmBuffer = new short[0];
    private static int svcPcmLength = 0;

    private static short[] fallbackPcmBuffer = new short[0];
    private static int fallbackPcmLength = 0;
    private static volatile TargetDataLine activeFallbackLine = null;
    private static volatile Thread activeFallbackThread = null;
    private static volatile boolean fallbackLineUnavailable = false;

    private VerityVoiceRecorder() {}

    // -------------------------------------------------------------------------
    // Callbacks pushed from optional Simple Voice Chat plugin
    // -------------------------------------------------------------------------
    public static void onSvcPluginInitialized() {
        svcPluginRegistered = true;
    }

    public static void onSvcConnectionChanged(boolean connected, boolean muted, boolean disabled) {
        svcPluginRegistered = true;
        svcConnected = connected;
        svcMuted = muted;
        svcDisabled = disabled;
    }

    public static void onSvcMuteChanged(boolean muted) {
        svcPluginRegistered = true;
        svcMuted = muted;
    }

    public static void onSvcDisabledChanged(boolean disabled) {
        svcPluginRegistered = true;
        svcDisabled = disabled;
    }

    public static boolean isCapturing() {
        return capturing;
    }

    public static boolean shouldMuteNormalVoice() {
        return capturing && OracleClientConfig.CLIENT.muteNormalVoiceWhileTalkingToVerity.get();
    }

    /**
     * Called on Simple Voice Chat's audio thread with 48 kHz 16-bit signed mono PCM frames.
     */
    public static void acceptSvcPcmFrame(short[] frame) {
        if (!capturing || frame == null || frame.length == 0) {
            return;
        }
        int maxSec = Math.max(3, Math.min(20, OracleClientConfig.CLIENT.voiceQueryMaxSeconds.get()));
        int maxSamples = SVC_SAMPLE_RATE * maxSec;

        receivedSvcFrames = true;
        stopFallbackMicQuietly();

        float rms = PcmAudioCodec.computeNormalizedRms(frame);
        liveMicLevel = Math.max(rms, liveMicLevel * 0.65f);

        synchronized (BUFFER_LOCK) {
            if (!capturing) {
                return;
            }
            int remaining = maxSamples - svcPcmLength;
            if (remaining <= 0) {
                return;
            }
            int toCopy = Math.min(frame.length, remaining);
            ensureSvcCapacity(svcPcmLength + toCopy);
            System.arraycopy(frame, 0, svcPcmBuffer, svcPcmLength, toCopy);
            svcPcmLength += toCopy;
        }
    }

    // -------------------------------------------------------------------------
    // Per-tick keybind polling on Minecraft client thread
    // -------------------------------------------------------------------------
    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            if (capturing) {
                abortCapture();
            }
            keyWasDown = false;
            autoStoppedUntilRelease = false;
            return;
        }

        // Never intercept typing when a GUI screen / chat box is open
        if (mc.screen != null) {
            if (capturing) {
                abortCapture();
            }
            keyWasDown = false;
            return;
        }

        boolean down = VerityClientSetup.TALK_TO_VERITY_KEY.isDown();
        long nowMs = Util.getMillis();

        if (!down) {
            autoStoppedUntilRelease = false;
            if (capturing) {
                finishAndSendCapture(mc, nowMs);
            }
            keyWasDown = false;
            return;
        }

        if (autoStoppedUntilRelease) {
            keyWasDown = true;
            return;
        }

        if (!keyWasDown && !capturing) {
            beginCapture(mc, nowMs);
        } else if (capturing) {
            float elapsedSec = Math.max(0.0f, (nowMs - captureStartMs) / 1000.0f);
            int maxSec = Math.max(3, Math.min(20, OracleClientConfig.CLIENT.voiceQueryMaxSeconds.get()));
            liveMicLevel *= 0.85f;
            VerityClientState.onListening(elapsedSec, maxSec, liveMicLevel);

            if (elapsedSec >= maxSec) {
                autoStoppedUntilRelease = true;
                finishAndSendCapture(mc, nowMs);
            }
        }
        keyWasDown = true;
    }

    public static void resetOnDisconnect() {
        abortCapture();
        keyWasDown = false;
        autoStoppedUntilRelease = false;
        svcConnected = false;
        svcMuted = false;
        svcDisabled = false;
    }

    private static void beginCapture(Minecraft mc, long nowMs) {
        boolean voicechatLoaded = ModList.get().isLoaded("voicechat");
        if (voicechatLoaded && svcPluginRegistered) {
            if (svcDisabled) {
                showRateLimitedClientHint(mc, "Simple Voice Chat is disabled — enable voice chat to ask Verity aloud.", nowMs);
                return;
            }
            if (svcMuted) {
                showRateLimitedClientHint(mc, "Your Simple Voice Chat mic is muted — unmute your mic to ask Verity aloud.", nowMs);
                return;
            }
        }

        // Stop any currently speaking Verity TTS so the mic never feeds Verity back into itself
        VerityAudioPlayer.stop();

        synchronized (BUFFER_LOCK) {
            svcPcmLength = 0;
            fallbackPcmLength = 0;
            if (svcPcmBuffer.length < SVC_SAMPLE_RATE * 2) {
                svcPcmBuffer = new short[SVC_SAMPLE_RATE * 2];
            }
            if (fallbackPcmBuffer.length < FALLBACK_SAMPLE_RATE * 2) {
                fallbackPcmBuffer = new short[FALLBACK_SAMPLE_RATE * 2];
            }
        }

        receivedSvcFrames = false;
        fallbackLineUnavailable = false;
        liveMicLevel = 0.0f;
        captureStartMs = nowMs;
        capturing = true;

        int maxSec = Math.max(3, Math.min(20, OracleClientConfig.CLIENT.voiceQueryMaxSeconds.get()));
        VerityClientState.onListening(0.0f, maxSec, 0.0f);

        // Start a graceful fallback capture thread that waits FALLBACK_GRACE_MS for SVC ClientSoundEvent
        // frames first (so Voice Activation uses 100% pure SVC frames, while SVC Push-to-Talk users still
        // only need to press Right Bracket without chording two PTT keys!).
        startFallbackWatcher(maxSec);
    }

    private static void finishAndSendCapture(Minecraft mc, long nowMs) {
        long durationMs = Math.max(0L, nowMs - captureStartMs);
        capturing = false;
        stopFallbackMicQuietly();

        short[] capturedSamples;
        int capturedRate;
        boolean usedSvc;
        synchronized (BUFFER_LOCK) {
            if (receivedSvcFrames && svcPcmLength > 0) {
                capturedSamples = Arrays.copyOf(svcPcmBuffer, svcPcmLength);
                capturedRate = SVC_SAMPLE_RATE;
                usedSvc = true;
            } else if (fallbackPcmLength > 0) {
                capturedSamples = Arrays.copyOf(fallbackPcmBuffer, fallbackPcmLength);
                capturedRate = FALLBACK_SAMPLE_RATE;
                usedSvc = false;
            } else {
                capturedSamples = new short[0];
                capturedRate = FALLBACK_SAMPLE_RATE;
                usedSvc = false;
            }
            svcPcmLength = 0;
            fallbackPcmLength = 0;
        }
        liveMicLevel = 0.0f;

        // Ignore accidental quick taps (< 0.35s) silently
        if (durationMs < MIN_HOLD_MS) {
            VerityClientState.onCancelListening();
            return;
        }

        if (capturedSamples.length == 0 || !hasAudibleSpeech(capturedSamples)) {
            VerityClientState.onCancelListening();
            boolean voicechatLoaded = ModList.get().isLoaded("voicechat");
            String hint;
            if (!voicechatLoaded && fallbackLineUnavailable) {
                hint = "No microphone available — install/configure Simple Voice Chat or check your system mic permissions.";
            } else if (voicechatLoaded && !usedSvc && fallbackLineUnavailable) {
                hint = "No mic audio received from Simple Voice Chat — make sure your mic is active/unmuted (if SVC is set to Push-to-Talk, hold your SVC mic key too or switch SVC to Voice Activation).";
            } else {
                hint = "Didn't catch any speech — hold the Talk to Verity key while speaking clearly into your mic.";
            }
            showRateLimitedClientHint(mc, hint, nowMs);
            return;
        }

        byte[] wav16k = PcmAudioCodec.pcmToWav16k(capturedSamples, capturedRate);
        if (wav16k.length < 44) {
            VerityClientState.onCancelListening();
            return;
        }

        int queryId = QUERY_ID_GEN.getAndIncrement();
        VerityClientState.onThinking(queryId, "Listening...");

        if (!OracleNetwork.sendVoiceQueryToServer(queryId, wav16k, PcmAudioCodec.TARGET_SAMPLE_RATE)) {
            VerityClientState.onCancelListening();
            showRateLimitedClientHint(mc, "This server does not support Verity voice queries (try /verity <question> instead).", nowMs);
        } else {
            SynotaOracle.LOGGER.debug(
                    "[Verity PTT] Sent voice query #{} ({} bytes WAV, {}ms, source={})",
                    queryId,
                    wav16k.length,
                    durationMs,
                    usedSvc ? "simple-voice-chat" : "java-mic-fallback"
            );
        }
    }

    private static void abortCapture() {
        capturing = false;
        stopFallbackMicQuietly();
        synchronized (BUFFER_LOCK) {
            svcPcmLength = 0;
            fallbackPcmLength = 0;
        }
        liveMicLevel = 0.0f;
        VerityClientState.onCancelListening();
    }

    private static void startFallbackWatcher(int maxSec) {
        stopFallbackMicQuietly();
        final long sessionStart = captureStartMs;
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(FALLBACK_GRACE_MS);
            } catch (InterruptedException ie) {
                return;
            }
            if (!capturing || captureStartMs != sessionStart || receivedSvcFrames) {
                return;
            }

            AudioFormat fmt = new AudioFormat(FALLBACK_SAMPLE_RATE, 16, 1, true, false);
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, fmt);
            if (!AudioSystem.isLineSupported(info)) {
                fallbackLineUnavailable = true;
                return;
            }

            TargetDataLine line = null;
            try {
                line = (TargetDataLine) AudioSystem.getLine(info);
                line.open(fmt, 3200);
                line.start();
                activeFallbackLine = line;

                byte[] byteBuf = new byte[640]; // 20ms @ 16kHz 16-bit mono
                int maxSamples = FALLBACK_SAMPLE_RATE * maxSec;
                while (capturing && captureStartMs == sessionStart && !receivedSvcFrames) {
                    int read = line.read(byteBuf, 0, byteBuf.length);
                    if (read <= 1) {
                        continue;
                    }
                    int count = read / 2;
                    short[] frame = new short[count];
                    for (int i = 0; i < count; i++) {
                        frame[i] = (short) ((byteBuf[i * 2] & 0xFF) | ((byteBuf[i * 2 + 1] & 0xFF) << 8));
                    }
                    float rms = PcmAudioCodec.computeNormalizedRms(frame);
                    liveMicLevel = Math.max(rms, liveMicLevel * 0.65f);

                    synchronized (BUFFER_LOCK) {
                        if (!capturing || receivedSvcFrames) {
                            break;
                        }
                        int remaining = maxSamples - fallbackPcmLength;
                        if (remaining <= 0) {
                            break;
                        }
                        int toCopy = Math.min(count, remaining);
                        ensureFallbackCapacity(fallbackPcmLength + toCopy);
                        System.arraycopy(frame, 0, fallbackPcmBuffer, fallbackPcmLength, toCopy);
                        fallbackPcmLength += toCopy;
                    }
                }
            } catch (Throwable ex) {
                fallbackLineUnavailable = true;
                SynotaOracle.LOGGER.debug("[Verity PTT] Fallback mic capture unavailable: {}", ex.getMessage());
            } finally {
                if (line != null) {
                    try {
                        line.stop();
                    } catch (Throwable ignored) {
                    }
                    try {
                        line.close();
                    } catch (Throwable ignored) {
                    }
                }
                if (activeFallbackLine == line) {
                    activeFallbackLine = null;
                }
            }
        }, "synota-verity-ptt-mic");
        t.setDaemon(true);
        activeFallbackThread = t;
        t.start();
    }

    private static void stopFallbackMicQuietly() {
        TargetDataLine line = activeFallbackLine;
        activeFallbackLine = null;
        if (line != null) {
            try {
                line.stop();
            } catch (Throwable ignored) {
            }
            try {
                line.close();
            } catch (Throwable ignored) {
            }
        }
        Thread t = activeFallbackThread;
        activeFallbackThread = null;
        if (t != null && t != Thread.currentThread()) {
            t.interrupt();
        }
    }

    private static boolean hasAudibleSpeech(short[] samples) {
        int peak = 0;
        double sumSq = 0.0;
        for (short s : samples) {
            int abs = Math.abs(s);
            if (abs > peak) {
                peak = abs;
            }
            double norm = s / 32768.0;
            sumSq += norm * norm;
        }
        float rms = (float) Math.sqrt(sumSq / Math.max(1, samples.length));
        return peak >= MIN_SIGNAL_PEAK || rms >= MIN_SIGNAL_RMS;
    }

    private static void ensureSvcCapacity(int needed) {
        if (svcPcmBuffer.length >= needed) {
            return;
        }
        int next = Math.max(needed, svcPcmBuffer.length * 2);
        svcPcmBuffer = Arrays.copyOf(svcPcmBuffer, next);
    }

    private static void ensureFallbackCapacity(int needed) {
        if (fallbackPcmBuffer.length >= needed) {
            return;
        }
        int next = Math.max(needed, fallbackPcmBuffer.length * 2);
        fallbackPcmBuffer = Arrays.copyOf(fallbackPcmBuffer, next);
    }

    private static void showRateLimitedClientHint(Minecraft mc, String message, long nowMs) {
        if (mc.player == null || (nowMs - lastHintMs) < 1_500L) {
            return;
        }
        lastHintMs = nowMs;
        mc.player.displayClientMessage(
                Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                        .append(Component.literal(message).withStyle(ChatFormatting.GRAY)),
                false
        );
    }
}
