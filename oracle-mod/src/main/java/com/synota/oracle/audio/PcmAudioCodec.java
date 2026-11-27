package com.synota.oracle.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 17 zero-dependency audio & speech helper:
 * <ul>
 *   <li>Parses standard PCM WAV headers and resamples to 16 kHz mono signed 16-bit PCM</li>
 *   <li>Encodes/decodes ITU-T G.711 µ-law (16 KB/sec wideband speech — ~10x smaller over Forge packets)</li>
 *   <li>Cleans markdown / Minecraft registry IDs into natural spoken text for TTS</li>
 * </ul>
 */
public final class PcmAudioCodec {
    public static final int TARGET_SAMPLE_RATE = 16000;
    public static final int MAX_AUDIO_SECONDS = 35;
    public static final int MAX_ULAW_BYTES = TARGET_SAMPLE_RATE * MAX_AUDIO_SECONDS; // 560 KB cap

    private static final Pattern CODE_FENCE_RE = Pattern.compile("```[\\s\\S]*?```");
    private static final Pattern VERITY_TAG_RE = Pattern.compile("\\[(?:happy|neutral|serious|action:[^\\]]+)\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern NAMESPACED_ID_RE = Pattern.compile("\\b([a-z0-9_]+):([a-z0-9_/]+)\\b");
    private static final Pattern URL_RE = Pattern.compile("https?://\\S+");
    private static final Pattern MULTI_SPACE_RE = Pattern.compile("\\s+");

    private PcmAudioCodec() {}

    public record ParsedPcm(short[] samples, int sampleRate) {}

    /**
     * Converts formatted chat markdown & Minecraft item IDs into clean, upbeat spoken prose.
     */
    public static String prepareForSpeech(String rawAnswer, int maxChars) {
        if (rawAnswer == null || rawAnswer.isBlank()) {
            return "";
        }
        String text = CODE_FENCE_RE.matcher(rawAnswer).replaceAll(" ");
        text = VERITY_TAG_RE.matcher(text).replaceAll(" ");
        text = URL_RE.matcher(text).replaceAll("");
        // Strip markdown styling characters while keeping natural punctuation
        text = text.replace("**", "")
                .replace("__", "")
                .replace("`", "")
                .replace("###", "")
                .replace("##", "")
                .replace("#", "")
                .replace("•", " ")
                .replace("→", " to ")
                .replace("->", " to ");

        // Turn namespaced IDs like `tconstruct:smeltery_controller` into spoken "smeltery controller"
        Matcher m = NAMESPACED_ID_RE.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String path = m.group(2).replace('_', ' ').replace('/', ' ');
            m.appendReplacement(sb, Matcher.quoteReplacement(path));
        }
        m.appendTail(sb);
        text = sb.toString();

        // Turn bullet lines into smooth sentence breaks
        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        StringBuilder joined = new StringBuilder();
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            if (t.startsWith("- ") || t.startsWith("* ")) {
                t = t.substring(2).trim();
            }
            if (t.isEmpty()) continue;
            if (!joined.isEmpty()) {
                char prev = joined.charAt(joined.length() - 1);
                if (prev != '.' && prev != '!' && prev != '?' && prev != ':') {
                    joined.append('.');
                }
                joined.append(' ');
            }
            joined.append(t);
        }

        String cleaned = MULTI_SPACE_RE.matcher(joined.toString()).replaceAll(" ").trim();
        if (cleaned.length() > maxChars) {
            int cut = cleaned.lastIndexOf('.', maxChars);
            if (cut < maxChars / 2) {
                cut = cleaned.lastIndexOf(' ', maxChars);
            }
            if (cut <= 0) {
                cut = maxChars;
            }
            cleaned = cleaned.substring(0, cut).trim();
            if (!cleaned.endsWith(".") && !cleaned.endsWith("!") && !cleaned.endsWith("?")) {
                cleaned = cleaned + ".";
            }
        }
        return cleaned;
    }

    /**
     * Parses a RIFF WAV byte array (PCM 16-bit or 8-bit, mono or stereo) into mono 16-bit samples + sample rate.
     */
    public static ParsedPcm parseWav(byte[] wavBytes) {
        if (wavBytes == null || wavBytes.length < 44) {
            throw new IllegalArgumentException("WAV buffer too short");
        }
        if (wavBytes[0] != 'R' || wavBytes[1] != 'I' || wavBytes[2] != 'F' || wavBytes[3] != 'F'
                || wavBytes[8] != 'W' || wavBytes[9] != 'A' || wavBytes[10] != 'V' || wavBytes[11] != 'E') {
            throw new IllegalArgumentException("Not a RIFF WAVE stream");
        }

        ByteBuffer bb = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN);
        int pos = 12;
        int audioFormat = 1;
        int numChannels = 1;
        int sampleRate = TARGET_SAMPLE_RATE;
        int bitsPerSample = 16;
        int dataOffset = -1;
        int dataSize = 0;

        while (pos + 8 <= wavBytes.length) {
            String chunkId = new String(wavBytes, pos, 4);
            int chunkSize = bb.getInt(pos + 4);
            int payloadPos = pos + 8;
            if (chunkSize < 0) {
                // Streaming WAV header with 0xFFFFFFFF size — use remaining bytes
                chunkSize = wavBytes.length - payloadPos;
            }
            if ("fmt ".equals(chunkId) && payloadPos + 16 <= wavBytes.length) {
                audioFormat = bb.getShort(payloadPos) & 0xFFFF;
                numChannels = Math.max(1, bb.getShort(payloadPos + 2) & 0xFFFF);
                sampleRate = Math.max(8000, bb.getInt(payloadPos + 4));
                bitsPerSample = bb.getShort(payloadPos + 14) & 0xFFFF;
            } else if ("data".equals(chunkId)) {
                dataOffset = payloadPos;
                dataSize = Math.min(chunkSize, wavBytes.length - payloadPos);
                break;
            }
            pos = payloadPos + chunkSize + (chunkSize & 1);
        }

        if (dataOffset < 0 || dataSize <= 0) {
            throw new IllegalArgumentException("WAV missing data chunk");
        }

        if (audioFormat == 7) {
            // µ-law WAV directly
            short[] pcm = decodeUlaw(slice(wavBytes, dataOffset, dataSize));
            return new ParsedPcm(mixDownToMono(pcm, numChannels), sampleRate);
        }
        if (audioFormat != 1) {
            throw new IllegalArgumentException("Unsupported WAV audioFormat=" + audioFormat + " (expected PCM=1)");
        }
        if (bitsPerSample == 16) {
            short[] raw = leBytesToShorts(wavBytes, dataOffset, dataSize);
            return new ParsedPcm(mixDownToMono(raw, numChannels), sampleRate);
        }
        if (bitsPerSample == 8) {
            short[] raw = new short[dataSize];
            for (int i = 0; i < dataSize; i++) {
                int unsigned = wavBytes[dataOffset + i] & 0xFF;
                raw[i] = (short) ((unsigned - 128) << 8);
            }
            return new ParsedPcm(mixDownToMono(raw, numChannels), sampleRate);
        }
        throw new IllegalArgumentException("Unsupported WAV bitsPerSample=" + bitsPerSample);
    }

    /**
     * Converts raw 16-bit LE mono PCM bytes at {@code sourceSampleRate} into capped 16 kHz µ-law bytes.
     */
    public static byte[] rawPcm16LeToUlaw16k(byte[] pcmBytes, int sourceSampleRate) {
        short[] mono = leBytesToShorts(pcmBytes, 0, pcmBytes.length);
        return pcmToUlaw16k(mono, sourceSampleRate);
    }

    /**
     * Converts a WAV byte array into capped 16 kHz µ-law bytes for compact Forge S2C streaming.
     */
    public static byte[] wavToUlaw16k(byte[] wavBytes) {
        ParsedPcm parsed = parseWav(wavBytes);
        return pcmToUlaw16k(parsed.samples(), parsed.sampleRate());
    }

    public static byte[] pcmToUlaw16k(short[] monoSamples, int sourceSampleRate) {
        short[] resampled = (sourceSampleRate == TARGET_SAMPLE_RATE)
                ? monoSamples
                : resampleLinear(monoSamples, sourceSampleRate, TARGET_SAMPLE_RATE);
        int len = Math.min(resampled.length, MAX_ULAW_BYTES);
        byte[] ulaw = new byte[len];
        for (int i = 0; i < len; i++) {
            ulaw[i] = linearToUlaw(resampled[i]);
        }
        return ulaw;
    }

    /**
     * Decodes 8-bit ITU-T G.711 µ-law bytes into 16-bit signed PCM samples.
     */
    public static short[] decodeUlaw(byte[] ulaw) {
        short[] pcm = new short[ulaw.length];
        for (int i = 0; i < ulaw.length; i++) {
            pcm[i] = ulawToLinear(ulaw[i]);
        }
        return pcm;
    }

    public static byte[] shortsToLeBytes(short[] samples) {
        byte[] bytes = new byte[samples.length * 2];
        for (int i = 0; i < samples.length; i++) {
            short s = samples[i];
            bytes[i * 2] = (byte) (s & 0xFF);
            bytes[i * 2 + 1] = (byte) ((s >>> 8) & 0xFF);
        }
        return bytes;
    }

    public static int parseSampleRateFromMime(String mimeType, int fallback) {
        if (mimeType == null || mimeType.isBlank()) {
            return fallback;
        }
        String lower = mimeType.toLowerCase(Locale.ROOT);
        int idx = lower.indexOf("rate=");
        if (idx < 0) {
            return fallback;
        }
        int start = idx + 5;
        int end = start;
        while (end < lower.length() && Character.isDigit(lower.charAt(end))) {
            end++;
        }
        if (end > start) {
            try {
                return Integer.parseInt(lower.substring(start, end));
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }

    private static short[] leBytesToShorts(byte[] data, int offset, int length) {
        int count = Math.max(0, length / 2);
        short[] out = new short[count];
        for (int i = 0; i < count; i++) {
            int p = offset + i * 2;
            out[i] = (short) ((data[p] & 0xFF) | ((data[p + 1] & 0xFF) << 8));
        }
        return out;
    }

    private static short[] mixDownToMono(short[] interleaved, int channels) {
        if (channels <= 1) {
            return interleaved;
        }
        int frames = interleaved.length / channels;
        short[] mono = new short[frames];
        for (int i = 0; i < frames; i++) {
            int sum = 0;
            for (int c = 0; c < channels; c++) {
                sum += interleaved[i * channels + c];
            }
            mono[i] = (short) (sum / channels);
        }
        return mono;
    }

    private static short[] resampleLinear(short[] input, int srcRate, int dstRate) {
        if (input.length == 0 || srcRate <= 0 || dstRate <= 0 || srcRate == dstRate) {
            return input;
        }
        int outLen = (int) Math.max(1L, ((long) input.length * dstRate) / srcRate);
        short[] out = new short[outLen];
        double ratio = (double) srcRate / (double) dstRate;
        for (int i = 0; i < outLen; i++) {
            double srcPos = i * ratio;
            int idx = (int) srcPos;
            double frac = srcPos - idx;
            short s0 = input[Math.min(idx, input.length - 1)];
            short s1 = input[Math.min(idx + 1, input.length - 1)];
            out[i] = (short) Math.round(s0 + (s1 - s0) * frac);
        }
        return out;
    }

    private static byte[] slice(byte[] src, int offset, int len) {
        byte[] out = new byte[len];
        System.arraycopy(src, offset, out, 0, len);
        return out;
    }

    // Standard ITU-T G.711 µ-law encoding
    private static byte linearToUlaw(short pcmVal) {
        final int bias = 0x84;
        final int clip = 32635;
        int sample = pcmVal;
        int sign = (sample < 0) ? 0x80 : 0x00;
        if (sample < 0) {
            sample = -sample;
        }
        if (sample > clip) {
            sample = clip;
        }
        sample += bias;

        int exponent = 7;
        for (int expMask = 0x4000; (sample & expMask) == 0 && exponent > 0; exponent--, expMask >>= 1) {
            // Find highest set bit
        }
        int mantissa = (sample >> (exponent + 3)) & 0x0F;
        return (byte) ~(sign | (exponent << 4) | mantissa);
    }

    // Standard ITU-T G.711 µ-law decoding
    private static short ulawToLinear(byte ulawByte) {
        int u = (~ulawByte) & 0xFF;
        int sign = u & 0x80;
        int exponent = (u >> 4) & 0x07;
        int mantissa = u & 0x0F;
        int sample = ((mantissa << 3) + 0x84) << exponent;
        sample -= 0x84;
        return (short) (sign != 0 ? -sample : sample);
    }
}
