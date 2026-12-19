package me.rexsystems.rexPets.menu;

import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.config.Candy;
import me.rexsystems.rexPets.config.Settings;
import me.rexsystems.rexPets.config.ShopEntry;
import me.rexsystems.rexPets.economy.VaultHook;
import me.rexsystems.rexPets.pet.PetDefinition;
import me.rexsystems.rexPets.pet.PetInstance;
import me.rexsystems.rexPets.pet.Rarity;
import me.rexsystems.rexPets.util.Items;
import me.rexsystems.rexPets.util.MessageService;
import me.rexsystems.rexPets.util.Numbers;
import me.rexsystems.rexPets.util.SchedulerUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code /pets shop}: pets, mystery pets and candy for Vault money.
 */
public final class ShopMenu extends PetMenu {

    private final RexPets plugin;
    private final Map<Integer, ShopEntry> entries = new HashMap<>();
    private int backSlot = -1;

    private ShopMenu(RexPets plugin) {
        this.plugin = plugin;
    }

    public static void open(RexPets plugin, Player player) {
        Settings s = plugin.settings();
        if (!s.shopEnabled) {
            s.send(player, "shop-disabled");
            return;
        }
        ShopMenu menu = new ShopMenu(plugin);
        menu.build();
        player.openInventory(menu.inventory);
    }

    private void build() {
        Settings s = plugin.settings();
        int size = s.shopRows * 9;
        inventory = Bukkit.createInventory(this, size, MessageService.parseRaw(s.shopTitle, Map.of()));
        ItemStack filler = Items.decorate(new ItemStack(Items.material(s.menu("collection.filler", "BLACK_STAINED_GLASS_PANE"),
                Material.BLACK_STAINED_GLASS_PANE)), " ", null, Map.of(), false);
        for (int slot = 0; slot < size; slot++) {
            inventory.setItem(slot, filler);
        }
        for (ShopEntry entry : s.shopItems) {
            ItemStack item = display(entry);
            if (item != null) {
                inventory.setItem(entry.slot(), item);
                entries.put(entry.slot(), entry);
            }
        }
        int back = size - 5;
        if (!entries.containsKey(back)) {
            backSlot = back;
            ItemStack item = Items.icon(s.menu("shop.back.material", "ARROW"), Material.ARROW);
            inventory.setItem(back, Items.decorate(item, s.menu("shop.back.name", "<yellow>Back"), null, Map.of(), false));
        }
    }

    private ItemStack display(ShopEntry entry) {
        Settings s = plugin.settings();
        Map<String, String> ph = new HashMap<>();
        ph.put("price", Numbers.compact(entry.price()));
        List<Component> lore = new ArrayList<>();
        ItemStack item;
        Component name;
        if (entry.isPet()) {
            PetDefinition definition = entry.pet().equals("random") ? null : plugin.pets().get(entry.pet());
            if (definition == null && !entry.pet().equals("random")) {
                plugin.getLogger().warning("Shop item " + entry.id() + " sells unknown pet " + entry.pet() + ".");
                return null;
            }
            if (definition == null) {
                item = Items.icon(entry.icon().isEmpty() ? "ENDER_CHEST" : entry.icon(), Material.ENDER_CHEST);
                name = Items.line(entry.name().isEmpty() ? "<light_purple>Mystery Pet" : entry.name(), ph);
                for (String line : entry.lore()) {
                    lore.add(Items.line(line, ph));
                }
            } else {
                item = Items.icon(entry.icon().isEmpty() ? definition.icon() : entry.icon(), Material.BONE);
                Rarity rarity = entry.rarity().equals("random") || entry.rarity().isEmpty() ? null : plugin.rarities().get(entry.rarity());
                PetInstance preview = PetInstance.create(definition.id(), rarity == null ? plugin.rarities().lowest().id() : rarity.id(), 1, 0L);
                Map<String, String> pph = new HashMap<>(plugin.service().placeholders(preview, definition));
                pph.putAll(ph);
                if (rarity == null) {
                    pph.put("rarity", "Random");
                    pph.put("rarity_color", "<white>");
                }
                name = Items.line(entry.name().isEmpty() ? "{rarity_color}{name}" : entry.name(), pph);
                lore.add(Items.line("<gray>{rarity_color}{rarity} <dark_gray>• <gray>{category} pet", pph));
                lore.add(Component.empty());
                for (String line : definition.description()) {
                    lore.add(Items.line(line, pph));
                }
                if (!definition.description().isEmpty()) {
                    lore.add(Component.empty());
                }
                lore.addAll(plugin.service().perkLines(preview, definition));
                for (String line : entry.lore()) {
                    lore.add(Items.line(line, pph));
                }
            }
        } else {
            Candy candy = plugin.settings().candies.get(entry.candy());
            if (candy == null) {
                plugin.getLogger().warning("Shop item " + entry.id() + " sells unknown candy " + entry.candy() + ".");
                return null;
            }
            item = plugin.items().candy(candy, entry.amount());
            ItemMeta meta = item.getItemMeta();
            name = meta != null && meta.displayName() != null ? meta.displayName() : Component.text(candy.id());
            if (meta != null && meta.lore() != null) {
                lore.addAll(meta.lore());
            }
            if (!entry.name().isEmpty()) {
                name = Items.line(entry.name(), ph);
            }
        }
        lore.add(Component.empty());
        lore.add(Items.line(s.menu("shop.price-line", "<gray>Price: <gold>{price}"), ph));
        lore.add(Items.line(s.menu("shop.buy-line", "<yellow>Click to buy"), ph));
        ItemStack shown = new ItemStack(item.getType(), Math.max(1, item.getAmount()));
        if (item.getItemMeta() instanceof org.bukkit.inventory.meta.SkullMeta) {
            shown = item.clone();
        }
        return Items.decorateComponents(shown, name, lore, false);
    }

    @Override
    public void click(Player player, InventoryClickEvent event) {
        int slot = event.getRawSlot();
        if (slot == backSlot) {
            plugin.settings().sound("click").play(player);
            SchedulerUtils.runForPlayerLater(plugin, player, () -> CollectionMenu.open(plugin, player, 0), 1L);
            return;
        }
        ShopEntry entry = entries.get(slot);
        if (entry != null) {
            buy(player, entry);
        }
    }

    private void buy(Player player, ShopEntry entry) {
        Settings s = plugin.settings();
        Map<String, String> ph = new HashMap<>();
        ph.put("price", Numbers.compact(entry.price()));
        if (entry.price() > 0 && !VaultHook.available()) {
            s.send(player, "shop-no-economy");
            s.sound("error").play(player);
            return;
        }
        PetDefinition definition = null;
        Rarity rarity = null;
        Candy candy = null;
        if (entry.isPet()) {
            definition = entry.pet().equals("random") ? plugin.service().randomPet() : plugin.pets().get(entry.pet());
            if (definition == null) {
                return;
            }
            rarity = plugin.service().pickRarity(definition, entry.rarity().isEmpty() ? "random" : entry.rarity());
            if (rarity == null) {
                return;
            }
        } else {
            candy = s.candies.get(entry.candy());
            if (candy == null) {
                return;
            }
            if (player.getInventory().firstEmpty() < 0) {
                s.send(player, "inventory-full");
                s.sound("error").play(player);
                return;
            }
        }
        if (entry.price() > 0 && !VaultHook.withdraw(player, BigDecimal.valueOf(entry.price()))) {
            s.send(player, "shop-too-poor", ph);
            s.sound("error").play(player);
            return;
        }
        if (definition != null) {
            plugin.service().give(player, definition, rarity, 1);
            ph.put("item", rarity.color() + definition.name());
        } else {
            plugin.service().giveItemSafely(player, plugin.items().candy(candy, entry.amount()));
            ph.put("item", entry.amount() + "x " + candy.name());
        }
        s.send(player, "shop-bought", ph);
        s.sound("redeem").play(player);
    }
}
