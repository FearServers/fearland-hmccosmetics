package com.hibiscusmc.hmccosmetics.fearland.chat;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * The Ultra tag glyphs of the pack ({@code ultra}, {@code ultra1}..{@code ultra9}: U+A493..U+A49C), the same ones
 * {@code /vip tags} and the LuckPerms prefix use. A "Cor da tag Ultra" cosmetic picks one with its {@code tag} key.
 */
public final class UltraTags {

    private static final char FIRST = '꒓';
    private static final char LAST = '꒜';

    /** The tag of the group, shown when the cosmetic names none. */
    public static final char DEFAULT = FIRST;

    /** The name gradient of each Ultra tag, taken from the tag palette (nexo/source/rank_tags/generate.py). */
    private static final Map<String, String> SUFFIX_STYLES = Map.of(
        "ultra", "<gradient:#F06CEE:#FFD0FC:#C81AC6>",
        "ultra1", "<gradient:#33D6DC:#6FC9EE:#0F7AA0>",
        "ultra2", "<gradient:#FFC06A:#F58A1F:#F5492A>",
        "ultra3", "<gradient:#F4F5FB:#C9CCD8:#F4F5FB>",
        "ultra4", "<gradient:#C58CF0:#9ED8EE:#6FC9EE>",
        "ultra5", "<gradient:#C395F2:#8448C2:#C395F2>",
        "ultra6", "<gradient:#F75896:#C8105F:#F75896>",
        "ultra7", "<gradient:#52E3B9:#12A487:#52E3B9>",
        "ultra8", "<gradient:#FFD86E:#EB980C:#FFD86E>",
        "ultra9", "<gradient:#B58CFF:#5D4F8C:#B58CFF>"
    );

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

    /** The name gradient of the Ultra tag glyph, or null when it is not an Ultra glyph. */
    public static @Nullable String suffix(char glyph) {
        return SUFFIX_STYLES.get(id(glyph));
    }

    /** {@code glyph} when {@code prefix} shows an Ultra tag it can take the place of; null under a rank tag above Ultra. */
    public static @Nullable String over(@NotNull String prefix, @Nullable String glyph) {
        return prefix.chars().anyMatch(UltraTags::is) ? glyph : null;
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
