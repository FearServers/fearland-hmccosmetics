package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.Reader;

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

    private final DialogArt pieces;

    private SampleArt(DialogArt pieces) {
        this.pieces = pieces;
    }

    public static @NotNull SampleArt load(@NotNull Reader charmap) {
        return new SampleArt(DialogArt.loadPieces(charmap));
    }

    public static @NotNull SampleArt bundled() {
        try (Reader reader = GuiArt.resource("/fearland/cosmetics-samples-charmap.json")) {
            return load(reader);
        } catch (IOException e) {
            throw new IllegalStateException("could not read the samples charmap", e);
        }
    }

    /** The art the sheet draws the samples from. */
    public @NotNull DialogArt pieces() {
        return pieces;
    }

    /** The piece id for a cosmetic's big sample, or {@code sample_base}. */
    public @NotNull String sampleId(@NotNull String cosmeticId) {
        return pieces.has("sample_" + cosmeticId) ? "sample_" + cosmeticId : "sample_base";
    }

    public @NotNull String cardId(@NotNull String cosmeticId) {
        return pieces.has("card_" + cosmeticId) ? "card_" + cosmeticId : "card_base";
    }

    /** The 44 x 34 miniature of a cosmetic: lists of Equipados and the wardrobes of the Presets. */
    public @NotNull String thumbId(@NotNull String cosmeticId) {
        return pieces.has("thumb_" + cosmeticId) ? "thumb_" + cosmeticId : "thumb_base";
    }

    public @NotNull String miniId(@NotNull String cosmeticId) {
        return pieces.has("mini_" + cosmeticId) ? "mini_" + cosmeticId : "mini_base";
    }

    public boolean has(@NotNull String pieceId) {
        return pieces.has(pieceId);
    }
}
