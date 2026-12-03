package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import me.lojosho.shaded.configurate.ConfigurationNode;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/** Plain text of a cosmetic for the dialog: the catalog writes MiniMessage or legacy codes, the panels draw their own colors. */
final class DialogText {

    private DialogText() {}

    static @NotNull String nameOf(@NotNull Cosmetic cosmetic) {
        ConfigurationNode config = cosmetic.getConfig();
        String name = config == null ? null : plain(config.node("item", "name").getString(""));
        return name == null || name.isBlank() ? prettify(cosmetic.getId()) : name;
    }

    static @NotNull String descriptionOf(@NotNull Cosmetic cosmetic) {
        ConfigurationNode config = cosmetic.getConfig();
        return config == null ? "" : plain(config.node("description").getString(""));
    }

    /** MiniMessage tags and legacy color codes removed; whitespace collapsed. */
    static @NotNull String plain(@NotNull String text) {
        return text.replaceAll("<[^>]*>", "").replaceAll("[&§][0-9a-fk-orA-FK-OR]", "").replaceAll("\s+", " ").strip();
    }

    /** "fire-aura" as "Fire aura". */
    static @NotNull String prettify(@NotNull String id) {
        String spaced = id.replace('-', ' ').replace('_', ' ').strip();
        return spaced.isEmpty() ? id : spaced.substring(0, 1).toUpperCase(Locale.ROOT) + spaced.substring(1);
    }
}
