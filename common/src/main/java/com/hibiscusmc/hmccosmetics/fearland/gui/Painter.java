package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.DialogClicks;
import br.fearland.paper.dialog.Widgets;
import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.TextWidth;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** What a page draws with: the sheet, the art, the data, and the factories of clicks and common widgets. */
final class Painter {

    // Text on the light panels and cards: dark ink without a shadow, like the /vip window.
    static final TextColor C_TEXT = TextColor.color(0x2E2E2E);
    static final TextColor C_TEXT2 = TextColor.color(0x4A4A4A);
    static final TextColor C_DIM = TextColor.color(0x6E6E6E);
    static final TextColor C_GOLD = TextColor.color(0x93630A);
    static final TextColor C_GREEN = TextColor.color(0x1B7F28);
    static final TextColor C_RED = TextColor.color(0xC0322B);
    /** The cosmetics' accent: what is yours or chosen. */
    static final TextColor C_PURPLE = TextColor.color(0x7A2FC8);
    /** Cash, the currency of the cosmetics: the lobby's ✦ orange, deepened to read on a light panel. */
    static final TextColor C_CASH = TextColor.color(0xC2540A);

    static final Sheet.Style TEXT = Sheet.Style.of(C_TEXT, false);
    static final Sheet.Style TEXT_B = TEXT.asBold();
    static final Sheet.Style TEXT2 = Sheet.Style.of(C_TEXT2, false);
    static final Sheet.Style DIM = Sheet.Style.of(C_DIM, false);
    static final Sheet.Style GOLD = Sheet.Style.of(C_GOLD, false);
    static final Sheet.Style GOLD_B = GOLD.asBold();
    static final Sheet.Style GREEN = Sheet.Style.of(C_GREEN, false);
    static final Sheet.Style RED = Sheet.Style.of(C_RED, false);
    static final Sheet.Style PURPLE = Sheet.Style.of(C_PURPLE, false);
    static final Sheet.Style CASH = Sheet.Style.of(C_CASH, false);

    // Text on the dark frame, on the tabs and buttons and on the dark stages: light, with the game's shadow.
    static final Sheet.Style F_TEXT = Sheet.Style.of(TextColor.color(0xFFFFFF), true);
    static final Sheet.Style F_TEXT_B = F_TEXT.asBold();
    static final Sheet.Style F_TEXT2 = Sheet.Style.of(TextColor.color(0xE2DCEA), true);
    static final Sheet.Style F_DIM = Sheet.Style.of(TextColor.color(0xA99FB6), true);
    static final Sheet.Style F_GOLD = Sheet.Style.of(TextColor.color(0xFFD23D), true);
    static final Sheet.Style F_GOLD_B = F_GOLD.asBold();
    static final Sheet.Style F_GREEN = Sheet.Style.of(TextColor.color(0x6EE07A), true);
    static final Sheet.Style F_RED = Sheet.Style.of(TextColor.color(0xFF7A7A), true);
    static final Sheet.Style F_CASH = Sheet.Style.of(TextColor.color(0xFFE680), true);

    final Sheet sheet;
    final SampleArt samples;
    final Tips tips;
    final Actions actions;
    final Snapshot snap;
    final GuiState state;
    final UUID owner;
    /** The skins the portraits are drawn from (the API's cache); null for a player whose skin is not ready: the page draws the neutral one. */
    final java.util.function.Function<UUID, br.fearland.paper.dialog.PlayerSkins.Skin> skins;

    /** Pieces this client can show turning; none for an old client. */
    java.util.function.Predicate<String> turns = id -> false;
    /** Set by the page: the piece it left the stage empty for, to be added turning. */
    String turning;
    /** In combat or in a match: nothing is shown on the player. */
    boolean busy;

    Painter(@NotNull Sheet sheet, @NotNull SampleArt samples, @NotNull Tips tips, @NotNull Actions actions,
            @NotNull Snapshot snap, @NotNull GuiState state, @NotNull UUID owner) {
        this(sheet, samples, tips, actions, snap, state, owner, uuid -> null);
    }

    Painter(@NotNull Sheet sheet, @NotNull SampleArt samples, @NotNull Tips tips, @NotNull Actions actions,
            @NotNull Snapshot snap, @NotNull GuiState state, @NotNull UUID owner,
            @NotNull java.util.function.Function<UUID, br.fearland.paper.dialog.PlayerSkins.Skin> skins) {
        this.skins = skins;
        this.sheet = sheet;
        this.samples = samples;
        this.tips = tips;
        this.actions = actions;
        this.snap = snap;
        this.state = state;
        this.owner = owner;
    }

    /** A click for the page's owner only; the callback keeps the UUID, never the Player. */
    @NotNull ClickEvent<?> click(@NotNull Consumer<Player> run) {
        return DialogClicks.owner(owner, run);
    }

    /** A click that draws {@code next}. */
    @NotNull ClickEvent<?> go(@NotNull GuiState next) {
        return click(player -> actions.open(player, next));
    }

    @NotNull HoverEvent<?> tip(@NotNull String text) {
        return tips.text(text);
    }

    /** The tooltip {@code gui.dica.<key>}: title, short description, information and the action, one per line. */
    @NotNull HoverEvent<?> hint(@NotNull String key, Object... args) {
        return HoverEvent.showText(Tips.layout(Texts.t("gui.dica." + key, args).split("\n")));
    }

    /** A panel baked at its y (line 0), from {@code x}: one drawing, or the {@code _a}, {@code _b}... pieces of a wide one. */
    void panel(int x, @NotNull String id) {
        br.fearland.paper.dialog.DialogArt art = sheet.art();
        if (art.has(id) || art.has(id + "_1")) {
            sheet.base(x, id);
            return;
        }
        int at = x;
        for (char part = 'a'; art.has(id + "_" + part); part++) {
            sheet.base(at, id + "_" + part);
            at += art.width(id + "_" + part);
        }
    }

    void text(int y, int x, @NotNull String text, @NotNull Sheet.Style style) {
        sheet.textAt(y, x, text, style);
    }

    /** The width of the Cash star ({@code dialog_ui}) and the gap before its number. */
    static final int STAR_W = 11;

    /** A price: the star of the API and the number, left edge at {@code x}. Returns its width. */
    int price(int y, int x, long amount, @NotNull Sheet.Style style) {
        sheet.centeredAt(y, 9, x, DialogArt.ui(), "cash");
        String n = Widgets.cash(amount);
        text(y, x + STAR_W + 2, n, style);
        return priceWidth(amount);
    }

    /** A price whose right edge is at {@code right}. */
    void priceRight(int y, int right, long amount, @NotNull Sheet.Style style) {
        price(y, right - priceWidth(amount), amount, style);
    }

    static int priceWidth(long amount) {
        return STAR_W + 2 + TextWidth.visible(Widgets.cash(amount), false);
    }

    /** The rarity tag ({@code v2_etq_*}, the name baked in, 11 tall) beside a text row at {@code y}, its left at {@code x}. */
    void rarity(int y, int x, @NotNull br.fearland.core.rarity.Rarity rarity) {
        sheet.plateAt(y - 1, x, "v2_etq_" + rarity.id()); // drawn 2 px above its own dy: 11 tall around the row
    }

    static int rarityWidth(@NotNull DialogArt art, @NotNull br.fearland.core.rarity.Rarity rarity) {
        return art.width("v2_etq_" + rarity.id());
    }

    /** A name in at most {@code rows} centered lines from {@code y}, whole words; the last line is cut with "..." only when it still does not fit. */
    void nameLines(int y, int left, int right, @NotNull String name, @NotNull Sheet.Style style, int rows) {
        java.util.List<String> lines = TextWidth.lines(name, right - left, false, rows);
        for (int i = 0; i < lines.size(); i++) sheet.centerAt(y + i * 9, left, right, lines.get(i), style);
    }

    // ---- flattened chat samples

    record Seg(@NotNull String text, @NotNull TextColor color, boolean bold) {}

    static @NotNull List<Seg> flatten(@NotNull Component component) {
        List<Seg> out = new ArrayList<>();
        walk(component, NamedTextColor.WHITE, false, out);
        return out;
    }

    private static void walk(Component c, TextColor color, boolean bold, List<Seg> out) {
        TextColor own = c.color() != null ? c.color() : color;
        TextDecoration.State b = c.decoration(TextDecoration.BOLD);
        boolean isBold = b == TextDecoration.State.NOT_SET ? bold : b == TextDecoration.State.TRUE;
        if (c instanceof TextComponent t && !t.content().isEmpty()) out.add(new Seg(t.content(), own, isBold));
        for (Component child : c.children()) walk(child, own, isBold, out);
    }

    /** The total advance of segments. */
    static int width(@NotNull List<Seg> segs) {
        int total = 0;
        for (Seg s : segs) total += TextWidth.of(s.text(), s.bold());
        return total;
    }

    /**
     * Segments word-wrapped to rows of {@code max} px, at most {@code maxRows}. A word may span several segments (a
     * gradient colors every character apart) and is never broken between them, and no row ends in a space; a word wider than a row is cut and
     * what does not fit is dropped. The colors and bold of every character are kept.
     */
    static @NotNull List<List<Seg>> rows(@NotNull List<Seg> segs, int max, int maxRows) {
        List<List<Seg>> words = new ArrayList<>();
        List<Seg> word = new ArrayList<>();
        for (Seg s : segs) {
            for (String part : s.text().split("(?<= )")) {
                if (part.isEmpty()) continue;
                word.add(new Seg(part, s.color(), s.bold()));
                if (part.endsWith(" ")) {
                    words.add(word);
                    word = new ArrayList<>();
                }
            }
        }
        if (!word.isEmpty()) words.add(word);

        List<List<Seg>> out = new ArrayList<>();
        List<Seg> row = new ArrayList<>();
        int used = 0;
        for (List<Seg> w : words) {
            if (used > 0 && used + width(stripTrailing(w)) > max) {
                out.add(stripTrailing(row));
                if (out.size() == maxRows) return out;
                row = new ArrayList<>();
                used = 0;
            }
            if (used == 0) w = stripLeading(w);
            if (w.isEmpty()) continue;
            if (width(w) > max) w = cut(w, max);
            row.addAll(w);
            used += width(w);
        }
        if (!row.isEmpty()) out.add(stripTrailing(row));
        return out;
    }

    private static List<Seg> stripLeading(List<Seg> word) {
        List<Seg> out = new ArrayList<>();
        for (Seg s : word) {
            String t = out.isEmpty() ? s.text().stripLeading() : s.text();
            if (!t.isEmpty()) out.add(new Seg(t, s.color(), s.bold()));
        }
        return out;
    }

    private static List<Seg> stripTrailing(List<Seg> word) {
        List<Seg> out = new ArrayList<>(word);
        while (!out.isEmpty()) {
            Seg last = out.remove(out.size() - 1);
            String t = last.text().stripTrailing();
            if (!t.isEmpty()) {
                out.add(new Seg(t, last.color(), last.bold()));
                break;
            }
        }
        return out;
    }

    /** A word cut to {@code max} px and ended with "...", keeping the color of every piece. */
    private static List<Seg> cut(List<Seg> word, int max) {
        StringBuilder all = new StringBuilder();
        for (Seg s : word) all.append(s.text());
        Seg first = word.get(0);
        int keep = TextWidth.fit(all.toString(), max, first.bold()).length() - 3;
        List<Seg> out = new ArrayList<>();
        for (Seg s : word) {
            if (keep <= 0) break;
            String t = s.text().substring(0, Math.min(keep, s.text().length()));
            out.add(new Seg(t, s.color(), s.bold()));
            keep -= t.length();
        }
        Seg tail = out.isEmpty() ? first : out.get(out.size() - 1);
        out.add(new Seg("...", tail.color(), tail.bold()));
        return out;
    }

    /** Wrapped segments centered between {@code left} and {@code right}, one row every 9 px from {@code y}. */
    void chat(int y, int left, int right, @NotNull List<Seg> segs, int maxRows) {
        int max = right - left;
        List<List<Seg>> rows = rows(segs, max, maxRows);
        for (int i = 0; i < rows.size(); i++) {
            List<Seg> r = rows.get(i);
            int w = Math.min(width(r), max);
            flow(y + i * 9, left + (max - w) / 2, max, r);
        }
    }

    /** Segments in a row from {@code x}, cut at {@code max} px. */
    void flow(int y, int x, int max, @NotNull List<Seg> segs) {
        int used = 0;
        for (Seg s : segs) {
            int room = max - used;
            if (room <= 0) return;
            String fit = TextWidth.fit(s.text(), room, s.bold());
            Sheet.Style style = Sheet.Style.of(s.color() == null ? NamedTextColor.WHITE : s.color(), true);
            text(y, x + used, fit, s.bold() ? style.asBold() : style);
            used += TextWidth.of(fit, s.bold());
            if (!fit.equals(s.text())) return;
        }
    }
}
