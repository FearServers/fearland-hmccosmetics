package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * The Loja: the current showcase. A banner on the left (VITRINE ATUAL, the selection number, the time left, the
 * progress bar and the timeline AGORA / A SEGUIR / EM BREVE, whose next selections stay secret), two by two product
 * cards below it, and a single right panel for the product clicked.
 */
final class ShopPage {

    static final int BANNER_X = 7;
    static final int BANNER_Y = 45;
    static final int RIGHT_X = 283;
    static final int RIGHT_W = 130;
    static final int CARD_X0 = 7;
    static final int CARD_STEP_X = 138;
    static final int CARD_Y0 = 113;
    static final int CARD_STEP_Y = 63; // 7 lines: two rows never share a click line
    static final int CARD_W = 134;
    static final int CARD_H = 52;
    /** The track of the bar holds this many segments of 4 px. */
    static final int SEGMENTS = 64;
    /** The x of the three timeline nodes, from the banner's left. */
    private static final int[] NODES = {51, 138, 225};

    private ShopPage() {}

    /** How many of the 64 segments are lit for a showcase at {@code now}. */
    static int litSegments(@NotNull Showcase showcase, @NotNull Instant now) {
        return (int) Math.round(showcase.progress(now) * SEGMENTS);
    }

    static void draw(Painter p) {
        Sheet s = p.sheet;
        Snapshot snap = p.snap;
        Showcase show = snap.showcase();
        Card sel = Pages.selectedProduct(snap, p.state);

        s.base(BANNER_X, "loja_banner");
        s.base(RIGHT_X, "loja_dir");
        s.base(RIGHT_X + 10, "amo_loj_" + (sel == null ? "comum" : sel.entry().rarity().id()));

        banner(p, show);

        List<Card> products = snap.products();
        for (int i = 0; i < Math.min(4, products.size()); i++) {
            card(p, products.get(i), i, i == Math.min(Math.max(p.state.shopIndex(), 0), products.size() - 1));
        }
        if (products.isEmpty()) {
            s.centerAt(150, BANNER_X + 4, BANNER_X + 268, "A vitrine está vazia de momento.", F_DIM);
        }
        detail(p, sel);
    }

    private static void banner(Painter p, Showcase show) {
        Sheet s = p.sheet;
        int x = BANNER_X;
        int y = BANNER_Y;
        p.text(y + 4, x + 8, "VITRINE ATUAL", F_GOLD_B);
        if (show == null) {
            p.text(y + 13, x + 8, "Sem seleção ativa", F_DIM);
            return;
        }
        String left = "Termina em " + Format.hoursMinutes(Duration.between(p.snap.now(), show.end()));
        s.rightAt(y + 4, x + 120, x + 264, left, F_TEXT2);
        String number = show.number() < 10 ? "0" + show.number() : Long.toString(show.number());
        int n = show.products().size();
        p.text(y + 13, x + 8, "Seleção " + number + " · " + n + (n == 1 ? " cosmético disponível" : " cosméticos disponíveis"), F_DIM);

        // the bar: 64 segments of 4 px, filled left to right with pieces of 32, 16, ..., 1 segments
        int lit = litSegments(show, p.snap.now());
        int sx = x + 9;
        for (int k = 32; k >= 1; k >>= 1) {
            if (lit >= k) {
                s.base(sx, "seg_" + k);
                sx += 4 * k;
                lit -= k;
            }
        }

        // the timeline AGORA / A SEGUIR / EM BREVE: the labels under the nodes; the next selections are never shown
        String[] titles = {"AGORA", "A SEGUIR", "EM BREVE"};
        String[] subs = {"Seleção " + number, "Surpresa", "Surpresa"};
        for (int i = 0; i < 3; i++) {
            int cx = x + NODES[i];
            s.centerAt(y + 42, cx - 42, cx + 42, titles[i], i == 0 ? TEXT_B : TEXT2);
            s.centerAt(y + 51, cx - 42, cx + 42, subs[i], i == 0 ? PURPLE : DIM);
            if (i > 0) s.hit(y + 42, cx - 40, 80, 17, p.go(p.state), p.tip("As próximas seleções são segredo até chegarem."));
        }
    }

    // A product card: the mini sample (or its chat line) on the left; the name on up to two lines, the rarity pill under
    // it, and the price or the state on the right.
    private static void card(Painter p, Card card, int i, boolean selected) {
        Sheet s = p.sheet;
        CatalogEntry e = card.entry();
        int x = CARD_X0 + (i % 2) * CARD_STEP_X;
        int y = CARD_Y0 + (i / 2) * CARD_STEP_Y;
        s.artAt(y, x, "loja_card_" + e.rarity().id() + (selected ? "_s" : ""));
        if (e.physical()) {
            s.pieceAt(y + 4, x + 4, p.samples.pieces(), p.samples.miniId(e.id()));
        } else {
            s.artAt(y + 4, x + 4, "chat_m_" + e.rarity().id());
            Pages.chatLine(p, e, y + 15, x + 4 + 7, x + 4 + 52, 3);
        }
        int tx = x + 66;
        List<String> name = TextWidth.lines(e.name(), 64, false, 2);
        // on the dark case: light text, the rarity on its pill under the name
        for (int k = 0; k < name.size(); k++) p.text(y + 6 + k * 9, tx, name.get(k), F_TEXT);
        p.badge(y + 8 + name.size() * 9, tx - 1, e.rarity());
        switch (card.state()) {
            case LOCKED -> p.price(y + 38, tx, e.price(), p.snap.balance() >= e.price() ? F_CASH : F_RED);
            case OWNED -> p.text(y + 38, tx, "Adquirido", F_GREEN);
            case ACCESS -> p.text(y + 38, tx, "Acesso total", F_GREEN);
            case EQUIPPED -> p.text(y + 38, tx, "Equipado", F_GREEN);
        }
        s.hit(y, x, CARD_W, CARD_H, p.go(p.state.withShopIndex(i)), p.tips.entry(e, card.state(), p.snap.symbol()));
    }

    private static void detail(Painter p, Card sel) {
        Sheet s = p.sheet;
        int x = RIGHT_X + 13;
        int bx = RIGHT_X + 8;
        if (sel == null) {
            s.pieceAt(54, x, p.samples.pieces(), "sample_base");
            s.centerAt(160, RIGHT_X + 4, RIGHT_X + RIGHT_W - 4, "Nada selecionado", DIM);
            return;
        }
        CatalogEntry e = sel.entry();
        Pages.sampleOrChat(p, e, x, 54);
        Pages.info(p, sel, x, 131, 169);
        if (e.sold()) {
            int w = p.sheet.textAt(179, x, "Preço ", TEXT2);
            p.price(179, x + w, e.price(), p.snap.balance() >= e.price() ? CASH : RED);
        }
        String id = e.id();
        if (sel.state() == OwnState.LOCKED && e.sold()) {
            p.button(189, bx, 114, p.snap.balance() >= e.price() ? "verde" : "off", "COMPRAR", -1,
                    p.click(player -> p.actions.buy(player, p.state, id)), null);
        } else {
            p.button(189, bx, 114, "off", sel.state() == OwnState.LOCKED ? "INDISPONÍVEL" : sel.state() == OwnState.ACCESS ? "ACESSO TOTAL" : "ADQUIRIDO", -1, null, null);
        }
        if (e.physical()) {
            p.button(207, bx, 114, "escuro", "PRÉVIA", -1,
                    p.click(player -> p.actions.preview(player, p.state, id)), p.tip("Pré-visualizar no mundo"));
        }
    }
}
