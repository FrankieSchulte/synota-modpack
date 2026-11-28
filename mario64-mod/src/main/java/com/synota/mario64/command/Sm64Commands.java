package com.synota.mario64.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64StageRegistry;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.dimension.Sm64StructurePlacer;
import com.synota.mario64.dimension.Sm64Warper;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64TransitionPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * OP Prank & Admin Commands:
 * - /sm64 warp <target> <courtyard|lobby|bobomb|return>
 * - /sm64 stars [target]
 * - /sm64 reset_course
 * - /sm64 rebuild
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Sm64Commands {
    private static final List<String> DESTINATIONS = List.of("courtyard", "lobby", "bobomb", "totwc", "return");

    private Sm64Commands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("sm64")
                        .then(Commands.literal("warp")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .then(Commands.argument("destination", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(DESTINATIONS, builder))
                                                .executes(ctx -> executeWarp(
                                                        ctx.getSource(),
                                                        EntityArgument.getPlayers(ctx, "targets"),
                                                        StringArgumentType.getString(ctx, "destination")
                                                )))))
                        .then(Commands.literal("stars")
                                .executes(ctx -> executeStars(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> executeStars(ctx.getSource(), EntityArgument.getPlayer(ctx, "target")))))
                        .then(Commands.literal("reset_course")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> executeResetCourse(ctx.getSource())))
                        .then(Commands.literal("rebuild")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> executeRebuild(ctx.getSource())))
                        .then(Commands.literal("intro")
                                .executes(ctx -> executeIntro(ctx.getSource())))
        );
    }

    private static int executeIntro(CommandSourceStack source) {
        try {
            ServerPlayer player = source.getPlayerOrException();
            Sm64Network.sendToPlayer(player, new Sm64ActSelectPacket(Sm64ActSelectPacket.S2C_PLAY_INTRO_CUTSCENE, 0));
            return 1;
        } catch (Exception ex) {
            source.sendFailure(Component.literal("Must be run by a player."));
            return 0;
        }
    }

    private static int executeWarp(CommandSourceStack source, Collection<ServerPlayer> targets, String dest) {
        String key = dest.toLowerCase();
        int count = 0;
        for (ServerPlayer player : targets) {
            boolean ok = switch (key) {
                case "courtyard" -> Sm64Warper.warpToStage(player, Sm64StageRegistry.COURTYARD, Sm64TransitionPacket.PIPE_CIRCLE);
                case "lobby" -> Sm64Warper.warpToStage(player, Sm64StageRegistry.LOBBY, Sm64TransitionPacket.DOOR_FADE);
                case "bobomb", "bob" -> Sm64Warper.warpToStage(player, Sm64StageRegistry.BOB, Sm64TransitionPacket.PAINTING_SPLASH);
                case "totwc" -> Sm64Warper.warpToStage(player, Sm64StageRegistry.TOTWC, Sm64TransitionPacket.PIPE_CIRCLE);
                case "return" -> Sm64Warper.warpBackToOverworld(player);
                default -> {
                    source.sendFailure(Component.literal("Unknown destination '" + dest + "'. Use: courtyard, lobby, bobomb, totwc, or return."));
                    yield false;
                }
            };
            if (ok) {
                count++;
            }
        }
        if (count > 0) {
            final int total = count;
            source.sendSuccess(
                    () -> Component.literal("★ Warped " + total + " player(s) to " + key + "!").withStyle(ChatFormatting.GOLD),
                    true
            );
        }
        return count;
    }

    private static int executeStars(CommandSourceStack source, ServerPlayer target) {
        ServerLevel mkLevel = source.getServer().getLevel(Sm64Dimension.MUSHROOM_KINGDOM);
        if (mkLevel == null) {
            source.sendFailure(Component.literal("Mushroom Kingdom dimension is not available."));
            return 0;
        }
        Sm64SavedData data = Sm64SavedData.get(mkLevel);
        Set<String> stars = data.getPlayerStars(target.getUUID());
        int coins = data.getCoins(target.getUUID());
        int red = data.getRedCoinCount(target.getUUID());

        source.sendSuccess(
                () -> Component.literal("★ " + target.getGameProfile().getName() + " — Power Stars: "
                                + stars.size() + " / " + Sm64Stars.TOTAL_STARS
                                + "  |  Coins: " + coins
                                + "  |  Red Coins: " + red + "/8")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                false
        );
        for (Sm64Stars star : Sm64Stars.values()) {
            boolean owned = stars.contains(star.id);
            source.sendSuccess(
                    () -> Component.literal((owned ? "  ★ [COLLECTED] " : "  ☆ [MISSING]   ") + star.title)
                            .withStyle(owned ? ChatFormatting.YELLOW : ChatFormatting.GRAY)
                            .append(Component.literal(" — " + star.hint).withStyle(ChatFormatting.DARK_GRAY)),
                    false
            );
        }
        return stars.size();
    }

    private static int executeResetCourse(CommandSourceStack source) {
        ServerLevel mkLevel = source.getServer().getLevel(Sm64Dimension.MUSHROOM_KINGDOM);
        if (mkLevel == null) {
            source.sendFailure(Component.literal("Mushroom Kingdom dimension is not loaded."));
            return 0;
        }
        Sm64StructurePlacer.ensurePlaced(mkLevel);
        Sm64StructurePlacer.resetCourse(mkLevel);
        for (ServerPlayer sp : mkLevel.players()) {
            Sm64Warper.syncHudToPlayer(sp, mkLevel);
        }
        source.sendSuccess(
                () -> Component.literal("★ Course 1 (Bob-omb Battlefield) reset! King Bob-omb, Chain Chomp, Launch Cannon, 8 Red Coins, and enemies respawned.")
                        .withStyle(ChatFormatting.GREEN),
                true
        );
        return 1;
    }

    private static int executeRebuild(CommandSourceStack source) {
        ServerLevel mkLevel = source.getServer().getLevel(Sm64Dimension.MUSHROOM_KINGDOM);
        if (mkLevel == null) {
            source.sendFailure(Component.literal("Mushroom Kingdom dimension is not loaded."));
            return 0;
        }
        Sm64StructurePlacer.forceRebuildStructures(mkLevel);
        source.sendSuccess(
                () -> Component.literal("★ Rebuilt all SM64 structure templates (Courtyard, Lobby, Bob-omb Battlefield) and respawned entities!")
                        .withStyle(ChatFormatting.GOLD),
                true
        );
        return 1;
    }
}
