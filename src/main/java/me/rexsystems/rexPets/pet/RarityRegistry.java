package me.rexsystems.rexPets.pet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * The rarities in the order they are written in config.yml, from most common to rarest.
 */
public final class RarityRegistry {

    private final Map<String, Rarity> byId = new LinkedHashMap<>();
    private final List<Rarity> ordered = new ArrayList<>();

    public RarityRegistry(List<Rarity> rarities) {
        for (Rarity rarity : rarities) {
            if (rarity == null || byId.containsKey(rarity.id())) {
                continue;
            }
            byId.put(rarity.id(), rarity);
            ordered.add(rarity);
        }
        if (ordered.isEmpty()) {
            Rarity fallback = new Rarity("common", "Common", "<white>", 0, 1.0, 1.0, 100, 1.0);
            byId.put(fallback.id(), fallback);
            ordered.add(fallback);
        }
    }

    public Rarity get(String id) {
        if (id == null) {
            return null;
        }
        return byId.get(id.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * @return the rarity with this id, or the most common one when the id is unknown
     */
    public Rarity getOrLowest(String id) {
        Rarity rarity = get(id);
        return rarity == null ? lowest() : rarity;
    }

    public Rarity lowest() {
        return ordered.get(0);
    }

    public Rarity highest() {
        return ordered.get(ordered.size() - 1);
    }

    /**
     * @return the next rarer tier, or {@code null} when this is already the rarest
     */
    public Rarity next(Rarity rarity) {
        if (rarity == null) {
            return null;
        }
        int index = ordered.indexOf(byId.get(rarity.id()));
        return index < 0 || index + 1 >= ordered.size() ? null : ordered.get(index + 1);
    }

    public List<Rarity> all() {
        return Collections.unmodifiableList(ordered);
    }

    public List<String> ids() {
        return new ArrayList<>(byId.keySet());
    }

    /**
     * Rolls a rarity by weight among {@code allowed} (all rarities when empty).
     *
     * @param random returns a number in {@code [0, 1)}
     */
    public Rarity roll(List<Rarity> allowed, DoubleSupplier random) {
        List<Rarity> pool = allowed == null || allowed.isEmpty() ? ordered : allowed;
        double total = 0;
        for (Rarity rarity : pool) {
            total += rarity.weight();
        }
        if (total <= 0) {
            return pool.get(0);
        }
        double pick = random.getAsDouble() * total;
        for (Rarity rarity : pool) {
            pick -= rarity.weight();
            if (pick < 0) {
                return rarity;
            }
        }
        return pool.get(pool.size() - 1);
    }
}
