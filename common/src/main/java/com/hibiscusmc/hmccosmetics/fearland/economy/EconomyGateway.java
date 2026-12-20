package com.hibiscusmc.hmccosmetics.fearland.economy;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * What FearLand Cosmetics needs from the economy, so the purchase logic does not touch the fearland-api classes
 * (which may be absent on a server) and can be tested with a fake. Blocking: call it off the main thread.
 */
public interface EconomyGateway {

    enum Status {
        SUCCESS,
        INSUFFICIENT_FUNDS,
        /** The economy is missing, refused, the player is not loaded or the call timed out: nothing is known to have moved. */
        UNAVAILABLE,
        /** The call timed out or failed after being sent: the outcome is unknown. */
        UNKNOWN
    }

    /** The balance after the operation (or the current one for {@link #balance}); -1 when unknown. */
    record Result(@NotNull Status status, long balance) {}

    /** True when the currency can be resolved right now. */
    boolean available();

    @NotNull String symbol();

    /** The player's current balance, or -1 if unavailable. */
    long balance(@NotNull UUID player);

    /** Takes {@code amount}; {@code reference} is the audit reference (unique per purchase). */
    @NotNull Result withdraw(@NotNull UUID player, long amount, @NotNull String reference, @NotNull String reason);

    /** Gives {@code amount} back (refund). */
    @NotNull Result deposit(@NotNull UUID player, long amount, @NotNull String reference, @NotNull String reason);
}
