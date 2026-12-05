package com.hibiscusmc.hmccosmetics.fearland.model;

/** The outcome of buying a cosmetic or a preset slot. The backend decides; the GUI only shows it. */
public enum PurchaseResult {
    SUCCESS,
    ALREADY_OWNED,
    INSUFFICIENT_FUNDS,
    NOT_FOR_SALE,
    /** Another purchase of the same player is still running (double click, two servers). */
    IN_PROGRESS,
    /** The economy refused or is unavailable; nothing was charged. */
    ECONOMY_UNAVAILABLE,
    /** Charged but the grant failed and the refund was done; or a technical failure without charge. Logged. */
    FAILED
}
