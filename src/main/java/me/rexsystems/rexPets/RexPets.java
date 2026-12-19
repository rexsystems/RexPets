package me.rexsystems.rexPets;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexPets.command.PetCommand;
import me.rexsystems.rexPets.config.ConfigManager;
import me.rexsystems.rexPets.config.Settings;
import me.rexsystems.rexPets.economy.VaultHook;
import me.rexsystems.rexPets.entity.PetEntityManager;
import me.rexsystems.rexPets.item.PetItems;
import me.rexsystems.rexPets.listener.ItemListener;
import me.rexsystems.rexPets.listener.PerkListener;
import me.rexsystems.rexPets.listener.PlayerListener;
import me.rexsystems.rexPets.listener.ProtectionListener;
import me.rexsystems.rexPets.listener.RenameListener;
import me.rexsystems.rexPets.listener.XpListener;
import me.rexsystems.rexPets.menu.MenuListener;
import me.rexsystems.rexPets.papi.RexPetsPlaceholders;
import me.rexsystems.rexPets.perk.PerkService;
import me.rexsystems.rexPets.pet.PetCatalog;
import me.rexsystems.rexPets.pet.PetManager;
import me.rexsystems.rexPets.pet.PetService;
import me.rexsystems.rexPets.pet.RarityRegistry;
import me.rexsystems.rexPets.storage.PetStorage;
import me.rexsystems.rexPets.storage.SqlStorage;
import me.rexsystems.rexPets.util.SchedulerUtils;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;

public final class RexPets extends JavaPlugin {

    /**
     * bStats plugin id. 0 keeps metrics off until the RexPets page on bstats.org exists.
     */
    private static final int BSTATS_PLUGIN_ID = 36153;
    private static final long MINUTE_TICKS = 20L * 60L;

    private ConfigManager configManager;
    private PetManager manager;
    private PetService service;
    private PetEntityManager entities;
    private PerkService perks;
    private PetItems items;
    private RenameListener renames;
    private XpListener xpListener;
    private final List<ScheduledTask> tasks = new ArrayList<>();

    @Override
    public void onEnable() {
        this.configManager = new ConfigManager(this);
        configManager.load();

        PetStorage storage = createStorage();
        try {
            storage.open();
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "Could not open " + storage.type() + " storage. RexPets is turning off so no pets get lost.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.manager = new PetManager(storage, getLogger());
        this.service = new PetService(this);
        this.entities = new PetEntityManager(this);
        this.perks = new PerkService(this);
        this.items = new PetItems(this);
        this.renames = new RenameListener(this);
        this.xpListener = new XpListener(this);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerListener(this), this);
        pm.registerEvents(new ProtectionListener(this), this);
        pm.registerEvents(new ItemListener(this), this);
        pm.registerEvents(new MenuListener(), this);
        pm.registerEvents(xpListener, this);
        pm.registerEvents(new PerkListener(this, xpListener), this);
        pm.registerEvents(renames, this);

        PetCommand command = new PetCommand(this);
        PluginCommand pluginCommand = getCommand("rexpets");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        if (pm.getPlugin("PlaceholderAPI") != null) {
            new RexPetsPlaceholders(this).register();
        }

        for (Player player : getServer().getOnlinePlayers()) {
            PlayerListener.load(this, player);
        }
        startTasks();
        startMetrics(storage.type());

        SchedulerUtils.runSyncLater(this, () -> {
            if (!VaultHook.available()) {
                getLogger().info("No Vault economy found. The pet shop and money perks stay off; everything else works.");
            }
        }, 20L);
        getLogger().info("RexPets enabled with " + pets().size() + " pets, " + rarities().all().size()
                + " rarities and " + storage.type() + " storage" + (SchedulerUtils.folia() ? " on Folia." : "."));
    }

    private PetStorage createStorage() {
        Settings s = settings();
        if (s.storageType.equals("mysql")) {
            return SqlStorage.mysql(s.mysqlHost, s.mysqlPort, s.mysqlDatabase, s.mysqlUser, s.mysqlPassword, s.mysqlSsl,
                    s.tablePrefix, getLogger());
        }
        if (!s.storageType.equals("sqlite")) {
            getLogger().warning("Unknown storage type " + s.storageType + ", using SQLite.");
        }
        return SqlStorage.sqlite(new File(getDataFolder(), "pets.db"), s.tablePrefix, getLogger());
    }

    private void startTasks() {
        AtomicLong counter = new AtomicLong();
        // Half a second: keep pets with their owners. Every second: potions, healing, magnet.
        tasks.add(SchedulerUtils.runSyncRepeating(this,
                () -> PlayerListener.tickAll(this, counter.incrementAndGet() % 2 == 0), 20L, 10L));
        // Permissions can change at any time (rank ups), so limits are reread every 5 seconds.
        tasks.add(SchedulerUtils.runSyncRepeating(this, () -> {
            for (Player player : getServer().getOnlinePlayers()) {
                SchedulerUtils.runForPlayer(this, player, () -> {
                    if (manager.get(player.getUniqueId()) != null) {
                        service.refresh(player);
                        service.enforceActiveLimit(player);
                    }
                });
            }
        }, 100L, 100L));
        long saveTicks = MINUTE_TICKS * settings().saveIntervalMinutes;
        tasks.add(SchedulerUtils.runSyncRepeating(this, () -> manager.saveChanged(), saveTicks, saveTicks));
        tasks.add(SchedulerUtils.runSyncRepeating(this, () -> xpListener.cleanup(), MINUTE_TICKS, MINUTE_TICKS));
    }

    private void startMetrics(String storageType) {
        if (BSTATS_PLUGIN_ID <= 0) {
            return;
        }
        try {
            Metrics metrics = new Metrics(this, BSTATS_PLUGIN_ID);
            metrics.addCustomChart(new SimplePie("storage_type", () -> storageType));
            metrics.addCustomChart(new SimplePie("pet_types", () -> {
                int size = pets().size();
                return size <= 16 ? Integer.toString(size) : size <= 30 ? "17-30" : "30+";
            }));
        } catch (Throwable ex) {
            getLogger().fine("bStats did not start: " + ex.getMessage());
        }
    }

    @Override
    public void onDisable() {
        for (ScheduledTask task : tasks) {
            if (task != null) {
                task.cancel();
            }
        }
        tasks.clear();
        if (entities != null) {
            entities.removeAll();
        }
        if (service != null && perks != null) {
            for (Player player : getServer().getOnlinePlayers()) {
                try {
                    perks.clearPotions(player, service.existingSession(player.getUniqueId()));
                } catch (Throwable ignored) {
                    // Folia may refuse cross-thread effect changes while stopping; effects end with the session anyway.
                }
            }
        }
        if (manager != null) {
            manager.shutdown();
        }
        getLogger().info("RexPets disabled.");
    }

    public void reloadPlugin() {
        configManager.load();
        perks.resetCaches();
        entities.removeAll();
        for (Player player : getServer().getOnlinePlayers()) {
            SchedulerUtils.runForPlayer(this, player, () -> {
                if (manager.get(player.getUniqueId()) != null) {
                    service.refresh(player);
                    entities.sync(player);
                }
            });
        }
    }

    public Settings settings() {
        return configManager.settings();
    }

    public RarityRegistry rarities() {
        return configManager.rarities();
    }

    public PetCatalog pets() {
        return configManager.pets();
    }

    public PetManager manager() {
        return manager;
    }

    public PetService service() {
        return service;
    }

    public PetEntityManager entities() {
        return entities;
    }

    public PerkService perks() {
        return perks;
    }

    public PetItems items() {
        return items;
    }

    public RenameListener renames() {
        return renames;
    }
}
