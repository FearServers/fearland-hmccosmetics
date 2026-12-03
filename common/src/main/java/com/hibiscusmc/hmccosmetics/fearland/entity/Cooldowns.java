package com.hibiscusmc.hmccosmetics.fearland.entity;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/** Per-player cooldowns on an injectable millisecond clock (pure, unit-tested). */
public final class Cooldowns {

    private final LongSupplier clock;
    private final Map<UUID, Long> readyAt = new HashMap<>();

    public Cooldowns(@NotNull LongSupplier clockMillis) {
        this.clock = clockMillis;
    }

    public Cooldowns() {
        this(System::currentTimeMillis);
    }

    /** Milliseconds until the player may act again; 0 when ready. */
    public long remainingMillis(@NotNull UUID player) {
        Long ready = readyAt.get(player);
        if (ready == null) return 0;
        long left = ready - clock.getAsLong();
        if (left <= 0) {
            readyAt.remove(player);
            return 0;
        }
        return left;
    }

    /** Starts the cooldown if the player is ready; returns false (and changes nothing) otherwise. */
    public boolean tryUse(@NotNull UUID player, long cooldownMillis) {
        if (remainingMillis(player) > 0) return false;
        if (cooldownMillis > 0) readyAt.put(player, clock.getAsLong() + cooldownMillis);
        return true;
    }

    public void clear(@NotNull UUID player) {
        readyAt.remove(player);
    }

    public void clear() {
        readyAt.clear();
    }

    /** Whole seconds, rounded up, for player messages. */
    public static long seconds(long millis) {
        return (millis + 999) / 1000;
    }
}
