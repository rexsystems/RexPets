package me.rexsystems.rexPets.pet;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pet types in the order pets.yml lists them.
 */
public final class PetCatalog {

    private final Map<String, PetDefinition> pets = new LinkedHashMap<>();

    public PetCatalog(Collection<PetDefinition> definitions) {
        for (PetDefinition definition : definitions) {
            pets.putIfAbsent(definition.id(), definition);
        }
    }

    public PetDefinition get(String id) {
        return id == null ? null : pets.get(id.trim().toLowerCase(Locale.ROOT));
    }

    public Collection<PetDefinition> all() {
        return Collections.unmodifiableCollection(pets.values());
    }

    public List<String> ids() {
        return new ArrayList<>(pets.keySet());
    }

    public int size() {
        return pets.size();
    }

    public boolean isEmpty() {
        return pets.isEmpty();
    }
}
