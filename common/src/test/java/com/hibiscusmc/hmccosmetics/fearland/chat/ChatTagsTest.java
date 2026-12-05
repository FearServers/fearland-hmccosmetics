package com.hibiscusmc.hmccosmetics.fearland.chat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
    void placeholdersFollowTheUltraRule() {
        assertEquals("<#71C7FF>", ChatPlaceholders.resolve("chat_color", "<#71C7FF>", "<gold>", false));
        assertEquals("", ChatPlaceholders.resolve("ultra_color", "<#71C7FF>", "<gold>", false));
        assertEquals("<gold>", ChatPlaceholders.resolve("ULTRA_COLOR", null, "<gold>", true));
        assertEquals("", ChatPlaceholders.resolve("ultra_color", null, "<click:x>", true));
        assertEquals("", ChatPlaceholders.resolve("other", "<red>", "<red>", true));
    }
}
