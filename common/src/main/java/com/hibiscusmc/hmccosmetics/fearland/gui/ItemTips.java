package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.TextWidth;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * The tooltip of a cosmetic as the hover of an item ({@code show_item}) with {@code tooltip_style}
 * {@code fearland:cosm_<rarity>}: the frame and background come from the sprites of the resource pack, one pair per
 * rarity. The item itself is never given to anyone.
 */
public final class ItemTips implements Tips {

    private static final TextColor GRAY = TextColor.color(0xAFC3DA);
    private static final TextColor DIM = TextColor.color(0x7F93AE);
    private static final TextColor CASH = TextColor.color(0xFF9A3D);
    private static final int WRAP = 190;

    @Override
    public @NotNull HoverEvent<?> entry(@NotNull CatalogEntry entry, @NotNull OwnState state, @NotNull String symbol) {
        TextColor rarity = TextColor.color(entry.rarity().color());
        List<Component> lore = new ArrayList<>();
        lore.add(line(entry.category().title() + " · " + entry.rarity().title(), rarity));
        lore.add(Component.empty());
        for (String text : TextWidth.wrap(entry.description().isBlank() ? "Sem descrição." : entry.description(), WRAP)) {
            lore.add(line(text, GRAY));
        }
        lore.add(Component.empty());
        lore.add(line("Estado: " + switch (state) {
            case LOCKED -> "Bloqueado";
            case OWNED -> "Adquirido";
            case ACCESS -> "Acesso total";
            case EQUIPPED -> "Equipado";
        }, state == OwnState.LOCKED ? DIM : NamedTextColor.GREEN));
        lore.add(line("Como obter: " + entry.origin().title(), GRAY));
        if (entry.sold()) lore.add(line("Preço: " + symbol + " " + Format.number(entry.price()), CASH));

        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.editMeta(meta -> {
            meta.displayName(line(entry.name(), rarity).decoration(TextDecoration.BOLD, true));
            meta.lore(lore);
            NamespacedKey style = NamespacedKey.fromString("fearland:cosm_" + entry.rarity().id());
            if (style != null) meta.setTooltipStyle(style);
        });
        return stack.asHoverEvent();
    }

    private static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
