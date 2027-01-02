package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.List;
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
    public static final int CARD_H = 36;
    public static final int THUMB_W = 44;
    public static final int THUMB_H = 34;
    public static final int MINI_W = 56;
    public static final int MINI_H = 44;

    /** One per font: a {@link DialogArt} draws from one font, and the pieces fill more than one. */
    private final List<DialogArt> fonts;

    private SampleArt(List<DialogArt> fonts) {
        this.fonts = fonts;
    }

    public static @NotNull SampleArt load(@NotNull Reader charmap) {
        JsonObject root = JsonParser.parseReader(charmap).getAsJsonObject();
        Map<String, JsonObject> byFont = new LinkedHashMap<>();
        for (var glyph : root.getAsJsonObject("glyphs").entrySet()) {
            var font = glyph.getValue().getAsJsonObject().get("font");
            byFont.computeIfAbsent(font == null ? root.get("font").getAsString() : font.getAsString(), key -> new JsonObject())
                .add(glyph.getKey(), glyph.getValue());
        }
        return new SampleArt(byFont.entrySet().stream().map(entry -> {
            JsonObject one = root.deepCopy();
            one.addProperty("font", entry.getKey());
            one.add("glyphs", entry.getValue());
            return DialogArt.loadPieces(new StringReader(one.toString()));
        }).toList());
    }

    public static @NotNull SampleArt bundled() {
        try (Reader reader = GuiArt.resource("/fearland/cosmetics-samples-charmap.json");
             Reader place = GuiArt.resource("/fearland/cosmetics-place-charmap.json")) {
            List<DialogArt> fonts = new java.util.ArrayList<>(load(reader).fonts);
            fonts.addAll(load(place).fonts);
            return new SampleArt(fonts);
        } catch (IOException e) {
            throw new IllegalStateException("could not read the samples charmap", e);
        }
    }

    /** The art that draws {@code pieceId}; the first font's when no font has it. */
    public @NotNull DialogArt pieces(@NotNull String pieceId) {
        for (DialogArt art : fonts) {
            if (art.has(pieceId)) return art;
        }
        return fonts.getFirst();
    }

    /** The piece id for a cosmetic's big sample, or {@code sample_base}. */
    public @NotNull String sampleId(@NotNull String cosmeticId) {
        return has("sample_" + cosmeticId) ? "sample_" + cosmeticId : "sample_base";
    }

    public @NotNull String cardId(@NotNull String cosmeticId) {
        return has("card_" + cosmeticId) ? "card_" + cosmeticId : "card_base";
    }

    /** The 44 x 34 miniature of a cosmetic: lists of Equipados and the wardrobes of the Presets. */
    public @NotNull String thumbId(@NotNull String cosmeticId) {
        return has("thumb_" + cosmeticId) ? "thumb_" + cosmeticId : "thumb_base";
    }

    public @NotNull String miniId(@NotNull String cosmeticId) {
        return has("mini_" + cosmeticId) ? "mini_" + cosmeticId : "mini_base";
    }

    /** The 33 x 25 miniature of a place page. */
    public @NotNull String miniatureId(@NotNull String cosmeticId) {
        return has("mini33_" + cosmeticId) ? "mini33_" + cosmeticId : "mini33_base";
    }

    /** The big sample at 1.75x, 182 x 126. */
    public @NotNull String bigId(@NotNull String cosmeticId) {
        return has("big_" + cosmeticId) ? "big_" + cosmeticId : "big_base";
    }

    public boolean has(@NotNull String pieceId) {
        return pieces(pieceId).has(pieceId);
    }
}
