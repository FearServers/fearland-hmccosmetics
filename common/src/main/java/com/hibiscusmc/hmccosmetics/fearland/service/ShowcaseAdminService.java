package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import com.hibiscusmc.hmccosmetics.fearland.model.ShowcaseAdminState;
import com.hibiscusmc.hmccosmetics.fearland.model.ShowcaseMode;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Admin of the rotating Vitrine, shared by every server through one PostgreSQL row. Each server loads the row at
 * start and polls it ({@link #refresh}, called off the main thread every few seconds); the selection used by the GUI
 * and by purchases is {@link #showcase}: the schedule combined with this state ({@link ShowcaseResolver}). Last write
 * wins (the row has a {@code version}); ownership and purchases are never touched.
 *
 * <p>When the store is down the Vitrine falls back to automatic: immediately if the state was never loaded, and once
 * the last successful read is older than {@link #STALE} (a short blip keeps the last known state, so servers do not
 * diverge for a few seconds). Admin commands answer an error while the store is down.
 */
public final class ShowcaseAdminService {

    /** After this long without a successful read the state is not trusted and the Vitrine is automatic. */
    static final Duration STALE = Duration.ofSeconds(60);

    /** The result of an admin operation: the stored state, or an error message (then the state is the last known). */
    public record Outcome(@Nullable String error, @NotNull ShowcaseAdminState state) {
        public boolean ok() {
            return error == null;
        }
    }

    /** What {@code admin status} shows. {@code fallback} = the state is not loaded or too old, the Vitrine is automatic. */
    public record Status(@NotNull ShowcaseAdminState state, boolean fallback, @Nullable String error, @NotNull Showcase showcase) {}

    private record Snapshot(ShowcaseAdminState state, Instant loadedAt) {}

    private final Supplier<CosmeticStore> store;
    private final Executor executor;
    private final Supplier<Instant> clock;
    private final Supplier<ShowcaseSchedule> schedule;
    private final Predicate<String> sellable;
    private final Logger log;
    private final AtomicLong writes = new AtomicLong();
    private volatile Snapshot snapshot;
    private volatile String lastError = "ainda não carregado";

    public ShowcaseAdminService(@NotNull Supplier<CosmeticStore> store, @NotNull Executor executor, @NotNull Supplier<Instant> clock,
                                @NotNull Supplier<ShowcaseSchedule> schedule, @NotNull Predicate<String> sellable, @NotNull Logger log) {
        this.store = store;
        this.executor = executor;
        this.clock = clock;
        this.schedule = schedule;
        this.sellable = sellable;
        this.log = log;
    }

    /** The state in force: the last read, or automatic when it was never read or is stale. */
    public @NotNull ShowcaseAdminState state() {
        Snapshot current = snapshot;
        if (current == null || Duration.between(current.loadedAt(), clock.get()).compareTo(STALE) > 0) return ShowcaseAdminState.AUTOMATIC;
        return current.state();
    }

    /** The effective selection: what the GUI shows and what purchases accept. */
    public @NotNull Showcase showcase(@NotNull Instant now) {
        return ShowcaseResolver.effective(schedule.get(), state(), now, sellable);
    }

    public @NotNull Status status(@NotNull Instant now) {
        Snapshot current = snapshot;
        boolean fallback = current == null || state() == ShowcaseAdminState.AUTOMATIC && current.state() != ShowcaseAdminState.AUTOMATIC;
        ShowcaseAdminState shown = current == null ? ShowcaseAdminState.AUTOMATIC : current.state();
        return new Status(shown, fallback, fallback ? lastError : null, showcase(now));
    }

    /** Reads the row (blocking JDBC: not on the main thread). A failure keeps the last state and is logged when it starts. */
    public void refresh() {
        long mark = writes.get();
        try {
            Optional<ShowcaseAdminState> row = store.get().showcaseAdmin();
            synchronized (this) {
                if (writes.get() != mark) return; // a write of ours landed meanwhile: this read may be older
                snapshot = new Snapshot(row.orElse(ShowcaseAdminState.AUTOMATIC), clock.get());
                if (lastError != null) log.info("Vitrine admin state loaded.");
                lastError = null;
            }
        } catch (RuntimeException e) {
            if (lastError == null) log.log(Level.WARNING, "Vitrine admin state could not be read; keeping the last state (automatic after "
                + STALE.toSeconds() + " s): " + e.getMessage());
            lastError = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }
    }

    // ---- operations

    /** A new automatic selection now, different from the current one when the pool allows. */
    public @NotNull CompletableFuture<Outcome> reroll(@NotNull String by) {
        return write(by, () -> {
            Instant now = clock.get();
            int delta = ShowcaseResolver.rerollDelta(schedule.get(), now, state().salt(), showcase(now).products());
            return new Change(ShowcaseMode.AUTO, List.of(), delta);
        });
    }

    /** Puts {@code id} in slot {@code slot} (1-4) of the current selection and keeps it manual. */
    public @NotNull CompletableFuture<Outcome> force(int slot, @NotNull String id, @NotNull String by) {
        return write(by, () -> {
            ShowcaseResolver.Checked checked = ShowcaseResolver.force(showcase(clock.get()).products(), slot, id, sellable);
            if (!checked.ok()) return Change.rejected(checked.error());
            return new Change(ShowcaseMode.MANUAL, checked.ids(), 0);
        });
    }

    /** Four distinct sellable ids as the manual Vitrine; nothing changes if any is invalid. */
    public @NotNull CompletableFuture<Outcome> set(@NotNull List<String> ids, @NotNull String by) {
        return write(by, () -> {
            ShowcaseResolver.Checked checked = ShowcaseResolver.validateList(ids, sellable);
            if (!checked.ok()) return Change.rejected(checked.error());
            return new Change(ShowcaseMode.MANUAL, checked.ids(), 0);
        });
    }

    /** Back to the schedule (the reroll salt is kept). */
    public @NotNull CompletableFuture<Outcome> automatic(@NotNull String by) {
        return write(by, () -> new Change(ShowcaseMode.AUTO, List.of(), 0));
    }

    private record Change(@Nullable String error, ShowcaseMode mode, List<String> products, int saltDelta) {
        Change(ShowcaseMode mode, List<String> products, int saltDelta) {
            this(null, mode, products, saltDelta);
        }

        static Change rejected(String error) {
            return new Change(error, ShowcaseMode.AUTO, List.of(), 0);
        }
    }

    /** The decision (catalog validation) runs on the caller's thread; only the JDBC write runs on the executor. */
    private @NotNull CompletableFuture<Outcome> write(String by, Supplier<Change> decide) {
        Change change;
        try {
            change = decide.get();
        } catch (RuntimeException e) {
            log.log(Level.WARNING, "Vitrine admin decision failed", e);
            return CompletableFuture.completedFuture(failed("erro inesperado: " + e.getMessage()));
        }
        if (change.error() != null) return CompletableFuture.completedFuture(failed(change.error()));
        Change decided = change;
        return CompletableFuture.supplyAsync(() -> {
            CosmeticStore db = store.get();
            if (!db.available()) return failed("o armazenamento PostgreSQL está indisponível");
            try {
                ShowcaseAdminState saved = db.saveShowcaseAdmin(decided.mode(), decided.products(), decided.saltDelta(), by);
                synchronized (this) {
                    writes.incrementAndGet();
                    snapshot = new Snapshot(saved, clock.get());
                    lastError = null;
                }
                return new Outcome(null, saved);
            } catch (RuntimeException e) {
                log.log(Level.WARNING, "Vitrine admin write failed: " + e.getMessage());
                return failed("falha na base de dados: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
            }
        }, executor).exceptionally(error -> failed("erro inesperado: " + error.getMessage()));
    }

    private Outcome failed(String message) {
        Snapshot current = snapshot;
        return new Outcome(message, current == null ? ShowcaseAdminState.AUTOMATIC : current.state());
    }
}
