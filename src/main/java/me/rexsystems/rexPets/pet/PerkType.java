package me.rexsystems.rexPets.pet;

import java.util.Locale;

/**
 * What a perk does. Values scale with the pet's level and rarity.
 */
public enum PerkType {
    /** Potion effect while the pet is out. Value is the effect level (1 = level I). Qualifier: effect key. */
    POTION(false),
    /** Percent more damage dealt. Qualifier: mobs, players or all. */
    DAMAGE_BONUS(true),
    /** Percent less damage taken. Qualifier: a damage cause, or all. */
    DAMAGE_REDUCTION(true),
    /** Percent more vanilla XP from orbs. */
    XP_BOOST(true),
    /** Percent chance to double drops. Qualifier: mining, foraging, farming or mobs. */
    DOUBLE_DROPS(true),
    /** Percent chance to double a fishing catch. */
    FISHING_LUCK(true),
    /** Percent chance that mined ores drop smelted. */
    AUTO_SMELT(true),
    /** Health restored every few seconds. */
    REGENERATION(false),
    /** Money paid on an action. Qualifier: kill, mine, harvest or fish. */
    MONEY(false),
    /** Percent chance to keep hunger when it would drop. */
    HUNGER_SAVER(true),
    /** Radius in blocks that pulls dropped items to the owner. */
    MAGNET(false),
    /** Percent more XP for the owner's pets. */
    PET_XP_BOOST(true);

    private final boolean percent;

    PerkType(boolean percent) {
        this.percent = percent;
    }

    public boolean percent() {
        return percent;
    }

    public static PerkType parse(String value) {
        if (value == null) {
            return null;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_'));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
