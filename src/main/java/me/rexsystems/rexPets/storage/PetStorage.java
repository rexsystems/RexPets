package me.rexsystems.rexPets.storage;

import me.rexsystems.rexPets.pet.PetInstance;

import java.util.List;
import java.util.UUID;

/**
 * Where player pets are kept. Every method blocks, so callers run them off the main thread.
 */
public interface PetStorage {

    void open() throws Exception;

    /**
     * @return the player's data, or an empty record for new players
     */
    Record load(UUID owner) throws Exception;

    void save(UUID owner, String name, List<PetInstance> pets, boolean hideOthers) throws Exception;

    void close();

    String type();

    record Record(List<PetInstance> pets, boolean hideOthers) {
    }
}
