package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.PlayerSkins;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

/**
 * An isometric picture of a skin's head (front, the player's left side and the top), with the hat layer, sampled on a
 * grid of squares. {@code a} is the screen half-width of the cube: the grid is {@code 2a} wide, the top rhombus is
 * {@code a} tall and the vertical edges {@code 1.125 a}. Pure: the pixels of the skin in, RGB (or -1) out.
 */
final class HeadProjection {

    /** The head's base cube relative to the hat's: the hat of the game is 1.125 times the head. */
    private static final double HAT_SCALE = 9.0 / 8.0;
    private static final double SIDE_EDGE = 1.125;
    private static final double TOP_SHADE = 1.12;
    private static final double SIDE_SHADE = 0.70;

    private HeadProjection() {}

    static int width(int a) {
        return 2 * a;
    }

    static int height(int a) {
        return (int) Math.round(a * (1 + SIDE_EDGE));
    }

    /**
     * {@code width(a) * height(a)} RGB values row by row, -1 where nothing shows. With {@code raisedHat} the hat is a
     * bigger cube around the head; without (small heads, where a square is more than a texel) it lies on it.
     */
    static int @NotNull [] project(PlayerSkins.@NotNull Skin skin, int a, boolean raisedHat) {
        int w = width(a);
        int h = height(a);
        int[] out = new int[w * h];
        Arrays.fill(out, -1);
        double base = raisedHat ? 1 / HAT_SCALE : 1;
        for (int row = 0; row < h; row++) {
            for (int col = 0; col < w; col++) {
                // the cell's center, relative to the center of the picture
                double x = col + 0.5 - a;
                double y = row + 0.5 - h / 2.0;
                int rgb = sample(skin, x, y, a, 40, 8);
                if (rgb == -1) rgb = sample(skin, x / base, y / base, a, 8, 8);
                out[row * w + col] = rgb;
            }
        }
        return out;
    }

    /**
     * The layer whose front face starts at texel ({@code u}, {@code v}) of the skin (8,8 the head, 40,8 the hat), seen
     * at the point ({@code x}, {@code y}); -1 outside the cube or on a see-through texel.
     */
    private static int sample(PlayerSkins.Skin skin, double x, double y, int a, int u, int v) {
        double t = a / 2.0;
        double edge = a * SIDE_EDGE;
        double sx = x + a;
        double sy = y + (a + edge) / 2;
        // top: origin at the back corner, texture x towards the right corner, texture y towards the front
        double p = ((sx - a) / a + sy / t) / 2;
        double q = (sy / t - (sx - a) / a) / 2;
        if (p >= 0 && p < 1 && q >= 0 && q < 1) return texel(skin, u + (int) (p * 8), v - 8 + (int) (q * 8), TOP_SHADE);
        double fx = sx / a;
        if (fx >= 0 && fx < 1) {
            double fy = (sy - t - fx * t) / edge;
            return fy >= 0 && fy < 1 ? texel(skin, u + (int) (fx * 8), v + (int) (fy * 8), 1.0) : -1;
        }
        double lx = (sx - a) / a;
        if (lx >= 0 && lx < 1) {
            double ly = (sy - 2 * t + lx * t) / edge;
            return ly >= 0 && ly < 1 ? texel(skin, u + 8 + (int) (lx * 8), v + (int) (ly * 8), SIDE_SHADE) : -1;
        }
        return -1;
    }

    private static int texel(PlayerSkins.Skin skin, int x, int y, double shade) {
        int argb = y >= skin.height() ? 0 : skin.argb()[y * 64 + x];
        if ((argb >>> 24) < 128) return -1;
        int r = Math.min(255, (int) Math.round(((argb >> 16) & 0xFF) * shade));
        int g = Math.min(255, (int) Math.round(((argb >> 8) & 0xFF) * shade));
        int b = Math.min(255, (int) Math.round((argb & 0xFF) * shade));
        return (r << 16) | (g << 8) | b;
    }
}
