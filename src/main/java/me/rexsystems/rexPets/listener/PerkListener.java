package me.rexsystems.rexPets.listener;

import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.perk.PerkService;
import me.rexsystems.rexPets.pet.PerkTotals;
import me.rexsystems.rexPets.pet.PerkType;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Perks that change what happens in events: damage, drops, XP orbs, fishing and hunger.
 */
public final class PerkListener implements Listener {

    private static final Set<String> NEVER_REDUCED = Set.of("VOID", "SUICIDE", "KILL", "WORLD_BORDER", "CUSTOM");
    private static final Map<String, String> CAUSE_GROUPS = Map.ofEntries(
            Map.entry("FIRE", "fire"), Map.entry("FIRE_TICK", "fire"), Map.entry("LAVA", "fire"),
            Map.entry("HOT_FLOOR", "fire"), Map.entry("CAMPFIRE", "fire"),
            Map.entry("PROJECTILE", "projectile"),
            Map.entry("BLOCK_EXPLOSION", "explosion"), Map.entry("ENTITY_EXPLOSION", "explosion"),
            Map.entry("MAGIC", "magic"), Map.entry("POISON", "magic"), Map.entry("WITHER", "magic"),
            Map.entry("DRAGON_BREATH", "magic"),
            Map.entry("ENTITY_ATTACK", "melee"), Map.entry("ENTITY_SWEEP_ATTACK", "melee"),
            Map.entry("FALL", "fall"), Map.entry("FLY_INTO_WALL", "fall"));

    private final RexPets plugin;
    private final XpListener xp;

    public PerkListener(RexPets plugin, XpListener xp) {
        this.plugin = plugin;
        this.xp = xp;
    }

    private PerkTotals perks(Player player) {
        return plugin.service().perks(player);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        Player attacker = attacker(event.getDamager());
        Entity victim = event.getEntity();
        if (attacker == null || !(victim instanceof LivingEntity) || plugin.entities().isPet(victim) || attacker.equals(victim)) {
            return;
        }
        PerkTotals perks = perks(attacker);
        if (perks.isEmpty()) {
            return;
        }
        double bonus = perks.getWithAll(PerkType.DAMAGE_BONUS, victim instanceof Player ? "players" : "mobs");
        if (bonus > 0) {
            event.setDamage(event.getDamage() * (1.0 + bonus / 100.0));
        }
    }

    private static Player attacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        PerkTotals perks = perks(player);
        if (perks.isEmpty()) {
            return;
        }
        String cause = event.getCause().name();
        if (NEVER_REDUCED.contains(cause)) {
            return;
        }
        double reduction = perks.get(PerkType.DAMAGE_REDUCTION, "all") + perks.get(PerkType.DAMAGE_REDUCTION)
                + perks.get(PerkType.DAMAGE_REDUCTION, cause.toLowerCase(Locale.ROOT));
        String group = CAUSE_GROUPS.get(cause);
        if (group != null && !group.equals(cause.toLowerCase(Locale.ROOT))) {
            reduction += perks.get(PerkType.DAMAGE_REDUCTION, group);
        }
        if (reduction <= 0) {
            return;
        }
        if (reduction >= 100) {
            event.setCancelled(true);
            return;
        }
        event.setDamage(event.getDamage() * (1.0 - reduction / 100.0));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onExp(PlayerExpChangeEvent event) {
        int amount = event.getAmount();
        if (amount <= 0) {
            return;
        }
        double boost = perks(event.getPlayer()).get(PerkType.XP_BOOST);
        if (boost <= 0) {
            return;
        }
        double boosted = amount * (1.0 + boost / 100.0);
        int whole = (int) Math.floor(boosted);
        if (ThreadLocalRandom.current().nextDouble() < boosted - whole) {
            whole++;
        }
        event.setAmount(whole);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockDrops(BlockDropItemEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        boolean natural = xp.consumeNatural(block);
        if (!natural || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        PerkTotals perks = perks(player);
        if (perks.isEmpty()) {
            return;
        }
        String category = xp.dropCategory(event.getBlockState().getType());
        if (category == null) {
            return;
        }
        boolean silk = player.getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH);
        if (category.equals("mining") && !silk && PerkService.roll(perks.get(PerkType.AUTO_SMELT))) {
            for (Item item : event.getItems()) {
                ItemStack smelted = plugin.perks().smelt(item.getItemStack());
                if (smelted != null) {
                    item.setItemStack(smelted);
                }
            }
        }
        if (!silk && PerkService.roll(perks.getWithAll(PerkType.DOUBLE_DROPS, category))) {
            for (Item item : event.getItems()) {
                ItemStack stack = item.getItemStack();
                int doubled = stack.getAmount() * 2;
                if (doubled <= stack.getMaxStackSize()) {
                    stack.setAmount(doubled);
                    item.setItemStack(stack);
                } else {
                    ItemStack extra = stack.clone();
                    block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), extra);
                }
            }
        }
        plugin.perks().pay(player, category.equals("farming") ? "harvest" : "mine");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onMobDrops(EntityDeathEvent event) {
        LivingEntity victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || victim instanceof Player || plugin.entities().isPet(victim) || XpListener.fromSpawner(victim)) {
            return;
        }
        PerkTotals perks = perks(killer);
        if (perks.isEmpty()) {
            return;
        }
        if (PerkService.roll(perks.getWithAll(PerkType.DOUBLE_DROPS, "mobs"))) {
            List<ItemStack> extra = new ArrayList<>();
            for (ItemStack drop : event.getDrops()) {
                if (drop != null && !drop.getType().isAir()) {
                    extra.add(drop.clone());
                }
            }
            event.getDrops().addAll(extra);
        }
        plugin.perks().pay(killer, "kill");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH || !(event.getCaught() instanceof Item item)) {
            return;
        }
        Player player = event.getPlayer();
        PerkTotals perks = perks(player);
        if (perks.isEmpty()) {
            return;
        }
        if (PerkService.roll(perks.get(PerkType.FISHING_LUCK))) {
            ItemStack stack = item.getItemStack();
            if (stack.getAmount() * 2 <= stack.getMaxStackSize()) {
                stack.setAmount(stack.getAmount() * 2);
                item.setItemStack(stack);
            } else {
                player.getInventory().addItem(stack.clone()).values()
                        .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
            }
        }
        plugin.perks().pay(player, "fish");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player) || event.getFoodLevel() >= player.getFoodLevel()) {
            return;
        }
        if (PerkService.roll(perks(player).get(PerkType.HUNGER_SAVER))) {
            event.setCancelled(true);
        }
    }
}
