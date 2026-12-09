package com.synota.oracle.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.synota.oracle.SynotaOracle;
import com.synota.oracle.admin.VerityAdminExecutor;
import com.synota.oracle.admin.VerityAdminManager;
import com.synota.oracle.chat.OracleChatFormatter;
import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.context.WorldContextCollector;
import com.synota.oracle.context.WorldContextSnapshot;
import com.synota.oracle.entity.VerityCompanionManager;
import com.synota.oracle.entity.VerityEntity;
import com.synota.oracle.http.OracleHttpClient;
import com.synota.oracle.memory.ConversationMemory;
import com.synota.oracle.memory.VerityPlayerData;
import com.synota.oracle.network.OracleNetwork;
import com.synota.oracle.network.VerityStatePacket;
import com.synota.oracle.prompt.VerityReplyParser;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Registers server-side {@code /verity ...}, {@code /ask <question>}, and {@code /oracle ...} commands,
 * coordinating Verity's 3D floating sphere entity, pocketable {@code verity_orb}, Karma/memory,
 * expression/action tags, and chunked spatial voice playback via {@link OracleNetwork}.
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

        // Primary Verity companion command namespace
        dispatcher.register(
                Commands.literal("verity")
                        .requires(OracleCommands::hasOraclePermission)
                        .then(Commands.literal("summon")
                                .executes(ctx -> handleSummon(ctx.getSource())))
                        .then(Commands.literal("follow")
                                .executes(ctx -> handleFollow(ctx.getSource())))
                        .then(Commands.literal("stay")
                                .executes(ctx -> handleStay(ctx.getSource())))
                        .then(Commands.literal("pocket")
                                .executes(ctx -> handlePocket(ctx.getSource())))
                        .then(Commands.literal("remember")
                                .then(Commands.argument("fact", StringArgumentType.greedyString())
                                        .executes(ctx -> handleRemember(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "fact")
                                        ))))
                        .then(Commands.literal("forget")
                                .then(Commands.argument("key", StringArgumentType.greedyString())
                                        .executes(ctx -> handleForget(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "key")
                                        ))))
                        .then(Commands.literal("memory")
                                .executes(ctx -> handleMemoryList(ctx.getSource())))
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
                        .then(buildAdminSubcommand())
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
                        .then(Commands.literal("summon")
                                .executes(ctx -> handleSummon(ctx.getSource())))
                        .then(Commands.literal("follow")
                                .executes(ctx -> handleFollow(ctx.getSource())))
                        .then(Commands.literal("stay")
                                .executes(ctx -> handleStay(ctx.getSource())))
                        .then(Commands.literal("pocket")
                                .executes(ctx -> handlePocket(ctx.getSource())))
                        .then(Commands.literal("remember")
                                .then(Commands.argument("fact", StringArgumentType.greedyString())
                                        .executes(ctx -> handleRemember(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "fact")
                                        ))))
                        .then(Commands.literal("forget")
                                .then(Commands.argument("key", StringArgumentType.greedyString())
                                        .executes(ctx -> handleForget(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "key")
                                        ))))
                        .then(Commands.literal("memory")
                                .executes(ctx -> handleMemoryList(ctx.getSource())))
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
                        .then(buildAdminSubcommand())
                        .then(Commands.literal("strike")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.argument("target", StringArgumentType.greedyString())
                                        .executes(ctx -> handleManualStrike(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "target")
                                        ))))
                        .then(Commands.literal("swarm")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.argument("spec", StringArgumentType.greedyString())
                                        .executes(ctx -> handleManualSwarm(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "spec")
                                        ))))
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
                        .then(Commands.literal("personality")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.argument("mode", StringArgumentType.word())
                                        .executes(ctx -> handleSetPersonality(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "mode")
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
                        .then(Commands.literal("clearttskey")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .executes(ctx -> handleClearTtsKey(ctx.getSource())))
                        .then(Commands.literal("setttsmodel")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.argument("model", StringArgumentType.greedyString())
                                        .executes(ctx -> handleSetTtsModel(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "model")
                                        ))))
                        .then(Commands.literal("setttsurl")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .then(Commands.argument("url", StringArgumentType.greedyString())
                                        .executes(ctx -> handleSetTtsUrl(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "url")
                                        ))))
                        .then(Commands.literal("testvoice")
                                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                                .executes(ctx -> handleTestVoice(ctx.getSource(), httpClient)))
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

    private static LiteralArgumentBuilder<CommandSourceStack> buildAdminSubcommand() {
        return Commands.literal("admin")
                .requires(src -> src.hasPermission(OP_PERMISSION_LEVEL))
                .executes(ctx -> handleAdminList(ctx.getSource()))
                .then(Commands.literal("list")
                        .executes(ctx -> handleAdminList(ctx.getSource())))
                .then(Commands.literal("grant")
                        .then(Commands.argument("username", StringArgumentType.word())
                                .suggests(OracleCommands::suggestOnlinePlayers)
                                .executes(ctx -> handleAdminGrant(ctx.getSource(), StringArgumentType.getString(ctx, "username")))))
                .then(Commands.literal("add")
                        .then(Commands.argument("username", StringArgumentType.word())
                                .suggests(OracleCommands::suggestOnlinePlayers)
                                .executes(ctx -> handleAdminGrant(ctx.getSource(), StringArgumentType.getString(ctx, "username")))))
                .then(Commands.literal("on")
                        .then(Commands.argument("username", StringArgumentType.word())
                                .suggests(OracleCommands::suggestOnlinePlayers)
                                .executes(ctx -> handleAdminGrant(ctx.getSource(), StringArgumentType.getString(ctx, "username")))))
                .then(Commands.literal("revoke")
                        .then(Commands.argument("username", StringArgumentType.word())
                                .suggests(OracleCommands::suggestVerityAdmins)
                                .executes(ctx -> handleAdminRevoke(ctx.getSource(), StringArgumentType.getString(ctx, "username")))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("username", StringArgumentType.word())
                                .suggests(OracleCommands::suggestVerityAdmins)
                                .executes(ctx -> handleAdminRevoke(ctx.getSource(), StringArgumentType.getString(ctx, "username")))))
                .then(Commands.literal("off")
                        .then(Commands.argument("username", StringArgumentType.word())
                                .suggests(OracleCommands::suggestVerityAdmins)
                                .executes(ctx -> handleAdminRevoke(ctx.getSource(), StringArgumentType.getString(ctx, "username")))))
                .then(Commands.argument("username", StringArgumentType.word())
                        .suggests(OracleCommands::suggestOnlinePlayers)
                        .executes(ctx -> handleAdminGrant(ctx.getSource(), StringArgumentType.getString(ctx, "username"))));
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayers(
            CommandContext<CommandSourceStack> ctx,
            SuggestionsBuilder builder
    ) {
        return SharedSuggestionProvider.suggest(ctx.getSource().getOnlinePlayerNames(), builder);
    }

    private static CompletableFuture<Suggestions> suggestVerityAdmins(
            CommandContext<CommandSourceStack> ctx,
            SuggestionsBuilder builder
    ) {
        return SharedSuggestionProvider.suggest(
                VerityAdminManager.listAdminNamesForSuggestions(ctx.getSource().getServer()),
                builder
        );
    }

    private static int handleAdminList(CommandSourceStack source) {
        List<VerityAdminManager.AdminEntry> admins = VerityAdminManager.listAdmins(source.getServer());
        OracleChatFormatter.sendVerityAdminList(source, admins);
        return 1;
    }

    private static int handleAdminGrant(CommandSourceStack source, String rawUsername) {
        ServerPlayer caller = (source.getEntity() instanceof ServerPlayer sp) ? sp : null;
        VerityAdminManager.GrantResult res = VerityAdminManager.grant(source.getServer(), rawUsername, caller);
        if (!res.success()) {
            OracleChatFormatter.sendPrivateError(source, res.errorMessage());
            return 0;
        }
        if (res.alreadyAdmin()) {
            OracleChatFormatter.sendAlreadyAdminNotice(source, res.displayName());
            return 1;
        }
        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Granted Verity Admin permissions to " + res.displayName()
                        + ". Verity will now obey their commands via /verity, /ask, and Push-to-Talk."
        );
        if (res.onlineTarget() != null && (caller == null || !caller.getUUID().equals(res.onlineTarget().getUUID()))) {
            res.onlineTarget().sendSystemMessage(
                    Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                            .append(Component.literal("You have been granted Verity Admin permissions! Command Verity via /verity, /ask, or Push-to-Talk.")
                                    .withStyle(ChatFormatting.GOLD))
            );
        }
        SynotaOracle.LOGGER.info(
                "[Verity Admin] {} granted Verity Admin permissions to {}",
                source.getTextName(),
                res.displayName()
        );
        return 1;
    }

    private static int handleAdminRevoke(CommandSourceStack source, String rawUsername) {
        ServerPlayer caller = (source.getEntity() instanceof ServerPlayer sp) ? sp : null;
        VerityAdminManager.RevokeResult res = VerityAdminManager.revoke(source.getServer(), rawUsername, caller);
        if (!res.success()) {
            OracleChatFormatter.sendPrivateError(source, res.errorMessage());
            return 0;
        }
        if (!res.wasAdmin()) {
            OracleChatFormatter.sendPrivateNote(source, res.displayName() + " does not currently have Verity Admin permissions.");
            return 0;
        }
        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Revoked Verity Admin permissions from " + res.displayName() + "."
        );
        if (res.onlineTarget() != null && (caller == null || !caller.getUUID().equals(res.onlineTarget().getUUID()))) {
            res.onlineTarget().sendSystemMessage(
                    Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                            .append(Component.literal("Your Verity Admin permissions were revoked.").withStyle(ChatFormatting.GRAY))
            );
        }
        SynotaOracle.LOGGER.info(
                "[Verity Admin] {} revoked Verity Admin permissions from {}",
                source.getTextName(),
                res.displayName()
        );
        return 1;
    }

    private static int handleManualStrike(CommandSourceStack source, String rawTarget) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VerityAdminExecutor.ActionReceipt receipt = VerityAdminExecutor.executeStrikeAction(player, rawTarget);
        OracleChatFormatter.sendAdminActionReceipts(player, List.of(receipt));
        return receipt.success() ? 1 : 0;
    }

    private static int handleManualSwarm(CommandSourceStack source, String rawSpec) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VerityAdminExecutor.ActionReceipt receipt = VerityAdminExecutor.executeSpawnAction(player, rawSpec);
        OracleChatFormatter.sendAdminActionReceipts(player, List.of(receipt));
        return receipt.success() ? 1 : 0;
    }

    // -------------------------------------------------------------------------
    // Companion Physical Sphere & Memory Commands
    // -------------------------------------------------------------------------
    private static int handleSummon(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VerityEntity verity = VerityCompanionManager.summonBesideOwner(player);
        if (verity == null) {
            OracleChatFormatter.sendError(player, "Could not summon Verity here.");
            return 0;
        }
        player.level().playSound(null, verity.getX(), verity.getY(), verity.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55f, 1.15f);
        OracleChatFormatter.sendInfo(player, "Verity is floating right beside you. Shift+Right-Click to pocket as a Verity Orb.");
        return 1;
    }

    private static int handleFollow(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VerityEntity verity = VerityCompanionManager.setFollowOrStay(player, false);
        if (verity != null) {
            player.level().playSound(null, verity.getX(), verity.getY(), verity.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.4f, 1.2f);
        }
        OracleChatFormatter.sendInfo(player, "Verity is following beside you.");
        return 1;
    }

    private static int handleStay(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VerityEntity verity = VerityCompanionManager.setFollowOrStay(player, true);
        if (verity == null) {
            OracleChatFormatter.sendInfo(player, "Verity isn't summoned right now — run /verity summon first.");
            return 0;
        }
        player.level().playSound(null, verity.getX(), verity.getY(), verity.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.4f, 0.95f);
        OracleChatFormatter.sendInfo(player, "Verity will stay hovering right there.");
        return 1;
    }

    private static int handlePocket(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        boolean pocketed = VerityCompanionManager.pocketVerity(player);
        if (pocketed) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.35f);
            OracleChatFormatter.sendInfo(player, "Tucked Verity into your inventory as a Verity Orb. Right-click to release.");
        } else {
            OracleChatFormatter.sendInfo(player, "You already have Verity tucked in your inventory as a Verity Orb.");
        }
        return 1;
    }

    private static int handleRemember(CommandSourceStack source, String rawFact) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        String trimmed = rawFact == null ? "" : rawFact.trim();
        if (trimmed.isEmpty()) {
            OracleChatFormatter.sendError(player, "Usage: /verity remember key=value (or /verity remember <fact>).");
            return 0;
        }

        String key;
        String value;
        int eq = trimmed.indexOf('=');
        if (eq > 0 && eq + 1 < trimmed.length()) {
            key = trimmed.substring(0, eq).trim();
            value = trimmed.substring(eq + 1).trim();
        } else {
            // Auto-derive concise key from first 2 words
            String[] words = trimmed.split("\\s+");
            key = words.length >= 2 ? (words[0] + "_" + words[1]) : words[0];
            value = trimmed;
        }

        String savedKey = VerityPlayerData.rememberFact(player, key, value);
        if (savedKey.isEmpty()) {
            OracleChatFormatter.sendError(player, "Could not save that memory — try /verity remember base=120, 68, -340.");
            return 0;
        }
        OracleChatFormatter.sendInfo(player, "Remembered [" + savedKey + "] = " + value);
        return 1;
    }

    private static int handleForget(CommandSourceStack source, String rawKey) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        boolean removed = VerityPlayerData.forgetFact(player, rawKey);
        if (removed) {
            OracleChatFormatter.sendInfo(player, "Forgot memory '" + rawKey.trim() + "'.");
            return 1;
        }
        Map<String, String> existing = VerityPlayerData.getFacts(player);
        if (existing.isEmpty()) {
            OracleChatFormatter.sendInfo(player, "Verity has no stored persistent facts for you yet.");
        } else {
            OracleChatFormatter.sendInfo(player, "No memory matched '" + rawKey.trim() + "'. Stored keys: " + String.join(", ", existing.keySet()));
        }
        return 0;
    }

    private static int handleMemoryList(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VerityPlayerData.ProfileSnapshot prof = VerityPlayerData.snapshot(player);
        OracleChatFormatter.sendInfo(player, "Affinity: " + prof.karma() + "/20 (" + prof.affinityBand() + ") · Stored facts: " + prof.facts().size());
        if (prof.facts().isEmpty()) {
            OracleChatFormatter.sendInfo(player, "Use /verity remember base=120, 68, -340 to store persistent facts.");
        } else {
            for (Map.Entry<String, String> entry : prof.facts().entrySet()) {
                OracleChatFormatter.sendInfo(player, "  " + entry.getKey() + " = " + entry.getValue());
            }
        }
        return 1;
    }

    private static int handleStopVoice(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VerityEntity active = VerityCompanionManager.findActiveVerity(player);
        if (active != null) {
            active.stopTalking();
        }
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
                        ? "Cleared your short-term conversation history with Verity (persistent /verity memory facts kept)."
                        : "Your short-term conversation history with Verity is already fresh."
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

    // -------------------------------------------------------------------------
    // OP Configuration Commands (Private Only)
    // -------------------------------------------------------------------------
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
                        + " · Voice: " + (tts.isReadyForDirectSynthesis() ? tts.provider() + "/" + tts.voice() : tts.provider() + " (needs TTS key)")
                        + " — try /verity summon and /verity hello."
        );
        if (tts.enabled() && tts.apiKeyRequired() && !tts.hasApiKey()) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Voice tip: Default voice is " + tts.provider() + "/" + tts.voice()
                            + " — run /oracle setttskey <groq-key> to enable voice, or /oracle setvoice gemini Charon to reuse your Gemini key."
            );
        }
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

    private static int handleSetPersonality(CommandSourceStack source, String rawMode) {
        String low = rawMode == null ? "" : rawMode.trim().toLowerCase(Locale.ROOT);
        if (!low.equals("verity") && !low.equals("friendly")) {
            OracleChatFormatter.sendPrivateError(source, "Usage: /oracle personality <verity|friendly>");
            return 0;
        }
        OracleConfig.ConfigUpdateResult res = OracleConfig.updatePersonalityMode(low);
        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Verity personalityMode set to '" + res.maskedValue() + "'."
        );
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
        if (!norm.equals("gemini") && !norm.equals("groq") && !norm.equals("fish")
                && !norm.equals("cartesia") && !norm.equals("openai") && !norm.equals("none")) {
            OracleChatFormatter.sendPrivateError(
                    source,
                    "Unknown TTS provider '" + rawProvider + "'. Use: gemini, groq, kokoro/openai, cartesia, fish, or none."
            );
            return 0;
        }
        OracleConfig.ConfigUpdateResult res = OracleConfig.updateTtsProviderAndVoice(norm, rawVoice);
        OracleConfig.ResolvedTts tts = OracleConfig.resolveTts(OracleConfig.resolveBackend());
        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Verity voice set to " + res.maskedValue() + " (model=" + tts.model() + ", host=" + tts.endpointHost() + ", key=" + tts.apiKeySource() + ")."
        );
        if (tts.apiKeyRequired() && !tts.hasApiKey()) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Reminder: Set a TTS key via /oracle setttskey <apiKey> (or SYNOTA_ORACLE_TTS_API_KEY) for " + tts.provider() + "."
            );
        }
        return 1;
    }

    private static int handleSetTtsKey(CommandSourceStack source, String rawKey) {
        String trimmed = rawKey == null ? "" : rawKey.trim();
        if (trimmed.isEmpty()) {
            OracleChatFormatter.sendPrivateError(source, "Usage: /oracle setttskey <apiKey> (or /oracle clearttskey to remove it).");
            return 0;
        }
        OracleConfig.ConfigUpdateResult res = OracleConfig.updateTtsApiKey(trimmed);
        OracleConfig.ResolvedTts tts = OracleConfig.resolveTts(OracleConfig.resolveBackend());
        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Verity TTS API key saved (" + res.maskedValue() + ") · Active voice: " + tts.provider() + "/" + tts.voice() + " — run /oracle testvoice to verify."
        );
        if (OracleConfig.isKeyMismatchedForProvider(tts.provider(), tts.baseUrl(), trimmed)) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Warning: That key prefix looks mismatched for provider '" + tts.provider()
                            + "' (key source: " + tts.apiKeySource() + "). Switch voice with /oracle setvoice or run /oracle clearttskey."
            );
        }
        return 1;
    }

    private static int handleClearTtsKey(CommandSourceStack source) {
        OracleConfig.ConfigUpdateResult res = OracleConfig.clearTtsApiKey();
        OracleConfig.ResolvedTts tts = OracleConfig.resolveTts(OracleConfig.resolveBackend());
        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Cleared saved TTS API key (active voice key source is now: " + tts.apiKeySource() + ")."
        );
        if (res.envVarPresent()) {
            OracleChatFormatter.sendPrivateNote(
                    source,
                    "Note: " + OracleConfig.ENV_TTS_API_KEY + " environment variable is still set on this process."
            );
        }
        return 1;
    }

    private static int handleSetTtsModel(CommandSourceStack source, String rawModel) {
        String trimmed = rawModel == null ? "" : rawModel.trim();
        if (trimmed.isEmpty()) {
            OracleChatFormatter.sendPrivateError(
                    source,
                    "Usage: /oracle setttsmodel <model|default> (e.g., canopylabs/orpheus-v1-english, gemini-3.8-flash-lite-tts, gemini-3.8-flash-tts, gemini-3.1-flash-tts, gemini-2.5-flash-preview-tts, sonic-3.5, kokoro)."
            );
            return 0;
        }
        OracleConfig.ConfigUpdateResult res = OracleConfig.updateTtsModel(trimmed);
        OracleConfig.ResolvedTts tts = OracleConfig.resolveTts(OracleConfig.resolveBackend());
        OracleChatFormatter.sendPrivateSuccess(
                source,
                "Verity TTS model updated to '" + res.maskedValue() + "' (effective: " + tts.provider() + "/" + tts.model() + ")."
        );
        return 1;
    }

    private static int handleSetTtsUrl(CommandSourceStack source, String rawUrl) {
        String expanded = OracleConfig.expandTtsUrlPreset(rawUrl);
        if (!OracleConfig.isValidHttpUrl(expanded)) {
            OracleChatFormatter.sendPrivateError(
                    source,
                    "Invalid URL. Provide http(s)://... or preset: gemini, groq, fish, cartesia, openai, kokoro, piper."
            );
            return 0;
        }
        OracleConfig.ConfigUpdateResult res = OracleConfig.updateTtsBaseUrl(expanded);
        OracleChatFormatter.sendPrivateSuccess(source, "Verity TTS URL updated to " + res.maskedValue() + ".");
        return 1;
    }

    private static int handleTestVoice(CommandSourceStack source, OracleHttpClient httpClient) {
        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();
        OracleConfig.ResolvedTts tts = OracleConfig.resolveTts(backend);

        if (!tts.enabled() || "none".equals(tts.provider())) {
            OracleChatFormatter.sendPrivateError(source, "Verity voice is currently OFF. Run /oracle voice on and /oracle setvoice <provider> first.");
            return 0;
        }
        if (tts.apiKeyRequired() && !tts.hasApiKey()) {
            OracleChatFormatter.sendPrivateError(
                    source,
                    "Voice test cannot start — missing valid key for " + tts.provider() + "/" + tts.voice()
                            + " (key=" + tts.apiKeySource() + "). Run /oracle setttskey <key>, /oracle clearttskey, or /oracle setvoice gemini Charon."
            );
            return 0;
        }

        final String phrase = "This is Verity. Voice check complete.";
        OracleChatFormatter.sendPrivateNote(
                source,
                "Testing Verity voice via " + tts.provider() + "/" + tts.voice()
                        + " (model=" + tts.model() + ", host=" + tts.endpointHost() + ", key=" + tts.apiKeySource() + ")..."
        );

        MinecraftServer server = source.getServer();
        UUID callerUuid = (source.getEntity() instanceof ServerPlayer sp) ? sp.getUUID() : null;
        int streamId = STREAM_ID_GEN.getAndIncrement();

        httpClient.testVoiceAsync(tts, phrase).whenComplete((res, throwable) -> {
            server.execute(() -> {
                CommandSourceStack replyTarget;
                ServerPlayer onlinePlayer = null;
                if (callerUuid != null) {
                    onlinePlayer = server.getPlayerList().getPlayer(callerUuid);
                    if (onlinePlayer == null || onlinePlayer.hasDisconnected()) {
                        return;
                    }
                    replyTarget = onlinePlayer.createCommandSourceStack();
                } else {
                    replyTarget = source;
                }

                if (throwable != null || res == null) {
                    SynotaOracle.LOGGER.warn("[Verity TTS] Unexpected failure during /oracle testvoice", throwable);
                    OracleChatFormatter.sendPrivateError(replyTarget, "Voice test failed unexpectedly. Check server logs.");
                    return;
                }

                if (res.success()) {
                    double sec = res.ulaw16k().length / (double) Math.max(8000, res.sampleRate());
                    OracleChatFormatter.sendPrivateSuccess(
                            replyTarget,
                            "Voice test OK · " + tts.provider() + "/" + tts.voice()
                                    + " (" + res.modelUsed() + ") · " + res.ulaw16k().length + " bytes ("
                                    + String.format(Locale.ROOT, "%.1f", sec) + "s) in " + res.latencyMs() + "ms."
                    );
                    if (onlinePlayer != null) {
                        if (!OracleNetwork.hasClientMod(onlinePlayer)) {
                            OracleChatFormatter.sendPrivateNote(replyTarget, "Note: Your client does not have synota_oracle installed (audio synthesized on server, skipped playback).");
                        } else {
                            VerityEntity ve = VerityCompanionManager.findActiveVerity(onlinePlayer);
                            if (ve != null) {
                                ve.setExpression("happy");
                                ve.startTalking(Math.max(25, (int) Math.ceil(sec * 20.0)));
                            }
                            OracleNetwork.sendToPlayerIfPresent(
                                    onlinePlayer,
                                    new VerityStatePacket(VerityStatePacket.Action.SPEAKING_TEXT, streamId, phrase, true, "happy")
                            );
                            OracleNetwork.sendAudioToPlayer(onlinePlayer, streamId, res.ulaw16k(), res.sampleRate());
                        }
                    }
                } else {
                    OracleChatFormatter.sendPrivateError(
                            replyTarget,
                            "Voice test FAILED (" + tts.provider() + "/" + tts.voice() + ", " + res.latencyMs() + "ms): " + res.errorDetail()
                    );
                }
            });
        });
        return 1;
    }

    // -------------------------------------------------------------------------
    // Main Question Execution Pipeline
    // -------------------------------------------------------------------------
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
            OracleChatFormatter.sendError(player, "Ask me anything. Try: /verity why isn't my smeltery forming?");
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
                    ? "Run /oracle setkey <your-api-key> (or set " + OracleConfig.ENV_API_KEY + ") to wake Verity up."
                    : "Ask a server admin to set " + OracleConfig.ENV_API_KEY + " (or edit config/" + OracleConfig.CONFIG_FILENAME + ").";
            OracleChatFormatter.sendError(
                    player,
                    "Verity's AI backend isn't configured yet for " + backend.endpointHost() + ". " + setupHint
            );
            return 0;
        }

        UUID playerId = player.getUUID();
        long nowMs = System.currentTimeMillis();
        boolean bypassCooldown = player.hasPermissions(OP_PERMISSION_LEVEL) || VerityAdminManager.isVerityAdmin(player);
        ConversationMemory.RequestSlotResult slot = memory.tryAcquireSlot(playerId, nowMs, bypassCooldown);
        if (!slot.allowed()) {
            OracleChatFormatter.sendError(player, slot.rejectReason());
            return 0;
        }

        // Gently evaluate message tone for per-player Karma before capturing snapshot
        VerityPlayerData.evaluateMessageKarma(player, question);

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

        // Set 3D Verity face to "curious" while thinking (no bulky chat spam while waiting)
        VerityEntity activeVerity = VerityCompanionManager.findActiveVerity(player);
        if (activeVerity != null) {
            activeVerity.setExpression("curious");
        }

        OracleNetwork.sendToPlayerIfPresent(
                player,
                new VerityStatePacket(VerityStatePacket.Action.THINKING, streamId, "", false, "curious")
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
                        VerityEntity ve = VerityCompanionManager.findActiveVerity(online);
                        if (ve != null) {
                            ve.setExpression("happy");
                        }
                        OracleNetwork.sendToPlayerIfPresent(online, new VerityStatePacket(VerityStatePacket.Action.IDLE, streamId, "", false, "happy"));
                        OracleChatFormatter.sendError(online, "Something went wrong — check server logs.");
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
                        applyCompanionActions(online, response.actions());
                        List<VerityAdminExecutor.ActionReceipt> adminReceipts =
                                VerityAdminExecutor.executeAdminActions(online, response.actions());

                        VerityEntity ve = VerityCompanionManager.findActiveVerity(online);
                        if (ve != null) {
                            ve.setExpression(response.expression());
                            int talkTicks = response.hasAudio()
                                    ? Math.max(25, (int) Math.ceil((response.audioUlaw16k().length / (double) Math.max(8000, response.audioSampleRate())) * 20.0))
                                    : Math.max(40, Math.min(160, 25 + response.answer().length() / 2));
                            ve.startTalking(talkTicks);
                        }

                        OracleChatFormatter.sendAnswer(online, snapshot, response, memory);
                        if (!adminReceipts.isEmpty()) {
                            OracleChatFormatter.sendAdminActionReceipts(online, adminReceipts);
                        }
                        if (!response.hasAudio() && response.ttsError() != null && !response.ttsError().isBlank()) {
                            SynotaOracle.LOGGER.warn("[Verity TTS] Voice unavailable for {}: {}", online.getGameProfile().getName(), response.ttsError());
                        }
                        String subtitle = response.spokenText().isBlank() ? response.answer() : response.spokenText();
                        OracleNetwork.sendToPlayerIfPresent(
                                online,
                                new VerityStatePacket(VerityStatePacket.Action.SPEAKING_TEXT, streamId, subtitle, response.hasAudio(), response.expression())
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
                        VerityEntity ve = VerityCompanionManager.findActiveVerity(online);
                        if (ve != null) {
                            ve.setExpression("happy");
                        }
                        OracleNetwork.sendToPlayerIfPresent(online, new VerityStatePacket(VerityStatePacket.Action.IDLE, streamId, "", false, "happy"));
                        OracleChatFormatter.sendError(online, response.errorMessage());
                    }
                });
            }
        });

        return 1;
    }

    public static List<String> applyCompanionActions(ServerPlayer player, List<VerityReplyParser.CompanionAction> actions) {
        if (actions == null || actions.isEmpty()) {
            return List.of();
        }
        List<String> notes = new ArrayList<>();
        for (VerityReplyParser.CompanionAction act : actions) {
            switch (act.type()) {
                case FOLLOW -> {
                    VerityCompanionManager.setFollowOrStay(player, false);
                    notes.add("(Verity is now following you)");
                }
                case STAY -> {
                    VerityEntity ve = VerityCompanionManager.setFollowOrStay(player, true);
                    if (ve != null) {
                        notes.add("(Verity is staying put)");
                    }
                }
                case REMEMBER -> {
                    String saved = VerityPlayerData.rememberFact(player, act.key(), act.value());
                    if (!saved.isEmpty()) {
                        notes.add("(Remembered " + saved + " = " + act.value() + ")");
                    }
                }
                case FORGET -> {
                    if (VerityPlayerData.forgetFact(player, act.key())) {
                        notes.add("(Forgot " + act.key() + ")");
                    }
                }
                case ADMIN_CMD, ADMIN_STRIKE, ADMIN_SPAWN -> {
                    // Handled strictly by VerityAdminExecutor after explicit Verity Admin verification
                }
            }
        }
        return notes;
    }
}
