package me.rexsystems.rexPets.pet;

import java.util.UUID;

/**
 * One pet a player owns. Not thread safe on its own; {@link PlayerPets} guards access.
 */
public final class PetInstance {

    private final UUID id;
    private String type;
    private String rarity;
    private int level;
    private double xp;
    private String customName;
    private boolean active;
    private final long created;

    public PetInstance(UUID id, String type, String rarity, int level, double xp, String customName,
                       boolean active, long created) {
        this.id = id == null ? UUID.randomUUID() : id;
        this.type = type;
        this.rarity = rarity;
        this.level = Math.max(1, level);
        this.xp = Math.max(0.0, xp);
        this.customName = customName == null || customName.isBlank() ? null : customName;
        this.active = active;
        this.created = created;
    }

    public static PetInstance create(String type, String rarity, int level, long now) {
        return new PetInstance(UUID.randomUUID(), type, rarity, level, 0.0, null, false, now);
    }

    public PetInstance copy() {
        return new PetInstance(id, type, rarity, level, xp, customName, active, created);
    }

    /**
     * Adds XP and levels the pet up as far as it goes.
     *
     * @return how many levels were gained
     */
    public int addXp(double amount, LevelCurve curve, Rarity rarityTier) {
        if (amount <= 0 || curve == null || rarityTier == null) {
            return 0;
        }
        int maxLevel = rarityTier.maxLevel();
        if (level >= maxLevel) {
            level = maxLevel;
            xp = 0.0;
            return 0;
        }
        xp += amount;
        int gained = 0;
        while (level < maxLevel) {
            long needed = curve.needed(level, rarityTier);
            if (xp < needed) {
                break;
            }
            xp -= needed;
            level++;
            gained++;
        }
        if (level >= maxLevel) {
            xp = 0.0;
        }
        return gained;
    }

    public void setLevel(int level, Rarity rarityTier) {
        int max = rarityTier == null ? Integer.MAX_VALUE : rarityTier.maxLevel();
        this.level = Math.max(1, Math.min(max, level));
        this.xp = 0.0;
    }

    public boolean maxed(Rarity rarityTier) {
        return rarityTier != null && level >= rarityTier.maxLevel();
    }

    public UUID id() {
        return id;
    }

    public String type() {
        return type;
    }

    public void type(String type) {
        this.type = type;
    }

    public String rarity() {
        return rarity;
    }

    public void rarity(String rarity) {
        this.rarity = rarity;
    }

    public int level() {
        return level;
    }

    public double xp() {
        return xp;
    }

    public String customName() {
        return customName;
    }

    public void customName(String customName) {
        this.customName = customName == null || customName.isBlank() ? null : customName;
    }

    public boolean active() {
        return active;
    }

    public void active(boolean active) {
        this.active = active;
    }

    public long created() {
        return created;
    }
}
