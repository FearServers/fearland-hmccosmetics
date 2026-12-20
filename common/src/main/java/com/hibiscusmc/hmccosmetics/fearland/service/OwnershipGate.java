package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The seam between HMCCosmetics' own checks and FearLand Cosmetics. {@code CosmeticUser#canEquipCosmetic} asks
 * {@link #check}: for a catalog cosmetic the answer is the full equip rule of the backend (category on here, owned
 * through a row or origin gratis, Ultra for the Ultra tag) and never falls back to the old permission node, so the
 * native paths (/cosmetic apply, equip-random, stored equipment) refuse what the GUI refuses; a player whose ownership
 * is not loaded (store down, load failed) owns nothing but the free cosmetics. {@code null} means the cosmetic is
 * outside the catalog (or the feature is off) and HMCC's own permission check runs as before. {@link #rivals} lets
 * HMCC keep one cosmetic per category (the three accessory slots).
 */
public final class OwnershipGate {

    interface Delegate {
        @Nullable Boolean check(@NotNull UUID player, @NotNull Cosmetic cosmetic);

        @NotNull List<CosmeticSlot> rivals(@NotNull Cosmetic cosmetic);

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

    /** The other slots of the cosmetic's catalog category that must be empty while it is worn; empty outside the catalog. */
    public static @NotNull List<CosmeticSlot> rivals(@NotNull Cosmetic cosmetic) {
        Delegate active = delegate;
        return active == null ? List.of() : active.rivals(cosmetic);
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
