package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.hibiscusmc.hmccosmetics.fearland.preview.PreviewSession.Reason;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewSessionTest {

    private final UUID owner = UUID.randomUUID();
    private final UUID world = UUID.randomUUID();
    private final List<String> events = new ArrayList<>();

    private PreviewSession session() {
        PreviewSession s = new PreviewSession(owner, world, 0, 64, 0, 4, 6, () -> events.add("reopen"), Logger.getAnonymousLogger());
        s.clickable(10);
        s.clickable(11);
        return s;
    }

    @Test
    void closesOnceAndReopensOnceOnADoubleClick() {
        PreviewSession s = session();
        s.onClose(() -> events.add("destroy"));
        assertTrue(s.accepts(owner, 10, world, 1, 64, 1));
        assertTrue(s.close(Reason.CLICK));
        assertFalse(s.accepts(owner, 10, world, 1, 64, 1)); // the second click of a double click
        assertFalse(s.close(Reason.CLICK));
        assertEquals(List.of("destroy", "reopen"), events);
    }

    @Test
    void cleanupRunsNewestFirstAndBeforeTheReopen() {
        PreviewSession s = session();
        s.onClose(() -> events.add("first"));
        s.onClose(() -> events.add("second"));
        s.close(Reason.TIMEOUT);
        assertEquals(List.of("second", "first", "reopen"), events);
    }

    @Test
    void silentReasonsNeverReopen() {
        for (Reason reason : Reason.values()) {
            if (reason.normal) continue;
            events.clear();
            PreviewSession s = session();
            s.onClose(() -> events.add("destroy"));
            s.close(reason);
            assertEquals(List.of("destroy"), events, reason.name());
            assertSame(reason, s.closedBy());
        }
    }

    @Test
    void aFailingCleanupDoesNotSkipTheOthersNorTheReopen() {
        PreviewSession s = session();
        s.onClose(() -> events.add("last"));
        s.onClose(() -> {
            throw new IllegalStateException("boom");
        });
        s.onClose(() -> events.add("first"));
        s.close(Reason.CLICK);
        assertEquals(List.of("first", "last", "reopen"), events);
    }

    @Test
    void cleanupAddedAfterCloseRunsAtOnce() {
        PreviewSession s = session();
        s.close(Reason.QUIT);
        s.onClose(() -> events.add("late"));
        assertEquals(List.of("late"), events);
    }

    @Test
    void clickIsRejectedForOtherPlayerOldIdOtherWorldAndDistance() {
        PreviewSession s = session();
        assertFalse(s.accepts(UUID.randomUUID(), 10, world, 0, 64, 0)); // another player
        assertFalse(s.accepts(owner, 99, world, 0, 64, 0)); // an id from a previous session
        assertFalse(s.accepts(owner, 10, UUID.randomUUID(), 0, 64, 0)); // another world
        assertFalse(s.accepts(owner, 10, world, 20, 64, 0)); // too far
        assertTrue(s.accepts(owner, 11, world, 3, 64, 0));
        assertTrue(s.active());
    }

    @Test
    void zoneIsMeasuredFromWhereThePreviewStarted() {
        PreviewSession s = session();
        assertTrue(s.inZone(world, 3.9, 64, 0));
        assertFalse(s.inZone(world, 4.1, 64, 0));
        assertFalse(s.inZone(UUID.randomUUID(), 0, 64, 0));
    }

    @Test
    void leavingByCommandReopensLikeAClick() {
        PreviewSession s = session();
        assertTrue(s.reopens());
        s.close(Reason.EXIT);
        assertEquals(List.of("reopen"), events);
    }
}
