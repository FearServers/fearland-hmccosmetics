package com.hibiscusmc.hmccosmetics.fearland.model;

/** The outcome of equipping/removing from the GUI or a preset. */
public enum EquipResult {
    EQUIPPED,
    REMOVED,
    NOT_OWNED,
    REQUIRES_ULTRA,
    /** A rank tag variant above the rank of the player (or of a ladder they hold no rank in). */
    REQUIRES_RANK,
    /** The category is turned off on this server ({@code fearland.yml > categories}). */
    UNAVAILABLE_HERE,
    UNKNOWN
}
