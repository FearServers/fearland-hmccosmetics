package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * The Coleção (CDR-06..09): the eleven categories as a stack of text buttons, the catalog of the open one
 * three by two (thumbnail above name, rarity and state) with a pager and the Todos/Adquiridos filter, and the
 * demonstration of the chosen cosmetic on the right with its actions.
 */
final class CollectionPage {

    static final int PER_PAGE = 6;
    /** The categories panel (left): Equipados first, then this many categories a page. */
    static final int CAT_PANEL_W = 120;
    static final int CAT_X = 16;
    static final int CAT_W = 108;
    static final int CAT_H = 18;
    /** From one button to the next: 9 px of air between them. */
    static final int CAT_STEP = 27;
    static final int CAT_Y = 63;
    static final int CAT_PER_PAGE = 6;
    static final int CEN_X = 138;
    static final int CEN_W = 276;
    static final int COL_X0 = 141;
    static final int COL_STEP = 93;
    static final int CARD_W = 84;
    static final int CARD_H = 90;
    static final int[] ROW_Y = {81, 180};
    static final int PAGER_W = 72;
    static final int DEMO_X = 423;
    static final int DEMO_W = 156;

    private CollectionPage() {}

    static int pageCount(@NotNull Snapshot snap) {
        return Math.max(1, (snap.cards().size() + PER_PAGE - 1) / PER_PAGE);
    }

    static int page(@NotNull Snapshot snap, @NotNull GuiState state) {
        return Math.min(state.page(), pageCount(snap) - 1);
    }

    static @NotNull List<Card> pageCards(@NotNull Snapshot snap, @NotNull GuiState state) {
        int from = page(snap, state) * PER_PAGE;
        return snap.cards().subList(Math.min(from, snap.cards().size()), Math.min(from + PER_PAGE, snap.cards().size()));
    }

    /** The card the right panel shows: the one clicked, or the first of the page. */
    static @Nullable Card selectedCard(@NotNull Snapshot snap, @NotNull GuiState state) {
        if (snap.cards().isEmpty()) return null;
        if (state.selected() != null) {
            for (Card c : snap.cards()) if (c.entry().id().equals(state.selected())) return c;
        }
        List<Card> page = pageCards(snap, state);
        return page.isEmpty() ? snap.cards().get(0) : page.get(0);
    }

    static @NotNull String categoryName(@NotNull Category c) {
        return Texts.t("gui.categoria." + c.id());
    }

    static int categoryPages() {
        return (Category.values().length + CAT_PER_PAGE - 1) / CAT_PER_PAGE;
    }

    static void draw(Painter p) {
        if (p.state.equipped()) {
            EquippedPage.draw(p);
            return;
        }
        Sheet s = p.sheet;
        Card sel = selectedCard(p.snap, p.state);
        if (p.state.category() == Category.TAG_ULTRA && !p.snap.tagRanks().isEmpty()) rankSelector(p);
        p.panel(Pages.LEFT, "v3_pn_ct");
        p.panel(CEN_X, "v3_pn_cen");
        p.panel(DEMO_X, "v3_pn_demo");
        if (p.state.collection() == null) categories(p);
        else collections(p, p.state.collection());
        center(p, sel);
        detail(p, sel);
    }

    private static void rankSelector(Painter p) {
        List<String> ranks = p.snap.tagRanks();
        int index = p.state.tagRank() == null ? -1 : ranks.indexOf(p.state.tagRank());
        String label = index < 0 ? Texts.t("gui.colecao.todos") : ranks.get(index).toUpperCase(Locale.ROOT);
        int x = Pages.tabsEnd() + Pages.TAB_GAP;
        int width = 140;
        String previous = index < 0 ? ranks.getLast() : index == 0 ? null : ranks.get(index - 1);
        String next = index + 1 == ranks.size() ? null : ranks.get(index + 1);
        Pages.arrow(p, Pages.TAB_Y, x, "esq", previous == null ? null : p.go(p.state.withTagRank(previous)));
        Pages.arrow(p, Pages.TAB_Y, x + width - Pages.ARROW, "dir", next == null ? null : p.go(p.state.withTagRank(next)));
        int labelWidth = width - 2 * (Pages.ARROW + 2);
        Widgets.tabs(p.sheet, Pages.TAB_Y, x + Pages.ARROW + 2, List.of(new Widgets.Tab(
                TextWidth.fit(Texts.t("gui.colecao.cargo", label), labelWidth - 8, false),
                null, null, labelWidth, true, null, null)), Pages.TAB_H, 0);
    }

    private static void categories(Painter p) {
        Sheet s = p.sheet;
        int owned = 0, total = 0;
        for (Snapshot.Count n : p.snap.counts().values()) { owned += n.owned(); total += n.total(); }
        s.centerAt(Pages.TOP + 6, Pages.LEFT + 4, Pages.LEFT + CAT_PANEL_W - 4, Texts.t("gui.colecao.progresso", owned, total), TEXT2);
        Widgets.button(s, CAT_Y, CAT_X, CAT_W, Widgets.Button.of(Widgets.Tone.VERDE, CAT_H),
                Texts.t("gui.colecao.equipados", p.snap.equipped().size()), p.go(p.state.withEquipped(true)), p.hint("equipados", p.snap.equipped().size()));
        int pages = categoryPages();
        int page = Math.min(p.state.categoryPage(), pages - 1);
        Category[] all = Category.values();
        for (int i = 0; i < CAT_PER_PAGE && page * CAT_PER_PAGE + i < all.length; i++) {
            Category c = all[page * CAT_PER_PAGE + i];
            Snapshot.Count count = p.snap.counts().get(c);
            boolean here = count == null || count.enabled();
            boolean on = c == p.state.category();
            String line = count == null ? "" : count.owned() + "/" + count.total();
            var hover = here ? p.hint("categoria", categoryName(c), line) : p.hint("categoria-off", categoryName(c), line);
            // a Tab: the open category is AZUL with no click, the others NEUTRO (a plain button without a click would be OFF)
            Widgets.tabs(s, CAT_Y + CAT_STEP * (1 + i), CAT_X, List.of(new Widgets.Tab(categoryName(c), null, null,
                    CAT_W, on, on ? null : p.go(p.state.withCategory(c)), on ? null : hover)), CAT_H, 0);
        }
        if (pages > 1) {
            Pages.pager(p, CAT_Y + CAT_STEP * (1 + CAT_PER_PAGE), CAT_X + 6, CAT_W - 12, page + 1, pages,
                    p.state.withCategoryPage(page - 1), p.state.withCategoryPage(page + 1));
        }
    }

    // The left panel of a collection: its progress, "Equipar coleção" and the collections in place of the categories.
    private static void collections(Painter p, String open) {
        Sheet s = p.sheet;
        s.centerAt(Pages.TOP + 6, Pages.LEFT + 4, Pages.LEFT + CAT_PANEL_W - 4,
                Texts.t("gui.colecao.progresso", p.snap.collection().owned(), p.snap.collection().total()), TEXT2);
        Widgets.button(s, CAT_Y, CAT_X, CAT_W, Widgets.Button.of(Widgets.Tone.VERDE, CAT_H), Texts.t("gui.colecao.equipar-colecao"),
                p.click(player -> p.actions.equipCollection(player, p.state, open)), p.hint("equipar-colecao"));
        List<String> ids = List.copyOf(p.snap.collections().keySet());
        int pages = Math.max(1, (ids.size() + CAT_PER_PAGE - 1) / CAT_PER_PAGE);
        int page = Math.min(p.state.categoryPage(), pages - 1);
        for (int i = 0; i < CAT_PER_PAGE && page * CAT_PER_PAGE + i < ids.size(); i++) {
            String id = ids.get(page * CAT_PER_PAGE + i);
            String name = p.snap.collections().get(id);
            boolean on = id.equals(open);
            Widgets.tabs(s, CAT_Y + CAT_STEP * (1 + i), CAT_X, List.of(new Widgets.Tab(TextWidth.fit(name, CAT_W - 6, false), null, null,
                    CAT_W, on, on ? null : p.go(p.state.withCollection(id)), on ? null : p.hint("colecao-item", name))), CAT_H, 0);
        }
        if (pages > 1) {
            Pages.pager(p, CAT_Y + CAT_STEP * (1 + CAT_PER_PAGE), CAT_X + 6, CAT_W - 12, page + 1, pages,
                    p.state.withCategoryPage(page - 1), p.state.withCategoryPage(page + 1));
        }
    }

    private static void center(Painter p, @Nullable Card sel) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        Snapshot snap = p.snap;
        int pages = pageCount(snap);
        int page = page(snap, st);
        // the filter row; the answer to the last action takes its place (two rows, whole words)
        int pagerX = CEN_X + CEN_W - 6 - PAGER_W;
        if (!Pages.notice2(p, Pages.TOP + 9, CEN_X + 6, pagerX - 6)) {
            // with collections there is a third button: less air in each, so the row still ends before the pager
            boolean selector = !snap.collections().isEmpty();
            int pad = selector ? 14 : 18;
            int todos = TextWidth.visible(Texts.t("gui.colecao.todos"), false) + pad;
            int adq = TextWidth.visible(Texts.t("gui.colecao.adquiridos"), false) + pad;
            List<Widgets.Tab> filters = new ArrayList<>(List.of(
                    new Widgets.Tab(Texts.t("gui.colecao.todos"), null, null, todos, !st.onlyOwned(), st.onlyOwned() ? p.go(st.withOnlyOwned(false)) : null,
                            st.onlyOwned() ? p.hint("filtro-todos") : null),
                    new Widgets.Tab(Texts.t("gui.colecao.adquiridos"), null, null, adq, st.onlyOwned(), st.onlyOwned() ? null : p.go(st.withOnlyOwned(true)),
                            st.onlyOwned() ? null : p.hint("filtro-adquiridos"))));
            if (selector) {
                boolean on = st.collection() != null;
                String text = Texts.t("gui.colecao.colecoes");
                filters.add(new Widgets.Tab(text, null, null, TextWidth.visible(text, false) + pad, on,
                        p.go(st.withCollection(on ? null : snap.collections().keySet().iterator().next())),
                        p.hint(on ? "sair-colecoes" : "colecoes")));
            }
            Widgets.tabs(s, Pages.TOP + 9, CEN_X + 6, filters, 18, selector ? 6 : 9);
            if (selector && st.collection() != null) {
                // a selected tab has no click in Widgets: this one is also the way back to the categories
                s.press(Pages.TOP + 9, CEN_X + 6 + todos + adq + 12, filters.getLast().width(), 18,
                        p.go(st.withCollection(null)), p.hint("sair-colecoes"));
            }
        }
        Pages.pager(p, Pages.TOP + 9, pagerX, PAGER_W, page + 1, pages, st.withPage(page - 1), st.withPage(page + 1));

        List<Card> cards = pageCards(snap, st);
        for (int i = 0; i < cards.size(); i++) {
            card(p, cards.get(i), COL_X0 + (i % 3) * COL_STEP, ROW_Y[i / 3], sel);
        }
        if (cards.isEmpty()) {
            String empty = !st.onlyOwned() ? "gui.colecao.vazio"
                    : st.collection() == null ? "gui.colecao.vazio-adquiridos" : "gui.colecao.vazio-colecao";
            s.centerAt(171, CEN_X + 4, CEN_X + CEN_W - 4, Texts.t(empty), DIM);
        }
    }

    // A catalog card on a plain slot: the thumbnail, the name, the rarity label and the state in words. The whole card
    // is the click area.
    private static void card(Painter p, Card card, int x, int y, @Nullable Card sel) {
        Sheet s = p.sheet;
        CatalogEntry e = card.entry();
        boolean on = sel != null && sel.entry().id().equals(e.id());
        s.plateAt(y, x, on ? "v3_carta_s_" + e.rarity().id() : "v3_carta");
        if (e.physical()) {
            s.pieceAt(y + 8, x + 2, p.samples.pieces(p.samples.cardId(e.id())), p.samples.cardId(e.id()));
        } else {
            s.plateAt(y + 8, x + 2, "v3_chat_80x36");
            Pages.chatLine(p, e, y + 17, x + 7, x + CARD_W - 7, 2);
        }
        Sheet.Style look = card.state() == OwnState.EQUIPPED ? GREEN : card.state() == OwnState.LOCKED ? TEXT2 : TEXT;
        // a name that needs two lines moves up and pushes the rarity and the state down
        boolean wraps = TextWidth.lines(e.name(), CARD_W - 6, false, 2).size() > 1;
        p.nameLines(y + (wraps ? 45 : 49), x + 3, x + CARD_W - 3, e.name(), look, 2);
        p.rarity(y + (wraps ? 65 : 61), x + (CARD_W - Painter.rarityWidth(s.art(), e.rarity())) / 2, e.rarity());
        s.centerAt(y + (wraps ? 77 : 75), x + 3, x + CARD_W - 3, TextWidth.fit(Pages.stateTitle(card.state()), CARD_W - 6, false), Pages.stateStyle(card.state()));
        s.hit(y, x, CARD_W, CARD_H, p.go(p.state.withSelected(e.id())), p.tips.entry(card, p.snap, on));
    }

    // The right panel: the demonstration of the chosen cosmetic, its name, rarity and state, and the
    // three buttons (Ver mais, Pré-visualizar, the action of the state).
    private static void detail(Painter p, @Nullable Card sel) {
        Sheet s = p.sheet;
        int x = DEMO_X + 5;
        int w = DEMO_W - 10;
        int top = Pages.TOP + 5;
        if (sel == null) {
            s.centerAt(top + 49, x, x + w, Texts.t("gui.loja.nada"), DIM);
            return;
        }
        CatalogEntry e = sel.entry();
        Pages.demo(p, e, x, top, w, 99);
        p.nameLines(top + 105, x, x + w, e.name(), TEXT_B, 2);
        int ry = top + 128;
        Pages.tagLine(p, sel, ry, x, x + w);
        Pages.moreButton(p, e, Pages.TOP + 153, x, w, 18);
        Pages.previewButton(p, e, Pages.TOP + 180, x, w, 18);
        Pages.actionButton(p, Pages.action(p, sel), Pages.TOP + 207, x, w, 18);
    }
}
