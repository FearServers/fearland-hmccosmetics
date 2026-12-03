package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.mount.AnimationTracker.State;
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

    @Test
    void companionsStandStillThenWalkThenRunThenStop() {
        assertEquals(State.IDLE, PreviewHooks.phase(0, 160));
        assertEquals(State.IDLE, PreviewHooks.phase(39, 160));
        assertEquals(State.WALK, PreviewHooks.phase(40, 160));
        assertEquals(State.RUN, PreviewHooks.phase(100, 160));
        assertEquals(State.IDLE, PreviewHooks.phase(150, 160));
    }
}
