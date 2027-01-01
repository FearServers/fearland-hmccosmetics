package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.Capsule;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Counts the seconds an extra is seen: in memory each second, written to the store each minute and when it stops being
 * seen. The store subtracts what passed (it never receives a total), so a crash costs the server at most a minute.
 */
final class CapsuleClock {

    static final int SAVE_EVERY = 60;
    static final int WARN_AT = 600;

    enum Tick { NONE, WARN, END }

    private record Key(UUID player, String id) {}

    private final Map<Key, Long> unsaved = new ConcurrentHashMap<>();
    private final Supplier<CosmeticStore> store;
    private final Executor executor;
    private final Logger log;

    CapsuleClock(Supplier<CosmeticStore> store, Executor executor, Logger log) {
        this.store = store;
        this.executor = executor;
        this.log = log;
    }

    /** One second in which the extra was seen. The warning and the end happen once, at the second they are crossed. */
    @NotNull Tick second(@NotNull UUID player, @NotNull Ownership.Player data, @NotNull String id) {
        Capsule c = data.capsules.getOrDefault(id, Capsule.NONE);
        if (c.seconds() <= 0) return Tick.NONE;
        long left = c.seconds() - 1;
        data.capsules.put(id, new Capsule(c.count(), left));
        if (unsaved.merge(new Key(player, id), 1L, Long::sum) >= SAVE_EVERY || left == 0) save(player, id);
        return left == 0 ? Tick.END : left == WARN_AT ? Tick.WARN : Tick.NONE;
    }

    long unsaved(@NotNull UUID player, @NotNull String id) {
        return unsaved.getOrDefault(new Key(player, id), 0L);
    }

    void save(@NotNull UUID player, @NotNull String id) {
        Key key = new Key(player, id);
        Long used = unsaved.remove(key);
        if (used == null) return;
        executor.execute(() -> {
            try {
                store.get().useCapsule(player, id, used);
            } catch (RuntimeException e) { // tried again with the next save
                unsaved.merge(key, used, Long::sum);
                log.log(Level.WARNING, "Capsule time of " + player + " not saved: " + e.getMessage());
            }
        });
    }

    void save(@NotNull UUID player) {
        List.copyOf(unsaved.keySet()).stream().filter(k -> k.player().equals(player)).forEach(k -> save(player, k.id()));
    }

    void saveAll() {
        List.copyOf(unsaved.keySet()).forEach(k -> save(k.player(), k.id()));
    }
}
