package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * What one open /cosmeticos dialog is showing. Immutable: every click builds the next state and redraws from the
 * backend. {@code ranking} is the Top's data fetched when the tab was opened (navigating the list does not refetch).
 */
public record GuiState(@NotNull Tab tab, @NotNull Category category, boolean onlyOwned, int page,
                       @Nullable String selected, int shopIndex, int presetSlot, int topStart,
                       @Nullable Ranking ranking, boolean rankingLoaded, @Nullable Notice notice) {

    public enum Tab {
        COLECAO("Coleção", "colecao"),
        LOJA("Loja", "loja"),
        PRESETS("Presets", "presets"),
        TOP("Top", "top");

        private final String title;
        private final String id;

        Tab(String title, String id) {
            this.title = title;
            this.id = id;
        }

        public @NotNull String title() {
            return title;
        }

        public @NotNull String id() {
            return id;
        }

        public static @Nullable Tab byId(@NotNull String id) {
            for (Tab t : values()) if (t.id.equalsIgnoreCase(id)) return t;
            return null;
        }
    }

    /** The result of the last action, shown in the header. */
    public record Notice(@NotNull String text, boolean good) {}

    public static @NotNull GuiState of(@NotNull Tab tab) {
        return new GuiState(tab, Category.ACESSORIOS, false, 0, null, 0, 0, 0, null, false, null);
    }

    public @NotNull GuiState withTab(@NotNull Tab next) {
        return new GuiState(next, category, onlyOwned, page, selected, shopIndex, presetSlot, 0, null, false, null);
    }

    public @NotNull GuiState withCategory(@NotNull Category next) {
        return new GuiState(tab, next, onlyOwned, 0, null, shopIndex, presetSlot, topStart, ranking, rankingLoaded, null);
    }

    public @NotNull GuiState withOnlyOwned(boolean on) {
        return new GuiState(tab, category, on, 0, null, shopIndex, presetSlot, topStart, ranking, rankingLoaded, null);
    }

    public @NotNull GuiState withPage(int next) {
        return new GuiState(tab, category, onlyOwned, Math.max(0, next), selected, shopIndex, presetSlot, topStart, ranking, rankingLoaded, null);
    }

    public @NotNull GuiState withSelected(@Nullable String id) {
        return new GuiState(tab, category, onlyOwned, page, id, shopIndex, presetSlot, topStart, ranking, rankingLoaded, null);
    }

    public @NotNull GuiState withShopIndex(int next) {
        return new GuiState(tab, category, onlyOwned, page, selected, next, presetSlot, topStart, ranking, rankingLoaded, null);
    }

    public @NotNull GuiState withPresetSlot(int next) {
        return new GuiState(tab, category, onlyOwned, page, selected, shopIndex, next, topStart, ranking, rankingLoaded, null);
    }

    public @NotNull GuiState withTopStart(int next) {
        return new GuiState(tab, category, onlyOwned, page, selected, shopIndex, presetSlot, Math.max(0, next), ranking, rankingLoaded, null);
    }

    public @NotNull GuiState withRanking(@Nullable Ranking next) {
        return new GuiState(tab, category, onlyOwned, page, selected, shopIndex, presetSlot, topStart, next, true, notice);
    }

    public @NotNull GuiState withNotice(@Nullable Notice next) {
        return new GuiState(tab, category, onlyOwned, page, selected, shopIndex, presetSlot, topStart, ranking, rankingLoaded, next);
    }
}
