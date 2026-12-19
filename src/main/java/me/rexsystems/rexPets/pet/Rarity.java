package me.rexsystems.rexPets.pet;

/**
 * One rarity tier from config.yml. Higher {@link #order()} means rarer.
 *
 * @param id             key in the config, lower case
 * @param name           display name, such as {@code Legendary}
 * @param color          MiniMessage color tag put in front of names, such as {@code <gold>}
 * @param order          position in the list, 0 for the most common
 * @param statMultiplier multiplies every perk value of a pet with this rarity
 * @param xpMultiplier   multiplies the XP needed for each level
 * @param maxLevel       highest level a pet of this rarity can reach
 * @param weight         chance weight when a random rarity is rolled
 */
public record Rarity(String id, String name, String color, int order, double statMultiplier,
                     double xpMultiplier, int maxLevel, double weight) {

    public Rarity {
        statMultiplier = statMultiplier <= 0 ? 1.0 : statMultiplier;
        xpMultiplier = xpMultiplier <= 0 ? 1.0 : xpMultiplier;
        maxLevel = Math.max(1, maxLevel);
        weight = Math.max(0.0, weight);
    }

    public String colored() {
        return color + name;
    }

    public boolean atLeast(Rarity other) {
        return other == null || order >= other.order;
    }
}
