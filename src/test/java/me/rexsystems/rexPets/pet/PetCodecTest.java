package me.rexsystems.rexPets.pet;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PetCodecTest {

    @Test
    void roundTripKeepsEverything() {
        PetInstance pet = new PetInstance(UUID.randomUUID(), "fox", "epic", 42, 123.5,
                "<gradient:red:blue>Sir; Fluff</gradient>", true, 10L);
        PetInstance back = PetCodec.decode(PetCodec.encode(pet), 99L);
        assertNotNull(back);
        assertEquals(pet.id(), back.id());
        assertEquals("fox", back.type());
        assertEquals("epic", back.rarity());
        assertEquals(42, back.level());
        assertEquals(123.5, back.xp(), 1e-9);
        assertEquals(pet.customName(), back.customName());
        assertFalse(back.active());
    }

    @Test
    void noNameRoundTrip() {
        PetInstance pet = PetInstance.create("bee", "common", 1, 0L);
        PetInstance back = PetCodec.decode(PetCodec.encode(pet), 0L);
        assertNotNull(back);
        assertNull(back.customName());
    }

    @Test
    void rejectsJunk() {
        assertNull(PetCodec.decode(null, 0L));
        assertNull(PetCodec.decode("", 0L));
        assertNull(PetCodec.decode("v2;x;y", 0L));
        assertNull(PetCodec.decode("v1;not-a-uuid;fox;common;1;0;", 0L));
        assertNull(PetCodec.decode("v1;" + UUID.randomUUID() + ";fox;common;one;0;", 0L));
        assertNull(PetCodec.decode("v1;" + UUID.randomUUID() + ";fox;common;1;NaN;", 0L));
    }

    @Test
    void playerPetsTracksChanges() {
        PlayerPets data = new PlayerPets(UUID.randomUUID(), List.of(), false);
        PetInstance pet = PetInstance.create("fox", "common", 1, 0L);
        data.add(pet);
        assertTrue(data.dirty());
        data.clean();
        assertTrue(data.edit(pet.id(), p -> p.active(true)));
        assertEquals(1, data.activeCount());
        assertEquals(1, data.deactivateAll());
        assertEquals(0, data.activeCount());
        assertNotNull(data.remove(pet.id()));
        assertEquals(0, data.size());
        assertFalse(data.edit(pet.id(), p -> p.active(true)));
    }
}
