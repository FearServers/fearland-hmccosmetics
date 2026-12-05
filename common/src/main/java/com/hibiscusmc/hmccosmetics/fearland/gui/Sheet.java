package com.hibiscusmc.hmccosmetics.fearland.gui;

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
 * Ported from fearland-vips (br.fearland.vip.paper.ui.Sheet; no plugin compiles against another). A drawn dialog
 * body, line by line. The client cuts the body into 9-px lines and centers each one alone, so every line is built to
 * exactly {@link #width()} pixels: then all start at the same x, the left edge of the panel.
 *
 * <p>How a piece is placed: a drawing is baked with a {@code dy} (its ascent is {@code 7 - dy}), so on line L its
 * top is at {@code 9 L + dy}. One-off backgrounds (the window, panels) go on line 0, where {@code y == dy}
 * ({@link #base}); repeated art goes on the line whose {@code 9 L + dy} is the y wanted ({@link #artAt}).
 * Text is placed by its y ({@link #textAt}): the line is {@code y / 9} and the letters are moved down {@code y % 9}.
 *
 * <p>Clicks: the client gives a click to the first piece of the 9-px line band under the mouse, whatever it is
 * drawn as. So drawings and texts carry no click: a click area is a {@link #hotspot} (the kit's {@code r_alvo_<n>},
 * drawn with alpha 1 and discarded by the shader) on every line it covers, drawn first on its line. Line 0 never
 * holds a click area.
 */
public final class Sheet {

    // layer 0: a click area, drawn before everything else on its line, so the click lands on it first;
    // layer 1: a plate (a button's body), drawn before the texts that sit on it; layer 2: everything else.
    private record Piece(int x, int advance, Component component, int layer) {
        boolean under() {
            return layer < 2;
        }
    }

    /** A drawing put on the sheet, for tests. */
    public record Placed(@NotNull String id, int line, int x, int y) {}

    /** A click area on one line, for tests. */
    public record Area(int line, int x, int width) {}

    private final DialogArt art;
    private final int width;
    private final List<List<Piece>> lines = new ArrayList<>();
    private final List<Placed> placed = new ArrayList<>();
    private final List<Area> areas = new ArrayList<>();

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

    public int height() {
        return lines.size() * 9;
    }

    /** The width of the plainMessage: the line plus 4 px each side, plus slack so a 1-px slip never wraps. */
    public int bodyWidth() {
        return width + 8 + 16;
    }

    private void put(int line, int x, int advance, @NotNull Component component, int layer) {
        if (line < 0 || line >= lines.size()) throw new IllegalArgumentException("line " + line + " outside the panel");
        // A glyph's advance is its width + 1: a piece flush with the right edge advances 1 px past it.
        if (x < 0 || x + advance > width + 1) {
            throw new IllegalArgumentException("piece at x=" + x + " with " + advance + " px passes the width " + width);
        }
        lines.get(line).add(new Piece(x, advance, component, layer));
    }

    // ---- drawings

    /** A drawing on line 0 at its baked y ({@code dy}): windows, panels, anything that exists once. */
    public void base(int x, @NotNull String id) {
        draw(0, x, id, 2);
    }

    /** A drawing whose top is at {@code y}; the line is {@code (y - dy) / 9}, so {@code y - dy} must be a multiple of 9. */
    public void artAt(int y, int x, @NotNull String id) {
        draw(lineOf(y, id), x, id, 2);
    }

    /** Like {@link #artAt} for a plate that texts sit on (a button): drawn before the text of its line. */
    public void plateAt(int y, int x, @NotNull String id) {
        draw(lineOf(y, id), x, id, 1);
    }

    private int lineOf(int y, String id) {
        int dy = art.dy(id);
        int rest = y - dy;
        if (rest < 0 || rest % 9 != 0) {
            throw new IllegalArgumentException("piece \"" + id + "\" (dy " + dy + ") cannot sit at y=" + y);
        }
        return rest / 9;
    }

    private void draw(int line, int x, String id, int layer) {
        int at = x;
        for (String part : art.parts(id)) {
            put(line, at, art.advance(part), art.glyph(part), layer);
            at += art.pitch(part);
        }
        placed.add(new Placed(id, line, x, line * 9 + art.dy(id)));
    }

    /** A sample ({@link SampleArt}) whose top is at {@code y}, a multiple of 9 (its dy is 0). */
    public void sampleAt(int y, int x, @NotNull SampleArt samples, @NotNull String pieceId) {
        if (y % 9 != 0) throw new IllegalArgumentException("sample \"" + pieceId + "\" cannot sit at y=" + y);
        put(y / 9, x, samples.advance(pieceId), samples.glyph(pieceId), 2);
        placed.add(new Placed(pieceId, y / 9, x, y));
    }

    // ---- click areas

    /**
     * An invisible clickable area {@code width} px wide over one line, made of the kit's {@code r_alvo_<n>} pieces.
     * It is drawn first on its line, so the click lands on it whatever sits over it.
     */
    public void hotspot(int line, int x, int width, @NotNull ClickEvent<?> click, @Nullable HoverEvent<?> hover) {
        if (line == 0) throw new IllegalArgumentException("line 0 cannot hold a click area");
        if (width <= 0) return;
        areas.add(new Area(line, x, width));
        int at = x;
        int left = width;
        for (int power = 128; power >= 1; power >>= 1) {
            while (left >= power) {
                String id = "r_alvo_" + power;
                put(line, at, art.advance(id), interactive(art.glyph(id), click, hover), 0);
                at += power;
                left -= power;
            }
        }
    }

    /** A click area over the rectangle {@code x, y, width, height}: one hotspot on each line it touches. */
    public void hit(int y, int x, int width, int height, @NotNull ClickEvent<?> click, @Nullable HoverEvent<?> hover) {
        for (int line = y / 9; line <= (y + height - 1) / 9; line++) hotspot(line, x, width, click, hover);
    }

    // ---- text

    /** Text whose letters start at {@code y} px from the top of the body: line {@code y / 9}, moved {@code y % 9}. */
    public int textAt(int y, int x, @NotNull String text, @NotNull Style style) {
        if (text.isEmpty()) return 0;
        int advance = TextWidth.of(text, style.bold());
        Component c = style.apply(Component.text(text));
        int dy = y % 9;
        if (dy != 0) c = c.font(art.textFont(dy));
        put(y / 9, x, advance, c, 2);
        return advance;
    }

    /** Text centered between {@code from} and {@code to}, cut to fit. */
    public void centerAt(int y, int from, int to, @NotNull String text, @NotNull Style style) {
        String fit = TextWidth.fit(text, to - from, style.bold());
        textAt(y, from + (to - from - TextWidth.visible(fit, style.bold())) / 2, fit, style);
    }

    /** Text ending at {@code right}, cut to fit from {@code from}. */
    public void rightAt(int y, int from, int right, @NotNull String text, @NotNull Style style) {
        String fit = TextWidth.fit(text, right - from, style.bold());
        textAt(y, right - TextWidth.visible(fit, style.bold()), fit, style);
    }

    /** Any component of a known advance (a player head, for one). */
    public void component(int line, int x, int advance, @NotNull Component component) {
        put(line, x, advance, component, 2);
    }

    static @NotNull Component interactive(@NotNull Component c, @Nullable ClickEvent<?> click, @Nullable HoverEvent<?> hover) {
        Component out = c;
        if (click != null) out = out.clickEvent(click);
        if (hover != null) out = out.hoverEvent(hover);
        return out;
    }

    public @NotNull Component build() {
        TextComponent.Builder body = Component.text();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) body.append(Component.newline());
            List<Piece> line = new ArrayList<>(lines.get(i));
            // line 0 keeps the order its backgrounds were put in (later on top); the others go by x, click areas first
            if (i > 0) line.sort(Comparator.comparingInt(Piece::layer).thenComparingInt(Piece::x));
            int cursor = 0;
            for (Piece piece : line) {
                body.append(art.space(piece.x() - cursor)).append(piece.component());
                cursor = piece.x() + piece.advance();
            }
            body.append(art.space(width - cursor));
        }
        return body.build();
    }

    // ---- for tests

    /** Where each line's last piece ends, before the closing space (never past width + 1). */
    @NotNull List<Integer> lineEnds() {
        List<Integer> ends = new ArrayList<>();
        for (List<Piece> line : lines) {
            int end = 0;
            for (Piece piece : line) end = Math.max(end, piece.x() + piece.advance());
            ends.add(end);
        }
        return ends;
    }

    @NotNull List<Placed> placed() {
        return List.copyOf(placed);
    }

    @NotNull List<Area> areas() {
        return List.copyOf(areas);
    }

    /**
     * Drawn pieces (not click areas) of a line (from line 1) that overlap: two on the same pixels mean one of them
     * is hidden or unreadable. A line 0 holds the backgrounds on purpose and is not checked.
     */
    @NotNull List<String> overlaps() {
        List<String> found = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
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

    /** Click areas that share pixels of a line: the click would go to whichever is first. */
    @NotNull List<String> clickOverlaps() {
        List<String> found = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            List<Area> line = new ArrayList<>();
            for (Area a : areas) if (a.line() == i) line.add(a);
            line.sort(Comparator.comparingInt(Area::x));
            int end = 0;
            for (Area a : line) {
                if (a.x() < end) found.add("line " + i + ": a click area at x=" + a.x() + " starts before " + end);
                end = Math.max(end, a.x() + a.width());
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
