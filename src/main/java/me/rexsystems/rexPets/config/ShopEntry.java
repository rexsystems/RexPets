package me.rexsystems.rexPets.config;

import java.util.List;

/**
 * One item in /pets shop. Either a pet ({@link #pet()} set, may be {@code random}) or candy.
 */
public record ShopEntry(String id, String pet, String rarity, String candy, int amount, double price, int slot,
                        String icon, String name, List<String> lore) {

    public ShopEntry {
        lore = lore == null ? List.of() : List.copyOf(lore);
        amount = Math.max(1, amount);
    }

    public boolean isPet() {
        return pet != null && !pet.isBlank();
    }
}
