package com.hibiscusmc.hmccosmetics.fearland.chat;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Pattern;

/**
 * The opening MiniMessage tag of a chat color ({@code color:} of a CHAT_COLOR or ULTRA_TAG cosmetic), e.g.
 * {@code <#71C7FF>} or {@code <gradient:#ff5577:#ffaa00>}. The value is later spliced into the chat format, so only
 * a plain color, a named color or a gradient/rainbow is accepted: no click, hover, insertion or any other tag.
 */
public final class ChatTags {

    private static final Pattern TAG = Pattern.compile(
        "<(?:#[0-9a-fA-F]{6}"
            + "|[a-z_]{3,16}"
            + "|(?:gradient|transition):(?:!?(?:#[0-9a-fA-F]{6}|[a-z_]{3,16}))(?::(?:!?(?:#[0-9a-fA-F]{6}|[a-z_]{3,16}|-?[0-9]+(?:\\.[0-9]+)?))){0,6}"
            + "|rainbow(?::!?-?[0-9]{1,3})?)>");

    private static final java.util.Set<String> NOT_COLORS = java.util.Set.of(
        "bold", "italic", "underlined", "strikethrough", "obfuscated", "reset", "newline", "br", "click", "hover", "insert",
        "key", "lang", "font", "selector", "score", "nbt", "sprite", "head", "keybind", "translate", "tr", "lang_or",
        "b", "i", "u", "st", "obf", "em", "color", "colour", "c", "shadow", "pride", "transition", "gradient", "rainbow");

    private ChatTags() {
    }

    /** The accepted tag, trimmed, or an empty string when {@code raw} is absent or not a plain color tag. */
    public static @NotNull String open(@Nullable String raw) {
        if (raw == null) return "";
        String tag = raw.trim();
        if (!TAG.matcher(tag).matches()) return "";
        String body = tag.substring(1, tag.length() - 1);
        if (!body.startsWith("#") && !body.startsWith("gradient:") && !body.startsWith("transition:") && !body.startsWith("rainbow")
            && NOT_COLORS.contains(body)) return "";
        return tag;
    }

}
