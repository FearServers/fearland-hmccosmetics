package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.economy.EconomyGateway;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.PurchaseResult;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Buying a cosmetic or a preset slot. One purchase per player at a time (the lock is taken when the call is made, so a
 * double click gets {@link PurchaseResult#IN_PROGRESS} without charging twice), ownership checked in the database, the
 * balance checked before and the withdraw status after, then the grant ({@code INSERT ... ON CONFLICT DO NOTHING}).
 * A grant that fails (or finds the row already there) is refunded with the reference {@code <reference>:refund}.
 * Across servers the primary key prevents double ownership; the deterministic reference lets a double charge be
 * found in the economy history.
 */
public final class Purchases {

    private final Supplier<CosmeticStore> store;
    private final EconomyGateway economy;
    private final Logger log;
    private final Ownership ownership;
    private final Runnable purchased;
    private final Set<UUID> busy = ConcurrentHashMap.newKeySet();

    /**
     * @param purchased called after a successful purchase (invalidates the ranking cache)
     */
    public Purchases(@NotNull Supplier<CosmeticStore> store, @NotNull EconomyGateway economy, @NotNull Ownership ownership,
                     @NotNull Logger log, @NotNull Runnable purchased) {
        this.store = store;
        this.economy = economy;
        this.ownership = ownership;
        this.log = log;
        this.purchased = purchased;
    }

    /** Buys {@code entry}; {@code inShowcase} says whether it is in the current Vitrine selection. */
    public @NotNull CompletableFuture<PurchaseResult> buy(@NotNull UUID player, @NotNull CatalogEntry entry, boolean inShowcase, @NotNull Executor executor) {
        String reference = PurchaseResult.reference(player, entry.id());
        return run(player, executor, entry.price(), reference, "cosmetic purchase", s -> {
            if (s.owned(player).contains(entry.id()) || entry.free()) return PurchaseResult.ALREADY_OWNED;
            if (!entry.sold() || (entry.origin() == com.hibiscusmc.hmccosmetics.fearland.model.Origin.VITRINE && !inShowcase)) {
                return PurchaseResult.NOT_FOR_SALE;
            }
            return null;
        }, s -> s.grant(player, entry.id(), "purchase"), () -> ownership.addOwned(player, entry.id()));
    }

    /** Unlocks the paid preset slot (3 or 4) for {@code price} (negative = no price configured, not for sale); the free slots are always unlocked. */
    public @NotNull CompletableFuture<PurchaseResult> unlockPreset(@NotNull UUID player, int slot, long price, @NotNull Executor executor) {
        if (slot < 1 || slot > 4) return CompletableFuture.completedFuture(PurchaseResult.NOT_FOR_SALE);
        if (slot <= 2) return CompletableFuture.completedFuture(PurchaseResult.ALREADY_OWNED);
        if (price < 0) return CompletableFuture.completedFuture(PurchaseResult.NOT_FOR_SALE); // no price configured: not free by omission
        String reference = PurchaseResult.presetReference(player, slot);
        return run(player, executor, price, reference, "cosmetic preset slot", s -> s.unlockedSlots(player).contains(slot) ? PurchaseResult.ALREADY_OWNED : null,
            s -> s.unlockSlot(player, slot), () -> {
                Ownership.Player data = ownership.get(player);
                if (data != null) data.slots.add(slot);
            });
    }

    private interface Check {
        /** An early answer from the database state, or null to go on. */
        @Nullable PurchaseResult apply(CosmeticStore store);
    }

    private interface Grant {
        /** True if the grant was new, false if it was already there. */
        boolean apply(CosmeticStore store);
    }

    private CompletableFuture<PurchaseResult> run(UUID player, Executor executor, long price, String reference, String reason,
                                                  Check check, Grant grant, Runnable granted) {
        if (!busy.add(player)) return CompletableFuture.completedFuture(PurchaseResult.IN_PROGRESS);
        CompletableFuture<PurchaseResult> result = new CompletableFuture<>();
        AtomicBoolean mayHaveCharged = new AtomicBoolean();
        try {
            executor.execute(() -> {
                try {
                    result.complete(charge(player, price, reference, reason, check, grant, granted, mayHaveCharged));
                } catch (Throwable t) {
                    if (mayHaveCharged.get()) {
                        log.log(Level.SEVERE, "Cosmetic purchase " + reference + " failed unexpectedly AFTER the withdraw was sent; the charge may have happened: check the economy history for this reference", t);
                        result.complete(PurchaseResult.UNCERTAIN);
                    } else {
                        log.log(Level.SEVERE, "Cosmetic purchase " + reference + " failed unexpectedly before any charge", t);
                        result.complete(PurchaseResult.FAILED);
                    }
                } finally {
                    busy.remove(player);
                }
            });
        } catch (RuntimeException e) { // executor shut down
            busy.remove(player);
            log.log(Level.SEVERE, "Cosmetic purchase " + reference + " could not be scheduled", e);
            return CompletableFuture.completedFuture(PurchaseResult.FAILED);
        }
        return result;
    }

    private PurchaseResult charge(UUID player, long price, String reference, String reason, Check check, Grant grant, Runnable granted,
                                  AtomicBoolean mayHaveCharged) {
        CosmeticStore db = store.get();
        if (!db.available()) return PurchaseResult.FAILED; // nothing charged: nothing can be recorded
        PurchaseResult early;
        try {
            early = check.apply(db);
        } catch (CosmeticStore.StoreException e) {
            log.log(Level.WARNING, "Purchase " + reference + " refused, the database failed before charging: " + e.getMessage());
            return PurchaseResult.FAILED;
        }
        if (early != null) return early;

        boolean charged = price > 0;
        if (charged) {
            if (!economy.available()) return PurchaseResult.ECONOMY_UNAVAILABLE;
            long balance = economy.balance(player);
            if (balance < 0) return PurchaseResult.ECONOMY_UNAVAILABLE;
            if (balance < price) return PurchaseResult.INSUFFICIENT_FUNDS;
            mayHaveCharged.set(true); // from here on an exception cannot say whether the money moved
            EconomyGateway.Result withdrawn = economy.withdraw(player, price, reference, reason);
            switch (withdrawn.status()) {
                case SUCCESS -> { }
                case INSUFFICIENT_FUNDS -> {
                    return PurchaseResult.INSUFFICIENT_FUNDS;
                }
                case UNAVAILABLE -> {
                    return PurchaseResult.ECONOMY_UNAVAILABLE;
                }
                default -> {
                    log.severe("Cosmetic purchase " + reference + ": the withdraw of " + price + " has an UNKNOWN outcome; check the economy history for this reference. Nothing was granted.");
                    return PurchaseResult.UNCERTAIN;
                }
            }
        }

        boolean added;
        try {
            added = grant.apply(db);
        } catch (RuntimeException e) {
            log.log(Level.SEVERE, "Cosmetic purchase " + reference + ": charged " + price + " but the grant failed (" + e.getMessage() + "); refunding", e);
            return refund(player, price, reference, charged) ? PurchaseResult.FAILED : PurchaseResult.UNCERTAIN;
        }
        if (!added) {
            // Another server granted it between the check and now: the player owns it once, the second charge goes back.
            log.warning("Cosmetic purchase " + reference + ": already granted elsewhere; refunding the charge");
            boolean refunded = refund(player, price, reference, charged);
            afterGrant(reference, granted);
            return refunded ? PurchaseResult.ALREADY_OWNED : PurchaseResult.UNCERTAIN;
        }
        afterGrant(reference, granted);
        afterGrant(reference, purchased);
        return PurchaseResult.SUCCESS;
    }

    /** The cache updates after a committed grant must not turn a done purchase into an error. */
    private void afterGrant(String reference, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            log.log(Level.WARNING, "Cosmetic purchase " + reference + ": the grant is saved but a follow-up step failed", e);
        }
    }

    /** True when nothing is left to refund or the refund went through; false (SEVERE) when the money is still taken. */
    private boolean refund(UUID player, long price, String reference, boolean charged) {
        if (!charged) return true;
        EconomyGateway.Result back = economy.deposit(player, price, reference + ":refund", "cosmetic purchase refund");
        if (back.status() != EconomyGateway.Status.SUCCESS) {
            log.severe("REFUND FAILED for " + reference + ": " + price + " was charged to " + player + " without a grant (or twice); pay it back by hand (reference " + reference + ":refund).");
            return false;
        }
        return true;
    }
}
