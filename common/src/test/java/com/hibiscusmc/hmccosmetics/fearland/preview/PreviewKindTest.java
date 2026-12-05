package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewKindTest {

    @Test
    void chatLineNamesTheKindOfEveryCatalogSlot() {
        assertEquals("Aura", PreviewFeature.kind(CosmeticSlot.AURA));
        assertEquals("Acessório", PreviewFeature.kind(CosmeticSlot.BACKPACK));
        assertEquals("Mensagem de saída", PreviewFeature.kind(CosmeticSlot.QUIT_MESSAGE));
        assertEquals("Cor da tag Ultra", PreviewFeature.kind(CosmeticSlot.ULTRA_TAG));
    }

    @Test
    void chatCategoriesHaveNoNpc() {
        assertFalse(ChatPreview.physical(CosmeticSlot.CHAT_COLOR));
        assertFalse(ChatPreview.physical(CosmeticSlot.JOIN_MESSAGE));
        assertTrue(ChatPreview.physical(CosmeticSlot.HELMET));
        assertTrue(ChatPreview.physical(CosmeticSlot.KILL_EFFECT));
    }
}
