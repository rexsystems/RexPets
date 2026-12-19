package me.rexsystems.rexPets.util;

import java.util.Locale;

/**
 * Reads numbers from permissions like {@code rexpets.limit.25}.
 */
public final class PermissionNumbers {

    private PermissionNumbers() {
    }

    /**
     * @param permissions granted permission names
     * @param prefix      such as {@code rexpets.limit.}
     * @param fallback    returned when no permission matches
     * @return the highest number found, {@link Integer#MAX_VALUE} for {@code prefix + "unlimited"} or {@code *}
     */
    public static int highest(Iterable<String> permissions, String prefix, int fallback) {
        if (permissions == null || prefix == null) {
            return fallback;
        }
        String lowerPrefix = prefix.toLowerCase(Locale.ROOT);
        int best = Integer.MIN_VALUE;
        for (String permission : permissions) {
            if (permission == null) {
                continue;
            }
            String lower = permission.toLowerCase(Locale.ROOT);
            if (!lower.startsWith(lowerPrefix)) {
                continue;
            }
            String tail = lower.substring(lowerPrefix.length());
            if (tail.equals("unlimited") || tail.equals("*")) {
                return Integer.MAX_VALUE;
            }
            try {
                best = Math.max(best, Integer.parseInt(tail));
            } catch (NumberFormatException ignored) {
            }
        }
        return best == Integer.MIN_VALUE ? fallback : best;
    }
}
