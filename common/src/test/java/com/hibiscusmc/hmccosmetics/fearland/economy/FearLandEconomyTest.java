package com.hibiscusmc.hmccosmetics.fearland.economy;

import br.fearland.core.Services;
import br.fearland.core.rarity.Rarity;
import br.fearland.economy.api.EconomyApi;
import br.fearland.economy.api.currency.Economy;
import br.fearland.economy.api.currency.EconomyType;
import br.fearland.economy.api.history.HistoryResult;
import br.fearland.economy.api.operation.AuditContext;
import br.fearland.economy.api.operation.BalanceResult;
import br.fearland.economy.api.operation.EconomyStatus;
import br.fearland.economy.api.operation.TransferResult;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.PurchaseResult;
import com.hibiscusmc.hmccosmetics.fearland.service.Ownership;
import com.hibiscusmc.hmccosmetics.fearland.service.Purchases;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FearLandEconomyTest {

    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final CatalogEntry HAT = new CatalogEntry("hat", Category.CHAPEU, "Chapéu", Rarity.RARA, 500, Origin.LOJA, "");

    private EconomyStatus withdrawStatus = EconomyStatus.SUCCESS;
    private EconomyStatus depositStatus = EconomyStatus.SUCCESS;
    private long balance = 1000;
    private FearLandEconomy gateway;

    @BeforeEach
    void setUp() {
        Services.unregister(EconomyApi.class);
        Economy fakeEconomy = new Economy() {
            @Override public @NotNull String id() { return "cash"; }
            @Override public @NotNull String displayName() { return "Cash"; }
            @Override public @NotNull String symbol() { return "C$"; }
            @Override public @NotNull EconomyType type() { return EconomyType.NETWORK; }
            @Override public @NotNull BalanceResult balance(@NotNull UUID playerId) {
                return BalanceResult.success(balance);
            }
            @Override public @NotNull CompletionStage<BalanceResult> deposit(@NotNull UUID playerId, long amount, @NotNull AuditContext context) {
                return CompletableFuture.completedFuture(depositStatus == EconomyStatus.SUCCESS
                        ? BalanceResult.success(balance + amount, balance)
                        : BalanceResult.failed(depositStatus));
            }
            @Override public @NotNull CompletionStage<BalanceResult> withdraw(@NotNull UUID playerId, long amount, @NotNull AuditContext context) {
                return CompletableFuture.completedFuture(withdrawStatus == EconomyStatus.SUCCESS
                        ? BalanceResult.success(balance - amount, balance)
                        : BalanceResult.failed(withdrawStatus));
            }
            @Override public @NotNull CompletionStage<BalanceResult> setBalance(@NotNull UUID playerId, long bal, @NotNull AuditContext context) {
                return CompletableFuture.completedFuture(BalanceResult.failed(EconomyStatus.UNAVAILABLE));
            }
            @Override public @NotNull CompletionStage<TransferResult> transfer(@NotNull UUID src, @NotNull UUID dst, long amount, @NotNull AuditContext context) {
                return CompletableFuture.completedFuture(TransferResult.failed(EconomyStatus.UNAVAILABLE));
            }
            @Override public @NotNull CompletionStage<HistoryResult> history(@NotNull UUID playerId, int page, int pageSize) {
                return CompletableFuture.completedFuture(HistoryResult.failed(EconomyStatus.UNAVAILABLE));
            }
        };
        Services.register(EconomyApi.class, new EconomyApi() {
            @Override public @NotNull Optional<Economy> find(@NotNull String id) {
                return "cash".equals(id) ? Optional.of(fakeEconomy) : Optional.empty();
            }
            @Override public @NotNull Collection<Economy> all() {
                return List.of(fakeEconomy);
            }
        });
        gateway = new FearLandEconomy(() -> "cash", Logger.getAnonymousLogger());
    }

    @AfterEach
    void tearDown() {
        Services.unregister(EconomyApi.class);
    }

    @Test
    void unavailableWithdrawIsUnknownAndPurchaseIsUncertain() {
        withdrawStatus = EconomyStatus.UNAVAILABLE;
        EconomyGateway.Result res = gateway.withdraw(PLAYER, 500, "cosm:test", "test");
        assertEquals(EconomyGateway.Status.UNKNOWN, res.status());

        Set<String> owned = new HashSet<>();
        CosmeticStore store = new CosmeticStore() {
            @Override public boolean available() { return true; }
            @Override public @NotNull Set<String> owned(@NotNull UUID p) { return new HashSet<>(owned); }
            @Override public boolean grant(@NotNull UUID p, @NotNull String id, @NotNull String source) { return owned.add(id); }
            @Override public int grantAll(@NotNull UUID p, @NotNull Collection<String> ids, @NotNull String source) { return 0; }
            @Override public void touch(@NotNull UUID p, @NotNull String name) { }
            @Override public @NotNull Map<Integer, List<String>> presets(@NotNull UUID p) { return Map.of(); }
            @Override public void savePreset(@NotNull UUID p, int slot, @NotNull List<String> ids) { }
            @Override public @NotNull Set<Integer> unlockedSlots(@NotNull UUID p) { return Set.of(); }
            @Override public boolean unlockSlot(@NotNull UUID p, int slot) { return false; }
        };
        Ownership ownership = new Ownership();
        ownership.put(PLAYER, new Ownership.Player(Set.of(), Map.of(), Set.of()));
        Purchases purchases = new Purchases(() -> store, gateway, ownership, Logger.getAnonymousLogger(), () -> { });

        PurchaseResult outcome = purchases.buy(PLAYER, HAT, false, Runnable::run).join();
        assertEquals(PurchaseResult.UNCERTAIN, outcome);
        assertTrue(owned.isEmpty());
    }

    @Test
    void unavailableDepositIsUnknown() {
        depositStatus = EconomyStatus.UNAVAILABLE;
        assertEquals(EconomyGateway.Status.UNKNOWN, gateway.deposit(PLAYER, 500, "cosm:refund", "refund").status());
    }

    @Test
    void definitiveRefusalsMapToUnavailable() {
        for (EconomyStatus refusal : List.of(
                EconomyStatus.INVALID_AMOUNT,
                EconomyStatus.PLAYER_NOT_LOADED,
                EconomyStatus.MAXIMUM_BALANCE_EXCEEDED,
                EconomyStatus.TRANSFERS_DISABLED)) {
            withdrawStatus = refusal;
            assertEquals(EconomyGateway.Status.UNAVAILABLE, gateway.withdraw(PLAYER, 500, "cosm:ref", "test").status(),
                    "Expected UNAVAILABLE for " + refusal);
        }
    }

    @Test
    void successAndInsufficientFundsPreserveStatus() {
        withdrawStatus = EconomyStatus.SUCCESS;
        EconomyGateway.Result ok = gateway.withdraw(PLAYER, 500, "cosm:ok", "test");
        assertEquals(EconomyGateway.Status.SUCCESS, ok.status());
        assertEquals(500, ok.balance());

        withdrawStatus = EconomyStatus.INSUFFICIENT_FUNDS;
        assertEquals(EconomyGateway.Status.INSUFFICIENT_FUNDS, gateway.withdraw(PLAYER, 500, "cosm:low", "test").status());
    }
}
