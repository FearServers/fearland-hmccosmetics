package com.hibiscusmc.hmccosmetics.fearland.mount;

import org.jetbrains.annotations.Nullable;

/**
 * Picks the animation state of a mount or pet and only reports a change when the state really changes: JUMP while
 * airborne, LAND for a few ticks after touching down, RUN above the run threshold, WALK while moving, IDLE after a
 * few still ticks (so touching a wall does not flicker).
 */
public final class AnimationTracker {

    public enum State { IDLE, WALK, RUN, JUMP, LAND }

    static final int IDLE_AFTER_TICKS = 3;
    static final int LAND_TICKS = 8;
    public static final double WALK_SPEED = 0.02;

    private final double runThreshold;
    private State current = State.IDLE;
    private int stillTicks;
    private int landTicks;

    /** @param runThreshold ground speed (blocks/tick) above which the gait is RUN */
    public AnimationTracker(double runThreshold) {
        this.runThreshold = runThreshold;
    }

    public State current() {
        return current;
    }

    /** @return the new state when it changed this tick, else null */
    public @Nullable State update(boolean grounded, double horizontalSpeed) {
        State wanted;
        if (!grounded) {
            wanted = State.JUMP;
            landTicks = 0;
            stillTicks = 0;
        } else if (current == State.JUMP) {
            wanted = State.LAND;
            landTicks = 0;
        } else if (current == State.LAND && ++landTicks < LAND_TICKS) {
            wanted = State.LAND;
        } else if (horizontalSpeed > WALK_SPEED) {
            wanted = horizontalSpeed > runThreshold ? State.RUN : State.WALK;
            stillTicks = 0;
        } else {
            stillTicks++;
            wanted = stillTicks >= IDLE_AFTER_TICKS || current == State.LAND ? State.IDLE : current;
        }
        if (wanted == current) return null;
        current = wanted;
        return wanted;
    }
}
