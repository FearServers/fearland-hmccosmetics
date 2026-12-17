package com.hibiscusmc.hmccosmetics.fearland.chat;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The Ultra tag glyphs of the pack ({@code ultra}, {@code ultra1}..{@code ultra9}: U+A493..U+A49C), the same ones
 * {@code /vip tags} and the LuckPerms prefix use. A "Cor da tag Ultra" cosmetic picks one with its {@code tag} key.
 */
public final class UltraTags {

    private static final char FIRST = '꒓';
    private static final char LAST = '꒜';

    /** The tag of the group, shown when the cosmetic names none. */
    public static final char DEFAULT = FIRST;

    private UltraTags() {
    }

    public static boolean is(int c) {
        return c >= FIRST && c <= LAST;
    }

    /** The glyph of a {@code tag} value (its pack id, as the server config names it, or the glyph itself), or null. */
    public static @Nullable String glyph(@Nullable String tag) {
        if (tag == null) return null;
        if (tag.length() == 1) return is(tag.charAt(0)) ? tag : null;
        for (char c = FIRST; c <= LAST; c++) {
            if (id(c).equals(tag)) return String.valueOf(c);
        }
        return null;
    }

    /** {@code ultra}, {@code ultra1}..{@code ultra9}. */
    public static @NotNull String id(char glyph) {
        return glyph == FIRST ? "ultra" : "ultra" + (glyph - FIRST);
    }

    /** {@code text} with every Ultra tag replaced by {@code glyph}; unchanged when {@code glyph} is null. */
    public static @NotNull String swap(@NotNull String text, @Nullable String glyph) {
        if (glyph == null) return text;
        StringBuilder out = new StringBuilder(text);
        for (int i = 0; i < out.length(); i++) {
            if (is(out.charAt(i))) out.setCharAt(i, glyph.charAt(0));
        }
        return out.toString();
    }
}
