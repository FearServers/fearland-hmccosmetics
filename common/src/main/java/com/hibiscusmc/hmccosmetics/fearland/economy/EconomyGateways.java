package com.hibiscusmc.hmccosmetics.fearland.economy;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** Builds the FearLand economy gateway, or a permanently unavailable one when fearland-api is not on the server. */
public final class EconomyGateways {

    private EconomyGateways() {
    }

    public static @NotNull EconomyGateway fearland(@NotNull Supplier<String> currency, @NotNull Logger log) {
        try {
            Class.forName("br.fearland.economy.api.EconomyApi", false, EconomyGateways.class.getClassLoader());
            return new Guarded(new FearLandEconomy(currency, log));
        } catch (ClassNotFoundException | LinkageError e) {
            log.warning("fearland-api is not loaded: purchases are unavailable (ECONOMY_UNAVAILABLE).");
            return new Guarded(null);
        }
    }

    /** Turns a linkage problem at call time (API unloaded, wrong version) into "unavailable" instead of a crash. */
    private record Guarded(EconomyGateway delegate) implements EconomyGateway {

        @Override
        public boolean available() {
            try {
                return delegate != null && delegate.available();
            } catch (RuntimeException | LinkageError e) {
                return false;
            }
        }

        @Override
        public @NotNull String symbol() {
            try {
                return delegate == null ? "" : delegate.symbol();
            } catch (RuntimeException | LinkageError e) {
                return "";
            }
        }

        @Override
        public long balance(@NotNull UUID player) {
            try {
                return delegate == null ? -1 : delegate.balance(player);
            } catch (RuntimeException | LinkageError e) {
                return -1;
            }
        }

        @Override
        public @NotNull Result withdraw(@NotNull UUID player, long amount, @NotNull String reference, @NotNull String reason) {
            try {
                return delegate == null ? new Result(Status.UNAVAILABLE, -1) : delegate.withdraw(player, amount, reference, reason);
            } catch (RuntimeException | LinkageError e) {
                return new Result(Status.UNAVAILABLE, -1);
            }
        }

        @Override
        public @NotNull Result deposit(@NotNull UUID player, long amount, @NotNull String reference, @NotNull String reason) {
            try {
                return delegate == null ? new Result(Status.UNAVAILABLE, -1) : delegate.deposit(player, amount, reference, reason);
            } catch (RuntimeException | LinkageError e) {
                return new Result(Status.UNKNOWN, -1); // a refund that cannot run must be treated as failed, loudly
            }
        }
    }
}
