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
import com.synota.oracle.context.WorldContextSnapshot;
import com.synota.oracle.memory.ConversationMemory;
import com.synota.oracle.prompt.OracleSystemPrompt;
import com.synota.oracle.prompt.VerityReplyParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 100% asynchronous HTTP client powered by Java 17's built-in {@link HttpClient}.
 *
 * <p>NEVER runs on the Minecraft server tick thread. Supports both:
 * <ul>
 *   <li>Direct OpenAI-compatible {@code /chat/completions} endpoints + optional direct {@link TtsHttpClient} synthesis</li>
 *   <li>Proxmox RAG sidecar {@code POST <sidecarUrl>/v1/ask} (including optional sidecar-synthesized Verity voice audio)</li>
 * </ul>
 */
public final class OracleHttpClient {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final int MAX_API_ERROR_CHARS = 260;

    private final HttpClient httpClient;
    private final TtsHttpClient ttsClient;
    private volatile ExecutorService executor;

    public record ModelListResult(
            boolean success,
            List<String> models,
            int totalReturned,
            String endpointHost,
            String errorMessage,
            long latencyMs
    ) {
        public static ModelListResult ok(List<String> models, int totalReturned, String endpointHost, long latencyMs) {
            return new ModelListResult(true, List.copyOf(models), totalReturned, endpointHost, "", latencyMs);
        }

        public static ModelListResult fail(String endpointHost, String errorMessage, long latencyMs) {
            return new ModelListResult(false, List.of(), 0, endpointHost, errorMessage, latencyMs);
        }
    }

    public record OracleResponse(
            boolean success,
            String answer,
            String spokenText,
            String expression,
            List<VerityReplyParser.CompanionAction> actions,
            String errorMessage,
            String ttsError,
            String modelUsed,
            List<String> sources,
            long latencyMs,
            boolean refundCooldown,
            byte[] audioUlaw16k,
            int audioSampleRate
    ) {
        public boolean hasAudio() {
            return audioUlaw16k != null && audioUlaw16k.length > 0;
        }

        public static OracleResponse ok(
                String answer,
                String spokenText,
                String expression,
                List<VerityReplyParser.CompanionAction> actions,
                String modelUsed,
                List<String> sources,
                long latencyMs,
                byte[] audioUlaw16k,
                int audioSampleRate
        ) {
            return ok(answer, spokenText, expression, actions, modelUsed, sources, latencyMs, audioUlaw16k, audioSampleRate, "");
        }

        public static OracleResponse ok(
                String answer,
                String spokenText,
                String expression,
                List<VerityReplyParser.CompanionAction> actions,
                String modelUsed,
                List<String> sources,
                long latencyMs,
                byte[] audioUlaw16k,
                int audioSampleRate,
                String ttsError
        ) {
            return new OracleResponse(
                    true,
                    answer,
                    spokenText != null ? spokenText : "",
                    (expression == null || expression.isBlank()) ? "happy" : expression,
                    actions != null ? List.copyOf(actions) : List.of(),
                    "",
                    ttsError != null ? ttsError : "",
                    modelUsed,
                    sources,
                    latencyMs,
                    false,
                    audioUlaw16k != null ? audioUlaw16k : new byte[0],
                    audioSampleRate > 0 ? audioSampleRate : PcmAudioCodec.TARGET_SAMPLE_RATE
            );
        }

        public static OracleResponse fail(String errorMessage, long latencyMs, boolean refundCooldown) {
            return new OracleResponse(
                    false, "", "", "happy", List.of(), errorMessage, "", "", List.of(),
                    latencyMs, refundCooldown, new byte[0], PcmAudioCodec.TARGET_SAMPLE_RATE
            );
        }
    }

    public record AudioOracleResponse(String transcript, OracleResponse response) {
        public static AudioOracleResponse fail(String errorMessage, long latencyMs, boolean refundCooldown) {
            return new AudioOracleResponse("", OracleResponse.fail(errorMessage, latencyMs, refundCooldown));
        }
    }

    public OracleHttpClient() {
        // Force HTTP/1.1 so Java 17's HttpClient never sends cleartext HTTP/2 (h2c) Upgrade headers
        // to plain-HTTP sidecars (FastAPI/uvicorn rejects h2c upgrades and drops the POST body -> HTTP 422).
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.ttsClient = new TtsHttpClient(this.httpClient);
        this.executor = createExecutor(4);
    }

    public CompletableFuture<OracleResponse> askAsync(
            OracleConfig.ResolvedBackend backend,
            OracleConfig.ResolvedTts tts,
            boolean clientCanPlayAudio,
            String question,
            WorldContextSnapshot snapshot,
            List<ConversationMemory.Turn> history
    ) {
        ExecutorService pool = ensureExecutor();
        int timeoutSec = OracleConfig.SERVER.requestTimeoutSeconds.get();
        int maxTokens = OracleConfig.SERVER.maxOutputTokens.get();
        double temperature = OracleConfig.SERVER.temperature.get();
        String systemPrompt = OracleSystemPrompt.build(snapshot);
        boolean wantAudio = clientCanPlayAudio && OracleConfig.SERVER.ttsEnabled.get();

        return CompletableFuture.supplyAsync(() -> {
            long startNs = System.nanoTime();
            try {
                if (backend.mode() == OracleConfig.BackendMode.SIDECAR) {
                    OracleResponse sidecarResp = sendSidecarRequest(
                            backend, question, snapshot, history, maxTokens, temperature, timeoutSec, wantAudio, startNs
                    );
                    if (sidecarResp.success() && wantAudio && !sidecarResp.hasAudio() && tts != null && tts.enabled() && !"none".equals(tts.provider())) {
                        if (tts.isReadyForDirectSynthesis()) {
                            TtsHttpClient.TtsAudioResult synth = ttsClient.synthesizeBlocking(tts, sidecarResp.answer());
                            if (synth.success()) {
                                return OracleResponse.ok(
                                        sidecarResp.answer(),
                                        synth.spokenText(),
                                        sidecarResp.expression(),
                                        sidecarResp.actions(),
                                        sidecarResp.modelUsed(),
                                        sidecarResp.sources(),
                                        elapsedMs(startNs),
                                        synth.ulaw16k(),
                                        synth.sampleRate()
                                );
                            }
                            return OracleResponse.ok(
                                    sidecarResp.answer(),
                                    sidecarResp.spokenText(),
                                    sidecarResp.expression(),
                                    sidecarResp.actions(),
                                    sidecarResp.modelUsed(),
                                    sidecarResp.sources(),
                                    elapsedMs(startNs),
                                    new byte[0],
                                    PcmAudioCodec.TARGET_SAMPLE_RATE,
                                    synth.errorDetail()
                            );
                        }
                    }
                    return sidecarResp;
                }

                OracleResponse directResp = sendDirectOpenAiRequest(
                        backend, systemPrompt, question, snapshot, history, maxTokens, temperature, timeoutSec, startNs
                );
                if (directResp.success() && wantAudio && tts != null && tts.enabled() && !"none".equals(tts.provider())) {
                    if (tts.isReadyForDirectSynthesis()) {
                        TtsHttpClient.TtsAudioResult synth = ttsClient.synthesizeBlocking(tts, directResp.answer());
                        if (synth.success()) {
                            return OracleResponse.ok(
                                    directResp.answer(),
                                    synth.spokenText(),
                                    directResp.expression(),
                                    directResp.actions(),
                                    directResp.modelUsed(),
                                    directResp.sources(),
                                    elapsedMs(startNs),
                                    synth.ulaw16k(),
                                    synth.sampleRate()
                            );
                        }
                        return OracleResponse.ok(
                                directResp.answer(),
                                directResp.spokenText(),
                                directResp.expression(),
                                directResp.actions(),
                                directResp.modelUsed(),
                                directResp.sources(),
                                elapsedMs(startNs),
                                new byte[0],
                                PcmAudioCodec.TARGET_SAMPLE_RATE,
                                synth.errorDetail()
                        );
                    }
                    String missingReason = tts.apiKeyRequired() && !tts.hasApiKey()
                            ? tts.provider() + "/" + tts.voice() + " needs a TTS key (" + tts.apiKeySource()
                                    + ") — run /oracle setttskey <key> or /oracle setvoice gemini Charon"
                            : "TTS provider '" + tts.provider() + "' is not ready (host=" + tts.endpointHost() + ")";
                    return OracleResponse.ok(
                            directResp.answer(),
                            directResp.spokenText(),
                            directResp.expression(),
                            directResp.actions(),
                            directResp.modelUsed(),
                            directResp.sources(),
                            elapsedMs(startNs),
                            new byte[0],
                            PcmAudioCodec.TARGET_SAMPLE_RATE,
                            missingReason
                    );
                }
                return directResp;
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return OracleResponse.fail("Verity's request was interrupted.", elapsedMs(startNs), true);
            } catch (Exception ex) {
                long ms = elapsedMs(startNs);
                String safeDetail = sanitizeErrorMessage(ex.getClass().getSimpleName() + ": " + ex.getMessage(), backend.apiKey());
                SynotaOracle.LOGGER.warn("[Verity] Request to {} failed after {}ms: {}", backend.endpointHost(), ms, safeDetail);
                return OracleResponse.fail(friendlyNetworkError(ex, backend), ms, true);
            }
        }, pool);
    }

    /**
     * Runs a Push-to-Talk voice query asynchronously:
     * <ul>
     *   <li>In SIDECAR mode: posts 16 kHz WAV + live {@link WorldContextSnapshot} to {@code POST <sidecarUrl>/v1/ask-audio} over HTTP/1.1.</li>
     *   <li>In DIRECT Gemini mode: transcribes natively via Gemini multimodal {@code generateContent} and then runs the normal chat + TTS pipeline.</li>
     * </ul>
     */
    public CompletableFuture<AudioOracleResponse> askAudioAsync(
            OracleConfig.ResolvedBackend backend,
            OracleConfig.ResolvedTts tts,
            boolean clientCanPlayAudio,
            byte[] wav16kBytes,
            WorldContextSnapshot snapshot,
            List<ConversationMemory.Turn> history
    ) {
        ExecutorService pool = ensureExecutor();
        int timeoutSec = OracleConfig.SERVER.requestTimeoutSeconds.get();
        int maxTokens = OracleConfig.SERVER.maxOutputTokens.get();
        double temperature = OracleConfig.SERVER.temperature.get();
        String systemPrompt = OracleSystemPrompt.build(snapshot);
        boolean wantAudio = clientCanPlayAudio && OracleConfig.SERVER.ttsEnabled.get();

        return CompletableFuture.supplyAsync(() -> {
            long startNs = System.nanoTime();
            try {
                if (backend.mode() == OracleConfig.BackendMode.SIDECAR) {
                    AudioOracleResponse sidecarResp = sendSidecarAudioRequest(
                            backend, wav16kBytes, snapshot, history, maxTokens, temperature, timeoutSec, wantAudio, startNs
                    );
                    OracleResponse inner = sidecarResp.response();
                    if (inner.success() && wantAudio && !inner.hasAudio() && tts != null && tts.enabled() && !"none".equals(tts.provider())) {
                        if (tts.isReadyForDirectSynthesis()) {
                            TtsHttpClient.TtsAudioResult synth = ttsClient.synthesizeBlocking(tts, inner.answer());
                            if (synth.success()) {
                                return new AudioOracleResponse(
                                        sidecarResp.transcript(),
                                        OracleResponse.ok(
                                                inner.answer(),
                                                synth.spokenText(),
                                                inner.expression(),
                                                inner.actions(),
                                                inner.modelUsed(),
                                                inner.sources(),
                                                elapsedMs(startNs),
                                                synth.ulaw16k(),
                                                synth.sampleRate()
                                        )
                                );
                            }
                            return new AudioOracleResponse(
                                    sidecarResp.transcript(),
                                    OracleResponse.ok(
                                            inner.answer(),
                                            inner.spokenText(),
                                            inner.expression(),
                                            inner.actions(),
                                            inner.modelUsed(),
                                            inner.sources(),
                                            elapsedMs(startNs),
                                            new byte[0],
                                            PcmAudioCodec.TARGET_SAMPLE_RATE,
                                            synth.errorDetail()
                                    )
                            );
                        }
                    }
                    return sidecarResp;
                }

                // Direct mode: support native Gemini multimodal STT when using Google Gemini API
                if (backend.baseUrl() == null || !backend.baseUrl().toLowerCase(Locale.ROOT).contains("generativelanguage.googleapis.com")) {
                    return AudioOracleResponse.fail(
                            "Push-to-Talk voice queries require either the Verity RAG sidecar (SYNOTA_ORACLE_SIDECAR_URL with STT_ENABLED=true) or a Gemini API key.",
                            elapsedMs(startNs),
                            true
                    );
                }

                String transcript = transcribeDirectGeminiBlocking(backend, wav16kBytes, timeoutSec);
                if (transcript.isBlank()) {
                    return AudioOracleResponse.fail(
                            "Didn't catch a clear question — hold the Talk to Verity key while speaking clearly into your mic.",
                            elapsedMs(startNs),
                            true
                    );
                }

                OracleResponse directResp = sendDirectOpenAiRequest(
                        backend, systemPrompt, transcript, snapshot, history, maxTokens, temperature, timeoutSec, startNs
                );
                if (directResp.success() && wantAudio && tts != null && tts.enabled() && !"none".equals(tts.provider())
                        && tts.isReadyForDirectSynthesis()) {
                    TtsHttpClient.TtsAudioResult synth = ttsClient.synthesizeBlocking(tts, directResp.answer());
                    if (synth.success()) {
                        return new AudioOracleResponse(
                                transcript,
                                OracleResponse.ok(
                                        directResp.answer(),
                                        synth.spokenText(),
                                        directResp.expression(),
                                        directResp.actions(),
                                        directResp.modelUsed(),
                                        directResp.sources(),
                                        elapsedMs(startNs),
                                        synth.ulaw16k(),
                                        synth.sampleRate()
                                )
                        );
                    }
                    return new AudioOracleResponse(
                            transcript,
                            OracleResponse.ok(
                                    directResp.answer(),
                                    directResp.spokenText(),
                                    directResp.expression(),
                                    directResp.actions(),
                                    directResp.modelUsed(),
                                    directResp.sources(),
                                    elapsedMs(startNs),
                                    new byte[0],
                                    PcmAudioCodec.TARGET_SAMPLE_RATE,
                                    synth.errorDetail()
                            )
                    );
                }
                return new AudioOracleResponse(transcript, directResp);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return AudioOracleResponse.fail("Verity's voice query was interrupted.", elapsedMs(startNs), true);
            } catch (Exception ex) {
                long ms = elapsedMs(startNs);
                String safeDetail = sanitizeErrorMessage(ex.getClass().getSimpleName() + ": " + ex.getMessage(), backend.apiKey());
                SynotaOracle.LOGGER.warn("[Verity PTT] Voice request to {} failed after {}ms: {}", backend.endpointHost(), ms, safeDetail);
                return AudioOracleResponse.fail(friendlyNetworkError(ex, backend), ms, true);
            }
        }, pool);
    }

    /**
     * Runs a quick 1-sentence direct TTS synthesis check on the background pool for {@code /oracle testvoice}.
     */
    public CompletableFuture<TtsHttpClient.TtsAudioResult> testVoiceAsync(OracleConfig.ResolvedTts tts, String testPhrase) {
        ExecutorService pool = ensureExecutor();
        return CompletableFuture.supplyAsync(() -> ttsClient.synthesizeBlocking(tts, testPhrase), pool);
    }

    /**
     * Asynchronously queries {@code GET <baseUrl>/models} with Bearer auth so OPs can inspect live
     * available chat model slugs directly from chat via {@code /oracle models}.
     */
    public CompletableFuture<ModelListResult> listModelsAsync(OracleConfig.ResolvedBackend backend) {
        ExecutorService pool = ensureExecutor();
        int timeoutSec = Math.min(30, Math.max(15, OracleConfig.SERVER.requestTimeoutSeconds.get()));

        return CompletableFuture.supplyAsync(() -> {
            long startNs = System.nanoTime();
            String endpoint = buildModelsUrl(backend.baseUrl());
            String host = extractSafeHostForUrl(endpoint, backend.endpointHost());
            try {
                URI uri = URI.create(endpoint);
                HttpRequest.Builder reqBuilder = HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(timeoutSec))
                        .header("Accept", "application/json")
                        .header("User-Agent", "SynotaVerityOracle/2.0.0 (Minecraft NeoForge 1.21.1)")
                        .GET();
                if (backend.hasApiKey()) {
                    reqBuilder.header("Authorization", "Bearer " + backend.apiKey());
                }

                HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                long ms = elapsedMs(startNs);

                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    String apiErr = extractApiError(response.body(), backend.apiKey());
                    SynotaOracle.LOGGER.warn("[Verity] GET /models HTTP {} from {} ({}ms): {}",
                            response.statusCode(), host, ms, apiErr);
                    return ModelListResult.fail(host, friendlyHttpError(response.statusCode(), apiErr, backend), ms);
                }

                List<String> rawModels = parseModelSlugs(response.body());
                List<String> chatModels = filterAndSortChatModels(rawModels);
                return ModelListResult.ok(chatModels, rawModels.size(), host, ms);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return ModelListResult.fail(host, "Model lookup was interrupted.", elapsedMs(startNs));
            } catch (Exception ex) {
                long ms = elapsedMs(startNs);
                String safeDetail = sanitizeErrorMessage(ex.getClass().getSimpleName() + ": " + ex.getMessage(), backend.apiKey());
                SynotaOracle.LOGGER.warn("[Verity] GET /models to {} failed after {}ms: {}", host, ms, safeDetail);
                return ModelListResult.fail(host, friendlyNetworkError(ex, backend), ms);
            }
        }, pool);
    }

    private OracleResponse sendDirectOpenAiRequest(
            OracleConfig.ResolvedBackend backend,
            String systemPrompt,
            String question,
            WorldContextSnapshot snapshot,
            List<ConversationMemory.Turn> history,
            int maxTokens,
            double temperature,
            int timeoutSec,
            long startNs
    ) throws Exception {
        String endpoint = buildChatCompletionsUrl(backend.baseUrl());
        URI uri = URI.create(endpoint);

        JsonObject payload = new JsonObject();
        payload.addProperty("model", backend.model());
        payload.addProperty("temperature", temperature);
        payload.addProperty("max_tokens", maxTokens);

        JsonArray messages = new JsonArray();
        messages.add(chatMessage("system", systemPrompt));
        for (ConversationMemory.Turn turn : history) {
            messages.add(chatMessage(turn.role(), turn.content()));
        }

        StringBuilder userContent = new StringBuilder();
        userContent.append("PLAYER QUESTION:\n").append(question.trim()).append("\n\n");
        userContent.append("LIVE_WORLD_CONTEXT_JSON:\n").append(GSON.toJson(snapshot.toJson()));
        messages.add(chatMessage("user", userContent.toString()));

        payload.add("messages", messages);

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("User-Agent", "SynotaVerityOracle/2.0.0 (Minecraft NeoForge 1.21.1)")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8));

        if (backend.hasApiKey()) {
            reqBuilder.header("Authorization", "Bearer " + backend.apiKey());
        }

        HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        long ms = elapsedMs(startNs);

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String apiErr = extractApiError(response.body(), backend.apiKey());
            SynotaOracle.LOGGER.warn("[Verity] HTTP {} from {} ({}ms): {}",
                    response.statusCode(), backend.endpointHost(), ms, apiErr);
            return OracleResponse.fail(friendlyHttpError(response.statusCode(), apiErr, backend), ms, response.statusCode() >= 500 || response.statusCode() == 429);
        }

        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
        String modelUsed = root.has("model") && root.get("model").isJsonPrimitive()
                ? root.get("model").getAsString()
                : backend.model();

        String content = extractOpenAiContent(root);
        if (content == null || content.isBlank()) {
            String finishReason = extractFinishReason(root);
            if ("length".equalsIgnoreCase(finishReason)) {
                return OracleResponse.fail("The AI hit its maxOutputTokens limit before finishing a reply. Raise maxOutputTokens in synota_oracle-server.toml.", ms, true);
            }
            return OracleResponse.fail("The AI backend returned an empty reply.", ms, true);
        }

        VerityReplyParser.ParsedReply parsed = VerityReplyParser.parse(content);
        String cleanAnswer = parsed.cleanText().isBlank() ? content.trim() : parsed.cleanText();
        String spoken = PcmAudioCodec.prepareForSpeech(cleanAnswer, OracleConfig.SERVER.ttsMaxChars.get());
        return OracleResponse.ok(
                cleanAnswer,
                spoken,
                parsed.expression(),
                parsed.actions(),
                modelUsed,
                List.of(),
                ms,
                new byte[0],
                PcmAudioCodec.TARGET_SAMPLE_RATE
        );
    }

    private OracleResponse sendSidecarRequest(
            OracleConfig.ResolvedBackend backend,
            String question,
            WorldContextSnapshot snapshot,
            List<ConversationMemory.Turn> history,
            int maxTokens,
            double temperature,
            int timeoutSec,
            boolean includeAudio,
            long startNs
    ) throws Exception {
        String endpoint = buildSidecarAskUrl(backend.sidecarUrl());
        URI uri = URI.create(endpoint);

        JsonObject payload = new JsonObject();
        payload.addProperty("player", snapshot.player().username());
        payload.addProperty("question", question.trim());
        payload.add("world_context", snapshot.toJson());
        payload.addProperty("model", backend.model());
        payload.addProperty("max_tokens", maxTokens);
        payload.addProperty("temperature", temperature);
        payload.addProperty("include_audio", includeAudio);
        payload.addProperty("personality_mode", OracleConfig.resolvePersonalityMode());
        payload.addProperty("admin_mode", snapshot.isAdminAuthorized());

        JsonArray histArr = new JsonArray();
        for (ConversationMemory.Turn turn : history) {
            histArr.add(chatMessage(turn.role(), turn.content()));
        }
        payload.add("history", histArr);

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder(uri)
                .version(HttpClient.Version.HTTP_1_1)
                .timeout(Duration.ofSeconds(Math.max(timeoutSec, 45)))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("User-Agent", "SynotaVerityOracle/2.0.0 (Minecraft NeoForge 1.21.1)")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8));

        if (backend.hasApiKey()) {
            reqBuilder.header("Authorization", "Bearer " + backend.apiKey());
        }

        HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        long ms = elapsedMs(startNs);

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String apiErr = extractApiError(response.body(), backend.apiKey());
            SynotaOracle.LOGGER.warn("[Verity] Sidecar HTTP {} from {} ({}ms): {}",
                    response.statusCode(), backend.endpointHost(), ms, apiErr);
            return OracleResponse.fail(friendlyHttpError(response.statusCode(), apiErr, backend), ms, true);
        }

        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
        String answer = root.has("answer") && root.get("answer").isJsonPrimitive()
                ? root.get("answer").getAsString()
                : extractOpenAiContent(root);
        if (answer == null || answer.isBlank()) {
            return OracleResponse.fail("The sidecar returned an empty answer.", ms, true);
        }

        VerityReplyParser.ParsedReply parsed = VerityReplyParser.parse(answer);
        String cleanAnswer = parsed.cleanText().isBlank() ? answer.trim() : parsed.cleanText();

        String expression = root.has("expression") && root.get("expression").isJsonPrimitive()
                ? root.get("expression").getAsString()
                : parsed.expression();

        List<VerityReplyParser.CompanionAction> actions = new ArrayList<>(parsed.actions());
        if (root.has("actions") && root.get("actions").isJsonArray()) {
            for (JsonElement elem : root.getAsJsonArray("actions")) {
                if (elem.isJsonPrimitive()) {
                    VerityReplyParser.CompanionAction act = VerityReplyParser.parseSingleAction(elem.getAsString());
                    if (act != null && !actions.contains(act)) {
                        actions.add(act);
                    }
                }
            }
        }

        String spokenText = root.has("spoken_text") && root.get("spoken_text").isJsonPrimitive()
                ? root.get("spoken_text").getAsString()
                : PcmAudioCodec.prepareForSpeech(cleanAnswer, OracleConfig.SERVER.ttsMaxChars.get());

        String modelUsed = root.has("model") && root.get("model").isJsonPrimitive()
                ? root.get("model").getAsString()
                : backend.model();

        List<String> sources = new ArrayList<>();
        if (root.has("sources") && root.get("sources").isJsonArray()) {
            for (JsonElement elem : root.getAsJsonArray("sources")) {
                if (elem.isJsonPrimitive()) {
                    sources.add(elem.getAsString());
                }
            }
        }

        byte[] ulawAudio = new byte[0];
        int sampleRate = PcmAudioCodec.TARGET_SAMPLE_RATE;
        if (includeAudio && root.has("audio_b64") && root.get("audio_b64").isJsonPrimitive()) {
            try {
                byte[] decoded = Base64.getDecoder().decode(root.get("audio_b64").getAsString());
                String encoding = root.has("audio_encoding") && root.get("audio_encoding").isJsonPrimitive()
                        ? root.get("audio_encoding").getAsString()
                        : "ulaw";
                int srcRate = root.has("audio_sample_rate") && root.get("audio_sample_rate").isJsonPrimitive()
                        ? root.get("audio_sample_rate").getAsInt()
                        : PcmAudioCodec.TARGET_SAMPLE_RATE;
                if ("ulaw".equalsIgnoreCase(encoding)) {
                    ulawAudio = decoded;
                    sampleRate = srcRate;
                } else if ("wav".equalsIgnoreCase(encoding)) {
                    ulawAudio = PcmAudioCodec.wavToUlaw16k(decoded);
                    sampleRate = PcmAudioCodec.TARGET_SAMPLE_RATE;
                } else if ("pcm_s16le".equalsIgnoreCase(encoding)) {
                    ulawAudio = PcmAudioCodec.rawPcm16LeToUlaw16k(decoded, srcRate);
                    sampleRate = PcmAudioCodec.TARGET_SAMPLE_RATE;
                }
            } catch (Exception ex) {
                SynotaOracle.LOGGER.warn("[Verity] Failed decoding sidecar audio payload: {}", ex.getMessage());
            }
        }

        return OracleResponse.ok(cleanAnswer, spokenText, expression, actions, modelUsed, List.copyOf(sources), ms, ulawAudio, sampleRate);
    }

    private AudioOracleResponse sendSidecarAudioRequest(
            OracleConfig.ResolvedBackend backend,
            byte[] wav16kBytes,
            WorldContextSnapshot snapshot,
            List<ConversationMemory.Turn> history,
            int maxTokens,
            double temperature,
            int timeoutSec,
            boolean includeAudio,
            long startNs
    ) throws Exception {
        String endpoint = buildSidecarAskAudioUrl(backend.sidecarUrl());
        URI uri = URI.create(endpoint);

        JsonObject payload = new JsonObject();
        payload.addProperty("player", snapshot.player().username());
        payload.addProperty("audio_b64", Base64.getEncoder().encodeToString(wav16kBytes));
        payload.addProperty("audio_format", "wav");
        payload.add("world_context", snapshot.toJson());
        payload.addProperty("model", backend.model());
        payload.addProperty("max_tokens", maxTokens);
        payload.addProperty("temperature", temperature);
        payload.addProperty("include_audio", includeAudio);
        payload.addProperty("audio_container", "ulaw");
        payload.addProperty("personality_mode", OracleConfig.resolvePersonalityMode());
        payload.addProperty("admin_mode", snapshot.isAdminAuthorized());

        JsonArray histArr = new JsonArray();
        for (ConversationMemory.Turn turn : history) {
            histArr.add(chatMessage(turn.role(), turn.content()));
        }
        payload.add("history", histArr);

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder(uri)
                .version(HttpClient.Version.HTTP_1_1)
                .timeout(Duration.ofSeconds(Math.max(timeoutSec, 55)))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("User-Agent", "SynotaVerityOracle/2.0.0 (Minecraft NeoForge 1.21.1)")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8));

        if (backend.hasApiKey()) {
            reqBuilder.header("Authorization", "Bearer " + backend.apiKey());
        }

        HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        long ms = elapsedMs(startNs);

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String apiErr = extractApiError(response.body(), backend.apiKey());
            SynotaOracle.LOGGER.warn("[Verity PTT] Sidecar /v1/ask-audio HTTP {} from {} ({}ms): {}",
                    response.statusCode(), backend.endpointHost(), ms, apiErr);
            if (response.statusCode() == 422 || response.statusCode() == 503 || response.statusCode() == 400) {
                return AudioOracleResponse.fail(apiErr, ms, true);
            }
            if (response.statusCode() == 404) {
                return AudioOracleResponse.fail(
                        "Sidecar does not expose /v1/ask-audio yet — rebuild oracle-service on LXC 133 to enable Push-to-Talk.",
                        ms,
                        true
                );
            }
            return AudioOracleResponse.fail(friendlyHttpError(response.statusCode(), apiErr, backend), ms, true);
        }

        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
        String transcript = root.has("transcript") && root.get("transcript").isJsonPrimitive()
                ? root.get("transcript").getAsString().trim()
                : "";
        String answer = root.has("reply") && root.get("reply").isJsonPrimitive()
                ? root.get("reply").getAsString()
                : (root.has("answer") && root.get("answer").isJsonPrimitive()
                        ? root.get("answer").getAsString()
                        : extractOpenAiContent(root));
        if (answer == null || answer.isBlank()) {
            return AudioOracleResponse.fail("The sidecar returned an empty answer.", ms, true);
        }

        VerityReplyParser.ParsedReply parsed = VerityReplyParser.parse(answer);
        String cleanAnswer = parsed.cleanText().isBlank() ? answer.trim() : parsed.cleanText();

        String expression = root.has("expression") && root.get("expression").isJsonPrimitive()
                ? root.get("expression").getAsString()
                : parsed.expression();

        List<VerityReplyParser.CompanionAction> actions = new ArrayList<>(parsed.actions());
        if (root.has("actions") && root.get("actions").isJsonArray()) {
            for (JsonElement elem : root.getAsJsonArray("actions")) {
                if (elem.isJsonPrimitive()) {
                    VerityReplyParser.CompanionAction act = VerityReplyParser.parseSingleAction(elem.getAsString());
                    if (act != null && !actions.contains(act)) {
                        actions.add(act);
                    }
                }
            }
        }

        String spokenText = root.has("spoken_text") && root.get("spoken_text").isJsonPrimitive()
                ? root.get("spoken_text").getAsString()
                : PcmAudioCodec.prepareForSpeech(cleanAnswer, OracleConfig.SERVER.ttsMaxChars.get());

        String modelUsed = root.has("model") && root.get("model").isJsonPrimitive()
                ? root.get("model").getAsString()
                : backend.model();

        List<String> sources = new ArrayList<>();
        if (root.has("sources") && root.get("sources").isJsonArray()) {
            for (JsonElement elem : root.getAsJsonArray("sources")) {
                if (elem.isJsonPrimitive()) {
                    sources.add(elem.getAsString());
                }
            }
        }

        byte[] ulawAudio = new byte[0];
        int sampleRate = PcmAudioCodec.TARGET_SAMPLE_RATE;
        if (includeAudio && root.has("audio_b64") && root.get("audio_b64").isJsonPrimitive()) {
            try {
                byte[] decoded = Base64.getDecoder().decode(root.get("audio_b64").getAsString());
                String encoding = root.has("audio_encoding") && root.get("audio_encoding").isJsonPrimitive()
                        ? root.get("audio_encoding").getAsString()
                        : "ulaw";
                int srcRate = root.has("audio_sample_rate") && root.get("audio_sample_rate").isJsonPrimitive()
                        ? root.get("audio_sample_rate").getAsInt()
                        : PcmAudioCodec.TARGET_SAMPLE_RATE;
                if ("ulaw".equalsIgnoreCase(encoding)) {
                    ulawAudio = decoded;
                    sampleRate = srcRate;
                } else if ("wav".equalsIgnoreCase(encoding)) {
                    ulawAudio = PcmAudioCodec.wavToUlaw16k(decoded);
                    sampleRate = PcmAudioCodec.TARGET_SAMPLE_RATE;
                } else if ("pcm_s16le".equalsIgnoreCase(encoding)) {
                    ulawAudio = PcmAudioCodec.rawPcm16LeToUlaw16k(decoded, srcRate);
                    sampleRate = PcmAudioCodec.TARGET_SAMPLE_RATE;
                }
            } catch (Exception ex) {
                SynotaOracle.LOGGER.warn("[Verity PTT] Failed decoding sidecar audio payload: {}", ex.getMessage());
            }
        }

        return new AudioOracleResponse(
                transcript,
                OracleResponse.ok(cleanAnswer, spokenText, expression, actions, modelUsed, List.copyOf(sources), ms, ulawAudio, sampleRate)
        );
    }

    private String transcribeDirectGeminiBlocking(
            OracleConfig.ResolvedBackend backend,
            byte[] wav16kBytes,
            int timeoutSec
    ) throws Exception {
        String model = stripModelsPrefix(backend.model());
        if (model.isBlank()) {
            model = OracleConfig.DEFAULT_MODEL;
        }
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";

        JsonObject textPart = new JsonObject();
        textPart.addProperty("text",
                "Transcribe this spoken Minecraft player question verbatim into clean plain text. "
                        + "Return ONLY the transcript with no quotes or extra commentary. "
                        + "If the audio is silent or unintelligible noise with no spoken words, return an empty string.");

        JsonObject inlineData = new JsonObject();
        inlineData.addProperty("mimeType", "audio/wav");
        inlineData.addProperty("data", Base64.getEncoder().encodeToString(wav16kBytes));
        JsonObject audioPart = new JsonObject();
        audioPart.add("inlineData", inlineData);

        JsonArray parts = new JsonArray();
        parts.add(textPart);
        parts.add(audioPart);
        JsonObject contentObj = new JsonObject();
        contentObj.add("parts", parts);
        JsonArray contents = new JsonArray();
        contents.add(contentObj);

        JsonObject genCfg = new JsonObject();
        genCfg.addProperty("temperature", 0.0);
        genCfg.addProperty("maxOutputTokens", 256);

        JsonObject payload = new JsonObject();
        payload.add("contents", contents);
        payload.add("generationConfig", genCfg);

        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url))
                .version(HttpClient.Version.HTTP_1_1)
                .timeout(Duration.ofSeconds(Math.max(20, timeoutSec)))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("User-Agent", "SynotaVerityOracle/2.0.0 (Minecraft NeoForge 1.21.1)")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8));
        if (backend.hasApiKey()) {
            req.header("x-goog-api-key", backend.apiKey());
        }

        HttpResponse<String> resp = httpClient.send(req.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("Gemini STT HTTP " + resp.statusCode() + ": " + extractApiError(resp.body(), backend.apiKey()));
        }

        JsonObject root = JsonParser.parseString(resp.body()).getAsJsonObject();
        if (!root.has("candidates") || !root.get("candidates").isJsonArray()) {
            return "";
        }
        JsonArray cands = root.getAsJsonArray("candidates");
        if (cands.isEmpty() || !cands.get(0).isJsonObject()) {
            return "";
        }
        JsonObject cand0 = cands.get(0).getAsJsonObject();
        if (!cand0.has("content") || !cand0.get("content").isJsonObject()) {
            return "";
        }
        JsonObject cObj = cand0.getAsJsonObject("content");
        if (!cObj.has("parts") || !cObj.get("parts").isJsonArray()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (JsonElement elem : cObj.getAsJsonArray("parts")) {
            if (elem.isJsonObject() && elem.getAsJsonObject().has("text")) {
                if (!sb.isEmpty()) sb.append(' ');
                sb.append(elem.getAsJsonObject().get("text").getAsString());
            }
        }
        String cleaned = sb.toString().replaceAll("\\s+", " ").trim();
        String low = cleaned.toLowerCase(Locale.ROOT);
        if (low.equals("[silence]") || low.equals("(silence)") || low.equals("[inaudible]") || low.equals("(blank audio)")) {
            return "";
        }
        return cleaned;
    }

    public void shutdown() {
        ExecutorService pool = this.executor;
        if (pool != null && !pool.isShutdown()) {
            pool.shutdownNow();
        }
    }

    private ExecutorService ensureExecutor() {
        ExecutorService current = this.executor;
        if (current == null || current.isShutdown()) {
            synchronized (this) {
                if (this.executor == null || this.executor.isShutdown()) {
                    int threads = Math.max(1, Math.min(16, OracleConfig.SERVER.maxConcurrentRequests.get()));
                    this.executor = createExecutor(threads);
                }
                current = this.executor;
            }
        }
        return current;
    }

    private static ExecutorService createExecutor(int threads) {
        AtomicInteger counter = new AtomicInteger(1);
        ThreadFactory factory = runnable -> {
            Thread t = new Thread(runnable, "synota-verity-worker-" + counter.getAndIncrement());
            t.setDaemon(true);
            return t;
        };
        return Executors.newFixedThreadPool(threads, factory);
    }

    private static JsonObject chatMessage(String role, String content) {
        JsonObject msg = new JsonObject();
        msg.addProperty("role", role);
        msg.addProperty("content", content);
        return msg;
    }

    private static String buildChatCompletionsUrl(String baseUrl) {
        String trimmed = baseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/chat/completions")) {
            return trimmed;
        }
        return trimmed + "/chat/completions";
    }

    private static String buildModelsUrl(String baseUrl) {
        String trimmed = baseUrl == null ? "" : baseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/chat/completions")) {
            trimmed = trimmed.substring(0, trimmed.length() - "/chat/completions".length());
        }
        if (trimmed.endsWith("/models")) {
            return trimmed;
        }
        return trimmed + "/models";
    }

    private static String extractSafeHostForUrl(String url, String fallback) {
        try {
            URI uri = URI.create(url);
            if (uri.getHost() != null && !uri.getHost().isBlank()) {
                return uri.getPort() > 0 ? uri.getHost() + ":" + uri.getPort() : uri.getHost();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private static List<String> parseModelSlugs(String responseBody) {
        Set<String> slugs = new LinkedHashSet<>();
        if (responseBody == null || responseBody.isBlank()) {
            return List.of();
        }
        JsonElement parsed = JsonParser.parseString(responseBody);
        if (!parsed.isJsonObject()) {
            return List.of();
        }
        JsonObject root = parsed.getAsJsonObject();
        // OpenAI-compatible format: { "data": [ { "id": "models/gemini-3.5-flash-lite" } ] }
        if (root.has("data") && root.get("data").isJsonArray()) {
            for (JsonElement elem : root.getAsJsonArray("data")) {
                if (elem.isJsonObject()) {
                    JsonObject obj = elem.getAsJsonObject();
                    if (obj.has("id") && obj.get("id").isJsonPrimitive()) {
                        String cleaned = stripModelsPrefix(obj.get("id").getAsString());
                        if (!cleaned.isEmpty()) {
                            slugs.add(cleaned);
                        }
                    }
                }
            }
        }
        // Native Google AI fallback: { "models": [ { "name": "models/gemini-3.5-flash-lite" } ] }
        if (slugs.isEmpty() && root.has("models") && root.get("models").isJsonArray()) {
            for (JsonElement elem : root.getAsJsonArray("models")) {
                if (elem.isJsonObject()) {
                    JsonObject obj = elem.getAsJsonObject();
                    if (obj.has("name") && obj.get("name").isJsonPrimitive()) {
                        String cleaned = stripModelsPrefix(obj.get("name").getAsString());
                        if (!cleaned.isEmpty()) {
                            slugs.add(cleaned);
                        }
                    }
                }
            }
        }
        return new ArrayList<>(slugs);
    }

    private static String stripModelsPrefix(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("models/")) {
            trimmed = trimmed.substring("models/".length());
        }
        return trimmed;
    }

    private static List<String> filterAndSortChatModels(List<String> rawModels) {
        if (rawModels.isEmpty()) {
            return List.of();
        }
        List<String> chatOnly = new ArrayList<>();
        for (String id : rawModels) {
            String low = id.toLowerCase(Locale.ROOT);
            if (isNonChatModelSlug(low)) {
                continue;
            }
            chatOnly.add(id);
        }
        List<String> result = chatOnly.isEmpty() ? new ArrayList<>(rawModels) : chatOnly;
        result.sort(Comparator.comparingInt(OracleHttpClient::modelPriorityRank)
                .thenComparing(String::compareToIgnoreCase));
        return result;
    }

    private static boolean isNonChatModelSlug(String low) {
        return low.contains("embedding")
                || low.contains("embed-")
                || low.contains("imagen")
                || low.contains("veo")
                || low.contains("lyria")
                || low.contains("chirp")
                || low.contains("whisper")
                || low.contains("dall-e")
                || low.contains("moderation")
                || low.contains("-tts")
                || low.startsWith("tts-")
                || low.equals("aqa")
                || low.contains("text-bison")
                || low.contains("gecko");
    }

    private static int modelPriorityRank(String id) {
        String low = id.toLowerCase(Locale.ROOT);
        if (low.equals("gemini-3.5-flash-lite")) return 0;
        if (low.equals("gemini-3.8-flash")) return 1;
        if (low.equals("gemini-3.1-flash-lite")) return 2;
        if (low.startsWith("gemini-3")) return 3;
        if (low.startsWith("gemini-")) return 4;
        if (low.startsWith("gpt-") || low.startsWith("o3") || low.startsWith("o4")) return 5;
        if (low.startsWith("claude-") || low.startsWith("qwen") || low.startsWith("llama") || low.startsWith("deepseek")) return 6;
        return 10;
    }

    private static String buildSidecarAskUrl(String sidecarUrl) {
        String trimmed = sidecarUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/v1/ask")) {
            return trimmed;
        }
        return trimmed + "/v1/ask";
    }

    private static String buildSidecarAskAudioUrl(String sidecarUrl) {
        String trimmed = sidecarUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/v1/ask-audio")) {
            return trimmed;
        }
        if (trimmed.endsWith("/v1/ask")) {
            return trimmed + "-audio";
        }
        return trimmed + "/v1/ask-audio";
    }

    private static String extractOpenAiContent(JsonObject root) {
        if (root == null || !root.has("choices") || !root.get("choices").isJsonArray()) {
            return null;
        }
        JsonArray choices = root.getAsJsonArray("choices");
        if (choices.isEmpty() || !choices.get(0).isJsonObject()) {
            return null;
        }
        JsonObject first = choices.get(0).getAsJsonObject();
        if (!first.has("message") || !first.get("message").isJsonObject()) {
            return null;
        }
        JsonObject message = first.getAsJsonObject("message");
        if (!message.has("content") || message.get("content").isJsonNull()) {
            return null;
        }
        JsonElement content = message.get("content");
        if (content.isJsonPrimitive()) {
            return content.getAsString();
        }
        if (content.isJsonArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonElement part : content.getAsJsonArray()) {
                if (part.isJsonObject()) {
                    JsonObject obj = part.getAsJsonObject();
                    if (obj.has("text") && obj.get("text").isJsonPrimitive()) {
                        if (!sb.isEmpty()) {
                            sb.append('\n');
                        }
                        sb.append(obj.get("text").getAsString());
                    }
                }
            }
            return sb.toString();
        }
        return null;
    }

    private static String extractFinishReason(JsonObject root) {
        if (root == null || !root.has("choices") || !root.get("choices").isJsonArray()) {
            return "";
        }
        JsonArray choices = root.getAsJsonArray("choices");
        if (choices.isEmpty() || !choices.get(0).isJsonObject()) {
            return "";
        }
        JsonObject first = choices.get(0).getAsJsonObject();
        if (first.has("finish_reason") && first.get("finish_reason").isJsonPrimitive()) {
            return first.get("finish_reason").getAsString();
        }
        return "";
    }

    private static String extractApiError(String body, String apiKey) {
        if (body == null || body.isBlank()) {
            return "empty error response";
        }
        try {
            JsonElement parsed = JsonParser.parseString(body);
            if (parsed.isJsonObject()) {
                JsonObject obj = parsed.getAsJsonObject();
                if (obj.has("error")) {
                    JsonElement err = obj.get("error");
                    if (err.isJsonObject() && err.getAsJsonObject().has("message")) {
                        return capAndSanitizeError(err.getAsJsonObject().get("message").getAsString(), apiKey);
                    }
                    if (err.isJsonPrimitive()) {
                        return capAndSanitizeError(err.getAsString(), apiKey);
                    }
                }
                if (obj.has("detail") && obj.get("detail").isJsonPrimitive()) {
                    return capAndSanitizeError(obj.get("detail").getAsString(), apiKey);
                }
            } else if (parsed.isJsonArray() && !parsed.getAsJsonArray().isEmpty()) {
                JsonElement first = parsed.getAsJsonArray().get(0);
                if (first.isJsonObject() && first.getAsJsonObject().has("error")) {
                    JsonElement err = first.getAsJsonObject().get("error");
                    if (err.isJsonObject() && err.getAsJsonObject().has("message")) {
                        return capAndSanitizeError(err.getAsJsonObject().get("message").getAsString(), apiKey);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return capAndSanitizeError(body, apiKey);
    }

    private static String capAndSanitizeError(String raw, String apiKey) {
        String clean = sanitizeErrorMessage(raw, apiKey).replace('\r', ' ').replace('\n', ' ').trim();
        if (clean.length() > MAX_API_ERROR_CHARS) {
            return clean.substring(0, MAX_API_ERROR_CHARS) + "...";
        }
        return clean;
    }

    private static String friendlyHttpError(int status, String apiErr, OracleConfig.ResolvedBackend backend) {
        return switch (status) {
            case 401, 403 -> "Authentication failed (HTTP " + status + ") for " + backend.endpointHost()
                    + ". Verify SYNOTA_ORACLE_API_KEY or run /oracle setkey <key>.";
            case 404 -> {
                String detail = (apiErr != null && !apiErr.isBlank() && !"empty error response".equals(apiErr))
                        ? " — " + apiErr
                        : "";
                yield "Endpoint or model '" + backend.model() + "' was not found (HTTP 404) at " + backend.endpointHost()
                        + detail + ". Run /oracle models to list available models, or /oracle setmodel gemini-3.5-flash-lite (or gemini-3.8-flash).";
            }
            case 429 -> "Rate limit reached (HTTP 429) on " + backend.endpointHost() + ". Please wait a moment and try again.";
            default -> "AI backend returned HTTP " + status + ": " + apiErr;
        };
    }

    private static String friendlyNetworkError(Exception ex, OracleConfig.ResolvedBackend backend) {
        String name = ex.getClass().getSimpleName();
        if (name.contains("Timeout")) {
            return "Verity timed out waiting for " + backend.endpointHost() + ". Try again in a moment.";
        }
        if (name.contains("Connect")) {
            return "Could not connect to Verity's backend (" + backend.endpointHost() + "). Check if the service is reachable.";
        }
        return "Verity request failed (" + name + "). Check server logs for details.";
    }

    private static String sanitizeErrorMessage(String raw, String apiKey) {
        if (raw == null) {
            return "";
        }
        String clean = raw;
        if (apiKey != null && !apiKey.isBlank()) {
            clean = clean.replace(apiKey, "[REDACTED]");
        }
        return clean;
    }

    private static long elapsedMs(long startNs) {
        return Math.max(0L, (System.nanoTime() - startNs) / 1_000_000L);
    }
}
