package com.hibiscusmc.hmccosmetics.fearland.mount;

import org.jetbrains.annotations.Nullable;

/**
 * Picks the ModelEngine animation by state and only reports a change when the state really changes: jump while
 * airborne, walk while moving, idle after a few still ticks (so touching a wall does not flicker).
 */
public final class AnimationTracker {

    public enum State { IDLE, WALK, JUMP }

    static final int IDLE_AFTER_TICKS = 3;
    static final double WALK_SPEED = 0.02;

    private State current = State.IDLE;
    private int stillTicks;

    public State current() {
        return current;
    }

    /** @return the new state when it changed this tick, else null */
    public @Nullable State update(boolean grounded, double horizontalSpeed) {
        State wanted;
        if (!grounded) {
            wanted = State.JUMP;
            stillTicks = 0;
        } else if (horizontalSpeed > WALK_SPEED) {
            wanted = State.WALK;
            stillTicks = 0;
        } else {
            stillTicks++;
            wanted = stillTicks >= IDLE_AFTER_TICKS ? State.IDLE : (current == State.JUMP ? State.JUMP : current);
        }
        if (wanted == current) return null;
        current = wanted;
        return wanted;
    }
}
