package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.PlayerSkins;
import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.Widgets;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * The isometric heads of the dialog ({@link HeadProjection}), in 2x2-px squares of the pack. A skin that is not there
 * (still loading, or a player without one) draws the neutral one in exactly the same box, so nothing moves when the real
 * head arrives.
 */
final class Heads {

    /** Half-widths in squares: the podium and the list. */
    private static final int BIG = 12;
    private static final int SMALL = 4;

    static final int BIG_W = 2 * 2 * BIG;
    static final int BIG_H = 2 * 26;
    static final int SMALL_W = 2 * 2 * SMALL;
    static final int SMALL_H = 2 * 9;

    static final PlayerSkins.Skin NEUTRAL = neutral();

    private Heads() {}

    /** A podium head with its top left at ({@code x}, {@code y}): {@value #BIG_W} x {@value #BIG_H} px. */
    static void big(@NotNull Sheet s, int y, int x, PlayerSkins.@Nullable Skin skin) {
        paint(s, y, x, skin == null ? NEUTRAL : skin, BIG, true);
    }

    /** A list head with its top left at ({@code x}, {@code y}): {@value #SMALL_W} x {@value #SMALL_H} px. */
    static void small(@NotNull Sheet s, int y, int x, PlayerSkins.@Nullable Skin skin) {
        paint(s, y, x, skin == null ? NEUTRAL : skin, SMALL, false);
    }

    private static void paint(Sheet s, int y, int x, PlayerSkins.Skin skin, int a, boolean raisedHat) {
        int[] px = HeadProjection.project(skin, a, raisedHat);
        for (int i = 0; i < px.length; i++) if (px[i] != -1) px[i] = coarse(px[i]);
        int cols = HeadProjection.width(a);
        for (int row = 0; row < HeadProjection.height(a); row++) {
            int col = 0;
            while (col < cols) {
                int rgb = px[row * cols + col];
                int end = col + 1;
                while (end < cols && px[row * cols + end] == rgb) end++;
                // a rule is the API's public run of one color: 2 px tall, like the squares of the portraits
                if (rgb != -1) Widgets.rule(s, y + 2 * row, x + 2 * col, 2 * (end - col), rgb);
                col = end;
            }
        }
    }

    /**
     * 16 levels per channel: the per-texel noise of a skin becomes runs of one color, which is what keeps the dialog's
     * component small (a run costs the same as one square).
     */
    private static int coarse(int rgb) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) out |= ((((rgb >> shift) & 0xFF) + 8) / 17 * 17) << shift;
        return out;
    }

    /** A grey figure (one tone, two darker eyes) for the players whose skin is not there. */
    private static PlayerSkins.Skin neutral() {
        int[] argb = new int[64 * 64];
        Arrays.fill(argb, 0xFF8C8894);
        // every second layer see-through: the hat, jacket, sleeves and trousers
        for (int y = 0; y < 16; y++) Arrays.fill(argb, y * 64 + 32, y * 64 + 64, 0);
        for (int y = 32; y < 48; y++) Arrays.fill(argb, y * 64, y * 64 + 64, 0);
        for (int y = 48; y < 64; y++) {
            Arrays.fill(argb, y * 64, y * 64 + 16, 0);
            Arrays.fill(argb, y * 64 + 48, y * 64 + 64, 0);
        }
        for (int y = 11; y < 13; y++) {
            for (int x : new int[]{9, 10, 13, 14}) argb[y * 64 + x] = 0xFF4A4652;
        }
        return new PlayerSkins.Skin(argb, 64, false);
    }
}
