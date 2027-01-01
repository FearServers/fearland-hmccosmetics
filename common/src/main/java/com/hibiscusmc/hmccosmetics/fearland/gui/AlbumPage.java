package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;

import java.util.List;
import java.util.Map;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * The Coleção (CMN-06): only the visible collections, every piece of the open one (owned in colour, the others dark
 * with a lock) and the page of one piece. Nothing is bought here. A single visible collection opens directly.
 */
final class AlbumPage {

    private AlbumPage() {}

    static void draw(Painter p) {
        VisualPage.header(p);
        Map<String, String> collections = p.snap.collections();
        String open = p.state.collection() != null ? p.state.collection()
                : collections.size() == 1 ? collections.keySet().iterator().next() : null;
        List<Card> pieces = open == null ? List.of() : of(p, open);
        Card piece = pieces.stream().filter(c -> c.entry().id().equals(p.state.detail())).findFirst().orElse(null);
        if (piece != null) {
            piece(p, collections.get(open), pieces, piece);
            return;
        }
        Sheet s = p.sheet;
        s.plateAt(VisualPage.PANEL_Y, 0, "v4_todo_a");
        s.plateAt(VisualPage.PANEL_Y, s.art().width("v4_todo_a"), "v4_todo_b");
        if (open != null) grid(p, collections.get(open), pieces);
        else if (collections.isEmpty()) s.centerAt(95, 0, 379, Texts.t("gui.album.nenhuma"), DIM);
        else cards(p, collections);
    }

    private static List<Card> of(Painter p, String collection) {
        return p.snap.cards().stream().filter(c -> collection.equals(c.entry().collection())).toList();
    }

    private static int owned(List<Card> pieces) {
        return (int) pieces.stream().filter(c -> c.state() != OwnState.LOCKED).count();
    }

    static final int CARDS_PER_PAGE = 8;

    private static void cards(Painter p, Map<String, String> collections) {
        Sheet s = p.sheet;
        var all = List.copyOf(collections.entrySet());
        int pages = Math.max(1, (all.size() + CARDS_PER_PAGE - 1) / CARDS_PER_PAGE);
        int page = Math.min(p.state.page(), pages - 1);
        if (page > 0) Widgets.button(s, 27, 330, 20, Widgets.Button.of(Widgets.Tone.NEUTRO, 14), "<", p.go(p.state.withPage(page - 1)), null);
        if (page < pages - 1) Widgets.button(s, 27, 352, 20, Widgets.Button.of(Widgets.Tone.NEUTRO, 14), ">", p.go(p.state.withPage(page + 1)), null);
        for (int i = 0; i < CARDS_PER_PAGE && page * CARDS_PER_PAGE + i < all.size(); i++) {
            var entry = all.get(page * CARDS_PER_PAGE + i);
            int x = 5 + (i % 4) * 92;
            int y = i < 4 ? 45 : 99;
            List<Card> pieces = of(p, entry.getKey());
            s.plateAt(y, x, "v4_album");
            s.centerAt(y + 12, x, x + 90, TextWidth.fit(entry.getValue(), 84, false), F_TEXT);
            s.centerAt(y + 28, x, x + 90, owned(pieces) + "/" + pieces.size(), F_DIM);
            s.hit(y, x, 90, 45, p.go(p.state.withCollection(entry.getKey())), null);
        }
    }

    /** Cells by how many pieces there are: {width, height, columns, step x, art}. */
    private static void grid(Painter p, String name, List<Card> pieces) {
        Sheet s = p.sheet;
        int n = pieces.size();
        boolean tall = n <= 12;
        int w = n <= 18 ? 60 : 40;
        int h = tall ? 61 : 40;
        int cols = n <= 18 ? 6 : 8; // eight 40-px cells: the 44-px thumbnails may not overlap
        int step = n <= 18 ? 62 : 46;
        String art = tall ? "v4_g61_" : n <= 18 ? "v4_g40_" : "v4_gq_";
        int[] ys = tall ? new int[] {45, 108} : new int[] {45, 87, 129};
        int[] hitY = tall ? new int[] {45, 108} : new int[] {45, 90, 126};
        int[] hitH = tall ? new int[] {63, 63} : new int[] {36, 36, 45};
        int perPage = cols * ys.length;
        int pages = Math.max(1, (n + perPage - 1) / perPage);
        int page = Math.min(p.state.page(), pages - 1);

        int x = 8;
        if (p.snap.collections().size() > 1) {
            Widgets.button(s, 27, x, 20, Widgets.Button.of(Widgets.Tone.NEUTRO, 14), "<", p.go(p.state.withCollection(null)), p.hint("voltar"));
            x += 24;
        }
        int used = s.textAt(29, x, Texts.t("gui.album.titulo", TextWidth.fit(name, 110, false)), TEXT);
        s.textAt(29, x + used + 6, owned(pieces) + "/" + n, DIM);
        String where = Texts.t("gui.origem.caixa");
        if (pages == 1) {
            s.textAt(29, 372 - TextWidth.visible(where, false), where, DIM);
        } else {
            if (page > 0) Widgets.button(s, 27, 330, 20, Widgets.Button.of(Widgets.Tone.NEUTRO, 14), "<", p.go(p.state.withPage(page - 1)), null);
            if (page < pages - 1) Widgets.button(s, 27, 352, 20, Widgets.Button.of(Widgets.Tone.NEUTRO, 14), ">", p.go(p.state.withPage(page + 1)), null);
        }

        for (int i = 0; i < perPage && page * perPage + i < n; i++) {
            Card card = pieces.get(page * perPage + i);
            CatalogEntry e = card.entry();
            boolean locked = card.state() == OwnState.LOCKED;
            int cx = (n <= 18 ? 5 : 9) + (i % cols) * step;
            int row = i / cols;
            int y = ys[row];
            s.plateAt(y, cx, art + (locked ? "vazio" : e.rarity().id()));
            String thumb = p.samples.thumbId(e.id());
            int ty = y + (h - VisualPage.PIECE_H) / 2;
            // the 44-px thumbnail is wider than a 40-px cell by its transparent margin
            int tx = cx + (w - VisualPage.PIECE_W) / 2;
            s.pieceAt(ty, tx, p.samples.pieces(thumb), thumb);
            if (locked) {
                s.artAt(ty, tx, "v4_veu");
                s.artAt(y + h - 13, cx + w - 13, "v4_cadeado");
            } else {
                s.artAt(y + h - 13, cx + w - 13, "v4_visto");
            }
            s.hit(hitY[row], cx, w, hitH[row], p.go(p.state.withCollection(e.collection()).withPage(page).withDetail(e.id())),
                    p.tips.entry(card, p.snap, false));
        }
    }

    private static void piece(Painter p, String collection, List<Card> pieces, Card card) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        CatalogEntry e = card.entry();
        VisualPage.stage(p, card);
        s.plateAt(VisualPage.PANEL_Y, VisualPage.RIGHT_X, "v4_lado");
        VisualPage.back(p, TextWidth.fit(collection, 100, false), st.withDetail(null));
        s.plateAt(61, 305 - Painter.rarityWidth(s.art(), e.rarity()) / 2, "v2_etq_" + e.rarity().id());
        s.centerAt(79, 231, 379, CollectionPage.categoryName(e.category()), TEXT2);
        boolean mine = card.state() != OwnState.LOCKED;
        s.artAt(99, 299, mine ? "v4_visto" : "v4_cadeado");
        String text = mine ? "gui.loja.ja-tem" : e.origin() == Origin.CAIXA ? "gui.origem.caixa" : "gui.album.sem";
        s.centerAt(117, 231, 379, Texts.t(text), mine ? GREEN : DIM);

        int i = pieces.indexOf(card);
        var style = Widgets.Button.of(Widgets.Tone.NEUTRO, 18);
        if (i > 0) Widgets.button(s, 153, 236, 20, style, "<", p.go(st.withDetail(pieces.get(i - 1).entry().id())), null);
        if (i < pieces.size() - 1) Widgets.button(s, 153, 354, 20, style, ">", p.go(st.withDetail(pieces.get(i + 1).entry().id())), null);
        s.centerAt(158, 260, 350, Texts.t("gui.album.posicao", i + 1, pieces.size()), TEXT2);
    }
}
