package me.rexsystems.rexPets.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * Custom pet names. Only colors, gradients and decorations are read, so a name can never carry
 * click actions, hover text or anything else a player shouldn't control.
 */
public final class PetNames {

    private static final MiniMessage SAFE = MiniMessage.builder()
            .tags(TagResolver.resolver(StandardTags.color(), StandardTags.decorations(), StandardTags.gradient(),
                    StandardTags.rainbow(), StandardTags.reset()))
            .build();

    private PetNames() {
    }

    /**
     * @param raw the stored name
     */
    public static Component component(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Component.empty();
        }
        try {
            return SAFE.deserialize(raw);
        } catch (Exception ex) {
            return Component.text(raw);
        }
    }

    public static String plain(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        return PlainTextComponentSerializer.plainText().serialize(component(raw));
    }

    /**
     * @return the name as MiniMessage text that is safe to put inside other MiniMessage text
     */
    public static String safeMini(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        return MiniMessage.miniMessage().serialize(component(raw));
    }

    /**
     * Turns what a player typed into a name to store. Without color permission every tag is escaped.
     */
    public static String fromInput(String typed, boolean colors) {
        String trimmed = typed == null ? "" : typed.trim().replace('§', '&');
        if (!colors) {
            return TextParser.escapeValue(trimmed);
        }
        return SAFE.serialize(SAFE.deserialize(TextParser.normalizeColors(trimmed)));
    }
}
