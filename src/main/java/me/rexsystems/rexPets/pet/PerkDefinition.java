package me.rexsystems.rexPets.pet;

import java.util.Locale;

/**
 * One perk of a pet type.
 *
 * @param type        what the perk does
 * @param qualifier   extra key such as the potion effect or the drop category, lower case, may be empty
 * @param base        value at level 1
 * @param perLevel    value added each level after 1
 * @param max         cap after the rarity multiplier, 0 or less for no cap
 * @param chance      percent chance for MONEY perks, 100 otherwise
 * @param interval    seconds between REGENERATION heals
 * @param minRarity   rarity id needed to unlock the perk, empty for all
 * @param description lore line, with {value} and {next}
 */
public record PerkDefinition(PerkType type, String qualifier, double base, double perLevel, double max,
                             double chance, int interval, String minRarity, String description) {

    public PerkDefinition {
        qualifier = qualifier == null ? "" : qualifier.trim().toLowerCase(Locale.ROOT);
        minRarity = minRarity == null ? "" : minRarity.trim().toLowerCase(Locale.ROOT);
        description = description == null ? "" : description;
        chance = chance <= 0 ? 100.0 : Math.min(100.0, chance);
        interval = Math.max(1, interval);
    }

    /**
     * @return the perk value for a pet at {@code level} with {@code rarity}
     */
    public double value(int level, Rarity rarity) {
        double raw = base + perLevel * Math.max(0, level - 1);
        double scaled = raw * (rarity == null ? 1.0 : rarity.statMultiplier());
        if (max > 0) {
            scaled = Math.min(max, scaled);
        }
        return Math.max(0.0, scaled);
    }

    public boolean unlocked(Rarity rarity, RarityRegistry rarities) {
        if (minRarity.isEmpty()) {
            return true;
        }
        Rarity needed = rarities == null ? null : rarities.get(minRarity);
        return needed == null || (rarity != null && rarity.atLeast(needed));
    }

    public String key() {
        return qualifier.isEmpty() ? type.name() : type.name() + ':' + qualifier;
    }
}
