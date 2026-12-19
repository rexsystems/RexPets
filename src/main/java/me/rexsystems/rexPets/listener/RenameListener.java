package me.rexsystems.rexPets.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.pet.PetInstance;
import me.rexsystems.rexPets.pet.PlayerPets;
import me.rexsystems.rexPets.util.NameRules;
import me.rexsystems.rexPets.util.PetNames;
import me.rexsystems.rexPets.util.SchedulerUtils;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Waits for a player to type a pet's new name in chat. The chat message is never shown to others.
 */
public final class RenameListener implements Listener {

    private record Pending(UUID petId, long expires) {
    }

    private final RexPets plugin;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public RenameListener(RexPets plugin) {
        this.plugin = plugin;
    }

    public void start(Player player, UUID petId) {
        PlayerPets data = plugin.service().data(player);
        PetInstance pet = data == null ? null : data.find(petId);
        if (pet == null) {
            return;
        }
        long expires = System.currentTimeMillis() + plugin.settings().renameTimeoutSeconds * 1000L;
        pending.put(player.getUniqueId(), new Pending(petId, expires));
        Map<String, String> ph = new java.util.HashMap<>(plugin.service().placeholders(pet, plugin.pets().get(pet.type())));
        ph.put("max", Integer.toString(plugin.settings().nameRules.maxLength()));
        plugin.settings().send(player, "rename-prompt", ph);
    }

    public void cancel(UUID player) {
        pending.remove(player);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Pending request = pending.get(player.getUniqueId());
        if (request == null) {
            return;
        }
        if (System.currentTimeMillis() > request.expires()) {
            pending.remove(player.getUniqueId());
            return;
        }
        event.setCancelled(true);
        pending.remove(player.getUniqueId());
        String typed = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        SchedulerUtils.runForPlayer(plugin, player, () -> apply(player, request.petId(), typed));
    }

    /**
     * Checks a typed name and renames the pet. {@code reset} clears the custom name.
     */
    public void apply(Player player, UUID petId, String typed) {
        if (typed.equalsIgnoreCase("cancel")) {
            plugin.settings().send(player, "rename-cancelled");
            return;
        }
        if (typed.equalsIgnoreCase("reset")) {
            plugin.service().rename(player, petId, null);
            return;
        }
        String plain = PetNames.plain(PetNames.fromInput(typed, player.hasPermission("rexpets.rename.colors")));
        NameRules.Result result = plugin.settings().nameRules.check(plain);
        switch (result) {
            case OK -> plugin.service().rename(player, petId, typed);
            case EMPTY -> plugin.settings().send(player, "rename-empty");
            case TOO_LONG -> plugin.settings().send(player, "rename-too-long",
                    Map.of("max", Integer.toString(plugin.settings().nameRules.maxLength())));
            case BLOCKED -> plugin.settings().send(player, "rename-blocked");
        }
        if (result != NameRules.Result.OK) {
            plugin.settings().sound("error").play(player);
        }
    }
}
