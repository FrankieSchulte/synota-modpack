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
 * Pure Java 17 client-side spatial voice playback engine powered by {@link javax.sound.sampled.SourceDataLine}.
 *
 * <p>Decodes compact 16 kHz µ-law packets to 16-bit signed LE stereo PCM (with automatic mono fallback),
 * streams in 20ms (50 Hz) slices for instant cancellation, publishes real-time speech RMS amplitude (0..1)
 * for Verity's 3D sphere squash-and-stretch &amp; lip-sync, and dynamically applies:
 * <ul>
 *   <li><b>3D Spatial Attenuation + Equal-Power Stereo Panning</b> when Verity floats in-world</li>
 *   <li><b>Warm 2-Pole Low-Pass Muffling (~650 Hz)</b> when {@code verity_orb} is tucked inside your bag</li>
 * </ul>
 */
public final class VerityAudioPlayer {
    private static final int FRAME_MS = 20;
    // 2-pole cascaded one-pole low-pass coefficient at 16 kHz -> warm muffled ~650 Hz bag cutoff
    private static final float BAG_LOWPASS_ALPHA = 0.20f;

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

        Thread worker = new Thread(() -> runPlayback(streamId, gen, ulawBytes, effectiveRate, onFinished), "verity-voice-" + streamId);
        worker.setDaemon(true);
        activeThread = worker;
        worker.start();
    }

    private static void runPlayback(int streamId, int gen, byte[] ulawBytes, int sampleRate, Runnable onFinished) {
        SourceDataLine line = null;
        try {
            short[] pcm = PcmAudioCodec.decodeUlaw(ulawBytes);
            AudioFormat stereoFmt = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    (float) sampleRate,
                    16,
                    2,
                    4,
                    (float) sampleRate,
                    false
            );
            AudioFormat monoFmt = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    (float) sampleRate,
                    16,
                    1,
                    2,
                    (float) sampleRate,
                    false
            );

            boolean stereo = true;
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, stereoFmt);
            AudioFormat chosenFmt = stereoFmt;
            if (!AudioSystem.isLineSupported(info)) {
                stereo = false;
                chosenFmt = monoFmt;
                info = new DataLine.Info(SourceDataLine.class, monoFmt);
                if (!AudioSystem.isLineSupported(info)) {
                    SynotaOracle.LOGGER.warn("[Verity Audio] No supported audio output line for {} Hz 16-bit PCM.", sampleRate);
                    return;
                }
            }

            line = (SourceDataLine) AudioSystem.getLine(info);
            int channels = stereo ? 2 : 1;
            int bytesPerFrame = channels * 2;
            int samplesPerFrame = Math.max(160, (sampleRate * FRAME_MS) / 1000);
            int bufferBytes = samplesPerFrame * bytesPerFrame * 4;
            line.open(chosenFmt, bufferBytes);
            line.start();
            PLAYING.set(true);

            VerityClientState.SpatialAudioState initialSpatial = VerityClientState.getSpatialAudioState();
            SynotaOracle.LOGGER.info(
                    "[Verity Audio] Playing stream #{} ({} bytes, {}s, stereo={}, gain={}, muffled={})",
                    streamId,
                    ulawBytes.length,
                    String.format(java.util.Locale.ROOT, "%.1f", pcm.length / (double) sampleRate),
                    stereo,
                    String.format(java.util.Locale.ROOT, "%.2f", computeEffectiveGain()),
                    initialSpatial.muffledInBag()
            );

            byte[] frameBytes = new byte[samplesPerFrame * bytesPerFrame];
            int pos = 0;
            float lp1 = 0.0f;
            float lp2 = 0.0f;
            float smoothLeftGain = 1.0f;
            float smoothRightGain = 1.0f;

            while (pos < pcm.length && PLAYBACK_GENERATION.get() == gen && !Thread.currentThread().isInterrupted()) {
                int count = Math.min(samplesPerFrame, pcm.length - pos);
                float baseGain = computeEffectiveGain();
                VerityClientState.SpatialAudioState sp = VerityClientState.getSpatialAudioState();

                float atten = sp.distanceAtten();
                float pan = sp.stereoPan(); // -1 (left) .. +1 (right)
                boolean muffled = sp.muffledInBag();

                // Equal-power stereo pan law (cos/sin) normalized so center pan = 1.0 on both channels
                double angle = (pan + 1.0) * (Math.PI * 0.25);
                float targetLeft = baseGain * atten * (float) (Math.cos(angle) * 1.41421356);
                float targetRight = baseGain * atten * (float) (Math.sin(angle) * 1.41421356);

                double sumSq = 0.0;
                for (int i = 0; i < count; i++) {
                    float raw = pcm[pos + i];
                    double norm = raw / 32768.0;
                    sumSq += norm * norm;

                    // Apply smooth 2-pole warm low-pass filter when Verity Orb is inside the player's bag
                    float sample;
                    if (muffled) {
                        lp1 += BAG_LOWPASS_ALPHA * (raw - lp1);
                        lp2 += BAG_LOWPASS_ALPHA * (lp1 - lp2);
                        sample = lp2;
                    } else {
                        // Keep filter state synced so transitioning in/out of bag never pops
                        lp1 = raw;
                        lp2 = raw;
                        sample = raw;
                    }

                    // Per-sample gain smoothing eliminates zipper noise while turning camera
                    smoothLeftGain += (targetLeft - smoothLeftGain) * 0.04f;
                    smoothRightGain += (targetRight - smoothRightGain) * 0.04f;

                    if (stereo) {
                        int leftOut = clampSample(Math.round(sample * smoothLeftGain));
                        int rightOut = clampSample(Math.round(sample * smoothRightGain));
                        int off = i * 4;
                        frameBytes[off] = (byte) (leftOut & 0xFF);
                        frameBytes[off + 1] = (byte) ((leftOut >>> 8) & 0xFF);
                        frameBytes[off + 2] = (byte) (rightOut & 0xFF);
                        frameBytes[off + 3] = (byte) ((rightOut >>> 8) & 0xFF);
                    } else {
                        float monoGain = 0.5f * (smoothLeftGain + smoothRightGain);
                        int out = clampSample(Math.round(sample * monoGain));
                        int off = i * 2;
                        frameBytes[off] = (byte) (out & 0xFF);
                        frameBytes[off + 1] = (byte) ((out >>> 8) & 0xFF);
                    }
                }

                // Publish pre-attenuation speech envelope (0..1) so Verity's 3D mouth & squash-stretch animate crisply
                float rms = (float) Math.sqrt(sumSq / count);
                float targetAmp = Math.min(1.0f, rms * 4.2f);
                liveAmplitude = liveAmplitude * 0.45f + targetAmp * 0.55f;

                line.write(frameBytes, 0, count * bytesPerFrame);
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

    private static int clampSample(int val) {
        if (val > 32767) return 32767;
        if (val < -32768) return -32768;
        return val;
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
