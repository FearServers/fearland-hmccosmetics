package com.hibiscusmc.hmccosmetics.fearland.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.NotNull;

/** The hover tooltips of the GUI. The real one of a cosmetic is drawn ({@link ItemTips}); tests use plain text. */
public interface Tips {

    /** The tooltip of a cosmetic card; {@code selected} when it is the one already shown large (no instruction). */
    @NotNull HoverEvent<?> entry(@NotNull Snapshot.Card card, @NotNull Snapshot snap, boolean selected);

    default @NotNull HoverEvent<?> text(@NotNull String text) {
        return HoverEvent.showText(Component.text(text, NamedTextColor.WHITE));
    }

    /**
     * A tooltip in the Fear pattern ({@code minecraft-text-design}): the first line is the title, the last one is the
     * action (green), what is between is the short description and the information.
     */
    static @NotNull Component layout(@NotNull String[] lines) {
        Component out = Component.empty();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) out = out.appendNewline();
            net.kyori.adventure.text.format.TextColor color = i == 0 ? net.kyori.adventure.text.format.TextColor.color(0xFFD23D)
                    : i == lines.length - 1 && lines.length > 1 ? net.kyori.adventure.text.format.TextColor.color(0x6EE07A)
                    : net.kyori.adventure.text.format.TextColor.color(0xAFC3DA);
            Component line = Component.text(lines[i], color).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false);
            out = out.append(i == 0 ? line.decoration(net.kyori.adventure.text.format.TextDecoration.BOLD, true) : line);
        }
        return out;
    }

    /** {@link #layout} of a text with its lines separated by newlines, as a hover. */
    static @NotNull HoverEvent<Component> layoutHover(@NotNull String text) {
        return HoverEvent.showText(layout(text.split("\n")));
    }

    /** Plain text only, for tests and for a server where the item tooltip is not wanted. */
    Tips PLAIN = (card, snap, selected) -> HoverEvent.showText(Component.text(card.entry().name() + " - " + card.entry().rarity().title()));
}
