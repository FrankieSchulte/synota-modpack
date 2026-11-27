package com.synota.oracle.prompt;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses Verity's structured expression prefix ({@code [happy]}, {@code [neutral]}, {@code [serious]})
 * and lightweight companion action tags ({@code [action:follow]}, {@code [action:stay]},
 * {@code [action:remember:key=value]}, {@code [action:forget:key]}), stripping all tags, markdown,
 * and emojis cleanly before displaying in chat or sending to TTS.
 */
public final class VerityReplyParser {
    private static final Pattern EXPR_TAG_RE = Pattern.compile("\\[(happy|neutral|serious)\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern ACTION_TAG_RE = Pattern.compile("\\[action:([^\\]]+)\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern CODE_FENCE_RE = Pattern.compile("```[\\s\\S]*?```");
    private static final Pattern MULTI_SPACE_RE = Pattern.compile("[ \\t]{2,}");

    public enum ActionType {
        FOLLOW,
        STAY,
        REMEMBER,
        FORGET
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
        Matcher actMatcher = ACTION_TAG_RE.matcher(stripped);
        while (actMatcher.find()) {
            CompanionAction parsed = parseSingleAction(actMatcher.group(1));
            if (parsed != null) {
                actions.add(parsed);
            }
        }
        stripped = ACTION_TAG_RE.matcher(stripped).replaceAll(" ");

        String clean = sanitizePlainSpeechText(stripped);
        return new ParsedReply(expression, clean, List.copyOf(actions));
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
