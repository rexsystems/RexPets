package me.rexsystems.rexPets.util;

import java.util.List;
import java.util.Locale;

/**
 * Checks a pet name a player typed, on its plain text.
 */
public final class NameRules {

    public enum Result {
        OK,
        EMPTY,
        TOO_LONG,
        BLOCKED
    }

    private final int maxLength;
    private final List<String> blocked;

    public NameRules(int maxLength, List<String> blocked) {
        this.maxLength = Math.max(1, maxLength);
        this.blocked = blocked == null ? List.of()
                : blocked.stream().filter(word -> word != null && !word.isBlank())
                .map(word -> word.trim().toLowerCase(Locale.ROOT)).toList();
    }

    public Result check(String plain) {
        if (plain == null || plain.isBlank()) {
            return Result.EMPTY;
        }
        String trimmed = plain.trim();
        if (trimmed.codePointCount(0, trimmed.length()) > maxLength) {
            return Result.TOO_LONG;
        }
        String squashed = squash(trimmed);
        for (String word : blocked) {
            if (squashed.contains(squash(word))) {
                return Result.BLOCKED;
            }
        }
        return Result.OK;
    }

    public int maxLength() {
        return maxLength;
    }

    /**
     * Lower case letters and digits only, with common look-alike swaps, so "B.a d" still matches "bad".
     */
    static String squash(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
            char mapped = switch (c) {
                case '0' -> 'o';
                case '1', '!' -> 'i';
                case '3' -> 'e';
                case '4', '@' -> 'a';
                case '5', '$' -> 's';
                case '7' -> 't';
                default -> c;
            };
            if (Character.isLetterOrDigit(mapped)) {
                out.append(mapped);
            }
        }
        return out.toString();
    }
}
