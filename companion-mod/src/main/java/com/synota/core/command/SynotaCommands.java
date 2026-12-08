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
import com.synota.core.skills.PlayerSkillData;
import com.synota.core.skills.SkillCategory;
import com.synota.core.skills.SkillCombatHandler;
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
    private static final SuggestionProvider<CommandSourceStack> SKILL_CAT_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(List.of("melee", "ranged", "magic", "defense", "held", "all"), builder);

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
                        // /synota skills <status|levelup|addxp|respec|reset> — Roguelike Combat Mastery controls & Tome hooks
                        .then(Commands.literal("skills")
                                .then(Commands.literal("status")
                                        .executes(ctx -> executeSkillStatus(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .executes(ctx -> executeSkillStatus(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
                                        )
                                )
                                .then(Commands.literal("levelup")
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .then(Commands.argument("category", StringArgumentType.word())
                                                        .suggests(SKILL_CAT_SUGGESTIONS)
                                                        .executes(ctx -> executeSkillLevelUp(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"), StringArgumentType.getString(ctx, "category"), 1))
                                                        .then(Commands.argument("levels", IntegerArgumentType.integer(1, 50))
                                                                .executes(ctx -> executeSkillLevelUp(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"), StringArgumentType.getString(ctx, "category"), IntegerArgumentType.getInteger(ctx, "levels")))
                                                        )
                                                )
                                        )
                                )
                                .then(Commands.literal("addxp")
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .then(Commands.argument("category", StringArgumentType.word())
                                                        .suggests(SKILL_CAT_SUGGESTIONS)
                                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000))
                                                                .executes(ctx -> executeSkillAddXp(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"), StringArgumentType.getString(ctx, "category"), IntegerArgumentType.getInteger(ctx, "amount")))
                                                        )
                                                )
                                        )
                                )
                                .then(Commands.literal("addreroll")
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .executes(ctx -> executeSkillAddReroll(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"), 1))
                                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 50))
                                                        .executes(ctx -> executeSkillAddReroll(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"), IntegerArgumentType.getInteger(ctx, "amount")))
                                                )
                                        )
                                )
                                .then(Commands.literal("respec")
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .executes(ctx -> executeSkillRespec(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"), "all"))
                                                .then(Commands.argument("category", StringArgumentType.word())
                                                        .suggests(SKILL_CAT_SUGGESTIONS)
                                                        .executes(ctx -> executeSkillRespec(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"), StringArgumentType.getString(ctx, "category")))
                                                )
                                        )
                                )
                                .then(Commands.literal("reset")
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .executes(ctx -> {
                                                    Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
                                                    for (ServerPlayer sp : players) {
                                                        SkillCombatHandler.resetPlayerAll(sp);
                                                    }
                                                    ctx.getSource().sendSuccess(() -> Component.literal("Reset all Roguelike Combat Mastery levels & perks for " + players.size() + " player(s)."), false);
                                                    return players.size();
                                                })
                                        )
                                )
                        )
                        // /synota tier <set|get> — move players cleanly to any tier (0..5) or inspect tier & active stages
                        .then(Commands.literal("tier")
                                .then(Commands.literal("set")
                                        .then(Commands.argument("tier", IntegerArgumentType.integer(0, 5))
                                                .executes(ctx -> executeTierSet(
                                                        ctx.getSource(),
                                                        List.of(ctx.getSource().getPlayerOrException()),
                                                        IntegerArgumentType.getInteger(ctx, "tier")
                                                ))
                                        )
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .then(Commands.argument("tier", IntegerArgumentType.integer(0, 5))
                                                        .executes(ctx -> executeTierSet(
                                                                ctx.getSource(),
                                                                EntityArgument.getPlayers(ctx, "players"),
                                                                IntegerArgumentType.getInteger(ctx, "tier")
                                                        ))
                                                )
                                        )
                                )
                                .then(Commands.literal("get")
                                        .executes(ctx -> executeTierGet(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .executes(ctx -> executeTierGet(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
                                        )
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
                                                SkillCombatHandler.syncPlayerNow(sp);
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
                dimId, biomeHolder, biomeId, ProgressionSyncHandler.parseOverrides()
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

    private static int executeSkillStatus(CommandSourceStack source, ServerPlayer target) {
        PlayerSkillData data = PlayerSkillData.load(target);
        int partyTier = ProgressionSyncHandler.getPartyTier(target);
        int cap = PlayerSkillData.getTierCap(partyTier);
        StringBuilder sb = new StringBuilder();
        sb.append("§6[Roguelike Combat Mastery — ").append(target.getScoreboardName())
                .append(" · Tier Cap Lv.").append(cap).append("]\n");
        for (SkillCategory c : SkillCategory.values()) {
            int lv = data.getLevel(c);
            int xp = data.getXp(c);
            int req = PlayerSkillData.xpRequiredForNextLevel(lv);
            sb.append("§e").append(c.displayName).append(": §fLv.").append(lv).append("/").append(cap)
                    .append(" §7(").append(xp).append("/").append(req).append(" XP)  ");
        }
        sb.append("\n§ePending Drafts: §f").append(data.getPendingDrafts().size())
                .append(" §8| §ePerks: §f").append(data.getPerkRanksView().size())
                .append(" §8| §eReroll Points: §6").append(data.getRerollPoints());
        source.sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    private static int executeSkillAddReroll(CommandSourceStack source, Collection<ServerPlayer> players, int amount) {
        for (ServerPlayer sp : players) {
            SkillCombatHandler.addRerollPoints(sp, amount);
        }
        source.sendSuccess(() -> Component.literal("Granted +" + amount + " Reroll Point(s) to " + players.size() + " player(s)."), false);
        return players.size();
    }

    private static int executeSkillLevelUp(CommandSourceStack source, Collection<ServerPlayer> players, String rawCat, int count) {
        String key = rawCat.trim().toLowerCase(Locale.ROOT);
        int totalGained = 0;
        for (ServerPlayer sp : players) {
            if ("all".equals(key)) {
                for (SkillCategory c : SkillCategory.values()) {
                    totalGained += SkillCombatHandler.grantLevels(sp, c, count, false);
                }
            } else {
                SkillCategory c = "held".equals(key) ? SkillCombatHandler.inferHeldCategory(sp) : SkillCategory.byId(key);
                totalGained += SkillCombatHandler.grantLevels(sp, c, count, false);
            }
        }
        final int gainedFinal = totalGained;
        source.sendSuccess(() -> Component.literal("Granted " + gainedFinal + " combat level(s) across " + players.size() + " player(s)."), false);
        return gainedFinal;
    }

    private static int executeSkillAddXp(CommandSourceStack source, Collection<ServerPlayer> players, String rawCat, int amount) {
        String key = rawCat.trim().toLowerCase(Locale.ROOT);
        int count = 0;
        for (ServerPlayer sp : players) {
            if ("all".equals(key)) {
                for (SkillCategory c : SkillCategory.values()) {
                    SkillCombatHandler.grantCategoryXp(sp, c, amount, false);
                }
            } else {
                SkillCategory c = "held".equals(key) ? SkillCombatHandler.inferHeldCategory(sp) : SkillCategory.byId(key);
                SkillCombatHandler.grantCategoryXp(sp, c, amount, false);
            }
            count++;
        }
        final int countFinal = count;
        source.sendSuccess(() -> Component.literal("Granted " + amount + " " + key + " XP to " + countFinal + " player(s)."), false);
        return countFinal;
    }

    private static int executeTierSet(CommandSourceStack source, Collection<ServerPlayer> players, int targetTier) {
        FrontierTier ft = FrontierTier.byLevel(targetTier);
        int cap = PlayerSkillData.getTierCap(ft.level);
        ServerPlayer single = null;
        for (ServerPlayer sp : players) {
            ProgressionSyncHandler.setPlayerTierWithStages(sp, ft.level);
            SynotaNetwork.sendToPlayer(sp, new ShowToastPacket(
                    ShowToastPacket.Kind.INFO,
                    "Tier " + ft.roman + " · " + ft.displayName,
                    "Tier synced · Combat Mastery Cap: Lv." + cap
            ));
            single = sp;
        }
        String who = players.size() == 1 && single != null
                ? single.getScoreboardName()
                : (players.size() + " player(s)");
        source.sendSuccess(() -> Component.literal(
                "§6[Synota Tier] §fSet §e" + who + " §fto §6Tier " + ft.roman + " (" + ft.displayName + ") §7[Combat Cap: Lv." + cap + "]"
        ), true);
        return players.size();
    }

    private static int executeTierGet(CommandSourceStack source, ServerPlayer target) {
        int party = ProgressionSyncHandler.getPartyTier(target);
        int tech = ProgressionSyncHandler.getTechTier(target);
        int magic = ProgressionSyncHandler.getMagicTier(target);
        FrontierTier ft = FrontierTier.byLevel(party);
        int cap = PlayerSkillData.getTierCap(party);
        List<String> activeStages = ProgressionSyncHandler.getActiveTierStages(target);
        String stagesStr = activeStages.isEmpty() ? "None" : String.join(", ", activeStages);

        source.sendSuccess(() -> Component.literal(
                "§6[Synota Tier — " + target.getScoreboardName() + "]\n"
                        + "§eParty: §fTier " + ft.roman + " (" + ft.displayName + ") §7[Combat Cap: Lv." + cap + "]\n"
                        + "§6Tech: §f" + tech + " §8| §dMagic: §f" + magic + "\n"
                        + "§eActive Tier Stages: §f" + stagesStr
        ), false);
        return 1;
    }

    private static int executeSkillRespec(CommandSourceStack source, Collection<ServerPlayer> players, String rawCat) {
        String key = rawCat.trim().toLowerCase(Locale.ROOT);
        SkillCategory single = "all".equals(key) ? null : SkillCategory.byId(key);
        int totalDrafts = 0;
        for (ServerPlayer sp : players) {
            totalDrafts += SkillCombatHandler.respecPlayer(sp, single);
        }
        final int draftsFinal = totalDrafts;
        source.sendSuccess(() -> Component.literal("Respecced Roguelike Combat Mastery (" + draftsFinal + " draft(s) re-queued)."), false);
        return players.size();
    }
}
