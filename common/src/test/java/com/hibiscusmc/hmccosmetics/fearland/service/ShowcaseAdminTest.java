package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import com.hibiscusmc.hmccosmetics.fearland.model.ShowcaseAdminState;
import com.hibiscusmc.hmccosmetics.fearland.model.ShowcaseMode;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Effective Vitrine selection and the admin operations, with a fake store that behaves like the one-row table. */
class ShowcaseAdminTest {

    static final Instant EPOCH = Instant.parse("2026-12-05T00:00:00Z");
    static final List<String> POOL = IntStream.rangeClosed(1, 12).mapToObj(i -> "c" + i).toList();
    static final Set<String> SELLABLE = new HashSet<>(POOL);

    /** The shared PostgreSQL row, as two servers see it. */
    static final class FakeStore implements CosmeticStore {
        ShowcaseAdminState row;
        boolean up = true;
        int writes;

        @Override public boolean available() { return up; }
        @Override public synchronized Optional<ShowcaseAdminState> showcaseAdmin() {
            if (!up) throw new StoreException("down", null);
            return Optional.ofNullable(row);
        }
        @Override public synchronized @NotNull ShowcaseAdminState saveShowcaseAdmin(@NotNull ShowcaseMode mode, @NotNull List<String> products, int delta, @NotNull String by) {
            if (!up) throw new StoreException("down", null);
            writes++;
            row = new ShowcaseAdminState(mode, List.copyOf(products), (row == null ? 0 : row.salt()) + delta, by, Instant.now(), (row == null ? 0 : row.version()) + 1);
            return row;
        }
        @Override public @NotNull Set<String> owned(@NotNull UUID p) { return Set.of(); }
        @Override public boolean grant(@NotNull UUID p, @NotNull String id, @NotNull String s) { return true; }
        @Override public int grantAll(@NotNull UUID p, @NotNull Collection<String> ids, @NotNull String s) { return 0; }
        @Override public void touch(@NotNull UUID p, @NotNull String n) { }
        @Override public @NotNull Map<Integer, List<String>> presets(@NotNull UUID p) { return Map.of(); }
        @Override public void savePreset(@NotNull UUID p, int slot, @NotNull List<String> ids) { }
        @Override public @NotNull Set<Integer> unlockedSlots(@NotNull UUID p) { return Set.of(); }
        @Override public boolean unlockSlot(@NotNull UUID p, int slot) { return true; }
        @Override public @NotNull List<RankRow> totals(@NotNull Collection<String> ids) { return List.of(); }
    }

    final AtomicReference<Instant> clock = new AtomicReference<>(EPOCH.plus(Duration.ofDays(10).plusHours(3)));
    FakeStore store;

    @BeforeEach
    void setUp() {
        store = new FakeStore();
    }

    static ShowcaseSchedule schedule() {
        return new ShowcaseSchedule(Duration.ofHours(24), EPOCH, 4, 20261205L, POOL);
    }

    ShowcaseAdminService server() {
        ShowcaseSchedule schedule = schedule(); // each server builds its own, from the same shop.yml
        return new ShowcaseAdminService(() -> store, Runnable::run, clock::get, () -> schedule, SELLABLE::contains, Logger.getAnonymousLogger());
    }

    static ShowcaseAdminState manual(String... ids) {
        return new ShowcaseAdminState(ShowcaseMode.MANUAL, List.of(ids), 0, "t", Instant.EPOCH, 1);
    }

    // ---- the pure effective selection

    @Test
    void automaticIsThePlainSchedule() {
        Instant now = clock.get();
        assertEquals(schedule().at(now).products(), ShowcaseResolver.effective(schedule(), ShowcaseAdminState.AUTOMATIC, now, SELLABLE::contains).products());
    }

    @Test
    void saltChangesTheSelectionAndIsDeterministic() {
        Instant now = clock.get();
        ShowcaseAdminState salted = new ShowcaseAdminState(ShowcaseMode.AUTO, List.of(), 1, "t", Instant.EPOCH, 1);
        List<String> plain = ShowcaseResolver.effective(schedule(), ShowcaseAdminState.AUTOMATIC, now, SELLABLE::contains).products();
        List<String> a = ShowcaseResolver.effective(schedule(), salted, now, SELLABLE::contains).products();
        List<String> b = ShowcaseResolver.effective(schedule(), salted, now, SELLABLE::contains).products();
        assertEquals(a, b);
        assertEquals(4, a.size());
        assertNotEquals(plain, a);
    }

    @Test
    void manualListIsUsedInOrderAndKeepsTheScheduleWindow() {
        Instant now = clock.get();
        Showcase auto = schedule().at(now);
        Showcase shown = ShowcaseResolver.effective(schedule(), manual("c9", "c2", "c7", "c1"), now, SELLABLE::contains);
        assertEquals(List.of("c9", "c2", "c7", "c1"), shown.products());
        assertEquals(auto.number(), shown.number());
        assertEquals(auto.end(), shown.end());
    }

    @Test
    void manualDropsIdsThatAreNoLongerSellable() {
        Showcase shown = ShowcaseResolver.effective(schedule(), manual("c9", "gone", "c7", "c1"), clock.get(), SELLABLE::contains);
        assertEquals(List.of("c9", "c7", "c1"), shown.products());
    }

    @Test
    void forcedSlotReplacesOnlyThatSlot() {
        List<String> current = List.of("c1", "c2", "c3", "c4");
        ShowcaseResolver.Checked ok = ShowcaseResolver.force(current, 2, "c9", SELLABLE::contains);
        assertTrue(ok.ok());
        assertEquals(List.of("c1", "c9", "c3", "c4"), ok.ids());
        assertTrue(ShowcaseResolver.force(current, 2, "c2", SELLABLE::contains).ok()); // the same product in its own slot
        assertFalse(ShowcaseResolver.force(current, 2, "c3", SELLABLE::contains).ok()); // duplicate of another slot
        assertFalse(ShowcaseResolver.force(current, 0, "c9", SELLABLE::contains).ok());
        assertFalse(ShowcaseResolver.force(current, 5, "c9", SELLABLE::contains).ok());
        assertFalse(ShowcaseResolver.force(current, 1, "nope", SELLABLE::contains).ok());
        assertFalse(ShowcaseResolver.force(List.of("c1"), 1, "c9", SELLABLE::contains).ok());
    }

    @Test
    void listValidationIsAllOrNothing() {
        assertTrue(ShowcaseResolver.validateList(List.of("c1", "c2", "c3", "c4"), SELLABLE::contains).ok());
        assertFalse(ShowcaseResolver.validateList(List.of("c1", "c2", "c3"), SELLABLE::contains).ok());
        assertFalse(ShowcaseResolver.validateList(List.of("c1", "c2", "c3", "c3"), SELLABLE::contains).ok());
        assertFalse(ShowcaseResolver.validateList(List.of("c1", "c2", "c3", "zzz"), SELLABLE::contains).ok());
    }

    @Test
    void rerollDeltaGivesADifferentSelectionWhenThePoolAllows() {
        Instant now = clock.get();
        List<String> current = schedule().at(now).products();
        int delta = ShowcaseResolver.rerollDelta(schedule(), now, 0, current);
        assertTrue(delta >= 1);
        assertNotEquals(current, schedule().at(now, delta).products());
        ShowcaseSchedule tiny = new ShowcaseSchedule(Duration.ofHours(24), EPOCH, 4, 1, List.of("c1", "c2", "c3", "c4"));
        assertEquals(1, ShowcaseResolver.rerollDelta(tiny, now, 0, tiny.at(now).products())); // nothing else to show
    }

    // ---- the operations

    @Test
    void rerollChangesTheEffectiveSelectionAndPersistsTheSalt() {
        ShowcaseAdminService admin = server();
        admin.refresh();
        List<String> before = admin.showcase(clock.get()).products();
        ShowcaseAdminService.Outcome outcome = admin.reroll("sky").join();
        assertTrue(outcome.ok());
        assertNotEquals(before, admin.showcase(clock.get()).products());
        assertTrue(store.row.salt() >= 1);
        assertEquals("sky", store.row.changedBy());
        assertEquals(ShowcaseMode.AUTO, store.row.mode());
    }

    @Test
    void invalidVitrineChangesNothing() {
        ShowcaseAdminService admin = server();
        admin.refresh();
        List<String> before = admin.showcase(clock.get()).products();
        ShowcaseAdminService.Outcome outcome = admin.set(List.of("c1", "c2", "c3", "bogus"), "sky").join();
        assertFalse(outcome.ok());
        assertNotNull(outcome.error());
        assertEquals(0, store.writes);
        assertEquals(before, admin.showcase(clock.get()).products());
        assertFalse(admin.set(List.of("c1", "c1", "c2", "c3"), "sky").join().ok());
        assertEquals(0, store.writes);
    }

    @Test
    void manualVitrineSurvivesARestartUntilAutomatic() {
        ShowcaseAdminService first = server();
        first.refresh();
        assertTrue(first.set(List.of("c9", "c8", "c7", "c6"), "sky").join().ok());
        ShowcaseAdminService restarted = server(); // a new process reads the same row
        restarted.refresh();
        assertEquals(List.of("c9", "c8", "c7", "c6"), restarted.showcase(clock.get()).products());
        clock.set(clock.get().plus(Duration.ofDays(3))); // the schedule moved on, the manual list did not
        restarted.refresh(); // (the poll keeps the state fresh)
        assertEquals(List.of("c9", "c8", "c7", "c6"), restarted.showcase(clock.get()).products());
        assertTrue(restarted.automatic("sky").join().ok());
        assertEquals(schedule().at(clock.get(), store.row.salt()).products(), restarted.showcase(clock.get()).products());
    }

    @Test
    void forceKeepsTheOtherSlotsAndGoesManual() {
        ShowcaseAdminService admin = server();
        admin.refresh();
        List<String> before = admin.showcase(clock.get()).products();
        String id = POOL.stream().filter(c -> !before.contains(c)).findFirst().orElseThrow();
        assertTrue(admin.force(3, id, "sky").join().ok());
        List<String> after = admin.showcase(clock.get()).products();
        assertEquals(id, after.get(2));
        assertEquals(before.get(0), after.get(0));
        assertEquals(before.get(3), after.get(3));
        assertTrue(store.row.manual());
        assertFalse(admin.force(1, "bogus", "sky").join().ok());
    }

    @Test
    void twoServersConvergeThroughTheRow() {
        ShowcaseAdminService lobby = server();
        ShowcaseAdminService practice = server();
        lobby.refresh();
        practice.refresh();
        assertEquals(lobby.showcase(clock.get()).products(), practice.showcase(clock.get()).products());
        lobby.reroll("sky").join();
        assertNotEquals(lobby.showcase(clock.get()).products(), practice.showcase(clock.get()).products()); // before its next poll
        practice.refresh();
        assertEquals(lobby.showcase(clock.get()).products(), practice.showcase(clock.get()).products());
    }

    @Test
    void lastWriteWins() {
        ShowcaseAdminService a = server();
        ShowcaseAdminService b = server();
        a.refresh();
        b.refresh();
        a.set(List.of("c1", "c2", "c3", "c4"), "ana").join();
        b.set(List.of("c5", "c6", "c7", "c8"), "bia").join();
        a.refresh();
        assertEquals(List.of("c5", "c6", "c7", "c8"), a.showcase(clock.get()).products());
        assertEquals(2, store.row.version());
        assertEquals("bia", store.row.changedBy());
    }

    @Test
    void storeDownAnswersAnErrorAndTheVitrineFallsBackToAutomatic() {
        ShowcaseAdminService admin = server();
        admin.refresh();
        admin.set(List.of("c9", "c8", "c7", "c6"), "sky").join();
        store.up = false;
        ShowcaseAdminService.Outcome outcome = admin.reroll("sky").join();
        assertFalse(outcome.ok());
        // a short blip keeps the last known state (servers do not diverge for seconds) ...
        admin.refresh();
        assertEquals(List.of("c9", "c8", "c7", "c6"), admin.showcase(clock.get()).products());
        // ... a long outage is not trusted
        clock.set(clock.get().plus(ShowcaseAdminService.STALE).plusSeconds(1));
        assertEquals(schedule().at(clock.get()).products(), admin.showcase(clock.get()).products());
        assertTrue(admin.status(clock.get()).fallback());
        store.up = true;
        admin.refresh();
        assertEquals(List.of("c9", "c8", "c7", "c6"), admin.showcase(clock.get()).products());
    }

    @Test
    void neverLoadedIsAutomatic() {
        store.up = false;
        ShowcaseAdminService admin = server();
        admin.refresh();
        assertEquals(schedule().at(clock.get()).products(), admin.showcase(clock.get()).products());
        assertFalse(admin.set(List.of("c1", "c2", "c3", "c4"), "sky").join().ok());
    }
}
