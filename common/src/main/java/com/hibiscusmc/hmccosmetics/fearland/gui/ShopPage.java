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
    static final int[] CARD_Y = {26, 88};
    // the client only clicks whole 9-px lines: at most 4 px off the drawing
    private static final int[] HIT_Y = {27, 90};
    private static final int[] HIT_H = {63, 54};

    private ShopPage() {}

    static void draw(Painter p) {
        Sheet s = p.sheet;
        VisualPage.header(p);
        List<Card> products = p.snap.products();
        Card sel = Pages.selectedProduct(p.snap, p.state);
        VisualPage.stage(p, sel);
        s.plateAt(VisualPage.PANEL_Y, VisualPage.RIGHT_X, "v5_painel_148");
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
        s.plateAt(y, x, "v5_c68x60" + (selected ? "s_" : "_") + e.rarity().id());
        String thumb = p.samples.thumbId(e.id());
        s.pieceAt(y + 6, x + (CARD_W - VisualPage.PIECE_W) / 2, p.samples.pieces(thumb), thumb);
        if (card.state() == OwnState.LOCKED) {
            VisualPage.centred(s, y + 48, x + CARD_W / 2, Widgets.cash(e.price()), VisualPage.CAPSULE);
        } else {
            VisualPage.centred(s, y + 48, x + CARD_W / 2, Texts.t("gui.loja.ja-tem"), F_GREEN);
        }
        s.hit(HIT_Y[i / 2], x, CARD_W, HIT_H[i / 2],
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
            Pages.actionButton(p, Pages.action(p, sel), VisualPage.OFF_Y, 236, 138, 18); // not in the reference
            return;
        }
        if (refusal != null) {
            VisualPage.button(p, VisualPage.BOTTOM_Y, 236, 138, Widgets.Tone.OFF, Texts.t(refusal), null, null);
            return;
        }
        VisualPage.button(p, VisualPage.BOTTOM_Y, 236, 138, armed ? Widgets.Tone.DOURADO : Widgets.Tone.VERDE,
                Texts.t(armed ? "gui.loja.confirmar" : "gui.loja.comprar"),
                armed ? p.click(player -> p.actions.confirm(player, st)) : p.go(st.withConfirm(Confirm.buy(e.id(), e.name(), e.price()))),
                null);
    }
}
