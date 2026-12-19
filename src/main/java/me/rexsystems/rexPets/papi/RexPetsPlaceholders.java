package me.rexsystems.rexPets.papi;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.pet.PetInstance;
import me.rexsystems.rexPets.pet.PlayerPets;
import me.rexsystems.rexPets.util.PetNames;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

/**
 * %rexpets_...% placeholders. Pet text comes as legacy-free plain text, except {@code _name_colored}.
 */
public final class RexPetsPlaceholders extends PlaceholderExpansion {

    private final RexPets plugin;

    public RexPetsPlaceholders(RexPets plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "rexpets";
    }

    @Override
    public String getAuthor() {
        return "RexSystems";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offline, String params) {
        if (offline == null || !(offline.getPlayer() instanceof Player player)) {
            return "";
        }
        PlayerPets data = plugin.manager().get(player.getUniqueId());
        if (data == null) {
            return "";
        }
        String key = params.toLowerCase(java.util.Locale.ROOT);
        switch (key) {
            case "owned":
                return Integer.toString(data.size());
            case "limit":
                return limit(plugin.service().petLimit(player));
            case "active_count":
                return Integer.toString(data.activeCount());
            case "active_limit":
                return limit(plugin.service().activeLimit(player));
            case "hidden":
                return Boolean.toString(data.hideOthers());
            default:
                break;
        }
        if (!key.startsWith("active_")) {
            return null;
        }
        List<PetInstance> active = data.active();
        if (active.isEmpty()) {
            return "";
        }
        PetInstance pet = active.get(0);
        Map<String, String> ph = plugin.service().placeholders(pet, plugin.pets().get(pet.type()));
        return switch (key.substring("active_".length())) {
            case "name" -> PetNames.plain(ph.get("name"));
            case "name_colored" -> ph.get("name");
            case "type" -> PetNames.plain(ph.get("type"));
            case "type_id" -> pet.type();
            case "rarity" -> ph.get("rarity");
            case "level" -> ph.get("level");
            case "max_level" -> ph.get("max_level");
            case "xp" -> ph.get("xp");
            case "xp_needed" -> ph.get("xp_needed");
            case "progress" -> ph.get("progress");
            case "category" -> ph.get("category");
            default -> null;
        };
    }

    private static String limit(int value) {
        return value == Integer.MAX_VALUE ? "∞" : Integer.toString(value);
    }
}
