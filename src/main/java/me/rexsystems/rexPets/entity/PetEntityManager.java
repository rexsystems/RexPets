package me.rexsystems.rexPets.entity;

import io.papermc.paper.entity.TeleportFlag;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.config.Settings;
import me.rexsystems.rexPets.pet.PetDefinition;
import me.rexsystems.rexPets.pet.PetInstance;
import me.rexsystems.rexPets.pet.PetModel;
import me.rexsystems.rexPets.pet.PlayerPets;
import me.rexsystems.rexPets.util.Items;
import me.rexsystems.rexPets.util.MessageService;
import me.rexsystems.rexPets.util.SchedulerUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Breedable;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spawns, moves and removes the pets players see in the world. Nothing here is ever saved with the
 * world: every pet entity is non-persistent and tagged, and leftovers are removed when chunks load.
 */
public final class PetEntityManager {

    /**
     * A pet that is out in the world.
     */
    public static final class LivePet {
        final UUID petId;
        final UUID owner;
        final String type;
        volatile Entity body;
        volatile Entity label;
        volatile ScheduledTask task;
        volatile int index;
        volatile boolean mob;
        volatile Particle particle;
        volatile boolean spin;
        volatile double height;
        long ticks;
        Location last;

        LivePet(UUID petId, UUID owner, String type) {
            this.petId = petId;
            this.owner = owner;
            this.type = type;
        }

        public UUID owner() {
            return owner;
        }

        public UUID petId() {
            return petId;
        }

        boolean valid() {
            Entity current = body;
            return current != null && current.isValid();
        }
    }

    private final RexPets plugin;
    private final NamespacedKey petKey;
    private final Map<UUID, LivePet> live = new ConcurrentHashMap<>();
    private final Map<UUID, LivePet> byEntity = new ConcurrentHashMap<>();

    public PetEntityManager(RexPets plugin) {
        this.plugin = plugin;
        this.petKey = new NamespacedKey(plugin, "pet");
    }

    private Settings settings() {
        return plugin.settings();
    }

    // ------------------------------------------------------------------ lookups

    public boolean isPet(Entity entity) {
        if (entity == null) {
            return false;
        }
        return byEntity.containsKey(entity.getUniqueId()) || entity.getPersistentDataContainer().has(petKey, PersistentDataType.STRING);
    }

    public LivePet byEntity(Entity entity) {
        return entity == null ? null : byEntity.get(entity.getUniqueId());
    }

    /**
     * Removes a tagged pet entity that no live pet owns, such as one left behind by a crash.
     */
    public boolean removeIfOrphan(Entity entity) {
        if (entity == null || byEntity.containsKey(entity.getUniqueId())) {
            return false;
        }
        if (!entity.getPersistentDataContainer().has(petKey, PersistentDataType.STRING)) {
            return false;
        }
        SchedulerUtils.remove(plugin, entity);
        return true;
    }

    public List<LivePet> all() {
        return new ArrayList<>(live.values());
    }

    public int count() {
        return live.size();
    }

    // ------------------------------------------------------------------ sync

    public void requestSync(Player player) {
        if (player == null) {
            return;
        }
        SchedulerUtils.runForPlayer(plugin, player, () -> sync(player));
    }

    /**
     * Makes the world match the player's active pets. Runs on the player's thread.
     */
    public void sync(Player player) {
        UUID owner = player.getUniqueId();
        PlayerPets data = plugin.manager().get(owner);
        List<PetInstance> desired = data == null || !shouldShow(player) ? List.of() : data.active();

        Set<UUID> wanted = new HashSet<>();
        for (PetInstance pet : desired) {
            wanted.add(pet.id());
        }
        for (LivePet pet : live.values()) {
            if (pet.owner.equals(owner) && !wanted.contains(pet.petId)) {
                despawn(pet);
            }
        }

        Location at = player.getLocation();
        double maxDistance = settings().teleportDistance;
        for (int i = 0; i < desired.size(); i++) {
            PetInstance pet = desired.get(i);
            LivePet current = live.get(pet.id());
            if (current != null && !current.type.equals(pet.type())) {
                despawn(current);
                current = null;
            }
            if (current != null) {
                current.index = i;
                Entity body = current.body;
                boolean far = body == null || !body.isValid() || body.getWorld() != at.getWorld()
                        || body.getLocation().distanceSquared(at) > maxDistance * maxDistance;
                if (!far) {
                    continue;
                }
                despawn(current);
            }
            spawn(player, pet, i);
        }
    }

    private boolean shouldShow(Player player) {
        if (!player.isOnline() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        if (!plugin.service().worldAllowed(player)) {
            return false;
        }
        if (settings().hideWhenInvisible) {
            if (player.isInvisible() || player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
                return false;
            }
            for (MetadataValue value : player.getMetadata("vanished")) {
                if (value.asBoolean()) {
                    return false;
                }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ spawn

    private void spawn(Player owner, PetInstance pet, int index) {
        PetDefinition definition = plugin.pets().get(pet.type());
        if (definition == null) {
            return;
        }
        LivePet livePet = new LivePet(pet.id(), owner.getUniqueId(), pet.type());
        livePet.index = index;
        PetModel model = definition.model();
        livePet.spin = model.spin();
        livePet.height = model.height();
        livePet.particle = particle(model.particle());

        Component name = nameplate(owner, pet, definition);
        Location target = displayTarget(owner.getLocation(), index, model.height(), 0);
        boolean spawned = false;
        if (model.kind() == PetModel.Kind.MOB) {
            spawned = spawnMob(owner, livePet, model, name, target);
        }
        if (!spawned) {
            spawnDisplay(owner, livePet, model, definition, name, target);
        }
        if (!livePet.valid()) {
            return;
        }
        live.put(livePet.petId, livePet);
        byEntity.put(livePet.body.getUniqueId(), livePet);
        if (livePet.label != null) {
            byEntity.put(livePet.label.getUniqueId(), livePet);
        }
        hideFromViewers(livePet);
    }

    private boolean spawnMob(Player owner, LivePet livePet, PetModel model, Component name, Location target) {
        EntityType type;
        try {
            type = EntityType.valueOf(model.entityType());
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Pet type " + livePet.type + " uses unknown mob " + model.entityType() + "; showing its icon instead.");
            return false;
        }
        Class<? extends Entity> entityClass = type.getEntityClass();
        if (entityClass == null || !Mob.class.isAssignableFrom(entityClass)) {
            return false;
        }
        World world = target.getWorld();
        if (world.getDifficulty() == Difficulty.PEACEFUL && Monster.class.isAssignableFrom(entityClass)) {
            // Peaceful worlds delete hostile mobs at once, so these pets float as their icon instead.
            return false;
        }
        Location spawnAt = owner.getLocation().clone();
        String tag = livePet.owner + "|" + livePet.petId;
        Entity entity;
        try {
            entity = world.spawn(spawnAt, entityClass, e -> {
                e.setPersistent(false);
                e.getPersistentDataContainer().set(petKey, PersistentDataType.STRING, tag);
                e.setInvulnerable(true);
                e.setSilent(true);
                if (e instanceof LivingEntity living) {
                    living.setCollidable(false);
                    living.setCanPickupItems(false);
                    living.setRemoveWhenFarAway(false);
                }
                if (e instanceof Ageable ageable && model.baby()) {
                    ageable.setBaby();
                }
                if (e instanceof Breedable breedable) {
                    breedable.setAgeLock(true);
                }
                if (settings().nameplate) {
                    e.customName(name);
                    e.setCustomNameVisible(true);
                }
            });
        } catch (Throwable ex) {
            plugin.getLogger().warning("Could not spawn mob pet " + livePet.type + ": " + ex.getMessage());
            return false;
        }
        if (!(entity instanceof Mob mob) || !entity.isValid()) {
            return false;
        }
        try {
            Bukkit.getMobGoals().removeAllGoals(mob);
        } catch (Throwable ignored) {
        }
        mob.setTarget(null);
        livePet.mob = true;
        livePet.body = mob;
        livePet.task = SchedulerUtils.runForEntityRepeating(plugin, mob, () -> tickMob(livePet), () -> forget(livePet), 5L, 5L);
        return true;
    }

    private void spawnDisplay(Player owner, LivePet livePet, PetModel model, PetDefinition definition, Component name,
                              Location target) {
        ItemStack stack;
        if (model.kind() == PetModel.Kind.HEAD) {
            stack = Items.head(model.texture());
        } else if (model.kind() == PetModel.Kind.ITEM) {
            stack = new ItemStack(Items.material(model.material(), Material.BONE));
        } else {
            stack = Items.icon(definition.icon(), Material.BONE);
        }
        float scale = (float) model.scale();
        String tag = livePet.owner + "|" + livePet.petId;
        int teleportTicks = (int) Math.min(59, settings().updateTicks);
        World world = target.getWorld();
        ItemDisplay display = world.spawn(target, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.getPersistentDataContainer().set(petKey, PersistentDataType.STRING, tag);
            d.setItemStack(stack);
            d.setBillboard(Display.Billboard.FIXED);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(scale, scale, scale), new AxisAngle4f()));
            d.setTeleportDuration(teleportTicks);
            d.setShadowRadius(0.3f * scale);
            d.setShadowStrength(0.6f);
        });
        livePet.body = display;
        if (settings().nameplate) {
            float lift = 0.35f + 0.45f * scale;
            TextDisplay text = world.spawn(target, TextDisplay.class, t -> {
                t.setPersistent(false);
                t.getPersistentDataContainer().set(petKey, PersistentDataType.STRING, tag);
                t.text(name);
                t.setBillboard(Display.Billboard.CENTER);
                t.setShadowed(true);
                t.setDefaultBackground(false);
                t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                t.setTransformation(new Transformation(new Vector3f(0f, lift, 0f), new AxisAngle4f(), new Vector3f(0.8f, 0.8f, 0.8f), new AxisAngle4f()));
                t.setTeleportDuration(teleportTicks);
            });
            display.addPassenger(text);
            livePet.label = text;
        }
        livePet.task = SchedulerUtils.runForEntityRepeating(plugin, display, () -> tickDisplay(livePet), () -> forget(livePet),
                1L, settings().updateTicks);
    }

    // ------------------------------------------------------------------ movement

    private void tickDisplay(LivePet livePet) {
        Entity body = livePet.body;
        Player owner = Bukkit.getPlayer(livePet.owner);
        if (body == null || !body.isValid() || owner == null || !owner.isOnline()) {
            despawn(livePet);
            return;
        }
        if (owner.getWorld() != body.getWorld()) {
            return;
        }
        livePet.ticks += settings().updateTicks;
        Location base = owner.getLocation();
        double bob = settings().bobHeight * Math.sin(livePet.ticks / 7.0);
        Location target = displayTarget(base, livePet.index, livePet.height, bob);
        if (livePet.spin) {
            target.setYaw((float) ((livePet.ticks * 4.0) % 360.0));
        }
        Location last = livePet.last;
        if (last != null && last.getWorld() == target.getWorld() && last.distanceSquared(target) < 0.0004
                && Math.abs(last.getYaw() - target.getYaw()) < 0.5f) {
            return;
        }
        livePet.last = target;
        teleport(body, target);
        trail(livePet, body.getLocation());
    }

    private void tickMob(LivePet livePet) {
        Entity body = livePet.body;
        Player owner = Bukkit.getPlayer(livePet.owner);
        if (!(body instanceof Mob mob) || !mob.isValid() || owner == null || !owner.isOnline()) {
            despawn(livePet);
            return;
        }
        if (owner.getWorld() != mob.getWorld()) {
            return;
        }
        livePet.ticks += 5;
        Location ownerAt = owner.getLocation();
        double distance = mob.getLocation().distance(ownerAt);
        double follow = settings().followDistance + 0.6 * livePet.index;
        if (distance > settings().teleportDistance * 0.75) {
            Location jump = ownerAt.clone().add(ownerAt.getDirection().setY(0).normalize().multiply(-1.2));
            jump.setY(ownerAt.getY());
            teleport(mob, jump);
            mob.getPathfinder().stopPathfinding();
        } else if (distance > follow + 1.2) {
            mob.getPathfinder().moveTo(ownerAt, settings().mobSpeed);
        } else if (distance < follow) {
            mob.getPathfinder().stopPathfinding();
            mob.lookAt(owner);
        }
        mob.setTarget(null);
        trail(livePet, mob.getLocation().add(0, 0.3, 0));
    }

    private void teleport(Entity entity, Location target) {
        if (SchedulerUtils.folia()) {
            entity.teleportAsync(target, PlayerTeleportEvent.TeleportCause.PLUGIN, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        } else {
            entity.teleport(target, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        }
    }

    private void trail(LivePet livePet, Location at) {
        Particle particle = livePet.particle;
        if (particle == null || livePet.ticks % 4 >= settings().updateTicks) {
            return;
        }
        try {
            at.getWorld().spawnParticle(particle, at, 1, 0.08, 0.08, 0.08, 0.0);
        } catch (Throwable ex) {
            // Particles that need extra data can't be used as trails; turn it off for this pet.
            livePet.particle = null;
        }
    }

    /**
     * Where a floating pet sits: behind the owner, fanned out left and right by its index.
     */
    static Location displayTarget(Location base, int index, double height, double bob) {
        double yaw = Math.toRadians(base.getYaw());
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double rightX = -forwardZ;
        double rightZ = forwardX;
        int row = index / 2;
        double side = (index % 2 == 0 ? 1.0 : -1.0) * (0.85 + 0.35 * row);
        double back = 0.55 + 0.55 * row;
        Location target = base.clone();
        target.setX(base.getX() - forwardX * back + rightX * side);
        target.setZ(base.getZ() - forwardZ * back + rightZ * side);
        target.setY(base.getY() + height + bob);
        target.setPitch(0f);
        target.setYaw(base.getYaw());
        return target;
    }

    private static Particle particle(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        try {
            return Particle.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (Throwable ex) {
            return null;
        }
    }

    // ------------------------------------------------------------------ names and visibility

    public Component nameplate(Player owner, PetInstance pet, PetDefinition definition) {
        Map<String, String> ph = new java.util.HashMap<>(plugin.service().placeholders(pet, definition));
        ph.put("owner", owner.getName());
        return MessageService.parseRaw(settings().nameplateFormat, ph);
    }

    public void refreshName(Player owner, UUID petId) {
        LivePet livePet = live.get(petId);
        PlayerPets data = plugin.manager().get(owner.getUniqueId());
        if (livePet == null || data == null) {
            return;
        }
        PetInstance pet = data.find(petId);
        if (pet == null) {
            return;
        }
        Component name = nameplate(owner, pet, plugin.pets().get(pet.type()));
        Entity body = livePet.body;
        if (body == null || !settings().nameplate) {
            return;
        }
        SchedulerUtils.runForEntity(plugin, body, () -> {
            if (livePet.mob) {
                body.customName(name);
            } else if (livePet.label instanceof TextDisplay text && text.isValid()) {
                text.text(name);
            }
        });
    }

    private void hideFromViewers(LivePet livePet) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.getUniqueId().equals(livePet.owner)) {
                continue;
            }
            PlayerPets viewerData = plugin.manager().get(viewer.getUniqueId());
            if (viewerData != null && viewerData.hideOthers()) {
                setVisible(viewer, livePet, false);
            }
        }
    }

    /**
     * Shows or hides every pet that isn't the viewer's own.
     */
    public void applyViewerPreference(Player viewer, boolean hide) {
        for (LivePet livePet : live.values()) {
            if (!livePet.owner.equals(viewer.getUniqueId())) {
                setVisible(viewer, livePet, !hide);
            }
        }
    }

    private void setVisible(Player viewer, LivePet livePet, boolean visible) {
        Entity body = livePet.body;
        Entity label = livePet.label;
        SchedulerUtils.runForPlayer(plugin, viewer, () -> {
            for (Entity entity : new Entity[]{body, label}) {
                if (entity == null) {
                    continue;
                }
                if (visible) {
                    viewer.showEntity(plugin, entity);
                } else {
                    viewer.hideEntity(plugin, entity);
                }
            }
        });
    }

    // ------------------------------------------------------------------ removal

    private void despawn(LivePet livePet) {
        live.remove(livePet.petId, livePet);
        forget(livePet);
        ScheduledTask task = livePet.task;
        if (task != null) {
            task.cancel();
        }
        SchedulerUtils.remove(plugin, livePet.label);
        SchedulerUtils.remove(plugin, livePet.body);
    }

    private void forget(LivePet livePet) {
        live.remove(livePet.petId, livePet);
        Entity body = livePet.body;
        Entity label = livePet.label;
        if (body != null) {
            byEntity.remove(body.getUniqueId());
        }
        if (label != null) {
            byEntity.remove(label.getUniqueId());
        }
    }

    public void removeOwner(UUID owner) {
        for (LivePet livePet : live.values()) {
            if (livePet.owner.equals(owner)) {
                despawn(livePet);
            }
        }
    }

    public void removeAll() {
        for (LivePet livePet : live.values()) {
            despawn(livePet);
        }
        live.clear();
        byEntity.clear();
    }
}
