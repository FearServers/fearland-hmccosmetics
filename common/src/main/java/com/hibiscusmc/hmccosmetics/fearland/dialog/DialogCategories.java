package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.fearland.Card;
import com.hibiscusmc.hmccosmetics.fearland.Category;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Finds the card a player means by what they type: the id or title of a card ("combate", "Companheiros") or of one
 * of its categories ("auras", "Balões"), without accents or case; titles the dialog's configuration changed count too.
 */
final class DialogCategories {

    private DialogCategories() {}

    static @Nullable Card find(@NotNull String input, @NotNull DialogConfig config) {
        Card found = Card.find(input);
        if (found != null) return found;
        String wanted = normalize(input);
        for (Card card : Card.values()) {
            if (normalize(config.title(card)).equals(wanted)) return card;
        }
        for (Category category : Category.values()) {
            if (normalize(config.title(category)).equals(wanted)) return Card.of(category);
        }
        return null;
    }

    static @NotNull String normalize(@NotNull String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
    }
}
