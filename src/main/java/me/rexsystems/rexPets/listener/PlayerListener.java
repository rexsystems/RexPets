package me.rexsystems.rexPets.listener;

import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.pet.PetService;
import me.rexsystems.rexPets.pet.PlayerPets;
import me.rexsystems.rexPets.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Loads pets when players join, saves them when they leave, and keeps pets with their owner.
 */
public final class PlayerListener implements Listener {

    private final RexPets plugin;

    public PlayerListener(RexPets plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        long delay = plugin.settings().storageType.equals("mysql") ? plugin.settings().loadDelayTicks : 0L;
        if (delay > 0) {
            SchedulerUtils.runForPlayerLater(plugin, player, () -> load(plugin, player), delay);
        } else {
            load(plugin, player);
        }
    }

    /**
     * Loads a player's pets and, once loaded, applies them on the player's thread.
     */
    public static void load(RexPets plugin, Player player) {
        plugin.manager().load(player.getUniqueId(), player.getName(), data ->
                SchedulerUtils.runForPlayer(plugin, player, () -> ready(plugin, player, data),
                        () -> plugin.manager().unload(player.getUniqueId())));
    }

    private static void ready(RexPets plugin, Player player, PlayerPets data) {
        if (!player.isOnline()) {
            plugin.manager().unload(player.getUniqueId());
            return;
        }
        plugin.service().refresh(player);
        plugin.service().enforceActiveLimit(player);
        plugin.entities().sync(player);
        if (data.hideOthers()) {
            plugin.entities().applyViewerPreference(player, true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.entities().removeOwner(player.getUniqueId());
        plugin.renames().cancel(player.getUniqueId());
        me.rexsystems.rexPets.menu.CollectionMenu.forgetSort(player.getUniqueId());
        PetService.Session session = plugin.service().forget(player.getUniqueId());
        plugin.perks().clearPotions(player, session);
        plugin.manager().unload(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        SchedulerUtils.runForPlayerLater(plugin, player, () -> plugin.entities().sync(player), 2L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        SchedulerUtils.runForPlayerLater(plugin, player, () -> {
            plugin.service().enforceActiveLimit(player);
            plugin.entities().sync(player);
        }, 2L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        SchedulerUtils.runForPlayerLater(plugin, player, () -> plugin.entities().sync(player), 2L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        Player player = event.getPlayer();
        SchedulerUtils.runForPlayerLater(plugin, player, () -> plugin.entities().sync(player), 1L);
    }

    /**
     * Runs every half second for everyone online, on each player's thread.
     */
    public static void tickAll(RexPets plugin, boolean fullSecond) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            SchedulerUtils.runForPlayer(plugin, player, () -> {
                if (plugin.manager().get(player.getUniqueId()) == null) {
                    return;
                }
                plugin.entities().sync(player);
                if (fullSecond) {
                    plugin.perks().tick(player);
                }
            });
        }
    }
}
