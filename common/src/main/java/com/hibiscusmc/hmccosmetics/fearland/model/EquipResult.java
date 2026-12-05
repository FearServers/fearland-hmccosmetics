package com.hibiscusmc.hmccosmetics.fearland.model;

/** The outcome of equipping/removing from the GUI or a preset. */
public enum EquipResult {
    EQUIPPED,
    REMOVED,
    NOT_OWNED,
    REQUIRES_ULTRA,
    /** The category is turned off on this server ({@code fearland.yml > categories}). */
    UNAVAILABLE_HERE,
    UNKNOWN
}
