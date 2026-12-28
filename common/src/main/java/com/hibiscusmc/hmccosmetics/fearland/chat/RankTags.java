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
 * never one above. A rank without a group (the generic {@code staff} tag) comes with any rank above it. ELITE, MVP and
 * VIP variants are never wearable, whatever the ladders say.
 */
public final class RankTags {

    /** One rank tag: its id, the base glyph and the LuckPerms group that grants it (null: none of its own). */
    public record Rank(@NotNull String id, char base, @Nullable String group, @NotNull String label) {}

    private static final Map<String, Rank> RANKS = new LinkedHashMap<>();
    /** The GLSL tag effects of the pack; the tag, the name and the message are all drawn in the effect color. */
    private static final Set<String> EFFECTS = Set.of(
        "#54406C", // Cookie
        "#544070", // Matrix
        "#58448C", // Galáxia
        "#5844A0", // Arco-íris
        "#584080", // Chamas
        "#584088", // Gelo
        "#544040", // Obsidiana
        "#584040", // Ouro
        "#584070", // Diamante
        "#584060", // Rubi
        "#584064", // Esmeralda
        "#584068", // Safira
        "#584044"); // Prata
    /** The store ranks below Ultra keep their normal tag: no effect variant of theirs can be worn. */
    /** The only group that may wear the variants of every rank. */
    private static final String ANY_RANK_GROUP = "dev";
    private static final Set<String> NOT_WEARABLE = Set.of("elite", "mvp", "vip");
    private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");
    /** Every way a name can already be coloured: MiniMessage color tags and legacy {@code &f} / {@code §x} codes. */
    private static final Pattern COLOR = Pattern.compile(
        "</?(?:gradient|transition|rainbow|colou?r|c|black|dark_blue|dark_green|dark_aqua|dark_red|dark_purple|gold"
            + "|gr[ae]y|dark_gr[ae]y|blue|green|aqua|red|light_purple|yellow|white|#[0-9a-fA-F]{6})(?::[^<>]*)?>"
            + "|(?i:[&§]#[0-9a-f]{6}|[&§][0-9a-fk-orx])");

    static {
        add("dev", '\uA4A0', "dev", "DEV");
        add("gerente", '\uA4A1', "gerente", "GERENTE");
        add("admin", '\uA4A2', "admin", "ADMIN");
        add("coord", '\uA4A3', "coord", "COORD");
        add("mod", '\uA4A4', "mod", "MOD");
        add("suporte", '\uA4A5', "ajudante", "SUPORTE");
        add("staff", '\uA4A6', null, "STAFF");
        add("promotor", '\uA4AE', "promotor", "PROMOTOR");
        add("ultra", '\uA49F', "ultra", "ULTRA");
        add("elite", '\uA4B1', "elite", "ELITE");
        add("mvp", '\uA4B0', "mvp", "MVP");
        add("vip", '\uA4AF', "vip", "VIP");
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

    /** Whether the cosmetic is a tag variant nobody may wear (ELITE, MVP and VIP): refused even to admin commands. */
    public static boolean unwearable(@Nullable Rank rank) {
        return rank != null && NOT_WEARABLE.contains(rank.id());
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

    /**
     * The ranks whose effect variants {@code hasGroup} (a group name, e.g. {@code mod}) lets the player wear: only the
     * player's own rank, the highest one held in each ladder. DEV wears any rank's. ELITE, MVP and VIP: nobody.
     */
    public static @NotNull Set<String> allowed(@NotNull Predicate<String> hasGroup, @NotNull List<List<String>> ladders) {
        boolean any = hasGroup.test(ANY_RANK_GROUP);
        Set<String> out = new LinkedHashSet<>();
        for (List<String> ladder : ladders) {
            for (String id : ladder) {
                Rank rank = rank(id);
                if (rank == null) continue;
                boolean own = rank.group() != null && hasGroup.test(rank.group());
                if ((any || own) && !NOT_WEARABLE.contains(rank.id())) out.add(rank.id());
                if (own && !any) break; // LuckPerms also reports inherited groups: only the highest is theirs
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

    /** The opening tag that draws the name with the tag effect, or null when it is not one of the effects. */
    public static @Nullable String suffix(@Nullable String effect) {
        if (effect == null) return null;
        String hex = effect.toUpperCase(Locale.ROOT);
        return EFFECTS.contains(hex) ? "<" + hex + ">" : null;
    }

    /**
     * {@code suffix} (the LuckPerms suffix, e.g. {@code <gradient:#…>%player_name%</gradient>}) in the tag colour
     * {@code style} (a gradient or an effect color): every color it had is removed, so none can win over the tag's,
     * and the name is filled once. Null style leaves it as is.
     */
    public static @NotNull String recolorSuffix(@NotNull String suffix, @Nullable String style, @NotNull String name) {
        if (style == null) return suffix;
        String inner = COLOR.matcher(suffix).replaceAll("").strip();
        if (inner.isEmpty()) inner = name;
        String close = style.startsWith("<gradient") ? "</gradient>" : "</" + style.substring(1);
        return style + inner.replace("%player_name%", name) + close;
    }
}
