package me.rexsystems.rexPets.perk;

import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.economy.VaultHook;
import me.rexsystems.rexPets.pet.PerkTotals;
import me.rexsystems.rexPets.pet.PerkType;
import me.rexsystems.rexPets.pet.PetService;
import me.rexsystems.rexPets.util.Numbers;
import me.rexsystems.rexPets.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Perks that run on a timer (potions, healing, magnet) and helpers the event listener shares.
 */
public final class PerkService {

    private static final Map<String, String> EFFECT_ALIASES = Map.of(
            "jump", "jump_boost",
            "fast_digging", "haste",
            "increase_damage", "strength",
            "damage_resistance", "resistance",
            "slow", "slowness",
            "confusion", "nausea",
            "heal", "instant_health");

    private final RexPets plugin;
    private final Map<String, PotionEffectType> effects = new ConcurrentHashMap<>();
    private volatile Map<String, ItemStack> smelting;

    public PerkService(RexPets plugin) {
        this.plugin = plugin;
    }

    /**
     * Runs every second on the player's thread.
     */
    public void tick(Player player) {
        PetService.Session session = plugin.service().session(player);
        PerkTotals perks = session.perks();
        applyPotions(player, session, perks);
        if (player.isDead()) {
            return;
        }
        long now = System.currentTimeMillis();
        double heal = perks.get(PerkType.REGENERATION);
        if (heal > 0) {
            int interval = perks.interval(PerkType.REGENERATION.name());
            Long last = session.timers().get("regen");
            if (last == null || now - last >= interval * 1000L) {
                session.timers().put("regen", now);
                player.heal(heal);
            }
        }
        double radius = Math.min(16.0, perks.get(PerkType.MAGNET));
        if (radius >= 1.0) {
            magnet(player, radius);
        }
    }

    private void applyPotions(Player player, PetService.Session session, PerkTotals perks) {
        Map<String, Integer> wanted = new HashMap<>();
        for (Map.Entry<String, Double> entry : perks.values().entrySet()) {
            if (!entry.getKey().startsWith(PerkType.POTION.name() + ":")) {
                continue;
            }
            int level = (int) Math.floor(entry.getValue() + 1e-9);
            if (level >= 1) {
                wanted.put(entry.getKey().substring(PerkType.POTION.name().length() + 1), Math.min(255, level) - 1);
            }
        }
        // Remove effects we gave that are gone or weaker now.
        Iterator<Map.Entry<String, Integer>> applied = session.potions().entrySet().iterator();
        while (applied.hasNext()) {
            Map.Entry<String, Integer> entry = applied.next();
            Integer now = wanted.get(entry.getKey());
            if (now != null && now.equals(entry.getValue())) {
                continue;
            }
            removeOurs(player, entry.getKey(), entry.getValue());
            applied.remove();
        }
        for (Map.Entry<String, Integer> entry : wanted.entrySet()) {
            PotionEffectType type = effect(entry.getKey());
            if (type == null) {
                continue;
            }
            int amplifier = entry.getValue();
            PotionEffect current = player.getPotionEffect(type);
            if (current != null && (current.getAmplifier() > amplifier
                    || (current.getAmplifier() == amplifier && current.isInfinite()))) {
                session.potions().putIfAbsent(entry.getKey(), amplifier);
                continue;
            }
            player.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, amplifier, true, false, true));
            session.potions().put(entry.getKey(), amplifier);
        }
    }

    private void removeOurs(Player player, String key, int amplifier) {
        PotionEffectType type = effect(key);
        if (type == null) {
            return;
        }
        PotionEffect current = player.getPotionEffect(type);
        if (current != null && current.isInfinite() && current.getAmplifier() == amplifier) {
            player.removePotionEffect(type);
        }
    }

    /**
     * Takes away every potion effect pets gave, for example when the player leaves.
     */
    public void clearPotions(Player player, PetService.Session session) {
        if (session == null) {
            return;
        }
        for (Map.Entry<String, Integer> entry : session.potions().entrySet()) {
            removeOurs(player, entry.getKey(), entry.getValue());
        }
        session.potions().clear();
    }

    public PotionEffectType effect(String key) {
        String normalized = key.toLowerCase(Locale.ROOT).trim().replace(' ', '_');
        normalized = EFFECT_ALIASES.getOrDefault(normalized, normalized);
        String lookup = normalized;
        return effects.computeIfAbsent(lookup, k -> {
            NamespacedKey namespaced = NamespacedKey.fromString(k.contains(":") ? k : "minecraft:" + k);
            if (namespaced == null) {
                return null;
            }
            try {
                PotionEffectType type = Registry.EFFECT.get(namespaced);
                if (type != null) {
                    return type;
                }
            } catch (Throwable ignored) {
            }
            try {
                return PotionEffectType.getByKey(namespaced);
            } catch (Throwable ignored) {
                return null;
            }
        });
    }

    private void magnet(Player player, double radius) {
        Location at = player.getLocation().add(0, 0.6, 0);
        UUID id = player.getUniqueId();
        for (Item item : player.getWorld().getNearbyEntitiesByType(Item.class, at, radius)) {
            if (item.getPickupDelay() > 0 || item.isDead()) {
                continue;
            }
            UUID owner = item.getOwner();
            if (owner != null && !owner.equals(id)) {
                continue;
            }
            if (id.equals(item.getThrower())) {
                continue;
            }
            SchedulerUtils.runForEntity(plugin, item, () -> {
                if (!item.isValid()) {
                    return;
                }
                Vector pull = at.toVector().subtract(item.getLocation().toVector());
                double length = pull.length();
                if (length < 1.2) {
                    return;
                }
                item.setVelocity(pull.normalize().multiply(Math.min(0.6, 0.15 + length * 0.05)));
            });
        }
    }

    public static boolean roll(double percent) {
        return percent > 0 && (percent >= 100 || ThreadLocalRandom.current().nextDouble() * 100.0 < percent);
    }

    /**
     * Pays MONEY perks for an action (kill, mine, harvest or fish).
     */
    public void pay(Player player, String action) {
        PerkTotals perks = plugin.service().perks(player);
        double total = 0;
        for (String key : new String[]{action, "all"}) {
            String full = PerkType.MONEY.name() + ":" + key;
            double amount = perks.get(PerkType.MONEY, key);
            if (amount > 0 && roll(perks.chance(full))) {
                total += amount;
            }
        }
        if (total <= 0 || !VaultHook.available()) {
            return;
        }
        if (VaultHook.deposit(player, BigDecimal.valueOf(total))) {
            Map<String, String> ph = new HashMap<>();
            ph.put("amount", Numbers.decimal(total));
            ph.put("name", firstActiveName(player));
            plugin.settings().send(player, "money-earned", ph);
        }
    }

    private String firstActiveName(Player player) {
        var data = plugin.service().data(player);
        if (data == null || data.activeCount() == 0) {
            return "";
        }
        var pet = data.active().get(0);
        return plugin.service().displayName(pet, plugin.pets().get(pet.type()));
    }

    /**
     * @return the furnace result for an item, or {@code null}
     */
    public ItemStack smelt(ItemStack input) {
        Map<String, ItemStack> table = smelting;
        if (table == null) {
            table = new HashMap<>();
            Iterator<Recipe> recipes = Bukkit.recipeIterator();
            while (recipes.hasNext()) {
                Recipe recipe;
                try {
                    recipe = recipes.next();
                } catch (Throwable ex) {
                    continue;
                }
                if (recipe instanceof FurnaceRecipe furnace) {
                    ItemStack in = furnace.getInput();
                    if (in != null) {
                        table.putIfAbsent(in.getType().name(), furnace.getResult());
                    }
                }
            }
            smelting = table;
        }
        ItemStack result = table.get(input.getType().name());
        if (result == null) {
            return null;
        }
        ItemStack out = result.clone();
        out.setAmount(Math.min(out.getMaxStackSize(), input.getAmount() * Math.max(1, result.getAmount())));
        return out;
    }

    public void resetCaches() {
        smelting = null;
        effects.clear();
    }
}
