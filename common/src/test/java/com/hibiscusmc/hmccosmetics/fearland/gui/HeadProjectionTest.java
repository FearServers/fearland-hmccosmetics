package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.PlayerSkins;
import br.fearland.paper.dialog.Sheet;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeadProjectionTest {

    private static final int FRONT = 0x646464;
    private static final int SIDE = 0x00C800;
    private static final int TOP = 0x0000C8;
    private static final int HAT = 0xC8C800;
    private static final int BACK = 0xC80000;

    /** The colors as lit: front 0.92 + 20, the player's left side 0.72 + 8, top 1.0 + 34, inner back face 0.56. */
    private static final int LIT_FRONT = 0x707070;
    private static final int LIT_SIDE = 0x089808;
    private static final int LIT_TOP = 0x2222EA;

    private static PlayerSkins.Skin skin(int[] argb) {
        return new PlayerSkins.Skin(argb, 64, false);
    }

    private static int[] head() {
        int[] argb = new int[64 * 64];
        fill(argb, 8, 8, FRONT);
        fill(argb, 16, 8, SIDE);
        fill(argb, 8, 0, TOP);
        return argb;
    }

    private static void fill(int[] argb, int x, int y, int rgb) {
        for (int i = 0; i < 8; i++) Arrays.fill(argb, (y + i) * 64 + x, (y + i) * 64 + x + 8, 0xFF000000 | rgb);
    }

    @Test
    void theCubeShowsTheTopTheFrontOnTheLeftAndTheSideOnTheRight() {
        int a = 27;
        int w = HeadProjection.width(a), h = HeadProjection.height(a);
        assertEquals(Heads.BIG_W, w);
        assertEquals(Heads.BIG_H, h);
        int[] px = HeadProjection.project(skin(head()), a, false);
        assertEquals(LIT_TOP, px[(h / 5) * w + w / 2], "top");
        assertEquals(LIT_FRONT, px[(h * 3 / 5) * w + w / 4], "front");
        assertEquals(LIT_SIDE, px[(h * 3 / 5) * w + 3 * w / 4], "side");
        assertEquals(-1, px[0], "outside the cube");
        assertEquals(-1, px[(h - 1) * w], "outside the cube");
    }

    @Test
    void theHatIsACubeAroundTheHeadAndItsFarInsideShowsPastTheHead() {
        int a = 27;
        int w = HeadProjection.width(a), h = HeadProjection.height(a);
        int[] hatted = head();
        fill(hatted, 40, 8, HAT);
        int[] px = HeadProjection.project(skin(hatted), a, true);
        assertEquals(0xCCCC14, px[(h * 3 / 5) * w + w / 4], "the hat's front covers the head");
        assertEquals(LIT_SIDE, px[(h * 3 / 5) * w + 3 * w / 4], "a see-through side of the hat shows the head");

        // only the hat's back face painted: seen through the see-through front, beside the smaller head
        int[] back = head();
        fill(back, 56, 8, BACK);
        int[] inside = HeadProjection.project(skin(back), a, true);
        int litBack = (int) Math.round(200 * 0.56) << 16;
        long seen = Arrays.stream(inside).filter(c -> c == litBack).count();
        assertTrue(seen > 0, "the far inside of the hat shows past the head");
        assertTrue(Arrays.stream(HeadProjection.project(skin(head()), a, true)).filter(c -> c != -1).count()
                < Arrays.stream(inside).filter(c -> c != -1).count());
    }

    @Test
    void anOldSkinDropsASolidHatAndATransparentOneDrawsNothing() {
        int[] solid = new int[64 * 32];
        Arrays.fill(solid, 0xFF000000 | FRONT);
        int[] px = HeadProjection.project(new PlayerSkins.Skin(solid, 32, false), 27, true);
        // no raised hat: the silhouette is the head's, narrower than the box
        assertEquals(-1, px[(Heads.BIG_H / 2) * Heads.BIG_W]);
        int[] empty = HeadProjection.project(skin(new int[64 * 64]), 8, false);
        // the head layer ignores alpha, as in the game: it draws black, the hat area draws nothing
        assertTrue(Arrays.stream(empty).anyMatch(c -> c != -1));
    }

    @Test
    void theNeutralHeadOccupiesTheSameBoxAsTheRealOne() {
        for (boolean big : new boolean[]{true, false}) {
            int a = big ? 27 : 8;
            assertEquals(big ? Heads.BIG_H : Heads.SMALL_H, HeadProjection.height(a));
            assertEquals(big ? Heads.BIG_W : Heads.SMALL_W, HeadProjection.width(a));
            Sheet s = Pages.sheet(GuiArt.bundled());
            Heads.big(s, 55, 6, null);
            Heads.small(s, 139, 68, null);
            assertEquals(java.util.List.of(), s.problems());
        }
        assertTrue(Heads.BIG_H <= 72, "fits the showcase");
        assertEquals(18, Heads.SMALL_H, "one list row");
    }

    @Test
    void theComponentIsKeptPerTextureAndTheCacheHasALimit() {
        PlayerSkins.Skin skin = skin(head());
        List<Component> first = Heads.lines(skin, true, 0, 1);
        assertEquals(7, first.size(), "1 + 60 px cross 7 lines of 9");
        assertSame(first, Heads.lines(skin, true, 0, 1));
        assertNotSame(first, Heads.lines(skin, true, 0, 2));
        for (int i = 0; i < Heads.MAX_CACHED; i++) Heads.lines(skin(head()), false, 0, 0);
        assertNotSame(first, Heads.lines(skin, true, 0, 1));
    }
}
