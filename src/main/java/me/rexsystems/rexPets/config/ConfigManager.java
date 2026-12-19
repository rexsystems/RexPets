package me.rexsystems.rexPets.config;

import me.rexsystems.rexPets.RexPets;
import me.rexsystems.rexPets.pet.LevelCurve;
import me.rexsystems.rexPets.pet.PerkDefinition;
import me.rexsystems.rexPets.pet.PerkType;
import me.rexsystems.rexPets.pet.PetCatalog;
import me.rexsystems.rexPets.pet.PetCategory;
import me.rexsystems.rexPets.pet.PetDefinition;
import me.rexsystems.rexPets.pet.PetModel;
import me.rexsystems.rexPets.pet.Rarity;
import me.rexsystems.rexPets.pet.RarityRegistry;
import me.rexsystems.rexPets.util.NameRules;
import me.rexsystems.rexPets.xp.XpTable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

public final class ConfigManager {

    private final RexPets plugin;
    private Settings settings;
    private RarityRegistry rarities;
    private PetCatalog pets;

    public ConfigManager(RexPets plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        new ConfigAutoUpdater(plugin).update();
        plugin.reloadConfig();
        FileConfiguration config = plugin.getConfig();
        this.rarities = readRarities(config);
        this.settings = readSettings(config);
        this.pets = readPets();
    }

    public Settings settings() {
        return settings;
    }

    public RarityRegistry rarities() {
        return rarities;
    }

    public PetCatalog pets() {
        return pets;
    }

    private RarityRegistry readRarities(FileConfiguration config) {
        List<Rarity> list = new ArrayList<>();
        ConfigurationSection section = config.getConfigurationSection("rarities");
        if (section != null) {
            int order = 0;
            for (String key : section.getKeys(false)) {
                ConfigurationSection r = section.getConfigurationSection(key);
                if (r == null) {
                    continue;
                }
                list.add(new Rarity(key.toLowerCase(Locale.ROOT), r.getString("name", key), r.getString("color", "<white>"),
                        order++, r.getDouble("stat-multiplier", 1.0), r.getDouble("xp-multiplier", 1.0),
                        r.getInt("max-level", 100), r.getDouble("weight", 1.0)));
            }
        }
        return new RarityRegistry(list);
    }

    private Settings readSettings(FileConfiguration c) {
        Settings s = new Settings();
        s.raw = c;
        s.storageType = c.getString("settings.storage.type", "sqlite").trim().toLowerCase(Locale.ROOT);
        s.mysqlHost = c.getString("settings.storage.mysql.host", "localhost");
        s.mysqlPort = c.getInt("settings.storage.mysql.port", 3306);
        s.mysqlDatabase = c.getString("settings.storage.mysql.database", "minecraft");
        s.mysqlUser = c.getString("settings.storage.mysql.username", "root");
        s.mysqlPassword = c.getString("settings.storage.mysql.password", "");
        s.mysqlSsl = c.getBoolean("settings.storage.mysql.use-ssl", false);
        s.loadDelayTicks = Math.max(0, c.getLong("settings.storage.mysql.load-delay-ticks", 20));
        String prefix = c.getString("settings.storage.table-prefix", "rexpets_");
        s.tablePrefix = prefix == null || !prefix.matches("[A-Za-z0-9_]*") ? "rexpets_" : prefix;
        s.saveIntervalMinutes = Math.max(1, c.getInt("settings.save-interval-minutes", 5));

        s.defaultPetLimit = Math.max(1, c.getInt("settings.default-pet-limit", 30));
        s.defaultActiveLimit = Math.max(0, c.getInt("settings.default-active-limit", 1));
        s.stackPerks = c.getBoolean("settings.stack-perks", true);
        s.requirePetPermission = c.getBoolean("settings.require-pet-permission", false);
        Set<String> worlds = new HashSet<>();
        for (String world : c.getStringList("settings.disabled-worlds")) {
            worlds.add(world.toLowerCase(Locale.ROOT));
        }
        s.disabledWorlds = Set.copyOf(worlds);
        Map<String, Integer> worldLimits = new HashMap<>();
        ConfigurationSection limits = c.getConfigurationSection("settings.world-active-limits");
        if (limits != null) {
            for (String key : limits.getKeys(false)) {
                worldLimits.put(key.toLowerCase(Locale.ROOT), Math.max(0, limits.getInt(key)));
            }
        }
        s.worldActiveLimits = Map.copyOf(worldLimits);
        s.hideWhenInvisible = c.getBoolean("settings.hide-when-invisible", true);
        s.allowWithdraw = c.getBoolean("settings.allow-withdraw", true);
        s.clickPetOpensMenu = c.getBoolean("settings.click-pet-opens-menu", true);
        s.renameEnabled = c.getBoolean("settings.rename.enabled", true);
        s.nameRules = new NameRules(c.getInt("settings.rename.max-length", 20), c.getStringList("settings.rename.blocked-words"));
        s.renameTimeoutSeconds = Math.max(5, c.getInt("settings.rename.timeout-seconds", 30));
        s.xpActionBar = c.getBoolean("settings.xp-action-bar", true);

        s.updateTicks = Math.max(1, Math.min(20, c.getLong("movement.update-ticks", 2)));
        s.followDistance = clamp(c.getDouble("movement.follow-distance", 1.6), 0.5, 6);
        s.teleportDistance = clamp(c.getDouble("movement.teleport-distance", 20), 6, 128);
        s.bobHeight = clamp(c.getDouble("movement.bob-height", 0.12), 0, 1);
        s.mobSpeed = clamp(c.getDouble("movement.mob-speed", 1.3), 0.2, 3);
        s.nameplate = c.getBoolean("movement.nameplate", true);
        s.nameplateFormat = c.getString("movement.nameplate-format", "{name} <dark_gray>[<gray>Lv {level}<dark_gray>]");

        s.curve = new LevelCurve(c.getDouble("leveling.base", 25), c.getDouble("leveling.exponent", 1.35));
        s.levelTitle = c.getBoolean("leveling.title", true);
        s.otherCategoryRate = clamp(c.getDouble("xp.other-category-rate", 0.25), 0, 10);
        s.allCategoryRate = clamp(c.getDouble("xp.all-category-rate", 0.75), 0, 10);
        s.spawnerRate = clamp(c.getDouble("xp.spawner-mob-rate", 0.25), 0, 10);
        s.ignoreCreative = c.getBoolean("xp.ignore-creative", true);
        Map<PetCategory, XpTable> tables = new EnumMap<>(PetCategory.class);
        for (PetCategory category : PetCategory.values()) {
            if (category == PetCategory.ALL) {
                continue;
            }
            tables.put(category, XpTable.of(doubles(c.getConfigurationSection("xp." + category.key()))));
        }
        s.xpTables = tables;

        Map<String, Candy> candies = new LinkedHashMap<>();
        ConfigurationSection candySection = c.getConfigurationSection("candies");
        if (candySection != null) {
            for (String key : candySection.getKeys(false)) {
                ConfigurationSection cs = candySection.getConfigurationSection(key);
                if (cs == null) {
                    continue;
                }
                Candy.Kind kind = "rarity".equalsIgnoreCase(cs.getString("kind", "xp")) ? Candy.Kind.RARITY : Candy.Kind.XP;
                candies.put(key.toLowerCase(Locale.ROOT), new Candy(key.toLowerCase(Locale.ROOT), kind,
                        Math.max(0, cs.getDouble("amount", 0)), cs.getString("max-rarity", ""),
                        cs.getString("material", "SWEET_BERRIES"), cs.getString("name", key), cs.getStringList("lore"),
                        cs.getBoolean("glow", false)));
            }
        }
        s.candies = candies;

        s.shopEnabled = c.getBoolean("shop.enabled", true);
        s.shopTitle = c.getString("shop.title", "<dark_gray>Pet Shop");
        s.shopRows = Math.max(1, Math.min(6, c.getInt("shop.rows", 4)));
        List<ShopEntry> shop = new ArrayList<>();
        ConfigurationSection shopItems = c.getConfigurationSection("shop.items");
        if (shopItems != null) {
            for (String key : shopItems.getKeys(false)) {
                ConfigurationSection e = shopItems.getConfigurationSection(key);
                if (e == null) {
                    continue;
                }
                int slot = e.getInt("slot", -1);
                if (slot < 0 || slot >= s.shopRows * 9) {
                    warn("Shop item " + key + " has no slot inside the shop, skipped.");
                    continue;
                }
                shop.add(new ShopEntry(key, lower(e.getString("pet", "")), lower(e.getString("rarity", "")),
                        lower(e.getString("candy", "")), e.getInt("amount", 1), Math.max(0, e.getDouble("price", 0)),
                        slot, e.getString("icon", ""), e.getString("name", ""), e.getStringList("lore")));
            }
        }
        s.shopItems = List.copyOf(shop);

        s.eggName = c.getString("egg.name", "{rarity_color}{name} <gray>Pet");
        s.eggLore = c.getStringList("egg.lore");
        s.eggGlow = c.getBoolean("egg.glow", true);

        Map<String, SoundSpec> sounds = new HashMap<>();
        ConfigurationSection soundSection = c.getConfigurationSection("sounds");
        if (soundSection != null) {
            for (String key : soundSection.getKeys(false)) {
                ConfigurationSection ss = soundSection.getConfigurationSection(key);
                if (ss != null) {
                    sounds.put(key, new SoundSpec(ss.getBoolean("enabled", true), ss.getString("sound", ""),
                            (float) ss.getDouble("volume", 1.0), (float) ss.getDouble("pitch", 1.0)));
                }
            }
        }
        s.sounds = sounds;

        Map<String, String> messages = new HashMap<>();
        ConfigurationSection messageSection = c.getConfigurationSection("messages");
        if (messageSection != null) {
            for (String key : messageSection.getKeys(false)) {
                if (messageSection.isString(key)) {
                    messages.put(key, messageSection.getString(key, ""));
                }
            }
        }
        messages.putIfAbsent("prefix", "<gold>Pets</gold> <dark_gray>» ");
        s.messages = messages;
        return s;
    }

    private PetCatalog readPets() {
        File file = new File(plugin.getDataFolder(), "pets.yml");
        if (!file.exists()) {
            plugin.saveResource("pets.yml", false);
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("pets");
        List<PetDefinition> list = new ArrayList<>();
        if (root == null) {
            warn("pets.yml has no pets: section.");
            return new PetCatalog(list);
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection p = root.getConfigurationSection(key);
            if (p == null) {
                continue;
            }
            String id = key.toLowerCase(Locale.ROOT);
            if (!id.matches("[a-z0-9_\\-]+")) {
                warn("Pet id " + key + " may only use letters, digits, _ and -. Skipped.");
                continue;
            }
            ConfigurationSection m = p.getConfigurationSection("model");
            PetModel model = m == null
                    ? new PetModel(PetModel.Kind.ITEM, "BONE", "", "", false, 0.6, false, 1.0, "")
                    : new PetModel(PetModel.Kind.parse(m.getString("type"), PetModel.Kind.ITEM), m.getString("material", "BONE"),
                    m.getString("texture", ""), m.getString("entity", ""), m.getBoolean("baby", false),
                    m.getDouble("scale", 0.6), m.getBoolean("spin", false), m.getDouble("height", 1.1),
                    m.getString("particle", ""));
            List<PerkDefinition> perks = new ArrayList<>();
            for (Map<?, ?> raw : p.getMapList("perks")) {
                PerkDefinition perk = readPerk(id, raw);
                if (perk != null) {
                    perks.add(perk);
                }
            }
            List<String> allowed = new ArrayList<>();
            for (String rarity : p.getStringList("rarities")) {
                if (rarities.get(rarity) == null) {
                    warn("Pet " + id + " lists unknown rarity " + rarity + ".");
                } else {
                    allowed.add(rarity.toLowerCase(Locale.ROOT));
                }
            }
            String icon = p.getString("icon", "");
            if (icon == null || icon.isBlank()) {
                icon = model.kind() == PetModel.Kind.HEAD ? "texture:" + model.texture() : model.material();
            }
            list.add(new PetDefinition(id, p.getString("name", key), PetCategory.parse(p.getString("category"), PetCategory.ALL),
                    model, icon, p.getStringList("description"), perks, allowed, p.getString("permission", "")));
        }
        return new PetCatalog(list);
    }

    private PerkDefinition readPerk(String pet, Map<?, ?> raw) {
        PerkType type = PerkType.parse(string(raw, "type", ""));
        if (type == null) {
            warn("Pet " + pet + " has a perk with an unknown type: " + raw.get("type"));
            return null;
        }
        String qualifier = string(raw, "effect", "");
        for (String key : new String[]{"on", "target", "cause"}) {
            if (qualifier.isEmpty()) {
                qualifier = string(raw, key, "");
            }
        }
        if (type == PerkType.POTION && qualifier.isEmpty()) {
            warn("Pet " + pet + " has a POTION perk without effect.");
            return null;
        }
        return new PerkDefinition(type, qualifier, number(raw, "base", 0), number(raw, "per-level", 0),
                number(raw, "max", 0), number(raw, "chance", 100), (int) number(raw, "interval", 5),
                string(raw, "min-rarity", ""), string(raw, "text", ""));
    }

    private static String string(Map<?, ?> map, String key, String fallback) {
        Object value = map.get(key);
        return value == null ? fallback : String.valueOf(value);
    }

    private static double number(Map<?, ?> map, String key, double fallback) {
        Object value = map.get(key);
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value != null) {
            try {
                return Double.parseDouble(String.valueOf(value));
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }

    private static Map<String, Double> doubles(ConfigurationSection section) {
        Map<String, Double> out = new LinkedHashMap<>();
        if (section == null) {
            return out;
        }
        for (String key : section.getKeys(false)) {
            out.put(key, section.getDouble(key));
        }
        return out;
    }

    private static String lower(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private void warn(String message) {
        Logger logger = plugin.getLogger();
        logger.warning(message);
    }
}
