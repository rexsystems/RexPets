package me.rexsystems.rexPets.config;

import java.util.List;

/**
 * A candy item from config.yml.
 *
 * @param id        key in config.yml
 * @param kind      XP adds XP to the pet that is out, RARITY raises its rarity one step
 * @param amount    XP given by XP candy
 * @param maxRarity highest rarity a RARITY candy can reach, empty for any
 */
public record Candy(String id, Kind kind, double amount, String maxRarity, String material, String name,
                    List<String> lore, boolean glow) {

    public enum Kind {
        XP,
        RARITY
    }

    public Candy {
        lore = lore == null ? List.of() : List.copyOf(lore);
        maxRarity = maxRarity == null ? "" : maxRarity;
    }
}
