package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.chat.UltraTags;
import com.hibiscusmc.hmccosmetics.fearland.gui.GuiState.Tab;
import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * What the pages share: navigation (tabs, balance), the confirmation card and the action of a cosmetic. Like /vip there
 * is no window and no ornament, only plain panels on the world. The body is 590 x 297 (33 lines): at GUI scale 2 on a
 * 1280x720 client (640x360) the vanilla dialog shows up to H - 56 = 304 px of body without a scroll bar and the widget
 * is 44 px wider than the body. Everything that can be clicked starts on a 9-px line and is a multiple of 9 tall, so
 * the click area is exactly the drawing. Controls (buttons, tabs, bars, confirmation) come from the API's
 * {@link Widgets}; only the plain panels, slots and rarity labels are the plugin's art.
 */
final class Pages {

    static final int W = 590;
    static final int LINES = 33;

    /** The header: the tabs on the left, the balance on the right, then the page from {@link #TOP}. */
    static final int TAB_Y = 18;
    static final int TAB_H = 18;
    static final int TAB_GAP = 9;
    static final int LEFT = 10;
    static final int RIGHT = 579;
    static final int TABS_X = LEFT;
    static final int TOP = 45;

    /** The balance box of the API, centered on the tab row. */
    static final int BALANCE_Y = TAB_Y + (TAB_H - Widgets.BALANCE_HEIGHT) / 2;

    private Pages() {}

    /** A sheet of this page's size; the 380 x 20-line default of the API is the old window. */
    static @NotNull Sheet sheet(@NotNull DialogArt art) {
        return new Sheet(art, W, LINES).limits(LINES, W);
    }

    /** The sheet of {@code state}'s page: Meu visual is the 380-px panel of v3. */
    static @NotNull Sheet sheet(@NotNull DialogArt art, @NotNull GuiState state) {
        return v3(state)
                ? new Sheet(art, VisualPage.W, VisualPage.LINES).limits(VisualPage.LINES, VisualPage.W) : sheet(art);
    }

    private static boolean v3(GuiState state) {
        return state.tab() == Tab.VISUAL || state.tab() == Tab.LOJA;
    }

    /** Draws the page of {@code p.state.tab()} onto the sheet. */
    static void draw(@NotNull Painter p) {
        if (v3(p.state)) {
            if (p.state.tab() == Tab.LOJA) ShopPage.draw(p);
            else VisualPage.draw(p);
            return;
        }
        boolean detail = p.state.detail() != null && p.state.confirm() == null && (p.state.tab() == Tab.LOJA || p.state.tab() == Tab.COLECAO);
        if (detail) {
            DetailPage.draw(p);
            return;
        }
        nav(p);
        if (p.state.confirm() != null) {
            confirmation(p, p.state.confirm());
            return;
        }
        switch (p.state.tab()) {
            case VISUAL, LOJA -> { }
            case COLECAO -> CollectionPage.draw(p);
            case PRESETS -> PresetsPage.draw(p);
            case TOP -> TopPage.draw(p);
        }
    }

    // ---- navigation (CDR-18): text tabs as wide as their label, the balance alone on the right

    /** Inner padding of a tab: 12 on each side of the label. */
    private static final int TAB_PAD = 12 + 12;

    /** The width of a tab: its label as the game draws it and the padding. Never cut, never wider than needed. */
    static int tabWidth(@NotNull Tab tab) {
        return TAB_PAD + TextWidth.visible(tab.title(), false);
    }

    static void nav(@NotNull Painter p) {
        Sheet s = p.sheet;
        List<Widgets.Tab> tabs = new ArrayList<>();
        for (Tab tab : Tab.values()) {
            if (tab == Tab.VISUAL) continue; // v3 pages draw their own header
            boolean on = tab == p.state.tab();
            tabs.add(new Widgets.Tab(tab.title(), null, null, tabWidth(tab), on,
                    on ? null : p.go(p.state.withTab(tab)), on ? null : p.hint("aba." + tab.id())));
        }
        Widgets.tabs(s, TAB_Y, TABS_X, tabs, TAB_H, TAB_GAP);
        balance(p);
    }

    /** The full balance as the tooltip shows it. */
    static @NotNull String balanceTip(@NotNull Snapshot snap) {
        return Texts.t("gui.dica.saldo", Widgets.cash(snap.balance()), snap.symbol());
    }

    /** x where the tabs end (a test asserts the balance starts after it). */
    static int tabsEnd() {
        int at = TABS_X;
        for (Tab tab : Tab.values()) if (tab != Tab.VISUAL) at += tabWidth(tab) + TAB_GAP;
        return at - TAB_GAP;
    }

    /** The balance box of the API on the right of the header, with its tooltip. Returns the x it starts at. */
    static int balance(@NotNull Painter p) {
        Sheet s = p.sheet;
        long amount = p.snap.balance();
        int w = Widgets.balance(s, BALANCE_Y, RIGHT, amount);
        s.hit(BALANCE_Y, RIGHT - w, w, Widgets.BALANCE_HEIGHT, p.go(p.state), p.hint("saldo", Widgets.cash(amount), p.snap.symbol()));
        return RIGHT - w;
    }

    /**
     * A pager of two 18-px arrows and "page/pages" between them: unlike the 16-px one of the API it sits on the line
     * grid, so each arrow is clickable exactly where it is drawn.
     */
    static void pager(@NotNull Painter p, int y, int x, int w, int page, int pages, @NotNull GuiState prev, @NotNull GuiState next) {
        arrow(p, y, x, "esq", page > 1 ? p.go(prev) : null);
        arrow(p, y, x + w - ARROW, "dir", page < pages ? p.go(next) : null);
        p.sheet.centerAt(y + 5, x + ARROW, x + w - ARROW, page + "/" + pages, F_TEXT);
    }

    static final int ARROW = 18;

    static void arrow(Painter p, int y, int x, String side, @Nullable net.kyori.adventure.text.event.ClickEvent<?> click) {
        DialogArt ui = DialogArt.ui();
        Widgets.button(p.sheet, y, x, ARROW, Widgets.Button.of(Widgets.Tone.NEUTRO, ARROW), "", click, null);
        String icon = "ar_" + side + (click == null ? "_off" : "");
        p.sheet.centeredAt(y, ARROW, x + (ARROW - ui.width(icon)) / 2, ui, icon);
    }

    /**
     * The answer to the last action, on the text row a page gives it, or {@code fallback} when there is none. Returns
     * whether the notice took the row.
     */
    static boolean notice(Painter p, int y, int from, int to) {
        return notice(p, y, from, to, true);
    }

    /** {@code onPanel} false when the text sits on the world, not on a light panel: light colors with the game's shadow. */
    static boolean notice(Painter p, int y, int from, int to, boolean onPanel) {
        GuiState.Notice notice = p.state.notice();
        if (notice == null) return false;
        p.sheet.centerAt(y, from, to, TextWidth.fit(notice.text(), to - from, false),
                notice.good() ? (onPanel ? GREEN : F_GREEN) : (onPanel ? RED : F_RED));
        return true;
    }

    /** Like {@link #notice} in up to two rows of 9 px from {@code y} (whole words): a long cosmetic name is not cut. */
    static boolean notice2(Painter p, int y, int from, int to) {
        GuiState.Notice notice = p.state.notice();
        if (notice == null) return false;
        List<String> lines = TextWidth.lines(notice.text(), to - from, false, 2);
        for (int i = 0; i < lines.size(); i++) p.sheet.centerAt(y + i * 9, from, to, lines.get(i), notice.good() ? GREEN : RED);
        return true;
    }

    // ---- confirmation (CDR-16): the card of the API in the middle of the page

    private static void confirmation(Painter p, Confirm c) {
        String title;
        List<String> lines = new ArrayList<>();
        switch (c.kind()) {
            case BUY -> {
                title = Texts.t("gui.confirmar.comprar.titulo");
                lines.add(Texts.t("gui.confirmar.comprar.linha", c.name(), Widgets.cash(c.price())));
            }
            case UNLOCK -> {
                title = Texts.t("gui.confirmar.desbloquear.titulo");
                lines.add(Texts.t("gui.confirmar.desbloquear.linha", c.slot(), Widgets.cash(c.price())));
                lines.add(Texts.t("gui.confirmar.pagamento-unico"));
            }
            case UNEQUIP_ALL -> {
                title = Texts.t("gui.confirmar.remover-todos.titulo");
                lines.add(Texts.t("gui.confirmar.remover-todos.linha"));
                lines.add(Texts.t("gui.confirmar.remover-todos.posse"));
            }
            default -> {
                title = Texts.t("gui.confirmar.atualizar.titulo");
                lines.add(Texts.t("gui.confirmar.atualizar.linha", c.slot()));
                lines.add(Texts.t("gui.confirmar.sobrescreve"));
            }
        }
        int w = 320;
        List<String> wrapped = new ArrayList<>();
        for (String line : lines) wrapped.addAll(TextWidth.lines(line, w - 16, false, 3));
        int y = 108, x = (W - w) / 2;
        Widgets.confirm(p.sheet, y, x, w, "", wrapped, Texts.t("gui.acao.confirmar"), Texts.t("gui.acao.voltar"),
                p.click(player -> p.actions.confirm(player, p.state)), p.go(p.state.withConfirm(null)));
        // The title one line lower than the API puts it: at y + 6 the card's next panel row (y + 9, a later line, which
        // the client draws on top) covers the lower half of the letters.
        p.sheet.centerAt(y + 9, x + 8, x + w - 8, title, Sheet.Style.of(NamedTextColor.WHITE, true).asBold());
    }

    // ---- what the pages share

    static @Nullable Card selectedProduct(@NotNull Snapshot snap, @NotNull GuiState state) {
        if (snap.products().isEmpty()) return null;
        return snap.products().get(Math.min(Math.max(state.shopIndex(), 0), snap.products().size() - 1));
    }

    /** The rarity in the color of its label, on the dark panels. */
    static Sheet.Style rarityStyle(CatalogEntry e) {
        return Sheet.Style.of(net.kyori.adventure.text.format.TextColor.fromHexString(e.rarity().color()), true);
    }

    static String stateTitle(OwnState state) {
        return switch (state) {
            case LOCKED -> Texts.t("gui.estado.bloqueado");
            case OWNED -> Texts.t("gui.estado.adquirido");
            case ACCESS -> ""; // usable without owning: nothing is said
            case EQUIPPED -> Texts.t("gui.estado.equipado");
        };
    }

    /** The state's color on a light panel. */
    static Sheet.Style stateStyle(OwnState state) {
        return state == OwnState.LOCKED ? DIM : GREEN;
    }

    /** A vitrine item outside the current selection cannot be bought: the backend answers NOT_FOR_SALE, so the button says so. */
    static boolean vitrineOnly(@NotNull Snapshot snap, @NotNull CatalogEntry e) {
        if (e.origin() != Origin.VITRINE) return false;
        return snap.showcase() == null || !snap.showcase().products().contains(e.id());
    }

    /**
     * The demonstration of a cosmetic in {@code w x h} whose top left is at {@code x, y}: the real sample of a physical
     * one (104 x 72, centered, nothing behind it) or, for a message cosmetic, its line in a dark chat box.
     */
    static void demo(Painter p, CatalogEntry e, int x, int y, int w, int h) {
        Sheet s = p.sheet;
        if (e.physical()) {
            s.pieceAt(y + (h - SampleArt.SAMPLE_H) / 2, x + (w - SampleArt.SAMPLE_W) / 2, p.samples.pieces(p.samples.sampleId(e.id())), p.samples.sampleId(e.id()));
            return;
        }
        s.plateAt(y, x, "v3_chat_" + w + "x" + h);
        int left = x + 8;
        int right = x + w - 8;
        s.centerAt(y + 12, left, right, Texts.t("gui.colecao.mensagem-exemplo"), F_DIM);
        chatLine(p, e, y + 27, left, right, 3);
        s.centerAt(y + h - 20, left, right, Texts.t("gui.colecao.mensagem-depois"), F_DIM);
    }

    /** The example line of a message cosmetic, wrapped and centered, from {@code y}; its description when there is none. */
    static void chatLine(Painter p, CatalogEntry e, int y, int left, int right, int rows) {
        Component sample = p.snap.chat(e.id());
        if (sample != null && e.category() == com.hibiscusmc.hmccosmetics.fearland.model.Category.TAG_ULTRA) {
            ultraLine(p, flatten(sample), y, left, right);
        } else if (sample != null) {
            p.chat(y, left, right, flatten(sample), rows);
        } else {
            List<String> lines = TextWidth.lines(e.description().isBlank() ? e.name() : e.description(), right - left, false, rows);
            for (int i = 0; i < lines.size(); i++) p.sheet.centerAt(y + i * 9, left, right, lines.get(i), F_TEXT2);
        }
    }

    /**
     * The Ultra sample: the dialog's text fonts have no pack glyphs, so the real tag is a piece of
     * {@code fearland:cosmetics_ultra}, beside the name, or above it where the two do not fit.
     */
    private static void ultraLine(Painter p, List<Painter.Seg> segs, int y, int left, int right) {
        char glyph = UltraTags.DEFAULT;
        net.kyori.adventure.text.format.TextColor effect = null;
        List<Painter.Seg> text = new java.util.ArrayList<>(); // the name, with the colors of the sample (gradient or effect)
        for (Painter.Seg seg : segs) {
            StringBuilder part = new StringBuilder();
            for (char c : seg.text().toCharArray()) {
                if (UltraTags.is(c)) {
                    glyph = c;
                } else if (com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.ofBase(c) != null) {
                    glyph = c;
                    effect = seg.color(); // the effect color paints the base glyph, as in chat
                } else if (c != ' ' || !text.isEmpty()) {
                    part.append(c);
                }
            }
            if (!part.isEmpty()) text.add(new Painter.Seg(part.toString(), seg.color(), seg.bold()));
        }
        com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.Rank base = com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.ofBase(glyph);
        String id = base != null ? "tag_" + base.id() + "base" : "tag_" + UltraTags.id(glyph);
        DialogArt tags = GuiArt.ultraTags();
        int tag = tags.width(id);
        int w = Painter.width(text);
        if (tag + 4 + w <= right - left) {
            int x = left + (right - left - tag - 4 - w) / 2;
            tagAt(p, y - 1, x, tags, id, effect);
            p.chat(y, x + tag + 4, x + tag + 4 + w, text, 1);
        } else {
            tagAt(p, y - 1, left + (right - left - tag) / 2, tags, id, effect);
            p.chat(y + 12, left, right, text, 1);
        }
    }

    private static void tagAt(Painter p, int y, int x, DialogArt tags, String id, @Nullable net.kyori.adventure.text.format.TextColor effect) {
        if (effect == null) p.sheet.pieceAt(y, x, tags, id);
        else p.sheet.pieceAt(y, x, tags, id, effect);
    }

    /** What the action button of a cosmetic says and does, shared by the Loja, the Coleção and Ver mais. */
    record Action(@NotNull String label, @Nullable GuiState next, @Nullable java.util.function.Consumer<org.bukkit.entity.Player> run,
                  @NotNull Widgets.Tone tone, @Nullable String hint, @Nullable String url) {
        Action(@NotNull String label, @Nullable GuiState next, @Nullable java.util.function.Consumer<org.bukkit.entity.Player> run,
               @NotNull Widgets.Tone tone, @Nullable String hint) {
            this(label, next, run, tone, hint, null);
        }
    }

    /** The official Cash store, the same address the VIP dialogs open ({@code links.cash} of meus-vips.yml); only https. */
    static @Nullable String cashUrl() {
        String url = Texts.t("gui.links.cash");
        return url.startsWith("https://") ? url : null;
    }

    static @NotNull Action action(@NotNull Painter p, @NotNull Card sel) {
        CatalogEntry e = sel.entry();
        String id = e.id();
        boolean ultraBlocked = e.category() == com.hibiscusmc.hmccosmetics.fearland.model.Category.TAG_ULTRA && !p.snap.ultra()
                && com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.rankOf(id) == null;
        return switch (sel.state()) {
            // Remover is its own operation (CDR-21): a stale click cannot equip it again
            case EQUIPPED -> new Action(Texts.t("gui.acao.remover"), null, player -> p.actions.unequip(player, p.state, id), Widgets.Tone.NEUTRO, Texts.t("gui.dica.remover-item"));
            case OWNED, ACCESS -> ultraBlocked
                    ? new Action(Texts.t("gui.motivo.requer-ultra"), null, null, Widgets.Tone.OFF, null)
                    : new Action(Texts.t("gui.acao.equipar"), null, player -> p.actions.equip(player, p.state, id), Widgets.Tone.VERDE, Texts.t("gui.dica.equipar-item"));
            case LOCKED -> {
                if (vitrineOnly(p.snap, e)) yield new Action(Texts.t("gui.motivo.so-vitrine"), null, null, Widgets.Tone.OFF, null);
                if (!e.sold()) {
                    if (e.origin() == Origin.EVENTO) {
                        yield new Action(Texts.t("gui.motivo.requisito"), null, null, Widgets.Tone.OFF, Texts.t("gui.motivo.requisito-dica", e.origin().title()));
                    }
                    yield new Action(Texts.t(e.origin() == Origin.CAIXA ? "gui.motivo.so-caixa" : "gui.acao.indisponivel"), null, null,
                            Widgets.Tone.OFF, e.origin() == Origin.CAIXA ? Texts.t("gui.origem.caixa") : null);
                }
                if (p.snap.balance() < e.price()) {
                    String url = cashUrl();
                    yield url == null ? new Action(Texts.t("gui.motivo.sem-saldo"), null, null, Widgets.Tone.OFF, null)
                            : new Action(Texts.t("gui.acao.comprar-cash"), null, null, Widgets.Tone.DOURADO,
                            Texts.t("gui.dica.comprar-cash", Widgets.cash(p.snap.balance()), Widgets.cash(e.price()), Widgets.cash(e.price() - p.snap.balance())), url);
                }
                yield new Action(Texts.t("gui.acao.comprar"), p.state.withConfirm(Confirm.buy(id, e.name(), e.price())), null, Widgets.Tone.VERDE,
                        Texts.t("gui.dica.comprar-item", e.name(), Widgets.cash(e.price())));
            }
        };
    }

    /** Draws the action button {@code h} tall at {@code y, x, w}. */
    static void actionButton(Painter p, Action a, int y, int x, int w, int h) {
        net.kyori.adventure.text.event.ClickEvent<?> click = a.next() != null ? p.go(a.next()) : a.run() != null ? p.click(a.run())
                : a.url() != null ? net.kyori.adventure.text.event.ClickEvent.openUrl(a.url()) : null;
        Widgets.button(p.sheet, y, x, w, Widgets.Button.of(a.tone(), h), a.label(), click,
                a.hint() == null ? null : Tips.layoutHover(a.hint()));
    }

    static void previewButton(Painter p, CatalogEntry e, int y, int x, int w, int h) {
        previewButton(p, e, y, x, w, h, Texts.t("gui.acao.previa"));
    }

    /** Pré-visualizar / Experimentar no jogo: on only for a cosmetic that has a model in the world. */
    static void previewButton(Painter p, CatalogEntry e, int y, int x, int w, int h, String label) {
        var click = e.physical() ? p.click(player -> p.actions.preview(player, p.state, e.id())) : null;
        Widgets.button(p.sheet, y, x, w, Widgets.Button.of(e.physical() ? Widgets.Tone.NEUTRO : Widgets.Tone.OFF, h), label, click,
                e.physical() ? p.hint("previa") : null);
    }

    /** "Ver mais": opens the page of the cosmetic, which Voltar leaves exactly as it was. */
    static void moreButton(Painter p, CatalogEntry e, int y, int x, int w, int h) {
        Widgets.button(p.sheet, y, x, w, Widgets.Button.of(Widgets.Tone.AZUL, h), Texts.t("gui.acao.ver-mais"),
                p.go(p.state.withDetail(e.id())), p.hint("ver-mais"));
    }

    /**
     * The rarity tag and, beside it, the price (locked and sold) or the state, centered together between {@code left}
     * and {@code right}; the tag alone when there is nothing to say.
     */
    static void tagLine(Painter p, Card card, int y, int left, int right) {
        CatalogEntry e = card.entry();
        boolean price = card.state() == OwnState.LOCKED && e.sold();
        String state = price ? "" : stateTitle(card.state());
        int tag = Painter.rarityWidth(p.sheet.art(), e.rarity());
        int beside = price ? Painter.priceWidth(e.price()) : TextWidth.visible(state, false);
        int x = left + (right - left - tag - (beside == 0 ? 0 : TAG_GAP + beside)) / 2;
        p.rarity(y, x, e.rarity());
        int at = x + tag + TAG_GAP;
        if (price) p.price(y, at, e.price(), p.snap.balance() >= e.price() ? CASH : RED);
        else if (!state.isEmpty()) p.text(y, at, state, stateStyle(card.state()));
    }

    static final int TAG_GAP = 6;

    static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
