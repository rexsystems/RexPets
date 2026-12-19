package me.rexsystems.rexPets.config;

import me.rexsystems.rexPets.pet.LevelCurve;
import me.rexsystems.rexPets.pet.PetCategory;
import me.rexsystems.rexPets.util.MessageService;
import me.rexsystems.rexPets.util.NameRules;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything read from config.yml, apart from rarities and pets.
 */
public final class Settings {

    // Storage
    public String storageType;
    public String mysqlHost;
    public int mysqlPort;
    public String mysqlDatabase;
    public String mysqlUser;
    public String mysqlPassword;
    public boolean mysqlSsl;
    public long loadDelayTicks;
    public String tablePrefix;
    public int saveIntervalMinutes;

    // Rules
    public int defaultPetLimit;
    public int defaultActiveLimit;
    public boolean stackPerks;
    public boolean requirePetPermission;
    public Set<String> disabledWorlds;
    public Map<String, Integer> worldActiveLimits;
    public boolean hideWhenInvisible;
    public boolean allowWithdraw;
    public boolean clickPetOpensMenu;
    public boolean renameEnabled;
    public NameRules nameRules;
    public int renameTimeoutSeconds;
    public boolean xpActionBar;

    // Movement
    public long updateTicks;
    public double followDistance;
    public double teleportDistance;
    public double bobHeight;
    public double mobSpeed;
    public boolean nameplate;
    public String nameplateFormat;

    // Leveling and XP
    public LevelCurve curve;
    public boolean levelTitle;
    public double otherCategoryRate;
    public double allCategoryRate;
    public double spawnerRate;
    public boolean ignoreCreative;
    public Map<PetCategory, me.rexsystems.rexPets.xp.XpTable> xpTables;

    // Items, shop, menus
    public Map<String, Candy> candies;
    public boolean shopEnabled;
    public String shopTitle;
    public int shopRows;
    public List<ShopEntry> shopItems;
    public String eggName;
    public List<String> eggLore;
    public boolean eggGlow;
    public Map<String, SoundSpec> sounds;
    public Map<String, String> messages;
    public FileConfiguration raw;

    public String message(String key) {
        return messages.getOrDefault(key, "");
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        String text = message(key);
        if (text.isBlank()) {
            return;
        }
        // Values are inserted as MiniMessage on purpose (pet names keep their colors). Anything a
        // player typed must be escaped by the caller with TextParser.escapeValue.
        MessageService.sendRaw(sender, message("prefix") + text, placeholders);
    }

    public void send(CommandSender sender, String key) {
        send(sender, key, Map.of());
    }

    public void sendList(CommandSender sender, String path) {
        for (String line : raw.getStringList("messages." + path)) {
            MessageService.send(sender, line, Map.of());
        }
    }

    public SoundSpec sound(String key) {
        return sounds.getOrDefault(key, new SoundSpec(false, "", 1f, 1f));
    }

    public String menu(String path, String fallback) {
        return raw.getString("menus." + path, fallback);
    }

    public List<String> menuList(String path) {
        return raw.getStringList("menus." + path);
    }
}
