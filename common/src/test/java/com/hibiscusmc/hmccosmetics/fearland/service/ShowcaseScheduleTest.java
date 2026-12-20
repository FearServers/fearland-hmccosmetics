package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShowcaseScheduleTest {

    static final Instant EPOCH = Instant.parse("2026-12-05T00:00:00Z");
    static final List<String> POOL = IntStream.rangeClosed(1, 12).mapToObj(i -> "c" + i).toList();

    ShowcaseSchedule schedule() {
        return new ShowcaseSchedule(Duration.ofHours(24), EPOCH, 4, 20261205L, POOL);
    }

    @Test
    void twoInstancesAgree() {
        Instant now = EPOCH.plus(Duration.ofDays(10).plusHours(3));
        assertEquals(schedule().at(now).products(), schedule().at(now).products());
        assertEquals(4, schedule().at(now).products().size());
        assertEquals(4, new HashSet<>(schedule().at(now).products()).size());
    }

    @Test
    void sameSelectionInsidePeriodChangesAtBoundary() {
        ShowcaseSchedule s = schedule();
        Showcase a = s.at(EPOCH.plus(Duration.ofHours(1)));
        Showcase b = s.at(EPOCH.plus(Duration.ofHours(23).plusMinutes(59)));
        Showcase c = s.at(EPOCH.plus(Duration.ofHours(24)));
        assertEquals(a.products(), b.products());
        assertEquals(0, a.number());
        assertEquals(1, c.number());
        assertNotEquals(b.products(), c.products());
        assertEquals(EPOCH.plus(Duration.ofHours(24)), c.start());
        assertEquals(EPOCH.plus(Duration.ofHours(48)), c.end());
    }

    @Test
    void neverRepeatsThePreviousSelectionWhenThePoolAllows() {
        ShowcaseSchedule s = schedule();
        List<String> previous = s.at(EPOCH).products();
        for (int day = 1; day < 200; day++) {
            List<String> now = s.at(EPOCH.plus(Duration.ofDays(day))).products();
            assertTrue(now.stream().noneMatch(previous::contains), "day " + day);
            previous = now;
        }
    }

    @Test
    void restartIndependentAndOrderOfQueriesIrrelevant() {
        Instant day50 = EPOCH.plus(Duration.ofDays(50));
        List<String> direct = schedule().at(day50).products();
        ShowcaseSchedule walked = schedule();
        for (int d = 0; d <= 60; d++) walked.at(EPOCH.plus(Duration.ofDays(d)));
        assertEquals(direct, walked.at(day50).products()); // going back after going forward
        ShowcaseSchedule fresh = schedule();
        assertEquals(direct, fresh.at(day50).products());
    }

    @Test
    void smallPoolShowsEverything() {
        ShowcaseSchedule s = new ShowcaseSchedule(Duration.ofHours(1), EPOCH, 4, 1, List.of("a", "b", "c"));
        assertEquals(List.of("a", "b", "c"), s.at(EPOCH.plus(Duration.ofHours(5))).products());
        assertTrue(new ShowcaseSchedule(Duration.ofHours(1), EPOCH, 4, 1, List.of()).at(EPOCH).products().isEmpty());
    }

    @Test
    void poolBarelyLargerThanSizeStillNeverRepeatsWhenPossible() {
        ShowcaseSchedule s = new ShowcaseSchedule(Duration.ofHours(1), EPOCH, 3, 7, List.of("a", "b", "c", "d", "e", "f"));
        List<String> previous = s.at(EPOCH).products();
        for (int i = 1; i < 50; i++) {
            List<String> now = s.at(EPOCH.plus(Duration.ofHours(i))).products();
            assertTrue(now.stream().noneMatch(previous::contains));
            previous = now;
        }
    }

    @Test
    void beforeTheEpochIsSelectionZero() {
        assertEquals(0, schedule().at(EPOCH.minus(Duration.ofDays(3))).number());
    }
}
