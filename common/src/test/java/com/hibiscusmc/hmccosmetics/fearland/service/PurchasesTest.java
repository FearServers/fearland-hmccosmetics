package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.economy.EconomyGateway;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.PurchaseResult;
import com.hibiscusmc.hmccosmetics.fearland.model.Rarity;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PurchasesTest {

    static final class FakeStore implements CosmeticStore {
        final Map<UUID, Set<String>> owned = new HashMap<>();
        final Map<UUID, Set<Integer>> slots = new HashMap<>();
        boolean available = true;
        boolean failGrant;
        boolean preGranted; // another server grants between the check and the insert

        @Override public boolean available() { return available; }
        @Override public synchronized @NotNull Set<String> owned(@NotNull UUID p) { return new HashSet<>(owned.getOrDefault(p, Set.of())); }
        @Override public synchronized boolean grant(@NotNull UUID p, @NotNull String id, @NotNull String source) {
            if (failGrant) throw new StoreException("boom", null);
            if (preGranted) { owned.computeIfAbsent(p, k -> new HashSet<>()).add(id); return false; }
            return owned.computeIfAbsent(p, k -> new HashSet<>()).add(id);
        }
        @Override public int grantAll(@NotNull UUID p, @NotNull Collection<String> ids, @NotNull String source) { return 0; }
        @Override public void touch(@NotNull UUID p, @NotNull String name) { }
        @Override public @NotNull Map<Integer, List<String>> presets(@NotNull UUID p) { return Map.of(); }
        @Override public void savePreset(@NotNull UUID p, int slot, @NotNull List<String> ids) { }
        @Override public synchronized @NotNull Set<Integer> unlockedSlots(@NotNull UUID p) { return new HashSet<>(slots.getOrDefault(p, Set.of())); }
        @Override public synchronized boolean unlockSlot(@NotNull UUID p, int slot) {
            if (failGrant) throw new StoreException("boom", null);
            return slots.computeIfAbsent(p, k -> new HashSet<>()).add(slot);
        }
        @Override public @NotNull List<RankRow> totals(@NotNull Collection<String> ids) { return List.of(); }
    }

    static class FakeEconomy implements EconomyGateway {
        long balance;
        boolean available = true;
        Status withdrawStatus = Status.SUCCESS;
        Status depositStatus = Status.SUCCESS;
        boolean throwOnWithdraw;
        final List<String> withdraws = new ArrayList<>();
        final List<String> deposits = new ArrayList<>();

        @Override public boolean available() { return available; }
        @Override public @NotNull String symbol() { return "✦"; }
        @Override public synchronized long balance(@NotNull UUID p) { return available ? balance : -1; }
        @Override public synchronized @NotNull Result withdraw(@NotNull UUID p, long amount, @NotNull String ref, @NotNull String reason) {
            if (throwOnWithdraw) throw new IllegalStateException("boom");
            if (withdrawStatus != Status.SUCCESS) return new Result(withdrawStatus, -1);
            if (balance < amount) return new Result(Status.INSUFFICIENT_FUNDS, balance);
            balance -= amount;
            withdraws.add(ref);
            return new Result(Status.SUCCESS, balance);
        }
        @Override public synchronized @NotNull Result deposit(@NotNull UUID p, long amount, @NotNull String ref, @NotNull String reason) {
            if (depositStatus != Status.SUCCESS) return new Result(depositStatus, -1);
            balance += amount;
            deposits.add(ref);
            return new Result(Status.SUCCESS, balance);
        }
    }

    final UUID player = UUID.fromString("00000000-0000-0000-0000-000000000001");
    final CatalogEntry hat = new CatalogEntry("hat", Category.ACESSORIOS, "Chapéu", Rarity.RARA, 500, Origin.LOJA, "");
    FakeStore store;
    FakeEconomy economy;
    Ownership ownership;
    AtomicInteger purchases;
    Purchases buyer;

    @BeforeEach
    void setUp() {
        store = new FakeStore();
        economy = new FakeEconomy();
        economy.balance = 1000;
        ownership = new Ownership();
        ownership.put(player, new Ownership.Player(Set.of(), Map.of(), Set.of()));
        purchases = new AtomicInteger();
        buyer = new Purchases(() -> store, economy, ownership, Logger.getAnonymousLogger(), purchases::incrementAndGet);
    }

    PurchaseResult buy(CatalogEntry entry, boolean inShowcase) {
        return buyer.buy(player, entry, inShowcase, Runnable::run).join();
    }

    @Test
    void successChargesOnceAndGrants() {
        assertEquals(PurchaseResult.SUCCESS, buy(hat, false));
        assertEquals(500, economy.balance);
        assertEquals(List.of("cosm:" + player + ":hat"), economy.withdraws);
        assertTrue(store.owned(player).contains("hat"));
        assertTrue(ownership.owns(player, hat));
        assertEquals(1, purchases.get());
    }

    @Test
    void insufficientFundsChargesNothing() {
        economy.balance = 499;
        assertEquals(PurchaseResult.INSUFFICIENT_FUNDS, buy(hat, false));
        assertEquals(499, economy.balance);
        assertTrue(store.owned(player).isEmpty());
    }

    @Test
    void withdrawRefusalIsReportedAndNothingGranted() {
        economy.withdrawStatus = EconomyGateway.Status.INSUFFICIENT_FUNDS;
        assertEquals(PurchaseResult.INSUFFICIENT_FUNDS, buy(hat, false));
        assertTrue(store.owned(player).isEmpty());
        economy.withdrawStatus = EconomyGateway.Status.UNKNOWN;
        assertEquals(PurchaseResult.UNCERTAIN, buy(hat, false)); // the charge may have happened
        assertTrue(store.owned(player).isEmpty());
    }

    @Test
    void withdrawThatThrowsIsUncertainNotFailed() {
        economy.throwOnWithdraw = true;
        assertEquals(PurchaseResult.UNCERTAIN, buy(hat, false));
        assertTrue(store.owned(player).isEmpty());
    }

    @Test
    void grantFailureWithFailedRefundIsUncertain() {
        store.failGrant = true;
        economy.depositStatus = EconomyGateway.Status.UNKNOWN;
        assertEquals(PurchaseResult.UNCERTAIN, buy(hat, false));
        assertEquals(500, economy.balance);
    }

    @Test
    void duplicateGrantWithFailedRefundIsUncertain() {
        store.preGranted = true;
        economy.depositStatus = EconomyGateway.Status.UNAVAILABLE;
        assertEquals(PurchaseResult.UNCERTAIN, buy(hat, false));
    }

    @Test
    void callbackFailureAfterTheGrantStillSucceeds() {
        Purchases noisy = new Purchases(() -> store, economy, ownership, Logger.getAnonymousLogger(), () -> { throw new IllegalStateException("x"); });
        assertEquals(PurchaseResult.SUCCESS, noisy.buy(player, hat, false, Runnable::run).join());
        assertTrue(store.owned(player).contains("hat"));
    }

    @Test
    void referencesAreStable() {
        assertEquals("cosm:" + player + ":hat", PurchaseResult.reference(player, "hat"));
        assertEquals("cosm-preset:" + player + ":3", PurchaseResult.presetReference(player, 3));
    }

    @Test
    void alreadyOwnedIsNotChargedAgain() {
        assertEquals(PurchaseResult.SUCCESS, buy(hat, false));
        assertEquals(PurchaseResult.ALREADY_OWNED, buy(hat, false));
        assertEquals(500, economy.balance);
        assertEquals(1, economy.withdraws.size());
    }

    @Test
    void freeAndEventCosmeticsAreNotForSale() {
        CatalogEntry free = new CatalogEntry("f", Category.AURAS, "F", Rarity.COMUM, 0, Origin.GRATIS, "");
        CatalogEntry event = new CatalogEntry("e", Category.AURAS, "E", Rarity.COMUM, 0, Origin.EVENTO, "");
        assertEquals(PurchaseResult.ALREADY_OWNED, buy(free, false));
        assertEquals(PurchaseResult.NOT_FOR_SALE, buy(event, false));
        assertEquals(1000, economy.balance);
    }

    @Test
    void showcaseProductOutsideTheCurrentSelectionIsNotForSale() {
        CatalogEntry shop = new CatalogEntry("v", Category.AURAS, "V", Rarity.EPICA, 800, Origin.VITRINE, "");
        assertEquals(PurchaseResult.NOT_FOR_SALE, buy(shop, false));
        assertEquals(1000, economy.balance);
        assertEquals(PurchaseResult.SUCCESS, buy(shop, true));
        assertEquals(200, economy.balance);
    }

    @Test
    void doubleClickChargesOnce() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch inside = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        FakeEconomy slow = new FakeEconomy() {
            @Override public long balance(@NotNull UUID p) {
                inside.countDown();
                try { release.await(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
                return super.balance(p);
            }
        };
        slow.balance = 1000;
        Purchases slowBuyer = new Purchases(() -> store, slow, ownership, Logger.getAnonymousLogger(), () -> { });
        try {
            CompletableFuture<PurchaseResult> first = slowBuyer.buy(player, hat, false, pool);
            assertTrue(inside.await(5, TimeUnit.SECONDS));
            PurchaseResult second = slowBuyer.buy(player, hat, false, pool).join();
            assertEquals(PurchaseResult.IN_PROGRESS, second);
            release.countDown();
            assertEquals(PurchaseResult.SUCCESS, first.join());
            assertEquals(1, slow.withdraws.size());
            assertEquals(500, slow.balance);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void grantFailureRefundsAndReportsFailed() {
        store.failGrant = true;
        assertEquals(PurchaseResult.FAILED, buy(hat, false));
        assertEquals(1000, economy.balance);
        assertEquals(List.of("cosm:" + player + ":hat:refund"), economy.deposits);
        assertFalse(ownership.owns(player, hat));
        assertEquals(0, purchases.get());
    }

    @Test
    void grantedElsewhereMeanwhileRefundsTheSecondCharge() {
        store.preGranted = true;
        assertEquals(PurchaseResult.ALREADY_OWNED, buy(hat, false));
        assertEquals(1000, economy.balance);
        assertTrue(ownership.owns(player, hat));
    }

    @Test
    void noEconomyMeansNoChargeAndNoGrant() {
        economy.available = false;
        assertEquals(PurchaseResult.ECONOMY_UNAVAILABLE, buy(hat, false));
        assertTrue(store.owned(player).isEmpty());
        assertTrue(economy.withdraws.isEmpty());
    }

    @Test
    void noStoreMeansFailedWithoutCharging() {
        store.available = false;
        assertEquals(PurchaseResult.FAILED, buy(hat, false));
        assertEquals(1000, economy.balance);
    }

    @Test
    void presetSlotUnlockChargesOnceAndFreeSlotsNeverDo() {
        assertEquals(PurchaseResult.ALREADY_OWNED, buyer.unlockPreset(player, 2, 2500, Runnable::run).join());
        economy.balance = 3000;
        assertEquals(PurchaseResult.SUCCESS, buyer.unlockPreset(player, 3, 2500, Runnable::run).join());
        assertEquals(500, economy.balance);
        assertEquals(List.of("cosm-preset:" + player + ":3"), economy.withdraws);
        assertEquals(PurchaseResult.ALREADY_OWNED, buyer.unlockPreset(player, 3, 2500, Runnable::run).join());
        assertEquals(PurchaseResult.INSUFFICIENT_FUNDS, buyer.unlockPreset(player, 4, 5000, Runnable::run).join());
        assertTrue(ownership.slotUnlocked(player, 3));
        assertFalse(ownership.slotUnlocked(player, 4));
    }

    @Test
    void presetSlotWithoutPriceIsNotForSaleAndNeverFree() {
        economy.balance = 3000;
        assertEquals(PurchaseResult.NOT_FOR_SALE, buyer.unlockPreset(player, 3, -1, Runnable::run).join());
        assertEquals(3000, economy.balance);
        assertFalse(ownership.slotUnlocked(player, 3));
        assertEquals(PurchaseResult.SUCCESS, buyer.unlockPreset(player, 4, 0, Runnable::run).join()); // an explicit 0 is a free unlock
    }

    @SuppressWarnings("unused")
    private static Instant unused() { return Instant.EPOCH; }
}
