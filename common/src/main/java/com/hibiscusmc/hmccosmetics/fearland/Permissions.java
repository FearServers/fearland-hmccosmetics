package com.hibiscusmc.hmccosmetics.fearland;

/** FearLand Cosmetics permission nodes (exact nodes, checked with {@code hasPermission}; neither implies the other). */
public final class Permissions {

    /** Use any catalog cosmetic without buying it (no Cash, no ownership row). Default false. */
    public static final String ALL = "fearland.cosmetics.all";

    /** Administer the rotating Vitrine ({@code /cosmeticos admin ...}). Default op. */
    public static final String ADMIN = "fearland.cosmetics.admin";

    private Permissions() {
    }
}
