package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.gui.GuiState.Tab;
import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Group;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import net.kyori.adventure.text.format.TextColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;
import com.hibiscusmc.hmccosmetics.fearland.gui.Painter.Seg;

/**
 * The frame of the dialog (window, header, tabs) and the Coleção page. Coordinates are in pixels from the top-left of
 * the body (420 x 234); where a number looks odd it is because the baked art fixes it: pieces with a {@code dy} sit
 * at {@code y = 9 L + dy}, so cards and buttons go to multiples of 9 plus their dy.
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
    static final int DIR_X = 267;
    static final int PER_PAGE = 4;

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
        p.text(7, 12, "FEARLAND COSMETICS", GOLD_B);
        p.text(17, 12, subtitle(p.state.tab()), DIM);

        String amount = Format.number(p.snap.balance());
        int tx = 408 - TextWidth.visible(amount, false);
        p.text(7, tx, amount, GOLD);
        p.coin(7, tx - COIN_W - 3);
        GuiState.Notice notice = p.state.notice();
        if (notice != null) s.rightAt(17, 190, 408, notice.text(), notice.good() ? GREEN : RED);

        s.base(TAB_X, "abas_" + p.state.tab().id());
        for (Tab tab : Tab.values()) {
            int x = TAB_X + tab.ordinal() * TAB_STEP;
            boolean on = tab == p.state.tab();
            p.text(TAB_Y + 5, x + 25, tab.title().toUpperCase(java.util.Locale.ROOT), on ? TEXT_B : TEXT2);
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
        s.base(CEN_X + 156 - 98, "bt_filtro_" + (st.onlyOwned() ? 1 : 0));
        String rarity = sel == null ? "comum" : sel.entry().rarity().id();
        s.base(DIR_X + 11, "amo_col_" + rarity);

        // ---- left panel: four groups, only the active one open
        p.text(49, 11, "CATEGORIAS", DIM);
        int y = 72;
        for (Group g : Group.values()) {
            boolean open = g == st.category().group();
            Category first = Category.of(g).get(0);
            GuiState target = open ? st : st.withCategory(first);
            s.hit(y, ESQ_X + 4, 88, 17, p.go(target), p.tip(g.title()));
            p.text(y + 5, ESQ_X + 23, g.title(), open ? TEXT : TEXT2);
            y += 18;
            if (!open) continue;
            for (Category c : Category.of(g)) {
                Snapshot.Count count = snap.counts().get(c);
                boolean here = count == null || count.enabled();
                String hover = count == null ? c.title() : c.title() + " · " + count.owned() + "/" + count.total()
                        + (here ? "" : " · indisponível neste servidor");
                s.hit(y + 1, ESQ_X + 8, 80, 15, p.go(st.withCategory(c)), p.tip(hover));
                p.text(y + 5, ESQ_X + 24, shortName(c), c == st.category() ? TEXT : here ? TEXT2 : DIM);
                y += 18;
            }
        }

        // ---- center: count, filter, cards, pager
        Snapshot.Count count = snap.counts().get(st.category());
        if (count != null) p.text(49, CEN_X + 4, count.owned() + "/" + count.total(), GOLD);
        int fx = CEN_X + 156 - 98;
        p.text(50, fx + 19, "Só adquiridos", st.onlyOwned() ? TEXT : TEXT2);
        s.hit(47, fx, 98, 13, p.go(st.withOnlyOwned(!st.onlyOwned())), p.tip("Mostrar só os cosméticos adquiridos"));

        List<Card> cards = pageCards(snap, st);
        for (int i = 0; i < cards.size(); i++) card(p, cards.get(i), CEN_X + 4 + (i % 2) * 76, 69 + (i / 2) * 72, sel);
        if (cards.isEmpty()) {
            s.centerAt(120, CEN_X + 4, CEN_X + 152, st.onlyOwned() ? "Nada adquirido aqui" : "Sem cosméticos", DIM);
            if (st.onlyOwned()) s.centerAt(131, CEN_X + 4, CEN_X + 152, "nesta categoria", DIM);
        }
        pager(p, pageCount(snap), Math.min(st.page(), pageCount(snap) - 1));

        // ---- right: the selected cosmetic
        detail(p, sel);
    }

    private static String categoryPiece(Category c) {
        return c.name().toLowerCase(java.util.Locale.ROOT);
    }

    private static void card(Painter p, Card card, int x, int y, @Nullable Card sel) {
        Sheet s = p.sheet;
        CatalogEntry e = card.entry();
        boolean on = sel != null && sel.entry().id().equals(e.id());
        s.artAt(y, x, "card_" + e.rarity().id() + (on ? "_s" : ""));
        s.sampleAt(y + 3, x + 8, p.samples, p.samples.cardId(e.id()));
        p.text(y + 48, x + 6, TextWidth.fit(e.name(), 50, false), card.state() == OwnState.LOCKED ? TEXT2 : TEXT);
        p.text(y + 57, x + 6, e.rarity().title(), Sheet.Style.of(TextColor.color(e.rarity().color()), true));
        s.artAt(y + 48, x + 58, switch (card.state()) {
            case LOCKED -> "est_bloq";
            case OWNED -> "est_adq";
            case EQUIPPED -> "est_equip";
        });
        s.hit(y, x, 72, 66, p.go(p.state.withSelected(e.id())), p.tips.entry(e, card.state(), p.snap.symbol()));
    }

    private static void pager(Painter p, int pages, int page) {
        Sheet s = p.sheet;
        int left = CEN_X + 10;
        int right = CEN_X + 156 - 21;
        boolean canPrev = page > 0;
        boolean canNext = page < pages - 1;
        s.artAt(208, left, canPrev ? "fl_esq_on" : "fl_esq_off");
        s.artAt(208, right, canNext ? "fl_dir_on" : "fl_dir_off");
        if (canPrev) s.hit(208, left, 11, 9, p.go(p.state.withPage(page - 1)), p.tip("Página anterior"));
        if (canNext) s.hit(208, right, 11, 9, p.go(p.state.withPage(page + 1)), p.tip("Página seguinte"));
        s.centerAt(209, left + 12, right - 1, (page + 1) + " / " + pages, TEXT2);
    }

    private static void detail(Painter p, @Nullable Card sel) {
        Sheet s = p.sheet;
        int x = DIR_X + 8;
        if (sel == null) {
            s.sampleAt(72, DIR_X + 13, p.samples, "sample_base");
            p.text(48, DIR_X + 4, "DETALHES", DIM);
            s.centerAt(170, DIR_X + 4, DIR_X + 142, "Nada selecionado", DIM);
            return;
        }
        CatalogEntry e = sel.entry();
        p.text(48, DIR_X + 4, TextWidth.fit(e.category().title().toUpperCase(java.util.Locale.ROOT), 138, true), Sheet.Style.of(Painter.C_TEXT2, true).asBold());
        sampleOrChat(p, e, DIR_X + 13, 72, 70);
        p.text(166, x, TextWidth.fit(e.name(), 130, true), Sheet.Style.of(TextColor.color(e.rarity().color()), true).asBold());
        p.text(176, x, e.rarity().title(), Sheet.Style.of(TextColor.color(e.rarity().color()), true));
        if (e.physical()) {
            String link = "Prévia ▸";
            int lw = TextWidth.visible(link, false);
            p.text(176, x + 130 - lw, link, BLUE);
            s.hit(176, x + 130 - lw, lw, 8, p.click(player -> p.actions.preview(player, p.state, e.id())), p.tip("Pré-visualizar no mundo"));
        }
        List<String> desc = TextWidth.wrap(e.description().isBlank() ? "Sem descrição." : e.description(), 130);
        for (int i = 0; i < Math.min(2, desc.size()); i++) {
            String line = desc.get(i);
            if (i == 1 && desc.size() > 2) line = TextWidth.fit(line + " ...", 130, false);
            p.text(186 + i * 9, x, line, DIM);
        }
        detailButton(p, sel, x);
    }

    /** The big sample, or for a chat cosmetic the example text inside the same frame ({@code frameY} is the frame's top). */
    static void sampleOrChat(Painter p, CatalogEntry e, int x, int y, int frameY) {
        Sheet s = p.sheet;
        if (e.physical()) {
            s.sampleAt(y, x, p.samples, p.samples.sampleId(e.id()));
            return;
        }
        int left = x + 2;
        int right = x + SampleArt.SAMPLE_W - 2;
        s.centerAt(frameY + 12, left, right, "NO CHAT", DIM);
        if (p.snap.chatSample() != null) {
            List<Seg> segs = flatten(p.snap.chatSample());
            int w = Math.min(width(segs), right - left);
            p.flow(frameY + 40, left + (right - left - w) / 2, right - left, segs);
        } else {
            List<String> lines = TextWidth.wrap(e.description().isBlank() ? e.name() : e.description(), right - left);
            for (int i = 0; i < Math.min(3, lines.size()); i++) s.centerAt(frameY + 34 + i * 10, left, right, lines.get(i), TEXT2);
        }
    }

    /** A vitrine item outside the current selection cannot be bought: the backend answers NOT_FOR_SALE, so the button says so. */
    static boolean vitrineOnly(@NotNull Snapshot snap, @NotNull CatalogEntry e) {
        if (e.origin() != com.hibiscusmc.hmccosmetics.fearland.model.Origin.VITRINE) return false;
        return snap.showcase() == null || !snap.showcase().products().contains(e.id());
    }

    private static void detailButton(Painter p, Card sel, int x) {
        CatalogEntry e = sel.entry();
        String id = e.id();
        int y = 207;
        boolean ultraBlocked = e.category() == Category.TAG_ULTRA && !p.snap.ultra();
        switch (sel.state()) {
            case EQUIPPED -> p.button(y, x, 130, "borda", "REMOVER", -1,
                    p.click(player -> p.actions.toggle(player, p.state, id)), null);
            case OWNED -> p.button(y, x, 130, ultraBlocked ? "off" : "azul", ultraBlocked ? "REQUER VIP ULTRA" : "EQUIPAR", -1,
                    p.click(player -> p.actions.toggle(player, p.state, id)), null);
            case LOCKED -> {
                if (vitrineOnly(p.snap, e)) {
                    p.button(y, x, 130, "off", "SÓ NA VITRINE", -1, null, null);
                } else if (e.sold()) {
                    p.button(y, x, 130, p.snap.balance() >= e.price() ? "azul" : "off", "COMPRAR", e.price(),
                            p.click(player -> p.actions.buy(player, p.state, id)), null);
                } else {
                    p.button(y, x, 130, "off", "BLOQUEADO · " + e.origin().title().toUpperCase(java.util.Locale.ROOT), -1, null, null);
                }
            }
        }
    }
}
