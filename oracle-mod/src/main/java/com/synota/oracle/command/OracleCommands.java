package com.synota.oracle.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.synota.oracle.SynotaOracle;
import com.synota.oracle.chat.OracleChatFormatter;
import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.context.WorldContextCollector;
import com.synota.oracle.context.WorldContextSnapshot;
import com.synota.oracle.http.OracleHttpClient;
import com.synota.oracle.memory.ConversationMemory;
import com.synota.oracle.network.OracleNetwork;
import com.synota.oracle.network.VerityStatePacket;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Registers server-side {@code /verity ...}, {@code /ask <question>}, and {@code /oracle ...} commands,
 * coordinating Verity's animated yellow smiley HUD &amp; chunked voice playback via {@link OracleNetwork}.
 */
public final class OracleCommands {
    private static final int OP_PERMISSION_LEVEL = 2;
    private static final AtomicInteger STREAM_ID_GEN = new AtomicInteger(1);

    private OracleCommands() {}

    public static void register(
            CommandDispatcher<CommandSourceStack> dispatcher,
            ConversationMemory memory,
            OracleHttpClient httpClient
    ) {
        // Primary player-friendly shortcut: /ask <question>
        dispatcher.register(
                Commands.literal("ask")
                        .requires(OracleCommands::hasOraclePermission)
                        .then(Commands.argument("question", StringArgumentType.greedyString())
                                .executes(ctx -> handleAsk(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "question"),
                                        memory,
                                        httpClient
                                )))
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            OracleChatFormatter.sendHelp(src, src.hasPermission(OP_PERMISSION_LEVEL));
                            return 1;
                        })
        );

        // Friendly Verity command namespace: /verity <question|stop|mute|inspect|more|clear|status|help>
        dispatcher.register(
                Commands.literal("verity")
                        .requires(OracleCommands::hasOraclePermission)
                        .then(Commands.literal("stop")
                                .executes(ctx -> handleStopVoice(ctx.getSource())))
                        .then(Commands.literal("mute")
                                .executes(ctx -> handleToggleMute(ctx.getSource())))
                        .then(Commands.literal("inspect")
                                .executes(ctx -> handleInspect(ctx.getSource())))
                        .then(Commands.literal("more")
                                .executes(ctx -> handleMore(ctx.getSource(), memory)))
                        .then(Commands.literal("clear")
                                .executes(ctx -> handleClear(ctx.getSource(), memory)))
                        .then(Commands.literal("status")
                                .executes(ctx -> handleStatus(ctx.getSource(), memory)))
                        .then(Commands.literal("help")
                                .executes(ctx -> {
                                    CommandSourceStack src = ctx.getSource();
                                    OracleChatFormatter.sendHelp(src, src.hasPermission(OP_PERMISSION_LEVEL));
                                    return 1;
                                }))
                        .then(Commands.argument("question", StringArgumentType.greedyString())
                                .executes(ctx -> handleAsk(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "question"),
                                        memory,
                                        httpClient
                                )))
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            OracleChatFormatter.sendHelp(src, src.hasPermission(OP_PERMISSION_LEVEL));
                            return 1;
                        })
        );

        // Management, inspection & OP live-testing namespace: /oracle ...
        dispatcher.register(
                Commands.literal("oracle")
                        .requires(OracleCommands::hasOraclePermission)
                        .then(Commands.literal("ask")
                                .then(Commands.argument("question", StringArgumentType.greedyString())
                                        .executes(ctx -> handleAsk(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "question"),
                                                memory,
                                                httpClient
                                        ))))
                        .then(Commands.literal("stop")
                                .executes(ctx -> handleStopVoice(ctx.getSource())))
                        .then(Commands.literal("mute")
                                .executes(ctx -> handleToggleMute(ctx.getSource())))
                        .then(Commands.literal("inspect")
                                .executes(ctx -> handleInspect(ctx.getSource())))
                        .then(Commands.literal("more")
                                .executes(ctx -> handleMore(ctx.getSource(), memory)))
                        .then(Commands.literal("clear")
                                .executes(ctx -> handleClear(ctx.getSource(), memory)))
                        .then(Commands.literal("status")
                                .executes(ctx -> handleStatus(ctx.getSource(), memory)))
                        .then(Commands.literal("setkey")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.argument("apiKey", StringArgumentType.greedyString())
                                        .executes(ctx -> handleSetKey(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "apiKey")
                                        ))))
                        .then(Commands.literal("clearkey")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .executes(ctx -> handleClearKey(ctx.getSource())))
                        .then(Commands.literal("models")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .executes(ctx -> handleListModels(ctx.getSource(), httpClient)))
                        .then(Commands.literal("setmodel")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.argument("model", StringArgumentType.greedyString())
                                        .executes(ctx -> handleSetModel(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "model")
                                        ))))
                        .then(Commands.literal("seturl")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.argument("baseUrl", StringArgumentType.greedyString())
                                        .executes(ctx -> handleSetUrl(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "baseUrl")
                                        ))))
                        .then(Commands.literal("voice")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.literal("on")
                                        .executes(ctx -> handleVoiceToggle(ctx.getSource(), true)))
                                .then(Commands.literal("off")
                                        .executes(ctx -> handleVoiceToggle(ctx.getSource(), false))))
                        .then(Commands.literal("setvoice")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.argument("provider", StringArgumentType.word())
                                        .executes(ctx -> handleSetVoice(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "provider"),
                                                ""
                                        ))
                                        .then(Commands.argument("voiceId", StringArgumentType.greedyString())
                                                .executes(ctx -> handleSetVoice(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "provider"),
                                                        StringArgumentType.getString(ctx, "voiceId")
                                                )))))
                        .then(Commands.literal("setttskey")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.argument("apiKey", StringArgumentType.greedyString())
                                        .executes(ctx -> handleSetTtsKey(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "apiKey")
                                        ))))
                        .then(Commands.literal("setttsurl")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.argument("url", StringArgumentType.greedyString())
                                        .executes(ctx -> handleSetTtsUrl(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "url")
                                        ))))
                        .then(Commands.literal("help")
                                .executes(ctx -> {
                                    CommandSourceStack src = ctx.getSource();
                                    OracleChatFormatter.sendHelp(src, src.hasPermission(OP_PERMISSION_LEVEL));
                                    return 1;
                                }))
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            OracleChatFormatter.sendHelp(src, src.hasPermission(OP_PERMISSION_LEVEL));
                            return 1;
                        })
        );
    }

    private static boolean hasOraclePermission(CommandSourceStack source) {
        int required = OracleConfig.SERVER.permissionLevel.get();
        return source.hasPermission(required);
    }

    private static int handleStopVoice(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        OracleNetwork.sendToPlayerIfPresent(player, new VerityStatePacket(VerityStatePacket.Action.STOP_AUDIO, 0, "", false));
        OracleChatFormatter.sendInfo(player, "Stopped Verity's current voice playback.");
        return 1;
    }

    private static int handleToggleMute(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!OracleNetwork.hasClientMod(player)) {
            OracleChatFormatter.sendInfo(player, "Verity's client voice/HUD mod isn't installed on your client (chat-only mode).");
            return 0;
        }
        OracleNetwork.sendToPlayerIfPresent(player, new VerityStatePacket(VerityStatePacket.Action.TOGGLE_MUTE, 0, "", false));
        return 1;
    }

    private static int handleInspect(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        WorldContextSnapshot snapshot = WorldContextCollector.capture(player);
        OracleChatFormatter.sendInspectReport(player, snapshot);
        return 1;
    }

    private static int handleMore(CommandSourceStack source, ConversationMemory memory) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        List<String> page = memory.pollOverflowPage(player.getUUID(), OracleChatFormatter.OVERFLOW_PAGE_SIZE);
        if (page.isEmpty()) {
            OracleChatFormatter.sendInfo(player, "No additional lines left from Verity's last reply.");
            return 0;
        }
        int remaining = memory.getRemainingOverflowCount(player.getUUID());
        OracleChatFormatter.sendOverflowPage(player, page, remaining);
        return 1;
    }

    private static int handleClear(CommandSourceStack source, ConversationMemory memory) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        boolean cleared = memory.clear(player.getUUID());
        OracleChatFormatter.sendInfo(
                player,
                cleared
                        ? "Cleared your conversation memory with Verity!"
                        : "Your conversation memory with Verity is already fresh."
        );
        return 1;
    }

    private static int handleStatus(CommandSourceStack source, ConversationMemory memory) {
        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();
        OracleConfig.ResolvedTts tts = OracleConfig.resolveTts(backend);
        int turns = 0;
        if (source.getEntity() instanceof ServerPlayer sp) {
            turns = memory.getTurnCount(sp.getUUID(), System.currentTimeMillis());
        }
        OracleChatFormatter.sendStatusReport(source, backend, tts, turns);
        return 1;
    }

    private static int handleSetKey(CommandSourceStack source, String rawKey) {
        String trimmed = rawKey == null ? "" : rawKey.trim();
        if (trimmed.isEmpty()) {
            OracleChatFormatter.sendPrivateError(source, "Usage: /oracle setkey <apiKey> (or /oracle clearkey to remove it).");
            return 0;
        }
        OracleConfig.ConfigUpdateResult result = OracleConfig.updateApiKey(trimmed);
        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();
        OracleConfig.ResolvedTts tts = OracleConfig.resolveTts(backend);

        OracleChatFormatter.sendPrivateSuccess(
                source,
                "API key saved (" + result.maskedValue() + ") · Brain: " + backend.model()
                        + " · Voice: " + (tts.isReadyForDirectSynthesis() ? tts.provider() + "/" + tts.voice() : "off")
                        + " — try /verity hi!"
        );
        if (backend.isRetiredGemini25Model()) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Note: Your config still has retired '" + backend.model()
                            + "' (causes HTTP 404 on new Gemini keys). Run /oracle setmodel gemini-3.5-flash-lite (15 RPM) or /oracle models!"
            );
        }
        if (!result.savedToDisk()) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Note: Could not flush config/" + OracleConfig.CONFIG_FILENAME + " to disk; key is active in memory."
            );
        }
        if (result.envVarPresent()) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Note: " + OracleConfig.ENV_API_KEY + " env var is set on this server — your new key is active as a live runtime override until restart or /oracle clearkey."
            );
        }
        return 1;
    }

    private static int handleClearKey(CommandSourceStack source) {
        OracleConfig.ConfigUpdateResult result = OracleConfig.clearApiKey();
        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Cleared saved API key from config/" + OracleConfig.CONFIG_FILENAME + "."
        );
        if (result.envVarPresent()) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Note: " + OracleConfig.ENV_API_KEY + " environment variable is still set on this process and will be used."
            );
        }
        return 1;
    }

    private static int handleListModels(CommandSourceStack source, OracleHttpClient httpClient) {
        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();
        if (backend.baseUrl() == null || backend.baseUrl().isBlank()) {
            OracleChatFormatter.sendPrivateError(source, "No baseUrl configured. Run /oracle seturl gemini (or http(s)://...) first.");
            return 0;
        }
        if (backend.mode() == OracleConfig.BackendMode.DIRECT && backend.apiKeyRequired() && !backend.hasApiKey()) {
            OracleChatFormatter.sendPrivateError(
                    source,
                    "No API key set for " + backend.endpointHost() + ". Run /oracle setkey <apiKey> first."
            );
            return 0;
        }

        OracleChatFormatter.sendPrivateNote(source, "Querying live models from " + backend.endpointHost() + " ...");

        MinecraftServer server = source.getServer();
        UUID callerUuid = (source.getEntity() instanceof ServerPlayer sp) ? sp.getUUID() : null;

        httpClient.listModelsAsync(backend).whenComplete((result, throwable) -> {
            server.execute(() -> {
                CommandSourceStack replyTarget;
                if (callerUuid != null) {
                    ServerPlayer online = server.getPlayerList().getPlayer(callerUuid);
                    if (online == null || online.hasDisconnected()) {
                        return;
                    }
                    replyTarget = online.createCommandSourceStack();
                } else {
                    replyTarget = source;
                }

                if (throwable != null || result == null) {
                    SynotaOracle.LOGGER.warn("[Verity] Unexpected failure during /oracle models", throwable);
                    OracleChatFormatter.sendPrivateError(replyTarget, "Model lookup failed unexpectedly. Check server logs.");
                    return;
                }
                OracleChatFormatter.sendModelList(replyTarget, backend, result);
            });
        });
        return 1;
    }

    private static int handleSetModel(CommandSourceStack source, String rawModel) {
        String trimmed = rawModel == null ? "" : rawModel.trim();
        if (trimmed.isEmpty()) {
            OracleChatFormatter.sendPrivateError(
                    source,
                    "Usage: /oracle setmodel <model> (e.g., gemini-3.5-flash-lite, gemini-3.8-flash, gemini-3.1-flash-lite, qwen2.5:7b)."
            );
            return 0;
        }
        OracleConfig.ConfigUpdateResult result = OracleConfig.updateModel(trimmed);
        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();

        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Brain model updated to '" + result.maskedValue() + "' (Host: " + backend.endpointHost() + ")."
        );
        if (backend.isRetiredGemini25Model()) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Warning: Google retired 'gemini-2.5-flash' for new keys (HTTP 404). Prefer gemini-3.5-flash-lite (15 RPM) or gemini-3.8-flash (5 RPM)."
            );
        }
        if (result.envVarPresent()) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Note: " + OracleConfig.ENV_MODEL + " env var is set — your new model is active as a live runtime override until restart."
            );
        }
        return 1;
    }

    private static int handleSetUrl(CommandSourceStack source, String rawUrl) {
        String expanded = OracleConfig.expandBaseUrlPreset(rawUrl);
        if (!OracleConfig.isValidHttpUrl(expanded)) {
            OracleChatFormatter.sendPrivateError(
                    source,
                    "Invalid URL. Provide http(s)://... or a preset: gemini, ollama, groq, openai, openrouter."
            );
            return 0;
        }
        OracleConfig.ConfigUpdateResult result = OracleConfig.updateBaseUrl(expanded);
        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();

        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Brain base URL updated to " + result.maskedValue() + " (Model: " + backend.model() + ")."
        );
        if (backend.mode() == OracleConfig.BackendMode.SIDECAR) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Note: Sidecar mode is currently active (" + backend.endpointHost() + "); direct baseUrl applies only when sidecarUrl / "
                            + OracleConfig.ENV_SIDECAR_URL + " is unset."
            );
        } else if (result.envVarPresent()) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Note: " + OracleConfig.ENV_BASE_URL + " env var is set — your new URL is active as a live runtime override until restart."
            );
        }
        return 1;
    }

    private static int handleVoiceToggle(CommandSourceStack source, boolean enabled) {
        OracleConfig.updateTtsEnabled(enabled);
        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Verity server-side voice synthesis is now " + (enabled ? "ON" : "OFF") + "."
        );
        return 1;
    }

    private static int handleSetVoice(CommandSourceStack source, String rawProvider, String rawVoice) {
        String norm = OracleConfig.normalizeTtsProvider(rawProvider);
        if (!norm.equals("gemini") && !norm.equals("fish") && !norm.equals("cartesia") && !norm.equals("openai") && !norm.equals("none")) {
            OracleChatFormatter.sendPrivateError(source, "Unknown TTS provider '" + rawProvider + "'. Use: gemini, fish, cartesia, openai, or none.");
            return 0;
        }
        OracleConfig.ConfigUpdateResult res = OracleConfig.updateTtsProviderAndVoice(norm, rawVoice);
        OracleConfig.ResolvedTts tts = OracleConfig.resolveTts(OracleConfig.resolveBackend());
        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Verity voice set to " + res.maskedValue() + " (host=" + tts.endpointHost() + ", key=" + tts.apiKeySource() + ")."
        );
        if (tts.apiKeyRequired() && !tts.hasApiKey()) {
            OracleChatFormatter.sendPrivateNote(source, "Reminder: Set a TTS key via /oracle setttskey <apiKey> (or SYNOTA_ORACLE_TTS_API_KEY) for " + tts.provider() + ".");
        }
        return 1;
    }

    private static int handleSetTtsKey(CommandSourceStack source, String rawKey) {
        String trimmed = rawKey == null ? "" : rawKey.trim();
        if (trimmed.isEmpty()) {
            OracleChatFormatter.sendPrivateError(source, "Usage: /oracle setttskey <apiKey>");
            return 0;
        }
        OracleConfig.ConfigUpdateResult res = OracleConfig.updateTtsApiKey(trimmed);
        OracleChatFormatter.sendPrivateSuccess(source, "Verity TTS API key saved (" + res.maskedValue() + ").");
        return 1;
    }

    private static int handleSetTtsUrl(CommandSourceStack source, String rawUrl) {
        String expanded = OracleConfig.expandTtsUrlPreset(rawUrl);
        if (!OracleConfig.isValidHttpUrl(expanded)) {
            OracleChatFormatter.sendPrivateError(source, "Invalid URL. Provide http(s)://... or preset: gemini, fish, cartesia, openai, kokoro, piper.");
            return 0;
        }
        OracleConfig.ConfigUpdateResult res = OracleConfig.updateTtsBaseUrl(expanded);
        OracleChatFormatter.sendPrivateSuccess(source, "Verity TTS URL updated to " + res.maskedValue() + ".");
        return 1;
    }

    private static int handleAsk(
            CommandSourceStack source,
            String rawQuestion,
            ConversationMemory memory,
            OracleHttpClient httpClient
    ) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        if (!OracleConfig.SERVER.enabled.get()) {
            OracleChatFormatter.sendError(player, "Verity is currently disabled in synota_oracle-server.toml.");
            return 0;
        }

        String question = rawQuestion == null ? "" : rawQuestion.trim();
        if (question.isEmpty()) {
            OracleChatFormatter.sendError(player, "Ask me anything! Try: /verity why isn't my smeltery forming?");
            return 0;
        }

        int maxLen = OracleConfig.SERVER.maxQuestionLength.get();
        if (question.length() > maxLen) {
            OracleChatFormatter.sendError(player, "Question is too long (" + question.length() + "/" + maxLen + " chars).");
            return 0;
        }

        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();
        if (!backend.isReady()) {
            String setupHint = player.hasPermissions(OP_PERMISSION_LEVEL)
                    ? "Run /oracle setkey <your-api-key> (or set " + OracleConfig.ENV_API_KEY + ") to wake Verity up!"
                    : "Ask a server admin to set " + OracleConfig.ENV_API_KEY + " (or edit config/" + OracleConfig.CONFIG_FILENAME + ").";
            OracleChatFormatter.sendError(
                    player,
                    "Verity's AI backend isn't configured yet for " + backend.endpointHost() + ". " + setupHint
            );
            return 0;
        }

        UUID playerId = player.getUUID();
        long nowMs = System.currentTimeMillis();
        boolean bypassCooldown = player.hasPermissions(OP_PERMISSION_LEVEL);
        ConversationMemory.RequestSlotResult slot = memory.tryAcquireSlot(playerId, nowMs, bypassCooldown);
        if (!slot.allowed()) {
            OracleChatFormatter.sendError(player, slot.rejectReason());
            return 0;
        }

        WorldContextSnapshot snapshot;
        try {
            snapshot = WorldContextCollector.capture(player);
        } catch (Exception ex) {
            memory.releaseSlot(playerId, true);
            SynotaOracle.LOGGER.error("[Verity] Failed to capture world context for {}", player.getGameProfile().getName(), ex);
            OracleChatFormatter.sendError(player, "Failed to inspect world context. Check server logs.");
            return 0;
        }

        int streamId = STREAM_ID_GEN.getAndIncrement();
        boolean clientCanPlayAudio = OracleNetwork.hasClientMod(player);
        OracleConfig.ResolvedTts tts = OracleConfig.resolveTts(backend);
        List<ConversationMemory.Turn> history = memory.snapshotHistory(playerId, nowMs);

        OracleChatFormatter.sendThinking(player, snapshot);
        String thinkingCaption = snapshot.primaryFocusLabel() != null
                ? "Checking " + snapshot.primaryFocusLabel() + "..."
                : "Thinking...";
        OracleNetwork.sendToPlayerIfPresent(
                player,
                new VerityStatePacket(VerityStatePacket.Action.THINKING, streamId, thinkingCaption, false)
        );

        MinecraftServer server = player.getServer();
        if (server == null) {
            memory.releaseSlot(playerId, true);
            return 0;
        }

        httpClient.askAsync(backend, tts, clientCanPlayAudio, question, snapshot, history).whenComplete((response, throwable) -> {
            long finishedMs = System.currentTimeMillis();
            if (throwable != null || response == null) {
                memory.releaseSlot(playerId, true);
                SynotaOracle.LOGGER.warn("[Verity] Unexpected async failure", throwable);
                server.execute(() -> {
                    ServerPlayer online = server.getPlayerList().getPlayer(playerId);
                    if (online != null && !online.hasDisconnected()) {
                        OracleNetwork.sendToPlayerIfPresent(online, new VerityStatePacket(VerityStatePacket.Action.IDLE, streamId, "", false));
                        OracleChatFormatter.sendError(online, "Oops! Something went wrong — check server logs.");
                    }
                });
                return;
            }

            if (response.success()) {
                memory.recordExchange(playerId, question, response.answer(), finishedMs);
                memory.releaseSlot(playerId, false);
                server.execute(() -> {
                    ServerPlayer online = server.getPlayerList().getPlayer(playerId);
                    if (online != null && !online.hasDisconnected()) {
                        OracleChatFormatter.sendAnswer(online, snapshot, response, memory);
                        String subtitle = response.spokenText().isBlank() ? response.answer() : response.spokenText();
                        OracleNetwork.sendToPlayerIfPresent(
                                online,
                                new VerityStatePacket(VerityStatePacket.Action.SPEAKING_TEXT, streamId, subtitle, response.hasAudio())
                        );
                        if (response.hasAudio()) {
                            OracleNetwork.sendAudioToPlayer(online, streamId, response.audioUlaw16k(), response.audioSampleRate());
                        }
                    }
                });
            } else {
                memory.releaseSlot(playerId, response.refundCooldown());
                server.execute(() -> {
                    ServerPlayer online = server.getPlayerList().getPlayer(playerId);
                    if (online != null && !online.hasDisconnected()) {
                        OracleNetwork.sendToPlayerIfPresent(online, new VerityStatePacket(VerityStatePacket.Action.IDLE, streamId, "", false));
                        OracleChatFormatter.sendError(online, response.errorMessage());
                    }
                });
            }
        });

        return 1;
    }
}
