package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PreviewKindTest {

    @Test
    void chatLineNamesTheKindOfEveryCatalogSlot() {
        assertEquals("Montaria", PreviewFeature.kind(CosmeticSlot.MOUNT));
        assertEquals("Aura", PreviewFeature.kind(CosmeticSlot.AURA));
        assertEquals("Acessório", PreviewFeature.kind(CosmeticSlot.BACKPACK));
        assertEquals("Mensagem de entrada", PreviewFeature.kind(CosmeticSlot.JOIN_MESSAGE));
        assertEquals("Kill Sound", PreviewFeature.kind(CosmeticSlot.KILL_SOUND));
    }
}
