package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;

import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * The Loja (CMN-05): the four pieces of the day as cards, the chosen one big on the left. "Comprar" asks in the same
 * button ({@code state.confirm()} is the question, with the price it showed) and "Confirmar" charges.
 */
final class ShopPage {

    static final int CARD_W = 68;
    static final int CARD_H = 60;
    static final int[] CARD_Y = {27, 90}; // on the 9-px grid: what is painted is what is clicked
    static final int BUY_Y = 153;

    private ShopPage() {}

    static void draw(Painter p) {
        Sheet s = p.sheet;
        VisualPage.header(p);
        List<Card> products = p.snap.products();
        Card sel = Pages.selectedProduct(p.snap, p.state);
        VisualPage.stage(p, sel);
        s.plateAt(VisualPage.PANEL_Y, VisualPage.RIGHT_X, "v4_lado");
        if (sel == null) {
            s.centerAt(CARD_Y[0] + 50, VisualPage.RIGHT_X, VisualPage.W - 1, Texts.t("gui.loja.vazia"), DIM);
            return;
        }
        // shortcut: the rotation has four pieces (shop.yml size); a bigger manual selection shows its first four
        for (int i = 0; i < Math.min(4, products.size()); i++) card(p, products.get(i), i, products.get(i) == sel);
        button(p, sel);
    }

    private static void card(Painter p, Card card, int i, boolean selected) {
        Sheet s = p.sheet;
        CatalogEntry e = card.entry();
        int x = VisualPage.SLOT_X[i % 2];
        int y = CARD_Y[i / 2];
        s.plateAt(y, x, (selected ? "v4_lojas_" : "v4_loja_") + e.rarity().id());
        String thumb = p.samples.thumbId(e.id());
        s.pieceAt(y + 6, x + (CARD_W - VisualPage.PIECE_W) / 2, p.samples.pieces(thumb), thumb);
        if (card.state() == OwnState.LOCKED) {
            int left = x + (CARD_W - Painter.priceWidth(e.price())) / 2;
            p.price(y + 47, left, e.price(), F_CASH);
        } else {
            s.centerAt(y + 47, x, x + CARD_W, Texts.t("gui.loja.ja-tem"), F_GREEN);
        }
        s.hit(CARD_Y[i / 2], x, CARD_W, 63,
                p.go(p.state.withShopIndex(p.snap.products().indexOf(card))), p.tips.entry(card, p.snap, selected));
    }

    private static void button(Painter p, Card sel) {
        CatalogEntry e = sel.entry();
        GuiState st = p.state;
        Confirm asked = st.confirm();
        boolean armed = asked != null && asked.id().equals(e.id());
        String refusal = sel.state() != OwnState.LOCKED ? "gui.loja.ja-tem"
                : p.snap.balance() < e.price() ? "gui.loja.sem-saldo" : null;
        if ("gui.loja.sem-saldo".equals(refusal) && Pages.cashUrl() != null) { // the way to top up
            Pages.actionButton(p, Pages.action(p, sel), BUY_Y, 236, 138, 18);
            return;
        }
        if (refusal != null) {
            Widgets.button(p.sheet, BUY_Y, 236, 138, Widgets.Button.of(Widgets.Tone.OFF, 18), Texts.t(refusal), null, null);
            return;
        }
        Widgets.button(p.sheet, BUY_Y, 236, 138, Widgets.Button.of(armed ? Widgets.Tone.DOURADO : Widgets.Tone.VERDE, 18),
                Texts.t(armed ? "gui.loja.confirmar" : "gui.loja.comprar"),
                armed ? p.click(player -> p.actions.confirm(player, st)) : p.go(st.withConfirm(Confirm.buy(e.id(), e.name(), e.price()))),
                null);
    }
}
