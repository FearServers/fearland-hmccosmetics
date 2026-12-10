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

import java.util.List;
import java.util.Locale;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * The Coleção (CDR-06..09): the eleven categories as a stack of buttons with their icon, the catalog of the open one
 * two by two (thumbnail above name, rarity and state) with a pager and the Todos/Adquiridos filter, and the
 * demonstration of the chosen cosmetic on the right with its actions.
 */
final class CollectionPage {

    static final int PER_PAGE = 4;
    /** The categories panel (left): Equipados first, then this many categories a page. */
    static final int CAT_PANEL_W = 86;
    static final int CAT_X = 8;
    static final int CAT_W = 80;
    static final int CAT_H = 14;
    static final int CAT_Y = 35;
    static final int CAT_PER_PAGE = 7;
    static final int CEN_X = 93;
    static final int CEN_W = 170;
    static final int COL_X0 = 95;
    static final int COL_STEP = 84;
    static final int CARD_W = 82;
    static final int CARD_H = 67;
    static final int[] ROW_Y = {38, 108};
    static final int PAGER_W = 56;
    static final int DEMO_X = 265;
    static final int DEMO_W = 110;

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
        s.base(5, "v2_pn_ct");
        s.base(CEN_X, "v2_pn_cen");
        s.base(DEMO_X, "v2_pn_demo");
        categories(p);
        center(p, sel);
        detail(p, sel);
    }

    private static void categories(Painter p) {
        Sheet s = p.sheet;
        int owned = 0, total = 0;
        for (Snapshot.Count n : p.snap.counts().values()) { owned += n.owned(); total += n.total(); }
        s.centerAt(Pages.TOP + 4, 7, CAT_PANEL_W + 3, Texts.t("gui.colecao.progresso", owned, total), TEXT2);
        // no icon and 2 px wider than the categories: "Equipados (12)" is 73 px and is never cut
        Widgets.button(s, CAT_Y, CAT_X - 1, CAT_W + 2, Widgets.Button.of(Widgets.Tone.VERDE, CAT_H),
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
            Widgets.tabs(s, CAT_Y + CAT_H * (1 + i), CAT_X, List.of(new Widgets.Tab(categoryName(c), "v2_ic_" + c.id().replace('-', '_'), s.art(),
                    CAT_W, on, on ? null : p.go(p.state.withCategory(c)), on ? null : hover)), CAT_H, 0);
        }
        if (pages > 1) {
            Widgets.pager(s, CAT_Y + CAT_H * (1 + CAT_PER_PAGE) + 3, CAT_X + 4, CAT_W - 8, page + 1, pages,
                    p.go(p.state.withCategoryPage(page - 1)), p.go(p.state.withCategoryPage(page + 1)));
        }
    }

    private static void center(Painter p, @Nullable Card sel) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        Snapshot snap = p.snap;
        int pages = pageCount(snap);
        int page = page(snap, st);
        // the filter row; the answer to the last action takes its place (two rows, whole words)
        int pagerX = CEN_X + CEN_W - 4 - PAGER_W;
        if (!Pages.notice2(p, Pages.TOP + 3, CEN_X + 4, pagerX - 4)) {
            int todos = TextWidth.visible(Texts.t("gui.colecao.todos"), false) + 10;
            int adq = TextWidth.visible(Texts.t("gui.colecao.adquiridos"), false) + 10;
            List<Widgets.Tab> filters = List.of(
                    new Widgets.Tab(Texts.t("gui.colecao.todos"), null, null, todos, !st.onlyOwned(), st.onlyOwned() ? p.go(st.withOnlyOwned(false)) : null,
                            st.onlyOwned() ? p.hint("filtro-todos") : null),
                    new Widgets.Tab(Texts.t("gui.colecao.adquiridos"), null, null, adq, st.onlyOwned(), st.onlyOwned() ? null : p.go(st.withOnlyOwned(true)),
                            st.onlyOwned() ? null : p.hint("filtro-adquiridos")));
            Widgets.tabs(s, Pages.TOP + 1, CEN_X + 3, filters, 14, 2);
        }
        Widgets.pager(s, Pages.TOP, pagerX, PAGER_W, page + 1, pages,
                p.go(st.withPage(page - 1)), p.go(st.withPage(page + 1)));

        List<Card> cards = pageCards(snap, st);
        for (int i = 0; i < cards.size(); i++) {
            card(p, cards.get(i), COL_X0 + (i % 2) * COL_STEP, ROW_Y[i / 2], sel);
        }
        if (cards.isEmpty()) {
            s.centerAt(80, CEN_X + 4, CEN_X + CEN_W - 4, st.onlyOwned() ? Texts.t("gui.colecao.vazio-adquiridos") : Texts.t("gui.colecao.vazio"), DIM);
        }
    }

    // A catalog card: the thumbnail on its rarity showcase, then a row with the rarity label and the state dot (equipped
    // is green), then the name in up to two lines. The whole card is the click area.
    private static void card(Painter p, Card card, int x, int y, @Nullable Card sel) {
        Sheet s = p.sheet;
        CatalogEntry e = card.entry();
        boolean on = sel != null && sel.entry().id().equals(e.id());
        s.plateAt(y, x, "v2_vcard_" + e.rarity().id() + (on ? "_s" : ""));
        if (e.physical()) {
            s.pieceAt(y + 1, x + 1, p.samples.pieces(), p.samples.cardId(e.id()));
        } else {
            Pages.chatLine(p, e, y + 10, x + 6, x + CARD_W - 6, 2);
        }
        p.rarity(y + 40, x + 1, e.rarity());
        s.artAt(y + 41, x + CARD_W - 9, Pages.stateDot(card.state()));
        Sheet.Style look = card.state() == OwnState.EQUIPPED ? GREEN : card.state() == OwnState.LOCKED ? TEXT2 : TEXT;
        p.nameLines(y + 52, x + 1, x + CARD_W - 1, e.name(), look, 1);
        s.hit(y, x, CARD_W, CARD_H - 2, p.go(p.state.withSelected(e.id())), p.tips.entry(e, card.state(), p.snap.symbol()));
    }

    // The right panel: the demonstration of the chosen cosmetic on its showcase, its name, rarity and state, and the
    // three buttons (Ver mais, Pré-visualizar, the action of the state).
    private static void detail(Painter p, @Nullable Card sel) {
        Sheet s = p.sheet;
        int x = DEMO_X + 2;
        int w = 106;
        int top = Pages.TOP + 2;
        if (sel == null) {
            s.plateAt(top, x, "v2_vdemo_comum");
            s.centerAt(top + 37, x, x + w, Texts.t("gui.loja.nada"), F_DIM);
            return;
        }
        CatalogEntry e = sel.entry();
        s.plateAt(top, x, "v2_vdemo_" + e.rarity().id());
        Pages.demo(p, e, x, top, w, 76);
        p.nameLines(top + 79, x, x + w, e.name(), TEXT_B, 2);
        int ry = top + 99;
        p.rarity(ry, x, e.rarity());
        if (sel.state() == OwnState.LOCKED && e.sold()) {
            p.priceRight(ry, x + w - 5, e.price(), p.snap.balance() >= e.price() ? CASH : RED);
        } else {
            s.rightAt(ry, x + 38, x + w - 5, Pages.stateTitle(sel.state()), Pages.stateStyle(sel.state()));
        }
        Pages.moreButton(p, e, ry + 11, x, w, 14);
        Pages.previewButton(p, e, ry + 25, x, w, 14);
        Pages.actionButton(p, Pages.action(p, sel), ry + 39, x, w, 14);
    }
}
