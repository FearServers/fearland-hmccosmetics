package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.fearland.Card;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Which page of the dialog is open: a tab, the card open inside the first tab (null for the main menu of cards) and the page of its list. */
public record DialogView(@NotNull Tab tab, @Nullable Card card, int page) {

    /** The tabs, in order; at most four, like the /vip dialog. */
    public enum Tab {
        CATEGORIES("categories", "tab_categorias"),
        EQUIPPED("equipped", "tab_equipados"),
        ACTIONS("actions", "tab_acoes");

        private final String key;
        private final String icon;

        Tab(String key, String icon) {
            this.key = key;
            this.icon = icon;
        }

        /** The key under {@code texts.tabs} and {@code texts.tab-sub}. */
        public @NotNull String key() {
            return key;
        }

        /** The piece of the cosmeticos_ui font. */
        public @NotNull String icon() {
            return icon;
        }
    }

    public static @NotNull DialogView menu() {
        return new DialogView(Tab.CATEGORIES, null, 0);
    }

    public static @NotNull DialogView of(@NotNull Card card) {
        return new DialogView(Tab.CATEGORIES, card, 0);
    }

    public static @NotNull DialogView tab(@NotNull Tab tab) {
        return new DialogView(tab, null, 0);
    }

    public @NotNull DialogView page(int page) {
        return new DialogView(tab, card, Math.max(0, page));
    }
}
