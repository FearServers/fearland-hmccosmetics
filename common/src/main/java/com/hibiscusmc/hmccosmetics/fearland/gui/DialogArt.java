package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The art of the /cosmeticos dialog: the pieces of the font {@code fearland:cosmetics_gui}, read from the charmap the
 * testkit generates ({@code testkit/textures}, kit {@code cosmetics}). A piece is asked for by id; no character is
 * written by hand. The charmap carries, per piece, the advance the client gives it, its drawn width, its height and
 * its ascent; the ascent fixes where it sits on its line ({@code dy = 7 - ascent}).
 */
public final class DialogArt {

    private record Glyph(String chars, int advance, int width, int height, int ascent) {}

    private final Key font;
    private final Map<String, Glyph> glyphs;
    private final Map<Integer, String> spaces;

    private DialogArt(Key font, Map<String, Glyph> glyphs, Map<Integer, String> spaces) {
        this.font = font;
        this.glyphs = Map.copyOf(glyphs);
        this.spaces = Map.copyOf(spaces);
    }

    public static @NotNull DialogArt load(@NotNull Reader charmap) {
        JsonObject root = JsonParser.parseReader(charmap).getAsJsonObject();
        Key font = Key.key(root.get("font").getAsString());
        Map<String, Glyph> glyphs = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("glyphs").entrySet()) {
            JsonObject g = e.getValue().getAsJsonObject();
            int advance = g.get("advance").getAsInt();
            // older charmaps carry no width: the advance minus the 1-px gap
            int width = g.has("width") ? g.get("width").getAsInt() : advance - 1;
            glyphs.put(e.getKey(), new Glyph(g.get("char").getAsString(), advance, width,
                    g.get("height").getAsInt(), g.get("ascent").getAsInt()));
        }
        Map<Integer, String> spaces = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("spaces").entrySet()) {
            spaces.put(Integer.parseInt(e.getKey()), e.getValue().getAsString());
        }
        return new DialogArt(font, glyphs, spaces);
    }

    /** The charmap bundled in the jar. */
    public static @NotNull DialogArt bundled() {
        try (Reader reader = resource("/fearland/cosmetics-gui-charmap.json")) {
            return load(reader);
        } catch (IOException e) {
            throw new IllegalStateException("could not read the cosmetics charmap", e);
        }
    }

    static Reader resource(String path) {
        InputStream in = Objects.requireNonNull(DialogArt.class.getResourceAsStream(path), path + " missing from the jar");
        return new InputStreamReader(in, StandardCharsets.UTF_8);
    }

    /** The font of the art: it also draws the dialog's invisible title and every space. */
    public @NotNull Key font() {
        return font;
    }

    /** The game's letters {@code dy} px lower (1 to 8): {@code <font>_t<dy>}, generated with the art. */
    public @NotNull Key textFont(int dy) {
        if (dy < 1 || dy > 8) throw new IllegalArgumentException("no text font " + dy + " px down");
        return Key.key(font.namespace(), font.value() + "_t" + dy);
    }

    public boolean has(@NotNull String id) {
        return glyphs.containsKey(id) || glyphs.containsKey(id + "_1");
    }

    /** The pieces a drawing is made of: itself, or its two halves when it is wider than one glyph. */
    public @NotNull List<String> parts(@NotNull String id) {
        if (glyphs.containsKey(id)) return List.of(id);
        if (glyphs.containsKey(id + "_1")) return List.of(id + "_1", id + "_2");
        throw new IllegalArgumentException("no piece \"" + id + "\" in the dialog art");
    }

    private Glyph glyphOf(String id) {
        Glyph g = glyphs.get(id);
        if (g == null) throw new IllegalArgumentException("no piece \"" + id + "\" in the dialog art");
        return g;
    }

    /** How far the client moves after one glyph: the last opaque column plus the 1-px gap. */
    public int advance(@NotNull String part) {
        return glyphOf(part).advance();
    }

    /** The drawn width of one piece: where the next half of a wide drawing starts. */
    public int pitch(@NotNull String part) {
        return glyphOf(part).width();
    }

    /** The drawn width of a drawing (all its parts). */
    public int width(@NotNull String id) {
        int total = 0;
        for (String part : parts(id)) total += pitch(part);
        return total;
    }

    public int height(@NotNull String id) {
        return glyphOf(parts(id).get(0)).height();
    }

    /** Pixels from the top of the line to the top of the drawing: {@code 7 - ascent}. */
    public int dy(@NotNull String id) {
        return 7 - glyphOf(parts(id).get(0)).ascent();
    }

    /** One glyph, white and without shadow so the art keeps its own colors. */
    public @NotNull Component glyph(@NotNull String id) {
        return Component.text(glyphOf(id).chars()).font(font).color(NamedTextColor.WHITE).shadowColor(ShadowColor.none());
    }

    /** Characters that move the cursor {@code px} pixels (negative goes left), as powers of two. */
    public @NotNull String spaceChars(int px) {
        StringBuilder out = new StringBuilder();
        int sign = px < 0 ? -1 : 1;
        int left = Math.abs(px);
        while (left >= 512) {
            out.append(spaces.get(sign * 256)).append(spaces.get(sign * 256));
            left -= 512;
        }
        for (int power = 256; power >= 1; power >>= 1) {
            if (left >= power) {
                out.append(spaces.get(sign * power));
                left -= power;
            }
        }
        return out.toString();
    }

    public @NotNull Component space(int px) {
        if (px == 0) return Component.empty();
        return Component.text(spaceChars(px)).font(font);
    }
}
