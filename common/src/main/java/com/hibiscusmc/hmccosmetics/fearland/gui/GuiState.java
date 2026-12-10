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
                       @Nullable Ranking ranking, boolean rankingLoaded, @Nullable Notice notice,
                       @Nullable Confirm confirm) {

    /** The four pages, in the order of the tabs (CDR-01). */
    public enum Tab {
        LOJA("loja"),
        COLECAO("colecao"),
        PRESETS("presets"),
        TOP("top");

        private final String id;

        Tab(String id) {
            this.id = id;
        }

        public @NotNull String title() {
            return Texts.t("gui.abas." + id + ".titulo");
        }

        public @NotNull String subtitle() {
            return Texts.t("gui.abas." + id + ".sub");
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
        return new GuiState(tab, Category.ACESSORIOS, false, 0, null, 0, 0, 0, null, false, null, null);
    }

    public @NotNull GuiState withTab(@NotNull Tab next) {
        return new GuiState(next, category, onlyOwned, 0, selected, shopIndex, presetSlot, 0, null, false, null, null);
    }

    public @NotNull GuiState withCategory(@NotNull Category next) {
        return new GuiState(tab, next, onlyOwned, 0, null, shopIndex, presetSlot, topStart, ranking, rankingLoaded, null, null);
    }

    public @NotNull GuiState withOnlyOwned(boolean on) {
        return new GuiState(tab, category, on, 0, null, shopIndex, presetSlot, topStart, ranking, rankingLoaded, null, null);
    }

    /** Another page: the collection selection falls back to that page's first card; the shop sets the index itself. */
    public @NotNull GuiState withPage(int next) {
        return new GuiState(tab, category, onlyOwned, Math.max(0, next), null, shopIndex, presetSlot, topStart, ranking, rankingLoaded, null, null);
    }

    public @NotNull GuiState withSelected(@Nullable String id) {
        return new GuiState(tab, category, onlyOwned, page, id, shopIndex, presetSlot, topStart, ranking, rankingLoaded, null, null);
    }

    public @NotNull GuiState withShopIndex(int next) {
        return new GuiState(tab, category, onlyOwned, page, selected, next, presetSlot, topStart, ranking, rankingLoaded, null, null);
    }

    public @NotNull GuiState withPresetSlot(int next) {
        return new GuiState(tab, category, onlyOwned, page, selected, shopIndex, next, topStart, ranking, rankingLoaded, null, null);
    }

    public @NotNull GuiState withTopStart(int next) {
        return new GuiState(tab, category, onlyOwned, page, selected, shopIndex, presetSlot, Math.max(0, next), ranking, rankingLoaded, null, null);
    }

    public @NotNull GuiState withRanking(@Nullable Ranking next) {
        return new GuiState(tab, category, onlyOwned, page, selected, shopIndex, presetSlot, topStart, next, true, notice, null);
    }

    public @NotNull GuiState withNotice(@Nullable Notice next) {
        return new GuiState(tab, category, onlyOwned, page, selected, shopIndex, presetSlot, topStart, ranking, rankingLoaded, next, null);
    }

    /** The confirmation step of an action that spends or overwrites (CDR-16), or null for the normal page. */
    public @NotNull GuiState withConfirm(@Nullable Confirm next) {
        return new GuiState(tab, category, onlyOwned, page, selected, shopIndex, presetSlot, topStart, ranking, rankingLoaded, null, next);
    }
}
