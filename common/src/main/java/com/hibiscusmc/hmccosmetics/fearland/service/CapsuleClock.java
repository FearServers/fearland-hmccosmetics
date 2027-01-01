package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.Capsule;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Counts the seconds an extra is seen: in memory each second, written to the store each minute and when it stops being
 * seen. Every read and write of the store is under one lock and the memory is rebuilt from what the store answers,
 * minus what is not written yet: spent time never comes back, and what another server wrote late (a server switch)
 * is picked up at the next save.
 */
final class CapsuleClock {

    static final int SAVE_EVERY = 60;
    static final int WARN_AT = 600;

    enum Tick { NONE, WARN, END }

    private record Key(UUID player, String id) {}

    private final Map<Key, Long> unsaved = new ConcurrentHashMap<>();
    private final Object lock = new Object();
    private final Supplier<CosmeticStore> store;
    private final Ownership ownership;
    private final Executor executor;
    private final Logger log;

    CapsuleClock(Supplier<CosmeticStore> store, Ownership ownership, Executor executor, Logger log) {
        this.store = store;
        this.ownership = ownership;
        this.executor = executor;
        this.log = log;
    }

    /** One second in which the extra was seen. The warning and the end happen once, at the second they are crossed. */
    @NotNull Tick second(@NotNull UUID player, @NotNull Ownership.Player data, @NotNull String id) {
        Tick[] said = {Tick.NONE};
        boolean[] due = {false};
        data.capsules.computeIfPresent(id, (k, c) -> {
            if (c.seconds() <= 0) return c;
            long left = c.seconds() - 1;
            due[0] = unsaved.merge(new Key(player, id), 1L, Long::sum) >= SAVE_EVERY || left == 0;
            said[0] = left == 0 ? Tick.END : left == WARN_AT ? Tick.WARN : Tick.NONE;
            return new Capsule(c.count(), left);
        });
        if (due[0]) save(player, id);
        return said[0];
    }

    /** Spends one capsule; off the main thread. */
    boolean activate(@NotNull UUID player, @NotNull String id, long seconds) {
        synchronized (lock) {
            Optional<Capsule> row = store.get().activateCapsule(player, id, seconds);
            Ownership.Player data = ownership.get(player);
            if (data != null) row.ifPresent(r -> apply(player, data, id, r));
            return row.isPresent();
        }
    }

    /** Reads the player's capsules into {@code data}; off the main thread. */
    void refresh(@NotNull UUID player, @NotNull Ownership.Player data) {
        synchronized (lock) {
            store.get().capsules(player).forEach((id, row) -> apply(player, data, id, row));
        }
    }

    private void apply(UUID player, Ownership.Player data, String id, Capsule row) {
        data.capsules.compute(id, (k, c) -> {
            long left = row.seconds() - unsaved.getOrDefault(new Key(player, id), 0L);
            return new Capsule(row.count(), left > 0 ? left : ending(c));
        });
    }

    /** Nothing left in the store while this server still shows time: one last second, so the end happens here too. */
    private static long ending(Capsule now) {
        return now != null && now.seconds() > 0 ? 1 : 0;
    }

    void save(@NotNull UUID player, @NotNull String id) {
        Key key = new Key(player, id);
        if (!unsaved.containsKey(key)) return;
        executor.execute(() -> {
            synchronized (lock) {
                Long used = unsaved.remove(key);
                if (used == null) return;
                try {
                    long stored = store.get().useCapsule(player, id, used);
                    Ownership.Player data = ownership.get(player);
                    if (data != null) data.capsules.computeIfPresent(id,
                        (k, c) -> apply(c, stored - unsaved.getOrDefault(key, 0L)));
                } catch (RuntimeException e) { // tried again with the next save
                    unsaved.merge(key, used, Long::sum);
                    log.log(Level.WARNING, "Capsule time of " + player + " not saved: " + e.getMessage());
                }
            }
        });
    }

    private static Capsule apply(Capsule now, long left) {
        return now.seconds() <= 0 ? now : new Capsule(now.count(), left > 0 ? left : 1);
    }

    void save(@NotNull UUID player) {
        List.copyOf(unsaved.keySet()).stream().filter(k -> k.player().equals(player)).forEach(k -> save(player, k.id()));
    }

    void saveAll() {
        List.copyOf(unsaved.keySet()).forEach(k -> save(k.player(), k.id()));
    }
}
