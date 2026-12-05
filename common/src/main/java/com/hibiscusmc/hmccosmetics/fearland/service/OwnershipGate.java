package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The seam between HMCCosmetics' own permission checks and FearLand ownership. {@code CosmeticUser#canEquipCosmetic}
 * asks {@link #check}: when FearLand Cosmetics governs the cosmetic the answer is "owned" (a row, or origin gratis)
 * instead of the old permission node (which is only used once, as the migration source). {@code null} means "not
 * governed here", so the permission check runs as before (store off, player not loaded, cosmetic outside the catalog).
 */
public final class OwnershipGate {

    interface Delegate {
        @Nullable Boolean check(@NotNull UUID player, @NotNull Cosmetic cosmetic);

        @NotNull CompletableFuture<Void> prepare(@NotNull Player player);
    }

    private static volatile Delegate delegate;

    private OwnershipGate() {
    }

    static void set(@Nullable Delegate value) {
        delegate = value;
    }

    public static @Nullable Boolean check(@NotNull UUID player, @NotNull Cosmetic cosmetic) {
        Delegate active = delegate;
        return active == null ? null : active.check(player, cosmetic);
    }

    /**
     * Loads the player's ownership (and registers their legacy permissions as owned) before HMCC applies the stored
     * equipment. Call on the main thread when the player joins; completes normally even when the database fails.
     */
    public static @NotNull CompletableFuture<Void> prepare(@NotNull Player player) {
        Delegate active = delegate;
        return active == null ? CompletableFuture.completedFuture(null) : active.prepare(player);
    }
}
