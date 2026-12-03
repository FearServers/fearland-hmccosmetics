package com.hibiscusmc.hmccosmetics.fearland.dialog;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Ported from fearland-vips (br.fearland.vip.paper.ui.Sheet; no plugin compiles against another), without the
 * double-size text. A drawn dialog body, line by line. The client cuts the body into 9-px lines and centers each one alone, so
 * every line is built to exactly {@link #width()} pixels: then all start at the same x, the left edge of the
 * panel.
 *
 * <p>Line 0 holds the backgrounds in the order they are put (later on top); it never has anything to click.
 * Every other line is ordered by x: the client gives a click to the first piece of the line under the mouse, so a
 * background earlier in the same line would steal it. Backgrounds of later lines go on a line with nothing to
 * click, above the line they sit behind (lower lines draw over upper ones).
 */
public final class Sheet {

    // under: a body drawn before everything else on its line (a button's plate), so its later middles never cover
    // the label that starts left of them.
    private record Piece(int x, int advance, Component component, boolean under) {}

    private final DialogArt art;
    private final int width;
    private final List<List<Piece>> lines = new ArrayList<>();

    public Sheet(@NotNull DialogArt art, int width, int lineCount) {
        this.art = art;
        this.width = width;
        for (int i = 0; i < lineCount; i++) lines.add(new ArrayList<>());
    }

    public @NotNull DialogArt art() {
        return art;
    }

    public int width() {
        return width;
    }

    public int lineCount() {
        return lines.size();
    }

    /** The width of the plainMessage: the line plus 4 px each side, plus slack so a 1-px slip never wraps. */
    public int bodyWidth() {
        return width + 8 + 16;
    }

    public void put(int line, int x, int advance, @NotNull Component component) {
        put(line, x, advance, component, false);
    }

    private void put(int line, int x, int advance, @NotNull Component component, boolean under) {
        if (line < 0 || line >= lines.size()) throw new IllegalArgumentException("line " + line + " outside the panel");
        // A glyph's advance is its width + 1: a piece flush with the right edge advances 1 px past it.
        if (x < 0 || x + advance > width + 1) {
            throw new IllegalArgumentException("piece at x=" + x + " with " + advance + " px passes the width " + width);
        }
        lines.get(line).add(new Piece(x, advance, component, under));
    }

    /** A drawing from the charmap; a wide one is put as its two halves side by side. */
    public void art(int line, int x, @NotNull String id) {
        art(line, x, id, null, null);
    }

    public void art(int line, int x, @NotNull String id, @Nullable ClickEvent<?> click, @Nullable Component hover) {
        art(line, x, id, click, hover, false);
    }

    /**
     * A drawing that goes under the rest of its line: the line draws these first (by x), then the others (by x).
     * The click still lands on it first, so it carries the same click as what sits on it.
     */
    public void under(int line, int x, @NotNull String id, @Nullable ClickEvent<?> click, @Nullable Component hover) {
        art(line, x, id, click, hover, true);
    }

    private void art(int line, int x, String id, ClickEvent<?> click, Component hover, boolean under) {
        int at = x;
        for (String part : art.parts(id)) {
            put(line, at, art.advance(part), interactive(art.glyph(part), click, hover), under);
            at += art.advance(part) - 1;
        }
    }

    /** Text in the game's font. Returns its advance. */
    public int text(int line, int x, @NotNull String text, @NotNull Style style) {
        return text(line, x, 0, text, style, null, null);
    }

    public int text(int line, int x, @NotNull String text, @NotNull Style style, @Nullable ClickEvent<?> click,
                    @Nullable Component hover) {
        return text(line, x, 0, text, style, click, hover);
    }

    /** Text {@code dy} px (0 to 8) below the top of its line, in the game's letters moved down. */
    public int text(int line, int x, int dy, @NotNull String text, @NotNull Style style) {
        return text(line, x, dy, text, style, null, null);
    }

    public int text(int line, int x, int dy, @NotNull String text, @NotNull Style style,
                    @Nullable ClickEvent<?> click, @Nullable Component hover) {
        if (text.isEmpty()) return 0;
        int advance = TextWidth.of(text, style.bold());
        Component c = style.apply(Component.text(text));
        if (dy != 0) c = c.font(art.textFont(dy));
        put(line, x, advance, interactive(c, click, hover));
        return advance;
    }

    /** Text whose letters start at {@code y} px from the top of the body: line y / 9, moved y % 9. */
    public int textAt(int y, int x, @NotNull String text, @NotNull Style style) {
        return text(y / 9, x, y % 9, text, style, null, null);
    }

    /**
     * An invisible clickable area {@code width} px wide over a line. The client takes a click only over a drawn
     * glyph, so the area is made of the kit's {@code r_alvo_<n>} pieces (drawn, alpha 1, discarded by the shader).
     */
    public void hotspot(int line, int x, int width, @NotNull ClickEvent<?> click, @Nullable Component hover) {
        int at = x;
        int left = width;
        for (int power = 128; power >= 1; power >>= 1) {
            while (left >= power) {
                String id = "r_alvo_" + power;
                put(line, at, art.advance(id), interactive(art.glyph(id), click, hover), false);
                at += power;
                left -= power;
            }
        }
    }

    /** Like {@link #hotspot}, drawn first on its line: it sits under the text and art that carry the same click. */
    public void underHotspot(int line, int x, int width, @NotNull ClickEvent<?> click, @Nullable Component hover) {
        int at = x;
        int left = width;
        for (int power = 128; power >= 1; power >>= 1) {
            while (left >= power) {
                String id = "r_alvo_" + power;
                put(line, at, art.advance(id), interactive(art.glyph(id), click, hover), true);
                at += power;
                left -= power;
            }
        }
    }

    /** Text centered between {@code from} and {@code to}, cut to fit. */
    public void center(int line, int from, int to, @NotNull String text, @NotNull Style style) {
        String fit = TextWidth.fit(text, to - from, style.bold());
        text(line, from + (to - from - TextWidth.visible(fit, style.bold())) / 2, fit, style);
    }

    /** Text ending at {@code right}, cut to fit from {@code from}. */
    public void right(int line, int from, int right, @NotNull String text, @NotNull Style style) {
        String fit = TextWidth.fit(text, right - from, style.bold());
        text(line, right - TextWidth.visible(fit, style.bold()), fit, style);
    }

    /** Any component of a known advance (a rank tag of another font, for one). */
    public void component(int line, int x, int advance, @NotNull Component component) {
        put(line, x, advance, component);
    }

    static @NotNull Component interactive(@NotNull Component c, @Nullable ClickEvent<?> click, @Nullable Component hover) {
        Component out = c;
        if (click != null) out = out.clickEvent(click);
        if (hover != null) out = out.hoverEvent(HoverEvent.showText(hover));
        return out;
    }

    public @NotNull Component build() {
        TextComponent.Builder body = Component.text();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) body.append(Component.newline());
            List<Piece> line = new ArrayList<>(lines.get(i));
            if (i > 0) line.sort(Comparator.comparing((Piece p) -> !p.under()).thenComparingInt(Piece::x));
            int cursor = 0;
            for (Piece piece : line) {
                body.append(art.space(piece.x() - cursor)).append(piece.component());
                cursor = piece.x() + piece.advance();
            }
            body.append(art.space(width - cursor));
        }
        return body.build();
    }

    /** Where each line's last piece ends, before the closing space; for tests (never past width + 1). */
    @NotNull List<Integer> lineEnds() {
        List<Integer> ends = new ArrayList<>();
        for (List<Piece> line : lines) {
            int end = 0;
            for (Piece piece : line) end = Math.max(end, piece.x() + piece.advance());
            ends.add(end);
        }
        return ends;
    }

    /**
     * Lines from {@code fromLine} whose drawn pieces overlap: the client gives a click to the first piece under the mouse, so
     * two pieces on the same pixels of a line (a hotspot and a text, say) mean one of them cannot be clicked or read.
     * Plates ({@code under}) sit beneath their label by design and are not counted; the tabs (lines 1 to 3) lay a
     * click area under their own text on purpose, so tests start below them. For tests.
     */
    @NotNull List<String> overlaps(int fromLine) {
        List<String> found = new ArrayList<>();
        for (int i = Math.max(1, fromLine); i < lines.size(); i++) {
            List<Piece> line = new ArrayList<>(lines.get(i));
            line.removeIf(Piece::under);
            line.sort(Comparator.comparingInt(Piece::x));
            int end = 0;
            for (Piece piece : line) {
                if (piece.x() < end - 1) found.add("line " + i + ": a piece at x=" + piece.x() + " starts before " + end);
                end = Math.max(end, piece.x() + piece.advance());
            }
        }
        return found;
    }

    /** How text looks: color, drop shadow, bold. */
    public record Style(@NotNull TextColor color, boolean shadow, boolean bold) {
        public static @NotNull Style of(@NotNull TextColor color, boolean shadow) {
            return new Style(color, shadow, false);
        }

        public @NotNull Style asBold() {
            return new Style(color, shadow, true);
        }

        @NotNull Component apply(@NotNull Component text) {
            Component out = text.color(color).decoration(TextDecoration.BOLD, bold);
            return shadow ? out : out.shadowColor(ShadowColor.none());
        }
    }
}
