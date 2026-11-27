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
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure Java 17 pluggable Text-to-Speech client supporting:
 * <ul>
 *   <li>{@code groq} — Groq Orpheus TTS ({@code https://api.groq.com/openai/v1/audio/speech}, model {@code canopylabs/orpheus-v1-english}, default voice {@code daniel})</li>
 *   <li>{@code gemini} — Gemini native TTS ({@code gemini-2.5-flash-preview-tts}, {@code gemini-3.8-flash-lite-tts}, {@code gemini-3.8-flash-tts}, {@code gemini-3.1-flash-tts}; default calm male voice {@code Charon})</li>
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
    public static final List<String> GEMINI_TTS_FALLBACK_SLUGS = List.of(
            "gemini-3.8-flash-lite-tts",
            "gemini-3.1-flash-tts",
            "gemini-3.8-flash-tts"
    );

    private final HttpClient httpClient;

    public record TtsAudioResult(
            boolean success,
            byte[] ulaw16k,
            int sampleRate,
            String spokenText,
            String modelUsed,
            long latencyMs,
            String errorDetail
    ) {
        public static TtsAudioResult ok(byte[] ulaw16k, String spokenText, String modelUsed, long latencyMs) {
            return new TtsAudioResult(true, ulaw16k, PcmAudioCodec.TARGET_SAMPLE_RATE, spokenText, modelUsed, latencyMs, "");
        }

        public static TtsAudioResult empty(String reason, long latencyMs) {
            return new TtsAudioResult(false, new byte[0], PcmAudioCodec.TARGET_SAMPLE_RATE, "", "", latencyMs, reason);
        }
    }

    public TtsHttpClient(HttpClient sharedClient) {
        this.httpClient = sharedClient;
    }

    public TtsAudioResult synthesizeBlocking(OracleConfig.ResolvedTts tts, String rawAnswer) {
        long startNs = System.nanoTime();
        if (tts == null || !tts.enabled() || "none".equals(tts.provider())) {
            return TtsAudioResult.empty("TTS is disabled", 0L);
        }
        if (tts.apiKeyRequired() && !tts.hasApiKey()) {
            String msg = "No valid TTS API key for " + tts.provider() + " (" + tts.apiKeySource()
                    + "). Run /oracle setttskey <key> or switch via /oracle setvoice gemini Charon.";
            SynotaOracle.LOGGER.warn("[Verity TTS] {}", msg);
            return TtsAudioResult.empty(msg, 0L);
        }
        if (!tts.isReadyForDirectSynthesis()) {
            String msg = "TTS provider '" + tts.provider() + "' is not configured for direct synthesis (url=" + tts.endpointHost() + ").";
            SynotaOracle.LOGGER.warn("[Verity TTS] {}", msg);
            return TtsAudioResult.empty(msg, 0L);
        }

        int maxChars = OracleConfig.SERVER.ttsMaxChars.get();
        String spokenText = PcmAudioCodec.prepareForSpeech(rawAnswer, maxChars);
        if (spokenText.isBlank()) {
            return TtsAudioResult.empty("Nothing to speak", 0L);
        }

        int timeoutSec = OracleConfig.SERVER.ttsTimeoutSeconds.get();
        SynotaOracle.LOGGER.info(
                "[Verity TTS] Synthesizing via {}/{} (model={}, host={}, chars={})",
                tts.provider(),
                tts.voice().isBlank() ? "(default)" : tts.voice(),
                tts.model(),
                tts.endpointHost(),
                spokenText.length()
        );

        try {
            TtsAudioResult res = switch (tts.provider()) {
                case "gemini" -> callGeminiTts(tts, spokenText, timeoutSec, startNs);
                case "groq" -> callGroqOrpheusTts(tts, spokenText, timeoutSec, startNs);
                case "fish" -> callFishAudioTts(tts, spokenText, timeoutSec, startNs);
                case "cartesia" -> callCartesiaTts(tts, spokenText, timeoutSec, startNs);
                case "openai" -> callOpenAiCompatTts(tts, spokenText, timeoutSec, startNs);
                default -> TtsAudioResult.empty("Unknown TTS provider: " + tts.provider(), elapsedMs(startNs));
            };
            if (res.success()) {
                double seconds = res.ulaw16k().length / (double) Math.max(8000, res.sampleRate());
                SynotaOracle.LOGGER.info(
                        "[Verity TTS] Synthesized {} bytes ({}s) via {}/{} (model={}) in {}ms",
                        res.ulaw16k().length,
                        String.format(Locale.ROOT, "%.1f", seconds),
                        tts.provider(),
                        tts.voice().isBlank() ? "(default)" : tts.voice(),
                        res.modelUsed(),
                        res.latencyMs()
                );
            }
            return res;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return TtsAudioResult.empty("TTS interrupted", elapsedMs(startNs));
        } catch (Exception ex) {
            long ms = elapsedMs(startNs);
            String safe = sanitize(ex.getClass().getSimpleName() + ": " + ex.getMessage(), tts.apiKey());
            SynotaOracle.LOGGER.warn("[Verity TTS] Synthesis via {} ({}) failed after {}ms: {}", tts.provider(), tts.endpointHost(), ms, safe);
            return TtsAudioResult.empty(safe, ms);
        }
    }

    private TtsAudioResult callGeminiTts(OracleConfig.ResolvedTts tts, String spokenText, int timeoutSec, long startNs) throws Exception {
        String primaryModel = tts.model().isBlank() ? "gemini-2.5-flash-preview-tts" : tts.model().trim();
        List<String> candidates = new ArrayList<>();
        candidates.add(primaryModel);
        // If using default preview model and Google returns 404 on newer API keys, seamlessly try modern Gemini 3.x TTS slugs
        if (primaryModel.equalsIgnoreCase("gemini-2.5-flash-preview-tts")) {
            for (String fb : GEMINI_TTS_FALLBACK_SLUGS) {
                if (!fb.equalsIgnoreCase(primaryModel)) {
                    candidates.add(fb);
                }
            }
        }

        String lastErr = "";
        for (int idx = 0; idx < candidates.size(); idx++) {
            String modelSlug = candidates.get(idx);
            TtsAudioResult attempt = callSingleGeminiTtsModel(tts, modelSlug, spokenText, timeoutSec, startNs);
            if (attempt.success()) {
                if (idx > 0) {
                    SynotaOracle.LOGGER.info("[Verity TTS] Gemini fallback TTS model '{}' succeeded (consider /oracle setttsmodel {}).", modelSlug, modelSlug);
                }
                return attempt;
            }
            lastErr = attempt.errorDetail();
            // Only retry fallback models on HTTP 404 (not found / retired model)
            if (!lastErr.contains("HTTP 404")) {
                return attempt;
            }
        }
        return TtsAudioResult.empty(
                lastErr + " — try /oracle setttsmodel gemini-3.8-flash-lite-tts (or gemini-3.8-flash-tts / gemini-3.1-flash-tts)",
                elapsedMs(startNs)
        );
    }

    private TtsAudioResult callSingleGeminiTtsModel(
            OracleConfig.ResolvedTts tts,
            String modelSlug,
            String spokenText,
            int timeoutSec,
            long startNs
    ) throws Exception {
        String base = tts.baseUrl().endsWith("/models")
                ? tts.baseUrl()
                : (tts.baseUrl() + "/models");
        String endpoint = base + "/" + modelSlug + ":generateContent";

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
        long ms = elapsedMs(startNs);
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String err = extractErrorSnippet(resp.body(), tts.apiKey());
            SynotaOracle.LOGGER.warn("[Verity TTS] Gemini TTS ({}) HTTP {}: {}", modelSlug, resp.statusCode(), err);
            if (resp.statusCode() == 400 && err.toLowerCase(Locale.ROOT).contains("api key")) {
                return TtsAudioResult.empty("Gemini TTS HTTP 400 (API key invalid) — run /oracle clearttskey to reuse your Gemini key.", ms);
            }
            return TtsAudioResult.empty("Gemini TTS (" + modelSlug + ") HTTP " + resp.statusCode() + ": " + err, ms);
        }

        JsonObject root = JsonParser.parseString(resp.body()).getAsJsonObject();
        JsonObject inline = findGeminiInlineAudio(root);
        if (inline == null || !inline.has("data")) {
            return TtsAudioResult.empty("Gemini TTS (" + modelSlug + ") returned no inline audio data", ms);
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
        return TtsAudioResult.ok(ulaw, spokenText, modelSlug, ms);
    }

    private TtsAudioResult callGroqOrpheusTts(OracleConfig.ResolvedTts tts, String spokenText, int timeoutSec, long startNs) throws Exception {
        String endpoint = tts.baseUrl().endsWith("/audio/speech")
                ? tts.baseUrl()
                : (tts.baseUrl() + "/audio/speech");
        String modelSlug = tts.model().isBlank() ? "canopylabs/orpheus-v1-english" : tts.model().trim();
        String chosenVoice = tts.voice().isBlank() ? "daniel" : tts.voice().trim().toLowerCase(Locale.ROOT);
        if (!GROQ_ORPHEUS_VOICES.contains(chosenVoice)) {
            chosenVoice = "daniel";
        }

        JsonObject payload = new JsonObject();
        payload.addProperty("model", modelSlug);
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
        long ms = elapsedMs(startNs);
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String rawBody = new String(resp.body(), StandardCharsets.UTF_8);
            String err = extractErrorSnippet(rawBody, tts.apiKey());
            String low = err.toLowerCase(Locale.ROOT);
            SynotaOracle.LOGGER.warn("[Verity TTS] Groq Orpheus HTTP {}: {}", resp.statusCode(), err);

            if (low.contains("terms") || low.contains("model_terms_required")) {
                return TtsAudioResult.empty(
                        "Groq Orpheus HTTP " + resp.statusCode()
                                + " — accept Orpheus model terms at https://console.groq.com/playground?model=canopylabs/orpheus-v1-english, or switch via /oracle setvoice gemini Charon",
                        ms
                );
            }
            if (resp.statusCode() == 401 || resp.statusCode() == 403) {
                return TtsAudioResult.empty(
                        "Groq Orpheus HTTP " + resp.statusCode() + " (invalid Groq API key) — run /oracle setttskey <gsk_...> or /oracle setvoice gemini Charon",
                        ms
                );
            }
            if (resp.statusCode() == 429) {
                return TtsAudioResult.empty(
                        "Groq Orpheus HTTP 429 (rate/daily cap reached) — wait a moment or switch via /oracle setvoice gemini Charon",
                        ms
                );
            }
            return TtsAudioResult.empty("Groq Orpheus HTTP " + resp.statusCode() + ": " + err, ms);
        }

        byte[] ulaw = PcmAudioCodec.wavToUlaw16k(resp.body());
        return TtsAudioResult.ok(ulaw, spokenText, modelSlug, ms);
    }

    private TtsAudioResult callFishAudioTts(OracleConfig.ResolvedTts tts, String spokenText, int timeoutSec, long startNs) throws Exception {
        String endpoint = tts.baseUrl().endsWith("/tts") ? tts.baseUrl() : (tts.baseUrl() + "/tts");
        String modelSlug = tts.model().isBlank() ? "s1" : tts.model().trim();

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
        if (!modelSlug.isBlank()) {
            req.header("model", modelSlug);
        }
        if (tts.hasApiKey()) {
            req.header("Authorization", "Bearer " + tts.apiKey());
        }

        HttpResponse<byte[]> resp = httpClient.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
        long ms = elapsedMs(startNs);
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String err = extractErrorSnippet(new String(resp.body(), StandardCharsets.UTF_8), tts.apiKey());
            SynotaOracle.LOGGER.warn("[Verity TTS] Fish Audio HTTP {}: {}", resp.statusCode(), err);
            return TtsAudioResult.empty("Fish Audio HTTP " + resp.statusCode() + ": " + err, ms);
        }

        byte[] ulaw = PcmAudioCodec.wavToUlaw16k(resp.body());
        return TtsAudioResult.ok(ulaw, spokenText, modelSlug, ms);
    }

    private TtsAudioResult callCartesiaTts(OracleConfig.ResolvedTts tts, String spokenText, int timeoutSec, long startNs) throws Exception {
        String endpoint = tts.baseUrl().endsWith("/bytes") ? tts.baseUrl() : (tts.baseUrl() + "/tts/bytes");
        String modelSlug = tts.model().isBlank() ? "sonic-3.5" : tts.model().trim();

        JsonObject voiceObj = new JsonObject();
        voiceObj.addProperty("mode", "id");
        voiceObj.addProperty("id", tts.voice());

        JsonObject outFmt = new JsonObject();
        outFmt.addProperty("container", "wav");
        outFmt.addProperty("encoding", "pcm_s16le");
        outFmt.addProperty("sample_rate", PcmAudioCodec.TARGET_SAMPLE_RATE);

        JsonObject payload = new JsonObject();
        payload.addProperty("model_id", modelSlug);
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
        long ms = elapsedMs(startNs);
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String err = extractErrorSnippet(new String(resp.body(), StandardCharsets.UTF_8), tts.apiKey());
            SynotaOracle.LOGGER.warn("[Verity TTS] Cartesia HTTP {}: {}", resp.statusCode(), err);
            return TtsAudioResult.empty("Cartesia HTTP " + resp.statusCode() + ": " + err, ms);
        }

        byte[] ulaw = PcmAudioCodec.wavToUlaw16k(resp.body());
        return TtsAudioResult.ok(ulaw, spokenText, modelSlug, ms);
    }

    private TtsAudioResult callOpenAiCompatTts(OracleConfig.ResolvedTts tts, String spokenText, int timeoutSec, long startNs) throws Exception {
        String endpoint = tts.baseUrl().endsWith("/audio/speech")
                ? tts.baseUrl()
                : (tts.baseUrl() + "/audio/speech");
        String modelSlug = tts.model().isBlank() ? "kokoro" : tts.model().trim();

        JsonObject payload = new JsonObject();
        payload.addProperty("model", modelSlug);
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
        long ms = elapsedMs(startNs);
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String err = extractErrorSnippet(new String(resp.body(), StandardCharsets.UTF_8), tts.apiKey());
            SynotaOracle.LOGGER.warn("[Verity TTS] OpenAI-compat TTS ({}) HTTP {}: {}", tts.endpointHost(), resp.statusCode(), err);
            return TtsAudioResult.empty("TTS (" + tts.endpointHost() + ") HTTP " + resp.statusCode() + ": " + err, ms);
        }

        byte[] ulaw = PcmAudioCodec.wavToUlaw16k(resp.body());
        return TtsAudioResult.ok(ulaw, spokenText, modelSlug, ms);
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

    private static String extractErrorSnippet(String body, String secret) {
        if (body == null || body.isBlank()) {
            return "empty error response";
        }
        try {
            JsonElement el = JsonParser.parseString(body);
            if (el.isJsonObject()) {
                JsonObject obj = el.getAsJsonObject();
                if (obj.has("error")) {
                    JsonElement err = obj.get("error");
                    if (err.isJsonObject() && err.getAsJsonObject().has("message")) {
                        String msg = err.getAsJsonObject().get("message").getAsString();
                        String code = err.getAsJsonObject().has("code") && err.getAsJsonObject().get("code").isJsonPrimitive()
                                ? err.getAsJsonObject().get("code").getAsString()
                                : "";
                        String combined = code.isBlank() ? msg : (code + ": " + msg);
                        return sanitize(snippet(combined), secret);
                    }
                    if (err.isJsonPrimitive()) {
                        return sanitize(snippet(err.getAsString()), secret);
                    }
                }
                if (obj.has("detail") && obj.get("detail").isJsonPrimitive()) {
                    return sanitize(snippet(obj.get("detail").getAsString()), secret);
                }
            }
        } catch (Exception ignored) {
        }
        return sanitize(snippet(body), secret);
    }

    private static String snippet(String raw) {
        if (raw == null) return "";
        String clean = raw.replace('\r', ' ').replace('\n', ' ').trim();
        return clean.length() > 240 ? clean.substring(0, 240) + "..." : clean;
    }

    private static String sanitize(String raw, String secret) {
        if (raw == null) return "";
        if (secret != null && !secret.isBlank()) {
            return raw.replace(secret, "[REDACTED]");
        }
        return raw;
    }

    private static long elapsedMs(long startNs) {
        return Math.max(0L, (System.nanoTime() - startNs) / 1_000_000L);
    }
}
