package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.model.RankEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * What the Top shows of a ranking: the podium (ranks 1 to 3), a window of the list from rank 4, and whether the
 * viewer's bar is drawn. The window has 7 rows, or 6 when the "A tua posição" bar takes the last row's place.
 */
record TopView(@NotNull List<RankEntry> podium, @NotNull List<RankEntry> rows, int start, int rowCount, int listSize,
               boolean bar, int highlight) {

    static final int ROWS = 7;
    static final int ROWS_WITH_BAR = 6;

    static int rowCount(@NotNull Ranking ranking) {
        return ranking.showViewerBar() ? ROWS_WITH_BAR : ROWS;
    }

    /** The list is everything after the podium. */
    private static @NotNull List<RankEntry> list(@NotNull Ranking ranking) {
        List<RankEntry> top = ranking.top();
        return top.size() <= Ranking.PODIUM ? List.of() : top.subList(Ranking.PODIUM, top.size());
    }

    static int maxStart(@NotNull Ranking ranking) {
        return Math.max(0, list(ranking).size() - rowCount(ranking));
    }

    /** The first row of the window that puts the viewer in the middle, with neighbors above and below. */
    static int centerStart(@NotNull Ranking ranking) {
        RankEntry viewer = ranking.viewer();
        if (viewer == null) return 0;
        int index = viewer.rank() - Ranking.PODIUM - 1;
        return Math.max(0, Math.min(maxStart(ranking), index - rowCount(ranking) / 2));
    }

    static @NotNull TopView of(@NotNull Ranking ranking, int requestedStart) {
        List<RankEntry> top = ranking.top();
        List<RankEntry> podium = top.subList(0, Math.min(Ranking.PODIUM, top.size()));
        List<RankEntry> list = list(ranking);
        int rowCount = rowCount(ranking);
        int start = Math.max(0, Math.min(requestedStart, maxStart(ranking)));
        List<RankEntry> rows = list.subList(Math.min(start, list.size()), Math.min(start + rowCount, list.size()));
        int highlight = -1;
        RankEntry viewer = ranking.viewer();
        if (viewer != null) {
            for (int i = 0; i < rows.size(); i++) if (rows.get(i).player().equals(viewer.player())) highlight = i;
        }
        return new TopView(podium, rows, start, rowCount, list.size(), ranking.showViewerBar(), highlight);
    }

    boolean canUp() {
        return start > 0;
    }

    boolean canDown() {
        return start + rowCount < listSize;
    }
}
