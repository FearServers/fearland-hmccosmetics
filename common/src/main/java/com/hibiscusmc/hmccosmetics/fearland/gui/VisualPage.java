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

import java.util.ArrayList;
import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * "Meu visual" (cosmeticos-menu-v3), 380 x 180: the piece in use big on the left and the places on the right; a place
 * opens its owned pieces in the right panel. All y are pixels from the top of the body.
 */
final class VisualPage {

    static final int W = 380;
    static final int LINES = 20;
    static final int PANEL_Y = 21;
    static final int RIGHT_X = 231;
    static final int SLOT_W = 68;
    static final int SLOT_H = 48;
    static final int[] SLOT_X = {236, 306};
    static final int[] SLOT_Y = {26, 76, 126};
    // the client only clicks whole 9-px lines: the click area of each row, at most 4 px off the drawing
    private static final int[] SLOT_HIT_Y = {27, 72, 126};
    private static final int[] SLOT_HIT_H = {45, 54, 45};
    static final int PIECE_W = 44;
    static final int PIECE_H = 34;
    static final int PIECES_Y = 47;
    static final int PIECES_PER_PAGE = 6;
    static final int SEE_Y = 135;
    static final int OFF_Y = 153;

    /** The places of "Meu visual", in the order they are drawn; one without pieces in the catalog is left out. */
    static final List<Category> PLACES = List.of(Category.CHAPEU, Category.MOCHILA, Category.BALOES, Category.KILL);

    private VisualPage() {}

    static void draw(@NotNull Painter p) {
        header(p);
        Card big = big(p);
        stage(p, big);
        p.sheet.plateAt(PANEL_Y, RIGHT_X, "v4_lado");
        if (p.state.place() == null) places(p);
        else place(p, p.state.place(), big);
    }

    // ---- header: Meu visual, Loja, Coleção, Chat and the balance

    static void header(@NotNull Painter p) {
        Sheet s = p.sheet;
        GuiState.Tab[] tabs = {GuiState.Tab.VISUAL, GuiState.Tab.LOJA, GuiState.Tab.COLECAO};
        int[] widths = {72, 36, 52};
        List<Widgets.Tab> out = new ArrayList<>();
        for (int i = 0; i < tabs.length; i++) {
            boolean on = tabs[i] == p.state.tab();
            out.add(new Widgets.Tab(tabs[i].title(), null, null, widths[i], on, on ? null : p.go(p.state.withTab(tabs[i])), null));
        }
        Widgets.tabs(s, 0, 0, out, 18, 2);
        long amount = p.snap.balance();
        int w = Widgets.balance(s, 1, W - 1, amount);
        s.hit(0, W - 1 - w, w, 18, p.go(p.state), p.hint("saldo", Widgets.cash(amount), p.snap.symbol()));
    }

    // ---- the big piece

    /** The piece shown big: in an open place what is worn there, else the first one worn, in the order of the places. */
    private static @Nullable Card big(Painter p) {
        List<Category> order = p.state.place() == null ? PLACES : List.of(p.state.place());
        for (Category c : order) {
            Card worn = worn(p, c);
            if (worn != null) return worn;
        }
        return null;
    }

    static @Nullable Card worn(@NotNull Painter p, @NotNull Category place) {
        for (Card c : p.snap.equipped()) if (c.entry().category() == place) return c;
        return null;
    }

    private static void stage(Painter p, @Nullable Card card) {
        Sheet s = p.sheet;
        s.plateAt(PANEL_Y, 0, "v4_peca_" + (card == null ? "vazio" : card.entry().rarity().id()));
        if (card == null) {
            s.centerAt(PANEL_Y + 70, 4, 224, Texts.t("gui.visual.vazio"), F_DIM);
            return;
        }
        CatalogEntry e = card.entry();
        String sample = p.samples.sampleId(e.id());
        s.pieceAt(16 + (150 - SampleArt.SAMPLE_H) / 2, 4 + (220 - SampleArt.SAMPLE_W) / 2, p.samples.pieces(sample), sample);
        // the tag and the name, centred together in the band at the bottom
        int tag = Painter.rarityWidth(s.art(), e.rarity());
        String name = TextWidth.fit(e.name(), 212 - tag - 6, false);
        int x = 114 - (tag + 6 + TextWidth.visible(name, false)) / 2;
        s.plateAt(159, x, "v2_etq_" + e.rarity().id());
        s.textAt(160, x + tag + 6, name, F_TEXT);
    }

    // ---- the places

    private static void places(Painter p) {
        Sheet s = p.sheet;
        List<Category> places = PLACES.stream().filter(c -> p.snap.counts().get(c).total() > 0).toList();
        for (int i = 0; i < places.size(); i++) {
            Category place = places.get(i);
            boolean alone = i == places.size() - 1 && i % 2 == 0;
            int x = SLOT_X[i % 2];
            int y = SLOT_Y[i / 2];
            int w = alone ? 138 : SLOT_W;
            Card worn = worn(p, place);
            s.plateAt(y, x, (alone ? "v4_lugarl_" : "v4_lugar_") + (worn == null ? "vazio" : worn.entry().rarity().id()));
            if (worn == null) {
                s.centerAt(y + 22, x, x + w, Texts.t("gui.visual.vazio"), F_DIM);
            } else {
                String thumb = p.samples.thumbId(worn.entry().id());
                s.pieceAt(y + 12, x + (w - PIECE_W) / 2, p.samples.pieces(thumb), thumb);
            }
            String label = Texts.t("gui.categoria." + place.id());
            s.textAt(y + 3, x + 4, label, F_TEXT);
            s.hit(SLOT_HIT_Y[i / 2], x, w, SLOT_HIT_H[i / 2], p.go(p.state.withPlace(place)), p.hint("lugar", label));
        }
    }

    // ---- one place: the pieces the player owns for it

    private static void place(Painter p, Category place, @Nullable Card worn) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        String label = Texts.t("gui.categoria." + place.id());
        Widgets.button(s, 27, 236, 20, Widgets.Button.of(Widgets.Tone.NEUTRO, 18), "<", p.go(st.withPlace(null)), p.hint("voltar"));
        s.centerAt(32, 258, 374, label, TEXT);

        List<Card> owned = p.snap.cards().stream().filter(c -> c.state() != OwnState.LOCKED).toList();
        int pages = Math.max(1, (owned.size() + PIECES_PER_PAGE - 1) / PIECES_PER_PAGE);
        int page = Math.min(st.page(), pages - 1);
        for (int i = 0; i < PIECES_PER_PAGE && page * PIECES_PER_PAGE + i < owned.size(); i++) {
            Card card = owned.get(page * PIECES_PER_PAGE + i);
            CatalogEntry e = card.entry();
            boolean on = card.state() == OwnState.EQUIPPED;
            int x = 236 + (i % 3) * (PIECE_W + 2);
            int y = PIECES_Y + (i / 3) * (PIECE_H + 2);
            s.plateAt(y, x, (on ? "v4_items_" : "v4_item_") + e.rarity().id());
            String thumb = p.samples.thumbId(e.id());
            s.pieceAt(y, x, p.samples.pieces(thumb), thumb);
            if (on) s.artAt(y + 2, x + PIECE_W - 13, "v4_visto");
            s.hit(45 + (i / 3) * 36, x, PIECE_W, 36, on ? null : p.click(player -> p.actions.equip(player, st, e.id())), p.tips.entry(card, p.snap, on));
        }
        if (owned.isEmpty()) s.centerAt(PIECES_Y + 22, 236, 374, Texts.t("gui.visual.nenhuma"), DIM);
        if (pages > 1) {
            if (page > 0) Widgets.button(s, 117, 236, 20, Widgets.Button.of(Widgets.Tone.NEUTRO, 14), "<", p.go(st.withPage(page - 1)), null);
            s.centerAt(120, 260, 350, (page + 1) + "/" + pages, TEXT2);
            if (page < pages - 1) Widgets.button(s, 117, 354, 20, Widgets.Button.of(Widgets.Tone.NEUTRO, 14), ">", p.go(st.withPage(page + 1)), null);
        }

        if (worn == null) return;
        CatalogEntry e = worn.entry();
        var see = e.physical() ? p.click(player -> p.actions.preview(player, st, e.id())) : null;
        if (e.physical()) Widgets.button(s, SEE_Y, 236, 138, Widgets.Button.of(Widgets.Tone.NEUTRO, 18), Texts.t("gui.visual.ver-em-mim"), see, p.hint("previa"));
        Widgets.button(s, OFF_Y, 236, 138, Widgets.Button.of(Widgets.Tone.NEUTRO, 18), Texts.t("gui.visual.tirar"),
                p.click(player -> p.actions.unequip(player, st, e.id())), null);
    }
}
