package me.rexsystems.rexPets.pet;

import java.util.List;

/**
 * A pet type from pets.yml.
 *
 * @param id          key in pets.yml, lower case
 * @param name        display name, MiniMessage allowed
 * @param category    activity the pet learns from
 * @param model       how it looks in the world
 * @param icon        item shown in menus and on eggs: a material name, or {@code texture:<base64>}
 * @param description lore lines shown under the name
 * @param perks       perks in the order they are listed
 * @param rarities    rarity ids the pet can have, empty for all
 * @param permission  permission to summon it, empty for none
 */
public record PetDefinition(String id, String name, PetCategory category, PetModel model, String icon,
                            List<String> description, List<PerkDefinition> perks, List<String> rarities,
                            String permission) {

    public PetDefinition {
        description = description == null ? List.of() : List.copyOf(description);
        perks = perks == null ? List.of() : List.copyOf(perks);
        rarities = rarities == null ? List.of() : List.copyOf(rarities);
        permission = permission == null ? "" : permission.trim();
        icon = icon == null ? "" : icon.trim();
    }

    public boolean allows(Rarity rarity) {
        return rarity != null && (rarities.isEmpty() || rarities.contains(rarity.id()));
    }
}
