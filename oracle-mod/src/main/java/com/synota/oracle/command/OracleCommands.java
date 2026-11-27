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
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/**
 * Registers server-side {@code /ask <question>} and
 * {@code /oracle <ask|inspect|clear|status|help|setkey|clearkey|setmodel|seturl>} commands.
 *
 * <p>Security: OP config subcommands ({@code permissionLevel = 2}) reply strictly to the sender
 * via {@link CommandSourceStack#sendSystemMessage} (never broadcast to other players and never
 * print full API keys to chat or logs).
 */
public final class OracleCommands {
    private static final int OP_PERMISSION_LEVEL = 2;

    private OracleCommands() {}

    public static void register(
            CommandDispatcher<CommandSourceStack> dispatcher,
            ConversationMemory memory,
            OracleHttpClient httpClient
    ) {
        // Primary player-friendly command: /ask <question>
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
                        .then(Commands.literal("inspect")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    WorldContextSnapshot snapshot = WorldContextCollector.capture(player);
                                    OracleChatFormatter.sendInspectReport(player, snapshot);
                                    return 1;
                                }))
                        .then(Commands.literal("more")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    List<String> page = memory.pollOverflowPage(player.getUUID(), OracleChatFormatter.OVERFLOW_PAGE_SIZE);
                                    if (page.isEmpty()) {
                                        OracleChatFormatter.sendInfo(player, "No additional lines left from your last Oracle reply.");
                                        return 0;
                                    }
                                    int remaining = memory.getRemainingOverflowCount(player.getUUID());
                                    OracleChatFormatter.sendOverflowPage(player, page, remaining);
                                    return 1;
                                }))
                        .then(Commands.literal("clear")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    boolean cleared = memory.clear(player.getUUID());
                                    OracleChatFormatter.sendInfo(
                                            player,
                                            cleared
                                                    ? "Cleared your Oracle conversation memory."
                                                    : "Your Oracle conversation memory is already empty."
                                    );
                                    return 1;
                                }))
                        .then(Commands.literal("status")
                                .executes(ctx -> {
                                    CommandSourceStack src = ctx.getSource();
                                    OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();
                                    int turns = 0;
                                    if (src.getEntity() instanceof ServerPlayer sp) {
                                        turns = memory.getTurnCount(sp.getUUID(), System.currentTimeMillis());
                                    }
                                    OracleChatFormatter.sendStatusReport(src, backend, turns);
                                    return 1;
                                }))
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

    private static int handleSetKey(CommandSourceStack source, String rawKey) {
        String trimmed = rawKey == null ? "" : rawKey.trim();
        if (trimmed.isEmpty()) {
            OracleChatFormatter.sendPrivateError(source, "Usage: /oracle setkey <apiKey> (or /oracle clearkey to remove it).");
            return 0;
        }
        OracleConfig.ConfigUpdateResult result = OracleConfig.updateApiKey(trimmed);
        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();

        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Oracle API key saved (" + result.maskedValue() + ") · Model: " + backend.model()
                        + " · Host: " + backend.endpointHost() + " — run /ask to test!"
        );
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
                "Cleared saved Oracle API key from config/" + OracleConfig.CONFIG_FILENAME + "."
        );
        if (result.envVarPresent()) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Note: " + OracleConfig.ENV_API_KEY + " environment variable is still set on this process and will be used."
            );
        }
        return 1;
    }

    private static int handleSetModel(CommandSourceStack source, String rawModel) {
        String trimmed = rawModel == null ? "" : rawModel.trim();
        if (trimmed.isEmpty()) {
            OracleChatFormatter.sendPrivateError(source, "Usage: /oracle setmodel <model> (e.g., gemini-2.5-flash, qwen2.5:7b, gpt-4o-mini).");
            return 0;
        }
        OracleConfig.ConfigUpdateResult result = OracleConfig.updateModel(trimmed);
        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();

        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Oracle model updated to '" + result.maskedValue() + "' (Host: " + backend.endpointHost() + ")."
        );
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
                "Oracle base URL updated to " + result.maskedValue() + " (Model: " + backend.model() + ")."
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

    private static int handleAsk(
            CommandSourceStack source,
            String rawQuestion,
            ConversationMemory memory,
            OracleHttpClient httpClient
    ) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        if (!OracleConfig.SERVER.enabled.get()) {
            OracleChatFormatter.sendError(player, "The Frontier Oracle is currently disabled in synota_oracle-server.toml.");
            return 0;
        }

        String question = rawQuestion == null ? "" : rawQuestion.trim();
        if (question.isEmpty()) {
            OracleChatFormatter.sendError(player, "Please provide a question, e.g. /ask why isn't my smeltery forming?");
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
                    ? "Run /oracle setkey <your-api-key> (or set " + OracleConfig.ENV_API_KEY + ") to start testing immediately!"
                    : "Ask a server admin to set " + OracleConfig.ENV_API_KEY + " (or edit config/" + OracleConfig.CONFIG_FILENAME + ").";
            OracleChatFormatter.sendError(
                    player,
                    "Oracle backend is not configured yet for " + backend.endpointHost() + ". " + setupHint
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

        // Capture live world context strictly on the server thread before dispatching async HTTP
        WorldContextSnapshot snapshot;
        try {
            snapshot = WorldContextCollector.capture(player);
        } catch (Exception ex) {
            memory.releaseSlot(playerId, true);
            SynotaOracle.LOGGER.error("[Synota Oracle] Failed to capture world context for {}", player.getGameProfile().getName(), ex);
            OracleChatFormatter.sendError(player, "Failed to inspect world context. Check server logs.");
            return 0;
        }

        List<ConversationMemory.Turn> history = memory.snapshotHistory(playerId, nowMs);
        OracleChatFormatter.sendThinking(player, snapshot);

        MinecraftServer server = player.getServer();
        if (server == null) {
            memory.releaseSlot(playerId, true);
            return 0;
        }

        httpClient.askAsync(backend, question, snapshot, history).whenComplete((response, throwable) -> {
            long finishedMs = System.currentTimeMillis();
            if (throwable != null || response == null) {
                memory.releaseSlot(playerId, true);
                SynotaOracle.LOGGER.warn("[Synota Oracle] Unexpected async failure", throwable);
                server.execute(() -> {
                    ServerPlayer online = server.getPlayerList().getPlayer(playerId);
                    if (online != null && !online.hasDisconnected()) {
                        OracleChatFormatter.sendError(online, "Unexpected Oracle error. Check server logs.");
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
                    }
                });
            } else {
                memory.releaseSlot(playerId, response.refundCooldown());
                server.execute(() -> {
                    ServerPlayer online = server.getPlayerList().getPlayer(playerId);
                    if (online != null && !online.hasDisconnected()) {
                        OracleChatFormatter.sendError(online, response.errorMessage());
                    }
                });
            }
        });

        return 1;
    }
}
