package com.hibiscusmc.hmccosmetics.fearland.model;

/** A player's state for one cosmetic. */
public enum OwnState {
    LOCKED,
    OWNED,
    EQUIPPED,
    /** Not owned, but usable through {@code fearland.cosmetics.all} ("Acesso total"): no purchase, no ownership row. */
    ACCESS
}
