package me.rexsystems.rexPets.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Number formatting for messages and lore.
 */
public final class Numbers {

    private static final String[] SUFFIXES = {"", "k", "M", "B", "T"};

    private Numbers() {
    }

    /**
     * @return {@code 12}, {@code 12.5} or {@code 0.25}: at most two decimals, no trailing zeros
     */
    public static String decimal(double value) {
        if (!Double.isFinite(value)) {
            return "0";
        }
        BigDecimal rounded = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        if (rounded.signum() == 0) {
            return "0";
        }
        return rounded.toPlainString();
    }

    /**
     * @return {@code 950}, {@code 1.2k}, {@code 3.4M}
     */
    public static String compact(double value) {
        if (!Double.isFinite(value)) {
            return "0";
        }
        double abs = Math.abs(value);
        int index = 0;
        while (abs >= 1000 && index < SUFFIXES.length - 1) {
            abs /= 1000;
            index++;
        }
        String number = index == 0 ? decimal(abs) : String.format(Locale.ROOT, "%.1f", abs).replace(".0", "");
        return (value < 0 ? "-" : "") + number + SUFFIXES[index];
    }

    public static String roman(int number) {
        if (number <= 0 || number > 3999) {
            return Integer.toString(number);
        }
        int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] symbols = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder out = new StringBuilder();
        int left = number;
        for (int i = 0; i < values.length; i++) {
            while (left >= values[i]) {
                out.append(symbols[i]);
                left -= values[i];
            }
        }
        return out.toString();
    }
}
