package me.rexsystems.rexPets.menu;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Base for RexPets menus. The holder tells the click listener which menu an inventory belongs to.
 */
public abstract class PetMenu implements InventoryHolder {

    protected Inventory inventory;

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /**
     * Handles a click in the top inventory. The event is already cancelled.
     */
    public abstract void click(Player player, InventoryClickEvent event);
}
