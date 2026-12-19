package me.rexsystems.rexPets.pet;

import java.util.Locale;

/**
 * How a pet looks in the world.
 *
 * @param kind       HEAD (textured player head), ITEM (any item, such as a dragon head) or MOB (a real, harmless mob)
 * @param material   item for ITEM pets
 * @param texture    base64 skin value for HEAD pets
 * @param entityType mob type for MOB pets, such as FOX
 * @param baby       spawn MOB pets as babies when the mob has a baby form
 * @param scale      size of HEAD and ITEM pets
 * @param spin       HEAD and ITEM pets slowly turn around
 * @param height     height above the owner's feet for HEAD and ITEM pets
 * @param particle   trail particle name, empty for none
 */
public record PetModel(Kind kind, String material, String texture, String entityType, boolean baby,
                       double scale, boolean spin, double height, String particle) {

    public enum Kind {
        HEAD,
        ITEM,
        MOB;

        public static Kind parse(String value, Kind fallback) {
            if (value == null) {
                return fallback;
            }
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return fallback;
            }
        }
    }

    public PetModel {
        kind = kind == null ? Kind.ITEM : kind;
        material = material == null ? "" : material.trim().toUpperCase(Locale.ROOT);
        texture = texture == null ? "" : texture.trim();
        entityType = entityType == null ? "" : entityType.trim().toUpperCase(Locale.ROOT);
        scale = scale <= 0 ? 0.6 : Math.min(4.0, scale);
        particle = particle == null ? "" : particle.trim().toUpperCase(Locale.ROOT);
    }
}
