package com.hibiscusmc.hmccosmetics.fearland.store;

import br.fearland.cosmetics.api.CosmeticGrants;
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

    /** What the dialog knows of a player for their head: the ranking name and the last texture seen (both may be absent). */
    record SavedPlayer(@org.jetbrains.annotations.Nullable String name, @org.jetbrains.annotations.Nullable String url, boolean slim) {}

    /** Remembers the texture the player wears now. */
    default void saveSkin(@NotNull UUID player, @NotNull String url, boolean slim) {}

    default @NotNull java.util.Optional<SavedPlayer> savedPlayer(@NotNull UUID player) {
        return java.util.Optional.empty();
    }

    /** False when no PostgreSQL pool is configured: nothing can be read or written. */
    boolean available();

    @NotNull Set<String> owned(@NotNull UUID player);

    /** Inserts the row; true if it was new ({@code ON CONFLICT DO NOTHING}), false if the player already had it. */
    boolean grant(@NotNull UUID player, @NotNull String cosmeticId, @NotNull String source);

    /** What {@code operation} answered before, if it ran. */
    default @NotNull java.util.Optional<CosmeticGrants.Grant> grantResult(@NotNull UUID operation) {
        throw new StoreException("This store cannot grant by operation", null);
    }

    /**
     * Runs {@code operation} once, in one transaction: gives the row (unless the cosmetic is free) and records the
     * answer. An operation that already ran gives its recorded answer and changes nothing.
     */
    default @NotNull CosmeticGrants.Grant grantOnce(@NotNull UUID player, @NotNull String cosmeticId, boolean free, @NotNull UUID operation) {
        throw new StoreException("This store cannot grant by operation", null);
    }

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

    /** The player's effect preferences, or empty when never changed (the defaults). */
    default @NotNull java.util.Optional<com.hibiscusmc.hmccosmetics.fearland.effect.ViewerPrefs.Prefs> settings(@NotNull UUID player) {
        return java.util.Optional.empty();
    }

    default void saveSettings(@NotNull UUID player, @NotNull com.hibiscusmc.hmccosmetics.fearland.effect.ViewerPrefs.Prefs prefs) {
        throw new StoreException("This store has no player settings", null);
    }

    /** The shared admin state of the Vitrine, or empty when nobody ever changed it (automatic). */
    default @NotNull java.util.Optional<com.hibiscusmc.hmccosmetics.fearland.model.ShowcaseAdminState> showcaseAdmin() {
        throw new StoreException("This store has no Vitrine admin state", null);
    }

    /**
     * One atomic write of the Vitrine admin row: mode, manual products, {@code salt = salt + saltDelta}, who, when
     * ({@code now()} of the database) and {@code version = version + 1}; creates the row when absent. Last write wins.
     * Returns the row as stored.
     */
    default @NotNull com.hibiscusmc.hmccosmetics.fearland.model.ShowcaseAdminState saveShowcaseAdmin(
        @NotNull com.hibiscusmc.hmccosmetics.fearland.model.ShowcaseMode mode, @NotNull List<String> products, int saltDelta, @NotNull String changedBy) {
        throw new StoreException("This store has no Vitrine admin state", null);
    }
}
