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
        return state.tab() == Tab.VISUAL || state.tab() == Tab.LOJA || state.tab() == Tab.COLECAO;
    }

    /** Draws the page of {@code p.state.tab()} onto the sheet. */
    static void draw(@NotNull Painter p) {
        if (v3(p.state)) {
            switch (p.state.tab()) {
                case LOJA -> ShopPage.draw(p);
                case COLECAO -> AlbumPage.draw(p);
                default -> VisualPage.draw(p);
            }
            return;
        }
        nav(p);
        if (p.state.confirm() != null) {
            confirmation(p, p.state.confirm());
            return;
        }
        switch (p.state.tab()) {
            case VISUAL, LOJA, COLECAO -> { }
            case PRESETS -> PresetsPage.draw(p);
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
            if (tab == Tab.PRESETS && tab != p.state.tab()) continue; // opened by its command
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

    static String stateTitle(OwnState state) {
        return switch (state) {
            case LOCKED -> Texts.t("gui.estado.bloqueado");
            case OWNED -> Texts.t("gui.estado.adquirido");
            case ACCESS -> ""; // usable without owning: nothing is said
            case EQUIPPED -> Texts.t("gui.estado.equipado");
        };
    }

    /** A vitrine item outside the current selection cannot be bought: the backend answers NOT_FOR_SALE, so the button says so. */
    static boolean vitrineOnly(@NotNull Snapshot snap, @NotNull CatalogEntry e) {
        if (e.origin() != Origin.VITRINE) return false;
        return snap.showcase() == null || !snap.showcase().products().contains(e.id());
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
        return switch (sel.state()) {
            // Remover is its own operation (CDR-21): a stale click cannot equip it again
            case EQUIPPED -> new Action(Texts.t("gui.acao.remover"), null, player -> p.actions.unequip(player, p.state, id), Widgets.Tone.NEUTRO, Texts.t("gui.dica.remover-item"));
            case OWNED, ACCESS -> new Action(Texts.t("gui.acao.equipar"), null, player -> p.actions.equip(player, p.state, id), Widgets.Tone.VERDE, Texts.t("gui.dica.equipar-item"));
            case LOCKED -> {
                if (vitrineOnly(p.snap, e)) yield new Action(Texts.t("gui.motivo.so-vitrine"), null, null, Widgets.Tone.OFF, null);
                if (!e.sold()) {
                    if (e.origin() == Origin.EVENTO) {
                        yield new Action(Texts.t("gui.motivo.requisito"), null, null, Widgets.Tone.OFF, Texts.t("gui.motivo.requisito-dica", e.origin().title()));
                    }
                    if (e.origin() == Origin.VIP) {
                        yield new Action(Texts.t("gui.motivo.requisito"), null, null, Widgets.Tone.OFF, Texts.t("gui.dica-item.vip"));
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

    static final int TAG_GAP = 6;
}
