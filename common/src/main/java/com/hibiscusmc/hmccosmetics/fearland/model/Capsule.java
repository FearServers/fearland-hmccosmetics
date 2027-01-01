package com.hibiscusmc.hmccosmetics.fearland.model;

/**
 * A player's capsules of one extra: how many are still to activate, the seconds of use left and the seconds one more
 * gives on this server (0: not a capsule here).
 */
public record Capsule(int count, long seconds, long each) {

    public Capsule(int count, long seconds) {
        this(count, seconds, 0);
    }

    public static final Capsule NONE = new Capsule(0, 0);

    public boolean empty() {
        return count <= 0 && seconds <= 0;
    }
}
