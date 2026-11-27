package com.synota.oracle.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.oracle.SynotaOracle;
import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.context.WorldContextSnapshot;
import com.synota.oracle.memory.ConversationMemory;
import com.synota.oracle.prompt.OracleSystemPrompt;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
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
 *   <li>Direct OpenAI-compatible {@code /chat/completions} endpoints (Gemini, Ollama, Groq, OpenAI, OpenRouter)</li>
 *   <li>Optional Proxmox RAG sidecar {@code POST <sidecarUrl>/v1/ask}</li>
 * </ul>
 */
public final class OracleHttpClient {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final HttpClient httpClient;
    private volatile ExecutorService executor;

    public record OracleResponse(
            boolean success,
            String answer,
            String errorMessage,
            String modelUsed,
            List<String> sources,
            long latencyMs,
            boolean refundCooldown
    ) {
        public static OracleResponse ok(String answer, String modelUsed, List<String> sources, long latencyMs) {
            return new OracleResponse(true, answer, "", modelUsed, sources, latencyMs, false);
        }

        public static OracleResponse fail(String errorMessage, long latencyMs, boolean refundCooldown) {
            return new OracleResponse(false, "", errorMessage, "", List.of(), latencyMs, refundCooldown);
        }
    }

    public OracleHttpClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.executor = createExecutor(4);
    }

    public CompletableFuture<OracleResponse> askAsync(
            OracleConfig.ResolvedBackend backend,
            String question,
            WorldContextSnapshot snapshot,
            List<ConversationMemory.Turn> history
    ) {
        ExecutorService pool = ensureExecutor();
        int timeoutSec = OracleConfig.SERVER.requestTimeoutSeconds.get();
        int maxTokens = OracleConfig.SERVER.maxOutputTokens.get();
        double temperature = OracleConfig.SERVER.temperature.get();
        String systemPrompt = OracleSystemPrompt.build();

        return CompletableFuture.supplyAsync(() -> {
            long startNs = System.nanoTime();
            try {
                if (backend.mode() == OracleConfig.BackendMode.SIDECAR) {
                    return sendSidecarRequest(backend, question, snapshot, history, maxTokens, temperature, timeoutSec, startNs);
                }
                return sendDirectOpenAiRequest(backend, systemPrompt, question, snapshot, history, maxTokens, temperature, timeoutSec, startNs);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return OracleResponse.fail("Oracle request was interrupted.", elapsedMs(startNs), true);
            } catch (Exception ex) {
                long ms = elapsedMs(startNs);
                String safeDetail = sanitizeErrorMessage(ex.getClass().getSimpleName() + ": " + ex.getMessage(), backend.apiKey());
                SynotaOracle.LOGGER.warn("[Synota Oracle] Request to {} failed after {}ms: {}", backend.endpointHost(), ms, safeDetail);
                return OracleResponse.fail(friendlyNetworkError(ex, backend), ms, true);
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
                .header("User-Agent", "SynotaOracle/1.0.0 (Minecraft Forge 1.20.1)")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8));

        if (backend.hasApiKey()) {
            reqBuilder.header("Authorization", "Bearer " + backend.apiKey());
        }

        HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        long ms = elapsedMs(startNs);

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String apiErr = extractApiError(response.body(), backend.apiKey());
            SynotaOracle.LOGGER.warn("[Synota Oracle] HTTP {} from {} ({}ms): {}",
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

        return OracleResponse.ok(content.trim(), modelUsed, List.of(), ms);
    }

    private OracleResponse sendSidecarRequest(
            OracleConfig.ResolvedBackend backend,
            String question,
            WorldContextSnapshot snapshot,
            List<ConversationMemory.Turn> history,
            int maxTokens,
            double temperature,
            int timeoutSec,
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

        JsonArray histArr = new JsonArray();
        for (ConversationMemory.Turn turn : history) {
            histArr.add(chatMessage(turn.role(), turn.content()));
        }
        payload.add("history", histArr);

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("User-Agent", "SynotaOracle/1.0.0 (Minecraft Forge 1.20.1)")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8));

        if (backend.hasApiKey()) {
            reqBuilder.header("Authorization", "Bearer " + backend.apiKey());
        }

        HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        long ms = elapsedMs(startNs);

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String apiErr = extractApiError(response.body(), backend.apiKey());
            SynotaOracle.LOGGER.warn("[Synota Oracle] Sidecar HTTP {} from {} ({}ms): {}",
                    response.statusCode(), backend.endpointHost(), ms, apiErr);
            return OracleResponse.fail(friendlyHttpError(response.statusCode(), apiErr, backend), ms, true);
        }

        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
        String answer = root.has("answer") && root.get("answer").isJsonPrimitive()
                ? root.get("answer").getAsString()
                : extractOpenAiContent(root);
        if (answer == null || answer.isBlank()) {
            return OracleResponse.fail("The Oracle sidecar returned an empty answer.", ms, true);
        }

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
        return OracleResponse.ok(answer.trim(), modelUsed, List.copyOf(sources), ms);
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
            Thread t = new Thread(runnable, "synota-oracle-worker-" + counter.getAndIncrement());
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
                        return sanitizeErrorMessage(err.getAsJsonObject().get("message").getAsString(), apiKey);
                    }
                    if (err.isJsonPrimitive()) {
                        return sanitizeErrorMessage(err.getAsString(), apiKey);
                    }
                }
                if (obj.has("detail") && obj.get("detail").isJsonPrimitive()) {
                    return sanitizeErrorMessage(obj.get("detail").getAsString(), apiKey);
                }
            } else if (parsed.isJsonArray() && !parsed.getAsJsonArray().isEmpty()) {
                JsonElement first = parsed.getAsJsonArray().get(0);
                if (first.isJsonObject() && first.getAsJsonObject().has("error")) {
                    JsonElement err = first.getAsJsonObject().get("error");
                    if (err.isJsonObject() && err.getAsJsonObject().has("message")) {
                        return sanitizeErrorMessage(err.getAsJsonObject().get("message").getAsString(), apiKey);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        String snippet = body.replace('\n', ' ').trim();
        if (snippet.length() > 160) {
            snippet = snippet.substring(0, 160) + "...";
        }
        return sanitizeErrorMessage(snippet, apiKey);
    }

    private static String friendlyHttpError(int status, String apiErr, OracleConfig.ResolvedBackend backend) {
        return switch (status) {
            case 401, 403 -> "Authentication failed (HTTP " + status + ") for " + backend.endpointHost()
                    + ". Verify SYNOTA_ORACLE_API_KEY or synota_oracle-server.toml.";
            case 404 -> "Endpoint or model '" + backend.model() + "' was not found (HTTP 404) at " + backend.endpointHost() + ".";
            case 429 -> "Rate limit reached (HTTP 429) on " + backend.endpointHost() + ". Please wait a moment and try again.";
            default -> "AI backend returned HTTP " + status + ": " + apiErr;
        };
    }

    private static String friendlyNetworkError(Exception ex, OracleConfig.ResolvedBackend backend) {
        String name = ex.getClass().getSimpleName();
        if (name.contains("Timeout")) {
            return "Oracle timed out waiting for " + backend.endpointHost() + ". Try again in a moment.";
        }
        if (name.contains("Connect")) {
            return "Could not connect to Oracle backend (" + backend.endpointHost() + "). Check if the service is reachable.";
        }
        return "Oracle request failed (" + name + "). Check server logs for details.";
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
