package me.rexsystems.rexPets.util;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Builds menu and egg items from config text.
 */
public final class Items {

    private Items() {
    }

    /**
     * @param icon a material name, or {@code texture:<base64>} for a textured head
     */
    public static ItemStack icon(String icon, Material fallback) {
        if (icon != null && icon.regionMatches(true, 0, "texture:", 0, 8)) {
            return head(icon.substring(8).trim());
        }
        Material material = material(icon, fallback);
        return new ItemStack(material);
    }

    public static Material material(String name, Material fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        Material material = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
        return material == null || material.isAir() || !material.isItem() ? fallback : material;
    }

    public static ItemStack head(String texture) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        if (texture == null || texture.isBlank()) {
            return item;
        }
        try {
            if (item.getItemMeta() instanceof SkullMeta meta) {
                UUID id = UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.UTF_8));
                PlayerProfile profile = Bukkit.createProfile(id, "RexPet");
                profile.setProperty(new ProfileProperty("textures", texture));
                meta.setPlayerProfile(profile);
                item.setItemMeta(meta);
            }
        } catch (Throwable ignored) {
            // A broken texture leaves a plain head instead of failing the whole menu.
        }
        return item;
    }

    public static Component line(String text, Map<String, String> placeholders) {
        return TextParser.parse(TextParser.applyRaw(text, placeholders))
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static Component line(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /**
     * Sets name and lore. Lore lines that become empty after placeholders and contain only a
     * {@code {perks}}-style list marker are expected to be expanded by the caller.
     */
    public static ItemStack decorate(ItemStack item, String name, List<String> lore, Map<String, String> placeholders,
                                     boolean glow) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        if (name != null) {
            meta.displayName(line(name, placeholders));
        }
        if (lore != null) {
            List<Component> lines = new ArrayList<>(lore.size());
            for (String text : lore) {
                lines.add(line(text, placeholders));
            }
            meta.lore(lines);
        }
        if (glow) {
            meta.setEnchantmentGlintOverride(true);
        }
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack decorateComponents(ItemStack item, Component name, List<Component> lore, boolean glow) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        if (name != null) {
            meta.displayName(line(name));
        }
        if (lore != null) {
            List<Component> lines = new ArrayList<>(lore.size());
            for (Component component : lore) {
                lines.add(line(component));
            }
            meta.lore(lines);
        }
        if (glow) {
            meta.setEnchantmentGlintOverride(true);
        }
        item.setItemMeta(meta);
        return item;
    }
}
