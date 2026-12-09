package com.hibiscusmc.hmccosmetics.fearland.effect;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * {@code trigger: land} of jump cosmetics: remembers who jumped and reports the landing once. A landing counts only
 * after {@link #MIN_AIR_MILLIS} in the air (the move packets right after the jump may still say "on ground") and a
 * jump older than {@link #MAX_AIR_MILLIS} (flight, elytra, water) is forgotten. Main thread only.
 */
public final class LandTracker {

    public static final long MIN_AIR_MILLIS = 150;
    public static final long MAX_AIR_MILLIS = 10_000;

    private final Map<UUID, Long> jumpedAt = new HashMap<>();

    public void jumped(@NotNull UUID id, long nowMillis) {
        jumpedAt.put(id, nowMillis);
    }

    public boolean airborne(@NotNull UUID id) {
        return jumpedAt.containsKey(id);
    }

    /** True exactly once: the first move on the ground after a jump. */
    public boolean landed(@NotNull UUID id, boolean onGround, long nowMillis) {
        Long at = jumpedAt.get(id);
        if (at == null) return false;
        long air = nowMillis - at;
        if (air > MAX_AIR_MILLIS) {
            jumpedAt.remove(id);
            return false;
        }
        if (!onGround || air < MIN_AIR_MILLIS) return false;
        jumpedAt.remove(id);
        return true;
    }

    public void forget(@NotNull UUID id) {
        jumpedAt.remove(id);
    }

    public void clear() {
        jumpedAt.clear();
    }
}
