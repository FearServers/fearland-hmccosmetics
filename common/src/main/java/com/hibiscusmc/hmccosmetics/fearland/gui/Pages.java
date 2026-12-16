package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;
import br.fearland.paper.dialog.Widgets;

import com.hibiscusmc.hmccosmetics.fearland.gui.GuiState.Tab;
import com.hibiscusmc.hmccosmetics.fearland.gui.Snapshot.Card;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.hibiscusmc.hmccosmetics.fearland.gui.Painter.*;

/**
 * What the pages share: the window (FearLand red outline and the two monsters of the ESC menu), navigation (tabs,
 * balance), the confirmation card and the action of a cosmetic. The body is 590 x 297 (33 lines): at GUI scale 2 on a
 * 1280x720 client (640x360) the vanilla dialog shows up to H - 56 = 304 px of body without a scroll bar and the widget
 * is 44 px wider than the body. Everything that can be clicked starts on a 9-px line and is a multiple of 9 tall, so
 * the click area is exactly the drawing. Controls (buttons, tabs, bars, confirmation) come from the API's
 * {@link Widgets}; only the art of the cosmetics (window, showcases, labels, icons, panels) is the plugin's.
 */
final class Pages {

    static final int W = 590;
    static final int LINES = 33;

    /** The window drawn around the page: its outline is {@link #OUTLINE} px thick and it is {@code W - 1} wide. */
    static final int OUTLINE = 5;

    /** The header: the tabs between the two monsters, then the page from {@link #TOP}. */
    static final int TAB_Y = 18;
    static final int TAB_H = 18;
    static final int TAB_GAP = 9;
    static final int TABS_X = 58;
    static final int TOP = 45;
    static final int LEFT = 10;
    static final int RIGHT = 579;

    /** The monsters of the ESC menu, at their baked y. */
    static final int MONSTER_LEFT_X = 10;
    static final int MONSTER_RIGHT_X = 550;

    /** The balance box ends here, before the right monster. */
    static final int BALANCE_RIGHT = 540;
    static final int BALANCE_W = 96;
    static final int BALANCE_H = 18;

    private Pages() {}

    /** A sheet of this page's size; the 380 x 20-line default of the API is the old window. */
    static @NotNull Sheet sheet(@NotNull DialogArt art) {
        return new Sheet(art, W, LINES).limits(LINES, W);
    }

    private static void window(Painter p) {
        Sheet s = p.sheet;
        int[] x = {0, 197, 393};
        for (int i = 0; i < 6; i++) s.base(x[i % 3], "v3_fr_" + i);
        s.base(MONSTER_LEFT_X, "v3_monstro_e");
        s.base(MONSTER_RIGHT_X, "v3_monstro_d");
    }

    /** Draws the window and the page of {@code p.state.tab()} onto the sheet. */
    static void draw(@NotNull Painter p) {
        window(p);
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
            case LOJA -> ShopPage.draw(p);
            case COLECAO -> CollectionPage.draw(p);
            case PRESETS -> PresetsPage.draw(p);
            case TOP -> TopPage.draw(p);
        }
    }

    // ---- navigation (CDR-18): tabs as wide as their text, the balance alone on the right

    /** Inner padding of a tab: 12 left of the icon, 3 between icon and label (the widget's), 12 right of the label. */
    private static final int TAB_PAD = 12 + 3 + 12;

    /** The width of a tab: its icon, its label as the game draws it and the padding. Never cut, never wider than needed. */
    static int tabWidth(@NotNull DialogArt art, @NotNull Tab tab) {
        return TAB_PAD + art.width("v2_ic_tab_" + tab.id()) + TextWidth.visible(tab.title(), false);
    }

    static void nav(@NotNull Painter p) {
        Sheet s = p.sheet;
        List<Widgets.Tab> tabs = new ArrayList<>();
        for (Tab tab : Tab.values()) {
            boolean on = tab == p.state.tab();
            tabs.add(new Widgets.Tab(tab.title(), "v2_ic_tab_" + tab.id(), s.art(), tabWidth(s.art(), tab), on,
                    on ? null : p.go(p.state.withTab(tab)), on ? null : p.hint("aba." + tab.id())));
        }
        Widgets.tabs(s, TAB_Y, TABS_X, tabs, TAB_H, TAB_GAP);
        balance(p);
    }

    /** The full balance as the tooltip shows it (the box shows the compact form). */
    static @NotNull String balanceTip(@NotNull Snapshot snap) {
        return Texts.t("gui.dica.saldo", Widgets.cash(snap.balance()), snap.symbol());
    }

    /** x where the tabs end for the current art (a test asserts the balance starts after it). */
    static int tabsEnd(@NotNull DialogArt art) {
        int at = TABS_X;
        for (Tab tab : Tab.values()) at += tabWidth(art, tab) + TAB_GAP;
        return at - TAB_GAP;
    }

    /**
     * The balance in a box of its own on the right of the header: the Cash star of the API and the amount, compact when
     * it is big; the full value is the tooltip. Returns the x it starts at.
     */
    static int balance(@NotNull Painter p) {
        Sheet s = p.sheet;
        DialogArt ui = DialogArt.ui();
        long amount = p.snap.balance();
        String text = Format.compact(amount);
        int inner = ui.width("cash") + 4 + TextWidth.visible(text, false);
        int x = BALANCE_RIGHT - BALANCE_W;
        int from = x + (BALANCE_W - inner) / 2;
        s.plateAt(TAB_Y, x, "v3_sd");
        s.centeredAt(TAB_Y, BALANCE_H, from, ui, "cash");
        s.textAt(TAB_Y + 5, from + ui.width("cash") + 4, text, F_CASH);
        s.hit(TAB_Y, x, BALANCE_W, BALANCE_H, p.go(p.state), p.hint("saldo", Widgets.cash(amount), p.snap.symbol()));
        return x;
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

    private static void arrow(Painter p, int y, int x, String side, @Nullable net.kyori.adventure.text.event.ClickEvent<?> click) {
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
        Widgets.confirm(p.sheet, 108, (W - w) / 2, w, title, wrapped, Texts.t("gui.acao.confirmar"), Texts.t("gui.acao.voltar"),
                p.click(player -> p.actions.confirm(player, p.state)), p.go(p.state.withConfirm(null)));
    }

    // ---- what the pages share

    static @Nullable Card selectedProduct(@NotNull Snapshot snap, @NotNull GuiState state) {
        if (snap.products().isEmpty()) return null;
        return snap.products().get(Math.min(Math.max(state.shopIndex(), 0), snap.products().size() - 1));
    }

    /** The rarity in the color of its label, on the dark panels. */
    static Sheet.Style rarityStyle(CatalogEntry e) {
        return Sheet.Style.of(net.kyori.adventure.text.format.TextColor.color(e.rarity().color()), true);
    }

    static String stateTitle(OwnState state) {
        return switch (state) {
            case LOCKED -> Texts.t("gui.estado.bloqueado");
            case OWNED -> Texts.t("gui.estado.adquirido");
            case ACCESS -> Texts.t("gui.estado.acesso");
            case EQUIPPED -> Texts.t("gui.estado.equipado");
        };
    }

    static String stateDot(OwnState state) {
        return "v2_pt_" + switch (state) {
            case LOCKED -> "bloqueado";
            case OWNED -> "adquirido";
            case ACCESS -> "acesso";
            case EQUIPPED -> "equipado";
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
     * The demonstration of a cosmetic in a showcase of {@code w x h} whose top left is at {@code x, y}: the real sample
     * of a physical one (104 x 72, centered) or, for a message cosmetic, its line in a chat between two others.
     */
    static void demo(Painter p, CatalogEntry e, int x, int y, int w, int h) {
        Sheet s = p.sheet;
        if (e.physical()) {
            s.pieceAt(y + (h - SampleArt.SAMPLE_H) / 2, x + (w - SampleArt.SAMPLE_W) / 2, p.samples.pieces(), p.samples.sampleId(e.id()));
            return;
        }
        int left = x + 8;
        int right = x + w - 8;
        s.centerAt(y + 12, left, right, Texts.t("gui.colecao.mensagem-exemplo"), F_DIM);
        chatLine(p, e, y + 27, left, right, 3);
        s.centerAt(y + h - 20, left, right, Texts.t("gui.colecao.mensagem-depois"), F_DIM);
    }

    /** The example line of a message cosmetic, wrapped and centered, from {@code y}; its description when there is none. */
    static void chatLine(Painter p, CatalogEntry e, int y, int left, int right, int rows) {
        Component sample = p.snap.chat(e.id());
        if (sample != null) {
            p.chat(y, left, right, flatten(sample), rows);
        } else {
            List<String> lines = TextWidth.lines(e.description().isBlank() ? e.name() : e.description(), right - left, false, rows);
            for (int i = 0; i < lines.size(); i++) p.sheet.centerAt(y + i * 9, left, right, lines.get(i), F_TEXT2);
        }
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
        boolean ultraBlocked = e.category() == com.hibiscusmc.hmccosmetics.fearland.model.Category.TAG_ULTRA && !p.snap.ultra();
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
                    yield new Action(Texts.t("gui.acao.indisponivel"), null, null, Widgets.Tone.OFF, null);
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

    static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
