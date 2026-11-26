package com.synota.core.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.synota.core.network.ShowBannerPacket;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.network.SynotaNetwork;
import com.synota.core.progression.FrontierTier;
import com.synota.core.progression.ProgressionSyncHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.Locale;

/**
 * Clean command bridge allowing KubeJS scripts, FTB Quests, and pack developers to trigger
 * Frontier Guild banners, toasts, tier HUD syncs, and live UI previews.
 */
public final class SynotaCommands {
    private SynotaCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("synota")
                        .requires(src -> src.hasPermission(2))
                        // /synota sync <players> <partyTier> [techTier] [magicTier]
                        .then(Commands.literal("sync")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("partyTier", IntegerArgumentType.integer(0, 5))
                                                .executes(ctx -> {
                                                    Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                                                    int party = IntegerArgumentType.getInteger(ctx, "partyTier");
                                                    for (ServerPlayer sp : players) {
                                                        ProgressionSyncHandler.setPartyTier(sp, party);
                                                    }
                                                    return players.size();
                                                })
                                                .then(Commands.argument("techTier", IntegerArgumentType.integer(0, 4))
                                                        .then(Commands.argument("magicTier", IntegerArgumentType.integer(0, 4))
                                                                .executes(ctx -> {
                                                                    Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                                                                    int party = IntegerArgumentType.getInteger(ctx, "partyTier");
                                                                    int tech = IntegerArgumentType.getInteger(ctx, "techTier");
                                                                    int magic = IntegerArgumentType.getInteger(ctx, "magicTier");
                                                                    for (ServerPlayer sp : players) {
                                                                        ProgressionSyncHandler.setProgress(sp, party, tech, magic);
                                                                    }
                                                                    return players.size();
                                                                })
                                                        )
                                                )
                                        )
                                )
                        )
                        // /synota branch <players> <tech|magic> <tier>
                        .then(Commands.literal("branch")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("branch", StringArgumentType.word())
                                                .then(Commands.argument("tier", IntegerArgumentType.integer(0, 4))
                                                        .executes(ctx -> {
                                                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                                                            String branch = StringArgumentType.getString(ctx, "branch").toLowerCase(Locale.ROOT);
                                                            int tier = IntegerArgumentType.getInteger(ctx, "tier");
                                                            for (ServerPlayer sp : players) {
                                                                if ("tech".equals(branch)) {
                                                                    ProgressionSyncHandler.setTechTier(sp, tier);
                                                                } else if ("magic".equals(branch)) {
                                                                    ProgressionSyncHandler.setMagicTier(sp, tier);
                                                                }
                                                            }
                                                            return players.size();
                                                        })
                                                )
                                        )
                                )
                        )
                        // /synota banner <players> <milestone|boss|warning|biome> <tier> <Title | Subtitle>
                        .then(Commands.literal("banner")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("style", StringArgumentType.word())
                                                .then(Commands.argument("tier", IntegerArgumentType.integer(0, 5))
                                                        .then(Commands.argument("message", StringArgumentType.greedyString())
                                                                .executes(ctx -> {
                                                                    Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                                                                    ShowBannerPacket.Style style = parseStyle(StringArgumentType.getString(ctx, "style"));
                                                                    int tier = IntegerArgumentType.getInteger(ctx, "tier");
                                                                    String[] parts = splitMessage(StringArgumentType.getString(ctx, "message"));
                                                                    for (ServerPlayer sp : players) {
                                                                        SynotaNetwork.sendToPlayer(sp, new ShowBannerPacket(style, tier, parts[0], parts[1]));
                                                                    }
                                                                    return players.size();
                                                                })
                                                        )
                                                )
                                        )
                                )
                        )
                        // /synota toast <players> <info|unlock|locked|death> <Title | Subtitle>
                        .then(Commands.literal("toast")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("kind", StringArgumentType.word())
                                                .then(Commands.argument("message", StringArgumentType.greedyString())
                                                        .executes(ctx -> {
                                                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                                                            ShowToastPacket.Kind kind = parseKind(StringArgumentType.getString(ctx, "kind"));
                                                            String[] parts = splitMessage(StringArgumentType.getString(ctx, "message"));
                                                            for (ServerPlayer sp : players) {
                                                                SynotaNetwork.sendToPlayer(sp, new ShowToastPacket(kind, parts[0], parts[1]));
                                                            }
                                                            return players.size();
                                                        })
                                                )
                                        )
                                )
                        )
                        // /synota preview — instantly preview Frontier HUD animations!
                        .then(Commands.literal("preview")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    FrontierTier tier = FrontierTier.byLevel(Math.max(1, ProgressionSyncHandler.getPartyTier(player)));
                                    SynotaNetwork.sendToPlayer(player, new ShowBannerPacket(
                                            ShowBannerPacket.Style.MILESTONE,
                                            tier.level,
                                            "TIER " + tier.roman + " UNLOCKED",
                                            tier.displayName + " · Frontier Guild Milestone"
                                    ));
                                    SynotaNetwork.sendToPlayer(player, new ShowToastPacket(
                                            ShowToastPacket.Kind.UNLOCK,
                                            "Frontier HUD Active",
                                            "Biome Banners, Tier Crest & Selective Death Stakes online"
                                    ));
                                    ctx.getSource().sendSuccess(() -> Component.literal("Triggered Synota Frontier HUD preview!"), false);
                                    return 1;
                                })
                        )
        );
    }

    private static ShowBannerPacket.Style parseStyle(String raw) {
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "boss", "boss_triumph" -> ShowBannerPacket.Style.BOSS_TRIUMPH;
            case "warning", "danger", "danger_warning" -> ShowBannerPacket.Style.DANGER_WARNING;
            case "biome", "biome_preview" -> ShowBannerPacket.Style.BIOME_PREVIEW;
            default -> ShowBannerPacket.Style.MILESTONE;
        };
    }

    private static ShowToastPacket.Kind parseKind(String raw) {
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "unlock" -> ShowToastPacket.Kind.UNLOCK;
            case "locked", "lock", "warn" -> ShowToastPacket.Kind.LOCKED;
            case "death", "death_stakes" -> ShowToastPacket.Kind.DEATH_STAKES;
            default -> ShowToastPacket.Kind.INFO;
        };
    }

    private static String[] splitMessage(String raw) {
        int sep = raw.indexOf('|');
        if (sep == -1) {
            return new String[]{raw.trim(), ""};
        }
        return new String[]{raw.substring(0, sep).trim(), raw.substring(sep + 1).trim()};
    }
}
