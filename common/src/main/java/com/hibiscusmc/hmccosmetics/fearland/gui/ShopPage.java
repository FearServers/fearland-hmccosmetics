package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * The Loja (CDR-04, CDR-05): the rotation strip (title, time left, progress bar, pager when the selection has more than
 * four), the products two by two on rarity showcases, and the Destaque of the one chosen on the right with its actions.
 * Buying goes through a confirmation (CDR-16).
 */
final class ShopPage {

    static final int PER_PAGE = 4;
    static final int STRIP_Y = Pages.TOP;
    static final int STRIP_H = 18;
    static final int[] CARD_X = {5, 113};
    static final int[] CARD_Y = {41, 109};
    static final int CARD_W = 106;
    static final int CARD_H = 66;
    static final int DEST_X = 222;
    static final int DEST_Y = 41;
    static final int DEST_W = 153;
    static final int PAGER_W = 70;

    private ShopPage() {}

    /** Another page of the shop, with its first product selected (the detail never shows one that is not on the page). */
    static @NotNull GuiState toPage(@NotNull GuiState st, int page) {
        int p = Math.max(0, page);
        return st.withPage(p).withShopIndex(p * PER_PAGE);
    }

    static int pageCount(@NotNull Snapshot snap) {
        return Math.max(1, (snap.products().size() + PER_PAGE - 1) / PER_PAGE);
    }

    static int page(@NotNull Snapshot snap, @NotNull GuiState state) {
        return Math.min(state.page(), pageCount(snap) - 1);
    }

    static void draw(Painter p) {
        Sheet s = p.sheet;
        Snapshot snap = p.snap;
        Showcase show = snap.showcase();
        Card sel = Pages.selectedProduct(snap, p.state);
        int selected = Math.min(Math.max(p.state.shopIndex(), 0), Math.max(0, snap.products().size() - 1));

        s.base(5, "v2_pn_faixa");
        s.base(DEST_X, "v2_pn_dest");
        strip(p, show);

        List<Card> products = snap.products();
        int first = page(snap, p.state) * PER_PAGE;
        for (int i = 0; i < PER_PAGE && first + i < products.size(); i++) {
            card(p, products.get(first + i), i, first + i == selected);
        }
        if (products.isEmpty()) {
            s.centerAt(80, 5, DEST_X - 4, Texts.t("gui.loja.vazia"), F_DIM);
        }
        detail(p, sel);
    }

    private static void strip(Painter p, Showcase show) {
        Sheet s = p.sheet;
        int pages = pageCount(p.snap);
        int pager = pages > 1 ? PAGER_W + 6 : 0;
        int ty = STRIP_Y + 5;
        int bx = 11; // where the bar may start: after the title and the time left, never over them
        if (!Pages.notice(p, ty, 11, 371 - pager)) {
            int w = s.textAt(ty, 11, Texts.t("gui.loja.titulo"), F_TEXT_B);
            bx = 11 + w + 8;
            if (show == null) {
                s.textAt(ty, bx, Texts.t("gui.loja.sem-selecao"), F_DIM);
            } else {
                String left = Texts.t("gui.loja.renova", Format.hoursMinutes(Duration.between(p.snap.now(), show.end())));
                bx += s.textAt(ty, bx, left, F_TEXT2) + 8;
            }
        } else {
            bx = 371 - pager;
        }
        if (show != null && 371 - pager - bx >= 30) {
            Widgets.bar(s, STRIP_Y + 6, bx, 371 - pager - bx, show.progress(p.snap.now()), Widgets.BarColor.VERDE);
        }
        if (pages > 1) {
            int page = page(p.snap, p.state);
            Widgets.pager(s, STRIP_Y + 1, 371 - PAGER_W, PAGER_W, page + 1, pages,
                    p.go(toPage(p.state, page - 1)), p.go(toPage(p.state, page + 1)));
        }
    }

    // A product card: the real thumbnail (or its message) on its rarity showcase with the rarity label over its top
    // left and the price (or the state) over its bottom right, both on later lines than the thumbnail so they draw
    // above it, and the name below in up to two lines.
    private static void card(Painter p, Card card, int i, boolean selected) {
        Sheet s = p.sheet;
        CatalogEntry e = card.entry();
        int x = CARD_X[i % 2];
        int y = CARD_Y[i / 2];
        s.base(x, "v2_pn_lc" + (i / 2) + (selected ? "s" : ""));
        s.plateAt(y + 3, x + 4, "v2_vloja_" + e.rarity().id());
        if (e.physical()) {
            s.pieceAt(y + 4, x + 13, p.samples.pieces(), p.samples.cardId(e.id()));
        } else {
            Pages.chatLine(p, e, y + 12, x + 9, x + CARD_W - 9, 3);
        }
        p.rarity(y + 13, x + 8, e.rarity());
        tag(p, card, e, y + 28, x + 4 + 98 - 3);
        p.nameLines(y + 43, x + 3, x + CARD_W - 3, e.name(), F_TEXT, 2);
        s.hit(y, x, CARD_W, CARD_H, p.go(p.state.withShopIndex(p.snap.products().indexOf(card))), p.tips.entry(e, card.state(), p.snap.symbol()));
    }

    /** The price (or the state) on a dark tag whose right edge is at {@code right}, its top at {@code y}. */
    private static void tag(Painter p, Card card, CatalogEntry e, int y, int right) {
        Sheet s = p.sheet;
        s.plateAt(y, right - 60, "v2_tag");
        if (card.state() == OwnState.LOCKED) {
            if (e.sold()) p.priceRight(y + 1, right - 4, e.price(), p.snap.balance() >= e.price() ? F_CASH : F_RED);
            else s.rightAt(y + 1, right - 56, right - 4, Texts.t("gui.estado.bloqueado"), F_DIM);
        } else {
            s.rightAt(y + 1, right - 56, right - 4, Pages.stateTitle(card.state()), F_GREEN);
        }
    }

    private static void detail(Painter p, Card sel) {
        Sheet s = p.sheet;
        int x = DEST_X + 4;
        int w = DEST_W - 8;
        if (sel == null) {
            s.plateAt(DEST_Y + 2, x, "v2_vdest_comum");
            s.centerAt(DEST_Y + 40, x, x + w, Texts.t("gui.loja.nada"), F_DIM);
            return;
        }
        CatalogEntry e = sel.entry();
        s.plateAt(DEST_Y + 2, x, "v2_vdest_" + e.rarity().id());
        Pages.demo(p, e, x, DEST_Y + 2, w, 76);
        p.rarity(DEST_Y + 2 + 76 - 12, x + 3, e.rarity());
        tag(p, sel, e, DEST_Y + 2 + 76 - 13, x + w - 3);
        int ry = DEST_Y + 2 + 76 + 4;
        p.nameLines(ry, x, x + w, e.name(), Pages.rarityStyle(e), 2);
        Pages.previewButton(p, e, ry + 21, x, w, 16);
        Pages.actionButton(p, Pages.action(p, sel), ry + 21 + 17, x, w, 16);
    }
}
