package me.rexsystems.rexPets.storage;

import me.rexsystems.rexPets.pet.PetInstance;
import me.rexsystems.rexPets.pet.PetManager;
import me.rexsystems.rexPets.pet.PlayerPets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlStorageTest {

    private static final Logger LOG = Logger.getLogger("test");

    @TempDir
    Path dir;

    @Test
    void savesAndLoadsPets() throws Exception {
        SqlStorage storage = SqlStorage.sqlite(new File(dir.toFile(), "pets.db"), "rexpets_", LOG);
        storage.open();
        UUID owner = UUID.randomUUID();
        assertTrue(storage.load(owner).pets().isEmpty());

        PetInstance fox = new PetInstance(UUID.randomUUID(), "fox", "epic", 12, 40.5, "<red>Rusty 🦊", true, 1L);
        PetInstance bee = new PetInstance(UUID.randomUUID(), "bee", "common", 1, 0, null, false, 2L);
        storage.save(owner, "Alex", List.of(fox, bee), true);

        PetStorage.Record record = storage.load(owner);
        assertEquals(2, record.pets().size());
        assertTrue(record.hideOthers());
        PetInstance loaded = record.pets().get(0);
        assertEquals(fox.id(), loaded.id());
        assertEquals("epic", loaded.rarity());
        assertEquals(12, loaded.level());
        assertEquals(40.5, loaded.xp(), 1e-9);
        assertEquals("<red>Rusty 🦊", loaded.customName());
        assertTrue(loaded.active());
        assertNull(record.pets().get(1).customName());

        // A second save replaces the list, so removed pets are gone.
        storage.save(owner, "Alex", List.of(bee), false);
        record = storage.load(owner);
        assertEquals(1, record.pets().size());
        assertFalse(record.hideOthers());
        storage.close();

        // Opening again keeps the data and doesn't fail on the existing index.
        SqlStorage again = SqlStorage.sqlite(new File(dir.toFile(), "pets.db"), "rexpets_", LOG);
        again.open();
        assertEquals(1, again.load(owner).pets().size());
        again.close();
    }

    @Test
    void managerLoadsChangesAndSavesOnShutdown() throws Exception {
        File file = new File(dir.toFile(), "manager.db");
        SqlStorage storage = SqlStorage.sqlite(file, "x_", LOG);
        storage.open();
        PetManager manager = new PetManager(storage, LOG);
        UUID owner = UUID.randomUUID();

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<PlayerPets> loaded = new AtomicReference<>();
        manager.load(owner, "Alex", data -> {
            loaded.set(data);
            latch.countDown();
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        PlayerPets data = loaded.get();
        assertNotNull(data);
        assertEquals(data, manager.get(owner));
        data.add(PetInstance.create("wolf", "rare", 5, 3L));
        manager.shutdown();

        SqlStorage check = SqlStorage.sqlite(file, "x_", LOG);
        check.open();
        List<PetInstance> pets = check.load(owner).pets();
        assertEquals(1, pets.size());
        assertEquals("wolf", pets.get(0).type());
        assertEquals(5, pets.get(0).level());
        check.close();
    }
}
