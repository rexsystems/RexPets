package me.rexsystems.rexPets.util;

/**
 * Text progress bars and percentages for menus and placeholders.
 */
public final class ProgressBar {

    private ProgressBar() {
    }

    public static int percent(double progress, double goal) {
        if (goal <= 0) {
            return 100;
        }
        double clamped = Math.max(0.0, Math.min(progress, goal));
        return (int) Math.floor(clamped * 100.0 / goal);
    }

    /**
     * @return MiniMessage text such as {@code <green>■■■<gray>■■■■■■■}
     */
    public static String render(double progress, double goal, int length, String symbol, String doneColor, String leftColor) {
        int size = Math.max(1, length);
        int filled = goal <= 0 ? size : (int) Math.floor(Math.max(0.0, Math.min(progress, goal)) * size / goal);
        String mark = symbol == null || symbol.isEmpty() ? "|" : symbol;
        StringBuilder out = new StringBuilder();
        if (filled > 0) {
            out.append(doneColor == null ? "" : doneColor).append(mark.repeat(filled));
        }
        if (filled < size) {
            out.append(leftColor == null ? "" : leftColor).append(mark.repeat(size - filled));
        }
        return out.toString();
    }
}
