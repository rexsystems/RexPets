package me.rexsystems.rexPets.listener;

import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.config.Settings;
import me.rexsystems.rexPets.pet.PetCategory;
import me.rexsystems.rexPets.xp.PlacedBlocks;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Turns what players do into pet XP, and remembers which broken blocks were natural for the drop perks.
 */
public final class XpListener implements Listener {

    /**
     * Crops that only count once fully grown. Sugar cane and cactus also have an age, but it is a growth timer.
     */
    private static final Set<String> RIPE_CROPS = Set.of("WHEAT", "CARROTS", "POTATOES", "BEETROOTS", "NETHER_WART",
            "COCOA", "SWEET_BERRY_BUSH", "PITCHER_CROP", "TORCHFLOWER_CROP");

    private static final long BREAK_MEMORY_MILLIS = 2_000L;

    private final RexPets plugin;
    private final PlacedBlocks placed = new PlacedBlocks();
    private final Map<String, Long> naturalBreaks = new ConcurrentHashMap<>();

    public XpListener(RexPets plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        placed.mark(PlacedBlocks.key(block.getWorld().getName(), block.getX(), block.getY(), block.getZ()), System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        String key = PlacedBlocks.key(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        boolean wasPlaced = placed.consume(key);
        Player player = event.getPlayer();
        if (wasPlaced || ignored(player)) {
            return;
        }
        BlockData data = block.getBlockData();
        String type = block.getType().name();
        if (RIPE_CROPS.contains(type) && data instanceof Ageable ageable && ageable.getAge() < ageable.getMaximumAge()) {
            return;
        }
        naturalBreaks.put(key, System.currentTimeMillis());
        Category found = category(type);
        if (found != null) {
            plugin.service().addXp(player, found.category, found.xp);
        }
    }

    private record Category(PetCategory category, double xp) {
    }

    private Category category(String type) {
        Settings settings = plugin.settings();
        for (PetCategory category : new PetCategory[]{PetCategory.MINING, PetCategory.FORAGING, PetCategory.FARMING}) {
            double xp = settings.xpTables.get(category).xp(type);
            if (xp > 0) {
                return new Category(category, xp);
            }
        }
        return null;
    }

    /**
     * @return the category of a block for drop perks: mining, foraging or farming, or {@code null}
     */
    public String dropCategory(Material material) {
        String type = material.name();
        Category found = category(type);
        if (found != null) {
            return found.category.key();
        }
        if (type.endsWith("_ORE") || type.equals("ANCIENT_DEBRIS")) {
            return PetCategory.MINING.key();
        }
        return null;
    }

    /**
     * @return true once for a block a player broke that was natural (not placed, ripe if a crop)
     */
    public boolean consumeNatural(Block block) {
        String key = PlacedBlocks.key(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        Long at = naturalBreaks.remove(key);
        return at != null && System.currentTimeMillis() - at < BREAK_MEMORY_MILLIS;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(EntityDeathEvent event) {
        LivingEntity victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim) || ignored(killer) || plugin.entities().isPet(victim)) {
            return;
        }
        double xp = plugin.settings().xpTables.get(PetCategory.COMBAT).xp(victim.getType().name());
        if (xp <= 0) {
            return;
        }
        if (fromSpawner(victim)) {
            xp *= plugin.settings().spawnerRate;
        }
        plugin.service().addXp(killer, PetCategory.COMBAT, xp);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH || !(event.getCaught() instanceof Item item)) {
            return;
        }
        Player player = event.getPlayer();
        if (ignored(player)) {
            return;
        }
        double xp = plugin.settings().xpTables.get(PetCategory.FISHING).xp(item.getItemStack().getType().name());
        plugin.service().addXp(player, PetCategory.FISHING, xp);
    }

    public static boolean fromSpawner(LivingEntity entity) {
        try {
            CreatureSpawnEvent.SpawnReason reason = entity.getEntitySpawnReason();
            return reason != null && (reason == CreatureSpawnEvent.SpawnReason.SPAWNER || reason.name().equals("TRIAL_SPAWNER"));
        } catch (Throwable ex) {
            return false;
        }
    }

    private boolean ignored(Player player) {
        return plugin.settings().ignoreCreative && player.getGameMode() == GameMode.CREATIVE;
    }

    /**
     * Forgets old placed blocks and stale break records.
     */
    public void cleanup() {
        long now = System.currentTimeMillis();
        placed.purge(now, 6L * 60L * 60L * 1000L);
        naturalBreaks.entrySet().removeIf(entry -> now - entry.getValue() > BREAK_MEMORY_MILLIS);
    }
}
