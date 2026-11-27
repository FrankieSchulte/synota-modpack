package com.synota.oracle.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.net.URI;
import java.util.Locale;

/**
 * Server-side configuration for Synota Frontier Oracle.
 *
 * <p>Registered as {@code ModConfig.Type.COMMON} under the explicit filename
 * {@code config/synota_oracle-server.toml} rather than {@code ModConfig.Type.SERVER}
 * specifically so Forge's {@code ConfigSync} packet NEVER transmits secrets
 * (such as {@code apiKey}) to connecting clients.
 *
 * <p>For Proxmox / Pelican deployments, environment variables override TOML values:
 * <ul>
 *   <li>{@code SYNOTA_ORACLE_API_KEY}</li>
 *   <li>{@code SYNOTA_ORACLE_BASE_URL}</li>
 *   <li>{@code SYNOTA_ORACLE_MODEL}</li>
 *   <li>{@code SYNOTA_ORACLE_SIDECAR_URL}</li>
 * </ul>
 *
 * <p>OPs (permission level >= 2) can also update {@code apiKey}, {@code model}, and {@code baseUrl}
 * live in-game via {@code /oracle setkey}, {@code /oracle clearkey}, {@code /oracle setmodel},
 * and {@code /oracle seturl} without restarting Minecraft.
 */
public final class OracleConfig {
    public static final String CONFIG_FILENAME = "synota_oracle-server.toml";

    public static final String ENV_API_KEY = "SYNOTA_ORACLE_API_KEY";
    public static final String ENV_BASE_URL = "SYNOTA_ORACLE_BASE_URL";
    public static final String ENV_MODEL = "SYNOTA_ORACLE_MODEL";
    public static final String ENV_SIDECAR_URL = "SYNOTA_ORACLE_SIDECAR_URL";

    public static final String DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/openai";
    public static final String DEFAULT_MODEL = "gemini-2.5-flash";

    public static final ForgeConfigSpec SERVER_SPEC;
    public static final Server SERVER;
    /** Alias for {@link #SERVER}, clarifying that this spec is registered as {@code ModConfig.Type.COMMON}. */
    public static final Server COMMON;

    // Optional live in-memory overrides set via OP commands (/oracle setkey|setmodel|seturl)
    // so live testing works immediately even when a process-level env var is also present.
    private static volatile String runtimeApiKeyOverride = null;
    private static volatile String runtimeBaseUrlOverride = null;
    private static volatile String runtimeModelOverride = null;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        SERVER = new Server(builder);
        COMMON = SERVER;
        SERVER_SPEC = builder.build();
    }

    private OracleConfig() {}

    public enum BackendMode {
        DIRECT,
        SIDECAR
    }

    public record ResolvedBackend(
            BackendMode mode,
            String baseUrl,
            String sidecarUrl,
            String model,
            String apiKey,
            String apiKeySource,
            String endpointHost,
            boolean apiKeyRequired
    ) {
        public boolean hasApiKey() {
            return apiKey != null && !apiKey.isBlank();
        }

        public boolean isReady() {
            if (mode == BackendMode.SIDECAR) {
                return sidecarUrl != null && !sidecarUrl.isBlank();
            }
            if (baseUrl == null || baseUrl.isBlank() || model == null || model.isBlank()) {
                return false;
            }
            return !apiKeyRequired || hasApiKey();
        }
    }

    public record ConfigUpdateResult(
            boolean savedToDisk,
            boolean envVarPresent,
            String maskedValue
    ) {}

    public static boolean hasEnvApiKey() {
        return !readEnv(ENV_API_KEY).isEmpty();
    }

    public static boolean hasEnvBaseUrl() {
        return !readEnv(ENV_BASE_URL).isEmpty();
    }

    public static boolean hasEnvModel() {
        return !readEnv(ENV_MODEL).isEmpty();
    }

    /**
     * Persists a new API key into runtime {@code config/synota_oracle-server.toml} and activates it immediately.
     * NEVER logs the key.
     */
    public static ConfigUpdateResult updateApiKey(String rawKey) {
        String cleaned = stripSurroundingQuotes(trimToEmpty(rawKey));
        boolean saved = persistValue(() -> {
            SERVER.apiKey.set(cleaned);
            SERVER.apiKey.save();
        });
        boolean envSet = hasEnvApiKey();
        runtimeApiKeyOverride = envSet ? cleaned : null;
        return new ConfigUpdateResult(saved, envSet, maskSecret(cleaned));
    }

    /**
     * Clears the saved API key from runtime {@code config/synota_oracle-server.toml} and clears any runtime override.
     */
    public static ConfigUpdateResult clearApiKey() {
        boolean saved = persistValue(() -> {
            SERVER.apiKey.set("");
            SERVER.apiKey.save();
        });
        runtimeApiKeyOverride = null;
        return new ConfigUpdateResult(saved, hasEnvApiKey(), "");
    }

    /**
     * Persists a new model ID into runtime {@code config/synota_oracle-server.toml} and activates it immediately.
     */
    public static ConfigUpdateResult updateModel(String rawModel) {
        String cleaned = stripSurroundingQuotes(trimToEmpty(rawModel));
        boolean saved = persistValue(() -> {
            SERVER.model.set(cleaned);
            SERVER.model.save();
        });
        boolean envSet = hasEnvModel();
        runtimeModelOverride = envSet ? cleaned : null;
        return new ConfigUpdateResult(saved, envSet, cleaned);
    }

    /**
     * Persists a new OpenAI-compatible base URL into runtime {@code config/synota_oracle-server.toml}
     * and activates it immediately. Supports shorthand presets: {@code gemini}, {@code ollama}, {@code groq},
     * {@code openai}, {@code openrouter}.
     */
    public static String expandBaseUrlPreset(String rawUrl) {
        String cleaned = stripSurroundingQuotes(trimToEmpty(rawUrl));
        return switch (cleaned.toLowerCase(Locale.ROOT)) {
            case "gemini" -> "https://generativelanguage.googleapis.com/v1beta/openai";
            case "ollama" -> "http://127.0.0.1:11434/v1";
            case "groq" -> "https://api.groq.com/openai/v1";
            case "openai" -> "https://api.openai.com/v1";
            case "openrouter" -> "https://openrouter.ai/api/v1";
            default -> stripTrailingSlashes(cleaned);
        };
    }

    public static boolean isValidHttpUrl(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(candidate.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            return scheme != null
                    && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    && host != null
                    && !host.isBlank();
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public static ConfigUpdateResult updateBaseUrl(String resolvedUrl) {
        String cleaned = stripTrailingSlashes(resolvedUrl);
        boolean saved = persistValue(() -> {
            SERVER.baseUrl.set(cleaned);
            SERVER.baseUrl.save();
        });
        boolean envSet = hasEnvBaseUrl();
        runtimeBaseUrlOverride = envSet ? cleaned : null;
        return new ConfigUpdateResult(saved, envSet, cleaned);
    }

    /**
     * Masks an API key safely for private confirmation messages (e.g., {@code AIza...7x9Q}).
     */
    public static String maskSecret(String secret) {
        if (secret == null || secret.isBlank()) {
            return "(empty)";
        }
        String trimmed = secret.trim();
        int len = trimmed.length();
        if (len >= 10) {
            return trimmed.substring(0, 4) + "..." + trimmed.substring(len - 4);
        }
        if (len >= 6) {
            return trimmed.substring(0, 2) + "..." + trimmed.substring(len - 2);
        }
        return "***";
    }

    public static ResolvedBackend resolveBackend() {
        String sidecar = firstNonBlank(readEnv(ENV_SIDECAR_URL), SERVER.sidecarUrl.get());
        String baseUrl = firstNonBlank(runtimeBaseUrlOverride, readEnv(ENV_BASE_URL), SERVER.baseUrl.get(), DEFAULT_BASE_URL);
        String model = firstNonBlank(runtimeModelOverride, readEnv(ENV_MODEL), SERVER.model.get(), DEFAULT_MODEL);

        String liveOverride = trimToEmpty(runtimeApiKeyOverride);
        String envKey = readEnv(ENV_API_KEY);
        String cfgKey = trimToEmpty(SERVER.apiKey.get());
        String apiKey;
        String apiKeySource;
        if (!liveOverride.isEmpty()) {
            apiKey = liveOverride;
            apiKeySource = "runtime-override (" + maskSecret(liveOverride) + ")";
        } else if (!envKey.isEmpty()) {
            apiKey = envKey;
            apiKeySource = "env:" + ENV_API_KEY;
        } else if (!cfgKey.isEmpty()) {
            apiKey = cfgKey;
            apiKeySource = "config:" + CONFIG_FILENAME + " (" + maskSecret(cfgKey) + ")";
        } else {
            apiKey = "";
            apiKeySource = "not set";
        }

        BackendMode mode = sidecar.isEmpty() ? BackendMode.DIRECT : BackendMode.SIDECAR;
        String activeUrl = (mode == BackendMode.SIDECAR) ? sidecar : baseUrl;
        String host = extractSafeHost(activeUrl);
        boolean keyRequired = (mode == BackendMode.DIRECT) && !isLocalOrLanEndpoint(baseUrl);

        return new ResolvedBackend(
                mode,
                stripTrailingSlashes(baseUrl),
                stripTrailingSlashes(sidecar),
                model,
                apiKey,
                apiKeySource,
                host,
                keyRequired
        );
    }

    public static String extractSafeHost(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return "(unset)";
        }
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            int port = uri.getPort();
            if (host == null || host.isBlank()) {
                return "(invalid URL)";
            }
            return (scheme != null ? scheme + "://" : "") + host + (port > 0 ? ":" + port : "");
        } catch (IllegalArgumentException ex) {
            return "(invalid URL)";
        }
    }

    public static boolean isLocalOrLanEndpoint(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(rawUrl.trim());
            String host = uri.getHost();
            if (host == null) {
                return false;
            }
            String lower = host.toLowerCase(Locale.ROOT);
            return lower.equals("localhost")
                    || lower.equals("127.0.0.1")
                    || lower.equals("::1")
                    || lower.equals("[::1]")
                    || lower.equals("host.docker.internal")
                    || lower.endsWith(".local")
                    || lower.endsWith(".internal")
                    || lower.startsWith("10.")
                    || lower.startsWith("192.168.")
                    || isPrivate172(lower);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static boolean persistValue(Runnable saveAction) {
        try {
            saveAction.run();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String stripSurroundingQuotes(String val) {
        if (val.length() >= 2) {
            char first = val.charAt(0);
            char last = val.charAt(val.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return val.substring(1, val.length() - 1).trim();
            }
        }
        return val;
    }

    private static boolean isPrivate172(String host) {
        if (!host.startsWith("172.")) {
            return false;
        }
        String[] parts = host.split("\\.");
        if (parts.length < 2) {
            return false;
        }
        try {
            int secondOctet = Integer.parseInt(parts[1]);
            return secondOctet >= 16 && secondOctet <= 31;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private static String readEnv(String key) {
        String val = System.getenv(key);
        return val == null ? "" : val.trim();
    }

    private static String trimToEmpty(String val) {
        return val == null ? "" : val.trim();
    }

    private static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) {
                return candidate.trim();
            }
        }
        return "";
    }

    private static String stripTrailingSlashes(String url) {
        String s = trimToEmpty(url);
        while (s.endsWith("/")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    public static final class Server {
        public final ForgeConfigSpec.BooleanValue enabled;
        public final ForgeConfigSpec.ConfigValue<String> sidecarUrl;
        public final ForgeConfigSpec.ConfigValue<String> baseUrl;
        public final ForgeConfigSpec.ConfigValue<String> apiKey;
        public final ForgeConfigSpec.ConfigValue<String> model;
        public final ForgeConfigSpec.IntValue requestTimeoutSeconds;
        public final ForgeConfigSpec.IntValue maxOutputTokens;
        public final ForgeConfigSpec.DoubleValue temperature;

        public final ForgeConfigSpec.IntValue cooldownSeconds;
        public final ForgeConfigSpec.IntValue maxQuestionLength;
        public final ForgeConfigSpec.IntValue memoryTurns;
        public final ForgeConfigSpec.IntValue memoryTtlMinutes;
        public final ForgeConfigSpec.IntValue maxConcurrentRequests;
        public final ForgeConfigSpec.IntValue permissionLevel;

        public final ForgeConfigSpec.DoubleValue raycastDistance;
        public final ForgeConfigSpec.DoubleValue entityRaycastDistance;
        public final ForgeConfigSpec.IntValue scanHorizontalRadius;
        public final ForgeConfigSpec.IntValue scanVerticalRadius;
        public final ForgeConfigSpec.IntValue maxNbtChars;
        public final ForgeConfigSpec.BooleanValue includeNearbyScan;
        public final ForgeConfigSpec.BooleanValue includeBlockEntityNbt;
        public final ForgeConfigSpec.BooleanValue includeNearbyEntities;
        public final ForgeConfigSpec.BooleanValue includeLiveRecipes;

        public final ForgeConfigSpec.ConfigValue<String> packName;
        public final ForgeConfigSpec.ConfigValue<String> extraSystemInstructions;

        Server(ForgeConfigSpec.Builder builder) {
            builder.comment(
                    "Synota Frontier Oracle server configuration.",
                    "SECURITY: Registered as ModConfig.Type.COMMON so Forge ConfigSync NEVER transmits secrets to connecting clients.",
                    "NEVER commit or export this file inside pack/config/ with real API keys.",
                    "On Proxmox/Pelican servers, prefer environment variables: SYNOTA_ORACLE_API_KEY, SYNOTA_ORACLE_BASE_URL, SYNOTA_ORACLE_MODEL, SYNOTA_ORACLE_SIDECAR_URL.",
                    "For quick singleplayer/admin testing, OPs can also run /oracle setkey <apiKey>, /oracle setmodel <model>, /oracle seturl <url>, and /oracle clearkey in chat."
            );

            builder.push("backend");
            enabled = builder
                    .comment("Master switch for /ask and /oracle AI requests.")
                    .define("enabled", true);
            sidecarUrl = builder
                    .comment("Optional Proxmox RAG sidecar base URL (e.g. http://127.0.0.1:8787). When non-empty, /ask routes to <sidecarUrl>/v1/ask instead of direct OpenAI-compatible chat completions. Overridden by SYNOTA_ORACLE_SIDECAR_URL.")
                    .define("sidecarUrl", "");
            baseUrl = builder
                    .comment(
                            "OpenAI-compatible API base URL used when sidecarUrl is empty. Overridden by SYNOTA_ORACLE_BASE_URL.",
                            "Presets:",
                            "  Gemini:     https://generativelanguage.googleapis.com/v1beta/openai",
                            "  Ollama:     http://127.0.0.1:11434/v1",
                            "  Groq:       https://api.groq.com/openai/v1",
                            "  OpenAI:     https://api.openai.com/v1",
                            "  OpenRouter: https://openrouter.ai/api/v1"
                    )
                    .define("baseUrl", DEFAULT_BASE_URL);
            apiKey = builder
                    .comment("Bearer API key for external endpoints. Leave blank here and set SYNOTA_ORACLE_API_KEY in Pelican/Proxmox env vars whenever possible, or use /oracle setkey <key> for local testing. Optional for local Ollama/LAN endpoints.")
                    .define("apiKey", "");
            model = builder
                    .comment("Model name for the configured backend (e.g. gemini-2.5-flash, qwen2.5:7b, llama-3.3-70b-versatile, gpt-4o-mini). Overridden by SYNOTA_ORACLE_MODEL.")
                    .define("model", DEFAULT_MODEL);
            requestTimeoutSeconds = builder
                    .comment("HTTP request timeout in seconds.")
                    .defineInRange("requestTimeoutSeconds", 30, 5, 120);
            maxOutputTokens = builder
                    .comment("Maximum tokens requested from the AI model per answer (1024 gives reasoning models like gemini-2.5-flash headroom while the prompt keeps chat replies concise).")
                    .defineInRange("maxOutputTokens", 1024, 64, 4096);
            temperature = builder
                    .comment("Sampling temperature for AI replies (lower = more deterministic technical troubleshooting).")
                    .defineInRange("temperature", 0.3, 0.0, 1.5);
            builder.pop();

            builder.push("limits");
            cooldownSeconds = builder
                    .comment("Per-player cooldown in seconds between /ask queries.")
                    .defineInRange("cooldownSeconds", 10, 0, 300);
            maxQuestionLength = builder
                    .comment("Maximum allowed characters in a single /ask question.")
                    .defineInRange("maxQuestionLength", 350, 32, 1000);
            memoryTurns = builder
                    .comment("Number of recent question/answer exchanges remembered per player (0 disables conversation memory).")
                    .defineInRange("memoryTurns", 6, 0, 20);
            memoryTtlMinutes = builder
                    .comment("Minutes of inactivity before a player's conversation memory automatically expires.")
                    .defineInRange("memoryTtlMinutes", 30, 1, 240);
            maxConcurrentRequests = builder
                    .comment("Maximum background HTTP worker threads serving Oracle requests concurrently.")
                    .defineInRange("maxConcurrentRequests", 4, 1, 16);
            permissionLevel = builder
                    .comment("Minimum vanilla command permission level required to use /ask (0 = all players, 2 = ops).")
                    .defineInRange("permissionLevel", 0, 0, 4);
            builder.pop();

            builder.push("context");
            raycastDistance = builder
                    .comment("Maximum block distance for the looked-at block inspection raycast.")
                    .defineInRange("raycastDistance", 10.0, 3.0, 24.0);
            entityRaycastDistance = builder
                    .comment("Maximum distance for looked-at entity/boss raycast and nearby living entity awareness.")
                    .defineInRange("entityRaycastDistance", 16.0, 4.0, 32.0);
            scanHorizontalRadius = builder
                    .comment("Horizontal radius (X/Z) around the target block for the compact 3D multiblock/machine scan (3 => 7x5x7 box).")
                    .defineInRange("scanHorizontalRadius", 3, 1, 5);
            scanVerticalRadius = builder
                    .comment("Vertical radius (Y) around the target block for the compact 3D multiblock/machine scan.")
                    .defineInRange("scanVerticalRadius", 2, 1, 4);
            maxNbtChars = builder
                    .comment("Maximum character budget for sanitized BlockEntity NBT attached to the prompt.")
                    .defineInRange("maxNbtChars", 1600, 200, 6000);
            includeNearbyScan = builder
                    .comment("Include a compact 3D neighborhood block summary around looked-at machines/multiblocks.")
                    .define("includeNearbyScan", true);
            includeBlockEntityNbt = builder
                    .comment("Include sanitized BlockEntity capabilities (FE/fluids/inventory with sided fallback) and capped NBT for the looked-at block.")
                    .define("includeBlockEntityNbt", true);
            includeNearbyEntities = builder
                    .comment("Include looked-at entity/boss details and nearby notable living entities (bosses/mobs) in the world snapshot.")
                    .define("includeNearbyEntities", true);
            includeLiveRecipes = builder
                    .comment("Include compact live RecipeManager entries (crafting/smelting/smithing) for held items and looked-at blocks.")
                    .define("includeLiveRecipes", true);
            builder.pop();

            builder.push("prompt");
            packName = builder
                    .comment("Display name of this modpack injected into the Oracle system prompt.")
                    .define("packName", "ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods");
            extraSystemInstructions = builder
                    .comment("Optional extra house rules or server-specific hints appended to the Oracle system prompt.")
                    .define("extraSystemInstructions", "");
            builder.pop();
        }
    }
}
