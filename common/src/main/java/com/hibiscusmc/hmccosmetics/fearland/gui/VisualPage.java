package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.core.rarity.Rarity;
import br.fearland.paper.dialog.DialogArt;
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
import java.util.Comparator;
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
    static final int OFF_Y = 153;
    static final int BOTTOM_Y = 156; // the button at the foot of Extras, Loja and a collection piece
    // one place (layout.json 02): 16 pieces of 33 x 25, four by four from (236, 45); 27 px is three click lines
    static final int PIECES_PER_PAGE = 16;
    static final int MINI_W = 33;
    static final int MINI_H = 25;
    private static final int MINIS_Y = 45;
    static final Sheet.Style TITLE = Sheet.Style.of(net.kyori.adventure.text.format.TextColor.color(0x3F3F3F), false);
    private static final Sheet.Style SALDO = Sheet.Style.of(net.kyori.adventure.text.format.TextColor.color(0xFED44F), true);
    /** From Exclusiva to Comum, by name within a rarity (CMN-10). */
    static final Comparator<Card> ORDER = Comparator.<Card, Rarity>comparing(c -> c.entry().rarity()).reversed()
            .thenComparing(c -> c.entry().name(), java.text.Collator.getInstance(java.util.Locale.forLanguageTag("pt-BR"))::compare);

    /** The places of "Meu visual", in the order they are drawn; one without pieces in the catalog is left out. */
    static final List<Category> PLACES = List.of(Category.CHAPEU, Category.MOCHILA, Category.BALOES, Category.KILL, Category.VITORIA);
    /** What goes under "Extras" (CMN-04). */
    static final List<Category> EXTRAS = java.util.Arrays.stream(Category.values()).filter(Category::extra).toList();
    static final int ROWS_PER_PAGE = 3;
    // row i is drawn at 47 + 33 i, 31 tall; these are its lines of clicks
    private static final int[] ROW_HIT_Y = {45, 81, 117};
    private static final int[] ROW_HIT_H = {36, 27, 27};
    private static final Sheet.Style EMPTY_LABEL = shadowed(0xCBD1D7);
    private static final Sheet.Style EMPTY_WORD = shadowed(0x848C94);
    private static final Sheet.Style ON = shadowed(0x10FC46);
    private static final Sheet.Style LABEL_OFF = shadowed(0xA0A0A0);
    static final Sheet.Style CAPSULE = shadowed(0xFED44F);

    private static Sheet.Style shadowed(int rgb) {
        return Sheet.Style.of(net.kyori.adventure.text.format.TextColor.color(rgb), true);
    }

    private VisualPage() {}

    static void draw(@NotNull Painter p) {
        header(p);
        Card big = big(p);
        stage(p, big);
        p.sheet.plateAt(PANEL_Y, RIGHT_X, "v5_painel_148");
        if (p.state.place() != null) place(p, p.state.place(), big);
        else if (p.state.equipped()) extras(p, big);
        else places(p);
    }

    // ---- header: Meu visual, Loja, Coleção and the balance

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
        // the open tab leads back to its first view (layout.json)
        for (int i = 0, x = 0; i < tabs.length; x += widths[i] + 2, i++) {
            if (p.state.tab() == tabs[i]) s.press(0, x, widths[i], 18, p.go(p.state.withTab(tabs[i])), null);
        }
        balance(p);
    }

    /** The balance in a 44 x 16 box (wider for a bigger number), ending at x = 379. */
    private static void balance(Painter p) {
        Sheet s = p.sheet;
        long amount = p.snap.balance();
        String text = Widgets.cash(amount);
        int w = 19 + TextWidth.visible(text, false);
        int x = W - 1 - w;
        s.stretchAt(1, x, w, s.art(), "v5_saldo");
        s.pieceAt(4, x + 3, DialogArt.ui(), "cash");
        s.textAt(5, x + 14, text, SALDO);
        s.hit(0, x, w, 18, p.go(p.state), p.hint("saldo", text, p.snap.symbol()));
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
        // nothing in use in an open place: the rarest one the player has; "Vazio" only for who has none
        return p.state.place() == null ? null : owned(p).stream().findFirst().orElse(null);
    }

    private static List<Card> owned(Painter p) {
        return p.snap.cards().stream().filter(c -> c.state() != OwnState.LOCKED).sorted(ORDER).toList();
    }

    static @Nullable Card worn(@NotNull Painter p, @NotNull Category place) {
        for (Card c : p.snap.equipped()) if (c.entry().category() == place) return c;
        return null;
    }

    static void stage(Painter p, @Nullable Card card) {
        Sheet s = p.sheet;
        s.plateAt(PANEL_Y, 0, "v5_painel_228");
        s.plateAt(25, 4, "v5_palco_" + (card == null ? "vazio" : card.entry().rarity().id()));
        // only a refusal is written over the stage: what worked shows in the check mark and the name
        GuiState.Notice notice = p.state.notice();
        if (notice != null && !notice.good()) s.centerAt(27, 4, 224, TextWidth.fit(notice.text(), 212, false), F_RED);
        if (card == null) {
            s.centerAt(PANEL_Y + 70, 4, 224, Texts.t("gui.visual.vazio"), F_DIM);
            return;
        }
        CatalogEntry e = card.entry();
        if (p.turns.test(e.id())) {
            p.turning = e.id();
        } else {
            // 208 x 144, its foot under the band of the name
            String big = p.samples.bigId(p.state.tab() == GuiState.Tab.COLECAO ? p.samples.albumId(e.id()) : e.id());
            s.pieceAt(27, 114 - SampleArt.SAMPLE_W, p.samples.pieces(big), big);
        }
        // the tag and the name, centred together in the band at the bottom
        int tag = Painter.rarityWidth(s.art(), e.rarity());
        String name = TextWidth.fit(e.name(), 212 - tag - 6, false);
        int x = 114 - (tag + 6 + TextWidth.visible(name, false)) / 2;
        s.plateAt(159, x, "v2_etq_" + e.rarity().id());
        s.textAt(160, x + tag + 5, name, F_TEXT); // 5 px after the tag, as in the reference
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
            s.plateAt(y, x, "v5_c" + w + "x48_" + (worn == null ? "vazio" : worn.entry().rarity().id()));
            if (worn == null) {
                centred(s, y + 24, x + w / 2, Texts.t("gui.visual.vazio"), EMPTY_WORD);
            } else {
                String thumb = p.samples.thumbId(worn.entry().id());
                s.pieceAt(y + 12, x + (w - PIECE_W) / 2, p.samples.pieces(thumb), thumb);
            }
            String label = place == null ? Texts.t("gui.visual.extras") : Texts.t("gui.categoria." + place.id());
            s.textAt(y + 4, x + 4, label, worn == null ? EMPTY_LABEL : F_TEXT);
            int waiting = place == null ? p.snap.capsules().values().stream().mapToInt(Capsule::count).sum() : 0;
            if (waiting > 0) {
                s.plateAt(y + 3, x + w - 14, "v5_numero");
                centred(s, y + 5, x + w - 8, String.valueOf(waiting), F_TEXT);
            }
            GuiState next = place == null ? p.state.withEquipped(true).withSelected(null).withPage(0) : p.state.withPlace(place);
            s.hit(SLOT_HIT_Y[i / 2], x, w, SLOT_HIT_H[i / 2], p.go(next), p.hint("lugar", label));
        }
    }

    // ---- Extras: one row per piece the player has; the button turns the chosen one on or off

    private static void extras(Painter p, @Nullable Card chosen) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        List<Card> mine = p.snap.products();
        int pages = pages(mine.size(), ROWS_PER_PAGE);
        back(p, Texts.t("gui.visual.extras"), st.withEquipped(false).withSelected(null).withPage(0), pages > 1 ? 294 : 314);
        int page = Math.min(st.page(), pages - 1);
        for (int i = 0; i < ROWS_PER_PAGE && page * ROWS_PER_PAGE + i < mine.size(); i++) {
            Card card = mine.get(page * ROWS_PER_PAGE + i);
            CatalogEntry e = card.entry();
            boolean on = chosen != null && chosen.entry().id().equals(e.id());
            int y = PIECES_Y + i * 33;
            s.plateAt(y, 236, "v5_c138x31" + (on ? "s_" : "_") + e.rarity().id());
            String thumb = p.samples.thumbId(e.id());
            s.pieceAt(y - 2, 238, p.samples.pieces(thumb), thumb);
            s.textAt(y + 6, 283, TextWidth.fit(e.name(), 88, false), F_TEXT);
            boolean worn = card.state() == OwnState.EQUIPPED;
            String second = secondLine(p.snap, card);
            s.textAt(y + 18, 283, second, worn ? ON : second.startsWith(Texts.t("gui.extras.capsula")) ? CAPSULE : EMPTY_LABEL);
            GuiState pick = st.withSelected(e.id()).withPage(page).withSelected(e.id());
            s.hit(ROW_HIT_Y[i], 236, 138, ROW_HIT_H[i], p.go(pick), p.tips.entry(card, p.snap, on));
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
            button(p, BOTTOM_Y, 236, each == 0 ? 138 : 68, worn ? Widgets.Tone.NEUTRO : Widgets.Tone.VERDE,
                    Texts.t(worn ? "gui.extras.desligar" : "gui.extras.ligar"),
                    p.click(player -> {
                        if (worn) p.actions.unequip(player, st, id);
                        else p.actions.equip(player, st, id);
                    }), null);
        }
        if (each > 0) {
            button(p, BOTTOM_Y, toggle ? 306 : 236, toggle ? 68 : 138, Widgets.Tone.VERDE,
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

    private static int pages(int size, int per) {
        return Math.max(1, (size + per - 1) / per);
    }

    /**
     * An 18-px button drawn at {@code y}. At the foot of the body its last 3 px have no line of clicks, so the area
     * there starts 3 px higher instead.
     */
    static void button(Painter p, int y, int x, int w, Widgets.Tone tone, String label,
                       @Nullable net.kyori.adventure.text.event.ClickEvent<?> click,
                       @Nullable net.kyori.adventure.text.event.HoverEvent<?> hint) {
        if (y != BOTTOM_Y) {
            Widgets.button(p.sheet, y, x, w, Widgets.Button.of(tone, 18), label, click, hint);
            return;
        }
        // Widgets greys a button it cannot click where it is drawn, so the plate and label are laid here
        boolean off = click == null;
        p.sheet.stretchOnAt(y, x, w, DialogArt.ui(), "bt_" + (off ? Widgets.Tone.OFF : tone).name().toLowerCase(java.util.Locale.ROOT) + "_18");
        p.sheet.centerAt(y + 4, x + 4, x + w - 4, label, off ? LABEL_OFF : F_TEXT);
        if (!off) p.sheet.hit(y - 3, x, w, 18, click, hint);
    }

    /** An 18-px arrow button with its arrow {@code down} px from its top; grey with no click when there is nowhere to go. */
    static void arrow(Painter p, int y, int x, int down, String side, @Nullable GuiState to, @Nullable String hint) {
        button(p, y, x, 20, Widgets.Tone.NEUTRO, "", to == null ? null : p.go(to), hint == null ? null : p.hint(hint));
        p.sheet.pieceAt(y + down, x + 8, DialogArt.ui(), "ar_" + side + (to == null ? "_off" : ""));
    }

    /** {@code text} around {@code centre}, rounded to the right like the references. */
    static void centred(Sheet s, int y, int centre, String text, Sheet.Style style) {
        s.textAt(y, centre - TextWidth.visible(text, false) / 2, text, style);
    }

    /** The title around {@code centre}, rounded to the right like the reference. */
    private static void title(Sheet s, int centre, String text) {
        centred(s, 31, centre, text, TITLE);
    }

    /** The way back of Extras and of a collection piece, with the title centred in the rest of the panel. */
    static void back(Painter p, String title, GuiState to, int centre) {
        arrow(p, 26, 236, 5, "esq", to, "voltar");
        title(p.sheet, centre, title);
    }

    /** The Extras pager, beside the title. */
    private static void arrows(Painter p, int page, int pages) {
        if (pages < 2) return;
        arrow(p, 26, 332, 6, "esq", page > 0 ? p.state.withPage(page - 1) : null, null);
        arrow(p, 26, 354, 6, "dir", page < pages - 1 ? p.state.withPage(page + 1) : null, null);
    }

    // ---- one place: the pieces the player owns for it

    private static void place(Painter p, Category place, @Nullable Card shown) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        List<Card> owned = owned(p);
        int pages = pages(owned.size(), PIECES_PER_PAGE);
        int page = Math.min(st.page(), pages - 1);
        arrow(p, 26, 236, 6, "esq", st.withPlace(null), "voltar");
        title(s, pages > 1 ? 294 : 316, Texts.t("gui.categoria." + place.id()));
        arrows(p, page, pages);
        for (int i = 0; i < PIECES_PER_PAGE && page * PIECES_PER_PAGE + i < owned.size(); i++) {
            Card card = owned.get(page * PIECES_PER_PAGE + i);
            CatalogEntry e = card.entry();
            boolean on = card.state() == OwnState.EQUIPPED;
            int x = 236 + (i % 4) * (MINI_W + 2);
            int y = MINIS_Y + (i / 4) * 27;
            s.plateAt(y, x, (on ? "v5_minis_" : "v5_mini_") + e.rarity().id());
            String mini = p.samples.miniatureId(e.id());
            s.pieceAt(y, x, p.samples.pieces(mini), mini);
            if (on) s.artAt(y + 2, x + 20, "v5_visto");
            s.hit(y, x, MINI_W, 27, p.click(player -> p.actions.equip(player, st, e.id())), p.tips.entry(card, p.snap, on));
        }
        if (owned.isEmpty()) s.centerAt(PIECES_Y + 22, 236, 374, Texts.t("gui.visual.nenhuma"), DIM);

        // what is in use here; the buttons are grey without it, and "Ver em mim" also in combat or in a match
        String id = shown != null && shown.state() == OwnState.EQUIPPED ? shown.entry().id() : null;
        Widgets.button(s, OFF_Y, 236, 68, Widgets.Button.of(Widgets.Tone.NEUTRO, 18), Texts.t("gui.visual.ver-em-mim"),
                id == null || p.busy ? null : p.click(player -> p.actions.preview(player, st, id)), p.hint("previa"));
        if (id != null && p.busy) s.hit(OFF_Y, 236, 68, 18, null, p.hint("em-combate"));
        Widgets.button(s, OFF_Y, 306, 68, Widgets.Button.of(Widgets.Tone.NEUTRO, 18), Texts.t("gui.visual.tirar"),
                id == null ? null : p.click(player -> p.actions.unequip(player, st, id)), null);
    }
}
