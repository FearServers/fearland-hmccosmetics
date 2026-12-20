package com.hibiscusmc.hmccosmetics.fearland.model;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** The outcome of buying a cosmetic or a preset slot. The backend decides; the GUI only shows it. */
public enum PurchaseResult {
    SUCCESS,
    ALREADY_OWNED,
    INSUFFICIENT_FUNDS,
    NOT_FOR_SALE,
    /** Another purchase of the same player is still running (double click, two servers). */
    IN_PROGRESS,
    /** The economy refused or is unavailable; nothing was charged. */
    ECONOMY_UNAVAILABLE,
    /** Certainly not charged (or charged and refunded): the store was down, the grant failed and the refund went through. Logged. */
    FAILED,
    /**
     * The charge may have happened and could not be settled (withdraw with an unknown outcome, grant failed and the
     * refund failed, unexpected error after the withdraw). Logged as SEVERE with {@link #reference}; the player must
     * not retry and the team checks the economy history for that reference.
     */
    UNCERTAIN;

    /** The audit reference of the purchase of a cosmetic (also what the player quotes to the team). */
    public static @NotNull String reference(@NotNull UUID player, @NotNull String cosmeticId) {
        return "cosm:" + player + ":" + cosmeticId;
    }

    /** The audit reference of the unlock of a preset slot. */
    public static @NotNull String presetReference(@NotNull UUID player, int slot) {
        return "cosm-preset:" + player + ":" + slot;
    }
}
