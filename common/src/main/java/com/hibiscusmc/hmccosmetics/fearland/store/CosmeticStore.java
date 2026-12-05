package com.hibiscusmc.hmccosmetics.fearland.store;

import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Persistence of ownership, presets, preset slots and player names. Every method blocks on JDBC: call it off the main
 * thread. A failure is a {@link StoreException} (never an empty answer), so a failed read is never mistaken for
 * "owns nothing".
 */
public interface CosmeticStore {

    /** One player's aggregate for the ranking. */
    record RankRow(@NotNull UUID uuid, @NotNull String name, int total, @NotNull Instant reachedAt) {}

    /** Thrown when the database fails. */
    final class StoreException extends RuntimeException {
        public StoreException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** False when no PostgreSQL pool is configured: nothing can be read or written. */
    boolean available();

    @NotNull Set<String> owned(@NotNull UUID player);

    /** Inserts the row; true if it was new ({@code ON CONFLICT DO NOTHING}), false if the player already had it. */
    boolean grant(@NotNull UUID player, @NotNull String cosmeticId, @NotNull String source);

    /** Inserts the missing rows (source {@code legacy} for the migration); returns how many were new. */
    int grantAll(@NotNull UUID player, @NotNull Collection<String> cosmeticIds, @NotNull String source);

    /** Remembers the player's name for the ranking. */
    void touch(@NotNull UUID player, @NotNull String name);

    /** Saved presets by slot (1..4); the lists keep the saved order. */
    @NotNull Map<Integer, List<String>> presets(@NotNull UUID player);

    void savePreset(@NotNull UUID player, int slot, @NotNull List<String> cosmeticIds);

    /** Paid preset slots the player has unlocked. */
    @NotNull Set<Integer> unlockedSlots(@NotNull UUID player);

    /** True if the slot was newly unlocked. */
    boolean unlockSlot(@NotNull UUID player, int slot);

    /**
     * One row per player with at least one owned row of {@code catalogIds} (real rows only: free cosmetics without a
     * row and ids no longer in the catalog do not count), unordered.
     */
    @NotNull List<RankRow> totals(@NotNull java.util.Collection<String> catalogIds);
}
