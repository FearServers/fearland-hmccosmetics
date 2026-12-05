package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.NotNull;

/** The hover tooltips of the GUI. The real one shows an item with the rarity's tooltip style; tests use plain text. */
public interface Tips {

    /** The tooltip of a cosmetic: name, category, rarity, description, state, how to obtain, price. */
    @NotNull HoverEvent<?> entry(@NotNull CatalogEntry entry, @NotNull OwnState state, @NotNull String symbol);

    default @NotNull HoverEvent<?> text(@NotNull String text) {
        return HoverEvent.showText(Component.text(text, NamedTextColor.WHITE));
    }

    /** Plain text only, for tests and for a server where the item tooltip is not wanted. */
    Tips PLAIN = (entry, state, symbol) -> HoverEvent.showText(Component.text(entry.name() + " - " + entry.rarity().title()));
}
