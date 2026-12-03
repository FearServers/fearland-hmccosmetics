package com.hibiscusmc.hmccosmetics.fearland.effect;

/** Accumulates walked distance and reports a "step" every {@code stride} blocks; a pause resets it. */
public final class StrideAccumulator {

    /** No move event for this long means the player stopped: the next step starts from zero. */
    static final long PAUSE_MILLIS = 350;
    /** A single move longer than this is a teleport or a launch, not walking. */
    static final double MAX_STEP = 3.0;

    private double accumulated;
    private long lastMillis = Long.MIN_VALUE;

    public boolean add(double distance, long nowMillis, double stride) {
        if (lastMillis != Long.MIN_VALUE && nowMillis - lastMillis > PAUSE_MILLIS) accumulated = 0;
        lastMillis = nowMillis;
        if (distance > MAX_STEP) return false;
        accumulated += distance;
        if (accumulated < stride) return false;
        accumulated = accumulated - stride < stride ? accumulated - stride : 0;
        return true;
    }

    public void reset() {
        accumulated = 0;
    }
}
