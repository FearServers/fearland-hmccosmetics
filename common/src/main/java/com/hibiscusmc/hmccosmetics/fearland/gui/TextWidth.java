package com.hibiscusmc.hmccosmetics.fearland.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;

/**
 * Ported from fearland-vips (br.fearland.vip.paper.ui.TextWidth): no plugin compiles against another, so the
 * drawing helpers of the /vip dialog are copied here. How many pixels text of the game's default font advances, from the font images of the client. Bold adds 1 px
 * per character, the space included.
 */
public final class TextWidth {

    private static final Map<Character, Integer> EXCEPTIONS = new HashMap<>();

    static {
        put("·!',.:;i|", 2);
        put("`lìí", 3);
        put(" \"()*I[]t{}Í", 4);
        put("<>fk", 5);
        put("@~", 7);
    }

    private TextWidth() {}

    private static void put(String chars, int advance) {
        for (char c : chars.toCharArray()) EXCEPTIONS.put(c, advance);
    }

    public static int of(@NotNull String text, boolean bold) {
        int total = 0;
        for (char c : text.toCharArray()) total += EXCEPTIONS.getOrDefault(c, 6) + (bold ? 1 : 0);
        return total;
    }

    public static int of(@NotNull String text) {
        return of(text, false);
    }

    /**
     * The advance in the font twice as big ({@code fearland:vips_grande}): a letter of w px advances 2w + 1, the
     * space 8.
     */
    public static int big(@NotNull String text, boolean bold) {
        int total = 0;
        for (char c : text.toCharArray()) {
            int normal = EXCEPTIONS.getOrDefault(c, 6);
            total += (c == ' ' ? 8 : 2 * normal - 1) + (bold ? 1 : 0);
        }
        return total;
    }

    /** The drawn width: the advance without the gap after the last letter. */
    public static int visible(@NotNull String text, boolean bold) {
        return text.isEmpty() ? 0 : of(text, bold) - 1;
    }

    /** Cut with "..." when it would pass {@code max} pixels. */
    public static @NotNull String fit(@NotNull String text, int max, boolean bold) {
        if (of(text, bold) <= max) return text;
        String cut = text;
        while (!cut.isEmpty() && of(cut + "...", bold) > max) cut = cut.substring(0, cut.length() - 1);
        return cut.stripTrailing() + "...";
    }

    /**
     * Word wrap to at most {@code maxLines} lines of {@code max} pixels: a name is shown whole on two lines instead of
     * cut on one. What does not fit ends the last line with "...".
     */
    public static @NotNull List<String> lines(@NotNull String text, int max, boolean bold, int maxLines) {
        List<String> out = new ArrayList<>();
        String[] words = text.trim().split("\\s+");
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String next = line.isEmpty() ? words[i] : line + " " + words[i];
            if (of(next, bold) <= max) {
                line.setLength(0);
                line.append(next);
                continue;
            }
            // the last line, or a word wider than a line: what remains is cut on this line
            boolean last = line.isEmpty() || out.size() == maxLines - 1 || of(words[i], bold) > max;
            if (last) {
                StringBuilder rest = new StringBuilder(line.isEmpty() || out.size() == maxLines - 1 ? next : words[i]);
                if (!(line.isEmpty() || out.size() == maxLines - 1)) out.add(line.toString());
                for (int j = i + 1; j < words.length; j++) rest.append(' ').append(words[j]);
                out.add(fit(rest.toString(), max, bold));
                return out;
            }
            out.add(line.toString());
            line.setLength(0);
            line.append(words[i]);
        }
        if (!line.isEmpty()) out.add(line.toString());
        return out;
    }

    /** Word wrap to lines of at most {@code max} pixels. */
    public static @NotNull List<String> wrap(@NotNull String text, int max) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (of(next) <= max || line.isEmpty()) {
                line.setLength(0);
                line.append(fit(next, max, false));
            } else {
                lines.add(line.toString());
                line.setLength(0);
                line.append(fit(word, max, false));
            }
        }
        if (!line.isEmpty()) lines.add(line.toString());
        return lines;
    }
}
