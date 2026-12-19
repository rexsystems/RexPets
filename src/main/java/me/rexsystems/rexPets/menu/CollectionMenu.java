package me.rexsystems.rexPets.menu;

import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.config.Settings;
import me.rexsystems.rexPets.pet.PetDefinition;
import me.rexsystems.rexPets.pet.PetInstance;
import me.rexsystems.rexPets.pet.PetService;
import me.rexsystems.rexPets.pet.PlayerPets;
import me.rexsystems.rexPets.pet.Rarity;
import me.rexsystems.rexPets.util.Items;
import me.rexsystems.rexPets.util.MessageService;
import me.rexsystems.rexPets.util.SchedulerUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code /pets}: every pet the player owns, with summon, rename and egg buttons.
 */
public final class CollectionMenu extends PetMenu {

    public enum Sort {
        RARITY("Rarity"),
        LEVEL("Level"),
        TYPE("Type"),
        NEWEST("Newest");

        private final String label;

        Sort(String label) {
            this.label = label;
        }

        Sort next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /** The 28 pet slots inside the border. */
    static final int[] PET_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43};
    private static final int PREVIOUS = 45;
    private static final int SORT = 46;
    private static final int HIDE = 47;
    private static final int INFO = 48;
    private static final int CLOSE = 49;
    private static final int DESPAWN_ALL = 50;
    private static final int SHOP = 51;
    private static final int NEXT = 53;

    private static final Map<UUID, Sort> SORTS = new ConcurrentHashMap<>();

    private final RexPets plugin;
    private final int page;
    private final Map<Integer, UUID> slots = new HashMap<>();
    private int pages = 1;

    private CollectionMenu(RexPets plugin, int page) {
        this.plugin = plugin;
        this.page = page;
    }

    public static void open(RexPets plugin, Player player, int page) {
        PlayerPets data = plugin.service().data(player);
        if (data == null) {
            plugin.settings().send(player, "not-loaded");
            return;
        }
        CollectionMenu menu = new CollectionMenu(plugin, Math.max(0, page));
        menu.build(player, data);
        player.openInventory(menu.inventory);
    }

    public static void forgetSort(UUID player) {
        SORTS.remove(player);
    }

    private void build(Player player, PlayerPets data) {
        Settings s = plugin.settings();
        PetService service = plugin.service();
        Map<String, String> counts = new HashMap<>();
        counts.put("owned", Integer.toString(data.size()));
        counts.put("limit", limitText(service.petLimit(player)));
        counts.put("active", Integer.toString(data.activeCount()));
        counts.put("active_limit", limitText(service.activeLimit(player)));
        Component title = MessageService.parseRaw(s.menu("collection.title", "<dark_gray>Your Pets"), counts);
        inventory = Bukkit.createInventory(this, 54, title);

        ItemStack filler = Items.decorate(new ItemStack(Items.material(s.menu("collection.filler", "BLACK_STAINED_GLASS_PANE"),
                Material.BLACK_STAINED_GLASS_PANE)), " ", null, Map.of(), false);
        for (int slot = 0; slot < 54; slot++) {
            inventory.setItem(slot, filler);
        }

        List<PetInstance> pets = sorted(data.snapshot(), SORTS.getOrDefault(player.getUniqueId(), Sort.RARITY));
        pages = Math.max(1, (pets.size() + PET_SLOTS.length - 1) / PET_SLOTS.length);
        int current = Math.min(page, pages - 1);
        int start = current * PET_SLOTS.length;
        for (int i = 0; i < PET_SLOTS.length; i++) {
            int index = start + i;
            if (index >= pets.size()) {
                inventory.setItem(PET_SLOTS[i], null);
                continue;
            }
            PetInstance pet = pets.get(index);
            inventory.setItem(PET_SLOTS[i], petItem(player, pet));
            slots.put(PET_SLOTS[i], pet.id());
        }
        if (pets.isEmpty()) {
            inventory.setItem(22, button("collection.empty", Material.GRAY_DYE, counts));
        }

        if (current > 0) {
            inventory.setItem(PREVIOUS, button("collection.previous", Material.ARROW, counts));
        }
        if (current < pages - 1) {
            inventory.setItem(NEXT, button("collection.next", Material.ARROW, counts));
        }
        Map<String, String> sortPh = new HashMap<>(counts);
        sortPh.put("sort", SORTS.getOrDefault(player.getUniqueId(), Sort.RARITY).label);
        inventory.setItem(SORT, button("collection.sort", Material.HOPPER, sortPh));
        if (player.hasPermission("rexpets.hide")) {
            Map<String, String> hidePh = new HashMap<>(counts);
            hidePh.put("state", data.hideOthers() ? s.menu("collection.hide.hidden", "<red>hidden")
                    : s.menu("collection.hide.shown", "<green>shown"));
            inventory.setItem(HIDE, button("collection.hide", Material.ENDER_EYE, hidePh));
        }
        inventory.setItem(INFO, button("collection.info", Material.BOOK, counts));
        inventory.setItem(CLOSE, button("collection.close", Material.OAK_DOOR, counts));
        if (data.activeCount() > 0) {
            inventory.setItem(DESPAWN_ALL, button("collection.despawn-all", Material.BARRIER, counts));
        }
        if (s.shopEnabled && player.hasPermission("rexpets.shop")) {
            inventory.setItem(SHOP, button("collection.shop", Material.EMERALD, counts));
        }
        this.currentPage = current;
    }

    private int currentPage;

    private ItemStack button(String path, Material fallback, Map<String, String> placeholders) {
        Settings s = plugin.settings();
        ItemStack item = Items.icon(s.menu(path + ".material", fallback.name()), fallback);
        return Items.decorate(item, s.menu(path + ".name", ""), s.menuList(path + ".lore"), placeholders, false);
    }

    private ItemStack petItem(Player player, PetInstance pet) {
        Settings s = plugin.settings();
        PetDefinition definition = plugin.pets().get(pet.type());
        ItemStack item = Items.icon(definition == null ? "BARRIER" : definition.icon(), Material.BONE);
        Map<String, String> ph = new HashMap<>(plugin.service().placeholders(pet, definition));
        ph.put("bar", plugin.service().bar(pet));
        ph.put("status", pet.active() ? s.menu("collection.status-active", "<green>● Out now")
                : s.menu("collection.status-inactive", "<gray>○ Resting"));
        ph.put("action", pet.active() ? s.menu("collection.action-despawn", "put away")
                : s.menu("collection.action-summon", "summon"));
        boolean withdraw = s.allowWithdraw && player.hasPermission("rexpets.withdraw");
        boolean rename = s.renameEnabled && player.hasPermission("rexpets.rename");

        List<Component> lore = new ArrayList<>();
        if (definition != null) {
            for (String line : definition.description()) {
                lore.add(Items.line(line, ph));
            }
            if (!definition.description().isEmpty()) {
                lore.add(Component.empty());
            }
        }
        for (String line : s.menuList("collection.pet-lore")) {
            String trimmed = line.trim();
            if (trimmed.equals("{perks}")) {
                lore.addAll(plugin.service().perkLines(pet, definition));
                continue;
            }
            if (trimmed.equals("{withdraw}")) {
                if (withdraw) {
                    lore.add(Items.line(s.menu("collection.withdraw-line", ""), ph));
                }
                continue;
            }
            if (!rename && trimmed.toLowerCase(java.util.Locale.ROOT).contains("rename")) {
                continue;
            }
            lore.add(Items.line(line, ph));
        }
        Component name = Items.line(s.menu("collection.pet-name", "{rarity_color}{name}"), ph);
        Items.decorateComponents(item, name, lore, pet.active());
        return item;
    }

    private List<PetInstance> sorted(List<PetInstance> pets, Sort sort) {
        Comparator<PetInstance> byRarity = Comparator.comparingInt((PetInstance p) -> rarityOrder(p.rarity())).reversed();
        Comparator<PetInstance> byLevel = Comparator.comparingInt((PetInstance p) -> p.level()).reversed();
        Comparator<PetInstance> byType = Comparator.comparing((PetInstance p) -> p.type());
        Comparator<PetInstance> byNewest = Comparator.comparingLong((PetInstance p) -> p.created()).reversed();
        Comparator<PetInstance> comparator = switch (sort) {
            case RARITY -> byRarity.thenComparing(byLevel);
            case LEVEL -> byLevel.thenComparing(byRarity);
            case TYPE -> byType.thenComparing(byRarity);
            case NEWEST -> byNewest;
        };
        List<PetInstance> copy = new ArrayList<>(pets);
        Comparator<PetInstance> activeFirst = Comparator.comparing((PetInstance p) -> !p.active());
        copy.sort(activeFirst.thenComparing(comparator));
        return copy;
    }

    private int rarityOrder(String id) {
        Rarity rarity = plugin.rarities().get(id);
        return rarity == null ? -1 : rarity.order();
    }

    private static String limitText(int limit) {
        return limit == Integer.MAX_VALUE ? "∞" : Integer.toString(limit);
    }

    @Override
    public void click(Player player, InventoryClickEvent event) {
        int slot = event.getRawSlot();
        Settings s = plugin.settings();
        UUID petId = slots.get(slot);
        if (petId != null) {
            clickPet(player, petId, event.getClick());
            return;
        }
        switch (slot) {
            case PREVIOUS -> reopen(player, currentPage - 1);
            case NEXT -> reopen(player, currentPage + 1);
            case SORT -> {
                SORTS.put(player.getUniqueId(), SORTS.getOrDefault(player.getUniqueId(), Sort.RARITY).next());
                reopen(player, 0);
            }
            case HIDE -> {
                if (player.hasPermission("rexpets.hide")) {
                    toggleHide(plugin, player);
                    reopen(player, currentPage);
                }
            }
            case DESPAWN_ALL -> {
                if (plugin.service().despawnAll(player) > 0) {
                    s.send(player, "despawned-all");
                }
                reopen(player, currentPage);
            }
            case SHOP -> {
                if (s.shopEnabled && player.hasPermission("rexpets.shop")) {
                    s.sound("click").play(player);
                    SchedulerUtils.runForPlayerLater(plugin, player, () -> ShopMenu.open(plugin, player), 1L);
                }
            }
            case CLOSE -> SchedulerUtils.runForPlayerLater(plugin, player, player::closeInventory, 1L);
            default -> {
            }
        }
    }

    private void clickPet(Player player, UUID petId, ClickType click) {
        Settings s = plugin.settings();
        PlayerPets data = plugin.service().data(player);
        PetInstance pet = data == null ? null : data.find(petId);
        if (pet == null) {
            reopen(player, currentPage);
            return;
        }
        if (click == ClickType.SHIFT_RIGHT) {
            if (!s.allowWithdraw || !player.hasPermission("rexpets.withdraw")) {
                s.send(player, "withdraw-disabled");
                s.sound("error").play(player);
                return;
            }
            plugin.service().withdraw(player, petId);
            reopen(player, currentPage);
            return;
        }
        if (click == ClickType.RIGHT) {
            if (!s.renameEnabled) {
                s.send(player, "rename-disabled");
                return;
            }
            if (!player.hasPermission("rexpets.rename")) {
                s.send(player, "no-permission");
                return;
            }
            SchedulerUtils.runForPlayerLater(plugin, player, () -> {
                player.closeInventory();
                plugin.renames().start(player, petId);
            }, 1L);
            return;
        }
        if (!click.isLeftClick()) {
            return;
        }
        if (pet.active()) {
            plugin.service().despawn(player, petId);
        } else if (player.hasPermission("rexpets.summon")) {
            PetService.Result result = plugin.service().summon(player, petId);
            report(plugin, player, result, pet);
        } else {
            s.send(player, "no-permission");
        }
        reopen(player, currentPage);
    }

    /**
     * Tells the player why a summon failed.
     */
    public static void report(RexPets plugin, Player player, PetService.Result result, PetInstance pet) {
        Settings s = plugin.settings();
        PetDefinition definition = plugin.pets().get(pet.type());
        Map<String, String> ph = new HashMap<>(plugin.service().placeholders(pet, definition));
        switch (result) {
            case OK -> {
                return;
            }
            case ACTIVE_LIMIT -> {
                ph.put("limit", Integer.toString(plugin.service().activeLimit(player)));
                s.send(player, "active-limit", ph);
            }
            case WORLD_DISABLED -> s.send(player, "world-disabled", ph);
            case LOCKED -> s.send(player, "pet-locked", ph);
            case NOT_LOADED -> s.send(player, "not-loaded", ph);
            case UNKNOWN_TYPE -> s.send(player, "egg-unknown", ph);
            default -> {
            }
        }
        s.sound("error").play(player);
    }

    public static void toggleHide(RexPets plugin, Player player) {
        PlayerPets data = plugin.service().data(player);
        if (data == null) {
            plugin.settings().send(player, "not-loaded");
            return;
        }
        boolean hide = !data.hideOthers();
        data.hideOthers(hide);
        plugin.entities().applyViewerPreference(player, hide);
        plugin.settings().send(player, hide ? "hide-on" : "hide-off");
        plugin.settings().sound("click").play(player);
    }

    private void reopen(Player player, int newPage) {
        plugin.settings().sound("click").play(player);
        SchedulerUtils.runForPlayerLater(plugin, player, () -> open(plugin, player, newPage), 1L);
    }
}
