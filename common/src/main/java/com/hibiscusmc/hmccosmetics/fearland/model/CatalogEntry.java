package com.hibiscusmc.hmccosmetics.fearland.model;

import br.fearland.core.rarity.Rarity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * What the GUI and the services need to know about one cosmetic, read from its YAML ({@code rarity}, {@code price},
 * {@code origin}, {@code description}, {@code collection}, item name). {@code price} 0 means it is not sold.
 */
public record CatalogEntry(@NotNull String id, @NotNull Category category, @NotNull String name,
                           @NotNull Rarity rarity, long price, @NotNull Origin origin, @NotNull String description,
                           @Nullable String collection, @Nullable String tagRank) {

    public CatalogEntry(String id, Category category, String name, Rarity rarity, long price,
                        Origin origin, String description, @Nullable String collection) {
        this(id, category, name, rarity, price, origin, description, collection, null);
    }

    /** A cosmetic of no collection. */
    public CatalogEntry(@NotNull String id, @NotNull Category category, @NotNull String name, @NotNull Rarity rarity,
                        long price, @NotNull Origin origin, @NotNull String description) {
        this(id, category, name, rarity, price, origin, description, null);
    }

    public boolean sold() {
        return price > 0 && (origin == Origin.LOJA || origin == Origin.VITRINE);
    }

    /** May be in the rotating showcase: a sellable hat, backpack, balloon, kill or victory effect of no collection. */
    public boolean showcased() {
        return sold() && collection == null && (category == Category.CHAPEU || category == Category.MOCHILA
                || category == Category.BALOES || category == Category.KILL || category == Category.VITORIA);
    }

    public boolean free() {
        return origin == Origin.GRATIS;
    }

    /** Shown on a character (accessories, balloons, particles, combat); false for the chat categories. */
    public boolean physical() {
        return category.group() != Group.CHAT;
    }
}
