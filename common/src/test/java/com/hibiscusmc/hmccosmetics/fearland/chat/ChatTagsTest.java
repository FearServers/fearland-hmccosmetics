package com.hibiscusmc.hmccosmetics.fearland.chat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ChatTagsTest {

    @Test
    void acceptsColorsAndGradients() {
        assertEquals("<#71C7FF>", ChatTags.open(" <#71C7FF> "));
        assertEquals("<red>", ChatTags.open("<red>"));
        assertEquals("<gradient:#ff5577:#ffaa00>", ChatTags.open("<gradient:#ff5577:#ffaa00>"));
        assertEquals("<rainbow>", ChatTags.open("<rainbow>"));
        assertEquals("<gradient:red:blue:0.5>", ChatTags.open("<gradient:red:blue:0.5>"));
    }

    @Test
    void rejectsEverythingElse() {
        assertEquals("", ChatTags.open(null));
        assertEquals("", ChatTags.open(""));
        assertEquals("", ChatTags.open("<click:run_command:/op me>"));
        assertEquals("", ChatTags.open("<hover:show_text:'x'>"));
        assertEquals("", ChatTags.open("<bold>"));
        assertEquals("", ChatTags.open("<red><click:open_url:x>"));
        assertEquals("", ChatTags.open("red"));
        assertEquals("", ChatTags.open("<#12345>"));
    }

    @Test
    void theChatColorPlaceholderIsOnlyAColor() {
        assertEquals("<#71C7FF>", ChatPlaceholders.resolve("CHAT_COLOR", "<#71C7FF>"));
        assertEquals("", ChatPlaceholders.resolve("chat_color", "<click:x>"));
        assertEquals("", ChatPlaceholders.resolve("other", "<red>"));
    }

    @Test
    void theEquippedUltraTagReplacesOnlyTheUltraGlyph() {
        assertEquals("<white>\uA49B <#C58CF0>Nome", UltraTags.swap("<white>\uA493 <#C58CF0>Nome", UltraTags.glyph("\uA49B")));
        assertEquals("\uA499", UltraTags.swap("\uA49C", "\uA499"));
        assertEquals("\uA490 Nome", UltraTags.swap("\uA490 Nome", "\uA49B"));
        assertEquals("\uA494", UltraTags.swap("\uA494", UltraTags.glyph("<gold>")));
        assertEquals("\uA493", UltraTags.glyph("ultra"));
        assertEquals("\uA49B", UltraTags.glyph("ultra8"));
        assertNull(UltraTags.glyph("ultra10"));
        assertNull(UltraTags.glyph("vip"));
        assertEquals("ultra", UltraTags.id('\uA493'));
        assertEquals("ultra9", UltraTags.id('\uA49C'));
    }
}
