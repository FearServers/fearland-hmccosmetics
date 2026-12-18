package com.hibiscusmc.hmccosmetics.fearland.chat;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * The rank tag variants of "Tags": the base glyph of a rank ({@code <rank>base} in the pack, U+A49F..U+A4B1, the
 * Obsidiana pill the text shader recognises) drawn in the exact color of a GLSL effect, which paints the whole pill.
 * A cosmetic names one with {@code rank: <id>} and {@code tint: "#RRGGBB"} (not {@code effect}, which is the particle effect key).
 *
 * <p>Who may wear one: the ranks are in ladders (staff and VIP by default, {@code tag-ladders} in fearland.yml), highest
 * first. A player may wear the tags of the highest rank they hold in a ladder and of every rank below it in that ladder,
 * never one above. A rank without a group (the generic {@code staff} tag) comes with any rank above it.
 */
public final class RankTags {

    /** One rank tag: its id, the base glyph and the LuckPerms group that grants it (null: none of its own). */
    public record Rank(@NotNull String id, char base, @Nullable String group, @NotNull String label) {}

    private static final Map<String, Rank> RANKS = new LinkedHashMap<>();
    private static final Map<String, String> SUFFIX_STYLES = new LinkedHashMap<>();
    private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Pattern LEADING_COLOR = Pattern.compile(
        "^(?:<gradient(?::[^>]*)?>|<transition(?::[^>]*)?>|<rainbow(?::[^>]*)?>|<#[0-9a-fA-F]{6}>|<[a-z_]{3,16}>)");
    private static final Pattern TRAILING_COLOR = Pattern.compile("</(?:gradient|transition|rainbow)>$");

    static {
        add("dev", '\uA4A0', "dev", "DEV");
        add("gerente", '\uA4A1', "gerente", "GERENTE");
        add("admin", '\uA4A2', "admin", "ADMIN");
        add("coord", '\uA4A3', "coord", "COORD");
        add("mod", '\uA4A4', "mod", "MOD");
        add("suporte", '\uA4A5', "suporte", "SUPORTE");
        add("staff", '\uA4A6', null, "STAFF");
        add("promotor", '\uA4AE', "pro", "PROMOTOR");
        add("ultra", '\uA49F', "ultra", "ULTRA");
        add("elite", '\uA4B1', "elite", "ELITE");
        add("mvp", '\uA4B0', "mvp", "MVP");
        add("vip", '\uA4AF', "vip", "VIP");
    }

    static {
        // the name (suffix) takes the colour of the equipped tag effect, like the tag itself
        SUFFIX_STYLES.put("#54406C", "<gradient:#FFF0B3:#E8A33D:#FFF0B3>"); // Cookie
        SUFFIX_STYLES.put("#58448C", "<gradient:#E0C8FF:#9D7BFF:#6C5CE7>"); // Galáxia
        SUFFIX_STYLES.put("#5844A0", "<gradient:#FF7AD9:#FFD166:#7FE7F2:#9D7BFF>"); // Arco-íris
        SUFFIX_STYLES.put("#584080", "<gradient:#FFE08A:#FF7A2E:#FF3B1F>"); // Chamas
        SUFFIX_STYLES.put("#584088", "<gradient:#FFFFFF:#8FD8FF:#5FB8FF>"); // Gelo
        SUFFIX_STYLES.put("#544040", "<gradient:#D8CCFF:#8A6BFF:#4A3A8F>"); // Obsidiana
        SUFFIX_STYLES.put("#584040", "<gradient:#FFF3B0:#FFD54A:#E8A317>"); // Ouro
        SUFFIX_STYLES.put("#584070", "<gradient:#E8FFFF:#7FE7F2:#4CC9F0>"); // Diamante
        SUFFIX_STYLES.put("#584060", "<gradient:#FFC2D1:#FF4D6D:#D90429>"); // Rubi
        SUFFIX_STYLES.put("#584064", "<gradient:#C7FFE0:#3DDC84:#12A150>"); // Esmeralda
        SUFFIX_STYLES.put("#584068", "<gradient:#C2D8FF:#5B8CFF:#2F5FE0>"); // Safira
        SUFFIX_STYLES.put("#584044", "<gradient:#FFFFFF:#D9DEE7:#A8B0BD>"); // Prata
    }

    /** The default ladders, highest rank first. */
    public static final List<List<String>> DEFAULT_LADDERS = List.of(
        List.of("dev", "gerente", "admin", "coord", "mod", "suporte", "staff", "promotor"),
        List.of("ultra", "elite", "mvp", "vip"));

    private RankTags() {
    }

    private static void add(String id, char base, @Nullable String group, String label) {
        RANKS.put(id, new Rank(id, base, group, label));
    }

    public static @Nullable Rank rank(@Nullable String id) {
        return id == null ? null : RANKS.get(id.toLowerCase(Locale.ROOT));
    }

    /** The rank of a tag variant cosmetic ({@code rank:} in its YAML), or null for any other cosmetic. */
    public static @Nullable Rank rankOf(@NotNull String cosmeticId) {
        com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic cosmetic = com.hibiscusmc.hmccosmetics.cosmetic.Cosmetics.getCosmetic(cosmeticId);
        return cosmetic instanceof com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic fc ? rank(fc.node("rank").getString()) : null;
    }

    /** The rank whose base glyph is {@code c}, or null. */
    public static @Nullable Rank ofBase(int c) {
        for (Rank rank : RANKS.values()) if (rank.base() == c) return rank;
        return null;
    }

    /** The effect color, when {@code raw} is exactly {@code #RRGGBB}; else null. */
    public static @Nullable String effect(@Nullable String raw) {
        if (raw == null) return null;
        String hex = raw.trim();
        return HEX.matcher(hex).matches() ? hex.toUpperCase(Locale.ROOT) : null;
    }

    /**
     * True for a rank tag glyph of the pack that a variant takes the place of: the role tags, Promotor, the Ultra
     * variants and {@code :staff:} (U+A48A..U+A49E), Horn (U+A437) and the base glyphs. The chat channel icons that
     * sit between the base glyphs (U+A4A7..U+A4AD) are not tags.
     */
    public static boolean isTag(int c) {
        return (c >= 0xA48A && c <= 0xA49E) || c == 0xA437 || ofBase(c) != null;
    }

    /** The ranks {@code hasGroup} (a group name, e.g. {@code mod}) lets the player wear, in ladder order. */
    public static @NotNull Set<String> allowed(@NotNull Predicate<String> hasGroup, @NotNull List<List<String>> ladders) {
        Set<String> out = new LinkedHashSet<>();
        for (List<String> ladder : ladders) {
            boolean reached = false;
            for (String id : ladder) {
                Rank rank = rank(id);
                if (rank == null) continue;
                if (!reached && rank.group() != null && hasGroup.test(rank.group())) reached = true;
                if (reached) out.add(rank.id());
            }
        }
        return out;
    }

    /**
     * {@code prefix} (MiniMessage, e.g. {@code %luckperms_prefix%}) with every rank tag glyph replaced by the base
     * glyph of {@code rank} in {@code effect}; the tag goes first when the prefix has none.
     */
    public static @NotNull String render(@NotNull String prefix, @NotNull Rank rank, @NotNull String effect) {
        String tag = "<" + effect + ">" + rank.base() + "</" + effect + ">";
        StringBuilder out = new StringBuilder();
        boolean found = false;
        for (int i = 0; i < prefix.length(); i++) {
            char c = prefix.charAt(i);
            if (isTag(c)) {
                out.append(tag);
                found = true;
            } else {
                out.append(c);
            }
        }
        return found ? out.toString() : tag + prefix;
    }

    /** The suffix gradient that matches the tag effect colour, or null when there is no known style. */
    public static @Nullable String suffix(@Nullable String effect) {
        if (effect == null) return null;
        return SUFFIX_STYLES.get(effect.toUpperCase(Locale.ROOT));
    }

    /**
     * {@code suffix} (the LuckPerms suffix, e.g. {@code <gradient:#…>%player_name%</gradient>}) wrapped in the tag
     * colour {@code style}. The old colour wrapper is replaced, the name is filled once. Null style leaves it as is.
     */
    public static @NotNull String recolorSuffix(@NotNull String suffix, @Nullable String style, @NotNull String name) {
        if (style == null) return suffix;
        String inner = suffix.strip();
        inner = LEADING_COLOR.matcher(inner).replaceFirst("");
        inner = TRAILING_COLOR.matcher(inner).replaceFirst("");
        if (inner.isEmpty()) inner = name;
        inner = inner.replace("%player_name%", name);
        return style + inner + "</gradient>";
    }
}
