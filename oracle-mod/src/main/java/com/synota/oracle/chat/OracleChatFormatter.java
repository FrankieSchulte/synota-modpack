package com.synota.oracle.chat;

import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.context.NbtSanitizer;
import com.synota.oracle.context.WorldContextSnapshot;
import com.synota.oracle.http.OracleHttpClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;

/**
 * Frontier Guild styled chat formatting for /ask replies, /oracle inspect snapshots,
 * /oracle status, and clickable utility actions (server-only safe, no custom client mod needed).
 */
public final class OracleChatFormatter {
    private static final int MAX_RENDERED_LINES = 18;

    private OracleChatFormatter() {}

    public static void sendThinking(ServerPlayer player, WorldContextSnapshot snapshot) {
        MutableComponent msg = prefix()
                .append(Component.literal(" Consulting the Frontier Oracle...").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        if (snapshot.targetBlock() != null) {
            msg.append(Component.literal(" [Looking at: " + snapshot.targetBlock().displayName() + "]")
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        player.sendSystemMessage(msg);
    }

    public static void sendError(ServerPlayer player, String errorMessage) {
        player.sendSystemMessage(
                prefix().append(Component.literal(" " + errorMessage).withStyle(ChatFormatting.RED))
        );
    }

    public static void sendInfo(ServerPlayer player, String infoMessage) {
        player.sendSystemMessage(
                prefix().append(Component.literal(" " + infoMessage).withStyle(ChatFormatting.GRAY))
        );
    }

    public static void sendAnswer(
            ServerPlayer player,
            WorldContextSnapshot snapshot,
            OracleHttpClient.OracleResponse response
    ) {
        // Header line
        MutableComponent header = Component.literal("✦ ")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("Frontier Oracle").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        if (snapshot.targetBlock() != null) {
            header.append(Component.literal(" · " + snapshot.targetBlock().displayName())
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        player.sendSystemMessage(header);

        // Render answer lines cleanly with basic inline formatting (**bold**, `code`, bullet normalization)
        String normalized = response.answer().replace("\r\n", "\n").replace('\r', '\n');
        String[] rawLines = normalized.split("\n");
        int emitted = 0;
        for (String rawLine : rawLines) {
            String trimmed = rawLine.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("```")) {
                continue;
            }
            if (emitted >= MAX_RENDERED_LINES) {
                player.sendSystemMessage(Component.literal("  ... (reply trimmed for chat readability)").withStyle(ChatFormatting.DARK_GRAY));
                break;
            }

            // Strip markdown headings like "### Title"
            while (trimmed.startsWith("#")) {
                trimmed = trimmed.substring(1).trim();
            }

            MutableComponent lineComp;
            if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                lineComp = Component.literal(" • ").withStyle(ChatFormatting.GOLD)
                        .append(parseInlineFormatting(trimmed.substring(2).trim(), ChatFormatting.WHITE));
            } else {
                lineComp = Component.literal(" ").append(parseInlineFormatting(trimmed, ChatFormatting.WHITE));
            }
            player.sendSystemMessage(lineComp);
            emitted++;
        }

        // Optional RAG sources line (used when sidecar returns indexed doc paths)
        if (!response.sources().isEmpty()) {
            String joined = String.join(", ", response.sources().subList(0, Math.min(3, response.sources().size())));
            player.sendSystemMessage(
                    Component.literal("  Sources: ").withStyle(ChatFormatting.DARK_GRAY)
                            .append(Component.literal(joined).withStyle(ChatFormatting.GRAY))
            );
        }

        // Compact footer with clickable utility pills
        MutableComponent footer = Component.literal("  ")
                .append(Component.literal(response.modelUsed() + " · " + response.latencyMs() + "ms")
                        .withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("  "))
                .append(clickableButton("[Inspect]", "/oracle inspect", "Preview the live world snapshot & diagnostics without using AI tokens", ChatFormatting.DARK_AQUA))
                .append(Component.literal(" "))
                .append(clickableButton("[Clear Memory]", "/oracle clear", "Reset your Oracle conversation history", ChatFormatting.YELLOW));
        player.sendSystemMessage(footer);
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

        if (snapshot.targetBlock() != null) {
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
            player.sendSystemMessage(
                    Component.literal("  Target: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(t.blockId() + stateStr + " @ (" + t.x() + ", " + t.y() + ", " + t.z() + ")")
                                    .withStyle(ChatFormatting.AQUA))
            );

            if (t.blockEntity() != null) {
                NbtSanitizer.BlockEntityInspection be = t.blockEntity();
                StringBuilder capSummary = new StringBuilder();
                if (be.energy() != null) {
                    capSummary.append("FE ").append(be.energy().stored()).append('/').append(be.energy().capacity());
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

        if (snapshot.nearbyScan() != null && !snapshot.nearbyScan().blockCounts().isEmpty()) {
            StringBuilder top = new StringBuilder();
            int shown = 0;
            for (Map.Entry<String, Integer> entry : snapshot.nearbyScan().blockCounts().entrySet()) {
                if (shown++ >= 5) break;
                if (shown > 1) top.append(", ");
                top.append(entry.getKey()).append(" x").append(entry.getValue());
            }
            player.sendSystemMessage(
                    Component.literal("  Nearby (" + snapshot.nearbyScan().blockCounts().size() + " types): ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(top.toString()).withStyle(ChatFormatting.WHITE))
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

    public static void sendStatusReport(ServerPlayer player, OracleConfig.ResolvedBackend backend, int turnCount) {
        boolean enabled = OracleConfig.SERVER.enabled.get();
        player.sendSystemMessage(
                Component.literal("✦ ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .append(Component.literal("Synota Oracle Status").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
        );
        player.sendSystemMessage(kvLine("Enabled", enabled ? "yes" : "no", enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
        player.sendSystemMessage(kvLine("Mode", backend.mode().name().toLowerCase(), ChatFormatting.YELLOW));
        player.sendSystemMessage(kvLine("Endpoint", backend.endpointHost(), ChatFormatting.WHITE));
        player.sendSystemMessage(kvLine("Model", backend.model(), ChatFormatting.WHITE));
        player.sendSystemMessage(kvLine(
                "API Key",
                backend.apiKeySource() + (backend.apiKeyRequired() && !backend.hasApiKey() ? " (REQUIRED!)" : ""),
                backend.hasApiKey() || !backend.apiKeyRequired() ? ChatFormatting.GREEN : ChatFormatting.RED
        ));
        player.sendSystemMessage(kvLine(
                "Limits",
                "cooldown=" + OracleConfig.SERVER.cooldownSeconds.get() + "s, memory=" + turnCount + "/" + OracleConfig.SERVER.memoryTurns.get() + " turns",
                ChatFormatting.GRAY
        ));
    }

    public static void sendHelp(ServerPlayer player) {
        player.sendSystemMessage(
                Component.literal("✦ ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .append(Component.literal("Frontier Oracle Commands").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
        );
        player.sendSystemMessage(helpRow("/ask <question>", "Ask about the block you're looking at, held item, or pack progression."));
        player.sendSystemMessage(helpRow("/oracle inspect", "Show your live world snapshot & deterministic diagnostics (no AI call)."));
        player.sendSystemMessage(helpRow("/oracle clear", "Clear your conversation memory with the Oracle."));
        player.sendSystemMessage(helpRow("/oracle status", "Show active backend mode, model, and cooldown status."));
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
