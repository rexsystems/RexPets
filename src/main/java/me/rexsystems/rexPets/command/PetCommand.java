package me.rexsystems.rexPets.command;

import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.config.Candy;
import me.rexsystems.rexPets.config.Settings;
import me.rexsystems.rexPets.menu.CollectionMenu;
import me.rexsystems.rexPets.menu.ShopMenu;
import me.rexsystems.rexPets.pet.PetDefinition;
import me.rexsystems.rexPets.pet.PetInstance;
import me.rexsystems.rexPets.pet.PetService;
import me.rexsystems.rexPets.pet.PlayerPets;
import me.rexsystems.rexPets.pet.Rarity;
import me.rexsystems.rexPets.util.MessageService;
import me.rexsystems.rexPets.util.PetNames;
import me.rexsystems.rexPets.util.SchedulerUtils;
import me.rexsystems.rexPets.util.TextParser;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code /pets}. Every sub command has its own permission, so servers can lock exactly what they want.
 */
public final class PetCommand implements TabExecutor {

    private static final List<String> PLAYER_SUBS = List.of("help", "list", "summon", "despawn", "rename", "hide", "shop");
    private static final List<String> ADMIN_SUBS = List.of("give", "candy", "xp", "setlevel", "reload");

    private final RexPets plugin;

    public PetCommand(RexPets plugin) {
        this.plugin = plugin;
    }

    private Settings s() {
        return plugin.settings();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "menu" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "menu", "open" -> {
                Player player = player(sender, "rexpets.use");
                if (player != null) {
                    SchedulerUtils.runForPlayer(plugin, player, () -> CollectionMenu.open(plugin, player, 0));
                }
            }
            case "help" -> {
                s().sendList(sender, "help");
                if (sender.hasPermission("rexpets.admin")) {
                    s().sendList(sender, "admin-help");
                }
            }
            case "list" -> list(sender);
            case "summon" -> summon(sender, args);
            case "despawn", "dismiss" -> despawn(sender);
            case "rename", "name" -> rename(sender, args);
            case "hide", "toggle" -> {
                Player player = player(sender, "rexpets.hide");
                if (player != null) {
                    SchedulerUtils.runForPlayer(plugin, player, () -> CollectionMenu.toggleHide(plugin, player));
                }
            }
            case "shop" -> {
                Player player = player(sender, "rexpets.shop");
                if (player != null) {
                    SchedulerUtils.runForPlayer(plugin, player, () -> ShopMenu.open(plugin, player));
                }
            }
            case "give" -> give(sender, args);
            case "candy" -> candy(sender, args);
            case "xp" -> xp(sender, args);
            case "setlevel" -> setLevel(sender, args);
            case "reload" -> {
                if (admin(sender)) {
                    plugin.reloadPlugin();
                    Map<String, String> ph = Map.of("pets", Integer.toString(plugin.pets().size()),
                            "rarities", Integer.toString(plugin.rarities().all().size()));
                    s().send(sender, "reloaded", ph);
                }
            }
            default -> s().sendList(sender, "help");
        }
        return true;
    }

    private Player player(CommandSender sender, String permission) {
        if (!(sender instanceof Player player)) {
            s().send(sender, "player-only");
            return null;
        }
        if (!player.hasPermission(permission)) {
            s().send(player, "no-permission");
            return null;
        }
        return player;
    }

    private boolean admin(CommandSender sender) {
        if (sender.hasPermission("rexpets.admin")) {
            return true;
        }
        s().send(sender, "no-permission");
        return false;
    }

    private void list(CommandSender sender) {
        Player player = player(sender, "rexpets.use");
        if (player == null) {
            return;
        }
        PlayerPets data = plugin.service().data(player);
        if (data == null) {
            s().send(player, "not-loaded");
            return;
        }
        List<PetInstance> pets = data.snapshot();
        if (pets.isEmpty()) {
            s().send(player, "no-pets");
            return;
        }
        Map<String, String> header = Map.of("owned", Integer.toString(pets.size()),
                "limit", Integer.toString(plugin.service().petLimit(player)));
        s().send(player, "list-header", header);
        for (int i = 0; i < pets.size(); i++) {
            PetInstance pet = pets.get(i);
            Map<String, String> ph = new HashMap<>(plugin.service().placeholders(pet, plugin.pets().get(pet.type())));
            ph.put("index", Integer.toString(i + 1));
            ph.put("state", pet.active() ? s().message("list-active") : "");
            MessageService.sendRaw(player, s().message("list-line"), ph);
        }
    }

    private void summon(CommandSender sender, String[] args) {
        Player player = player(sender, "rexpets.summon");
        if (player == null) {
            return;
        }
        PlayerPets data = plugin.service().data(player);
        if (data == null) {
            s().send(player, "not-loaded");
            return;
        }
        if (args.length < 2) {
            SchedulerUtils.runForPlayer(plugin, player, () -> CollectionMenu.open(plugin, player, 0));
            return;
        }
        PetInstance pet = find(data.snapshot(), String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
        if (pet == null) {
            s().send(player, "unknown-pet", Map.of("pet", TextParser.escapeValue(args[1])));
            return;
        }
        SchedulerUtils.runForPlayer(plugin, player, () -> {
            PetService.Result result = plugin.service().summon(player, pet.id());
            CollectionMenu.report(plugin, player, result, pet);
        });
    }

    /**
     * Finds a pet by its number in /pets list, its custom name or its type.
     */
    private static PetInstance find(List<PetInstance> pets, String query) {
        String q = query.trim();
        try {
            int index = Integer.parseInt(q) - 1;
            return index >= 0 && index < pets.size() ? pets.get(index) : null;
        } catch (NumberFormatException ignored) {
        }
        for (PetInstance pet : pets) {
            if (pet.customName() != null && PetNames.plain(pet.customName()).equalsIgnoreCase(q)) {
                return pet;
            }
        }
        for (PetInstance pet : pets) {
            if (pet.type().equalsIgnoreCase(q) && !pet.active()) {
                return pet;
            }
        }
        for (PetInstance pet : pets) {
            if (pet.type().equalsIgnoreCase(q)) {
                return pet;
            }
        }
        return null;
    }

    private void despawn(CommandSender sender) {
        Player player = player(sender, "rexpets.use");
        if (player == null) {
            return;
        }
        SchedulerUtils.runForPlayer(plugin, player, () -> {
            if (plugin.service().despawnAll(player) > 0) {
                s().send(player, "despawned-all");
            }
        });
    }

    private void rename(CommandSender sender, String[] args) {
        Player player = player(sender, "rexpets.rename");
        if (player == null) {
            return;
        }
        if (!s().renameEnabled) {
            s().send(player, "rename-disabled");
            return;
        }
        PlayerPets data = plugin.service().data(player);
        List<PetInstance> active = data == null ? List.of() : data.active();
        if (active.isEmpty()) {
            s().send(player, "rename-no-pet");
            return;
        }
        PetInstance pet = active.get(0);
        if (args.length < 2) {
            plugin.renames().start(player, pet.id());
            return;
        }
        String typed = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        SchedulerUtils.runForPlayer(plugin, player, () -> plugin.renames().apply(player, pet.id(), typed));
    }

    // ------------------------------------------------------------------ admin

    private Player target(CommandSender sender, String name) {
        Player target = Bukkit.getPlayerExact(name);
        if (target == null) {
            s().send(sender, "player-not-found", Map.of("player", TextParser.escapeValue(name)));
        }
        return target;
    }

    private void give(CommandSender sender, String[] args) {
        if (!admin(sender)) {
            return;
        }
        if (args.length < 3) {
            s().sendList(sender, "admin-help");
            return;
        }
        Player target = target(sender, args[1]);
        if (target == null) {
            return;
        }
        PetDefinition definition = args[2].equalsIgnoreCase("random") ? plugin.service().randomPet() : plugin.pets().get(args[2]);
        if (definition == null) {
            s().send(sender, "unknown-pet", Map.of("pet", TextParser.escapeValue(args[2])));
            return;
        }
        String rarityArg = args.length >= 4 ? args[3] : "random";
        if (!rarityArg.equalsIgnoreCase("random") && plugin.rarities().get(rarityArg) == null) {
            s().send(sender, "unknown-rarity", Map.of("rarity", TextParser.escapeValue(rarityArg)));
            return;
        }
        Rarity rarity = plugin.service().pickRarity(definition, rarityArg);
        int level = 1;
        boolean asItem = false;
        for (int i = 4; i < args.length; i++) {
            if (args[i].equalsIgnoreCase("item") || args[i].equalsIgnoreCase("egg")) {
                asItem = true;
            } else {
                try {
                    level = Math.max(1, Integer.parseInt(args[i]));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        int finalLevel = level;
        boolean finalItem = asItem;
        SchedulerUtils.runForPlayer(plugin, target, () -> {
            PetInstance preview = PetInstance.create(definition.id(), rarity.id(), 1, System.currentTimeMillis());
            preview.setLevel(finalLevel, rarity);
            Map<String, String> ph = new HashMap<>(plugin.service().placeholders(preview, definition));
            ph.put("player", target.getName());
            if (finalItem) {
                plugin.service().giveItemSafely(target, plugin.items().egg(preview));
                s().send(sender, "given-item", ph);
            } else {
                plugin.service().give(target, definition, rarity, finalLevel);
                s().send(sender, "given", ph);
            }
        });
    }

    private void candy(CommandSender sender, String[] args) {
        if (!admin(sender)) {
            return;
        }
        if (args.length < 3) {
            s().sendList(sender, "admin-help");
            return;
        }
        Player target = target(sender, args[1]);
        if (target == null) {
            return;
        }
        Candy candy = s().candies.get(args[2].toLowerCase(Locale.ROOT));
        if (candy == null) {
            s().send(sender, "unknown-candy", Map.of("candy", TextParser.escapeValue(args[2])));
            return;
        }
        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Math.max(1, Math.min(2304, Integer.parseInt(args[3])));
            } catch (NumberFormatException ignored) {
            }
        }
        int left = amount;
        while (left > 0) {
            int stack = Math.min(64, left);
            plugin.service().giveItemSafely(target, plugin.items().candy(candy, stack));
            left -= stack;
        }
        s().send(sender, "candy-given", Map.of("amount", Integer.toString(amount), "candy", candy.name(),
                "player", target.getName()));
    }

    private void xp(CommandSender sender, String[] args) {
        if (!admin(sender) || args.length < 3) {
            if (sender.hasPermission("rexpets.admin")) {
                s().sendList(sender, "admin-help");
            }
            return;
        }
        Player target = target(sender, args[1]);
        if (target == null) {
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(args[2]);
        } catch (NumberFormatException ex) {
            s().sendList(sender, "admin-help");
            return;
        }
        SchedulerUtils.runForPlayer(plugin, target, () -> {
            PlayerPets data = plugin.service().data(target);
            List<PetInstance> active = data == null ? List.of() : data.active();
            if (active.isEmpty()) {
                s().send(sender, "no-active", Map.of("player", target.getName()));
                return;
            }
            for (PetInstance pet : active) {
                plugin.service().giveXp(target, data, pet.id(), amount);
            }
            s().send(sender, "xp-given", Map.of("amount", me.rexsystems.rexPets.util.Numbers.decimal(amount), "player", target.getName()));
        });
    }

    private void setLevel(CommandSender sender, String[] args) {
        if (!admin(sender) || args.length < 3) {
            if (sender.hasPermission("rexpets.admin")) {
                s().sendList(sender, "admin-help");
            }
            return;
        }
        Player target = target(sender, args[1]);
        if (target == null) {
            return;
        }
        int level;
        try {
            level = Integer.parseInt(args[2]);
        } catch (NumberFormatException ex) {
            s().sendList(sender, "admin-help");
            return;
        }
        SchedulerUtils.runForPlayer(plugin, target, () -> {
            PlayerPets data = plugin.service().data(target);
            List<PetInstance> active = data == null ? List.of() : data.active();
            if (active.isEmpty()) {
                s().send(sender, "no-active", Map.of("player", target.getName()));
                return;
            }
            for (PetInstance pet : active) {
                Rarity rarity = plugin.rarities().getOrLowest(pet.rarity());
                data.edit(pet.id(), p -> p.setLevel(level, rarity));
                plugin.entities().refreshName(target, pet.id());
            }
            plugin.service().recalcPerks(target);
            s().send(sender, "level-set", Map.of("level", Integer.toString(level), "player", target.getName()));
        });
    }

    // ------------------------------------------------------------------ tab

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        boolean admin = sender.hasPermission("rexpets.admin");
        if (args.length == 1) {
            options.addAll(PLAYER_SUBS);
            if (admin) {
                options.addAll(ADMIN_SUBS);
            }
        } else if (args.length == 2 && admin && List.of("give", "candy", "xp", "setlevel").contains(args[0].toLowerCase(Locale.ROOT))) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                options.add(online.getName());
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("summon") && sender instanceof Player player) {
            PlayerPets data = plugin.service().data(player);
            if (data != null) {
                for (int i = 1; i <= data.size(); i++) {
                    options.add(Integer.toString(i));
                }
                for (PetInstance pet : data.snapshot()) {
                    options.add(pet.type());
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("rename")) {
            options.add("reset");
        } else if (args.length == 3 && admin && args[0].equalsIgnoreCase("give")) {
            options.add("random");
            options.addAll(plugin.pets().ids());
        } else if (args.length == 3 && admin && args[0].equalsIgnoreCase("candy")) {
            options.addAll(s().candies.keySet());
        } else if (args.length == 4 && admin && args[0].equalsIgnoreCase("give")) {
            options.add("random");
            options.addAll(plugin.rarities().ids());
        } else if (args.length == 5 && admin && args[0].equalsIgnoreCase("give")) {
            options.addAll(List.of("1", "10", "50", "item"));
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(prefix) && !matches.contains(option)) {
                matches.add(option);
            }
        }
        return matches;
    }
}
