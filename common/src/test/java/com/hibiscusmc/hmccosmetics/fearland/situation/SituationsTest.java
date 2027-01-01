package com.hibiscusmc.hmccosmetics.fearland.situation;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SituationsTest {

    private final UUID player = UUID.randomUUID();

    private boolean hidden() {
        return Situations.hides(player, CosmeticSlot.BALLOON);
    }

    @Test
    void mostRestrictiveWinsAndEveryThingComesBackInAnyOrder() {
        assertFalse(Situations.update(player, false));

        Situations.enter(player, "duel");
        Situations.enter(player, "chess");
        assertTrue(Situations.update(player, false));
        assertTrue(hidden());
        assertTrue(Situations.hides(player, CosmeticSlot.AURA));
        assertFalse(Situations.hides(player, CosmeticSlot.HELMET));
        assertFalse(Situations.hides(player, CosmeticSlot.KILL_EFFECT));
        assertTrue(Situations.hides(player, CosmeticSlot.DEATH_EFFECT));

        Situations.leave(player, "duel");
        assertFalse(Situations.update(player, false), "the other game is still on");
        assertFalse(Situations.update(player, true));
        Situations.leave(player, "chess");
        assertFalse(Situations.update(player, true), "still in combat");
        assertTrue(hidden());
        assertTrue(Situations.update(player, false));
        assertFalse(hidden());
    }

    @Test
    void leavingTheServerForgets() {
        Situations.enter(player, "duel");
        Situations.update(player, false);
        Situations.forget(player);
        assertFalse(hidden());
        assertFalse(Situations.update(player, false));
    }
}
