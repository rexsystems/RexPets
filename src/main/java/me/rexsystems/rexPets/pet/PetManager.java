package me.rexsystems.rexPets.pet;

import me.rexsystems.rexPets.storage.PetStorage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Keeps loaded players in memory and runs every storage call on one background thread, so
 * saves for the same player never overtake each other.
 */
public final class PetManager {

    private final PetStorage storage;
    private final Logger logger;
    private final Map<UUID, PlayerPets> loaded = new ConcurrentHashMap<>();
    private final Map<UUID, String> names = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "RexPets-Storage");
        thread.setDaemon(true);
        return thread;
    });

    public PetManager(PetStorage storage, Logger logger) {
        this.storage = storage;
        this.logger = logger;
    }

    public PlayerPets get(UUID owner) {
        return owner == null ? null : loaded.get(owner);
    }

    public Collection<PlayerPets> loaded() {
        return loaded.values();
    }

    /**
     * Loads a player and calls {@code done} on the storage thread. Data that is already loaded is reused.
     */
    public void load(UUID owner, String name, Consumer<PlayerPets> done) {
        names.put(owner, name);
        PlayerPets existing = loaded.get(owner);
        if (existing != null) {
            done.accept(existing);
            return;
        }
        executor.execute(() -> {
            PlayerPets data;
            try {
                PetStorage.Record record = storage.load(owner);
                data = new PlayerPets(owner, record.pets(), record.hideOthers());
            } catch (Exception ex) {
                logger.log(Level.SEVERE, "Could not load pets of " + name + ". They start empty this session and nothing is saved for them.", ex);
                return;
            }
            PlayerPets raced = loaded.putIfAbsent(owner, data);
            done.accept(raced == null ? data : raced);
        });
    }

    /**
     * Loads data for an offline player without keeping it, for admin commands.
     */
    public CompletableFuture<PlayerPets> loadDetached(UUID owner) {
        PlayerPets existing = loaded.get(owner);
        if (existing != null) {
            return CompletableFuture.completedFuture(existing);
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                PetStorage.Record record = storage.load(owner);
                return new PlayerPets(owner, record.pets(), record.hideOthers());
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        }, executor);
    }

    public void save(PlayerPets data) {
        if (data == null) {
            return;
        }
        List<PetInstance> snapshot = data.snapshot();
        boolean hide = data.hideOthers();
        data.clean();
        String name = names.get(data.owner());
        executor.execute(() -> write(data, snapshot, hide, name));
    }

    public void saveChanged() {
        for (PlayerPets data : loaded.values()) {
            if (data.dirty()) {
                save(data);
            }
        }
    }

    /**
     * Saves and forgets a player who left.
     */
    public void unload(UUID owner) {
        PlayerPets data = loaded.remove(owner);
        names.remove(owner);
        if (data != null) {
            save(data);
        }
    }

    private void write(PlayerPets data, List<PetInstance> snapshot, boolean hide, String name) {
        try {
            storage.save(data.owner(), name, snapshot, hide);
        } catch (Exception ex) {
            data.markDirty();
            logger.log(Level.WARNING, "Could not save pets of " + (name == null ? data.owner() : name) + ", will retry.", ex);
        }
    }

    /**
     * Saves everyone, waits for the storage thread, then closes the storage.
     */
    public void shutdown() {
        List<PlayerPets> all = new ArrayList<>(loaded.values());
        for (PlayerPets data : all) {
            save(data);
        }
        executor.shutdown();
        try {
            if (!executor.awaitTermination(15, TimeUnit.SECONDS)) {
                logger.warning("Saving pets took longer than 15 seconds; some changes may be lost.");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        storage.close();
        loaded.clear();
    }

    public void runOnStorageThread(Runnable task) {
        executor.execute(task);
    }
}
