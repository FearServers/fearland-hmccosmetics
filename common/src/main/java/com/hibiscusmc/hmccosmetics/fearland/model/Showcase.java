package com.hibiscusmc.hmccosmetics.fearland.model;

import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.util.List;

/**
 * The rotating showcase of the Loja. {@code number} is the selection counter (shown as "Seleção 04"); the products
 * are cosmetic ids, at most four. The next selection is never exposed to the GUI.
 */
public record Showcase(long number, @NotNull Instant start, @NotNull Instant end, @NotNull List<String> products) {

    /** 0.0 at {@code start}, 1.0 at {@code end}. */
    public double progress(@NotNull Instant now) {
        long total = end.toEpochMilli() - start.toEpochMilli();
        if (total <= 0) return 1.0;
        return Math.max(0.0, Math.min(1.0, (now.toEpochMilli() - start.toEpochMilli()) / (double) total));
    }
}
