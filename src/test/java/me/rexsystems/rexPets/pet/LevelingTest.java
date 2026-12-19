package me.rexsystems.rexPets.pet;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LevelingTest {

    private final Rarity common = new Rarity("common", "Common", "<white>", 0, 1.0, 1.0, 100, 50);
    private final Rarity legendary = new Rarity("legendary", "Legendary", "<gold>", 4, 2.5, 2.0, 100, 2);
    private final Rarity capped = new Rarity("capped", "Capped", "<gray>", 1, 1.0, 1.0, 3, 1);
    private final LevelCurve curve = new LevelCurve(100, 1.0);

    @Test
    void neededGrowsWithLevelAndRarity() {
        assertEquals(100, curve.needed(1, common));
        assertEquals(500, curve.needed(5, common));
        assertEquals(1000, curve.needed(5, legendary));
        assertEquals(100 + 200 + 300, curve.total(4, common));
    }

    @Test
    void addXpLevelsUpAndKeepsRemainder() {
        PetInstance pet = PetInstance.create("fox", "common", 1, 0L);
        int gained = pet.addXp(350, curve, common);
        assertEquals(2, gained);
        assertEquals(3, pet.level());
        assertEquals(50.0, pet.xp(), 1e-9);
    }

    @Test
    void xpStopsAtMaxLevel() {
        PetInstance pet = PetInstance.create("fox", "capped", 1, 0L);
        int gained = pet.addXp(1_000_000, curve, capped);
        assertEquals(2, gained);
        assertEquals(3, pet.level());
        assertEquals(0.0, pet.xp(), 1e-9);
        assertTrue(pet.maxed(capped));
        assertEquals(0, pet.addXp(500, curve, capped));
    }

    @Test
    void ignoresBadXp() {
        PetInstance pet = PetInstance.create("fox", "common", 1, 0L);
        assertEquals(0, pet.addXp(-5, curve, common));
        assertEquals(0, pet.addXp(0, curve, common));
        assertEquals(0.0, pet.xp(), 1e-9);
    }

    @Test
    void setLevelClampsToRarity() {
        PetInstance pet = PetInstance.create("fox", "capped", 1, 0L);
        pet.setLevel(99, capped);
        assertEquals(3, pet.level());
        pet.setLevel(-4, capped);
        assertEquals(1, pet.level());
    }
}
