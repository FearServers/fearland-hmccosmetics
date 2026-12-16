package com.hibiscusmc.hmccosmetics.fearland.gui;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The pack font {@code fearland:cosmetics_head}: white runs 1 px tall and 1 to 32 px wide, one glyph per row 0..8
 * below the top of a line, and its own spaces. A picture of any colors becomes one component of the line, with one
 * child per color: the cursor moves back and forth inside it, so a color is written once however often it repeats.
 */
final class HeadFont {

    static final Key FONT = Key.key("fearland", "cosmetics_head");
    /** Rows a glyph can sit at below the top of its line: one line of the dialog, so no later line can cover it. */
    static final int ROWS = 9;
    static final int[] WIDTHS = {1, 2, 4, 8, 16, 32};

    private HeadFont() {}

    static char glyph(int row, int width) {
        return (char) (0xE000 + row * 8 + width);
    }

    /** Appends the characters that move the cursor {@code px} pixels. */
    private static void move(StringBuilder out, int px) {
        int base = px < 0 ? 0xF810 : 0xF800;
        int left = Math.abs(px);
        for (; left >= 512; left -= 256) out.append((char) (base + 8));
        for (int bit = 8; bit >= 0; bit--) if ((left & (1 << bit)) != 0) out.append((char) (base + bit));
    }

    /**
     * The picture {@code rgb} ({@code cols x rows}, -1 = nothing), its left edge {@code dx} px from where the component
     * starts and its top {@code dy} px below the top of the line; the cursor ends {@code advance} px after the start.
     */
    static @NotNull Component picture(int @NotNull [] rgb, int cols, int rows, int dx, int dy, int advance) {
        Map<Integer, List<int[]>> colors = new LinkedHashMap<>();
        for (int row = 0; row < rows; row++) {
            int col = 0;
            while (col < cols) {
                int color = rgb[row * cols + col];
                int end = col + 1;
                while (end < cols && rgb[row * cols + end] == color) end++;
                if (color != -1) colors.computeIfAbsent(color, c -> new ArrayList<>()).add(new int[]{row, col, end - col});
                col = end;
            }
        }
        TextComponent.Builder picture = Component.text().font(FONT).shadowColor(ShadowColor.none());
        int cursor = 0;
        for (var color : colors.entrySet()) {
            StringBuilder text = new StringBuilder();
            for (int[] run : color.getValue()) {
                int x = dx + run[1];
                for (int left = run[2], i = WIDTHS.length - 1; left > 0; ) {
                    if (WIDTHS[i] > left) {
                        i--;
                        continue;
                    }
                    move(text, x - cursor);
                    text.append(glyph(run[0] + dy, i));
                    cursor = x + WIDTHS[i] + 1; // a glyph advances its width and the 1-px gap
                    x += WIDTHS[i];
                    left -= WIDTHS[i];
                }
            }
            picture.append(Component.text(text.toString(), TextColor.color(color.getKey())));
        }
        StringBuilder end = new StringBuilder();
        move(end, advance - cursor);
        picture.append(Component.text(end.toString()));
        return picture.build();
    }
}
