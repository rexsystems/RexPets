package me.rexsystems.rexPets.pet;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

/**
 * Packs a pet into one string for egg items, so level, XP and name survive trades.
 * Format: {@code v1;id;type;rarity;level;xp;base64(name)}.
 */
public final class PetCodec {

    private static final String VERSION = "v1";

    private PetCodec() {
    }

    public static String encode(PetInstance pet) {
        String name = pet.customName() == null ? ""
                : Base64.getUrlEncoder().withoutPadding().encodeToString(pet.customName().getBytes(StandardCharsets.UTF_8));
        return String.join(";", VERSION, pet.id().toString(), pet.type(), pet.rarity(),
                Integer.toString(pet.level()), Double.toString(pet.xp()), name);
    }

    /**
     * @return the pet, or {@code null} when the text is not a pet
     */
    public static PetInstance decode(String value, long now) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String[] parts = value.split(";", -1);
        if (parts.length < 6 || !VERSION.equals(parts[0])) {
            return null;
        }
        try {
            UUID id = UUID.fromString(parts[1]);
            String type = parts[2];
            String rarity = parts[3];
            int level = Integer.parseInt(parts[4]);
            double xp = Double.parseDouble(parts[5]);
            String name = null;
            if (parts.length > 6 && !parts[6].isEmpty()) {
                name = new String(Base64.getUrlDecoder().decode(parts[6]), StandardCharsets.UTF_8);
            }
            if (type.isBlank() || rarity.isBlank() || !Double.isFinite(xp)) {
                return null;
            }
            return new PetInstance(id, type, rarity, level, xp, name, false, now);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
