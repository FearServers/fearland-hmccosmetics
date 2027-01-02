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
        s.plateAt(VisualPage.PANEL_Y, 0, "v5_painel_379_a");
        s.plateAt(VisualPage.PANEL_Y, s.art().width("v5_painel_379_a"), "v5_painel_379_b");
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
    private static final net.kyori.adventure.text.format.TextColor MISSING = net.kyori.adventure.text.format.TextColor.color(0x888888);
    private static final Sheet.Style COUNT = Sheet.Style.of(net.kyori.adventure.text.format.TextColor.color(0x6B6B6B), false);
    private static final Sheet.Style MINE = Sheet.Style.of(net.kyori.adventure.text.format.TextColor.color(0x1F7A1F), false);

    private static void cards(Painter p, Map<String, String> collections) {
        Sheet s = p.sheet;
        var all = List.copyOf(collections.entrySet());
        int pages = Math.max(1, (all.size() + CARDS_PER_PAGE - 1) / CARDS_PER_PAGE);
        int page = Math.min(p.state.page(), pages - 1);
        if (pages > 1) pagers(p, page, pages);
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

    private static void pagers(Painter p, int page, int pages) {
        VisualPage.arrow(p, 26, 332, 6, "esq", page > 0 ? p.state.withPage(page - 1) : null, null);
        VisualPage.arrow(p, 26, 354, 6, "dir", page < pages - 1 ? p.state.withPage(page + 1) : null, null);
    }

    /**
     * Cells by how many pieces there are: 60 x 61 six in a row up to 12, 60 x 40 up to 18, then 40 x 40 nine in a row
     * with the small miniature; more than 27 in pages (design.md).
     */
    private static void grid(Painter p, String name, List<Card> pieces) {
        Sheet s = p.sheet;
        int n = pieces.size();
        boolean tall = n <= 12;
        boolean small = n > 18;
        int w = small ? 40 : 60;
        int h = tall ? 61 : 40;
        int cols = small ? 9 : 6;
        int step = small ? 41 : 62;
        int[] ys = tall ? new int[] {47, 110} : new int[] {47, 89, 131};
        int[] hitY = tall ? new int[] {45, 108} : new int[] {45, 90, 135};
        int[] hitH = tall ? new int[] {63, 63} : new int[] {45, 45, 36};
        int perPage = cols * ys.length;
        int pages = Math.max(1, (n + perPage - 1) / perPage);
        int page = Math.min(p.state.page(), pages - 1);

        int x = 9;
        if (p.snap.collections().size() > 1) {
            VisualPage.arrow(p, 26, x, 5, "esq", p.state.withCollection(null), "voltar");
            x += 24;
        }
        String title = Texts.t("gui.album.titulo", TextWidth.fit(name, 110, false));
        s.textAt(31, x, title, VisualPage.TITLE);
        s.textAt(31, x + TextWidth.visible(title, false) + 6, owned(pieces) + "/" + n, COUNT);
        String where = Texts.t("gui.origem.caixa");
        if (pages == 1) s.textAt(31, 372 - TextWidth.visible(where, false), where, COUNT);
        else pagers(p, page, pages);

        for (int i = 0; i < perPage && page * perPage + i < n; i++) {
            Card card = pieces.get(page * perPage + i);
            CatalogEntry e = card.entry();
            boolean locked = card.state() == OwnState.LOCKED;
            int cx = 5 + (i % cols) * step;
            int row = i / cols;
            int y = ys[row];
            s.plateAt(y, cx, "v5_c" + w + "x" + h + "_" + (locked ? "vazio" : e.rarity().id()));
            String art = p.samples.albumId(e.id());
            String thumb = small ? p.samples.miniatureId(art) : p.samples.thumbId(art);
            // the small miniatures sit on the 9-px grid (their art is not shifted)
            int ty = small ? (y + (h - VisualPage.MINI_H) / 2 + 4) / 9 * 9 : y + (h - VisualPage.PIECE_H) / 2;
            int tx = cx + (w - (small ? VisualPage.MINI_W : VisualPage.PIECE_W)) / 2;
            if (locked) s.pieceAt(ty, tx, p.samples.pieces(thumb), thumb, MISSING);
            else s.pieceAt(ty, tx, p.samples.pieces(thumb), thumb);
            // the piece still missing is the same picture, darkened by the colour it is drawn in
            if (locked) s.artAt(y + h - 10, cx + w - 9, "v5_cadeado_solo");
            else s.artAt(y + h - 12, cx + w - 12, "v5_visto_solo");
            s.hit(hitY[row], cx, w, hitH[row], p.go(p.state.withCollection(e.collection()).withPage(page).withDetail(e.id())),
                    p.tips.entry(card, p.snap, false));
        }
    }

    private static void piece(Painter p, String collection, List<Card> pieces, Card card) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        CatalogEntry e = card.entry();
        VisualPage.stage(p, card);
        s.plateAt(VisualPage.PANEL_Y, VisualPage.RIGHT_X, "v5_painel_148");
        VisualPage.back(p, TextWidth.fit(collection, 100, false), st.withDetail(null), 314);
        s.plateAt(58, 305 - Painter.rarityWidth(s.art(), e.rarity()) / 2, "v2_etq_" + e.rarity().id());
        VisualPage.centred(s, 78, 305, Texts.t("gui.categoria-uma." + e.category().id()), VisualPage.TITLE);
        boolean mine = card.state() != OwnState.LOCKED;
        s.artAt(98, mine ? 300 : 302, mine ? "v5_visto_solo" : "v5_cadeado_solo");
        String text = mine ? "gui.loja.ja-tem" : e.origin() == Origin.CAIXA ? "gui.origem.caixa" : "gui.album.sem";
        VisualPage.centred(s, 114, 305, Texts.t(text), mine ? MINE : COUNT);

        int i = pieces.indexOf(card);
        VisualPage.arrow(p, VisualPage.BOTTOM_Y, 236, 6, "esq",
                i > 0 ? st.withDetail(pieces.get(i - 1).entry().id()) : null, null);
        VisualPage.arrow(p, VisualPage.BOTTOM_Y, 354, 6, "dir",
                i < pieces.size() - 1 ? st.withDetail(pieces.get(i + 1).entry().id()) : null, null);
        VisualPage.centred(s, 161, 305, Texts.t("gui.album.posicao", i + 1, pieces.size()), VisualPage.TITLE);
    }
}
