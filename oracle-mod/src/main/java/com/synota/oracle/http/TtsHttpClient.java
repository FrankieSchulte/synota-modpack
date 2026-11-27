package com.synota.oracle.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.oracle.SynotaOracle;
import com.synota.oracle.audio.PcmAudioCodec;
import com.synota.oracle.config.OracleConfig;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;

/**
 * Pure Java 17 pluggable Text-to-Speech client supporting:
 * <ul>
 *   <li>{@code gemini} — Gemini native TTS ({@code gemini-2.5-flash-preview-tts}, default calm male voice {@code Charon})</li>
 *   <li>{@code groq} — Groq Orpheus TTS ({@code https://api.groq.com/openai/v1/audio/speech}, model {@code canopylabs/orpheus-v1-english}, default voice {@code daniel})</li>
 *   <li>{@code fish} — Fish Audio ({@code https://api.fish.audio/v1/tts}, custom {@code reference_id})</li>
 *   <li>{@code cartesia} — Cartesia Sonic ({@code https://api.cartesia.ai/tts/bytes}, default model {@code sonic-3.5})</li>
 *   <li>{@code openai} — OpenAI-compatible {@code /audio/speech} (Kokoro-FastAPI default voice {@code am_fenrir}, Piper, OpenAI TTS)</li>
 * </ul>
 *
 * <p>All outputs are normalized to compact 16 kHz mono µ-law bytes (16 KB/sec) for fast Forge S2C streaming.
 */
public final class TtsHttpClient {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    public static final Set<String> GROQ_ORPHEUS_VOICES = Set.of(
            "daniel", "austin", "troy", "autumn", "diana", "hannah"
    );

    private final HttpClient httpClient;

    public record TtsAudioResult(
            boolean success,
            byte[] ulaw16k,
            int sampleRate,
            String spokenText,
            String errorDetail
    ) {
        public static TtsAudioResult ok(byte[] ulaw16k, String spokenText) {
            return new TtsAudioResult(true, ulaw16k, PcmAudioCodec.TARGET_SAMPLE_RATE, spokenText, "");
        }

        public static TtsAudioResult empty(String reason) {
            return new TtsAudioResult(false, new byte[0], PcmAudioCodec.TARGET_SAMPLE_RATE, "", reason);
        }
    }

    public TtsHttpClient(HttpClient sharedClient) {
        this.httpClient = sharedClient;
    }

    public TtsAudioResult synthesizeBlocking(OracleConfig.ResolvedTts tts, String rawAnswer) {
        if (tts == null || !tts.isReadyForDirectSynthesis()) {
            return TtsAudioResult.empty("TTS not enabled/configured");
        }

        int maxChars = OracleConfig.SERVER.ttsMaxChars.get();
        String spokenText = PcmAudioCodec.prepareForSpeech(rawAnswer, maxChars);
        if (spokenText.isBlank()) {
            return TtsAudioResult.empty("Nothing to speak");
        }

        int timeoutSec = OracleConfig.SERVER.ttsTimeoutSeconds.get();
        try {
            return switch (tts.provider()) {
                case "gemini" -> callGeminiTts(tts, spokenText, timeoutSec);
                case "groq" -> callGroqOrpheusTts(tts, spokenText, timeoutSec);
                case "fish" -> callFishAudioTts(tts, spokenText, timeoutSec);
                case "cartesia" -> callCartesiaTts(tts, spokenText, timeoutSec);
                case "openai" -> callOpenAiCompatTts(tts, spokenText, timeoutSec);
                default -> TtsAudioResult.empty("Unknown TTS provider: " + tts.provider());
            };
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return TtsAudioResult.empty("TTS interrupted");
        } catch (Exception ex) {
            String safe = sanitize(ex.getClass().getSimpleName() + ": " + ex.getMessage(), tts.apiKey());
            SynotaOracle.LOGGER.warn("[Verity TTS] Synthesis via {} ({}) failed: {}", tts.provider(), tts.endpointHost(), safe);
            return TtsAudioResult.empty(safe);
        }
    }

    private TtsAudioResult callGeminiTts(OracleConfig.ResolvedTts tts, String spokenText, int timeoutSec) throws Exception {
        String base = tts.baseUrl().endsWith("/models")
                ? tts.baseUrl()
                : (tts.baseUrl() + "/models");
        String endpoint = base + "/" + tts.model() + ":generateContent";

        String styleCue = "friendly".equals(OracleConfig.resolvePersonalityMode())
                ? "Speak calmly, warmly, and clearly: "
                : "Speak in a calm, measured, dryly articulate male voice: ";
        JsonObject part = new JsonObject();
        part.addProperty("text", styleCue + spokenText);
        JsonArray parts = new JsonArray();
        parts.add(part);

        JsonObject content = new JsonObject();
        content.add("parts", parts);
        JsonArray contents = new JsonArray();
        contents.add(content);

        JsonObject prebuilt = new JsonObject();
        prebuilt.addProperty("voiceName", tts.voice().isBlank() ? OracleConfig.DEFAULT_GEMINI_TTS_VOICE : tts.voice());

        JsonObject voiceCfg = new JsonObject();
        voiceCfg.add("prebuiltVoiceConfig", prebuilt);

        JsonObject speechCfg = new JsonObject();
        speechCfg.add("voiceConfig", voiceCfg);

        JsonArray modalities = new JsonArray();
        modalities.add("AUDIO");

        JsonObject genCfg = new JsonObject();
        genCfg.add("responseModalities", modalities);
        genCfg.add("speechConfig", speechCfg);

        JsonObject payload = new JsonObject();
        payload.add("contents", contents);
        payload.add("generationConfig", genCfg);

        HttpRequest req = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", tts.apiKey())
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String err = sanitize(snippet(resp.body()), tts.apiKey());
            SynotaOracle.LOGGER.warn("[Verity TTS] Gemini TTS HTTP {}: {}", resp.statusCode(), err);
            return TtsAudioResult.empty("Gemini TTS HTTP " + resp.statusCode());
        }

        JsonObject root = JsonParser.parseString(resp.body()).getAsJsonObject();
        JsonObject inline = findGeminiInlineAudio(root);
        if (inline == null || !inline.has("data")) {
            return TtsAudioResult.empty("Gemini TTS returned no inline audio data");
        }

        String b64 = inline.get("data").getAsString();
        String mime = inline.has("mimeType") ? inline.get("mimeType").getAsString()
                : (inline.has("mime_type") ? inline.get("mime_type").getAsString() : "audio/L16;codec=pcm;rate=24000");

        byte[] rawBytes = Base64.getDecoder().decode(b64);
        byte[] ulaw;
        if (rawBytes.length >= 12 && rawBytes[0] == 'R' && rawBytes[1] == 'I' && rawBytes[2] == 'F' && rawBytes[3] == 'F') {
            ulaw = PcmAudioCodec.wavToUlaw16k(rawBytes);
        } else {
            int sampleRate = PcmAudioCodec.parseSampleRateFromMime(mime, 24000);
            ulaw = PcmAudioCodec.rawPcm16LeToUlaw16k(rawBytes, sampleRate);
        }
        return TtsAudioResult.ok(ulaw, spokenText);
    }

    private TtsAudioResult callGroqOrpheusTts(OracleConfig.ResolvedTts tts, String spokenText, int timeoutSec) throws Exception {
        String endpoint = tts.baseUrl().endsWith("/audio/speech")
                ? tts.baseUrl()
                : (tts.baseUrl() + "/audio/speech");
        String chosenVoice = tts.voice().isBlank() ? "daniel" : tts.voice().trim().toLowerCase(Locale.ROOT);
        if (!GROQ_ORPHEUS_VOICES.contains(chosenVoice)) {
            chosenVoice = "daniel";
        }

        JsonObject payload = new JsonObject();
        payload.addProperty("model", tts.model().isBlank() ? "canopylabs/orpheus-v1-english" : tts.model());
        payload.addProperty("input", spokenText);
        payload.addProperty("voice", chosenVoice);
        payload.addProperty("response_format", "wav");

        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Content-Type", "application/json")
                .header("Accept", "audio/wav, application/octet-stream")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8));
        if (tts.hasApiKey()) {
            req.header("Authorization", "Bearer " + tts.apiKey());
        }

        HttpResponse<byte[]> resp = httpClient.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String err = sanitize(snippet(new String(resp.body(), StandardCharsets.UTF_8)), tts.apiKey());
            SynotaOracle.LOGGER.warn("[Verity TTS] Groq Orpheus HTTP {}: {}", resp.statusCode(), err);
            return TtsAudioResult.empty("Groq Orpheus HTTP " + resp.statusCode());
        }

        byte[] ulaw = PcmAudioCodec.wavToUlaw16k(resp.body());
        return TtsAudioResult.ok(ulaw, spokenText);
    }

    private TtsAudioResult callFishAudioTts(OracleConfig.ResolvedTts tts, String spokenText, int timeoutSec) throws Exception {
        String endpoint = tts.baseUrl().endsWith("/tts") ? tts.baseUrl() : (tts.baseUrl() + "/tts");

        JsonObject payload = new JsonObject();
        payload.addProperty("text", spokenText);
        payload.addProperty("format", "wav");
        if (!tts.voice().isBlank()) {
            payload.addProperty("reference_id", tts.voice());
        }

        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Content-Type", "application/json")
                .header("Accept", "audio/wav, application/octet-stream")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8));
        if (!tts.model().isBlank()) {
            req.header("model", tts.model());
        }
        if (tts.hasApiKey()) {
            req.header("Authorization", "Bearer " + tts.apiKey());
        }

        HttpResponse<byte[]> resp = httpClient.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String err = sanitize(snippet(new String(resp.body(), StandardCharsets.UTF_8)), tts.apiKey());
            SynotaOracle.LOGGER.warn("[Verity TTS] Fish Audio HTTP {}: {}", resp.statusCode(), err);
            return TtsAudioResult.empty("Fish Audio HTTP " + resp.statusCode());
        }

        byte[] ulaw = PcmAudioCodec.wavToUlaw16k(resp.body());
        return TtsAudioResult.ok(ulaw, spokenText);
    }

    private TtsAudioResult callCartesiaTts(OracleConfig.ResolvedTts tts, String spokenText, int timeoutSec) throws Exception {
        String endpoint = tts.baseUrl().endsWith("/bytes") ? tts.baseUrl() : (tts.baseUrl() + "/tts/bytes");

        JsonObject voiceObj = new JsonObject();
        voiceObj.addProperty("mode", "id");
        voiceObj.addProperty("id", tts.voice());

        JsonObject outFmt = new JsonObject();
        outFmt.addProperty("container", "wav");
        outFmt.addProperty("encoding", "pcm_s16le");
        outFmt.addProperty("sample_rate", PcmAudioCodec.TARGET_SAMPLE_RATE);

        JsonObject payload = new JsonObject();
        payload.addProperty("model_id", tts.model().isBlank() ? "sonic-3.5" : tts.model());
        payload.addProperty("transcript", spokenText);
        payload.add("voice", voiceObj);
        payload.add("output_format", outFmt);

        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Content-Type", "application/json")
                .header("Cartesia-Version", "2024-06-10")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8));
        if (tts.hasApiKey()) {
            req.header("X-API-Key", tts.apiKey());
        }

        HttpResponse<byte[]> resp = httpClient.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String err = sanitize(snippet(new String(resp.body(), StandardCharsets.UTF_8)), tts.apiKey());
            SynotaOracle.LOGGER.warn("[Verity TTS] Cartesia HTTP {}: {}", resp.statusCode(), err);
            return TtsAudioResult.empty("Cartesia HTTP " + resp.statusCode());
        }

        byte[] ulaw = PcmAudioCodec.wavToUlaw16k(resp.body());
        return TtsAudioResult.ok(ulaw, spokenText);
    }

    private TtsAudioResult callOpenAiCompatTts(OracleConfig.ResolvedTts tts, String spokenText, int timeoutSec) throws Exception {
        String endpoint = tts.baseUrl().endsWith("/audio/speech")
                ? tts.baseUrl()
                : (tts.baseUrl() + "/audio/speech");

        JsonObject payload = new JsonObject();
        payload.addProperty("model", tts.model().isBlank() ? "kokoro" : tts.model());
        payload.addProperty("input", spokenText);
        payload.addProperty("voice", tts.voice().isBlank() ? "am_fenrir" : tts.voice());
        payload.addProperty("response_format", "wav");

        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8));
        if (tts.hasApiKey()) {
            req.header("Authorization", "Bearer " + tts.apiKey());
        }

        HttpResponse<byte[]> resp = httpClient.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String err = sanitize(snippet(new String(resp.body(), StandardCharsets.UTF_8)), tts.apiKey());
            SynotaOracle.LOGGER.warn("[Verity TTS] OpenAI-compat TTS ({}) HTTP {}: {}", tts.endpointHost(), resp.statusCode(), err);
            return TtsAudioResult.empty("TTS HTTP " + resp.statusCode());
        }

        byte[] ulaw = PcmAudioCodec.wavToUlaw16k(resp.body());
        return TtsAudioResult.ok(ulaw, spokenText);
    }

    private static JsonObject findGeminiInlineAudio(JsonObject root) {
        if (root == null || !root.has("candidates") || !root.get("candidates").isJsonArray()) {
            return null;
        }
        JsonArray candidates = root.getAsJsonArray("candidates");
        for (JsonElement candEl : candidates) {
            if (!candEl.isJsonObject()) continue;
            JsonObject cand = candEl.getAsJsonObject();
            if (!cand.has("content") || !cand.get("content").isJsonObject()) continue;
            JsonObject content = cand.getAsJsonObject("content");
            if (!content.has("parts") || !content.get("parts").isJsonArray()) continue;
            for (JsonElement partEl : content.getAsJsonArray("parts")) {
                if (!partEl.isJsonObject()) continue;
                JsonObject part = partEl.getAsJsonObject();
                if (part.has("inlineData") && part.get("inlineData").isJsonObject()) {
                    return part.getAsJsonObject("inlineData");
                }
                if (part.has("inline_data") && part.get("inline_data").isJsonObject()) {
                    return part.getAsJsonObject("inline_data");
                }
            }
        }
        return null;
    }

    private static String snippet(String raw) {
        if (raw == null) return "";
        String clean = raw.replace('\n', ' ').trim();
        return clean.length() > 160 ? clean.substring(0, 160) + "..." : clean;
    }

    private static String sanitize(String raw, String secret) {
        if (raw == null) return "";
        if (secret != null && !secret.isBlank()) {
            return raw.replace(secret, "[REDACTED]");
        }
        return raw;
    }
}
