package com.hibiscusmc.hmccosmetics.fearland.dialog;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The frame and the pieces every page of /cosmeticos shares: tabs, close button, the one wide panel, cards, rows,
 * buttons, pager. Ported from the /vip dialog (fearland-vips: MeusVipsPagina and VipsPainter, the "variant A"
 * of the approved reference) with the same geometry, so both dialogs look alike; the numbers are body pixels of
 * the art of the testkit kit {@code vips} (VipsPagina.kt) and of the kit {@code cosmeticos}.
 *
 * <p>The /vip frame has two panels, a list and an information panel; here the information panel is gone and the one
 * panel spans the whole frame ({@code cos_painel_<n>}, made from the same border pieces), so the main menu is a
 * grid of {@link #CARDS_PER_ROW} cards and the lists use wide rows. A page of a list grows by 36 px (4 lines) for
 * each row shown, in frames of 1 to 3 extra rows; the first row's box is on line {@link #LIST_BASE}. The menu has
 * its own, fixed frame of 2 extra rows.
 */
public final class DialogPainter {

    public static final int WIDTH = 380;
    /** The line of the first row's box (y 61); each row takes 4 lines (36 px). */
    public static final int LIST_BASE = 6;
    /** Rows on a page of a list, the tallest frame. */
    public static final int PER_PAGE = 5;

    private static final int TAB_X = 6;
    private static final int TAB_GAP = 3;
    private static final int ICON_BOX = 19;
    private static final int CLOSE = 19;
    private static final int LEFT_X = 6;
    private static final int ROW_X = 12;
    private static final int ROW_W = 350;

    /** The main menu: a grid of cards, two rows of three, in the frame of two extra rows. */
    public static final int CARDS_PER_ROW = 3;
    public static final int MENU_ROWS = 2;
    static final int CARD_W = 114;
    static final int CARD_H = 66;
    private static final int CARD_GAP = 6;
    private static final int CARD_X = 13;
    private static final int CARD_Y = 58;
    private static final int CARD_LINE = 6; // the plate's glyph has ascent 3: top = 9 * 6 + 7 - 3
    private static final int CARD_PAD = 6;
    private static final int BUTTON_PAD = 9;
    private static final int PILL_W = 37;

    // Text on the light panels: the game's dark container gray, without shadow.
    public static final Sheet.Style HEADING = Sheet.Style.of(TextColor.color(0x3F3F3F), false).asBold();
    public static final Sheet.Style DARK = Sheet.Style.of(TextColor.color(0x2E2E2E), false);
    public static final Sheet.Style SOFT = Sheet.Style.of(TextColor.color(0x5A5A5A), false);
    public static final Sheet.Style TAB_TITLE = Sheet.Style.of(NamedTextColor.WHITE, true);
    public static final Sheet.Style TAB_SUB = Sheet.Style.of(TextColor.color(0xFFDD00), true);
    // Text on buttons and the pill, with the game's drop shadow.
    public static final Sheet.Style LABEL = Sheet.Style.of(NamedTextColor.WHITE, true);
    public static final Sheet.Style LABEL_OFF = Sheet.Style.of(TextColor.color(0xB0B0B0), true);

    // A click works once and for a while: every redraw gives new ones.
    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder()
            .uses(1)
            .lifetime(Duration.ofMinutes(10))
            .build();

    /** What the frame's own buttons do. */
    public interface Navigation {
        void open(@NotNull Player player, @NotNull DialogView view);

        void close(@NotNull Player player);
    }

    /** One raised row of a list. */
    public record RowSpec(@NotNull String icon, @NotNull String title, @NotNull Sheet.Style titleStyle,
                          @NotNull String sub, @NotNull Sheet.Style subStyle, @Nullable Component hover,
                          boolean badge) {}

    final DialogArt art;
    final DialogConfig config;
    final DialogView view;
    private final UUID owner;
    final Navigation navigation;

    public DialogPainter(@NotNull DialogArt art, @NotNull DialogConfig config, @NotNull DialogView view,
                         @NotNull UUID owner, @NotNull Navigation navigation) {
        this.art = art;
        this.config = config;
        this.view = view;
        this.owner = owner;
        this.navigation = navigation;
    }

    // ---- clicks and tooltips

    /** A click for the page's owner only; the callback keeps the UUID, never the Player. */
    public @NotNull ClickEvent<?> click(@NotNull Consumer<Player> run) {
        UUID who = owner;
        return ClickEvent.callback(audience -> {
            if (audience instanceof Player player && player.getUniqueId().equals(who)) run.accept(player);
        }, ONCE);
    }

    public static @NotNull Component hover(@NotNull String text) {
        return Component.text(text, NamedTextColor.WHITE);
    }

    // ---- sizes

    /** The frame that fits {@code shown} rows from line 6: 3, 4 or 5 rows in the frames of 1, 2 or 3. */
    public static int frameRows(int shown) {
        return Math.max(1, Math.min(3, shown - 2));
    }

    static int height(int rows) {
        return 180 + 36 * (rows - 1);
    }

    static int base(int row) {
        return LIST_BASE + 4 * row;
    }

    /** The right edge of a row, where its last button ends. */
    static int rowEnd() {
        return ROW_X + ROW_W - 6;
    }

    // ---- the frame: two panels, the tabs with the current one raised, the close button

    public @NotNull Sheet frame(int rows) {
        Sheet s = new Sheet(art, WIDTH, height(rows) / 9);
        s.art(0, 0, "r_quadro_" + rows);
        s.art(0, LEFT_X, "cos_painel_" + rows);
        tabs(s);
        return s;
    }

    private void tabs(Sheet s) {
        int x = TAB_X;
        for (DialogView.Tab tab : DialogView.Tab.values()) {
            String title = config.text("tabs." + tab.key());
            String sub = config.text("tab-sub." + tab.key());
            int w = tabWidth(title, sub);
            boolean current = tab == view.tab();
            stretch(s, 0, x, w, current ? "r_aba_azul" : "r_aba_cinza", null, null);
            s.art(0, x + 5 + (ICON_BOX - art.width(tab.icon())) / 2, tab.icon());

            ClickEvent<?> click = current ? null : click(pl -> navigation.open(pl, DialogView.tab(tab)));
            Component tip = hover(config.text("tab-hover." + tab.key()));
            if (click != null) for (int line = 1; line <= 3; line++) s.hotspot(line, x, w, click, tip);
            int tx = x + 5 + ICON_BOX + 4;
            s.text(1, tx, 1, title, TAB_TITLE, click, tip);
            s.text(2, tx, 2, sub, TAB_SUB, click, tip);
            x += w + TAB_GAP;
        }
        int cx = WIDTH - 6 - CLOSE;
        if (x - TAB_GAP > cx - 3) throw new IllegalStateException("the tab texts are too long for the page");
        s.art(0, cx, "r_fechar");
        ClickEvent<?> close = click(navigation::close);
        Component tip = hover(config.text("close"));
        for (int line = 1; line <= 3; line++) s.hotspot(line, cx, CLOSE, close, tip);
    }

    static int tabWidth(String title, String sub) {
        return 5 + ICON_BOX + 4 + Math.max(TextWidth.visible(title, false), TextWidth.visible(sub, false)) + 6;
    }

    // ---- plates and buttons

    /**
     * A plate of the kit's stretchable pieces ({@code <prefix>_e}, middles in powers of two, {@code <prefix>_d}).
     * On line 0 the pieces go in the order they are put; on a later line they go under the rest of it, with the
     * click of what sits on them.
     */
    public void stretch(@NotNull Sheet s, int line, int x, int width, @NotNull String prefix,
                        @Nullable ClickEvent<?> click, @Nullable Component hover) {
        put(s, line, x, prefix + "_e", click, hover);
        int at = x + 2;
        int left = width - 4;
        for (int power = 128; power >= 1; power >>= 1) {
            while (left >= power) {
                put(s, line, at, prefix + "_" + power, click, hover);
                at += power;
                left -= power;
            }
        }
        put(s, line, x + width - 2, prefix + "_d", click, hover);
    }

    private static void put(Sheet s, int line, int x, String id, ClickEvent<?> click, Component hover) {
        if (line == 0) s.art(0, x, id);
        else s.under(line, x, id, click, hover);
    }

    /**
     * A row button: the plate under the label's line ({@code base + 2}), the click also on the lines above and
     * below. Without a click the button is drawn off: the dark plate, the label grayed, nothing to press.
     */
    public void button(@NotNull Sheet s, int base, int x, int w, @NotNull String prefix, @Nullable String icon,
                       @NotNull String label, @Nullable ClickEvent<?> click, @Nullable Component tip) {
        stretch(s, base + 2, x, w, click == null ? "r_bt_escuro" : prefix, click, tip);
        int content = (icon == null ? 0 : art.width(icon) + 4) + TextWidth.visible(label, false);
        int at = x + (w - content) / 2;
        if (icon != null) {
            s.art(base + 2, at, icon, click, tip);
            at += art.width(icon) + 4;
        }
        s.text(base + 2, at, 2, label, click == null ? LABEL_OFF : LABEL, click, tip);
        if (click == null) return;
        s.hotspot(base + 1, x, w, click, tip);
        s.hotspot(base + 3, x, w, click, tip);
    }

    public int buttonWidth(@Nullable String icon, @NotNull String label) {
        return BUTTON_PAD * 2 + (icon == null ? 0 : art.width(icon) + 4) + TextWidth.visible(label, false);
    }

    /** "◀ text ▶" ending at the right of the list, on a heading's line; an arrow without a click is inert. */
    public void pager(@NotNull Sheet s, int line, int end, @NotNull String text, @Nullable ClickEvent<?> prev,
                      @Nullable ClickEvent<?> next) {
        int textW = TextWidth.visible(text, false);
        int nextX = end - 13;
        int textX = nextX - 5 - textW;
        int prevX = textX - 5 - 13;
        Component prevTip = prev == null ? null : hover(config.text("page-previous"));
        Component nextTip = next == null ? null : hover(config.text("page-next"));
        stretch(s, line, prevX, 13, "r_pg", prev, prevTip);
        s.art(line, prevX + 4, "r_ic_esq", prev, prevTip);
        s.text(line, textX, 4, text, DARK);
        stretch(s, line, nextX, 13, "r_pg", next, nextTip);
        s.art(line, nextX + 5, "r_ic_dir", next, nextTip);
    }

    /** The pager of a list of {@code pages} pages, on the heading's line (5), ending at {@code end}, opening the other pages of the same view. */
    public void pager(@NotNull Sheet s, int end, int page, int pages) {
        String text = config.text("page", "page", String.valueOf(page + 1), "pages", String.valueOf(pages));
        ClickEvent<?> prev = page > 0 ? click(pl -> navigation.open(pl, view.page(page - 1))) : null;
        ClickEvent<?> next = page + 1 < pages ? click(pl -> navigation.open(pl, view.page(page + 1))) : null;
        pager(s, 5, end, text, prev, next);
    }

    // ---- rows

    /**
     * A raised row: the icon in a 30-px box, a bold title and a line under it, cut at {@code textEnd} (where the
     * buttons start). An active row also carries the green pill on its title line. The row's box is on {@code base}.
     */
    public void row(@NotNull Sheet s, int base, @NotNull RowSpec spec, int textEnd) {
        s.art(base, ROW_X, "cos_linha");
        int iconW = art.width(spec.icon());
        s.art(base + 1, ROW_X + 7 + (30 - iconW) / 2, spec.icon(), null, spec.hover());
        int textX = ROW_X + 7 + 30 + 7;
        int titleMax = textEnd - 4 - textX;
        if (spec.badge()) {
            titleMax -= PILL_W + 4;
            int pillX = textEnd - 4 - PILL_W;
            s.under(base + 1, pillX, "cos_selo", null, null); // beneath its own label
            String badge = TextWidth.fit(config.text("badge"), PILL_W - 4, false);
            s.text(base + 1, pillX + (PILL_W - TextWidth.visible(badge, false) + 1) / 2, 5, badge, LABEL);
        }
        s.text(base + 1, textX, 6, TextWidth.fit(spec.title(), titleMax, true), spec.titleStyle(), null, spec.hover());
        s.text(base + 2, textX, 8, TextWidth.fit(spec.sub(), textEnd - 4 - textX, false), spec.subStyle(), null,
                spec.hover());
    }

    /** An empty list: one row box with a centered line. */
    public void empty(@NotNull Sheet s, int base, @NotNull String text) {
        s.art(base, ROW_X, "cos_linha");
        String fitted = TextWidth.fit(text, ROW_W - 12, false);
        s.text(base + 2, ROW_X + (ROW_W - TextWidth.visible(fitted, false)) / 2, 2, fitted, SOFT);
    }

    // ---- the heading's line: the page's title on the left, the back button and the pager on the right

    /** The heading of a page, at y 46. */
    public void heading(@NotNull Sheet s, @NotNull String text) {
        s.text(5, 14, 1, text, HEADING);
    }

    /**
     * The "Voltar" button on the heading's line, ending at the right of the list. Returns its left edge, where the
     * pager must end.
     */
    public int back(@NotNull Sheet s, @NotNull ClickEvent<?> click) {
        String label = config.text("back");
        Component tip = hover(config.text("back-hover"));
        int w = BUTTON_PAD * 2 + TextWidth.visible(label, false);
        int x = rowEnd() - w;
        stretch(s, 5, x, w, "r_bt_escuro", click, tip);
        s.text(5, x + BUTTON_PAD, 2, label, LABEL, click, tip);
        return x - 6;
    }

    // ---- the cards of the main menu

    /**
     * Card {@code index} (0 to 5; three to a row): its plate, the icon, the title and a two-line description. An
     * available card is one click target all over; an unavailable one is grayed, says so and cannot be pressed.
     * The plate is alone on its line; the icon and the texts go on the lines below, and the area to click goes under
     * all of it.
     */
    public void card(@NotNull Sheet s, int index, @NotNull String title, @NotNull String description, @NotNull String icon,
                     boolean available, @Nullable ClickEvent<?> click, @NotNull Component tip) {
        int col = index % CARDS_PER_ROW;
        int row = index / CARDS_PER_ROW;
        int x = CARD_X + col * (CARD_W + CARD_GAP);
        int y = CARD_Y + row * (CARD_H + CARD_GAP);
        int line = CARD_LINE + row * (CARD_H + CARD_GAP) / 9;
        if (available && click != null) {
            for (int l = line; l < line + 8; l++) s.underHotspot(l, x, CARD_W, click, tip);
        }
        s.art(line, x, "cos_card");
        ClickEvent<?> c = available ? click : null;
        Component t = available ? tip : null;
        String piece = available ? icon : icon + "_off";
        s.art(line + 1, x + (CARD_W - art.width(piece)) / 2, piece, c, t); // top at y + 8

        int inner = CARD_W - 2 * CARD_PAD;
        Sheet.Style titleStyle = available ? DARK.asBold() : SOFT.asBold();
        String name = TextWidth.fit(title, inner, true);
        textAt(s, y + 35, x + (CARD_W - TextWidth.visible(name, true)) / 2, name, titleStyle, c, t);
        java.util.List<String> lines = TextWidth.wrap(description, inner);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            String text = TextWidth.fit(lines.get(i) + (i == 1 && lines.size() > 2 ? "..." : ""), inner, false);
            textAt(s, y + 46 + 9 * i, x + (CARD_W - TextWidth.visible(text, false)) / 2, text,
                    SOFT, c, t);
        }
    }

    private static void textAt(Sheet s, int y, int x, String text, Sheet.Style style, @Nullable ClickEvent<?> click,
                               @Nullable Component tip) {
        s.text(y / 9, x, y % 9, text, style, click, tip);
    }
}
