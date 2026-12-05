package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore.RankRow;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankingBuilderTest {

    static final Instant T = Instant.parse("2026-12-05T10:00:00Z");

    static UUID id(int n) {
        return new UUID(0, n);
    }

    static RankRow row(int n, int total, long minutes) {
        return new RankRow(id(n), "p" + n, total, T.plusSeconds(minutes * 60));
    }

    @Test
    void ordersByTotalThenEarliestReachedThenUuid() {
        List<RankRow> rows = List.of(row(5, 3, 0), row(1, 10, 50), row(2, 10, 20), row(4, 10, 20), row(3, 7, 1));
        List<RankRow> sorted = RankingBuilder.sorted(rows);
        assertEquals(List.of(id(2), id(4), id(1), id(3), id(5)), sorted.stream().map(RankRow::uuid).toList());
        Ranking ranking = RankingBuilder.build(sorted, null, T);
        assertEquals(List.of(1, 2, 3, 4, 5), ranking.top().stream().map(e -> e.rank()).toList());
        assertEquals(5, ranking.ranked());
        assertNull(ranking.viewer());
    }

    @Test
    void listsOnly150ButGivesTheViewersRealPosition() {
        List<RankRow> rows = new ArrayList<>();
        for (int i = 1; i <= 400; i++) rows.add(row(i, 1000 - i, i));
        Ranking ranking = RankingBuilder.build(RankingBuilder.sorted(rows), id(300), T);
        assertEquals(Ranking.SIZE, ranking.top().size());
        assertEquals(150, ranking.top().get(149).rank());
        assertEquals(300, ranking.viewer().rank());
        assertEquals(400, ranking.ranked());
        assertTrue(ranking.top().stream().noneMatch(e -> e.player().equals(id(300))));
    }

    @Test
    void viewerInsideTheTopIsTheSameEntry() {
        List<RankRow> rows = new ArrayList<>();
        for (int i = 1; i <= 20; i++) rows.add(row(i, 100 - i, i));
        Ranking ranking = RankingBuilder.build(RankingBuilder.sorted(rows), id(12), T);
        assertEquals(12, ranking.viewer().rank());
        assertEquals(ranking.top().get(11), ranking.viewer());
    }

    @Test
    void viewerBarOnlyBeyondTheTen() {
        List<RankRow> rows = new ArrayList<>();
        for (int i = 1; i <= 30; i++) rows.add(row(i, 100 - i, i));
        List<RankRow> sorted = RankingBuilder.sorted(rows);
        assertFalse(RankingBuilder.build(sorted, id(10), T).showViewerBar());
        assertTrue(RankingBuilder.build(sorted, id(11), T).showViewerBar());
        assertFalse(RankingBuilder.build(sorted, null, T).showViewerBar());
        assertFalse(RankingBuilder.build(sorted, id(999), T).showViewerBar());
    }
}
