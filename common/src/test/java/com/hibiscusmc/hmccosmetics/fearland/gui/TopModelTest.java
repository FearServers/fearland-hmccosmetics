package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.gui.TopModel.Own;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CDR-11: the viewer's bar is always there, also inside the Top 10, and the jump lands on the page that holds them. */
class TopModelTest {

    @Test
    void ownBarExistsInsideTheTopTenAndJumpsToItsPage() {
        Ranking r = FakeCosmetics.ranking(30, 12);
        TopModel m = TopModel.of(r, 0);
        assertEquals(Own.RANKED, m.own());
        assertEquals((12 - 3 - 1) / TopModel.ROWS, m.ownPage());
        assertEquals(1, m.ownPage());
        assertEquals(12, TopModel.of(r, m.ownPage()).rows().get(TopModel.of(r, m.ownPage()).highlight()).rank());
    }

    @Test
    void thirtyPlayersViewerAt24() {
        Ranking r = FakeCosmetics.ranking(30, 24);
        TopModel m = TopModel.of(r, 0);
        assertEquals(3, m.podium().size());
        assertEquals(4, m.rows().get(0).rank());
        assertEquals(5, m.pages());
        assertEquals(3, m.ownPage());
        TopModel there = TopModel.of(r, m.ownPage());
        assertEquals(24, there.rows().get(there.highlight()).rank());
    }

    @Test
    void podiumViewerHasABarButNothingToJumpTo() {
        TopModel m = TopModel.of(FakeCosmetics.ranking(30, 2), 0);
        assertEquals(Own.RANKED, m.own());
        assertEquals(-1, m.ownPage());
    }

    @Test
    void viewerPastTheTopHasABarWithoutJump() {
        Ranking r = FakeCosmetics.ranking(200, 321);
        TopModel m = TopModel.of(r, 0);
        assertEquals(Own.OUTSIDE, m.own());
        assertEquals(-1, m.ownPage());
        assertEquals(25, m.pages());
    }

    @Test
    void noViewerAndNoData() {
        Ranking none = new Ranking(List.of(), null, 0, Instant.EPOCH);
        TopModel empty = TopModel.of(none, 3);
        assertTrue(empty.noData());
        assertEquals(Own.NONE, empty.own());
        assertEquals(Own.NONE, TopModel.of(null, 0).own());
        Ranking two = new Ranking(FakeCosmetics.ranking(2, 1).top(), null, 2, Instant.EPOCH);
        TopModel m = TopModel.of(two, 0);
        assertFalse(m.noData());
        assertEquals(2, m.podium().size());
        assertEquals(List.of(), m.rows());
        assertEquals(Own.NONE, m.own());
    }

    @Test
    void pagesAreClampedAndLimitsHaveNoArrow() {
        Ranking r = FakeCosmetics.ranking(150, 100);
        assertEquals(0, TopModel.of(r, -4).page());
        TopModel last = TopModel.of(r, 9999);
        assertEquals(last.pages() - 1, last.page());
        assertFalse(last.canNext());
        assertTrue(last.canPrev());
        assertFalse(TopModel.of(r, 0).canPrev());
        assertEquals(150, last.rows().get(last.rows().size() - 1).rank());
    }
}
