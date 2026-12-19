package me.rexsystems.rexPets.xp;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class XpTableTest {

    @Test
    void firstMatchWins() {
        Map<String, Double> patterns = new LinkedHashMap<>();
        patterns.put("DIAMOND_ORE", 12.0);
        patterns.put("*_ORE", 4.0);
        patterns.put("STONE", 0.5);
        XpTable table = XpTable.of(patterns);
        assertEquals(12.0, table.xp("diamond_ore"));
        assertEquals(4.0, table.xp("DEEPSLATE_IRON_ORE"));
        assertEquals(0.5, table.xp("STONE"));
        assertEquals(0.0, table.xp("DIRT"));
        assertEquals(0.0, XpTable.EMPTY.xp("STONE"));
    }
}
