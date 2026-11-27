package com.synota.oracle.chat;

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
 * Frontier Guild styled chat formatting for /ask replies (with /oracle more overflow pagination),
 * /oracle inspect snapshots, /oracle status, OP configuration commands, and clickable utility actions
 * (server-only safe, no custom client mod needed).
 */
public final class OracleChatFormatter {
    private static final int MAX_RENDERED_LINES = 18;
    public static final int OVERFLOW_PAGE_SIZE = 16;

    private OracleChatFormatter() {}

    public static void sendThinking(ServerPlayer player, WorldContextSnapshot snapshot) {
        MutableComponent msg = prefix()
                .append(Component.literal(" Consulting the Frontier Oracle...").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        String focus = snapshot.primaryFocusLabel();
        if (focus != null && !focus.isBlank()) {
            String badge = snapshot.targetEntity() != null ? " [Target: " + focus + "]" : " [Looking at: " + focus + "]";
            msg.append(Component.literal(badge).withStyle(ChatFormatting.DARK_AQUA));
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

    public static void sendAnswer(
            ServerPlayer player,
            WorldContextSnapshot snapshot,
            OracleHttpClient.OracleResponse response,
            ConversationMemory memory
    ) {
        // Header line
        MutableComponent header = Component.literal("✦ ")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("Frontier Oracle").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        String focus = snapshot.primaryFocusLabel();
        if (focus != null && !focus.isBlank()) {
            header.append(Component.literal(" · " + focus).withStyle(ChatFormatting.DARK_GRAY));
        }
        player.sendSystemMessage(header);

        // Normalize into non-empty cleaned lines so we can cleanly paginate anything > MAX_RENDERED_LINES
        List<String> cleanedLines = cleanAnswerLines(response.answer());
        int toShow = Math.min(cleanedLines.size(), MAX_RENDERED_LINES);
        for (int i = 0; i < toShow; i++) {
            player.sendSystemMessage(formatAnswerLine(cleanedLines.get(i)));
        }

        int overflowCount = Math.max(0, cleanedLines.size() - toShow);
        if (overflowCount > 0) {
            memory.setOverflowLines(player.getUUID(), cleanedLines.subList(toShow, cleanedLines.size()));
        } else {
            memory.setOverflowLines(player.getUUID(), List.of());
        }

        // Optional RAG sources line (used when sidecar returns indexed doc paths)
        if (!response.sources().isEmpty()) {
            String joined = String.join(", ", response.sources().subList(0, Math.min(3, response.sources().size())));
            player.sendSystemMessage(
                    Component.literal("  Sources: ").withStyle(ChatFormatting.DARK_GRAY)
                            .append(Component.literal(joined).withStyle(ChatFormatting.GRAY))
            );
        }

        // Compact footer with clickable utility pills (+ [Show More] if overflow exists!)
        MutableComponent footer = Component.literal("  ")
                .append(Component.literal(response.modelUsed() + " · " + response.latencyMs() + "ms")
                        .withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("  "));
        if (overflowCount > 0) {
            footer.append(clickableButton(
                    "[Show More (+" + overflowCount + ")]",
                    "/oracle more",
                    "Display the remaining " + overflowCount + " lines of this Oracle answer",
                    ChatFormatting.GREEN
            )).append(Component.literal(" "));
        }
        footer.append(clickableButton("[Inspect]", "/oracle inspect", "Preview the live world snapshot & diagnostics without using AI tokens", ChatFormatting.DARK_AQUA))
                .append(Component.literal(" "))
                .append(clickableButton("[Clear Memory]", "/oracle clear", "Reset your Oracle conversation history", ChatFormatting.YELLOW));
        player.sendSystemMessage(footer);
    }

    public static void sendOverflowPage(ServerPlayer player, List<String> pageLines, int remainingAfter) {
        player.sendSystemMessage(
                Component.literal("✦ ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .append(Component.literal("Frontier Oracle (Continued)").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
        );
        for (String line : pageLines) {
            player.sendSystemMessage(formatAnswerLine(line));
        }
        if (remainingAfter > 0) {
            player.sendSystemMessage(
                    Component.literal("  ")
                            .append(clickableButton(
                                    "[Show More (+" + remainingAfter + ")]",
                                    "/oracle more",
                                    "Display the remaining " + remainingAfter + " lines",
                                    ChatFormatting.GREEN
                            ))
            );
        }
    }

    public static void sendInspectReport(ServerPlayer player, WorldContextSnapshot snapshot) {
        WorldContextSnapshot.PlayerContext p = snapshot.player();
        player.sendSystemMessage(
                Component.literal("✦ ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .append(Component.literal("Oracle Live World Snapshot (Local Debug · 0 Tokens)").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
        );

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

        if (p.mainhand() != null) {
            player.sendSystemMessage(
                    Component.literal("  Mainhand: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(p.mainhand().itemId() + " x" + p.mainhand().count())
                                    .withStyle(ChatFormatting.WHITE))
            );
        }

        // Gear, Curios & Status Effects compact summary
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

    public static void sendStatusReport(CommandSourceStack source, OracleConfig.ResolvedBackend backend, int turnCount) {
        boolean enabled = OracleConfig.SERVER.enabled.get();
        source.sendSystemMessage(
                Component.literal("✦ ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .append(Component.literal("Synota Oracle Status").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
        );
        source.sendSystemMessage(kvLine("Enabled", enabled ? "yes" : "no", enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
        source.sendSystemMessage(kvLine("Mode", backend.mode().name().toLowerCase(), ChatFormatting.YELLOW));
        source.sendSystemMessage(kvLine("Endpoint", backend.endpointHost(), ChatFormatting.WHITE));
        source.sendSystemMessage(kvLine("Model", backend.model(), ChatFormatting.WHITE));
        source.sendSystemMessage(kvLine(
                "API Key",
                backend.apiKeySource() + (backend.apiKeyRequired() && !backend.hasApiKey() ? " (REQUIRED!)" : ""),
                backend.hasApiKey() || !backend.apiKeyRequired() ? ChatFormatting.GREEN : ChatFormatting.RED
        ));
        source.sendSystemMessage(kvLine(
                "Limits",
                "cooldown=" + OracleConfig.SERVER.cooldownSeconds.get() + "s, memory=" + turnCount + "/" + OracleConfig.SERVER.memoryTurns.get() + " turns",
                ChatFormatting.GRAY
        ));
    }

    public static void sendHelp(CommandSourceStack source, boolean showOpCommands) {
        source.sendSystemMessage(
                Component.literal("✦ ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .append(Component.literal("Frontier Oracle Commands").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
        );
        source.sendSystemMessage(helpRow("/ask <question>", "Ask about the block/boss you're looking at, held item, or pack progression."));
        source.sendSystemMessage(helpRow("/oracle inspect", "Show your live world/entity/gear snapshot & diagnostics (no AI call)."));
        source.sendSystemMessage(helpRow("/oracle more", "Show the next page of a longer Oracle reply if it was paginated."));
        source.sendSystemMessage(helpRow("/oracle clear", "Clear your conversation memory with the Oracle."));
        source.sendSystemMessage(helpRow("/oracle status", "Show active backend mode, model, and cooldown status."));
        if (showOpCommands) {
            source.sendSystemMessage(Component.literal("  OP Live Testing Commands (private, never broadcast):").withStyle(ChatFormatting.GOLD));
            source.sendSystemMessage(helpRow("/oracle setkey <apiKey>", "Save API key to local config/synota_oracle-server.toml immediately."));
            source.sendSystemMessage(helpRow("/oracle clearkey", "Clear the saved API key."));
            source.sendSystemMessage(helpRow("/oracle setmodel <model>", "Switch model live (e.g. gemini-2.5-flash, qwen2.5:7b)."));
            source.sendSystemMessage(helpRow("/oracle seturl <url|preset>", "Switch endpoint live (gemini, ollama, groq, openai, openrouter, or full URL)."));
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
            return Component.literal(" • ").withStyle(ChatFormatting.GOLD)
                    .append(parseInlineFormatting(trimmed.substring(2).trim(), ChatFormatting.WHITE));
        }
        return Component.literal(" ").append(parseInlineFormatting(trimmed, ChatFormatting.WHITE));
    }

    private static MutableComponent prefix() {
        return Component.literal("✦ ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("[Oracle]").withStyle(ChatFormatting.AQUA));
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

    /**
     * Lightweight parser turning **bold** and `code` spans into clean Minecraft ChatFormatting components.
     */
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
                    out.append(Component.literal(boldSpan).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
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
