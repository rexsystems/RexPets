package me.rexsystems.rexPets.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PetNamesTest {

    /** How a stored name ends up in a message: safeMini put into MiniMessage text. */
    private static Component shown(String stored) {
        return MiniMessage.miniMessage().deserialize("Pet: " + PetNames.safeMini(stored));
    }

    private static boolean hasClickOrColor(Component component) {
        if (component.clickEvent() != null || component.color() != null) {
            return true;
        }
        for (Component child : component.children()) {
            if (hasClickOrColor(child)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasClick(Component component) {
        if (component.clickEvent() != null || component.hoverEvent() != null) {
            return true;
        }
        for (Component child : component.children()) {
            if (hasClick(child)) {
                return true;
            }
        }
        return false;
    }

    @Test
    void namesWithoutColorPermissionStayPlain() {
        String stored = PetNames.fromInput("<red>Rex &aDog", false);
        assertEquals("<red>Rex ＆aDog", PetNames.plain(stored));
        Component shown = shown(stored);
        assertEquals("Pet: <red>Rex ＆aDog", PlainTextComponentSerializer.plainText().serialize(shown));
        assertFalse(hasClickOrColor(shown));
    }

    @Test
    void colorsAllowedButNotClicks() {
        String stored = PetNames.fromInput("<gradient:red:blue>Rex</gradient><click:run_command:/op me>x</click>", true);
        Component shown = shown(stored);
        assertFalse(hasClick(shown));
        assertEquals("Pet: Rex<click:run_command:/op me>x</click>", PlainTextComponentSerializer.plainText().serialize(shown));
    }

    @Test
    void legacyColorsBecomeTags() {
        String stored = PetNames.fromInput("&cRed", true);
        assertEquals("Red", PetNames.plain(stored));
        Component name = PetNames.component(stored);
        Component colored = name.color() != null ? name : name.children().isEmpty() ? name : name.children().get(0);
        assertNotNull(colored.color());
    }

    @Test
    void emptyNames() {
        assertEquals("", PetNames.plain(null));
        assertEquals("", PetNames.safeMini(""));
    }
}
