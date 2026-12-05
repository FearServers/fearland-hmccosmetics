package com.hibiscusmc.hmccosmetics.fearland.model;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * The Top: at most {@code 150} entries ordered by total desc, then the earliest moment the total was reached, then
 * the UUID (deterministic ties). {@code viewer} is the viewer's real position, even past 150; null when the viewer
 * has no unlocked cosmetic.
 */
public record Ranking(@NotNull List<RankEntry> top, @Nullable RankEntry viewer, int ranked, @NotNull Instant computedAt) {

    public static final int SIZE = 150;
    public static final int PODIUM = 3;
    /** Inside this many the "A tua posição" bar is not shown. */
    public static final int NO_BAR_WITHIN = 10;

    public boolean showViewerBar() {
        return viewer != null && viewer.rank() > NO_BAR_WITHIN;
    }
}
