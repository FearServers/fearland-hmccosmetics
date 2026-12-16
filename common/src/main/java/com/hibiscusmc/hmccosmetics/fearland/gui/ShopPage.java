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
 * four), the products two by two on plain cards, and the large Destaque of the one chosen on the right with its name,
 * rarity, price, description and actions. Buying goes through a confirmation (CDR-16).
 */
final class ShopPage {

    static final int PER_PAGE = 4;
    static final int STRIP_Y = Pages.TOP;
    static final int STRIP_H = 18;
    static final int[] CARD_X = {10, 175};
    static final int[] CARD_Y = {72, 180};
    static final int CARD_W = 156;
    static final int CARD_H = 99;
    static final int DEST_X = 340;
    static final int DEST_Y = 72;
    static final int DEST_W = 239;
    static final int PAGER_W = 72;
    private static final int STRIP_END = Pages.RIGHT - 4;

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

        p.panel(Pages.LEFT, "v3_pn_faixa");
        p.panel(DEST_X, "v3_pn_dest");
        strip(p, show);

        List<Card> products = snap.products();
        int first = page(snap, p.state) * PER_PAGE;
        for (int i = 0; i < PER_PAGE && first + i < products.size(); i++) {
            card(p, products.get(first + i), i, first + i == selected);
        }
        if (products.isEmpty()) {
            s.centerAt(171, Pages.LEFT, DEST_X - 9, Texts.t("gui.loja.vazia"), F_DIM);
        }
        detail(p, sel);
    }

    private static void strip(Painter p, Showcase show) {
        Sheet s = p.sheet;
        int pages = pageCount(p.snap);
        int pager = pages > 1 ? PAGER_W + 12 : 0;
        int ty = STRIP_Y + 5;
        int from = Pages.LEFT + 8;
        int bx = from; // where the bar may start: after the title and the time left, never over them
        if (!Pages.notice(p, ty, from, STRIP_END - pager)) {
            int w = s.textAt(ty, from, Texts.t("gui.loja.titulo"), TEXT_B);
            bx = from + w + 12;
            if (show == null) {
                s.textAt(ty, bx, Texts.t("gui.loja.sem-selecao"), DIM);
            } else {
                String left = Texts.t("gui.loja.renova", Format.hoursMinutes(Duration.between(p.snap.now(), show.end())));
                bx += s.textAt(ty, bx, left, TEXT2) + 12;
            }
        } else {
            bx = STRIP_END - pager;
        }
        if (show != null && STRIP_END - pager - bx >= 30) {
            Widgets.bar(s, STRIP_Y + 6, bx, STRIP_END - pager - bx, show.progress(p.snap.now()), Widgets.BarColor.VERDE);
        }
        if (pages > 1) {
            int page = page(p.snap, p.state);
            Pages.pager(p, STRIP_Y, STRIP_END - PAGER_W, PAGER_W, page + 1, pages, toPage(p.state, page - 1), toPage(p.state, page + 1));
        }
    }

    // A product card: the sample (or its chat box) alone on the plain card, then the rarity label and the price (or the
    // state), then the name in one line.
    private static void card(Painter p, Card card, int i, boolean selected) {
        Sheet s = p.sheet;
        CatalogEntry e = card.entry();
        int x = CARD_X[i % CARD_X.length];
        int y = CARD_Y[i / CARD_X.length];
        p.panel(x, "v3_pn_lc" + (i / CARD_X.length) + (selected ? "s" : ""));
        if (e.physical()) {
            s.pieceAt(y + 3, x + (CARD_W - SampleArt.SAMPLE_W) / 2, p.samples.pieces(), p.samples.sampleId(e.id()));
        } else {
            s.plateAt(y + 3, x + 6, "v3_chat_144x72");
            Pages.chatLine(p, e, y + 27, x + 12, x + CARD_W - 12, 3);
        }
        p.rarity(y + 76, x + 6, e.rarity());
        status(p, card, e, y + 76, x + CARD_W - 8);
        p.nameLines(y + 87, x + 6, x + CARD_W - 6, e.name(), TEXT, 1);
        s.hit(y, x, CARD_W, CARD_H, p.go(p.state.withShopIndex(p.snap.products().indexOf(card))), p.tips.entry(e, card.state(), p.snap.symbol()));
    }

    /** The price (or the state) with its right edge at {@code right}. */
    private static void status(Painter p, Card card, CatalogEntry e, int y, int right) {
        if (card.state() == OwnState.LOCKED) {
            if (e.sold()) p.priceRight(y, right, e.price(), p.snap.balance() >= e.price() ? CASH : RED);
            else p.sheet.rightAt(y, right - 46, right, Texts.t("gui.estado.bloqueado"), DIM);
        } else {
            p.sheet.rightAt(y, right - 46, right, Pages.stateTitle(card.state()), GREEN);
        }
    }

    private static void detail(Painter p, Card sel) {
        Sheet s = p.sheet;
        int x = DEST_X + 10;
        int w = DEST_W - 20;
        if (sel == null) {
            s.centerAt(DEST_Y + 90, x, x + w, Texts.t("gui.loja.nada"), DIM);
            return;
        }
        CatalogEntry e = sel.entry();
        Pages.demo(p, e, x, DEST_Y + 9, w, 90);
        s.centerAt(DEST_Y + 105, x, x + w, TextWidth.fit(e.name(), w, true), TEXT_B);
        p.rarity(DEST_Y + 118, x, e.rarity());
        status(p, sel, e, DEST_Y + 118, x + w);
        if (!e.description().isBlank()) {
            List<String> lines = TextWidth.lines(e.description(), w, false, 2);
            for (int i = 0; i < lines.size(); i++) s.centerAt(DEST_Y + 133 + i * 10, x, x + w, lines.get(i), TEXT2);
        }
        int half = (w - 9) / 2;
        Pages.moreButton(p, e, DEST_Y + 153, x, half, 18);
        Pages.previewButton(p, e, DEST_Y + 153, x + half + 9, w - half - 9, 18);
        Pages.actionButton(p, Pages.action(p, sel), DEST_Y + 180, x, w, 18);
    }
}
