package com.synota.oracle.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.net.URI;
import java.util.Locale;

/**
 * Server-side configuration for Synota Frontier Oracle.
 *
 * <p>Registered as {@code ModConfig.Type.COMMON} under the explicit filename
 * {@code config/synota_oracle-server.toml} rather than {@code ModConfig.Type.SERVER}
 * specifically so NeoForge's {@code ConfigSync} packet NEVER transmits secrets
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

    public static final String ENV_TTS_PROVIDER = "SYNOTA_ORACLE_TTS_PROVIDER";
    public static final String ENV_TTS_API_KEY = "SYNOTA_ORACLE_TTS_API_KEY";
    public static final String ENV_TTS_BASE_URL = "SYNOTA_ORACLE_TTS_BASE_URL";
    public static final String ENV_TTS_MODEL = "SYNOTA_ORACLE_TTS_MODEL";
    public static final String ENV_TTS_VOICE = "SYNOTA_ORACLE_TTS_VOICE";
    public static final String ENV_PERSONALITY_MODE = "SYNOTA_ORACLE_PERSONALITY_MODE";

    public static final String DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/openai";
    public static final String DEFAULT_MODEL = "gemini-3.5-flash-lite";
    public static final String DEFAULT_TTS_PROVIDER = "groq";
    public static final String DEFAULT_TTS_VOICE = "daniel";
    public static final String DEFAULT_GEMINI_TTS_VOICE = "Charon";
    public static final String DEFAULT_PERSONALITY_MODE = "verity";

    public static final ModConfigSpec SERVER_SPEC;
    public static final Server SERVER;
    /** Alias for {@link #SERVER}, clarifying that this spec is registered as {@code ModConfig.Type.COMMON}. */
    public static final Server COMMON;

    // Optional live in-memory overrides set via OP commands (/oracle setkey|setmodel|seturl|setvoice|setttskey|personality)
    // so live testing works immediately even when a process-level env var is also present.
    private static volatile String runtimeApiKeyOverride = null;
    private static volatile String runtimeBaseUrlOverride = null;
    private static volatile String runtimeModelOverride = null;
    private static volatile String runtimeTtsProviderOverride = null;
    private static volatile String runtimeTtsApiKeyOverride = null;
    private static volatile String runtimeTtsBaseUrlOverride = null;
    private static volatile String runtimeTtsModelOverride = null;
    private static volatile String runtimeTtsVoiceOverride = null;
    private static volatile String runtimePersonalityModeOverride = null;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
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

        public boolean isRetiredGemini25Model() {
            if (mode != BackendMode.DIRECT || baseUrl == null || model == null) {
                return false;
            }
            String m = model.trim().toLowerCase(Locale.ROOT);
            if (m.startsWith("models/")) {
                m = m.substring("models/".length());
            }
            return baseUrl.toLowerCase(Locale.ROOT).contains("generativelanguage.googleapis.com")
                    && (m.equals("gemini-2.5-flash") || m.equals("gemini-2.5-flash-preview"));
        }
    }

    public record ConfigUpdateResult(
            boolean savedToDisk,
            boolean envVarPresent,
            String maskedValue
    ) {}

    public record ResolvedTts(
            boolean enabled,
            String provider,
            String baseUrl,
            String model,
            String voice,
            String apiKey,
            String apiKeySource,
            String endpointHost,
            boolean apiKeyRequired
    ) {
        public boolean hasApiKey() {
            return apiKey != null && !apiKey.isBlank();
        }

        public boolean isReadyForDirectSynthesis() {
            if (!enabled || provider == null || provider.isBlank() || provider.equals("none") || provider.equals("off")) {
                return false;
            }
            if (apiKeyRequired && !hasApiKey()) {
                return false;
            }
            if (provider.equals("groq") || provider.equals("fish") || provider.equals("cartesia") || provider.equals("openai") || provider.equals("gemini")) {
                return baseUrl != null && !baseUrl.isBlank();
            }
            return false;
        }
    }

    public static boolean hasEnvApiKey() {
        return !readEnv(ENV_API_KEY).isEmpty();
    }

    public static boolean hasEnvBaseUrl() {
        return !readEnv(ENV_BASE_URL).isEmpty();
    }

    public static boolean hasEnvModel() {
        return !readEnv(ENV_MODEL).isEmpty();
    }

    public static boolean hasEnvTtsProvider() {
        return !readEnv(ENV_TTS_PROVIDER).isEmpty();
    }

    public static boolean hasEnvTtsApiKey() {
        return !readEnv(ENV_TTS_API_KEY).isEmpty();
    }

    public static ConfigUpdateResult updateTtsEnabled(boolean enabled) {
        boolean saved = persistValue(() -> {
            SERVER.ttsEnabled.set(enabled);
            SERVER.ttsEnabled.save();
        });
        return new ConfigUpdateResult(saved, false, enabled ? "on" : "off");
    }

    public static String normalizePersonalityMode(String raw) {
        String s = stripSurroundingQuotes(trimToEmpty(raw)).toLowerCase(Locale.ROOT);
        if (s.equals("friendly") || s.equals("warm") || s.equals("wholesome")) {
            return "friendly";
        }
        return "verity";
    }

    public static String resolvePersonalityMode() {
        return normalizePersonalityMode(firstNonBlank(
                runtimePersonalityModeOverride,
                readEnv(ENV_PERSONALITY_MODE),
                SERVER.personalityMode.get(),
                DEFAULT_PERSONALITY_MODE
        ));
    }

    public static ConfigUpdateResult updatePersonalityMode(String rawMode) {
        String norm = normalizePersonalityMode(rawMode);
        boolean saved = persistValue(() -> {
            SERVER.personalityMode.set(norm);
            SERVER.personalityMode.save();
        });
        boolean envSet = !readEnv(ENV_PERSONALITY_MODE).isEmpty();
        runtimePersonalityModeOverride = envSet ? norm : null;
        return new ConfigUpdateResult(saved, envSet, norm);
    }

    public static String defaultVoiceForProvider(String provider) {
        return switch (provider) {
            case "groq" -> DEFAULT_TTS_VOICE;
            case "gemini" -> DEFAULT_GEMINI_TTS_VOICE;
            case "openai" -> "am_fenrir";
            default -> "";
        };
    }

    public static ConfigUpdateResult updateTtsProviderAndVoice(String rawProvider, String rawVoice) {
        String provider = normalizeTtsProvider(rawProvider);
        String explicitVoice = stripSurroundingQuotes(trimToEmpty(rawVoice));
        String voiceToSave = explicitVoice.isEmpty() ? defaultVoiceForProvider(provider) : explicitVoice;
        boolean saved = persistValue(() -> {
            SERVER.ttsProvider.set(provider);
            SERVER.ttsVoice.set(voiceToSave);
            // Reset custom URL/model overrides when switching providers so provider defaults activate cleanly
            SERVER.ttsBaseUrl.set("");
            SERVER.ttsModel.set("");
            SERVER.ttsProvider.save();
        });
        runtimeTtsProviderOverride = hasEnvTtsProvider() ? provider : null;
        runtimeTtsVoiceOverride = !readEnv(ENV_TTS_VOICE).isEmpty() ? voiceToSave : null;
        runtimeTtsBaseUrlOverride = null;
        runtimeTtsModelOverride = null;
        String label = provider + (voiceToSave.isEmpty() ? "" : " (" + voiceToSave + ")");
        return new ConfigUpdateResult(saved, hasEnvTtsProvider(), label);
    }

    public static ConfigUpdateResult updateTtsApiKey(String rawKey) {
        String cleaned = stripSurroundingQuotes(trimToEmpty(rawKey));
        boolean saved = persistValue(() -> {
            SERVER.ttsApiKey.set(cleaned);
            SERVER.ttsApiKey.save();
        });
        boolean envSet = hasEnvTtsApiKey();
        runtimeTtsApiKeyOverride = envSet ? cleaned : null;
        return new ConfigUpdateResult(saved, envSet, maskSecret(cleaned));
    }

    public static ConfigUpdateResult clearTtsApiKey() {
        boolean saved = persistValue(() -> {
            SERVER.ttsApiKey.set("");
            SERVER.ttsApiKey.save();
        });
        runtimeTtsApiKeyOverride = null;
        return new ConfigUpdateResult(saved, hasEnvTtsApiKey(), "");
    }

    public static ConfigUpdateResult updateTtsModel(String rawModel) {
        String cleaned = stripSurroundingQuotes(trimToEmpty(rawModel));
        if (cleaned.equalsIgnoreCase("default") || cleaned.equalsIgnoreCase("reset") || cleaned.equalsIgnoreCase("clear")) {
            cleaned = "";
        }
        final String toSave = cleaned;
        boolean saved = persistValue(() -> {
            SERVER.ttsModel.set(toSave);
            SERVER.ttsModel.save();
        });
        boolean envSet = !readEnv(ENV_TTS_MODEL).isEmpty();
        runtimeTtsModelOverride = envSet ? toSave : null;
        return new ConfigUpdateResult(saved, envSet, toSave.isEmpty() ? "(provider default)" : toSave);
    }

    public static ConfigUpdateResult updateTtsBaseUrl(String rawUrl) {
        String expanded = expandTtsUrlPreset(rawUrl);
        boolean saved = persistValue(() -> {
            SERVER.ttsBaseUrl.set(expanded);
            SERVER.ttsBaseUrl.save();
        });
        boolean envSet = !readEnv(ENV_TTS_BASE_URL).isEmpty();
        runtimeTtsBaseUrlOverride = envSet ? expanded : null;
        return new ConfigUpdateResult(saved, envSet, expanded);
    }

    public static String expandTtsUrlPreset(String rawUrl) {
        String cleaned = stripSurroundingQuotes(trimToEmpty(rawUrl));
        return switch (cleaned.toLowerCase(Locale.ROOT)) {
            case "gemini" -> "https://generativelanguage.googleapis.com/v1beta";
            case "groq", "orpheus" -> "https://api.groq.com/openai/v1/audio/speech";
            case "fish" -> "https://api.fish.audio/v1/tts";
            case "cartesia" -> "https://api.cartesia.ai/tts/bytes";
            case "openai" -> "https://api.openai.com/v1";
            case "kokoro" -> "http://127.0.0.1:8880/v1";
            case "piper" -> "http://127.0.0.1:8000/v1";
            default -> stripTrailingSlashes(cleaned);
        };
    }

    public static String normalizeTtsProvider(String raw) {
        String s = stripSurroundingQuotes(trimToEmpty(raw)).toLowerCase(Locale.ROOT);
        return switch (s) {
            case "gemini", "google" -> "gemini";
            case "groq", "orpheus", "groq_orpheus" -> "groq";
            case "fish", "fishaudio", "fish_audio" -> "fish";
            case "cartesia" -> "cartesia";
            case "openai", "kokoro", "piper", "local" -> "openai";
            case "none", "off", "disabled" -> "none";
            default -> s;
        };
    }

    public static ResolvedTts resolveTts(ResolvedBackend mainBackend) {
        boolean enabled = SERVER.ttsEnabled.get();
        String provider = normalizeTtsProvider(firstNonBlank(runtimeTtsProviderOverride, readEnv(ENV_TTS_PROVIDER), SERVER.ttsProvider.get(), DEFAULT_TTS_PROVIDER));
        if (provider.equals("none") || provider.isBlank()) {
            return new ResolvedTts(false, "none", "", "", "", "", "disabled", "(off)", false);
        }

        String defaultUrl = switch (provider) {
            case "gemini" -> "https://generativelanguage.googleapis.com/v1beta";
            case "groq" -> "https://api.groq.com/openai/v1/audio/speech";
            case "fish" -> "https://api.fish.audio/v1/tts";
            case "cartesia" -> "https://api.cartesia.ai/tts/bytes";
            case "openai" -> "http://127.0.0.1:8880/v1";
            default -> "";
        };
        String defaultModel = switch (provider) {
            case "gemini" -> "gemini-2.5-flash-preview-tts";
            case "groq" -> "canopylabs/orpheus-v1-english";
            case "fish" -> "s1";
            case "cartesia" -> "sonic-3.5";
            case "openai" -> "kokoro";
            default -> "";
        };
        String defaultVoice = defaultVoiceForProvider(provider);

        String baseUrl = stripTrailingSlashes(firstNonBlank(runtimeTtsBaseUrlOverride, readEnv(ENV_TTS_BASE_URL), SERVER.ttsBaseUrl.get(), defaultUrl));
        String model = firstNonBlank(runtimeTtsModelOverride, readEnv(ENV_TTS_MODEL), SERVER.ttsModel.get(), defaultModel);
        String voice = firstNonBlank(runtimeTtsVoiceOverride, readEnv(ENV_TTS_VOICE), SERVER.ttsVoice.get(), defaultVoice);

        String liveKey = trimToEmpty(runtimeTtsApiKeyOverride);
        String envKey = readEnv(ENV_TTS_API_KEY);
        String cfgKey = trimToEmpty(SERVER.ttsApiKey.get());

        // Pick explicit TTS key candidate, ignoring obvious cross-provider key collisions (e.g. gsk_ on Gemini or AIza/AQ. on Groq)
        String explicitKey = "";
        String explicitSource = "";
        boolean ignoredMismatch = false;
        if (!liveKey.isEmpty()) {
            if (isKeyMismatchedForProvider(provider, baseUrl, liveKey)) {
                ignoredMismatch = true;
            } else {
                explicitKey = liveKey;
                explicitSource = "runtime-override (" + maskSecret(liveKey) + ")";
            }
        } else if (!envKey.isEmpty()) {
            if (isKeyMismatchedForProvider(provider, baseUrl, envKey)) {
                ignoredMismatch = true;
            } else {
                explicitKey = envKey;
                explicitSource = "env:" + ENV_TTS_API_KEY;
            }
        } else if (!cfgKey.isEmpty()) {
            if (isKeyMismatchedForProvider(provider, baseUrl, cfgKey)) {
                ignoredMismatch = true;
            } else {
                explicitKey = cfgKey;
                explicitSource = "config:" + CONFIG_FILENAME + " (" + maskSecret(cfgKey) + ")";
            }
        }

        String apiKey;
        String keySource;
        if (!explicitKey.isEmpty()) {
            apiKey = explicitKey;
            keySource = explicitSource;
        } else if (provider.equals("gemini") && mainBackend != null && mainBackend.hasApiKey()
                && mainBackend.baseUrl().contains("generativelanguage.googleapis.com")
                && !isKeyMismatchedForProvider("gemini", baseUrl, mainBackend.apiKey())) {
            // Seamlessly reuse the Gemini brain API key for Gemini TTS!
            apiKey = mainBackend.apiKey();
            keySource = ignoredMismatch ? "shared-gemini-key (ignored mismatched ttsApiKey)" : "shared-gemini-key";
        } else if (provider.equals("groq") && mainBackend != null && mainBackend.hasApiKey()
                && mainBackend.baseUrl().contains("api.groq.com")
                && !isKeyMismatchedForProvider("groq", baseUrl, mainBackend.apiKey())) {
            apiKey = mainBackend.apiKey();
            keySource = ignoredMismatch ? "shared-groq-key (ignored mismatched ttsApiKey)" : "shared-groq-key";
        } else if (provider.equals("openai") && mainBackend != null && mainBackend.hasApiKey()
                && baseUrl.contains("api.openai.com") && mainBackend.baseUrl().contains("api.openai.com")
                && !isKeyMismatchedForProvider("openai", baseUrl, mainBackend.apiKey())) {
            apiKey = mainBackend.apiKey();
            keySource = ignoredMismatch ? "shared-openai-key (ignored mismatched ttsApiKey)" : "shared-openai-key";
        } else {
            apiKey = "";
            keySource = ignoredMismatch
                    ? "mismatched key ignored — run /oracle setttskey or /oracle clearttskey"
                    : "not set";
        }

        boolean keyRequired = !isLocalOrLanEndpoint(baseUrl);
        return new ResolvedTts(
                enabled,
                provider,
                baseUrl,
                model,
                voice,
                apiKey,
                keySource,
                extractSafeHost(baseUrl),
                keyRequired
        );
    }

    /**
     * Prevents cross-provider key collisions (e.g., sending a Groq {@code gsk_} key to Google Gemini
     * or an {@code AIza}/{@code AQ.} Google key to Groq Orpheus).
     */
    public static boolean isKeyMismatchedForProvider(String provider, String baseUrl, String candidateKey) {
        if (candidateKey == null || candidateKey.isBlank() || provider == null) {
            return false;
        }
        String k = candidateKey.trim();
        if (provider.equals("gemini")) {
            return k.startsWith("gsk_") || k.startsWith("sk-");
        }
        if (provider.equals("groq")) {
            return k.startsWith("AIza") || k.startsWith("AQ.");
        }
        if (provider.equals("openai") && baseUrl != null && baseUrl.contains("api.openai.com")) {
            return k.startsWith("gsk_") || k.startsWith("AIza") || k.startsWith("AQ.");
        }
        return false;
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
        public final ModConfigSpec.BooleanValue enabled;
        public final ModConfigSpec.ConfigValue<String> sidecarUrl;
        public final ModConfigSpec.ConfigValue<String> baseUrl;
        public final ModConfigSpec.ConfigValue<String> apiKey;
        public final ModConfigSpec.ConfigValue<String> model;
        public final ModConfigSpec.IntValue requestTimeoutSeconds;
        public final ModConfigSpec.IntValue maxOutputTokens;
        public final ModConfigSpec.DoubleValue temperature;

        public final ModConfigSpec.IntValue cooldownSeconds;
        public final ModConfigSpec.IntValue maxQuestionLength;
        public final ModConfigSpec.IntValue memoryTurns;
        public final ModConfigSpec.IntValue memoryTtlMinutes;
        public final ModConfigSpec.IntValue maxConcurrentRequests;
        public final ModConfigSpec.IntValue permissionLevel;

        public final ModConfigSpec.DoubleValue raycastDistance;
        public final ModConfigSpec.DoubleValue entityRaycastDistance;
        public final ModConfigSpec.IntValue scanHorizontalRadius;
        public final ModConfigSpec.IntValue scanVerticalRadius;
        public final ModConfigSpec.IntValue maxNbtChars;
        public final ModConfigSpec.BooleanValue includeNearbyScan;
        public final ModConfigSpec.BooleanValue includeBlockEntityNbt;
        public final ModConfigSpec.BooleanValue includeNearbyEntities;
        public final ModConfigSpec.BooleanValue includeLiveRecipes;
        public final ModConfigSpec.BooleanValue enableMushroomKingdomImmersion;

        public final ModConfigSpec.ConfigValue<String> packName;
        public final ModConfigSpec.ConfigValue<String> personalityMode;
        public final ModConfigSpec.ConfigValue<String> extraSystemInstructions;

        public final ModConfigSpec.BooleanValue ttsEnabled;
        public final ModConfigSpec.ConfigValue<String> ttsProvider;
        public final ModConfigSpec.ConfigValue<String> ttsBaseUrl;
        public final ModConfigSpec.ConfigValue<String> ttsApiKey;
        public final ModConfigSpec.ConfigValue<String> ttsModel;
        public final ModConfigSpec.ConfigValue<String> ttsVoice;
        public final ModConfigSpec.IntValue ttsMaxChars;
        public final ModConfigSpec.IntValue ttsTimeoutSeconds;

        public final ModConfigSpec.IntValue adminMaxActionsPerTurn;
        public final ModConfigSpec.IntValue adminMaxSpawnCount;

        Server(ModConfigSpec.Builder builder) {
            builder.comment(
                    "Synota Frontier Oracle server configuration (NeoForge 1.21.1).",
                    "SECURITY: Registered as ModConfig.Type.COMMON so NeoForge ConfigSync NEVER transmits secrets to connecting clients.",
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
                    .comment("Model name for the configured backend (Gemini 3.x: gemini-3.5-flash-lite [15 RPM default], gemini-3.8-flash [5 RPM deeper reasoning], gemini-3.1-flash-lite [15 RPM]; Ollama: qwen2.5:7b; Groq: llama-3.3-70b-versatile; OpenAI: gpt-4o-mini). Overridden by SYNOTA_ORACLE_MODEL.")
                    .define("model", DEFAULT_MODEL);
            requestTimeoutSeconds = builder
                    .comment("HTTP request timeout in seconds.")
                    .defineInRange("requestTimeoutSeconds", 30, 5, 120);
            maxOutputTokens = builder
                    .comment("Maximum tokens requested from the AI model per answer (1024 gives reasoning models like gemini-3.5-flash-lite / gemini-3.8-flash headroom while the prompt keeps chat replies concise).")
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
            enableMushroomKingdomImmersion = builder
                    .comment("Enable optional Super Mario 64 Mushroom Kingdom immersion mode when mario64_dimension is installed (disabled by default in Synota 2.0 NeoForge 1.21.1).")
                    .define("enableMushroomKingdomImmersion", false);
            builder.pop();

            builder.push("prompt");
            packName = builder
                    .comment("Display name of this modpack injected into Verity's system prompt.")
                    .define("packName", "ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods");
            personalityMode = builder
                    .comment(
                            "Verity companion personality mode (overridden by SYNOTA_ORACLE_PERSONALITY_MODE):",
                            "  verity   (default) = calm, patient, dryly articulate, subtly attached with quiet eerie karma dialogue quirks (strictly dialogue-only, zero griefing!).",
                            "  friendly           = warm, calm, helpful companion with zero eerie remarks."
                    )
                    .define("personalityMode", DEFAULT_PERSONALITY_MODE);
            extraSystemInstructions = builder
                    .comment("Optional extra house rules or server-specific hints appended to Verity's system prompt.")
                    .define("extraSystemInstructions", "");
            builder.pop();

            builder.push("voice");
            ttsEnabled = builder
                    .comment("Enable spoken Verity voice replies (synthesized server-side or via Proxmox sidecar and streamed safely to clients). Set false for silent HUD/chat only.")
                    .define("ttsEnabled", true);
            ttsProvider = builder
                    .comment(
                            "Direct-mode TTS provider when not using oracle-service/ sidecar TTS (overridden by SYNOTA_ORACLE_TTS_PROVIDER).",
                            "Options: groq (DEFAULT — Groq Orpheus canopylabs/orpheus-v1-english, voice daniel), gemini (Charon, reuses your Gemini key!), openai (Kokoro am_fenrir / Piper / OpenAI TTS), cartesia (sonic-3.5), fish (Fish Audio), none."
                    )
                    .define("ttsProvider", DEFAULT_TTS_PROVIDER);
            ttsBaseUrl = builder
                    .comment(
                            "Optional custom TTS endpoint URL (leave blank to use provider default). Overridden by SYNOTA_ORACLE_TTS_BASE_URL.",
                            "Examples: https://api.groq.com/openai/v1/audio/speech, https://api.fish.audio/v1/tts, https://api.cartesia.ai/tts/bytes, http://127.0.0.1:8880/v1 (Kokoro-FastAPI)."
                    )
                    .define("ttsBaseUrl", "");
            ttsApiKey = builder
                    .comment("Dedicated TTS API key (required for default Groq Orpheus via /oracle setttskey <groq-key> unless brain is also Groq; optional for Gemini when brain is Gemini and optional for local Kokoro/Piper). Overridden by SYNOTA_ORACLE_TTS_API_KEY.")
                    .define("ttsApiKey", "");
            ttsModel = builder
                    .comment("TTS model ID (leave blank for provider default: canopylabs/orpheus-v1-english, gemini-2.5-flash-preview-tts [or gemini-3.8-flash-lite-tts / gemini-3.8-flash-tts / gemini-3.1-flash-tts], s1, sonic-3.5, or kokoro/tts-1). Overridden by SYNOTA_ORACLE_TTS_MODEL.")
                    .define("ttsModel", "");
            ttsVoice = builder
                    .comment("Voice name or custom voice/reference ID (Groq Orpheus 'daniel' default / 'austin'/'troy'/'autumn'/'diana'/'hannah', Gemini 'Charon', Kokoro 'am_fenrir', Fish Audio reference_id UUID, Cartesia voice UUID). Overridden by SYNOTA_ORACLE_TTS_VOICE.")
                    .define("ttsVoice", DEFAULT_TTS_VOICE);
            ttsMaxChars = builder
                    .comment("Maximum spoken characters sent to TTS per answer (keeps voice replies snappy and low-bandwidth).")
                    .defineInRange("ttsMaxChars", 480, 120, 1200);
            ttsTimeoutSeconds = builder
                    .comment("HTTP timeout in seconds for TTS voice synthesis.")
                    .defineInRange("ttsTimeoutSeconds", 25, 5, 90);
            builder.pop();

            builder.push("admin");
            adminMaxActionsPerTurn = builder
                    .comment("Maximum number of admin world actions (commands, spawns, orbital strikes) Verity can execute from a single authorized Verity Admin prompt.")
                    .defineInRange("adminMaxActionsPerTurn", 10, 1, 25);
            adminMaxSpawnCount = builder
                    .comment("Safety cap on the number of entities spawned by a single Verity Admin swarm-spawn action (prevents accidental server crashes while allowing 100+ mob swarms).")
                    .defineInRange("adminMaxSpawnCount", 200, 1, 500);
            builder.pop();
        }
    }
}
