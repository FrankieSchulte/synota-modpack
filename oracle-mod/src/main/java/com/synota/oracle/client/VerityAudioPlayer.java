package com.synota.oracle.client;

import com.synota.oracle.SynotaOracle;
import com.synota.oracle.audio.PcmAudioCodec;
import com.synota.oracle.config.OracleClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pure Java 17 client-side voice playback engine powered by {@link javax.sound.sampled.SourceDataLine}.
 *
 * <p>Decodes compact 16 kHz µ-law packets to standard 16-bit signed LE mono PCM (universally supported
 * across macOS CoreAudio, Windows WASAPI/DirectSound, and Linux PulseAudio/PipeWire), streams in 20ms
 * slices for instant cancellation, and publishes real-time RMS speech amplitude (0..1) so Verity's
 * yellow smiley face lip-syncs naturally to every syllable.
 */
public final class VerityAudioPlayer {
    private static final int FRAME_MS = 20;

    private static final AtomicInteger PLAYBACK_GENERATION = new AtomicInteger(0);
    private static final AtomicBoolean PLAYING = new AtomicBoolean(false);
    private static volatile float liveAmplitude = 0.0f;
    private static volatile Thread activeThread = null;

    private VerityAudioPlayer() {}

    public static boolean isPlaying() {
        return PLAYING.get();
    }

    public static float getLiveAmplitude() {
        return PLAYING.get() ? liveAmplitude : 0.0f;
    }

    public static void stop() {
        PLAYBACK_GENERATION.incrementAndGet();
        PLAYING.set(false);
        liveAmplitude = 0.0f;
        Thread t = activeThread;
        if (t != null) {
            t.interrupt();
        }
    }

    public static void playUlawAsync(int streamId, byte[] ulawBytes, int sampleRate, Runnable onFinished) {
        if (ulawBytes == null || ulawBytes.length == 0) {
            if (onFinished != null) {
                onFinished.run();
            }
            return;
        }
        int effectiveRate = sampleRate > 0 ? sampleRate : PcmAudioCodec.TARGET_SAMPLE_RATE;
        int gen = PLAYBACK_GENERATION.incrementAndGet();

        Thread prev = activeThread;
        if (prev != null) {
            prev.interrupt();
        }

        Thread worker = new Thread(() -> runPlayback(gen, ulawBytes, effectiveRate, onFinished), "verity-voice-" + streamId);
        worker.setDaemon(true);
        activeThread = worker;
        worker.start();
    }

    private static void runPlayback(int gen, byte[] ulawBytes, int sampleRate, Runnable onFinished) {
        SourceDataLine line = null;
        try {
            short[] pcm = PcmAudioCodec.decodeUlaw(ulawBytes);
            AudioFormat format = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    (float) sampleRate,
                    16,
                    1,
                    2,
                    (float) sampleRate,
                    false
            );
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
            if (!AudioSystem.isLineSupported(info)) {
                SynotaOracle.LOGGER.warn("[Verity Audio] No supported audio output line for {} Hz 16-bit mono PCM.", sampleRate);
                return;
            }

            line = (SourceDataLine) AudioSystem.getLine(info);
            int samplesPerFrame = Math.max(160, (sampleRate * FRAME_MS) / 1000);
            int bufferBytes = samplesPerFrame * 2 * 4;
            line.open(format, bufferBytes);
            line.start();
            PLAYING.set(true);

            byte[] frameBytes = new byte[samplesPerFrame * 2];
            int pos = 0;
            while (pos < pcm.length && PLAYBACK_GENERATION.get() == gen && !Thread.currentThread().isInterrupted()) {
                int count = Math.min(samplesPerFrame, pcm.length - pos);
                float gain = computeEffectiveGain();

                double sumSq = 0.0;
                for (int i = 0; i < count; i++) {
                    short raw = pcm[pos + i];
                    double norm = raw / 32768.0;
                    sumSq += norm * norm;

                    int scaled = Math.round(raw * gain);
                    if (scaled > 32767) scaled = 32767;
                    else if (scaled < -32768) scaled = -32768;
                    frameBytes[i * 2] = (byte) (scaled & 0xFF);
                    frameBytes[i * 2 + 1] = (byte) ((scaled >>> 8) & 0xFF);
                }

                // Compute smooth speech envelope (boosted so normal speech hits 0.25..0.95)
                float rms = (float) Math.sqrt(sumSq / count);
                float targetAmp = Math.min(1.0f, rms * 4.2f);
                liveAmplitude = liveAmplitude * 0.45f + targetAmp * 0.55f;

                line.write(frameBytes, 0, count * 2);
                pos += count;
            }

            if (PLAYBACK_GENERATION.get() == gen && !Thread.currentThread().isInterrupted()) {
                line.drain();
            } else {
                line.flush();
            }
        } catch (Throwable ex) {
            if (PLAYBACK_GENERATION.get() == gen) {
                SynotaOracle.LOGGER.warn("[Verity Audio] Voice playback failed: {}", ex.getMessage());
            }
        } finally {
            if (PLAYBACK_GENERATION.get() == gen) {
                PLAYING.set(false);
                liveAmplitude = 0.0f;
                if (onFinished != null) {
                    onFinished.run();
                }
            }
            if (line != null) {
                try {
                    line.stop();
                    line.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static float computeEffectiveGain() {
        if (VerityClientState.isMuted() || !OracleClientConfig.CLIENT.enableVoice.get()) {
            return 0.0f;
        }
        float cfgVol = OracleClientConfig.CLIENT.voiceVolume.get().floatValue();
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.options != null) {
                float master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
                float voice = mc.options.getSoundSourceVolume(SoundSource.VOICE);
                return Math.max(0.0f, Math.min(2.0f, master * voice * cfgVol));
            }
        } catch (Throwable ignored) {
        }
        return Math.max(0.0f, Math.min(2.0f, cfgVol));
    }
}
