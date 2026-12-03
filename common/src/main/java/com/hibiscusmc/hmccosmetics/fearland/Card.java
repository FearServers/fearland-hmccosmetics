package com.hibiscusmc.hmccosmetics.fearland;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * The six cards of the cosmetics dialog's main menu, in display order. A card only groups {@link Category}s for
 * the player; the category stays the unit a server turns on or off in {@code fearland.yml > categories}.
 * {@code icon} is the piece of the dialog art that draws the card.
 */
public enum Card {
    ACESSORIOS("acessorios", "Acessórios", "cat_acessorios", Category.ACESSORIOS),
    EFEITOS("efeitos", "Efeitos", "cat_auras", Category.AURAS, Category.RASTROS, Category.ESPECIAIS),
    EMOTES("emotes", "Emotes", "cat_emotes", Category.EMOTES),
    COMPANHEIROS("companheiros", "Companheiros", "cat_pets", Category.PETS, Category.BALOES, Category.MONTARIAS),
    COMBATE("combate", "Combate", "cat_combate", Category.COMBATE),
    EXTRAS("extras", "Extras", "cat_sprays", Category.SPRAYS, Category.EMOJIS, Category.MENSAGENS);

    private final String id;
    private final String title;
    private final String icon;
    private final List<Category> categories;

    Card(String id, String title, String icon, Category... categories) {
        this.id = id;
        this.title = title;
        this.icon = icon;
        this.categories = List.of(categories);
    }

    public @NotNull String id() {
        return id;
    }

    /** Default title; the dialog may override it from its own configuration. */
    public @NotNull String title() {
        return title;
    }

    /** The piece of the dialog art (its grayed twin is {@code icon + "_off"}). */
    public @NotNull String icon() {
        return icon;
    }

    public @NotNull List<Category> categories() {
        return categories;
    }

    /** The card a category is listed under; every category is on exactly one card. */
    public static @NotNull Card of(@NotNull Category category) {
        for (Card card : values()) {
            if (card.categories.contains(category)) return card;
        }
        throw new IllegalStateException(category + " is on no card");
    }

    /** Whether the server shows at least one of the card's categories. */
    public boolean available(@NotNull java.util.function.Predicate<Category> enabled) {
        return categories.stream().anyMatch(enabled);
    }

    /** A card from its id or title, or from the id or title of one of its categories ("auras" opens Efeitos); accents and case are ignored. */
    public static @Nullable Card find(@NotNull String input) {
        String wanted = normalize(input);
        for (Card card : values()) {
            if (normalize(card.id).equals(wanted) || normalize(card.title).equals(wanted)) return card;
        }
        for (Category category : Category.values()) {
            if (normalize(category.id()).equals(wanted) || normalize(category.title()).equals(wanted)) return of(category);
        }
        return null;
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
    }
}
