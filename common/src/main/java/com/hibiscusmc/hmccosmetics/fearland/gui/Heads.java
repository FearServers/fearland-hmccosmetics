package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.PlayerSkins;
import br.fearland.paper.dialog.Sheet;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The isometric heads of the dialog ({@link HeadProjection} drawn with {@link HeadFont}), one cell per GUI pixel. A skin
 * that is not there (still loading, or a player without one) draws the neutral one in exactly the same box, so nothing
 * moves when the real head arrives. A head is one component per 9-px line it crosses (the client draws line by line,
 * so a later line's panel would cover anything hanging from an earlier one), kept per texture.
 */
final class Heads {

    /** Screen half-widths of the outer cube, px: the podium (head 3 px per texel inside the hat) and the list. */
    private static final int BIG = 27;
    private static final int SMALL = 8;

    static final int BIG_W = 2 * BIG;
    static final int BIG_H = 60;
    static final int SMALL_W = 2 * SMALL;
    static final int SMALL_H = 18;

    static final int MAX_CACHED = 256;

    static final PlayerSkins.Skin NEUTRAL = neutral();

    /** The skin is compared by identity: the loader hands out one decoded skin per texture. */
    private record Drawn(PlayerSkins.Skin skin, boolean big, int dx, int dy) {}

    private static final Map<Drawn, List<Component>> CACHE = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Drawn, List<Component>> eldest) {
            return size() > MAX_CACHED;
        }
    };

    private Heads() {}

    /** A podium head with its top left at ({@code x}, {@code y}): {@value #BIG_W} x {@value #BIG_H} px. */
    static void big(@NotNull Sheet s, int y, int x, PlayerSkins.@Nullable Skin skin) {
        place(s, y, x, skin, true);
    }

    /** A list head with its top left at ({@code x}, {@code y}): {@value #SMALL_W} x {@value #SMALL_H} px. */
    static void small(@NotNull Sheet s, int y, int x, PlayerSkins.@Nullable Skin skin) {
        place(s, y, x, skin, false);
    }

    /**
     * Each line's slice is declared like the game's own head object: it moves the cursor {@link Sheet#HEAD_ADVANCE} px,
     * whatever it draws to the right. List rows are 18 px, so two list heads meet on one line: every other one is placed
     * one advance to the right and draws back by as much, and the two pieces never start at the same place.
     */
    private static void place(Sheet s, int y, int x, PlayerSkins.@Nullable Skin skin, boolean big) {
        int lead = big ? 0 : (Math.floorDiv(y, SMALL_H) & 1) * Sheet.HEAD_ADVANCE;
        List<Component> lines = lines(skin == null ? NEUTRAL : skin, big, -lead, Math.floorMod(y, 9));
        for (int i = 0; i < lines.size(); i++) s.component(Math.floorDiv(y, 9) + i, x + lead, Sheet.HEAD_ADVANCE, lines.get(i));
    }

    /**
     * The head's slices, top line first, when its left edge is {@code dx} px from the piece and its top {@code dy} px
     * below the top of the first line.
     */
    static @NotNull List<Component> lines(PlayerSkins.@NotNull Skin skin, boolean big, int dx, int dy) {
        synchronized (CACHE) {
            return CACHE.computeIfAbsent(new Drawn(skin, big, dx, dy), key -> {
                int a = big ? BIG : SMALL;
                int cols = HeadProjection.width(a);
                int rows = HeadProjection.height(a);
                int[] rgb = HeadProjection.project(skin, a, big);
                List<Component> lines = new ArrayList<>();
                for (int row = 0, at = dy; row < rows; at = 0) {
                    int take = Math.min(rows - row, HeadFont.ROWS - at);
                    lines.add(HeadFont.picture(Arrays.copyOfRange(rgb, row * cols, (row + take) * cols), cols, take, dx, at,
                            Sheet.HEAD_ADVANCE));
                    row += take;
                }
                return List.copyOf(lines);
            });
        }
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
