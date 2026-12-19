package me.rexsystems.rexPets.pet;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerkTest {

    private final Rarity common = new Rarity("common", "Common", "<white>", 0, 1.0, 1.0, 100, 50);
    private final Rarity epic = new Rarity("epic", "Epic", "<dark_purple>", 3, 2.0, 1.8, 100, 5);
    private final RarityRegistry registry = new RarityRegistry(List.of(common, epic));

    @Test
    void valueScalesWithLevelRarityAndCap() {
        PerkDefinition perk = new PerkDefinition(PerkType.DOUBLE_DROPS, "mining", 2, 0.5, 30, 0, 0, "", "");
        assertEquals(2.0, perk.value(1, common), 1e-9);
        assertEquals(7.0, perk.value(11, common), 1e-9);
        assertEquals(14.0, perk.value(11, epic), 1e-9);
        assertEquals(30.0, perk.value(100, epic), 1e-9);
    }

    @Test
    void minRarityLocksPerk() {
        PerkDefinition perk = new PerkDefinition(PerkType.MAGNET, "", 3, 0, 0, 0, 0, "epic", "");
        assertFalse(perk.unlocked(common, registry));
        assertTrue(perk.unlocked(epic, registry));
    }

    @Test
    void totalsStackOrKeepHighest() {
        PerkDefinition a = new PerkDefinition(PerkType.DAMAGE_BONUS, "mobs", 5, 0, 0, 0, 0, "", "");
        PerkDefinition b = new PerkDefinition(PerkType.DAMAGE_BONUS, "mobs", 8, 0, 0, 0, 0, "", "");
        PerkDefinition all = new PerkDefinition(PerkType.DAMAGE_BONUS, "all", 2, 0, 0, 0, 0, "", "");

        PerkTotals stacked = PerkTotals.builder(true).add(a, 5).add(b, 8).add(all, 2).build();
        assertEquals(13.0, stacked.get(PerkType.DAMAGE_BONUS, "mobs"), 1e-9);
        assertEquals(15.0, stacked.getWithAll(PerkType.DAMAGE_BONUS, "mobs"), 1e-9);
        assertEquals(2.0, stacked.getWithAll(PerkType.DAMAGE_BONUS, "players"), 1e-9);

        PerkTotals highest = PerkTotals.builder(false).add(a, 5).add(b, 8).build();
        assertEquals(8.0, highest.get(PerkType.DAMAGE_BONUS, "mobs"), 1e-9);
        assertTrue(PerkTotals.builder(true).build().isEmpty());
    }

    @Test
    void parsesTypesLeniently() {
        assertEquals(PerkType.DOUBLE_DROPS, PerkType.parse("double-drops"));
        assertEquals(PerkType.PET_XP_BOOST, PerkType.parse("pet xp boost"));
        assertNull(PerkType.parse("nope"));
    }
}
