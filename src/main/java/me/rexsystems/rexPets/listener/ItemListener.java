package me.rexsystems.rexPets.listener;

import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.config.Candy;
import me.rexsystems.rexPets.pet.PetInstance;
import me.rexsystems.rexPets.pet.PetService;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/**
 * Right-clicking pet eggs and candy. The items never act as their base item: no placing heads,
 * no spawning mobs, no eating berries.
 */
public final class ItemListener implements Listener {

    private final RexPets plugin;

    public ItemListener(RexPets plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (item == null || !plugin.items().isPetItem(item)) {
            return;
        }
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setCancelled(true);
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        EquipmentSlot hand = event.getHand() == null ? EquipmentSlot.HAND : event.getHand();
        use(player, item, hand);
    }

    private void use(Player player, ItemStack item, EquipmentSlot hand) {
        PetInstance egg = plugin.items().readEgg(item);
        if (egg != null) {
            PetService.Result result = plugin.service().redeem(player, egg);
            switch (result) {
                case OK -> take(player, item, hand);
                case PET_LIMIT -> plugin.settings().send(player, "pet-limit",
                        Map.of("limit", Integer.toString(plugin.service().petLimit(player))));
                case UNKNOWN_TYPE -> plugin.settings().send(player, "egg-unknown");
                case NOT_LOADED -> plugin.settings().send(player, "not-loaded");
                default -> {
                }
            }
            if (result != PetService.Result.OK) {
                plugin.settings().sound("error").play(player);
            }
            return;
        }
        String candyId = plugin.items().readCandy(item);
        Candy candy = candyId == null ? null : plugin.settings().candies.get(candyId);
        if (candy == null) {
            return;
        }
        if (plugin.service().useCandy(player, candy)) {
            take(player, item, hand);
        }
    }

    private static void take(Player player, ItemStack item, EquipmentSlot hand) {
        ItemStack held = player.getInventory().getItem(hand);
        if (held == null || !held.isSimilar(item)) {
            return;
        }
        if (held.getAmount() <= 1) {
            player.getInventory().setItem(hand, null);
        } else {
            held.setAmount(held.getAmount() - 1);
            player.getInventory().setItem(hand, held);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUseOnEntity(PlayerInteractEntityEvent event) {
        ItemStack item = event.getPlayer().getInventory().getItem(event.getHand());
        if (item != null && plugin.items().isPetItem(item)) {
            event.setCancelled(true);
            if (!plugin.entities().isPet(event.getRightClicked())) {
                use(event.getPlayer(), item, event.getHand());
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent event) {
        if (plugin.items().isPetItem(event.getItemInHand())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (plugin.items().isPetItem(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDispense(BlockDispenseEvent event) {
        if (plugin.items().isPetItem(event.getItem())) {
            event.setCancelled(true);
        }
    }
}
