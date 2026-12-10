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
    static final int CAT_X = 5;
    static final int CAT_W = 80;
    static final int CAT_H = 14;
    static final int CEN_X = 88;
    static final int CEN_W = 175;
    static final int COL_X0 = 90;
    static final int COL_STEP = 86;
    static final int CARD_W = 84;
    static final int CARD_H = 58;
    static final int[] ROW_Y = {38, 99};
    static final int PAGER_Y = 158;
    static final int PAGER_W = 76;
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

    static void draw(Painter p) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        Snapshot snap = p.snap;
        Card sel = selectedCard(snap, st);
        s.base(CEN_X, "v2_pn_cen");
        s.base(DEMO_X, "v2_pn_demo");
        categories(p);
        center(p, sel);
        detail(p, sel);
    }

    private static void categories(Painter p) {
        int y = Pages.TOP;
        int owned = 0, total = 0;
        for (Snapshot.Count n : p.snap.counts().values()) { owned += n.owned(); total += n.total(); }
        for (Category c : Category.values()) {
            Snapshot.Count count = p.snap.counts().get(c);
            boolean here = count == null || count.enabled();
            String hover = categoryName(c) + (count == null ? "" : " · " + count.owned() + "/" + count.total())
                    + (here ? "" : " · " + Texts.t("gui.motivo.indisponivel-aqui")) + " · " + Texts.t("gui.colecao.progresso", owned, total);
            boolean on = c == p.state.category();
            Widgets.button(p.sheet, y, CAT_X, CAT_W, Widgets.Button.of(on ? Widgets.Tone.AZUL : Widgets.Tone.NEUTRO, CAT_H),
                    p.sheet.art(), "v2_ic_" + c.id().replace('-', '_'), categoryName(c),
                    on ? null : p.go(p.state.withCategory(c)), p.tip(hover));
            y += CAT_H;
        }
    }

    private static void center(Painter p, @Nullable Card sel) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        Snapshot snap = p.snap;
        Snapshot.Count count = snap.counts().get(st.category());
        // the filter row; the answer to the last action takes its place (two rows, whole words)
        if (!Pages.notice2(p, Pages.TOP, CEN_X + 4, CEN_X + CEN_W - 4)) {
            List<Widgets.Tab> filters = List.of(
                    new Widgets.Tab(Texts.t("gui.colecao.todos"), null, null, 38, !st.onlyOwned(), st.onlyOwned() ? p.go(st.withOnlyOwned(false)) : null),
                    new Widgets.Tab(Texts.t("gui.colecao.adquiridos"), null, null, 62, st.onlyOwned(), st.onlyOwned() ? null : p.go(st.withOnlyOwned(true))));
            Widgets.tabs(s, Pages.TOP + 1, CEN_X + 3, filters, 14, 2);
            int owned = 0, total = 0;
            for (Snapshot.Count n : snap.counts().values()) { owned += n.owned(); total += n.total(); }
            Widgets.bar(s, Pages.TOP + 5, CEN_X + 108, 24, total == 0 ? 0 : (double) owned / total, Widgets.BarColor.VERDE);
            s.rightAt(Pages.TOP + 4, CEN_X + 134, CEN_X + CEN_W - 4, owned + "/" + total, F_GOLD);
        }

        List<Card> cards = pageCards(snap, st);
        for (int i = 0; i < cards.size(); i++) {
            card(p, cards.get(i), COL_X0 + (i % 2) * COL_STEP, ROW_Y[i / 2], sel);
        }
        if (cards.isEmpty()) {
            s.centerAt(80, CEN_X + 4, CEN_X + CEN_W - 4, st.onlyOwned() ? Texts.t("gui.colecao.vazio-adquiridos") : Texts.t("gui.colecao.vazio"), F_DIM);
        }
        int pages = pageCount(snap);
        int page = page(snap, st);
        if (count != null) s.textAt(PAGER_Y + 4, CEN_X + 6, categoryName(st.category()) + " " + count.owned() + "/" + count.total(), F_GOLD);
        Widgets.pager(s, PAGER_Y, CEN_X + CEN_W - 4 - PAGER_W, PAGER_W, page + 1, pages,
                p.go(st.withPage(page - 1)), p.go(st.withPage(page + 1)));
    }

    // A catalog card: the thumbnail on its rarity plate with the rarity label and the state dot over it (on later lines
    // than the thumbnail, so they draw above it), the name below in up to two lines.
    private static void card(Painter p, Card card, int x, int y, @Nullable Card sel) {
        Sheet s = p.sheet;
        CatalogEntry e = card.entry();
        boolean on = sel != null && sel.entry().id().equals(e.id());
        s.plateAt(y, x, "v2_vcard_" + e.rarity().id() + (on ? "_s" : ""));
        if (e.physical()) {
            s.pieceAt(y + 1, x + 2, p.samples.pieces(), p.samples.cardId(e.id()));
        } else {
            Pages.chatLine(p, e, y + 21, x + 6, x + CARD_W - 6, 2);
        }
        p.rarity(y + 10, x + 3, e.rarity());
        s.artAt(y + 11, x + CARD_W - 11, Pages.stateDot(card.state()));
        Sheet.Style look = card.state() == OwnState.LOCKED ? F_TEXT2 : F_TEXT;
        p.nameLines(y + 40, x + 1, x + CARD_W - 1, e.name(), look, 2);
        s.hit(y, x, CARD_W, y < 90 ? 61 : 54, p.go(p.state.withSelected(e.id())), p.tips.entry(e, card.state(), p.snap.symbol()));
    }

    private static void detail(Painter p, @Nullable Card sel) {
        Sheet s = p.sheet;
        int x = DEMO_X + 2;
        int w = 106;
        if (sel == null) {
            s.plateAt(Pages.TOP + 3, x, "v2_vdemo_comum");
            s.centerAt(Pages.TOP + 40, x, x + w, Texts.t("gui.loja.nada"), F_DIM);
            return;
        }
        CatalogEntry e = sel.entry();
        s.plateAt(Pages.TOP + 3, x, "v2_vdemo_" + e.rarity().id());
        Pages.demo(p, e, x, Pages.TOP + 3, w, 76);
        // who wears it: the player's nick over the showcase (a later line than the sample, so above it)
        if (p.snap.nick() != null) s.textAt(Pages.TOP + 9, x + 4, TextWidth.fit(p.snap.nick(), w - 8, false), F_TEXT);
        p.nameLines(Pages.TOP + 83, x, x + w, e.name(), Pages.rarityStyle(e), 2);
        int ry = Pages.TOP + 102;
        p.rarity(ry, x, e.rarity());
        if (sel.state() == OwnState.LOCKED && e.sold()) {
            p.priceRight(ry, x + w, e.price(), p.snap.balance() >= e.price() ? F_CASH : F_RED);
        } else {
            s.rightAt(ry, x + 60, x + w, Pages.stateTitle(sel.state()), Pages.stateStyle(sel.state()));
        }
        Pages.previewButton(p, e, Pages.TOP + 114, x, w, 16);
        Pages.actionButton(p, Pages.action(p, sel), Pages.TOP + 132, x, w, 16);
    }
}
