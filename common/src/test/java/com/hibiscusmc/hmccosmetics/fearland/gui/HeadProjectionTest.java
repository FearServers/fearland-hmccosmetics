package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.PlayerSkins;
import br.fearland.paper.dialog.Sheet;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeadProjectionTest {

    private static final int FRONT = 0xFF0000;
    private static final int LEFT = 0x00FF00;
    private static final int TOP = 0x0000FF;
    private static final int HAT = 0xFFFF00;

    /** A head with one color per visible face; {@code hat} paints the front of the hat layer too. */
    private static PlayerSkins.Skin skin(boolean hat) {
        int[] argb = new int[64 * 64];
        fill(argb, 8, 8, FRONT);
        fill(argb, 16, 8, LEFT);
        fill(argb, 8, 0, TOP);
        if (hat) fill(argb, 40, 8, HAT);
        return new PlayerSkins.Skin(argb, 64, false);
    }

    private static void fill(int[] argb, int x, int y, int rgb) {
        for (int i = 0; i < 8; i++) Arrays.fill(argb, (y + i) * 64 + x, (y + i) * 64 + x + 8, 0xFF000000 | rgb);
    }

    @Test
    void theCubeShowsTheTopTheFrontOnTheLeftAndTheSideOnTheRight() {
        int a = 12;
        int w = HeadProjection.width(a), h = HeadProjection.height(a);
        int[] px = HeadProjection.project(skin(false), a, false);
        assertEquals(w * h, px.length);
        int shadedTop = 0x0000FF; // 1.12 x 255 stays 255
        int shadedLeft = (int) Math.round(255 * 0.70) << 8;
        assertEquals(shadedTop, px[(a / 2) * w + a], "top center");
        assertEquals(FRONT, px[(h * 2 / 3) * w + a / 2], "front");
        assertEquals(shadedLeft, px[(h * 2 / 3) * w + a + a / 2], "side");
        assertEquals(-1, px[0], "outside the cube");
        assertEquals(-1, px[(h - 1) * w], "outside the cube");
    }

    @Test
    void theHatLiesOverTheHeadAndARaisedHatIsBigger() {
        int a = 12;
        int w = HeadProjection.width(a), h = HeadProjection.height(a);
        int[] px = HeadProjection.project(skin(true), a, true);
        assertEquals(HAT, px[(h * 2 / 3) * w + a / 2], "the hat covers the front");
        // the hat's front face is the only hat face painted: the sides still show the head, shrunk inside the hat's box
        assertEquals((int) Math.round(255 * 0.70) << 8, px[(h * 2 / 3) * w + a + a / 2]);
        long bare = Arrays.stream(HeadProjection.project(skin(false), a, true)).filter(c -> c != -1).count();
        long full = Arrays.stream(HeadProjection.project(skin(false), a, false)).filter(c -> c != -1).count();
        assertTrue(bare < full, "under a raised hat the head is smaller");
    }

    @Test
    void anOldSkinAndATransparentOneDoNotFail() {
        int[] px = HeadProjection.project(new PlayerSkins.Skin(new int[64 * 32], 32, false), 4, false);
        assertTrue(Arrays.stream(px).allMatch(c -> c == -1));
    }

    /** The box the drawn squares fill: the rows are 2 px tall runs from x to x + width. */
    private static int[] box(Sheet s) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = 0, maxY = 0;
        for (Sheet.Placed p : s.placed()) {
            minX = Math.min(minX, p.x());
            minY = Math.min(minY, p.y());
            maxX = Math.max(maxX, p.x() + DialogArt.ui().width(p.id()));
            maxY = Math.max(maxY, p.y() + 2);
        }
        return new int[]{minX, minY, maxX, maxY};
    }

    @Test
    void theNeutralHeadOccupiesTheSameBoxAsTheRealOne() {
        DialogArt art = GuiArt.bundled();
        for (boolean big : new boolean[]{true, false}) {
            int[][] boxes = new int[2][];
            int i = 0;
            for (PlayerSkins.Skin skin : new PlayerSkins.Skin[]{null, skin(false)}) {
                Sheet s = Pages.sheet(art);
                if (big) Heads.big(s, 40, 100, skin);
                else Heads.small(s, 40, 100, skin);
                assertEquals(java.util.List.of(), s.problems());
                boxes[i++] = box(s);
            }
            int w = big ? Heads.BIG_W : Heads.SMALL_W, h = big ? Heads.BIG_H : Heads.SMALL_H;
            for (int[] b : boxes) {
                assertTrue(b[0] >= 100 && b[1] >= 40 && b[2] <= 100 + w && b[3] <= 40 + h, Arrays.toString(b));
            }
            // without a raised hat both are the same cube, so the same silhouette
            if (!big) assertEquals(Arrays.toString(boxes[1]), Arrays.toString(boxes[0]));
        }
        assertTrue(Heads.BIG_H <= 72, "fits the showcase");
        assertEquals(18, Heads.SMALL_H, "one list row");
    }
}
