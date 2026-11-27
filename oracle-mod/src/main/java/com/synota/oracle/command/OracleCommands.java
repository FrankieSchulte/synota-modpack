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
 * Registers server-side {@code /ask <question>} and {@code /oracle <ask|inspect|clear|status|help>} commands.
 */
public final class OracleCommands {
    private OracleCommands() {}

    public static void register(
            CommandDispatcher<CommandSourceStack> dispatcher,
            ConversationMemory memory,
            OracleHttpClient httpClient
    ) {
        // Primary player-friendly command: /ask <question>
        dispatcher.register(
                Commands.literal("ask")
                        .requires(src -> hasOraclePermission(src))
                        .then(Commands.argument("question", StringArgumentType.greedyString())
                                .executes(ctx -> handleAsk(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "question"),
                                        memory,
                                        httpClient
                                )))
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            OracleChatFormatter.sendHelp(player);
                            return 1;
                        })
        );

        // Management & inspection namespace: /oracle ...
        dispatcher.register(
                Commands.literal("oracle")
                        .requires(src -> hasOraclePermission(src))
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
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();
                                    int turns = memory.getTurnCount(player.getUUID(), System.currentTimeMillis());
                                    OracleChatFormatter.sendStatusReport(player, backend, turns);
                                    return 1;
                                }))
                        .then(Commands.literal("help")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    OracleChatFormatter.sendHelp(player);
                                    return 1;
                                }))
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            OracleChatFormatter.sendHelp(player);
                            return 1;
                        })
        );
    }

    private static boolean hasOraclePermission(CommandSourceStack source) {
        int required = OracleConfig.SERVER.permissionLevel.get();
        return source.hasPermission(required);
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
            OracleChatFormatter.sendError(
                    player,
                    "Oracle backend is not configured yet. Set " + OracleConfig.ENV_API_KEY
                            + " (or edit config/" + OracleConfig.CONFIG_FILENAME + ") for " + backend.endpointHost() + "."
            );
            return 0;
        }

        UUID playerId = player.getUUID();
        long nowMs = System.currentTimeMillis();
        boolean bypassCooldown = player.hasPermissions(2);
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
                        OracleChatFormatter.sendAnswer(online, snapshot, response);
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
