package com.hibiscusmc.hmccosmetics.fearland.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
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
    static final Sheet.Style F_CASH = Sheet.Style.of(TextColor.color(0xFF9A3D), true);

    // A click works once and for a while: every redraw gives new ones.
    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder()
            .uses(1)
            .lifetime(Duration.ofMinutes(10))
            .build();

    static final int COIN_W = 7;

    final Sheet sheet;
    final SampleArt samples;
    final Tips tips;
    final Actions actions;
    final Snapshot snap;
    final GuiState state;
    private final UUID owner;

    Painter(@NotNull Sheet sheet, @NotNull SampleArt samples, @NotNull Tips tips, @NotNull Actions actions,
            @NotNull Snapshot snap, @NotNull GuiState state, @NotNull UUID owner) {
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
        UUID who = owner;
        return ClickEvent.callback(audience -> {
            if (audience instanceof Player player && player.getUniqueId().equals(who)) run.accept(player);
        }, ONCE);
    }

    /** A click that draws {@code next}. */
    @NotNull ClickEvent<?> go(@NotNull GuiState next) {
        return click(player -> actions.open(player, next));
    }

    @NotNull HoverEvent<?> tip(@NotNull String text) {
        return tips.text(text);
    }

    void text(int y, int x, @NotNull String text, @NotNull Sheet.Style style) {
        sheet.textAt(y, x, text, style);
    }

    /** The cash star beside text whose top is at {@code y}. */
    void coin(int y, int x) {
        sheet.artAt(y, x, "moeda_" + (y % 9));
    }

    /** A price: the cash star and the number, left edge at {@code x}. Returns its width. */
    int price(int y, int x, long amount, @NotNull Sheet.Style style) {
        String n = Format.number(amount);
        coin(y, x);
        text(y, x + COIN_W + 3, n, style);
        return COIN_W + 3 + TextWidth.visible(n, style.bold());
    }

    /** The width {@link #price} takes. */
    static int priceWidth(long amount, boolean bold) {
        return COIN_W + 3 + TextWidth.visible(Format.number(amount), bold);
    }

    /** The width of a rarity pill: the rarity is written centered on it. */
    static final int BADGE_W = 50;

    /**
     * The rarity of {@code e} on its pill, the text's top at {@code y} and the pill's left edge at {@code x}. Returns
     * the pill's width.
     */
    int badge(int y, int x, @NotNull com.hibiscusmc.hmccosmetics.fearland.model.Rarity rarity) {
        sheet.plateAt(y - 2, x, "selo_" + rarity.id() + "_" + Math.floorMod(y - 2, 9));
        sheet.centerAt(y, x + 1, x + BADGE_W - 1, rarity.title(), F_TEXT);
        return BADGE_W;
    }

    /** The glyph a button label carries, or null: the action reads before the word, like the /vip buttons. */
    static @Nullable String glyph(@NotNull String label) {
        return switch (label) {
            case "COMPRAR" -> "gl_comprar";
            case "EQUIPAR" -> "gl_equipar";
            case "REMOVER" -> "gl_remover";
            case "PRÉVIA" -> "gl_previa";
            case "GUARDAR ATUAL" -> "gl_guardar";
            case "DESBLOQUEAR" -> "gl_desbloquear";
            default -> null;
        };
    }

    static final int GLYPH_W = 10;

    /**
     * A button {@code w} px wide (130, 114 or 104) with its top at {@code y} (a multiple of 9). {@code style} is
     * verde (the action that takes: buy, equip, unlock), escuro (the one that looks or keeps: preview, remove, save) or
     * off (a flat plate, nothing to press); {@code price} below 0 shows no price. A label too long for the button is cut. {@code click} may be null (a button that cannot be
     * pressed).
     */
    void button(int y, int x, int w, @NotNull String style, @NotNull String label, long price,
                @Nullable ClickEvent<?> click, @Nullable HoverEvent<?> hover) {
        sheet.plateAt(y, x, "bt_" + style + "_" + w);
        Sheet.Style look = switch (style) {
            case "verde", "escuro" -> F_TEXT_B;
            default -> DIM.asBold();
        };
        int room = w - 8 - (price >= 0 ? 4 + priceWidth(price, false) : 0);
        String glyph = style.equals("off") ? null : glyph(label);
        if (glyph != null && TextWidth.visible(label, true) + GLYPH_W > room) glyph = null;
        label = TextWidth.fit(label, room - (glyph != null ? GLYPH_W : 0), true);
        int labelW = TextWidth.visible(label, true);
        int total = labelW + (price >= 0 ? 4 + priceWidth(price, false) : 0) + (glyph != null ? GLYPH_W : 0);
        int at = x + (w - total) / 2;
        int ty = y + 4;
        if (glyph != null) {
            sheet.artAt(y + sheet.art().dy(glyph), at, glyph);
            at += GLYPH_W;
        }
        text(ty, at, label, look);
        if (price >= 0) price(ty, at + labelW + 4, price, style.equals("off") ? DIM : F_TEXT);
        if (click != null) sheet.hit(y, x, w, 15, click, hover);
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
