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
 * What the pages share: navigation (tabs, balance), the confirmation card and the action of a cosmetic. No window around the panels. The body is
 * 380 x 180 (20 lines), measured in the real client (T-01); the art is generated shifted, so a piece sits at any y and
 * the numbers below are the page's own. Controls (buttons, tabs, bars, pager, balance, confirmation) come from the API's
 * {@link Widgets}; only the art of the cosmetics (showcases, labels, icons, panels) is the plugin's.
 */
final class Pages {

    static final int W = 380;
    static final int LINES = 20;

    /** The tabs: 16 px tall at the top, then the page from {@link #TOP}. */
    static final int TAB_Y = 2;
    static final int TAB_H = 16;
    static final int TAB_GAP = 3;
    static final int TOP = 21;
    static final int LEFT = 5;
    static final int RIGHT = 375;

    private Pages() {}

    /** Draws the page of {@code p.state.tab()} onto the sheet: independent panels, no window around them (CDR-17). */
    static void draw(@NotNull Painter p) {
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

    /** Inner padding of a tab: 4 left of the icon, 3 between icon and label, 6 right of the label. */
    private static final int TAB_PAD = 4 + 3 + 6;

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
        Widgets.tabs(s, TAB_Y, LEFT, tabs, TAB_H, TAB_GAP);
        balance(p, TAB_Y + 1, RIGHT);
    }

    /** The full balance as the tooltip shows it (the box shows the compact form). */
    static @NotNull String balanceTip(@NotNull Snapshot snap) {
        return Texts.t("gui.dica.saldo", Widgets.cash(snap.balance()), snap.symbol());
    }

    /** x where the tabs end for the current art (a test asserts the balance starts after it). */
    static int tabsEnd(@NotNull DialogArt art) {
        int at = LEFT;
        for (Tab tab : Tab.values()) at += tabWidth(art, tab) + TAB_GAP;
        return at - TAB_GAP;
    }

    /**
     * The balance in a box of its own ending at {@code right}: the Cash star of the API and the amount, compact when it
     * is big (the tab row is never shortened for it); the full value is the tooltip. Returns the x it starts at.
     */
    static int balance(@NotNull Painter p, int y, int right) {
        Sheet s = p.sheet;
        DialogArt ui = DialogArt.ui();
        long amount = p.snap.balance();
        String text = Format.compact(amount);
        int w = 6 + ui.width("cash") + 4 + TextWidth.visible(text, false) + 6;
        int x = right - w;
        s.stretchAt(y, x, w, ui, "sd");
        s.centeredAt(y, Widgets.BALANCE_HEIGHT, x + 6, ui, "cash");
        s.textAt(y + (Widgets.BALANCE_HEIGHT - 9) / 2 + 1, x + 6 + ui.width("cash") + 4, text, F_CASH);
        s.hit(y, x, w, Widgets.BALANCE_HEIGHT, p.go(p.state), p.hint("saldo", Widgets.cash(amount), p.snap.symbol()));
        return x;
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
        int w = 260;
        List<String> wrapped = new ArrayList<>();
        for (String line : lines) wrapped.addAll(TextWidth.lines(line, w - 16, false, 3));
        Widgets.confirm(p.sheet, 48, (380 - w) / 2, w, title, wrapped, Texts.t("gui.acao.confirmar"), Texts.t("gui.acao.voltar"),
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
