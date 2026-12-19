package me.rexsystems.rexPets.pet;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RarityRegistryTest {

    private final Rarity common = new Rarity("common", "Common", "<white>", 0, 1.0, 1.0, 100, 60);
    private final Rarity rare = new Rarity("rare", "Rare", "<blue>", 1, 1.5, 1.4, 100, 30);
    private final Rarity mythic = new Rarity("mythic", "Mythic", "<light_purple>", 2, 3.0, 2.5, 100, 10);
    private final RarityRegistry registry = new RarityRegistry(List.of(common, rare, mythic));

    @Test
    void ordersAndSteps() {
        assertEquals(common, registry.lowest());
        assertEquals(mythic, registry.highest());
        assertEquals(rare, registry.next(common));
        assertNull(registry.next(mythic));
        assertEquals(rare, registry.get(" RARE "));
        assertEquals(common, registry.getOrLowest("unknown"));
    }

    @Test
    void rollsByWeight() {
        assertEquals(common, registry.roll(List.of(), () -> 0.0));
        assertEquals(common, registry.roll(List.of(), () -> 0.59));
        assertEquals(rare, registry.roll(List.of(), () -> 0.61));
        assertEquals(mythic, registry.roll(List.of(), () -> 0.95));
        assertEquals(mythic, registry.roll(List.of(rare, mythic), () -> 0.8));
    }

    @Test
    void emptyListGetsFallback() {
        RarityRegistry empty = new RarityRegistry(List.of());
        assertEquals("common", empty.lowest().id());
    }
}
