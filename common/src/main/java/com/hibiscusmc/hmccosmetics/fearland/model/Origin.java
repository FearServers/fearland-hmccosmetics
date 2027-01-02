package com.hibiscusmc.hmccosmetics.fearland.model;

import org.jetbrains.annotations.NotNull;

/** How a cosmetic is obtained, shown in its tooltip. */
public enum Origin {
    /** Bought with coins at any time (Coleção) or when it is in the showcase (Loja). */
    LOJA("Loja"),
    /** Only bought while it is in the rotating showcase. */
    VITRINE("Vitrine rotativa"),
    /** Given by staff or an event; never sold. */
    EVENTO("Evento"),
    /** Only comes out of the lobby crates. */
    CAIXA("Só nas caixas do lobby"),
    /** Worn only while its VIP is active: the permission of the VIP group, never a stored row. */
    VIP("Só com o VIP"),
    /** Free for every player. */
    GRATIS("Grátis");

    private final String title;

    Origin(String title) {
        this.title = title;
    }

    public @NotNull String title() {
        return title;
    }
}
