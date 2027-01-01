package com.hibiscusmc.hmccosmetics.fearland.victory;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VictoryEffectsTest {

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    void readsWhoUsedWhat() {
        // 16 letters, the longest nick; the tag is one glyph of the pack's rarity font.
        assertEquals("Abcdefghij123456 usou \uE003 Taça no Alto",
            plain(VictoryEffects.line("Abcdefghij123456", "lendaria", Component.text("Taça no Alto"))));
        assertEquals("Luna usou Taça no Alto", plain(VictoryEffects.line("Luna", null, Component.text("Taça no Alto"))));
    }

    @Test
    void aFightOrAPreviewKeepsTheActionBar() {
        assertTrue(VictoryEffects.reads(false, false));
        assertFalse(VictoryEffects.reads(true, false));
        assertFalse(VictoryEffects.reads(false, true));
    }
}
