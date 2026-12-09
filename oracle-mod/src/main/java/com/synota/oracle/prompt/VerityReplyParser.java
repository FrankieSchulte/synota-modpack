package com.synota.oracle.prompt;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses Verity's structured expression prefix ({@code [happy]}, {@code [neutral]}, {@code [serious]})
 * and action tags ({@code [action:follow]}, {@code [action:stay]}, {@code [action:remember:key=value]},
 * {@code [action:forget:key]}, plus admin-only {@code [action:cmd:...]}, {@code [action:strike:...]},
 * {@code [action:spawn:...]}), stripping all tags, markdown, and emojis cleanly before displaying in
 * chat or sending to TTS.
 *
 * <p>Uses balanced square-bracket scanning so Minecraft 1.21.1 commands containing target selectors
 * ({@code @e[type=creeper]}) or Data Components ({@code minecraft:diamond_sword[minecraft:enchantments={...}]})
 * are never truncated.
 */
public final class VerityReplyParser {
    private static final Pattern EXPR_TAG_RE = Pattern.compile("\\[(happy|neutral|serious)\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern ACTION_PREFIX_RE = Pattern.compile("\\[action:", Pattern.CASE_INSENSITIVE);
    private static final Pattern CODE_FENCE_RE = Pattern.compile("```[\\s\\S]*?```");
    private static final Pattern MULTI_SPACE_RE = Pattern.compile("[ \\t]{2,}");

    public enum ActionType {
        FOLLOW(false),
        STAY(false),
        REMEMBER(false),
        FORGET(false),
        ADMIN_CMD(true),
        ADMIN_STRIKE(true),
        ADMIN_SPAWN(true);

        private final boolean adminOnly;

        ActionType(boolean adminOnly) {
            this.adminOnly = adminOnly;
        }

        public boolean isAdminOnly() {
            return adminOnly;
        }
    }

    public record CompanionAction(ActionType type, String key, String value) {}

    public record ParsedReply(
            String expression,
            String cleanText,
            List<CompanionAction> actions
    ) {}

    private VerityReplyParser() {}

    public static ParsedReply parse(String rawReply) {
        if (rawReply == null || rawReply.isBlank()) {
            return new ParsedReply("neutral", "", List.of());
        }

        String expression = "neutral";
        Matcher exprMatcher = EXPR_TAG_RE.matcher(rawReply);
        if (exprMatcher.find()) {
            expression = exprMatcher.group(1).toLowerCase(Locale.ROOT);
        }
        String stripped = EXPR_TAG_RE.matcher(rawReply).replaceAll(" ");

        List<CompanionAction> actions = new ArrayList<>();
        String withoutActions = extractActionTags(stripped, actions);

        String clean = sanitizePlainSpeechText(withoutActions);
        return new ParsedReply(expression, clean, List.copyOf(actions));
    }

    private static String extractActionTags(String text, List<CompanionAction> outActions) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length());
        int pos = 0;
        int len = text.length();
        Matcher prefixMatcher = ACTION_PREFIX_RE.matcher(text);

        while (pos < len && prefixMatcher.find(pos)) {
            out.append(text, pos, prefixMatcher.start());
            int bodyStart = prefixMatcher.end();
            int i = bodyStart;
            int depth = 1;
            char inQuote = 0;
            boolean escaped = false;

            while (i < len && depth > 0) {
                char ch = text.charAt(i);
                if (inQuote != 0) {
                    if (escaped) {
                        escaped = false;
                    } else if (ch == '\\') {
                        escaped = true;
                    } else if (ch == inQuote) {
                        inQuote = 0;
                    }
                } else {
                    if (ch == '"' || ch == '\'') {
                        inQuote = ch;
                    } else if (ch == '[') {
                        depth++;
                    } else if (ch == ']') {
                        depth--;
                        if (depth == 0) {
                            break;
                        }
                    } else if (ch == '\n' && depth == 1) {
                        break;
                    }
                }
                i++;
            }

            String rawBody = text.substring(bodyStart, i).trim();
            CompanionAction parsed = parseSingleAction(rawBody);
            if (parsed != null) {
                outActions.add(parsed);
            }
            out.append(' ');
            pos = (i < len && text.charAt(i) == ']') ? (i + 1) : i;
        }
        if (pos < len) {
            out.append(text, pos, len);
        }
        return out.toString();
    }

    public static CompanionAction parseSingleAction(String rawSpec) {
        if (rawSpec == null || rawSpec.isBlank()) {
            return null;
        }
        String spec = rawSpec.trim();
        String lower = spec.toLowerCase(Locale.ROOT);
        if (lower.equals("follow")) {
            return new CompanionAction(ActionType.FOLLOW, "", "");
        }
        if (lower.equals("stay") || lower.equals("wait")) {
            return new CompanionAction(ActionType.STAY, "", "");
        }
        if (lower.startsWith("remember:")) {
            String body = spec.substring("remember:".length()).trim();
            int eq = body.indexOf('=');
            if (eq > 0 && eq + 1 < body.length()) {
                String k = body.substring(0, eq).trim();
                String v = body.substring(eq + 1).trim();
                if (!k.isEmpty() && !v.isEmpty()) {
                    return new CompanionAction(ActionType.REMEMBER, k, v);
                }
            } else if (!body.isEmpty()) {
                return new CompanionAction(ActionType.REMEMBER, "note", body);
            }
            return null;
        }
        if (lower.startsWith("forget:")) {
            String k = spec.substring("forget:".length()).trim();
            if (!k.isEmpty()) {
                return new CompanionAction(ActionType.FORGET, k, "");
            }
            return null;
        }
        if (lower.startsWith("cmd:")) {
            String body = spec.substring("cmd:".length()).trim();
            return body.isEmpty() ? null : new CompanionAction(ActionType.ADMIN_CMD, "cmd", body);
        }
        if (lower.startsWith("command:")) {
            String body = spec.substring("command:".length()).trim();
            return body.isEmpty() ? null : new CompanionAction(ActionType.ADMIN_CMD, "cmd", body);
        }
        if (lower.startsWith("run:")) {
            String body = spec.substring("run:".length()).trim();
            return body.isEmpty() ? null : new CompanionAction(ActionType.ADMIN_CMD, "cmd", body);
        }
        if (lower.startsWith("strike:")) {
            String body = spec.substring("strike:".length()).trim();
            return body.isEmpty() ? null : new CompanionAction(ActionType.ADMIN_STRIKE, "strike", body);
        }
        if (lower.startsWith("orbital_strike:")) {
            String body = spec.substring("orbital_strike:".length()).trim();
            return body.isEmpty() ? null : new CompanionAction(ActionType.ADMIN_STRIKE, "strike", body);
        }
        if (lower.startsWith("orbital:")) {
            String body = spec.substring("orbital:".length()).trim();
            return body.isEmpty() ? null : new CompanionAction(ActionType.ADMIN_STRIKE, "strike", body);
        }
        if (lower.startsWith("spawn:")) {
            String body = spec.substring("spawn:".length()).trim();
            return body.isEmpty() ? null : new CompanionAction(ActionType.ADMIN_SPAWN, "spawn", body);
        }
        if (lower.startsWith("swarm:")) {
            String body = spec.substring("swarm:".length()).trim();
            return body.isEmpty() ? null : new CompanionAction(ActionType.ADMIN_SPAWN, "spawn", body);
        }
        return null;
    }

    /**
     * Converts any accidental LLM markdown, bullets, headings, or emojis into clean plain spoken prose.
     */
    public static String sanitizePlainSpeechText(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String s = CODE_FENCE_RE.matcher(text).replaceAll(" ");
        s = s.replace("**", "")
                .replace("__", "")
                .replace("`", "")
                .replace("•", "")
                .replace("☺", "");

        // Flatten lines & strip accidental markdown bullets/headings cleanly
        String[] lines = s.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        StringBuilder joined = new StringBuilder();
        for (String rawLine : lines) {
            String line = rawLine.trim();
            while (line.startsWith("#")) {
                line = line.substring(1).trim();
            }
            if (line.startsWith("- ") || line.startsWith("* ")) {
                line = line.substring(2).trim();
            }
            if (line.isEmpty()) {
                continue;
            }
            if (!joined.isEmpty()) {
                char prev = joined.charAt(joined.length() - 1);
                if (prev != '.' && prev != '!' && prev != '?' && prev != ':' && prev != ';') {
                    joined.append('.');
                }
                joined.append(' ');
            }
            joined.append(line);
        }

        // Strip emojis / pictographs / variation selectors while preserving standard punctuation & letters
        StringBuilder noEmoji = new StringBuilder(joined.length());
        String assembled = joined.toString();
        for (int i = 0; i < assembled.length(); ) {
            int cp = assembled.codePointAt(i);
            int charCount = Character.charCount(cp);
            if (!isEmojiOrSymbol(cp)) {
                noEmoji.appendCodePoint(cp);
            }
            i += charCount;
        }

        return MULTI_SPACE_RE.matcher(noEmoji.toString()).replaceAll(" ").trim();
    }

    private static boolean isEmojiOrSymbol(int cp) {
        if (cp >= 0x1F000 && cp <= 0x1FAFF) return true; // Supplemental pictographs / emojis
        if (cp >= 0x2600 && cp <= 0x27BF) return true;   // Misc symbols & dingbats
        if (cp == 0xFE0F || cp == 0xFE0E || cp == 0x200D) return true; // Variation selectors / ZWJ
        return false;
    }
}
