package com.karatesan.game.ui;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Formats newline-separated perk level-up descriptions into scannable LibGDX color markup
 * using warm muted steampunk colors (sage buffs, terracotta trade-offs, champagne gold numbers)
 * and pure ASCII glyphs supported by ui/Font.ttf.
 */
public final class PerkDescriptionFormatter {

    private static final String C_BULLET = "[#B89652]";
    private static final String C_CREAM = "[#E5DEC9]";
    private static final String C_BUFF = "[#8BB896]";
    private static final String C_PENALTY = "[#D47A6A]";
    private static final String C_GOLD = "[#E2C478]";
    private static final String C_CYAN = "[#8FB6C4]";
    private static final String C_RESET = "[]";

    private static final Pattern SIGNED_VALUE = Pattern.compile(
        "([+\\-]\\d+(?:\\.\\d+)?(?:%|x|s|r|px)?)"
    );
    private static final Pattern PLAIN_NUMBER = Pattern.compile(
        "(?<![+\\-#\\w])(\\d+(?:\\.\\d+)?(?:%|x|s|r|px|rad)?)(?![\\w])"
    );

    private PerkDescriptionFormatter() {}

    public static String format(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String[] lines = raw.split("\\r?\\n");
        StringBuilder out = new StringBuilder(raw.length() + 96);
        boolean firstLine = true;

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;

            if (!firstLine) {
                out.append('\n');
            }
            firstLine = false;

            String escaped = escapeMarkup(line);
            out.append(C_BULLET).append("- ").append(C_RESET);

            if (isFullPenaltyLine(line)) {
                out.append(C_PENALTY).append(escaped).append(C_RESET);
            } else {
                out.append(highlightLine(escaped));
            }
        }
        return out.toString();
    }

    private static String escapeMarkup(String text) {
        return text.replace("[", "[[");
    }

    private static boolean isFullPenaltyLine(String line) {
        String lower = line.toLowerCase();
        if (lower.startsWith("-")) {
            if (lower.contains("spread") || lower.contains("inaccuracy") || lower.contains("cd")
                || lower.contains("cooldown") || lower.contains("reload") || lower.contains("penalty")) {
                return false;
            }
            return true;
        }
        if (lower.contains("slower fire rate") || lower.contains("cooldown penalty")
            || lower.contains("overheat") || lower.contains("forced vent")) {
            return true;
        }
        if ((lower.contains("inaccuracy") || lower.contains("spread")) && lower.startsWith("+")) {
            return true;
        }
        return false;
    }

    private static String highlightLine(String escaped) {
        StringBuilder sb = new StringBuilder(escaped.length() + 48);
        Matcher m = SIGNED_VALUE.matcher(escaped);
        int last = 0;

        while (m.find()) {
            String prefix = escaped.substring(last, m.start());
            if (!prefix.isEmpty()) {
                sb.append(highlightNumbers(prefix));
            }
            String token = m.group(1);
            String after = escaped.substring(m.end(), Math.min(escaped.length(), m.end() + 20)).toLowerCase();
            boolean isPenaltyToken = isPenaltyToken(token, after);
            String color = isPenaltyToken ? C_PENALTY : C_BUFF;
            sb.append(color).append(token).append(C_RESET);
            last = m.end();
        }
        if (last < escaped.length()) {
            sb.append(highlightNumbers(escaped.substring(last)));
        }
        return sb.toString();
    }

    private static boolean isPenaltyToken(String token, String after) {
        if (token.startsWith("-")) {
            if (after.startsWith(" spread") || after.startsWith(" deg spread")
                || after.startsWith(" inaccuracy") || after.startsWith(" deg inaccuracy")
                || after.startsWith(" cd") || after.startsWith(" cooldown")
                || after.startsWith(" reload") || after.startsWith("s cd")
                || after.startsWith(" interval")) {
                return false;
            }
            return true;
        }
        if (after.startsWith(" spread") || after.startsWith(" deg spread")
            || after.startsWith(" inaccuracy") || after.startsWith(" deg inaccuracy")
            || after.startsWith(" slower") || after.startsWith(" penalty")) {
            return true;
        }
        return false;
    }

    private static String highlightNumbers(String segment) {
        StringBuilder sb = new StringBuilder(segment.length() + 24);
        Matcher m = PLAIN_NUMBER.matcher(segment);
        int last = 0;
        while (m.find()) {
            String text = segment.substring(last, m.start());
            if (!text.isEmpty()) {
                sb.append(colorKeywords(text));
            }
            sb.append(C_GOLD).append(m.group(1)).append(C_RESET);
            last = m.end();
        }
        if (last < segment.length()) {
            sb.append(colorKeywords(segment.substring(last)));
        }
        return sb.toString();
    }

    private static String colorKeywords(String text) {
        String styled = text.replace("->", C_CYAN + "->" + C_CREAM);
        return C_CREAM + styled + C_RESET;
    }
}
