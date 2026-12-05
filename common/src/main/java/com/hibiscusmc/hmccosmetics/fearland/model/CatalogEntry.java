package com.hibiscusmc.hmccosmetics.fearland.model;

import org.jetbrains.annotations.NotNull;

/**
 * What the GUI and the services need to know about one cosmetic, read from its YAML ({@code rarity}, {@code price},
 * {@code origin}, {@code description}, item name). {@code price} 0 means it is not sold.
 */
public record CatalogEntry(@NotNull String id, @NotNull Category category, @NotNull String name,
                           @NotNull Rarity rarity, long price, @NotNull Origin origin, @NotNull String description) {

    public boolean sold() {
        return price > 0 && (origin == Origin.LOJA || origin == Origin.VITRINE);
    }

    public boolean free() {
        return origin == Origin.GRATIS;
    }

    /** Shown on a character (accessories, balloons, particles, combat); false for the chat categories. */
    public boolean physical() {
        return category.group() != Group.CHAT;
    }
}
