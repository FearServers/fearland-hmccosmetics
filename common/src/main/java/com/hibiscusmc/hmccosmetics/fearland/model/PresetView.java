package com.hibiscusmc.hmccosmetics.fearland.model;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/** One of the four preset slots of a player. Slots 1 and 2 are free; 3 and 4 cost {@code price} coins once. */
public record PresetView(int slot, @NotNull String name, boolean free, boolean unlocked, long price,
                         @NotNull List<String> cosmetics) {

    public boolean empty() {
        return cosmetics.isEmpty();
    }
}
