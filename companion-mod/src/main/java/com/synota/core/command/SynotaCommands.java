package com.synota.core.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.synota.core.death.DeathStakesHandler;
import com.synota.core.economy.LightmansWalletBridge;
import com.synota.core.economy.TerrariaCoinHelper;
import com.synota.core.network.ShowBannerPacket;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.network.SynotaNetwork;
import com.synota.core.progression.BiomeTierResolver;
import com.synota.core.progression.ConvergenceRitualHandler;
import com.synota.core.progression.FrontierTier;
import com.synota.core.progression.ProgressionSyncHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Clean command bridge allowing KubeJS scripts, FTB Quests, and pack developers to trigger
 * Frontier Guild banners, toasts, tier HUD syncs, live UI previews, and progression diagnostics.
 */
public final class SynotaCommands {
    private static final SuggestionProvider<CommandSourceStack> BRANCH_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(List.of("tech", "magic"), builder);
    private static final SuggestionProvider<CommandSourceStack> BANNER_STYLE_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(List.of("milestone", "boss", "warning", "biome"), builder);
    private static final SuggestionProvider<CommandSourceStack> TOAST_KIND_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(List.of("info", "unlock", "locked", "death"), builder);
    private static final SuggestionProvider<CommandSourceStack> PREVIEW_MODE_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(List.of("all", "biome", "milestone", "boss", "danger", "toast", "locked", "death", "convergence"), builder);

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
                                                .suggests(BRANCH_SUGGESTIONS)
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
                                                .suggests(BANNER_STYLE_SUGGESTIONS)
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
                                                .suggests(TOAST_KIND_SUGGESTIONS)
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
                        // /synota convergence <player> [Title | Subtitle] — trigger Tier V Magitech Convergence in-world spectacle
                        .then(Commands.literal("convergence")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> {
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                            ConvergenceRitualHandler.startRitual(
                                                    target,
                                                    "MAGITECH CONVERGENCE",
                                                    "Tech & Magic united by " + target.getScoreboardName() + " · Tier V Awakens",
                                                    true
                                            );
                                            return 1;
                                        })
                                        .then(Commands.argument("message", StringArgumentType.greedyString())
                                                .executes(ctx -> {
                                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                                    String[] parts = splitMessage(StringArgumentType.getString(ctx, "message"));
                                                    ConvergenceRitualHandler.startRitual(target, parts[0], parts[1], true);
                                                    return 1;
                                                })
                                        )
                                )
                        )
                        // /synota preview [all|biome|milestone|boss|danger|toast|locked|death|convergence]
                        .then(Commands.literal("preview")
                                .executes(ctx -> executePreview(ctx.getSource(), "all"))
                                .then(Commands.argument("mode", StringArgumentType.word())
                                        .suggests(PREVIEW_MODE_SUGGESTIONS)
                                        .executes(ctx -> executePreview(ctx.getSource(), StringArgumentType.getString(ctx, "mode")))
                                )
                        )
                        // /synota status [player] — diagnostic inspector for tiers, biome classification & unbanked coins
                        .then(Commands.literal("status")
                                .executes(ctx -> executeStatus(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> executeStatus(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
                                )
                        )
                        // /synota resync [players] — push fresh server progression & biome overrides to clients
                        .then(Commands.literal("resync")
                                .executes(ctx -> {
                                    ProgressionSyncHandler.syncAllOnlinePlayers(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal("Resynced Synota Core progression & biome overrides to all online players."), false);
                                    return 1;
                                })
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(ctx -> {
                                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                                            for (ServerPlayer sp : players) {
                                                ProgressionSyncHandler.syncToClient(sp);
                                            }
                                            ctx.getSource().sendSuccess(() -> Component.literal("Resynced Synota Core state to " + players.size() + " player(s)."), false);
                                            return players.size();
                                        })
                                )
                        )
        );
    }

    private static int executePreview(CommandSourceStack source, String rawMode) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        FrontierTier tier = FrontierTier.byLevel(Math.max(1, ProgressionSyncHandler.getPartyTier(player)));
        String mode = rawMode.toLowerCase(Locale.ROOT);

        switch (mode) {
            case "biome" -> SynotaNetwork.sendToPlayer(player, new ShowBannerPacket(
                    ShowBannerPacket.Style.BIOME_PREVIEW,
                    Math.min(4, Math.max(2, tier.level)),
                    "Skyroot Meadow",
                    "The Aether"
            ));
            case "milestone" -> SynotaNetwork.sendToPlayer(player, new ShowBannerPacket(
                    ShowBannerPacket.Style.MILESTONE,
                    tier.level,
                    "TIER " + tier.roman + " UNLOCKED",
                    tier.displayName + " · Frontier Guild Milestone"
            ));
            case "boss" -> SynotaNetwork.sendToPlayer(player, new ShowBannerPacket(
                    ShowBannerPacket.Style.BOSS_TRIUMPH,
                    Math.min(5, tier.level + 1),
                    "GUARDIAN FELLED",
                    "Ferrous Wroughtnaut slain · Submit Trophy for next Tier!"
            ));
            case "danger", "warning" -> SynotaNetwork.sendToPlayer(player, new ShowBannerPacket(
                    ShowBannerPacket.Style.DANGER_WARNING,
                    3,
                    "NETHER PORTAL SEALED",
                    "Defeat the Aether Sun Spirit (Tier III: Scorched Depths) to enter"
            ));
            case "locked" -> SynotaNetwork.sendToPlayer(player, new ShowToastPacket(
                    ShowToastPacket.Kind.LOCKED,
                    "Tier-Locked Equipment",
                    "Requires Tier II: Sky & Steel (Defeat a Frontier Guardian)"
            ));
            case "death" -> SynotaNetwork.sendToPlayer(player, new ShowToastPacket(
                    ShowToastPacket.Kind.DEATH_STAKES,
                    "Frontier Death Stakes",
                    "29s 75c scattered · 5s 25c Guild toll · 2 soulbound kept"
            ));
            case "convergence" -> ConvergenceRitualHandler.startRitual(
                    player,
                    "MAGITECH CONVERGENCE",
                    "Tech & Magic united by " + player.getScoreboardName() + " · Tier V Awakens",
                    false
            );
            case "toast" -> SynotaNetwork.sendToPlayer(player, new ShowToastPacket(
                    ShowToastPacket.Kind.UNLOCK,
                    "Frontier HUD Active",
                    "Biome Banners, Tier Crest, Wallet Condenser & Selective Death Stakes online"
            ));
            default -> {
                SynotaNetwork.sendToPlayer(player, new ShowBannerPacket(
                        ShowBannerPacket.Style.MILESTONE,
                        tier.level,
                        "TIER " + tier.roman + " UNLOCKED",
                        tier.displayName + " · Frontier Guild Milestone"
                ));
                SynotaNetwork.sendToPlayer(player, new ShowToastPacket(
                        ShowToastPacket.Kind.UNLOCK,
                        "Frontier HUD Active",
                        "Biome Banners, Tier Crest, Wallet Condenser & Selective Death Stakes online"
                ));
            }
        }
        source.sendSuccess(() -> Component.literal("Triggered Synota Frontier HUD preview (" + mode + ")!"), false);
        return 1;
    }

    private static int executeStatus(CommandSourceStack source, ServerPlayer target) {
        int party = ProgressionSyncHandler.getPartyTier(target);
        int tech = ProgressionSyncHandler.getTechTier(target);
        int magic = ProgressionSyncHandler.getMagicTier(target);
        FrontierTier tier = FrontierTier.byLevel(party);

        String synergy = ProgressionSyncHandler.hasApexSynergy(tech, magic) ? "Apex Convergence"
                : (ProgressionSyncHandler.hasEarlySynergy(tech, magic) ? "Early Synergy" : "None");

        ResourceLocation dimId = target.serverLevel().dimension().location();
        Holder<Biome> biomeHolder = target.serverLevel().getBiome(target.blockPosition());
        ResourceLocation biomeId = biomeHolder.unwrapKey().map(k -> k.location()).orElse(null);
        BiomeTierResolver.BiomePresentation pres = BiomeTierResolver.resolvePresentation(
                dimId, biomeId, ProgressionSyncHandler.parseOverrides()
        );
        boolean danger = pres.tier().level > party;

        long totalCopper = DeathStakesHandler.computeTotalCarriedCopper(target);
        ItemStack equippedWallet = LightmansWalletBridge.getEquippedWallet(target);
        String walletInfo = TerrariaCoinHelper.isLightmansWallet(equippedWallet)
                ? ("Equipped (" + TerrariaCoinHelper.formatTerrariaCoins(LightmansWalletBridge.getWalletCopperValue(equippedWallet)) + ")")
                : "None equipped";

        source.sendSuccess(() -> Component.literal(
                "§6[Synota Core Status — " + target.getScoreboardName() + "]\n"
                        + "§eParty: §fTier " + tier.roman + " (" + tier.displayName + ") §8| §6Tech: §f" + tech
                        + " §8| §dMagic: §f" + magic + " §8| §bSynergy: §f" + synergy + "\n"
                        + "§eBiome: §f" + pres.biomeName() + " (" + (biomeId != null ? biomeId : "unknown") + ") -> Tier "
                        + pres.tier().roman + " [" + pres.regionLabel() + " · " + pres.flavorTag() + "]"
                        + (danger ? " §c[DANGER]" : " §a[SAFE]") + "\n"
                        + "§eCarried Unbanked Wealth: §f" + TerrariaCoinHelper.formatTerrariaCoins(totalCopper)
                        + " §8| §eWallet Slot: §f" + walletInfo
        ), false);
        return 1;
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
