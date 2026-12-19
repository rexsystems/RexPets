package me.rexsystems.rexPets.util;

import java.util.Locale;

/**
 * Simple {@code *} patterns for material and mob names, such as {@code *_ORE} or {@code DEEPSLATE_*}.
 */
public final class Wildcard {

    private Wildcard() {
    }

    public static boolean matches(String pattern, String value) {
        if (pattern == null || value == null) {
            return false;
        }
        String p = pattern.trim().toUpperCase(Locale.ROOT);
        String v = value.trim().toUpperCase(Locale.ROOT);
        if (p.equals("*")) {
            return true;
        }
        if (!p.contains("*")) {
            return p.equals(v);
        }
        String[] parts = p.split("\\*", -1);
        int index = 0;
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) {
                continue;
            }
            if (i == 0) {
                if (!v.startsWith(part)) {
                    return false;
                }
                index = part.length();
                continue;
            }
            if (i == parts.length - 1) {
                return v.length() - part.length() >= index && v.endsWith(part);
            }
            int found = v.indexOf(part, index);
            if (found < 0) {
                return false;
            }
            index = found + part.length();
        }
        return true;
    }
}
