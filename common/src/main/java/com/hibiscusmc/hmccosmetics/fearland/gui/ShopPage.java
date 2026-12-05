package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import net.kyori.adventure.text.format.TextColor;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * The Loja: the current showcase. A banner on the left (VITRINE ATUAL, the selection number, the time left, the
 * progress bar, AGORA / A SEGUIR / EM BREVE and the notice that the next selections are secret), two by two
 * product cards below it, and a single right panel for the product clicked.
 */
final class ShopPage {

    static final int BANNER_X = 7;
    static final int BANNER_Y = 45;
    static final int RIGHT_X = 283;
    static final int CARD_X0 = 7;
    static final int CARD_STEP_X = 138;
    static final int CARD_Y0 = 113;
    static final int CARD_STEP_Y = 63; // 7 lines: two rows never share a click line
    /** The track of the bar holds this many segments of 4 px. */
    static final int SEGMENTS = 64;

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
        s.base(RIGHT_X + 3, "amo_loj_" + (sel == null ? "comum" : sel.entry().rarity().id()));

        banner(p, show);

        List<Card> products = snap.products();
        for (int i = 0; i < Math.min(4, products.size()); i++) {
            card(p, products.get(i), i, i == Math.min(Math.max(p.state.shopIndex(), 0), products.size() - 1));
        }
        if (products.isEmpty()) {
            s.centerAt(150, BANNER_X + 4, BANNER_X + 268, "A vitrine está vazia de momento.", DIM);
        }
        detail(p, sel);
    }

    private static void banner(Painter p, Showcase show) {
        Sheet s = p.sheet;
        int x = BANNER_X;
        int y = BANNER_Y;
        p.text(y + 4, x + 8, "VITRINE ATUAL", GOLD_B);
        if (show == null) {
            p.text(y + 13, x + 8, "Sem seleção ativa", DIM);
            return;
        }
        String left = "Termina em " + Format.hoursMinutes(Duration.between(p.snap.now(), show.end()));
        s.rightAt(y + 4, x + 120, x + 264, left, TEXT2);
        String number = show.number() < 10 ? "0" + show.number() : Long.toString(show.number());
        int n = show.products().size();
        p.text(y + 13, x + 8, "Seleção " + number + " · " + n + (n == 1 ? " cosmético disponível" : " cosméticos disponíveis"), DIM);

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

        // AGORA / A SEGUIR / EM BREVE: the next selections are never shown
        String[] titles = {"AGORA", "A SEGUIR", "EM BREVE"};
        String[] subs = {"Seleção " + number, "Surpresa", "Surpresa"};
        for (int i = 0; i < 3; i++) {
            int bx = x + 8 + i * 87;
            p.text(y + 35, bx + 17, titles[i], i == 0 ? TEXT_B : TEXT2);
            p.text(y + 44, bx + 17, subs[i], i == 0 ? GOLD : DIM);
        }
        s.centerAt(y + 54, x + 8, x + 264, "As próximas seleções são segredo até chegarem.", DIM);
    }

    private static void card(Painter p, Card card, int i, boolean selected) {
        Sheet s = p.sheet;
        CatalogEntry e = card.entry();
        int x = CARD_X0 + (i % 2) * CARD_STEP_X;
        int y = CARD_Y0 + (i / 2) * CARD_STEP_Y;
        s.artAt(y, x, "loja_card_" + e.rarity().id() + (selected ? "_s" : ""));
        s.sampleAt(y + 4, x + 5, p.samples, p.samples.cardId(e.id()));
        p.text(y + 6, x + 68, TextWidth.fit(e.name(), 62, false), TEXT);
        p.text(y + 16, x + 68, e.rarity().title(), Sheet.Style.of(TextColor.color(e.rarity().color()), true));
        switch (card.state()) {
            case LOCKED -> p.price(y + 31, x + 68, e.price(), p.snap.balance() >= e.price() ? GOLD : RED);
            case OWNED -> p.text(y + 31, x + 68, "Adquirido", GREEN);
            case EQUIPPED -> p.text(y + 31, x + 68, "Equipado", GREEN);
        }
        s.hit(y, x, 134, 50, p.go(p.state.withShopIndex(i)), p.tips.entry(e, card.state(), p.snap.symbol()));
    }

    private static void detail(Painter p, Card sel) {
        Sheet s = p.sheet;
        int x = RIGHT_X + 8;
        if (sel == null) {
            s.sampleAt(54, RIGHT_X + 5, p.samples, "sample_base");
            s.centerAt(160, RIGHT_X + 4, RIGHT_X + 126, "Nada selecionado", DIM);
            return;
        }
        CatalogEntry e = sel.entry();
        Pages.sampleOrChat(p, e, RIGHT_X + 5, 54, 52);
        p.text(150, x, TextWidth.fit(e.name(), 114, true), Sheet.Style.of(TextColor.color(e.rarity().color()), true).asBold());
        p.text(160, x, e.rarity().title(), Sheet.Style.of(TextColor.color(e.rarity().color()), true));
        List<String> desc = TextWidth.wrap(e.description().isBlank() ? "Sem descrição." : e.description(), 114);
        for (int i = 0; i < Math.min(2, desc.size()); i++) {
            String line = desc.get(i);
            if (i == 1 && desc.size() > 2) line = TextWidth.fit(line + " ...", 114, false);
            p.text(170 + i * 9, x, line, DIM);
        }
        if (e.sold()) {
            p.text(189, x, "Preço", TEXT2);
            p.price(189, x + 40, e.price(), p.snap.balance() >= e.price() ? GOLD : RED);
        }
        String id = e.id();
        if (sel.state() == OwnState.LOCKED && e.sold()) {
            p.button(198, x, 114, p.snap.balance() >= e.price() ? "azul" : "off", "COMPRAR", -1,
                    p.click(player -> p.actions.buy(player, p.state, id)), null);
        } else {
            p.button(198, x, 114, "off", sel.state() == OwnState.LOCKED ? "INDISPONÍVEL" : "ADQUIRIDO", -1, null, null);
        }
        if (e.physical()) {
            String link = "Pré-visualizar ▸";
            int lw = TextWidth.visible(link, false);
            int lx = RIGHT_X + (130 - lw) / 2;
            p.text(217, lx, link, BLUE);
            s.hit(216, lx, lw, 10, p.click(player -> p.actions.preview(player, p.state, id)), p.tip("Pré-visualizar no mundo"));
        }
    }
}
