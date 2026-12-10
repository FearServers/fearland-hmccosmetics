package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;

import com.hibiscusmc.hmccosmetics.fearland.gui.GuiState.Tab;
import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Group;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * The frame of the dialog (window, header, tabs) and the Coleção page. Coordinates are in pixels from the top-left of
 * the body (420 x 234); where a number looks odd it is because the baked art fixes it: pieces with a {@code dy} sit
 * at {@code y = 9 L + dy}, so cards and buttons go to multiples of 9 plus their dy. Two drawings never share pixels
 * of one text line, which is why a card's state mark sits on a line below its thumbnail's top.
 */
final class Pages {

    static final int W = 420;
    static final int LINES = 26;

    static final int TAB_X = 7;
    static final int TAB_Y = 27;
    static final int TAB_STEP = 102;
    static final int TAB_W = 100;

    // Coleção: three panels from y 63
    static final int ESQ_X = 7;
    static final int CEN_X = 107;
    static final int CEN_W = 184;
    static final int DIR_X = 295;
    static final int DIR_W = 118;
    static final int PER_PAGE = 4;

    static final int CARD_W = 86;
    static final int CARD_H = 70;
    static final int CARD_STEP_X = 90;
    static final int CARD_STEP_Y = 72;
    static final int CARD_Y0 = 69;

    /** The width of a right panel's sample, text and buttons. */
    static final int DETAIL_W = 104;

    private Pages() {}

    /** Draws the page of {@code p.state.tab()} onto the sheet. */
    static void draw(@NotNull Painter p) {
        chrome(p);
        switch (p.state.tab()) {
            case COLECAO -> collection(p);
            case LOJA -> ShopPage.draw(p);
            case PRESETS -> PresetsPage.draw(p);
            case TOP -> TopPage.draw(p);
        }
    }

    // ---- frame

    private static String subtitle(Tab tab) {
        return switch (tab) {
            case COLECAO -> "Coleção · escolhe, equipa e compra";
            case LOJA -> "Loja · vitrine rotativa";
            case PRESETS -> "Presets · conjuntos guardados";
            case TOP -> "Top · quem tem mais cosméticos";
        };
    }

    static void chrome(Painter p) {
        Sheet s = p.sheet;
        s.base(0, "janela");
        p.text(7, 12, "FEARLAND COSMETICS", F_GOLD_B);
        // a notice (the answer to the last action) takes the place of the subtitle
        GuiState.Notice notice = p.state.notice();
        if (notice != null) p.text(17, 12, TextWidth.fit(notice.text(), 300, false), notice.good() ? F_GREEN : F_RED);
        else p.text(17, 12, subtitle(p.state.tab()), F_DIM);

        // the balance, short ("12,4 mi") so it never pushes the header; the exact value is in its hover
        String amount = Format.compact(p.snap.balance());
        int width = TextWidth.visible(amount, true);
        int tx = 408 - width;
        p.text(9, tx, amount, F_CASH.asBold());
        p.coin(9, tx - COIN_W - 3);
        s.hit(9, tx - COIN_W - 3, width + COIN_W + 4, 9, p.go(p.state),
                p.tip("Saldo: " + Format.number(p.snap.balance()) + " " + p.snap.symbol() + " cash"));

        s.base(TAB_X, "abas_" + p.state.tab().id());
        for (Tab tab : Tab.values()) {
            int x = TAB_X + tab.ordinal() * TAB_STEP;
            boolean on = tab == p.state.tab();
            p.text(TAB_Y + 5, x + 25, tab.title().toUpperCase(java.util.Locale.ROOT), on ? F_TEXT_B : F_TEXT2);
            if (!on) s.hit(TAB_Y, x, TAB_W, 17, p.go(p.state.withTab(tab)), p.tip(tab.title()));
        }
    }

    // ---- Coleção

    static int pageCount(@NotNull Snapshot snap) {
        return Math.max(1, (snap.cards().size() + PER_PAGE - 1) / PER_PAGE);
    }

    static @NotNull List<Card> pageCards(@NotNull Snapshot snap, @NotNull GuiState state) {
        int page = Math.min(state.page(), pageCount(snap) - 1);
        int from = page * PER_PAGE;
        return snap.cards().subList(Math.min(from, snap.cards().size()), Math.min(from + PER_PAGE, snap.cards().size()));
    }

    /** The card the right panel shows: the one clicked, or the first of the page. */
    static @Nullable Card selectedCard(@NotNull Snapshot snap, @NotNull GuiState state) {
        if (snap.cards().isEmpty()) return null;
        if (state.selected() != null) {
            for (Card c : snap.cards()) if (c.entry().id().equals(state.selected())) return c;
        }
        List<Card> page = pageCards(snap, state);
        return page.isEmpty() ? snap.cards().get(0) : page.get(0);
    }

    static @Nullable Card selectedProduct(@NotNull Snapshot snap, @NotNull GuiState state) {
        if (snap.products().isEmpty()) return null;
        return snap.products().get(Math.min(Math.max(state.shopIndex(), 0), snap.products().size() - 1));
    }

    private static String shortName(Category c) {
        return switch (c) {
            case ACESSORIOS -> "Acessórios";
            case BALOES -> "Balões";
            case AURAS -> "Auras";
            case RASTROS -> "Rastros";
            case SALTOS -> "Saltos";
            case CORES_CHAT -> "Cores chat";
            case ENTRADA -> "Entrada";
            case SAIDA -> "Saída";
            case TAG_ULTRA -> "Tag Ultra";
            case KILL -> "Kill";
            case MORTE -> "Morte";
        };
    }

    static void collection(Painter p) {
        Sheet s = p.sheet;
        GuiState st = p.state;
        Snapshot snap = p.snap;
        Card sel = selectedCard(snap, st);

        s.base(ESQ_X, "col_esq_" + categoryPiece(st.category()));
        s.base(CEN_X, "col_cen");
        s.base(DIR_X, "col_dir");
        int fx = CEN_X + CEN_W - 98;
        s.base(fx, "bt_filtro_" + (st.onlyOwned() ? 1 : 0));
        String rarity = sel == null ? "comum" : sel.entry().rarity().id();
        s.base(DIR_X + 4, "amo_col_" + rarity);

        // ---- left panel: four groups, only the active one open, its subcategories under a guide line
        p.text(49, 11, "CATEGORIAS", F_DIM);
        int y = 72;
        for (Group g : Group.values()) {
            boolean open = g == st.category().group();
            Category first = Category.of(g).get(0);
            GuiState target = open ? st : st.withCategory(first);
            s.hit(y, ESQ_X + 4, 88, 17, p.go(target), p.tip(g.title()));
            p.text(y + 5, ESQ_X + 21, g.title(), open ? F_TEXT : TEXT);
            y += 18;
            if (!open) continue;
            for (Category c : Category.of(g)) {
                Snapshot.Count count = snap.counts().get(c);
                boolean here = count == null || count.enabled();
                String hover = count == null ? c.title() : c.title() + " · " + count.owned() + "/" + count.total()
                        + (here ? "" : " · indisponível neste servidor");
                s.hit(y + 1, ESQ_X + 12, 80, 15, p.go(st.withCategory(c)), p.tip(hover));
                p.text(y + 5, ESQ_X + 28, shortName(c), c == st.category() ? PURPLE : here ? TEXT2 : DIM);
                y += 18;
            }
        }
        // the foot of the column: the whole collection (under the kit's rule, or one line under the open CHAT group)
        int owned = 0, total = 0;
        for (Snapshot.Count n : snap.counts().values()) { owned += n.owned(); total += n.total(); }
        if (st.category().group() == Group.CHAT) {
            s.centerAt(219, ESQ_X + 4, ESQ_X + 92, "Total " + owned + " / " + total, GOLD);
        } else {
            s.centerAt(208, ESQ_X + 4, ESQ_X + 92, "A TUA COLEÇÃO", DIM);
            s.centerAt(218, ESQ_X + 4, ESQ_X + 92, owned + " / " + total, GOLD_B);
        }

        // ---- center: count, filter, cards, pager
        Snapshot.Count count = snap.counts().get(st.category());
        if (count != null) p.text(49, CEN_X + 4, count.owned() + "/" + count.total(), F_GOLD);
        p.text(50, fx + 19, "Só adquiridos", st.onlyOwned() ? F_TEXT : F_TEXT2);
        s.hit(47, fx, 98, 13, p.go(st.withOnlyOwned(!st.onlyOwned())), p.tip("Mostrar só os cosméticos adquiridos"));

        List<Card> cards = pageCards(snap, st);
        for (int i = 0; i < cards.size(); i++) {
            card(p, cards.get(i), CEN_X + 4 + (i % 2) * CARD_STEP_X, CARD_Y0 + (i / 2) * CARD_STEP_Y, sel);
        }
        if (cards.isEmpty()) {
            s.centerAt(120, CEN_X + 4, CEN_X + CEN_W - 4, st.onlyOwned() ? "Nada adquirido aqui" : "Sem cosméticos", DIM);
            if (st.onlyOwned()) s.centerAt(131, CEN_X + 4, CEN_X + CEN_W - 4, "nesta categoria", DIM);
        }
        pager(p, pageCount(snap), Math.min(st.page(), pageCount(snap) - 1));

        // ---- right: the selected cosmetic
        detail(p, sel);
    }

    private static String categoryPiece(Category c) {
        return c.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** The rarity in a dark ink of its color, to read on the light panels (the tooltip keeps the light color). */
    static Sheet.Style rarityStyle(CatalogEntry e) {
        return Sheet.Style.of(TextColor.color(rarityInk(e.rarity())), false);
    }

    static int rarityInk(com.hibiscusmc.hmccosmetics.fearland.model.Rarity r) {
        return switch (r) {
            case COMUM -> 0x5A6778;
            case RARA -> 0x1F62C4;
            case EPICA -> 0x7E2FC0;
            case LENDARIA -> 0x9A6200;
            case DIVINA -> 0x0F8079;
            case EXCLUSIVA -> 0xC2302C;
        };
    }

    static String stateMark(OwnState state) {
        return switch (state) {
            case LOCKED -> "est_bloq";
            case OWNED, ACCESS -> "est_adq";
            case EQUIPPED -> "est_equip";
        };
    }

    static String stateTitle(OwnState state) {
        return switch (state) {
            case LOCKED -> "Bloqueado";
            case OWNED -> "Adquirido";
            case ACCESS -> "Acesso total";
            case EQUIPPED -> "Equipado";
        };
    }

    static Sheet.Style stateStyle(OwnState state) {
        return state == OwnState.LOCKED ? DIM : GREEN;
    }

    // A card: the thumbnail (the cosmetic in its own framing, or its chat line), the state in the thumbnail's corner,
    // the name on up to two lines and the rarity always under it.
    private static void card(Painter p, Card card, int x, int y, @Nullable Card sel) {
        Sheet s = p.sheet;
        CatalogEntry e = card.entry();
        boolean on = sel != null && sel.entry().id().equals(e.id());
        s.artAt(y, x, "card_" + e.rarity().id() + (on ? "_s" : ""));
        if (e.physical()) {
            s.pieceAt(y + 3, x + 3, p.samples.pieces(), p.samples.cardId(e.id()));
        } else {
            s.artAt(y + 3, x + 3, "chat_c_" + e.rarity().id());
            chatLine(p, e, y + 13, x + 3 + 8, x + 3 + 74, 2);
        }
        s.artAt(y + 30, x + 3 + 70, stateMark(card.state()));
        // on the dark case: the name in light text, the rarity on its pill
        List<String> name = TextWidth.lines(e.name(), CARD_W - 6, false, 2);
        Sheet.Style look = card.state() == OwnState.LOCKED ? F_TEXT2 : F_TEXT;
        for (int i = 0; i < name.size(); i++) p.text(y + 41 + i * 9, x + 4, name.get(i), look);
        // one name line leaves room to breathe under it; two fill the case down to the pill
        p.badge(y + 41 + name.size() * 9 + (name.size() == 1 ? 2 : 0), x + 3, e.rarity());
        // 66 px: the click stops a line above the next row of cards, which starts on the line where this one ends
        s.hit(y, x, CARD_W, 66, p.go(p.state.withSelected(e.id())), p.tips.entry(e, card.state(), p.snap.symbol()));
    }

    /** The example line of a chat cosmetic, wrapped and centered, from {@code y}; its description when there is none. */
    static void chatLine(Painter p, CatalogEntry e, int y, int left, int right, int rows) {
        Component sample = p.snap.chat(e.id());
        if (sample != null) {
            p.chat(y, left, right, flatten(sample), rows);
        } else {
            List<String> lines = TextWidth.lines(e.description().isBlank() ? e.name() : e.description(), right - left, false, rows);
            for (int i = 0; i < lines.size(); i++) p.sheet.centerAt(y + i * 9, left, right, lines.get(i), F_TEXT2);
        }
    }

    private static void pager(Painter p, int pages, int page) {
        Sheet s = p.sheet;
        int left = CEN_X + 10;
        int right = CEN_X + CEN_W - 21;
        boolean canPrev = page > 0;
        boolean canNext = page < pages - 1;
        s.artAt(217, left, canPrev ? "fl_esq_on" : "fl_esq_off");
        s.artAt(217, right, canNext ? "fl_dir_on" : "fl_dir_off");
        if (canPrev) s.hit(217, left, 11, 9, p.go(p.state.withPage(page - 1)), p.tip("Página anterior"));
        if (canNext) s.hit(217, right, 11, 9, p.go(p.state.withPage(page + 1)), p.tip("Página seguinte"));
        s.centerAt(218, left + 12, right - 1, (page + 1) + " / " + pages, TEXT2);
    }

    private static void detail(Painter p, @Nullable Card sel) {
        Sheet s = p.sheet;
        int x = DIR_X + 7;
        if (sel == null) {
            s.pieceAt(72, x, p.samples.pieces(), "sample_base");
            p.text(49, DIR_X + 4, "DETALHES", F_DIM);
            s.centerAt(160, DIR_X + 4, DIR_X + DIR_W - 4, "Nada selecionado", DIM);
            return;
        }
        CatalogEntry e = sel.entry();
        p.text(49, DIR_X + 4, TextWidth.fit(e.category().title().toUpperCase(java.util.Locale.ROOT), DIR_W - 6, true),
                F_TEXT2.asBold());
        sampleOrChat(p, e, x, 72);
        info(p, sel, x, 148, 177);
        detailButton(p, sel, x, 189);
        if (e.physical()) {
            p.button(207, x, DETAIL_W, "escuro", "PRÉVIA", -1,
                    p.click(player -> p.actions.preview(player, p.state, e.id())), p.tip("Pré-visualizar no mundo"));
        }
    }

    /**
     * The text of a right panel from {@code y}: the name in the rarity color (up to two lines), "rarity · state", and
     * as much of the description as fits up to {@code lastY} (the top of its last line).
     */
    static void info(Painter p, Card sel, int x, int y, int lastY) {
        CatalogEntry e = sel.entry();
        for (String line : TextWidth.lines(e.name(), DETAIL_W, true, 2)) {
            p.text(y, x, line, rarityStyle(e).asBold());
            y += 9;
        }
        y += 3;
        int w = p.badge(y, x - 1, e.rarity()) - 1;
        p.text(y, x + w + 4, stateTitle(sel.state()), stateStyle(sel.state()));
        y += 12;
        int rows = Math.max(0, (lastY - y) / 9 + 1);
        if (rows == 0) return;
        List<String> desc = TextWidth.lines(e.description().isBlank() ? "Sem descrição." : e.description(), DETAIL_W, false, rows);
        for (int i = 0; i < desc.size(); i++) p.text(y + i * 9, x, desc.get(i), DIM);
    }

    /** The big sample, or for a chat cosmetic its chat stage with the example line, top-left at {@code x, y}. */
    static void sampleOrChat(Painter p, CatalogEntry e, int x, int y) {
        Sheet s = p.sheet;
        if (e.physical()) {
            s.pieceAt(y, x, p.samples.pieces(), p.samples.sampleId(e.id()));
            return;
        }
        s.artAt(y, x, "chat_g_" + e.rarity().id());
        p.text(y + 12, x + 9, CHAT_BEFORE, F_DIM);
        chatLine(p, e, y + 27, x + 9, x + SampleArt.SAMPLE_W - 7, 3);
        p.text(y + 57, x + 9, CHAT_AFTER, F_DIM);
    }

    /** The lines around the example in the chat panel: the cosmetic is read as one line among others in a chat. */
    static final String CHAT_BEFORE = "Kaio: bora x1?";
    static final String CHAT_AFTER = "Luna: gg";

    /** A vitrine item outside the current selection cannot be bought: the backend answers NOT_FOR_SALE, so the button says so. */
    static boolean vitrineOnly(@NotNull Snapshot snap, @NotNull CatalogEntry e) {
        if (e.origin() != com.hibiscusmc.hmccosmetics.fearland.model.Origin.VITRINE) return false;
        return snap.showcase() == null || !snap.showcase().products().contains(e.id());
    }

    private static void detailButton(Painter p, Card sel, int x, int y) {
        CatalogEntry e = sel.entry();
        String id = e.id();
        int w = DETAIL_W;
        boolean ultraBlocked = e.category() == Category.TAG_ULTRA && !p.snap.ultra();
        switch (sel.state()) {
            case EQUIPPED -> p.button(y, x, w, "escuro", "REMOVER", -1,
                    p.click(player -> p.actions.toggle(player, p.state, id)), null);
            case OWNED, ACCESS -> p.button(y, x, w, ultraBlocked ? "off" : "verde", ultraBlocked ? "REQUER ULTRA" : "EQUIPAR", -1,
                    p.click(player -> p.actions.toggle(player, p.state, id)), ultraBlocked ? p.tip("Requer VIP Ultra") : null);
            case LOCKED -> {
                if (vitrineOnly(p.snap, e)) {
                    p.button(y, x, w, "off", "SÓ NA VITRINE", -1, null, null);
                } else if (e.sold()) {
                    p.button(y, x, w, p.snap.balance() >= e.price() ? "verde" : "off", "COMPRAR", e.price(),
                            p.click(player -> p.actions.buy(player, p.state, id)), null);
                } else {
                    p.button(y, x, w, "off", e.origin().title().toUpperCase(java.util.Locale.ROOT), -1, null, null);
                }
            }
        }
    }
}
