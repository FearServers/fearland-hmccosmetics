package com.hibiscusmc.hmccosmetics.fearland.economy;

import br.fearland.core.Services;
import br.fearland.economy.api.EconomyApi;
import br.fearland.economy.api.currency.Economy;
import br.fearland.economy.api.currency.EconomyType;
import br.fearland.economy.api.operation.AuditContext;
import br.fearland.economy.api.operation.BalanceResult;
import br.fearland.economy.api.operation.EconomyStatus;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * {@link EconomyGateway} on the FearLand economy ({@code Services.find(EconomyApi.class)}, then the configured
 * currency). Resolved on every call so a late-loading or reloaded economy plugin is picked up. Every API class is
 * referenced only here: when fearland-api is absent this class never loads, see {@link EconomyGateways}.
 * A SCOPED currency is accepted but warned about once: ownership is network-wide.
 */
final class FearLandEconomy implements EconomyGateway {

    private static final String SOURCE = "fearland-cosmetics";
    private static final long TIMEOUT_SECONDS = 10;

    private final Supplier<String> currency;
    private final Logger log;
    private volatile String warned = "";

    FearLandEconomy(@NotNull Supplier<String> currency, @NotNull Logger log) {
        this.currency = currency;
        this.log = log;
    }

    private Optional<Economy> resolve() {
        Optional<Economy> economy = Services.find(EconomyApi.class).flatMap(api -> api.find(currency.get()));
        economy.ifPresent(e -> {
            if (e.type() == EconomyType.SCOPED && !e.id().equals(warned)) {
                warned = e.id();
                log.warning("Currency '" + e.id() + "' is SCOPED (one balance per server) but cosmetic ownership is network-wide; use a NETWORK currency such as cash (fearland.yml > economy.currency).");
            }
        });
        return economy;
    }

    @Override
    public boolean available() {
        return resolve().isPresent();
    }

    @Override
    public @NotNull String symbol() {
        return resolve().map(Economy::symbol).orElse("");
    }

    @Override
    public long balance(@NotNull UUID player) {
        BalanceResult result = resolve().map(e -> e.balance(player)).orElse(null);
        return result != null && result.status() == EconomyStatus.SUCCESS ? result.balance() : -1;
    }

    @Override
    public @NotNull Result withdraw(@NotNull UUID player, long amount, @NotNull String reference, @NotNull String reason) {
        return run(player, amount, reference, reason, true);
    }

    @Override
    public @NotNull Result deposit(@NotNull UUID player, long amount, @NotNull String reference, @NotNull String reason) {
        return run(player, amount, reference, reason, false);
    }

    private Result run(UUID player, long amount, String reference, String reason, boolean withdraw) {
        Optional<Economy> economy = resolve();
        if (economy.isEmpty()) return new Result(Status.UNAVAILABLE, -1);
        AuditContext audit = new AuditContext(SOURCE, reason, reference, player);
        CompletionStage<BalanceResult> stage;
        try {
            stage = withdraw ? economy.get().withdraw(player, amount, audit) : economy.get().deposit(player, amount, audit);
        } catch (RuntimeException e) {
            return new Result(Status.UNAVAILABLE, -1);
        }
        try {
            BalanceResult result = stage.toCompletableFuture().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return new Result(switch (result.status()) {
                case SUCCESS -> Status.SUCCESS;
                case INSUFFICIENT_FUNDS -> Status.INSUFFICIENT_FUNDS;
                case UNAVAILABLE -> Status.UNKNOWN; // may still commit in DB; never treat as definitely refused
                default -> Status.UNAVAILABLE; // refused before moving balance (invalid amount, not loaded, max exceeded, transfers disabled)
            }, result.balance());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(Status.UNKNOWN, -1);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            return new Result(Status.UNKNOWN, -1);
        }
    }
}
