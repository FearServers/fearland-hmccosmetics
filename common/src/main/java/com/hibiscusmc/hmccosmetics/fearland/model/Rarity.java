package com.hibiscusmc.hmccosmetics.fearland.model;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The six rarities of FearLand Cosmetics, from the most common; {@code color} is the label color in the GUI. */
public enum Rarity {
    COMUM("Comum", 0xAFC3DA),
    RARA("Rara", 0x74B9FA),
    EPICA("Épica", 0xC58BF0),
    LENDARIA("Lendária", 0xE8B552),
    DIVINA("Divina", 0x70DED6),
    EXCLUSIVA("Exclusiva", 0xFF7A7A);

    private final String title;
    private final int color;

    Rarity(String title, int color) {
        this.title = title;
        this.color = color;
    }

    public @NotNull String title() {
        return title;
    }

    public int color() {
        return color;
    }

    /** Lower-case id used in YAML ({@code rarity: lendaria}) and in texture names. */
    public @NotNull String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static @Nullable Rarity byId(@Nullable String id) {
        if (id == null) return null;
        for (Rarity r : values()) if (r.id().equalsIgnoreCase(id) || r.title.equalsIgnoreCase(id)) return r;
        return null;
    }
}
