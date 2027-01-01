package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.Capsule;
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
    static final int LINES = 19;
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
    static final List<Category> PLACES = List.of(Category.CHAPEU, Category.MOCHILA, Category.BALOES, Category.KILL, Category.VITORIA);
    /** What goes under "Extras" (CMN-04). */
    static final List<Category> EXTRAS = java.util.Arrays.stream(Category.values()).filter(Category::extra).toList();
    static final int ROWS_PER_PAGE = 3;
    // row i is drawn at 47 + 33 i, 31 tall; these are its lines of clicks
    private static final int[] ROW_HIT_Y = {45, 81, 108};
    private static final int[] ROW_HIT_H = {36, 27, 36};

    private VisualPage() {}

    static void draw(@NotNull Painter p) {
        header(p);
        Card big = big(p);
        stage(p, big);
        p.sheet.plateAt(PANEL_Y, RIGHT_X, "v4_lado");
        if (p.state.place() != null) place(p, p.state.place(), big);
        else if (p.state.equipped()) extras(p, big);
        else places(p);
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
        // tags and chat colour, until /tag exists
        Widgets.button(s, 0, 166, 36, Widgets.Button.of(Widgets.Tone.NEUTRO, 18), Texts.t("gui.abas.chat.titulo"),
                p.go(p.state.withTab(GuiState.Tab.CHAT)), p.hint("aba.chat"));
        long amount = p.snap.balance();
        int w = Widgets.balance(s, 1, W - 1, amount);
        s.hit(0, W - 1 - w, w, 18, p.go(p.state), p.hint("saldo", Widgets.cash(amount), p.snap.symbol()));
    }

    // ---- the big piece

    /** The piece shown big: in an open place what is worn there, else the first one worn, in the order of the places. */
    private static @Nullable Card big(Painter p) {
        if (p.state.place() == null && p.state.equipped()) {
            // the chosen row, else the first one in use, else the first one
            List<Card> mine = p.snap.products();
            return mine.stream().filter(c -> c.entry().id().equals(p.state.selected())).findFirst()
                    .or(() -> mine.stream().filter(c -> c.state() == OwnState.EQUIPPED).findFirst())
                    .orElse(mine.isEmpty() ? null : mine.getFirst());
        }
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

    static void stage(Painter p, @Nullable Card card) {
        Sheet s = p.sheet;
        s.plateAt(PANEL_Y, 0, "v4_peca_" + (card == null ? "vazio" : card.entry().rarity().id()));
        GuiState.Notice notice = p.state.notice(); // the answer to the last click
        if (notice != null) s.centerAt(27, 4, 224, TextWidth.fit(notice.text(), 212, false), notice.good() ? F_GREEN : F_RED);
        if (card == null) {
            s.centerAt(PANEL_Y + 70, 4, 224, Texts.t("gui.visual.vazio"), F_DIM);
            return;
        }
        CatalogEntry e = card.entry();
        if (p.turns.test(e.id())) {
            p.turning = e.id();
        } else {
            String sample = p.samples.sampleId(e.id());
            s.pieceAt(PANEL_Y + 16 + (100 - SampleArt.SAMPLE_H) / 2, 4 + (220 - SampleArt.SAMPLE_W) / 2, p.samples.pieces(sample), sample);
        }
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
        boolean extras = p.snap.hasExtras();
        int slots = places.size() + (extras ? 1 : 0);
        for (int i = 0; i < slots; i++) {
            Category place = i < places.size() ? places.get(i) : null; // null: the Extras slot, the last one
            boolean alone = i == slots - 1 && i % 2 == 0;
            int x = SLOT_X[i % 2];
            int y = SLOT_Y[i / 2];
            int w = alone ? 138 : SLOT_W;
            Card worn = place == null
                    ? p.snap.products().stream().filter(c -> c.state() == OwnState.EQUIPPED).findFirst().orElse(null)
                    : worn(p, place);
            s.plateAt(y, x, (alone ? "v4_lugarl_" : "v4_lugar_") + (worn == null ? "vazio" : worn.entry().rarity().id()));
            if (worn == null) {
                s.centerAt(y + 22, x, x + w, Texts.t("gui.visual.vazio"), F_DIM);
            } else {
                String thumb = p.samples.thumbId(worn.entry().id());
                s.pieceAt(y + 12, x + (w - PIECE_W) / 2, p.samples.pieces(thumb), thumb);
            }
            String label = place == null ? Texts.t("gui.visual.extras") : Texts.t("gui.categoria." + place.id());
            s.textAt(y + 3, x + 4, label, F_TEXT);
            int waiting = place == null ? p.snap.capsules().values().stream().mapToInt(Capsule::count).sum() : 0;
            if (waiting > 0) s.textAt(y + 3, x + w - 16, String.valueOf(waiting), F_RED);
            GuiState next = place == null ? p.state.withEquipped(true).withSelected(null).withPage(0) : p.state.withPlace(place);
            s.hit(SLOT_HIT_Y[i / 2], x, w, SLOT_HIT_H[i / 2], p.go(next), p.hint("lugar", label));
        }
    }

    // ---- Extras: one row per piece the player has; the button turns the chosen one on or off

    private static void extras(Painter p, @Nullable Card chosen) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        back(p, Texts.t("gui.visual.extras"), st.withEquipped(false).withSelected(null).withPage(0));
        List<Card> mine = p.snap.products();
        int pages = pages(mine.size(), ROWS_PER_PAGE);
        int page = Math.min(st.page(), pages - 1);
        for (int i = 0; i < ROWS_PER_PAGE && page * ROWS_PER_PAGE + i < mine.size(); i++) {
            Card card = mine.get(page * ROWS_PER_PAGE + i);
            CatalogEntry e = card.entry();
            boolean on = chosen != null && chosen.entry().id().equals(e.id());
            int y = PIECES_Y + i * 33;
            s.plateAt(y, 236, (on ? "v4_linhas_" : "v4_linha_") + e.rarity().id());
            String thumb = p.samples.thumbId(e.id());
            s.pieceAt(y - 2, 238, p.samples.pieces(thumb), thumb);
            s.textAt(y + 6, 286, TextWidth.fit(e.name(), 84, false), F_TEXT);
            boolean worn = card.state() == OwnState.EQUIPPED;
            s.textAt(y + 17, 286, secondLine(p.snap, card), worn ? F_GREEN : F_DIM);
            GuiState pick = st.withSelected(e.id()).withPage(page).withSelected(e.id());
            s.hit(ROW_HIT_Y[i], 236, 138, ROW_HIT_H[i], on ? null : p.go(pick), p.tips.entry(card, p.snap, on));
        }
        // a dialog page with no rows only happens after the last extra was taken away
        arrows(p, page, pages);
        if (chosen == null) return;
        String id = chosen.entry().id();
        boolean worn = chosen.state() == OwnState.EQUIPPED;
        Capsule capsule = p.snap.capsules().getOrDefault(id, Capsule.NONE);
        long each = capsule.count() > 0 ? capsule.each() : 0;
        boolean toggle = chosen.state() != OwnState.LOCKED; // only a capsule still to activate has nothing to turn on
        if (toggle) {
            Widgets.button(s, OFF_Y, 236, each == 0 ? 138 : 68, Widgets.Button.of(worn ? Widgets.Tone.NEUTRO : Widgets.Tone.VERDE, 18),
                    Texts.t(worn ? "gui.extras.desligar" : "gui.extras.ligar"),
                    p.click(player -> {
                        if (worn) p.actions.unequip(player, st, id);
                        else p.actions.equip(player, st, id);
                    }), null);
        }
        if (each > 0) {
            Widgets.button(s, OFF_Y, toggle ? 306 : 236, toggle ? 68 : 138, Widgets.Button.of(Widgets.Tone.VERDE, 18),
                    toggle ? "+" + Format.hours(each) : Texts.t("gui.extras.ativar"),
                    p.click(player -> p.actions.activate(player, st, id)), null);
        }
    }

    /** "Cápsula, 10h", "Ativo, 7h 20m", "Desligado, 7h 20m", or just "Ativo"/"Desligado" when it is for good. */
    static String secondLine(Snapshot snap, Card card) {
        String id = card.entry().id();
        Capsule capsule = snap.capsules().get(id);
        if (capsule != null && capsule.seconds() <= 0) {
            return Texts.t("gui.extras.capsula") + (capsule.each() == 0 ? "" : ", " + Format.hours(capsule.each()));
        }
        String on = Texts.t(card.state() == OwnState.EQUIPPED ? "gui.extras.ativo" : "gui.extras.desligado");
        return capsule == null ? on : on + ", " + Format.hours(capsule.seconds());
    }

    /** "Ver em mim": grey, with the reason on hover, in combat or in a match. */
    static void seeOnMe(Painter p, String id, int y) {
        GuiState st = p.state;
        String label = Texts.t("gui.visual.ver-em-mim");
        if (p.busy) {
            Widgets.button(p.sheet, y, 236, 138, Widgets.Button.of(Widgets.Tone.OFF, 18), label, null, null);
            p.sheet.hit(y, 236, 138, 18, null, p.hint("em-combate"));
            return;
        }
        Widgets.button(p.sheet, y, 236, 138, Widgets.Button.of(Widgets.Tone.NEUTRO, 18), label,
                p.click(player -> p.actions.preview(player, st, id)), p.hint("previa"));
    }

    private static int pages(int size, int per) {
        return Math.max(1, (size + per - 1) / per);
    }

    static void back(Painter p, String title, GuiState to) {
        Widgets.button(p.sheet, 27, 236, 20, Widgets.Button.of(Widgets.Tone.NEUTRO, 18), "<", p.go(to), p.hint("voltar"));
        p.sheet.centerAt(32, 258, 330, title, TEXT);
    }

    /** The place page pages under its pieces; the Extras rows fill the panel, so theirs sit beside the title. */
    private static void arrows(Painter p, int page, int pages) {
        if (pages < 2) return;
        Sheet s = p.sheet;
        GuiState st = p.state;
        boolean extras = st.place() == null;
        int y = extras ? 27 : 117;
        int left = extras ? 332 : 236;
        var style = Widgets.Button.of(Widgets.Tone.NEUTRO, extras ? 18 : 14);
        if (page > 0) Widgets.button(s, y, left, 20, style, "<", p.go(st.withPage(page - 1)), null);
        if (page < pages - 1) Widgets.button(s, y, 354, 20, style, ">", p.go(st.withPage(page + 1)), null);
        if (!extras) s.centerAt(120, 260, 350, (page + 1) + "/" + pages, TEXT2);
    }

    // ---- one place: the pieces the player owns for it

    private static void place(Painter p, Category place, @Nullable Card worn) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        String label = Texts.t("gui.categoria." + place.id());
        back(p, label, st.withPlace(null));

        List<Card> owned = p.snap.cards().stream().filter(c -> c.state() != OwnState.LOCKED).toList();
        int pages = pages(owned.size(), PIECES_PER_PAGE);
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
        arrows(p, page, pages);

        if (worn == null) return;
        CatalogEntry e = worn.entry();
        if (e.physical()) seeOnMe(p, e.id(), SEE_Y);
        Widgets.button(s, OFF_Y, 236, 138, Widgets.Button.of(Widgets.Tone.NEUTRO, 18), Texts.t("gui.visual.tirar"),
                p.click(player -> p.actions.unequip(player, st, e.id())), null);
    }
}
