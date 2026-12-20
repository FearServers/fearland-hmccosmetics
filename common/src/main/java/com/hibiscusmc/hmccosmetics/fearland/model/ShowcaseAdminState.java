package com.hibiscusmc.hmccosmetics.fearland.model;

import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.util.List;

/**
 * The shared admin state of the Vitrine (one row in PostgreSQL, read by every server): the mode, the manual products,
 * the reroll {@code salt} added to the schedule seed, who changed it and when, and the row {@code version}.
 */
public record ShowcaseAdminState(@NotNull ShowcaseMode mode, @NotNull List<String> products, int salt,
                                 @NotNull String changedBy, @NotNull Instant changedAt, long version) {

    /** No row: automatic, no reroll. */
    public static final ShowcaseAdminState AUTOMATIC = new ShowcaseAdminState(ShowcaseMode.AUTO, List.of(), 0, "", Instant.EPOCH, 0);

    public boolean manual() {
        return mode == ShowcaseMode.MANUAL;
    }
}
