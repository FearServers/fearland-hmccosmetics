package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.PlayerSkins;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

/**
 * An isometric picture of a skin's head at one cell per GUI pixel: orthographic camera, 45 degrees to the player's left
 * and 30 above, a ray per cell. The head and the hat are real cubes (the hat 9/8 of the head when raised), so where the
 * hat is see-through the head shows, and past the head the inside of the hat's far faces. Nothing is filtered or
 * averaged: a cell is one texel of the skin, lit by its face.
 */
final class HeadProjection {

    private static final double HAT_SCALE = 9.0 / 8.0;
    private static final double YAW = Math.toRadians(45);
    private static final double PITCH = Math.toRadians(30);

    /** Toward the camera, to the right of the screen and up the screen, in the head's axes (x left of the player, y up, z front). */
    private static final double[] VIEW = {Math.sin(YAW) * Math.cos(PITCH), Math.sin(PITCH), Math.cos(YAW) * Math.cos(PITCH)};
    private static final double[] RIGHT = {Math.cos(YAW), 0, -Math.sin(YAW)};
    private static final double[] UP = {-Math.sin(PITCH) * Math.sin(YAW), Math.cos(PITCH), -Math.sin(PITCH) * Math.cos(YAW)};

    /** Faces: +x (the player's left), -x, top, bottom, front, back. */
    private static final int[] FACE_U = {16, 0, 8, 16, 8, 24};
    private static final int[] FACE_V = {8, 8, 0, 0, 8, 8};
    /** Light per face, like the game's blocks (top brightest, then front, then the side), with a lift so dark skins keep their faces apart. */
    private static final double[] LIGHT = {0.72, 0.62, 1.0, 0.5, 0.92, 0.56};
    private static final int[] LIFT = {8, 0, 34, 0, 20, 0};

    private HeadProjection() {}

    static int width(int a) {
        return 2 * a;
    }

    static int height(int a) {
        return (int) Math.round(a * 2 * (Math.cos(PITCH) + Math.sin(PITCH) * (Math.sin(YAW) + Math.cos(YAW))) / (2 * Math.cos(YAW)));
    }

    /**
     * {@code width(a) * height(a)} RGB values row by row, -1 where nothing shows; {@code a} is the screen half-width of
     * the outer cube. With {@code raisedHat} that cube is the hat and the head is 8/9 of it; without, both are the same
     * cube (for small heads, where a cell is about a texel).
     */
    static int @NotNull [] project(PlayerSkins.@NotNull Skin skin, int a, boolean raisedHat) {
        int w = width(a);
        int h = height(a);
        int[] out = new int[w * h];
        Arrays.fill(out, -1);
        double px = a / (2 * Math.cos(YAW)); // screen pixels per unit: the outer cube spans -1..1
        double head = raisedHat ? 1 / HAT_SCALE : 1;
        boolean hat = hasHat(skin);
        double[] origin = new double[3];
        double[] outer = new double[4];
        double[] inner = new double[4];
        for (int row = 0; row < h; row++) {
            for (int col = 0; col < w; col++) {
                double sx = (col + 0.5 - w / 2.0) / px;
                double sy = (h / 2.0 - row - 0.5) / px;
                for (int i = 0; i < 3; i++) origin[i] = sx * RIGHT[i] + sy * UP[i] + 10 * VIEW[i];
                if (!hit(origin, 1, outer)) continue;
                boolean core = hit(origin, head, inner);
                // front to back: the hat's near face, the head, then (past the head) the inside of the hat's far face
                double[] sum = new double[4];
                if (hat) sample(skin, origin, outer[0], (int) outer[1], 1, 32, false, sum);
                if (core) sample(skin, origin, inner[0], (int) inner[1], head, 0, true, sum);
                else if (hat) sample(skin, origin, outer[2], (int) outer[3], 1, 32, false, sum);
                if (sum[3] > 0.02) {
                    out[row * w + col] = (channel(sum[0] / sum[3]) << 16) | (channel(sum[1] / sum[3]) << 8) | channel(sum[2] / sum[3]);
                }
            }
        }
        return out;
    }

    private static int channel(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }

    /** The ray from {@code origin} against the cube -h..h: near distance and face, far distance and face. */
    private static boolean hit(double[] origin, double h, double[] out) {
        double near = -1e9;
        double far = 1e9;
        int nearFace = 0;
        int farFace = 0;
        for (int axis = 0; axis < 3; axis++) {
            double d = -VIEW[axis];
            double first = (h - origin[axis]) / d; // the positive face comes first: every component looks toward -
            double second = (-h - origin[axis]) / d;
            int positive = axis == 0 ? 0 : axis == 1 ? 2 : 4;
            if (first > near) {
                near = first;
                nearFace = positive;
            }
            if (second < far) {
                far = second;
                farFace = positive + 1;
            }
        }
        out[0] = near;
        out[1] = nearFace;
        out[2] = far;
        out[3] = farFace;
        return near <= far;
    }

    /** Adds what the texel at this hit shows behind what is already there; the head layer ignores alpha, like the game. */
    private static void sample(PlayerSkins.Skin skin, double[] origin, double t, int face, double h, int layerU, boolean solid, double[] sum) {
        double fx = (origin[0] - t * VIEW[0]) / h / 2 + 0.5;
        double fy = (origin[1] - t * VIEW[1]) / h / 2 + 0.5;
        double fz = (origin[2] - t * VIEW[2]) / h / 2 + 0.5;
        double tx;
        double ty;
        switch (face) {
            case 0 -> { tx = 1 - fz; ty = 1 - fy; }
            case 1 -> { tx = fz; ty = 1 - fy; }
            case 2 -> { tx = fx; ty = fz; }
            case 3 -> { tx = fx; ty = 1 - fz; }
            case 4 -> { tx = fx; ty = 1 - fy; }
            default -> { tx = 1 - fx; ty = 1 - fy; }
        }
        int x = layerU + FACE_U[face] + texel(tx);
        int y = FACE_V[face] + texel(ty);
        int argb = skin.argb()[y * 64 + x];
        double alpha = solid ? 1 : (argb >>> 24) / 255.0;
        double weight = alpha * (1 - sum[3]);
        if (weight <= 0) return;
        for (int i = 0; i < 3; i++) sum[i] += weight * Math.min(255, ((argb >> (16 - 8 * i)) & 0xFF) * LIGHT[face] + LIFT[face]);
        sum[3] += weight;
    }

    private static int texel(double v) {
        return Math.max(0, Math.min(7, (int) (v * 8)));
    }

    /** An old 64x32 skin with a hat area with no see-through texel at all has no hat (the game drops it). */
    private static boolean hasHat(PlayerSkins.Skin skin) {
        if (skin.height() == 64) return true;
        for (int y = 0; y < 16; y++) {
            for (int x = 32; x < 64; x++) if ((skin.argb()[y * 64 + x] >>> 24) < 128) return true;
        }
        return false;
    }
}
