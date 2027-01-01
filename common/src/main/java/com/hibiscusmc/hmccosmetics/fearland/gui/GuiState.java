package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * What one open /cosmeticos dialog is showing. Immutable: every click builds the next state and redraws from the
 * backend.
 */
public record GuiState(@NotNull Tab tab, @NotNull Category category, boolean onlyOwned, int page,
                       @Nullable String selected, int shopIndex, int presetSlot, 
                       @Nullable Notice notice,
                       @Nullable Confirm confirm, @Nullable String detail, boolean equipped, int categoryPage,
                       @Nullable String collection, @Nullable String tagRank,
                       @Nullable Category place) {

    /** The pages: Meu visual, Loja and Coleção in the tabs; Chat by its button; Presets by command. */
    public enum Tab {
        VISUAL("visual"),
        LOJA("loja"),
        COLECAO("colecao"),
        CHAT("chat"),
        PRESETS("presets");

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
        return new GuiState(tab, home(tab), false, 0, null, 0, 0, null, null, null, false, 0, null, null, null);
    }

    private static Category home(Tab tab) {
        return tab == Tab.CHAT ? Category.CORES_CHAT : Category.CHAPEU;
    }

    /** A copy to change one thing at a time; every wither below says what it resets. */
    private Mut mut() {
        return new Mut(this);
    }

    private static final class Mut {
        Tab tab; Category category; boolean onlyOwned; int page; String selected; int shopIndex; int presetSlot;
        Notice notice; Confirm confirm; String detail; boolean equipped; int categoryPage; String collection;

        String tagRank;
        Category place;

        Mut(GuiState s) {
            tab = s.tab; category = s.category; onlyOwned = s.onlyOwned; page = s.page; selected = s.selected; shopIndex = s.shopIndex;
            presetSlot = s.presetSlot; notice = s.notice;
            confirm = s.confirm; detail = s.detail; equipped = s.equipped; categoryPage = s.categoryPage;
            collection = s.collection;
            tagRank = s.tagRank;
            place = s.place;
        }

        /** Every move clears the answer and the question unless it is the move that sets them. */
        GuiState build() {
            return new GuiState(tab, category, onlyOwned, page, selected, shopIndex, presetSlot,
                    notice, confirm, detail, equipped, categoryPage, collection, tagRank, place);
        }

        Mut clean() {
            notice = null;
            confirm = null;
            return this;
        }
    }

    /** Another tab: everything that was open closes. */
    public @NotNull GuiState withTab(@NotNull Tab next) {
        Mut m = mut().clean();
        m.tab = next; m.category = home(next); m.page = 0; m.selected = null; m.detail = null; m.equipped = false; m.place = null; m.collection = null;
        return m.build();
    }

    /** "Meu visual": the pieces of one place, or the places again (null). */
    public @NotNull GuiState withPlace(@Nullable Category next) {
        Mut m = mut().clean();
        m.place = next; m.page = 0;
        return m.build();
    }

    /** Another category: leaves the Equipados view and the page that was open. */
    public @NotNull GuiState withCategory(@NotNull Category next) {
        Mut m = mut().clean();
        m.category = next; m.page = 0; m.selected = null; m.equipped = false; m.detail = null; m.collection = null;
        m.tagRank = null;
        return m.build();
    }

    /** The view of one collection (every category of it), or null for the categories again. */
    public @NotNull GuiState withCollection(@Nullable String next) {
        Mut m = mut().clean();
        if ((m.collection == null) != (next == null)) m.categoryPage = 0; // the left list changes: from its first page
        m.collection = next; m.page = 0; m.selected = null; m.equipped = false; m.detail = null;
        m.tagRank = null;
        return m.build();
    }

    public @NotNull GuiState withTagRank(@Nullable String rank) {
        Mut m = mut().clean();
        m.tagRank = rank; m.page = 0; m.selected = null;
        return m.build();
    }

    public @NotNull GuiState withOnlyOwned(boolean on) {
        Mut m = mut().clean();
        m.onlyOwned = on; m.page = 0; m.selected = null;
        return m.build();
    }

    /** Another page: the collection selection falls back to that page's first card; the shop sets the index itself. */
    public @NotNull GuiState withPage(int next) {
        Mut m = mut().clean();
        m.page = Math.max(0, next); m.selected = null;
        return m.build();
    }

    public @NotNull GuiState withSelected(@Nullable String id) {
        Mut m = mut().clean();
        m.selected = id;
        return m.build();
    }

    public @NotNull GuiState withShopIndex(int next) {
        Mut m = mut().clean();
        m.shopIndex = next;
        return m.build();
    }

    public @NotNull GuiState withPresetSlot(int next) {
        Mut m = mut().clean();
        m.presetSlot = next;
        return m.build();
    }

    public @NotNull GuiState withNotice(@Nullable Notice next) {
        Mut m = mut();
        m.notice = next; m.confirm = null;
        return m.build();
    }

    /** The confirmation step of an action that spends, overwrites or removes everything (CDR-16), or null for the normal page. */
    public @NotNull GuiState withConfirm(@Nullable Confirm next) {
        Mut m = mut();
        m.notice = null; m.confirm = next;
        return m.build();
    }

    /**
     * The page "Ver mais" of a cosmetic (CDR-20), or null to come back. Everything else (tab, category, page, filter,
     * selection, shop index) stays as it was, so Voltar restores the page it left without remembering anything.
     */
    public @NotNull GuiState withDetail(@Nullable String id) {
        Mut m = mut().clean();
        m.detail = id;
        return m.build();
    }

    /** "Meu visual": the Extras list, or the places again. */
    public @NotNull GuiState withEquipped(boolean on) {
        Mut m = mut().clean();
        m.equipped = on; m.detail = null;
        return m.build();
    }

    public @NotNull GuiState withCategoryPage(int next) {
        Mut m = mut().clean();
        m.categoryPage = Math.max(0, next);
        return m.build();
    }
}
