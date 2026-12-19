package me.rexsystems.rexPets.pet;

import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.config.Candy;
import me.rexsystems.rexPets.config.Settings;
import me.rexsystems.rexPets.util.Items;
import me.rexsystems.rexPets.util.MessageService;
import me.rexsystems.rexPets.util.Numbers;
import me.rexsystems.rexPets.util.PermissionNumbers;
import me.rexsystems.rexPets.util.PetNames;
import me.rexsystems.rexPets.util.ProgressBar;
import me.rexsystems.rexPets.util.SchedulerUtils;
import me.rexsystems.rexPets.util.TextParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.PermissionAttachmentInfo;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * What players can do with their pets: summon, level, rename, trade, feed. Every method runs on the
 * player's own thread.
 */
public final class PetService {

    public enum Result {
        OK,
        NOT_LOADED,
        NO_PET,
        ACTIVE_LIMIT,
        PET_LIMIT,
        WORLD_DISABLED,
        LOCKED,
        UNKNOWN_TYPE
    }

    /**
     * Per-player values read from permissions, refreshed every second instead of on every event.
     */
    public static final class Session {
        volatile int petLimit;
        volatile int activeLimit;
        volatile double xpMultiplier = 1.0;
        volatile PerkTotals perks = PerkTotals.EMPTY;
        volatile long lastActionBar;
        final Map<String, Long> timers = new ConcurrentHashMap<>();
        final Map<String, Integer> potions = new ConcurrentHashMap<>();

        public Map<String, Integer> potions() {
            return potions;
        }

        public PerkTotals perks() {
            return perks;
        }

        public Map<String, Long> timers() {
            return timers;
        }
    }

    private final RexPets plugin;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    public PetService(RexPets plugin) {
        this.plugin = plugin;
    }

    private Settings settings() {
        return plugin.settings();
    }

    public Session session(Player player) {
        return sessions.computeIfAbsent(player.getUniqueId(), id -> {
            Session session = new Session();
            readPermissions(player, session);
            return session;
        });
    }

    public Session forget(UUID owner) {
        return sessions.remove(owner);
    }

    public Session existingSession(UUID owner) {
        return sessions.get(owner);
    }

    /**
     * Rereads limits and XP boosts from permissions, and recalculates perks.
     */
    public void refresh(Player player) {
        Session session = session(player);
        readPermissions(player, session);
        recalcPerks(player);
    }

    private void readPermissions(Player player, Session session) {
        List<String> granted = new ArrayList<>();
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            if (info.getValue()) {
                granted.add(info.getPermission());
            }
        }
        session.petLimit = PermissionNumbers.highest(granted, "rexpets.limit.", settings().defaultPetLimit);
        session.activeLimit = PermissionNumbers.highest(granted, "rexpets.active.", settings().defaultActiveLimit);
        int percent = PermissionNumbers.highest(granted, "rexpets.xp-multiplier.", 100);
        session.xpMultiplier = percent == Integer.MAX_VALUE ? 1.0 : Math.max(0.0, percent / 100.0);
    }

    public PlayerPets data(Player player) {
        return plugin.manager().get(player.getUniqueId());
    }

    public int petLimit(Player player) {
        return session(player).petLimit;
    }

    /**
     * @return how many pets the player may have out in the world they stand in
     */
    public int activeLimit(Player player) {
        int limit = session(player).activeLimit;
        Integer world = settings().worldActiveLimits.get(player.getWorld().getName().toLowerCase(Locale.ROOT));
        return world == null ? limit : Math.min(limit, world);
    }

    public boolean worldAllowed(Player player) {
        return !settings().disabledWorlds.contains(player.getWorld().getName().toLowerCase(Locale.ROOT))
                || player.hasPermission("rexpets.bypass.worlds");
    }

    // ------------------------------------------------------------------ summon

    public Result summon(Player player, UUID petId) {
        PlayerPets data = data(player);
        if (data == null) {
            return Result.NOT_LOADED;
        }
        PetInstance pet = data.find(petId);
        if (pet == null) {
            return Result.NO_PET;
        }
        if (pet.active()) {
            return Result.OK;
        }
        PetDefinition definition = plugin.pets().get(pet.type());
        if (definition == null) {
            return Result.UNKNOWN_TYPE;
        }
        if (!canUse(player, definition)) {
            return Result.LOCKED;
        }
        if (!worldAllowed(player)) {
            return Result.WORLD_DISABLED;
        }
        int limit = activeLimit(player);
        if (limit <= 0) {
            return Result.ACTIVE_LIMIT;
        }
        if (data.activeCount() >= limit) {
            if (limit != 1) {
                return Result.ACTIVE_LIMIT;
            }
            // With one slot, summoning simply swaps pets, which is what players expect.
            data.deactivateAll();
        }
        data.edit(petId, p -> p.active(true));
        afterChange(player);
        settings().sound("summon").play(player);
        settings().send(player, "summoned", placeholders(pet, definition));
        return Result.OK;
    }

    public boolean canUse(Player player, PetDefinition definition) {
        if (!definition.permission().isEmpty() && !player.hasPermission(definition.permission())) {
            return false;
        }
        return !settings().requirePetPermission || player.hasPermission("rexpets.pet." + definition.id());
    }

    public void despawn(Player player, UUID petId) {
        PlayerPets data = data(player);
        if (data == null) {
            return;
        }
        PetInstance pet = data.find(petId);
        if (pet == null || !pet.active()) {
            return;
        }
        data.edit(petId, p -> p.active(false));
        afterChange(player);
        settings().sound("despawn").play(player);
        settings().send(player, "despawned", placeholders(pet, plugin.pets().get(pet.type())));
    }

    public int despawnAll(Player player) {
        PlayerPets data = data(player);
        if (data == null) {
            return 0;
        }
        int count = data.deactivateAll();
        if (count > 0) {
            afterChange(player);
            settings().sound("despawn").play(player);
        }
        return count;
    }

    /**
     * Puts pets away when the player has more out than they may have, for example after a rank change.
     */
    public void enforceActiveLimit(Player player) {
        PlayerPets data = data(player);
        if (data == null) {
            return;
        }
        int limit = activeLimit(player);
        List<PetInstance> active = data.active();
        boolean changed = false;
        for (int i = limit; i < active.size(); i++) {
            data.edit(active.get(i).id(), p -> p.active(false));
            changed = true;
        }
        if (changed) {
            afterChange(player);
        }
    }

    private void afterChange(Player player) {
        recalcPerks(player);
        plugin.entities().requestSync(player);
    }

    // ------------------------------------------------------------------ perks

    public void recalcPerks(Player player) {
        PlayerPets data = data(player);
        Session session = session(player);
        if (data == null) {
            session.perks = PerkTotals.EMPTY;
            return;
        }
        PerkTotals.Builder builder = PerkTotals.builder(settings().stackPerks);
        for (PetInstance pet : data.active()) {
            PetDefinition definition = plugin.pets().get(pet.type());
            if (definition == null) {
                continue;
            }
            Rarity rarity = plugin.rarities().getOrLowest(pet.rarity());
            for (PerkDefinition perk : definition.perks()) {
                if (perk.unlocked(rarity, plugin.rarities())) {
                    builder.add(perk, perk.value(pet.level(), rarity));
                }
            }
        }
        session.perks = builder.build();
    }

    public PerkTotals perks(Player player) {
        return session(player).perks;
    }

    public List<Component> perkLines(PetInstance pet, PetDefinition definition) {
        List<Component> lines = new ArrayList<>();
        if (definition == null) {
            return lines;
        }
        Rarity rarity = plugin.rarities().getOrLowest(pet.rarity());
        String lockedFormat = settings().menu("collection.locked-perk", "<dark_gray>🔒 {rarity} perk");
        for (PerkDefinition perk : definition.perks()) {
            if (perk.description().isBlank()) {
                continue;
            }
            if (!perk.unlocked(rarity, plugin.rarities())) {
                Rarity needed = plugin.rarities().getOrLowest(perk.minRarity());
                lines.add(Items.line(lockedFormat, Map.of("rarity", needed.colored())));
                continue;
            }
            double value = perk.value(pet.level(), rarity);
            Map<String, String> ph = Map.of(
                    "value", Numbers.decimal(value),
                    "roman", Numbers.roman(Math.max(1, (int) Math.floor(value))));
            lines.add(Items.line(perk.description(), ph));
        }
        return lines;
    }

    // ------------------------------------------------------------------ XP

    /**
     * Gives XP from an activity to every pet the player has out.
     */
    public void addXp(Player player, PetCategory source, double baseXp) {
        if (baseXp <= 0) {
            return;
        }
        PlayerPets data = data(player);
        if (data == null || data.activeCount() == 0) {
            return;
        }
        Session session = session(player);
        double multiplier = session.xpMultiplier * (1.0 + session.perks.get(PerkType.PET_XP_BOOST) / 100.0);
        PetInstance shown = null;
        double shownXp = 0;
        for (PetInstance pet : data.active()) {
            PetDefinition definition = plugin.pets().get(pet.type());
            if (definition == null) {
                continue;
            }
            double rate;
            if (definition.category() == PetCategory.ALL) {
                rate = settings().allCategoryRate;
            } else if (definition.category() == source) {
                rate = 1.0;
            } else {
                rate = settings().otherCategoryRate;
            }
            double gain = baseXp * rate * multiplier;
            if (gain <= 0) {
                continue;
            }
            if (giveXp(player, data, pet.id(), gain) && (shown == null || gain > shownXp)) {
                shown = data.find(pet.id());
                shownXp = gain;
            }
        }
        if (shown != null && settings().xpActionBar) {
            long now = System.currentTimeMillis();
            if (now - session.lastActionBar > 750) {
                session.lastActionBar = now;
                Map<String, String> ph = new HashMap<>(placeholders(shown, plugin.pets().get(shown.type())));
                ph.put("xp", Numbers.decimal(shownXp));
                ph.put("pet", ph.get("name"));
                MessageService.actionBar(player, settings().message("xp-action-bar"), ph);
            }
        }
    }

    /**
     * Adds XP to one pet and plays the level up effects.
     *
     * @return false when the pet is maxed or gone
     */
    public boolean giveXp(Player player, PlayerPets data, UUID petId, double amount) {
        PetInstance before = data.find(petId);
        if (before == null) {
            return false;
        }
        Rarity rarity = plugin.rarities().getOrLowest(before.rarity());
        if (before.maxed(rarity)) {
            return false;
        }
        int[] gained = {0};
        data.edit(petId, p -> gained[0] = p.addXp(amount, settings().curve, rarity));
        if (gained[0] > 0 && player != null) {
            PetInstance after = data.find(petId);
            if (after != null) {
                levelUp(player, after);
            }
        }
        return true;
    }

    private void levelUp(Player player, PetInstance pet) {
        PetDefinition definition = plugin.pets().get(pet.type());
        Map<String, String> ph = placeholders(pet, definition);
        settings().send(player, "level-up", ph);
        settings().sound("level-up").play(player);
        if (settings().levelTitle) {
            player.showTitle(Title.title(MessageService.parseRaw(settings().message("level-up-title"), ph),
                    MessageService.parseRaw(settings().message("level-up-subtitle"), ph),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1400), Duration.ofMillis(400))));
        }
        try {
            Location at = player.getLocation().add(0, 1.2, 0);
            player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, at, 20, 0.6, 0.6, 0.6, 0);
        } catch (Throwable ignored) {
        }
        recalcPerks(player);
        plugin.entities().refreshName(player, pet.id());
    }

    // ------------------------------------------------------------------ give, eggs, candy

    /**
     * Adds a pet to an online player's collection, or gives it as an egg when the collection is full.
     *
     * @return true when it went into the collection
     */
    public boolean give(Player player, PetDefinition definition, Rarity rarity, int level) {
        PetInstance pet = PetInstance.create(definition.id(), rarity.id(), 1, System.currentTimeMillis());
        pet.setLevel(level, rarity);
        PlayerPets data = data(player);
        if (data != null && data.size() < petLimit(player)) {
            data.add(pet);
            settings().send(player, "received", placeholders(pet, definition));
            settings().sound("redeem").play(player);
            return true;
        }
        giveItem(player, plugin.items().egg(pet));
        settings().send(player, "received", placeholders(pet, definition));
        return false;
    }

    public Result redeem(Player player, PetInstance fromEgg) {
        PlayerPets data = data(player);
        if (data == null) {
            return Result.NOT_LOADED;
        }
        PetDefinition definition = plugin.pets().get(fromEgg.type());
        if (definition == null) {
            return Result.UNKNOWN_TYPE;
        }
        if (data.size() >= petLimit(player)) {
            return Result.PET_LIMIT;
        }
        // A fresh id keeps copied eggs from ever clashing with a pet already in the collection.
        PetInstance pet = new PetInstance(UUID.randomUUID(), fromEgg.type(), fromEgg.rarity(), fromEgg.level(),
                fromEgg.xp(), fromEgg.customName(), false, System.currentTimeMillis());
        data.add(pet);
        settings().sound("redeem").play(player);
        settings().send(player, "egg-redeemed", placeholders(pet, definition));
        return Result.OK;
    }

    public Result withdraw(Player player, UUID petId) {
        PlayerPets data = data(player);
        if (data == null) {
            return Result.NOT_LOADED;
        }
        if (player.getInventory().firstEmpty() < 0) {
            settings().send(player, "inventory-full");
            return Result.NO_PET;
        }
        PetInstance pet = data.remove(petId);
        if (pet == null) {
            return Result.NO_PET;
        }
        if (pet.active()) {
            pet.active(false);
            afterChange(player);
        }
        player.getInventory().addItem(plugin.items().egg(pet));
        settings().send(player, "withdrawn", placeholders(pet, plugin.pets().get(pet.type())));
        settings().sound("despawn").play(player);
        plugin.manager().save(data);
        return Result.OK;
    }

    /**
     * Feeds candy to the first pet the player has out.
     *
     * @return true when the candy was used up
     */
    public boolean useCandy(Player player, Candy candy) {
        PlayerPets data = data(player);
        if (data == null) {
            settings().send(player, "not-loaded");
            return false;
        }
        List<PetInstance> active = data.active();
        if (active.isEmpty()) {
            settings().send(player, "candy-no-pet");
            settings().sound("error").play(player);
            return false;
        }
        PetInstance pet = active.get(0);
        PetDefinition definition = plugin.pets().get(pet.type());
        Rarity rarity = plugin.rarities().getOrLowest(pet.rarity());
        if (candy.kind() == Candy.Kind.XP) {
            if (pet.maxed(rarity)) {
                settings().send(player, "candy-maxed", placeholders(pet, definition));
                settings().sound("error").play(player);
                return false;
            }
            giveXp(player, data, pet.id(), candy.amount());
            Map<String, String> ph = new HashMap<>(placeholders(data.find(pet.id()), definition));
            ph.put("amount", Numbers.compact(candy.amount()));
            settings().send(player, "candy-used", ph);
            settings().sound("redeem").play(player);
            return true;
        }
        Rarity next = plugin.rarities().next(rarity);
        Rarity cap = candy.maxRarity().isEmpty() ? null : plugin.rarities().get(candy.maxRarity());
        if (next == null || (cap != null && next.order() > cap.order())
                || (definition != null && !definition.allows(next))) {
            settings().send(player, "rarity-max", placeholders(pet, definition));
            settings().sound("error").play(player);
            return false;
        }
        data.edit(pet.id(), p -> {
            p.rarity(next.id());
            if (p.level() > next.maxLevel()) {
                p.setLevel(next.maxLevel(), next);
            }
        });
        PetInstance upgraded = data.find(pet.id());
        settings().send(player, "rarity-upgraded", placeholders(upgraded, definition));
        settings().sound("level-up").play(player);
        afterChange(player);
        plugin.entities().refreshName(player, pet.id());
        return true;
    }

    public void rename(Player player, UUID petId, String typed) {
        PlayerPets data = data(player);
        if (data == null) {
            return;
        }
        String stored = typed == null ? null : PetNames.fromInput(typed, player.hasPermission("rexpets.rename.colors"));
        if (!data.edit(petId, p -> p.customName(stored))) {
            return;
        }
        PetInstance pet = data.find(petId);
        Map<String, String> ph = placeholders(pet, plugin.pets().get(pet.type()));
        settings().send(player, stored == null ? "rename-reset" : "rename-done", ph);
        plugin.entities().refreshName(player, petId);
    }

    private static void giveItem(Player player, ItemStack item) {
        Map<Integer, ItemStack> left = player.getInventory().addItem(item);
        for (ItemStack rest : left.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rest);
        }
    }

    public void giveItemSafely(Player player, ItemStack item) {
        SchedulerUtils.runForPlayer(plugin, player, () -> giveItem(player, item));
    }

    // ------------------------------------------------------------------ text

    /**
     * @return the pet's name as MiniMessage: its custom name, or the type name in the rarity color
     */
    public String displayName(PetInstance pet, PetDefinition definition) {
        if (pet.customName() != null) {
            return PetNames.safeMini(pet.customName());
        }
        String typeName = definition == null ? pet.type() : definition.name();
        return plugin.rarities().getOrLowest(pet.rarity()).color() + typeName;
    }

    public Map<String, String> placeholders(PetInstance pet, PetDefinition definition) {
        Map<String, String> ph = new HashMap<>();
        if (pet == null) {
            return ph;
        }
        Rarity rarity = plugin.rarities().getOrLowest(pet.rarity());
        String name = displayName(pet, definition);
        long needed = settings().curve.needed(pet.level(), rarity);
        boolean maxed = pet.maxed(rarity);
        ph.put("name", name);
        ph.put("plain_name", TextParser.escapeValue(PetNames.plain(name)));
        ph.put("type", definition == null ? pet.type() : definition.name());
        ph.put("type_id", pet.type());
        ph.put("rarity", rarity.name());
        ph.put("rarity_color", rarity.color());
        ph.put("level", Integer.toString(pet.level()));
        ph.put("max_level", Integer.toString(rarity.maxLevel()));
        ph.put("xp", maxed ? "-" : Numbers.compact(pet.xp()));
        ph.put("xp_needed", maxed ? "-" : Numbers.compact(needed));
        ph.put("progress", Integer.toString(maxed ? 100 : ProgressBar.percent(pet.xp(), needed)));
        ph.put("category", definition == null ? "" : definition.category().display());
        return ph;
    }

    public String bar(PetInstance pet) {
        Rarity rarity = plugin.rarities().getOrLowest(pet.rarity());
        if (pet.maxed(rarity)) {
            return settings().menu("collection.maxed-bar", "<gold>MAX LEVEL");
        }
        return ProgressBar.render(pet.xp(), settings().curve.needed(pet.level(), rarity),
                plugin.getConfig().getInt("menus.collection.bar-length", 20),
                settings().menu("collection.bar-symbol", "|"),
                settings().menu("collection.bar-done", "<green>"),
                settings().menu("collection.bar-left", "<dark_gray>"));
    }

    /**
     * Picks a rarity the pet allows: the one asked for, or a weighted roll for {@code random}.
     */
    public Rarity pickRarity(PetDefinition definition, String asked) {
        if (asked != null && !asked.isBlank() && !asked.equalsIgnoreCase("random")) {
            Rarity rarity = plugin.rarities().get(asked);
            if (rarity != null && definition.allows(rarity)) {
                return rarity;
            }
            if (rarity != null) {
                return closestAllowed(definition, rarity);
            }
            return null;
        }
        List<Rarity> allowed = new ArrayList<>();
        for (Rarity rarity : plugin.rarities().all()) {
            if (definition.allows(rarity)) {
                allowed.add(rarity);
            }
        }
        return plugin.rarities().roll(allowed, () -> ThreadLocalRandom.current().nextDouble());
    }

    private Rarity closestAllowed(PetDefinition definition, Rarity wanted) {
        Rarity best = null;
        for (Rarity rarity : plugin.rarities().all()) {
            if (!definition.allows(rarity)) {
                continue;
            }
            if (best == null || Math.abs(rarity.order() - wanted.order()) < Math.abs(best.order() - wanted.order())) {
                best = rarity;
            }
        }
        return best == null ? wanted : best;
    }

    public PetDefinition randomPet() {
        List<PetDefinition> all = new ArrayList<>(plugin.pets().all());
        return all.isEmpty() ? null : all.get(ThreadLocalRandom.current().nextInt(all.size()));
    }
}
