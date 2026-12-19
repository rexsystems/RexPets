package me.rexsystems.rexPets.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UtilTest {

    @Test
    void wildcards() {
        assertTrue(Wildcard.matches("*_ORE", "IRON_ORE"));
        assertTrue(Wildcard.matches("DEEPSLATE_*", "DEEPSLATE_GOLD_ORE"));
        assertTrue(Wildcard.matches("*LOG*", "STRIPPED_OAK_LOG"));
        assertTrue(Wildcard.matches("*", "ANYTHING"));
        assertFalse(Wildcard.matches("*_ORE", "ORE"));
        assertFalse(Wildcard.matches("STONE", "COBBLESTONE"));
        assertFalse(Wildcard.matches("A*B*C", "AXXC"));
        assertTrue(Wildcard.matches("A*B*C", "AXBXC"));
    }

    @Test
    void permissionNumbers() {
        List<String> perms = List.of("rexpets.use", "rexpets.limit.5", "rexpets.limit.20", "rexpets.limit.x");
        assertEquals(20, PermissionNumbers.highest(perms, "rexpets.limit.", 3));
        assertEquals(3, PermissionNumbers.highest(List.of("rexpets.use"), "rexpets.limit.", 3));
        assertEquals(Integer.MAX_VALUE, PermissionNumbers.highest(List.of("rexpets.limit.unlimited"), "rexpets.limit.", 3));
    }

    @Test
    void nameRules() {
        NameRules rules = new NameRules(10, List.of("bad"));
        assertEquals(NameRules.Result.OK, rules.check("Fluffy"));
        assertEquals(NameRules.Result.EMPTY, rules.check("   "));
        assertEquals(NameRules.Result.TOO_LONG, rules.check("Sir Fluffington"));
        assertEquals(NameRules.Result.BLOCKED, rules.check("B.4 d"));
    }

    @Test
    void numbers() {
        assertEquals("12", Numbers.decimal(12.0));
        assertEquals("12.5", Numbers.decimal(12.5));
        assertEquals("0.33", Numbers.decimal(1.0 / 3));
        assertEquals("950", Numbers.compact(950));
        assertEquals("1.2k", Numbers.compact(1234));
        assertEquals("3M", Numbers.compact(3_000_000));
        assertEquals("XIV", Numbers.roman(14));
    }

    @Test
    void progress() {
        assertEquals(50, ProgressBar.percent(5, 10));
        assertEquals(100, ProgressBar.percent(1, 0));
        assertEquals("<g>##<r>###", ProgressBar.render(2, 5, 5, "#", "<g>", "<r>"));
    }
}
