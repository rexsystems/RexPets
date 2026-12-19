package me.rexsystems.rexPets.item;

import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.config.Candy;
import me.rexsystems.rexPets.pet.PetCodec;
import me.rexsystems.rexPets.pet.PetDefinition;
import me.rexsystems.rexPets.pet.PetInstance;
import me.rexsystems.rexPets.util.Items;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pet eggs and candy. Both are marked in the item's data, so renamed or look-alike items never count.
 */
public final class PetItems {

    private final RexPets plugin;
    private final NamespacedKey eggKey;
    private final NamespacedKey candyKey;

    public PetItems(RexPets plugin) {
        this.plugin = plugin;
        this.eggKey = new NamespacedKey(plugin, "egg");
        this.candyKey = new NamespacedKey(plugin, "candy");
    }

    public ItemStack egg(PetInstance pet) {
        PetDefinition definition = plugin.pets().get(pet.type());
        ItemStack item = Items.icon(definition == null ? "BONE" : definition.icon(), Material.BONE);
        Map<String, String> placeholders = plugin.service().placeholders(pet, definition);
        List<Component> lore = new ArrayList<>();
        for (String line : plugin.settings().eggLore) {
            if (line.trim().equals("{perks}")) {
                lore.addAll(plugin.service().perkLines(pet, definition));
                continue;
            }
            lore.add(Items.line(line, placeholders));
        }
        Items.decorateComponents(item, Items.line(plugin.settings().eggName, placeholders), lore, plugin.settings().eggGlow);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(eggKey, PersistentDataType.STRING, PetCodec.encode(pet));
            meta.setMaxStackSize(1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack candy(Candy candy, int amount) {
        ItemStack item = Items.icon(candy.material(), Material.SWEET_BERRIES);
        String max = candy.maxRarity().isEmpty() ? plugin.rarities().highest().colored()
                : plugin.rarities().getOrLowest(candy.maxRarity()).colored();
        Map<String, String> placeholders = Map.of(
                "amount", me.rexsystems.rexPets.util.Numbers.compact(candy.amount()),
                "max", max);
        Items.decorate(item, candy.name(), candy.lore(), placeholders, candy.glow());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(candyKey, PersistentDataType.STRING, candy.id());
            item.setItemMeta(meta);
        }
        item.setAmount(Math.max(1, Math.min(item.getMaxStackSize(), amount)));
        return item;
    }

    /**
     * @return the pet inside an egg, or {@code null} when the item is not an egg
     */
    public PetInstance readEgg(ItemStack item) {
        String value = read(item, eggKey);
        return value == null ? null : PetCodec.decode(value, System.currentTimeMillis());
    }

    public boolean isEgg(ItemStack item) {
        return read(item, eggKey) != null;
    }

    /**
     * @return the candy id, or {@code null}
     */
    public String readCandy(ItemStack item) {
        return read(item, candyKey);
    }

    public boolean isPetItem(ItemStack item) {
        return isEgg(item) || readCandy(item) != null;
    }

    private static String read(ItemStack item, NamespacedKey key) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        PersistentDataContainer data = meta.getPersistentDataContainer();
        return data.get(key, PersistentDataType.STRING);
    }
}
