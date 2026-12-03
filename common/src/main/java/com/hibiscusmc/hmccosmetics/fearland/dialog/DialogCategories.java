package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.fearland.Category;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.Normalizer;
import java.util.Locale;

/** Finds a category from what a player types: its id ("auras") or its title ("Sons de passos"), without accents or case. */
final class DialogCategories {

    private DialogCategories() {}

    static @Nullable Category find(@NotNull String input, @NotNull DialogConfig config) {
        Category byId = Category.byId(input.strip());
        if (byId != null) return byId;
        String wanted = normalize(input);
        for (Category category : Category.values()) {
            if (normalize(category.title()).equals(wanted) || normalize(config.title(category)).equals(wanted)
                    || normalize(category.id()).equals(wanted)) {
                return category;
            }
        }
        return null;
    }

    static @NotNull String normalize(@NotNull String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
    }
}
