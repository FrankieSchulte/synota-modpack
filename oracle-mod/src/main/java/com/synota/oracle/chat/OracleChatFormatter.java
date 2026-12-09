package com.synota.oracle.chat;

import com.synota.oracle.admin.VerityAdminExecutor;
import com.synota.oracle.admin.VerityAdminManager;
import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.context.CuriosInspector;
import com.synota.oracle.context.NbtSanitizer;
import com.synota.oracle.context.WorldContextSnapshot;
import com.synota.oracle.http.OracleHttpClient;
import com.synota.oracle.memory.ConversationMemory;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Verity-themed chat formatting for /verity & /ask replies (with /oracle more overflow pagination),
 * /oracle inspect snapshots, /oracle status, OP configuration commands, and clickable utility actions
 * (server-only safe, no custom client mod required).
 */
public final class OracleChatFormatter {
    private static final int MAX_RENDERED_LINES = 18;
    public static final int OVERFLOW_PAGE_SIZE = 16;

    private OracleChatFormatter() {}

    public static void sendThinking(ServerPlayer player, WorldContextSnapshot snapshot) {
        MutableComponent msg = prefix()
                .append(Component.literal(" Thinking...").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        String focus = snapshot.primaryFocusLabel();
        if (focus != null && !focus.isBlank()) {
            String badge = snapshot.targetEntity() != null ? " [Target: " + focus + "]" : " [Looking at: " + focus + "]";
            msg.append(Component.literal(badge).withStyle(ChatFormatting.GOLD));
        }
        player.sendSystemMessage(msg);
    }

    public static void sendError(ServerPlayer player, String errorMessage) {
        player.sendSystemMessage(
                prefix().append(Component.literal(" " + errorMessage).withStyle(ChatFormatting.RED))
        );
    }

    public static void sendPrivateError(CommandSourceStack source, String errorMessage) {
        source.sendSystemMessage(
                prefix().append(Component.literal(" " + errorMessage).withStyle(ChatFormatting.RED))
        );
    }

    public static void sendInfo(ServerPlayer player, String infoMessage) {
        player.sendSystemMessage(
                prefix().append(Component.literal(" " + infoMessage).withStyle(ChatFormatting.GRAY))
        );
    }

    public static void sendVoiceTranscriptEcho(ServerPlayer player, String transcript) {
        if (player == null || transcript == null || transcript.isBlank()) {
            return;
        }
        player.sendSystemMessage(
                Component.literal("[You → Verity] ").withStyle(ChatFormatting.AQUA)
                        .append(Component.literal(transcript.trim()).withStyle(ChatFormatting.GRAY))
        );
    }

    public static void sendPrivateSuccess(CommandSourceStack source, String message) {
        source.sendSystemMessage(
                prefix().append(Component.literal(" " + message).withStyle(ChatFormatting.GREEN))
        );
    }

    public static void sendPrivateNote(CommandSourceStack source, String message) {
        source.sendSystemMessage(
                Component.literal("  ").append(Component.literal(message).withStyle(ChatFormatting.YELLOW))
        );
    }

    public static void sendAdminActionReceipts(ServerPlayer player, List<VerityAdminExecutor.ActionReceipt> receipts) {
        if (player == null || receipts == null || receipts.isEmpty()) {
            return;
        }
        for (VerityAdminExecutor.ActionReceipt r : receipts) {
            ChatFormatting iconColor = r.success() ? ChatFormatting.GREEN : ChatFormatting.RED;
            String icon = r.success() ? "✓ " : "✗ ";
            MutableComponent line = Component.literal("  [Verity Admin] ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(icon).withStyle(iconColor, ChatFormatting.BOLD))
                    .append(Component.literal(r.label()).withStyle(ChatFormatting.AQUA));
            if (r.detail() != null && !r.detail().isBlank() && !r.detail().equalsIgnoreCase("Executed")) {
                line.append(Component.literal(" — " + r.detail()).withStyle(r.success() ? ChatFormatting.GRAY : ChatFormatting.RED));
            }
            player.sendSystemMessage(line);
        }
    }

    public static void sendVerityAdminList(CommandSourceStack source, List<VerityAdminManager.AdminEntry> admins) {
        source.sendSystemMessage(
                Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                        .append(Component.literal("Verity Admin Permissions (explicit opt-in; OPs are NOT admin by default)").withStyle(ChatFormatting.GOLD))
        );
        if (admins == null || admins.isEmpty()) {
            source.sendSystemMessage(
                    Component.literal("  No players currently have Verity Admin permissions.").withStyle(ChatFormatting.GRAY)
            );
            source.sendSystemMessage(
                    Component.literal("  Grant with: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal("/verity admin <username>").withStyle(ChatFormatting.YELLOW))
            );
            return;
        }

        boolean isPlayer = source.getEntity() instanceof ServerPlayer;
        for (VerityAdminManager.AdminEntry entry : admins) {
            String rawName = entry.displayName();
            String commandName = rawName.replace(" (pending login)", "").trim();
            MutableComponent row = Component.literal("  ★ ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(rawName).withStyle(entry.online() ? ChatFormatting.GREEN : ChatFormatting.WHITE));
            if (entry.online()) {
                row.append(Component.literal(" (online)").withStyle(ChatFormatting.GRAY));
            }
            if (isPlayer) {
                row.append(Component.literal(" "))
                        .append(clickableButton(
                                "[Revoke]",
                                "/verity admin revoke " + commandName,
                                "Remove Verity Admin permissions from " + commandName,
                                ChatFormatting.RED
                        ));
            }
            source.sendSystemMessage(row);
        }
        source.sendSystemMessage(
                Component.literal("  Commands: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("/verity admin <username>").withStyle(ChatFormatting.YELLOW))
                        .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(Component.literal("/verity admin revoke <username>").withStyle(ChatFormatting.YELLOW))
                        .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(Component.literal("/verity admin list").withStyle(ChatFormatting.YELLOW))
        );
    }

    public static void sendAlreadyAdminNotice(CommandSourceStack source, String displayName) {
        MutableComponent msg = prefix()
                .append(Component.literal(" " + displayName + " already has Verity Admin permissions. ").withStyle(ChatFormatting.YELLOW));
        if (source.getEntity() instanceof ServerPlayer) {
            msg.append(clickableButton(
                    "[Revoke]",
                    "/verity admin revoke " + displayName,
                    "Revoke Verity Admin permissions from " + displayName,
                    ChatFormatting.RED
            ));
        } else {
            msg.append(Component.literal("Use /verity admin revoke " + displayName + " to remove.").withStyle(ChatFormatting.GRAY));
        }
        source.sendSystemMessage(msg);
    }

    public static void sendAnswer(
            ServerPlayer player,
            WorldContextSnapshot snapshot,
            OracleHttpClient.OracleResponse response,
            ConversationMemory memory
    ) {
        List<String> cleanedLines = cleanAnswerLines(response.answer());
        if (cleanedLines.isEmpty()) {
            return;
        }

        int toShow = Math.min(cleanedLines.size(), MAX_RENDERED_LINES);
        for (int i = 0; i < toShow; i++) {
            MutableComponent line = formatAnswerLine(cleanedLines.get(i));
            if (i == 0) {
                player.sendSystemMessage(
                        Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW).append(line)
                );
            } else {
                player.sendSystemMessage(Component.literal(" ").append(line));
            }
        }

        int overflowCount = Math.max(0, cleanedLines.size() - toShow);
        if (overflowCount > 0) {
            memory.setOverflowLines(player.getUUID(), cleanedLines.subList(toShow, cleanedLines.size()));
            player.sendSystemMessage(
                    Component.literal(" ")
                            .append(clickableButton(
                                    "[Show More (+" + overflowCount + ")]",
                                    "/verity more",
                                    "Display the remaining " + overflowCount + " lines of Verity's reply",
                                    ChatFormatting.YELLOW
                            ))
            );
        } else {
            memory.setOverflowLines(player.getUUID(), List.of());
        }
    }

    public static void sendOverflowPage(ServerPlayer player, List<String> pageLines, int remainingAfter) {
        for (int i = 0; i < pageLines.size(); i++) {
            MutableComponent line = formatAnswerLine(pageLines.get(i));
            if (i == 0) {
                player.sendSystemMessage(
                        Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW).append(line)
                );
            } else {
                player.sendSystemMessage(Component.literal(" ").append(line));
            }
        }
        if (remainingAfter > 0) {
            player.sendSystemMessage(
                    Component.literal(" ")
                            .append(clickableButton(
                                    "[Show More (+" + remainingAfter + ")]",
                                    "/verity more",
                                    "Display the remaining " + remainingAfter + " lines",
                                    ChatFormatting.YELLOW
                            ))
            );
        }
    }

    public static void sendInspectReport(ServerPlayer player, WorldContextSnapshot snapshot) {
        WorldContextSnapshot.PlayerContext p = snapshot.player();
        player.sendSystemMessage(
                Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                        .append(Component.literal("Live World Snapshot (Local Debug · 0 Tokens)").withStyle(ChatFormatting.GOLD))
        );

        if (snapshot.companion() != null) {
            WorldContextSnapshot.CompanionContext c = snapshot.companion();
            String compSummary = c.location() + " (" + c.mode() + ") · Affinity " + c.karma() + "/20 (" + c.affinityBand()
                    + ") · Facts: " + (c.rememberedFacts() != null ? c.rememberedFacts().size() : 0)
                    + (snapshot.isAdminAuthorized() ? " · Verity Admin: ACTIVE" : "");
            player.sendSystemMessage(
                    Component.literal("  Companion: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(compSummary).withStyle(snapshot.isAdminAuthorized() ? ChatFormatting.GOLD : ChatFormatting.YELLOW))
            );
        }

        if (snapshot.isMushroomKingdom()) {
            WorldContextSnapshot.MushroomKingdomContext mk = snapshot.mushroomKingdom();
            player.sendSystemMessage(
                    Component.literal("  Mushroom Kingdom: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(mk.area() + " (" + p.x() + ", " + p.y() + ", " + p.z() + ")")
                                    .withStyle(ChatFormatting.GOLD))
            );
            StringBuilder sm64Line = new StringBuilder();
            sm64Line.append("Stars ").append(mk.starsCollected()).append('/').append(mk.totalStars())
                    .append(" · Coins ").append(mk.coins())
                    .append(" · Red Coins ").append(mk.redCoins()).append("/8");
            if (mk.activeCourseAct() > 0) {
                sm64Line.append(" · Act ").append(mk.activeCourseAct());
            }
            if (mk.wingCapUnlocked()) {
                sm64Line.append(" · Wing Cap");
            }
            if (mk.cannonsUnlocked()) {
                sm64Line.append(" · Cannons Open");
            }
            player.sendSystemMessage(
                    Component.literal("  Progress: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(sm64Line.toString()).withStyle(ChatFormatting.YELLOW))
            );
        } else {
            player.sendSystemMessage(
                    Component.literal("  Player: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(p.dimension() + " · " + p.biome() + " (" + p.x() + ", " + p.y() + ", " + p.z() + ")")
                                    .withStyle(ChatFormatting.WHITE))
            );

            player.sendSystemMessage(
                    Component.literal("  Progression: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(p.stages().partyTierName()
                                    + " | Tech T" + p.stages().techTier()
                                    + " | Magic T" + p.stages().magicTier()
                                    + " [" + String.join(", ", p.stages().sources()) + "]")
                                    .withStyle(ChatFormatting.YELLOW))
            );

            if (p.stages().bossChecklist() != null) {
                var bc = p.stages().bossChecklist();
                String bossLine = bc.remainingBosses().isEmpty()
                        ? bc.unlockRequirement()
                        : ("Next -> " + bc.nextTierName() + " | Remaining: " + String.join(", ", bc.remainingBosses()));
                player.sendSystemMessage(
                        Component.literal("  Boss Gate: ").withStyle(ChatFormatting.GRAY)
                                .append(Component.literal(bossLine).withStyle(ChatFormatting.GOLD))
                );
            }

            if (p.nextQuests() != null && !p.nextQuests().nextQuests().isEmpty()) {
                var nq = p.nextQuests();
                String qLine = nq.chapterTitle() + " (" + nq.completedInChapter() + "/" + nq.totalInChapter() + "): "
                        + String.join(" · ", nq.nextQuests());
                player.sendSystemMessage(
                        Component.literal("  Next Quests: ").withStyle(ChatFormatting.GRAY)
                                .append(Component.literal(qLine).withStyle(ChatFormatting.AQUA))
                );
            }

            if (snapshot.heldItemLock() != null) {
                var lock = snapshot.heldItemLock();
                player.sendSystemMessage(
                        Component.literal("  Held Lock: ").withStyle(ChatFormatting.GRAY)
                                .append(Component.literal(lock.hand() + " " + lock.itemId()
                                        + " requires " + lock.requiredStage()
                                        + " (source: " + lock.source() + ")")
                                        .withStyle(ChatFormatting.RED))
                );
            }
            if (snapshot.targetLock() != null) {
                var tLock = snapshot.targetLock();
                player.sendSystemMessage(
                        Component.literal("  Target Lock: ").withStyle(ChatFormatting.GRAY)
                                .append(Component.literal(tLock.blockId()
                                        + " requires " + tLock.requiredStage()
                                        + " (source: " + tLock.source() + ")")
                                        .withStyle(ChatFormatting.RED))
                );
            }
        }

        if (p.mainhand() != null) {
            player.sendSystemMessage(
                    Component.literal("  Mainhand: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(p.mainhand().itemId() + " x" + p.mainhand().count())
                                    .withStyle(ChatFormatting.WHITE))
            );
        }

        StringBuilder gearLine = new StringBuilder();
        if (p.armor() != null && !p.armor().isEmpty()) {
            gearLine.append("Armor=").append(p.armor().size()).append("/4");
        }
        if (p.curios() != null && !p.curios().isEmpty()) {
            if (!gearLine.isEmpty()) gearLine.append(" | ");
            List<String> preview = new ArrayList<>();
            for (int i = 0; i < Math.min(3, p.curios().size()); i++) {
                CuriosInspector.EquippedCurio c = p.curios().get(i);
                preview.add(c.itemId());
            }
            gearLine.append("Curios(").append(p.curios().size()).append("): ").append(String.join(", ", preview));
            if (p.curios().size() > 3) gearLine.append(", ...");
        }
        if (p.activeEffects() != null && !p.activeEffects().isEmpty()) {
            if (!gearLine.isEmpty()) gearLine.append(" | ");
            List<String> effPreview = new ArrayList<>();
            for (int i = 0; i < Math.min(3, p.activeEffects().size()); i++) {
                effPreview.add(p.activeEffects().get(i).compactLabel());
            }
            gearLine.append("Effects: ").append(String.join(", ", effPreview));
        }
        if (!gearLine.isEmpty()) {
            player.sendSystemMessage(
                    Component.literal("  Gear/Effects: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(gearLine.toString()).withStyle(ChatFormatting.WHITE))
            );
        }

        if (snapshot.targetEntity() != null) {
            WorldContextSnapshot.TargetEntityContext e = snapshot.targetEntity();
            StringBuilder entDesc = new StringBuilder(e.entityId());
            if (e.living()) {
                entDesc.append(" [HP ").append(Math.round(e.health())).append('/').append(Math.round(e.maxHealth())).append(']');
                if (e.bossLike()) {
                    entDesc.append(" [BOSS]");
                }
            } else if (e.droppedItemSummary() != null && !e.droppedItemSummary().isBlank()) {
                entDesc.append(" [").append(e.droppedItemSummary()).append(']');
            }
            entDesc.append(" @ ").append(Math.round(e.distance() * 10.0) / 10.0).append("m");
            player.sendSystemMessage(
                    Component.literal("  Target Entity: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(entDesc.toString()).withStyle(e.bossLike() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA))
            );
        } else if (snapshot.targetBlock() != null) {
            WorldContextSnapshot.TargetBlockContext t = snapshot.targetBlock();
            StringBuilder stateStr = new StringBuilder();
            if (!t.blockStateProperties().isEmpty()) {
                stateStr.append('[');
                int idx = 0;
                for (Map.Entry<String, String> entry : t.blockStateProperties().entrySet()) {
                    if (idx++ > 0) stateStr.append(", ");
                    stateStr.append(entry.getKey()).append('=').append(entry.getValue());
                    if (idx >= 5 && t.blockStateProperties().size() > 5) {
                        stateStr.append(", ...");
                        break;
                    }
                }
                stateStr.append(']');
            }
            String faceSuffix = (t.hitFace() != null && !t.hitFace().isBlank()) ? " face=" + t.hitFace() : "";
            player.sendSystemMessage(
                    Component.literal("  Target: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(t.blockId() + stateStr + faceSuffix + " @ (" + t.x() + ", " + t.y() + ", " + t.z() + ")")
                                    .withStyle(ChatFormatting.AQUA))
            );

            if (t.blockEntity() != null) {
                NbtSanitizer.BlockEntityInspection be = t.blockEntity();
                StringBuilder capSummary = new StringBuilder();
                if (be.energy() != null) {
                    capSummary.append("FE ").append(be.energy().stored()).append('/').append(be.energy().capacity());
                    if (be.energy().probedSide() != null && !"any".equals(be.energy().probedSide())) {
                        capSummary.append('(').append(be.energy().probedSide()).append(')');
                    }
                }
                if (!be.fluidTanks().isEmpty()) {
                    if (!capSummary.isEmpty()) capSummary.append(" | ");
                    NbtSanitizer.FluidTankSummary first = be.fluidTanks().get(0);
                    capSummary.append("Tank0 ").append(first.fluidId()).append(' ')
                            .append(first.amountMb()).append('/').append(first.capacityMb()).append("mB");
                }
                if (be.totalSlots() > 0) {
                    if (!capSummary.isEmpty()) capSummary.append(" | ");
                    capSummary.append("Slots ").append(be.occupiedSlots()).append('/').append(be.totalSlots());
                }
                if (capSummary.isEmpty()) {
                    capSummary.append("NBT keys: ").append(be.sanitizedNbt().size());
                }
                player.sendSystemMessage(
                        Component.literal("  BlockEntity: ").withStyle(ChatFormatting.GRAY)
                                .append(Component.literal(capSummary.toString()).withStyle(ChatFormatting.WHITE))
                );
            }
        } else {
            player.sendSystemMessage(
                    Component.literal("  Target: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal("(looking at air)").withStyle(ChatFormatting.DARK_GRAY))
            );
        }

        if (snapshot.nearbyEntities() != null && !snapshot.nearbyEntities().isEmpty()) {
            StringBuilder nearEnt = new StringBuilder();
            int shown = 0;
            for (WorldContextSnapshot.NearbyEntitySummary ne : snapshot.nearbyEntities()) {
                if (shown++ >= 4) break;
                if (shown > 1) nearEnt.append(", ");
                nearEnt.append(ne.displayName()).append(ne.bossLike() ? "[BOSS]" : "")
                        .append('(').append(Math.round(ne.distance())).append("m)");
            }
            player.sendSystemMessage(
                    Component.literal("  Nearby Entities (" + snapshot.nearbyEntities().size() + "): ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(nearEnt.toString()).withStyle(ChatFormatting.WHITE))
            );
        }

        if (snapshot.nearbyScan() != null && !snapshot.nearbyScan().blockCounts().isEmpty()) {
            StringBuilder top = new StringBuilder();
            int shown = 0;
            for (Map.Entry<String, Integer> entry : snapshot.nearbyScan().blockCounts().entrySet()) {
                if (shown++ >= 5) break;
                if (shown > 1) top.append(", ");
                top.append(entry.getKey()).append(" x").append(entry.getValue());
            }
            player.sendSystemMessage(
                    Component.literal("  Nearby Blocks (" + snapshot.nearbyScan().blockCounts().size() + " types): ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(top.toString()).withStyle(ChatFormatting.WHITE))
            );
        }

        if (snapshot.liveRecipes() != null && !snapshot.liveRecipes().isEmpty()) {
            player.sendSystemMessage(
                    Component.literal("  Live Recipes Attached: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(snapshot.liveRecipes().size() + " recipe(s) from server RecipeManager")
                                    .withStyle(ChatFormatting.WHITE))
            );
        }

        List<WorldContextSnapshot.DiagnosticFinding> findings = snapshot.diagnostics();
        if (findings.isEmpty()) {
            player.sendSystemMessage(
                    Component.literal("  Diagnostics: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal("No deterministic issues detected.").withStyle(ChatFormatting.GREEN))
            );
        } else {
            player.sendSystemMessage(
                    Component.literal("  Diagnostics (" + findings.size() + "):").withStyle(ChatFormatting.GOLD)
            );
            for (WorldContextSnapshot.DiagnosticFinding f : findings) {
                ChatFormatting sevColor = switch (f.severity()) {
                    case ERROR -> ChatFormatting.RED;
                    case WARN -> ChatFormatting.YELLOW;
                    case INFO -> ChatFormatting.AQUA;
                };
                player.sendSystemMessage(
                        Component.literal("   [" + f.severity().name() + "] ").withStyle(sevColor, ChatFormatting.BOLD)
                                .append(Component.literal(f.message()).withStyle(ChatFormatting.WHITE))
                );
                if (f.suggestion() != null && !f.suggestion().isBlank()) {
                    player.sendSystemMessage(
                            Component.literal("     → " + f.suggestion()).withStyle(ChatFormatting.GRAY)
                    );
                }
            }
        }
    }

    public static void sendStatusReport(
            CommandSourceStack source,
            OracleConfig.ResolvedBackend backend,
            OracleConfig.ResolvedTts tts,
            int turnCount
    ) {
        boolean enabled = OracleConfig.SERVER.enabled.get();
        source.sendSystemMessage(
                Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                        .append(Component.literal("Companion Status").withStyle(ChatFormatting.GOLD))
        );
        source.sendSystemMessage(kvLine("Enabled", enabled ? "yes" : "no", enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
        source.sendSystemMessage(kvLine("Personality", OracleConfig.resolvePersonalityMode(), ChatFormatting.YELLOW));
        source.sendSystemMessage(kvLine("Brain Mode", backend.mode().name().toLowerCase() + " (" + backend.endpointHost() + ")", ChatFormatting.YELLOW));
        source.sendSystemMessage(kvLine("Brain Model", backend.model(), backend.isRetiredGemini25Model() ? ChatFormatting.RED : ChatFormatting.WHITE));
        if (backend.isRetiredGemini25Model()) {
            MutableComponent warn = Component.literal("  ⚠ Warning: ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                    .append(Component.literal("Google retired '" + backend.model() + "' for new Gemini API keys (causes HTTP 404). ")
                            .withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal("Run /oracle setmodel gemini-3.5-flash-lite (15 RPM) or gemini-3.8-flash (5 RPM).")
                            .withStyle(ChatFormatting.WHITE));
            source.sendSystemMessage(warn);
            if (source.getEntity() instanceof ServerPlayer) {
                source.sendSystemMessage(
                        Component.literal("    ")
                                .append(clickableButton(
                                        "[Switch to gemini-3.5-flash-lite]",
                                        "/oracle setmodel gemini-3.5-flash-lite",
                                        "Recommended default: 15 RPM free tier (ideal for 4-6 co-op players)",
                                        ChatFormatting.GREEN
                                ))
                                .append(Component.literal(" "))
                                .append(clickableButton(
                                        "[Use gemini-3.8-flash]",
                                        "/oracle setmodel gemini-3.8-flash",
                                        "Higher reasoning model (5 RPM free tier)",
                                        ChatFormatting.AQUA
                                ))
                                .append(Component.literal(" "))
                                .append(clickableButton(
                                        "[List Models]",
                                        "/oracle models",
                                        "Query GET <baseUrl>/models for live slugs",
                                        ChatFormatting.YELLOW
                                ))
                );
            }
        }
        source.sendSystemMessage(kvLine(
                "Brain API Key",
                backend.apiKeySource() + (backend.apiKeyRequired() && !backend.hasApiKey() ? " (REQUIRED!)" : ""),
                backend.hasApiKey() || !backend.apiKeyRequired() ? ChatFormatting.GREEN : ChatFormatting.RED
        ));
        String voiceDesc = !tts.enabled()
                ? "disabled"
                : tts.provider() + "/" + (tts.voice().isBlank() ? "(default)" : tts.voice())
                + " · model=" + (tts.model().isBlank() ? "(default)" : tts.model())
                + " · key=" + tts.apiKeySource()
                + (backend.mode() == OracleConfig.BackendMode.SIDECAR ? " (sidecar TTS preferred if active)" : "");
        source.sendSystemMessage(kvLine("Verity Voice", voiceDesc, tts.enabled() && (!tts.apiKeyRequired() || tts.hasApiKey()) ? ChatFormatting.YELLOW : ChatFormatting.RED));
        source.sendSystemMessage(kvLine(
                "Limits",
                "cooldown=" + OracleConfig.SERVER.cooldownSeconds.get() + "s, memory=" + turnCount + "/" + OracleConfig.SERVER.memoryTurns.get() + " turns",
                ChatFormatting.GRAY
        ));
        if (source.getEntity() instanceof ServerPlayer sp) {
            boolean isAdmin = VerityAdminManager.isVerityAdmin(sp);
            source.sendSystemMessage(kvLine(
                    "Verity Admin",
                    isAdmin ? "ACTIVE (Verity obeys your world commands)" : "off (OPs must run /verity admin <username>)",
                    isAdmin ? ChatFormatting.GOLD : ChatFormatting.GRAY
            ));
        }
    }

    public static void sendModelList(
            CommandSourceStack source,
            OracleConfig.ResolvedBackend backend,
            OracleHttpClient.ModelListResult result
    ) {
        if (!result.success()) {
            sendPrivateError(source, result.errorMessage());
            return;
        }
        source.sendSystemMessage(
                Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                        .append(Component.literal("Available Models · " + result.endpointHost()
                                + " (" + result.latencyMs() + "ms)").withStyle(ChatFormatting.GOLD))
        );

        List<String> models = result.models();
        if (models.isEmpty()) {
            sendPrivateNote(source, "No chat models were returned by " + result.endpointHost() + "/models.");
            return;
        }

        boolean isPlayer = source.getEntity() instanceof ServerPlayer;
        int limit = Math.min(models.size(), 24);
        for (int i = 0; i < limit; i++) {
            String slug = models.get(i);
            boolean active = slug.equalsIgnoreCase(backend.model());
            MutableComponent row = Component.literal(active ? "  ★ " : "  • ")
                    .withStyle(active ? ChatFormatting.GREEN : ChatFormatting.YELLOW)
                    .append(Component.literal(slug).withStyle(active ? ChatFormatting.GREEN : ChatFormatting.AQUA));
            if (active) {
                row.append(Component.literal(" (active)").withStyle(ChatFormatting.GRAY));
            } else if (isPlayer) {
                row.append(Component.literal(" "))
                        .append(clickableButton(
                                "[Use]",
                                "/oracle setmodel " + slug,
                                "Switch Verity to " + slug + " immediately",
                                ChatFormatting.GREEN
                        ));
            }
            source.sendSystemMessage(row);
        }

        if (models.size() > limit) {
            source.sendSystemMessage(
                    Component.literal("  ... +" + (models.size() - limit) + " more chat model(s) (" + result.totalReturned() + " total returned).")
                            .withStyle(ChatFormatting.DARK_GRAY)
            );
        } else if (result.totalReturned() > models.size()) {
            source.sendSystemMessage(
                    Component.literal("  Showing " + models.size() + " chat model(s) out of " + result.totalReturned() + " total endpoints.")
                            .withStyle(ChatFormatting.DARK_GRAY)
            );
        }

        source.sendSystemMessage(
                Component.literal("  Tip: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("Gemini free-tier picks: gemini-3.5-flash-lite (15 RPM), gemini-3.1-flash-lite (15 RPM), gemini-3.8-flash (5 RPM).")
                                .withStyle(ChatFormatting.DARK_GRAY))
        );
    }

    public static void sendHelp(CommandSourceStack source, boolean showOpCommands) {
        source.sendSystemMessage(
                Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                        .append(Component.literal("Companion Commands").withStyle(ChatFormatting.GOLD))
        );
        source.sendSystemMessage(helpRow("/verity <question> (or /ask <question>)", "Talk to Verity about what you're looking at, holding, or building."));
        source.sendSystemMessage(helpRow("Hold ] (Right Bracket)", "Push-to-Talk voice query via Simple Voice Chat (rebindable under Verity controls)."));
        source.sendSystemMessage(helpRow("/verity summon · /verity pocket", "Summon Verity beside you or tuck into inventory as a Verity Orb (Shift+Right-Click works too)."));
        source.sendSystemMessage(helpRow("/verity follow · /verity stay", "Tell Verity to follow your shoulder or stay hovering in place."));
        source.sendSystemMessage(helpRow("/verity remember <fact> · /verity forget <key>", "Store or clear persistent memories (e.g. /verity remember base=120, 68, -340). Use /verity memory to list."));
        source.sendSystemMessage(helpRow("/verity stop · /verity mute", "Stop current voice playback or toggle Verity's voice mute locally."));
        source.sendSystemMessage(helpRow("/verity inspect · /verity more · /verity clear · /verity status", "Debug live snapshot (0 tokens), show extra lines, clear chat memory, or check config."));
        if (showOpCommands) {
            source.sendSystemMessage(Component.literal("  OP Live Testing & Verity Admin Commands (private, never broadcast):").withStyle(ChatFormatting.GOLD));
            source.sendSystemMessage(helpRow("/verity admin <username> · /verity admin revoke <username> · /verity admin list", "Grant, revoke, or list explicit Verity Admin permissions (OPs do NOT get Verity Admin by default)."));
            source.sendSystemMessage(helpRow("/oracle strike <x y z|player|looking> · /oracle swarm <entity> <count> <loc>", "Manually test an Orbital Railgun strike or safe mob swarm spawn."));
            source.sendSystemMessage(helpRow("/oracle setkey <apiKey> · /oracle clearkey", "Save or clear API key in local config/synota_oracle-server.toml."));
            source.sendSystemMessage(helpRow("/oracle models", "Query GET <baseUrl>/models and list live chat model slugs privately."));
            source.sendSystemMessage(helpRow("/oracle setmodel <model> · /oracle seturl <url|preset>", "Switch model (gemini-3.5-flash-lite [15 RPM], gemini-3.8-flash [5 RPM], gemini-3.1-flash-lite [15 RPM]) or URL preset."));
            source.sendSystemMessage(helpRow("/oracle setvoice <provider> [voiceId]", "Switch TTS voice: groq (daniel default), gemini (Charon), kokoro/openai (am_fenrir), cartesia (sonic-3.5), fish, none."));
            source.sendSystemMessage(helpRow("/oracle setttskey <key> · /oracle clearttskey · /oracle setttsmodel <model>", "Set/clear TTS key or pick TTS model (e.g. canopylabs/orpheus-v1-english, gemini-3.8-flash-lite-tts)."));
            source.sendSystemMessage(helpRow("/oracle setttsurl <url|preset> · /oracle testvoice", "Override TTS URL or run a live 1-sentence voice playback diagnostic."));
            source.sendSystemMessage(helpRow("/oracle personality <verity|friendly> · /oracle voice <on|off>", "Switch personality mode (default: verity) or toggle server-side TTS."));
        }
    }

    private static List<String> cleanAnswerLines(String rawAnswer) {
        String normalized = rawAnswer.replace("\r\n", "\n").replace('\r', '\n');
        String[] rawLines = normalized.split("\n");
        List<String> cleaned = new ArrayList<>();
        for (String rawLine : rawLines) {
            String trimmed = rawLine.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("```")) {
                continue;
            }
            while (trimmed.startsWith("#")) {
                trimmed = trimmed.substring(1).trim();
            }
            if (!trimmed.isEmpty()) {
                cleaned.add(trimmed);
            }
        }
        return cleaned;
    }

    private static MutableComponent formatAnswerLine(String trimmed) {
        if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
            return Component.literal("• ").withStyle(ChatFormatting.YELLOW)
                    .append(parseInlineFormatting(trimmed.substring(2).trim(), ChatFormatting.WHITE));
        }
        return parseInlineFormatting(trimmed, ChatFormatting.WHITE);
    }

    private static MutableComponent prefix() {
        return Component.literal("[Verity]").withStyle(ChatFormatting.YELLOW);
    }

    private static MutableComponent kvLine(String key, String value, ChatFormatting valueColor) {
        return Component.literal("  " + key + ": ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(value).withStyle(valueColor));
    }

    private static MutableComponent helpRow(String cmd, String desc) {
        return Component.literal("  " + cmd).withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(" — " + desc).withStyle(ChatFormatting.GRAY));
    }

    private static MutableComponent clickableButton(String label, String command, String hoverText, ChatFormatting color) {
        return Component.literal(label).withStyle(
                Style.EMPTY
                        .withColor(color)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(hoverText)))
        );
    }

    private static MutableComponent parseInlineFormatting(String text, ChatFormatting defaultColor) {
        MutableComponent out = Component.empty();
        int i = 0;
        int len = text.length();
        StringBuilder buf = new StringBuilder();

        while (i < len) {
            if (i + 1 < len && text.charAt(i) == '*' && text.charAt(i + 1) == '*') {
                int close = text.indexOf("**", i + 2);
                if (close > i + 2) {
                    flushBuffer(out, buf, defaultColor);
                    String boldSpan = text.substring(i + 2, close);
                    out.append(Component.literal(boldSpan).withStyle(ChatFormatting.YELLOW));
                    i = close + 2;
                    continue;
                }
            }
            if (text.charAt(i) == '`') {
                int close = text.indexOf('`', i + 1);
                if (close > i + 1) {
                    flushBuffer(out, buf, defaultColor);
                    String codeSpan = text.substring(i + 1, close);
                    out.append(Component.literal(codeSpan).withStyle(ChatFormatting.AQUA));
                    i = close + 1;
                    continue;
                }
            }
            buf.append(text.charAt(i));
            i++;
        }
        flushBuffer(out, buf, defaultColor);
        return out;
    }

    private static void flushBuffer(MutableComponent out, StringBuilder buf, ChatFormatting color) {
        if (!buf.isEmpty()) {
            out.append(Component.literal(buf.toString()).withStyle(color));
            buf.setLength(0);
        }
    }
}
