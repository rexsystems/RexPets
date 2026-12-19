package me.rexsystems.rexPets.pet;

/**
 * XP needed per level: {@code base * level^exponent * rarityXpMultiplier}, rounded up.
 */
public record LevelCurve(double base, double exponent) {

    public LevelCurve {
        base = base <= 0 ? 25.0 : base;
        exponent = exponent <= 0 ? 1.0 : exponent;
    }

    /**
     * @return XP needed to go from {@code level} to {@code level + 1}
     */
    public long needed(int level, Rarity rarity) {
        int safe = Math.max(1, level);
        double multiplier = rarity == null ? 1.0 : rarity.xpMultiplier();
        return Math.max(1L, (long) Math.ceil(base * Math.pow(safe, exponent) * multiplier));
    }

    /**
     * @return all XP a pet needs to climb from level 1 to {@code level}
     */
    public long total(int level, Rarity rarity) {
        long sum = 0;
        for (int current = 1; current < level; current++) {
            sum += needed(current, rarity);
        }
        return sum;
    }
}
