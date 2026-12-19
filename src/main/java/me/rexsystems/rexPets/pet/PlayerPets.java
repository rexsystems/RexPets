package me.rexsystems.rexPets.pet;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Everything RexPets knows about one player. All access is synchronized, because XP comes from
 * region threads while saves run off the main thread.
 */
public final class PlayerPets {

    private final UUID owner;
    private final List<PetInstance> pets = new ArrayList<>();
    private boolean hideOthers;
    private boolean dirty;

    public PlayerPets(UUID owner, List<PetInstance> pets, boolean hideOthers) {
        this.owner = owner;
        if (pets != null) {
            this.pets.addAll(pets);
        }
        this.hideOthers = hideOthers;
    }

    public UUID owner() {
        return owner;
    }

    public synchronized List<PetInstance> snapshot() {
        List<PetInstance> copy = new ArrayList<>(pets.size());
        for (PetInstance pet : pets) {
            copy.add(pet.copy());
        }
        return copy;
    }

    public synchronized List<PetInstance> active() {
        List<PetInstance> copy = new ArrayList<>();
        for (PetInstance pet : pets) {
            if (pet.active()) {
                copy.add(pet.copy());
            }
        }
        return copy;
    }

    public synchronized int size() {
        return pets.size();
    }

    public synchronized int activeCount() {
        int count = 0;
        for (PetInstance pet : pets) {
            if (pet.active()) {
                count++;
            }
        }
        return count;
    }

    public synchronized PetInstance find(UUID id) {
        for (PetInstance pet : pets) {
            if (pet.id().equals(id)) {
                return pet.copy();
            }
        }
        return null;
    }

    /**
     * Runs {@code change} on the live pet and marks the data changed.
     *
     * @return false when the pet is gone
     */
    public synchronized boolean edit(UUID id, Consumer<PetInstance> change) {
        for (PetInstance pet : pets) {
            if (pet.id().equals(id)) {
                change.accept(pet);
                dirty = true;
                return true;
            }
        }
        return false;
    }

    public synchronized void add(PetInstance pet) {
        pets.add(pet);
        dirty = true;
    }

    public synchronized PetInstance remove(UUID id) {
        for (int i = 0; i < pets.size(); i++) {
            if (pets.get(i).id().equals(id)) {
                dirty = true;
                return pets.remove(i);
            }
        }
        return null;
    }

    /**
     * Puts every pet away.
     *
     * @return how many were out
     */
    public synchronized int deactivateAll() {
        int count = 0;
        for (PetInstance pet : pets) {
            if (pet.active()) {
                pet.active(false);
                count++;
            }
        }
        if (count > 0) {
            dirty = true;
        }
        return count;
    }

    public synchronized boolean hideOthers() {
        return hideOthers;
    }

    public synchronized void hideOthers(boolean hideOthers) {
        this.hideOthers = hideOthers;
        dirty = true;
    }

    public synchronized boolean dirty() {
        return dirty;
    }

    public synchronized void markDirty() {
        dirty = true;
    }

    public synchronized void clean() {
        dirty = false;
    }
}
