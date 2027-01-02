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
 * The cosmetic pictures: {@code thumb_<id>} (44 x 34, font {@code fearland:cosmetics_samples}), {@code mini33_<id>}
 * (33 x 25, place pages) and {@code big_<id>} (208 x 144, the stage). A cosmetic without a picture draws the
 * {@code _base} piece of its size. Every one sits at dy 0, so it must be anchored where the y of its top is a
 * multiple of 9.
 */
public final class SampleArt {

    public static final int SAMPLE_W = 104;
    public static final int THUMB_W = 44;
    public static final int THUMB_H = 34;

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

    /** The 44 x 34 miniature of a cosmetic: lists of Equipados and the wardrobes of the Presets. */
    public @NotNull String thumbId(@NotNull String cosmeticId) {
        return has("thumb_" + cosmeticId) ? "thumb_" + cosmeticId : "thumb_base";
    }

    /** The 33 x 25 miniature of a place page. */
    public @NotNull String miniatureId(@NotNull String cosmeticId) {
        return has("mini33_" + cosmeticId) ? "mini33_" + cosmeticId : "mini33_base";
    }

    /** The big sample, 208 x 144. */
    public @NotNull String bigId(@NotNull String cosmeticId) {
        return has("big_" + cosmeticId) ? "big_" + cosmeticId : "big_base";
    }

    /** In a collection a piece drawn by its item ({@code item_<id>}) is shown by it, not by its effect. */
    public @NotNull String albumId(@NotNull String cosmeticId) {
        return has("thumb_item_" + cosmeticId) ? "item_" + cosmeticId : cosmeticId;
    }

    public boolean has(@NotNull String pieceId) {
        return pieces(pieceId).has(pieceId);
    }
}
