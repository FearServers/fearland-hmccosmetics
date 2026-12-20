package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.RankEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore.RankRow;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * The Top: total of unique cosmetics (offline players included) descending, then the earliest moment the total was
 * reached (the latest acquisition), then the UUID, so the order is total and deterministic. The first
 * {@value Ranking#SIZE} are listed; the viewer's real position is given even beyond them.
 */
public final class RankingBuilder {

    static final Comparator<RankRow> ORDER = Comparator.comparingInt(RankRow::total).reversed()
        .thenComparing(RankRow::reachedAt)
        .thenComparing(RankRow::uuid);

    private RankingBuilder() {
    }

    /** The rows in ranking order; kept by the cache so each viewer only costs a scan. */
    public static @NotNull List<RankRow> sorted(@NotNull List<RankRow> rows) {
        List<RankRow> sorted = new ArrayList<>(rows);
        sorted.sort(ORDER);
        return List.copyOf(sorted);
    }

    /** The ranking for {@code viewer} from rows already in {@link #sorted} order. */
    public static @NotNull Ranking build(@NotNull List<RankRow> sorted, @Nullable UUID viewer, @NotNull Instant now) {
        List<RankEntry> top = new ArrayList<>();
        RankEntry mine = null;
        for (int i = 0; i < sorted.size(); i++) {
            RankRow row = sorted.get(i);
            boolean listed = i < Ranking.SIZE;
            boolean isViewer = row.uuid().equals(viewer);
            if (!listed && !isViewer) continue;
            RankEntry entry = new RankEntry(i + 1, row.uuid(), row.name(), row.total());
            if (listed) top.add(entry);
            if (isViewer) mine = entry;
        }
        return new Ranking(List.copyOf(top), mine, sorted.size(), now);
    }
}
