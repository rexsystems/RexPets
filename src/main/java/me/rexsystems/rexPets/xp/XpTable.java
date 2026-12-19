package me.rexsystems.rexPets.xp;

import me.rexsystems.rexPets.util.Wildcard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * XP per block or mob, read from patterns in the order they are written. The first match wins.
 */
public final class XpTable {

    public static final XpTable EMPTY = new XpTable(List.of());

    private record Entry(String pattern, double xp) {
    }

    private final List<Entry> entries;
    private final Map<String, Double> cache = new ConcurrentHashMap<>();

    private XpTable(List<Entry> entries) {
        this.entries = entries;
    }

    public static XpTable of(Map<String, Double> patterns) {
        List<Entry> list = new ArrayList<>();
        if (patterns != null) {
            for (Map.Entry<String, Double> entry : patterns.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) {
                    continue;
                }
                list.add(new Entry(entry.getKey().trim().toUpperCase(Locale.ROOT), entry.getValue()));
            }
        }
        return new XpTable(List.copyOf(list));
    }

    /**
     * @return XP for the name, or 0 when nothing matches
     */
    public double xp(String name) {
        if (name == null || entries.isEmpty()) {
            return 0.0;
        }
        String key = name.toUpperCase(Locale.ROOT);
        return cache.computeIfAbsent(key, this::lookup);
    }

    public boolean contains(String name) {
        return xp(name) > 0;
    }

    private double lookup(String name) {
        for (Entry entry : entries) {
            if (Wildcard.matches(entry.pattern(), name)) {
                return Math.max(0.0, entry.xp());
            }
        }
        return 0.0;
    }

    public int size() {
        return entries.size();
    }
}
