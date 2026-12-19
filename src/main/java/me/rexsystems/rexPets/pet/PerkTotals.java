package me.rexsystems.rexPets.pet;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Perk values summed (or the highest kept) across every pet a player has out.
 */
public final class PerkTotals {

    public static final PerkTotals EMPTY = new PerkTotals(Map.of(), Map.of(), Map.of());

    private final Map<String, Double> values;
    private final Map<String, Double> chances;
    private final Map<String, Integer> intervals;

    private PerkTotals(Map<String, Double> values, Map<String, Double> chances, Map<String, Integer> intervals) {
        this.values = values;
        this.chances = chances;
        this.intervals = intervals;
    }

    public double get(PerkType type) {
        return values.getOrDefault(type.name(), 0.0);
    }

    public double get(PerkType type, String qualifier) {
        String key = qualifier == null || qualifier.isEmpty() ? type.name() : type.name() + ':' + qualifier;
        return values.getOrDefault(key, 0.0);
    }

    /**
     * @return the value for {@code qualifier} plus the value for {@code all}
     */
    public double getWithAll(PerkType type, String qualifier) {
        double total = get(type, qualifier) + get(type, "all");
        return qualifier == null || qualifier.isEmpty() ? get(type) + get(type, "all") : total + get(type);
    }

    public double chance(String key) {
        return chances.getOrDefault(key, 100.0);
    }

    public int interval(String key) {
        return intervals.getOrDefault(key, 5);
    }

    public Map<String, Double> values() {
        return Collections.unmodifiableMap(values);
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }

    public static Builder builder(boolean stack) {
        return new Builder(stack);
    }

    public static final class Builder {
        private final boolean stack;
        private final Map<String, Double> values = new HashMap<>();
        private final Map<String, Double> chances = new HashMap<>();
        private final Map<String, Integer> intervals = new HashMap<>();

        private Builder(boolean stack) {
            this.stack = stack;
        }

        public Builder add(PerkDefinition perk, double value) {
            if (perk == null || value <= 0) {
                return this;
            }
            String key = perk.key();
            if (stack) {
                values.merge(key, value, Double::sum);
            } else {
                values.merge(key, value, Math::max);
            }
            chances.merge(key, perk.chance(), Math::max);
            intervals.merge(key, perk.interval(), Math::min);
            return this;
        }

        public PerkTotals build() {
            if (values.isEmpty()) {
                return EMPTY;
            }
            return new PerkTotals(Map.copyOf(values), Map.copyOf(chances), Map.copyOf(intervals));
        }
    }
}
