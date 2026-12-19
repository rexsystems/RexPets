package me.rexsystems.rexPets.pet;

import java.util.Locale;

/**
 * The activity a pet learns from. A pet gets full XP from its own category and a share from the rest.
 */
public enum PetCategory {
    MINING,
    FORAGING,
    FARMING,
    FISHING,
    COMBAT,
    ALL;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String display() {
        String lower = key();
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    public static PetCategory parse(String value, PetCategory fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }
}
