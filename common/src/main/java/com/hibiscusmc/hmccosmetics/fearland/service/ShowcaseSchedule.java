package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;

/**
 * The rotating Vitrine, a pure function of {@code (period, epoch, size, seed, pool)} and the clock: selection
 * {@code n = floor((now - epoch) / period)} (0 before the epoch); its products are a pseudo-random pick with seed
 * {@code seed + n}, from the pool without the products of selection {@code n - 1} when the pool allows
 * ({@code pool > size}). No timers, so every server agrees and a restart changes nothing. The next selection is never
 * computed for callers.
 *
 * <p>Excluding the previous selection makes selection {@code n} depend on {@code n - 1}, so it is computed forward from
 * the nearest checkpoint ({@value #CHECKPOINT} selections apart; a checkpoint is drawn without exclusion) and the last
 * result is cached, which makes the normal tick-by-tick advance O(1).
 */
public final class ShowcaseSchedule {

    static final long CHECKPOINT = 65_536;

    private final Duration period;
    private final Instant epoch;
    private final int size;
    private final long seed;
    private final List<String> pool;

    private long cachedN = -1;
    private int cachedSalt;
    private List<String> cached = List.of();

    public ShowcaseSchedule(@NotNull Duration period, @NotNull Instant epoch, int size, long seed, @NotNull List<String> pool) {
        if (period.isZero() || period.isNegative()) throw new IllegalArgumentException("period must be positive");
        this.period = period;
        this.epoch = epoch;
        this.size = Math.max(0, size);
        this.seed = seed;
        this.pool = List.copyOf(new LinkedHashSet<>(pool));
    }

    public @NotNull Showcase at(@NotNull Instant now) {
        return at(now, 0);
    }

    /** The selection with an admin reroll {@code salt} added to the seed ({@code seed + n + salt}); salt 0 is the plain schedule. */
    public @NotNull Showcase at(@NotNull Instant now, int salt) {
        long n = number(now);
        Instant start = epoch.plus(period.multipliedBy(n));
        return new Showcase(n, start, start.plus(period), products(n, salt));
    }

    public int size() {
        return size;
    }

    /** The pool the schedule draws from (sellable catalog ids of {@code shop.yml}). */
    public @NotNull List<String> pool() {
        return pool;
    }

    long number(Instant now) {
        if (!now.isAfter(epoch)) return 0;
        return Duration.between(epoch, now).dividedBy(period);
    }

    List<String> products(long n) {
        return products(n, 0);
    }

    synchronized List<String> products(long n, int salt) {
        if (size == 0 || pool.isEmpty()) return List.of();
        if (pool.size() <= size) return pool;
        long from = n - (n % CHECKPOINT);
        List<String> current;
        long at;
        if (cachedSalt == salt && cachedN >= from && cachedN <= n) {
            current = cached;
            at = cachedN;
        } else {
            current = draw(from, List.of(), salt);
            at = from;
        }
        for (long i = at + 1; i <= n; i++) current = draw(i, current, salt);
        cachedN = n;
        cachedSalt = salt;
        cached = current;
        return current;
    }

    private List<String> draw(long n, List<String> previous, int salt) {
        List<String> candidates = new ArrayList<>(pool);
        candidates.removeAll(previous);
        if (candidates.size() < size) { // the pool cannot avoid a repeat: keep the previous ones last
            List<String> rest = new ArrayList<>(previous);
            Collections.shuffle(rest, new Random(seed + n + salt));
            candidates.addAll(rest);
        } else {
            Collections.shuffle(candidates, new Random(seed + n + salt));
        }
        return List.copyOf(candidates.subList(0, size));
    }
}
