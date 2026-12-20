package com.hibiscusmc.hmccosmetics.fearland.gui;

import org.jetbrains.annotations.NotNull;

/**
 * What the player is asked to confirm (CDR-16). {@code price} is the price shown when the question was asked: the
 * answer re-checks the backend and refuses when it is not the same any more. {@code slot} is the preset slot (0 for a buy).
 */
public record Confirm(@NotNull Kind kind, @NotNull String id, int slot, long price, @NotNull String name) {

    public enum Kind { BUY, UNLOCK, UPDATE, UNEQUIP_ALL }

    public static @NotNull Confirm buy(@NotNull String cosmeticId, @NotNull String name, long price) {
        return new Confirm(Kind.BUY, cosmeticId, 0, price, name);
    }

    public static @NotNull Confirm unlock(int slot, long price) {
        return new Confirm(Kind.UNLOCK, "", slot, price, "");
    }

    /** Remove everything the player wears (the Equipados view). */
    public static @NotNull Confirm unequipAll() {
        return new Confirm(Kind.UNEQUIP_ALL, "", 0, 0, "");
    }

    public static @NotNull Confirm update(int slot) {
        return new Confirm(Kind.UPDATE, "", slot, 0, "");
    }
}
