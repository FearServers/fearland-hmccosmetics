package com.hibiscusmc.hmccosmetics.fearland.model;

import org.jetbrains.annotations.NotNull;

/** The four groups of the Coleção tab, in display order. */
public enum Group {
    VISUAL("VISUAL"),
    PARTICULAS("PARTÍCULAS"),
    CHAT("CHAT"),
    COMBATE("COMBATE");

    private final String title;

    Group(String title) {
        this.title = title;
    }

    public @NotNull String title() {
        return title;
    }
}
