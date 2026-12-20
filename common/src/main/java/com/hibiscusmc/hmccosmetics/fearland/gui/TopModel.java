package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.model.RankEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What the Top shows of a ranking (CDR-11): the podium (ranks 1 to 3), one page of the list from rank 4, and the
 * viewer's own bar, which is always there: with the place and total, outside the Top 150, or without a position.
 * The algorithm, the tie-break and the limit are the ranking's; this only cuts it into pages.
 */
record TopModel(@NotNull List<RankEntry> podium, @NotNull List<RankEntry> rows, int page, int pages, int highlight,
                @NotNull Own own, int ownPage, boolean noData) {

    /** Rows of the list per page (the list zone holds six rows of 9 px). */
    static final int ROWS = 6;

    /** The viewer's bar: ranked inside the list or the podium, ranked past the Top 150, or no position at all. */
    enum Own { RANKED, OUTSIDE, NONE }

    static @NotNull TopModel of(@Nullable Ranking ranking, int requestedPage) {
        if (ranking == null || ranking.top().isEmpty()) {
            RankEntry v = ranking == null ? null : ranking.viewer();
            return new TopModel(List.of(), List.of(), 0, 1, -1, v == null ? Own.NONE : Own.OUTSIDE, -1, true);
        }
        List<RankEntry> top = ranking.top();
        List<RankEntry> podium = top.subList(0, Math.min(Ranking.PODIUM, top.size()));
        List<RankEntry> list = top.size() <= Ranking.PODIUM ? List.of() : top.subList(Ranking.PODIUM, top.size());
        int pages = Math.max(1, (list.size() + ROWS - 1) / ROWS);
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        List<RankEntry> rows = list.subList(Math.min(page * ROWS, list.size()), Math.min(page * ROWS + ROWS, list.size()));
        RankEntry viewer = ranking.viewer();
        int highlight = -1;
        if (viewer != null) {
            for (int i = 0; i < rows.size(); i++) if (rows.get(i).player().equals(viewer.player())) highlight = i;
        }
        Own own = viewer == null ? Own.NONE : viewer.rank() > Ranking.SIZE ? Own.OUTSIDE : Own.RANKED;
        return new TopModel(podium, rows, page, pages, highlight, own, ownPage(ranking), false);
    }

    /** The list page that holds the viewer, or -1 when they are on the podium, past the Top 150 or unranked. */
    static int ownPage(@NotNull Ranking ranking) {
        RankEntry viewer = ranking.viewer();
        if (viewer == null || viewer.rank() <= Ranking.PODIUM || viewer.rank() > Math.min(Ranking.SIZE, ranking.top().size())) {
            return -1;
        }
        return (viewer.rank() - Ranking.PODIUM - 1) / ROWS;
    }

    boolean canPrev() {
        return page > 0;
    }

    boolean canNext() {
        return page < pages - 1;
    }
}
