package com.hibiscusmc.hmccosmetics.fearland.effect;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player "at most once per interval" gate, kept in memory. Used for the kill-effect rate limit and the
 * join-message repeat window. Main thread only.
 */
public final class Cooldowns {

    private static final int PRUNE_ABOVE = 512;

    private final Map<UUID, Long> last = new HashMap<>();

    /** True (and records {@code nowMillis}) when the player has not passed within {@code intervalMillis}. */
    public boolean tryAcquire(@NotNull UUID id, long nowMillis, long intervalMillis) {
        Long previous = last.get(id);
        if (previous != null && nowMillis - previous < intervalMillis) return false;
        if (last.size() > PRUNE_ABOVE) last.values().removeIf(at -> nowMillis - at >= intervalMillis);
        last.put(id, nowMillis);
        return true;
    }

    public void forget(@NotNull UUID id) {
        last.remove(id);
    }

    public void clear() {
        last.clear();
    }
}
