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
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/**
 * The cosmetic samples: {@code sample_<id>} (104 x 72, right panels), {@code card_<id>} (80 x 44, Colecao cards)
 * and {@code mini_<id>} (56 x 44, shop and presets) of the font {@code fearland:cosmetics_samples}, read from
 * {@code cosmetics-samples-charmap.json}. A cosmetic without a sample draws the {@code _base} piece of its size.
 * Every sample sits at dy 0, so it must be anchored where the y of its top is a multiple of 9.
 */
public final class SampleArt {

    public static final int SAMPLE_W = 104;
    public static final int SAMPLE_H = 72;
    public static final int CARD_W = 80;
    public static final int CARD_H = 44;
    public static final int MINI_W = 56;
    public static final int MINI_H = 44;

    private record Glyph(String chars, int advance) {}

    private final Key font;
    private final Map<String, Glyph> glyphs;

    private SampleArt(Key font, Map<String, Glyph> glyphs) {
        this.font = font;
        this.glyphs = Map.copyOf(glyphs);
    }

    public static @NotNull SampleArt load(@NotNull Reader charmap) {
        JsonObject root = JsonParser.parseReader(charmap).getAsJsonObject();
        Map<String, Glyph> glyphs = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("glyphs").entrySet()) {
            JsonObject g = e.getValue().getAsJsonObject();
            glyphs.put(e.getKey(), new Glyph(g.get("char").getAsString(), g.get("advance").getAsInt()));
        }
        return new SampleArt(Key.key(root.get("font").getAsString()), glyphs);
    }

    public static @NotNull SampleArt bundled() {
        try (Reader reader = DialogArt.resource("/fearland/cosmetics-samples-charmap.json")) {
            return load(reader);
        } catch (IOException e) {
            throw new IllegalStateException("could not read the samples charmap", e);
        }
    }

    /** The piece id for a cosmetic's big sample, or {@code sample_base}. */
    public @NotNull String sampleId(@NotNull String cosmeticId) {
        return glyphs.containsKey("sample_" + cosmeticId) ? "sample_" + cosmeticId : "sample_base";
    }

    public @NotNull String cardId(@NotNull String cosmeticId) {
        return glyphs.containsKey("card_" + cosmeticId) ? "card_" + cosmeticId : "card_base";
    }

    public @NotNull String miniId(@NotNull String cosmeticId) {
        return glyphs.containsKey("mini_" + cosmeticId) ? "mini_" + cosmeticId : "mini_base";
    }

    public boolean has(@NotNull String pieceId) {
        return glyphs.containsKey(pieceId);
    }

    public int advance(@NotNull String pieceId) {
        Glyph g = glyphs.get(pieceId);
        if (g == null) throw new IllegalArgumentException("no sample piece \"" + pieceId + "\"");
        return g.advance();
    }

    public @NotNull Component glyph(@NotNull String pieceId) {
        Glyph g = glyphs.get(pieceId);
        if (g == null) throw new IllegalArgumentException("no sample piece \"" + pieceId + "\"");
        return Component.text(g.chars()).font(font).color(NamedTextColor.WHITE).shadowColor(ShadowColor.none());
    }
}
