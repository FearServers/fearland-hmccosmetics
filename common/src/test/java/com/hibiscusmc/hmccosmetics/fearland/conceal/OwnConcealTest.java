package com.hibiscusmc.hmccosmetics.fearland.conceal;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OwnConcealTest {

    @Test
    void concealedUntilTheLastReasonIsRevealed() {
        UUID id = UUID.randomUUID();
        assertTrue(OwnConceal.conceal(id, "battlepit"), "first reason refreshes");
        assertFalse(OwnConceal.conceal(id, "practice"), "second reason does not");
        assertFalse(OwnConceal.conceal(id, "battlepit"), "repeating a reason is a no-op");
        assertFalse(OwnConceal.reveal(id, "battlepit"));
        assertTrue(OwnConceal.active(id));
        assertTrue(OwnConceal.reveal(id, "practice"), "last reason refreshes");
        assertFalse(OwnConceal.active(id));
        assertFalse(OwnConceal.reveal(id, "practice"), "revealing twice is a no-op");
    }

    @Test
    void forgetDropsEveryReason() {
        UUID id = UUID.randomUUID();
        OwnConceal.conceal(id, "battlepit");
        OwnConceal.conceal(id, "practice");
        OwnConceal.forget(id);
        assertFalse(OwnConceal.active(id));
        assertTrue(OwnConceal.conceal(id, "battlepit"));
        OwnConceal.forget(id);
    }
}
