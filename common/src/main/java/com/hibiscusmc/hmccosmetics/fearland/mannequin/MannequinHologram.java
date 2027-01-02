package com.hibiscusmc.hmccosmetics.fearland.mannequin;

import br.fearland.holograms.definition.HologramDefinition;
import br.fearland.holograms.definition.HologramId;
import br.fearland.holograms.definition.HologramPosition;
import br.fearland.holograms.element.Billboard;
import br.fearland.holograms.element.ElementTransform;
import br.fearland.holograms.element.HologramEffect;
import br.fearland.holograms.element.HologramElement;
import br.fearland.holograms.element.impl.TextElement;
import br.fearland.holograms.interaction.HologramAction;
import br.fearland.holograms.interaction.InteractionBounds;
import br.fearland.holograms.leaderboard.layout.MinecraftFont;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.jetbrains.annotations.NotNull;

/** The two holograms of a mannequin: for who can buy and for who already has the piece. */
final class MannequinHologram {

    /** Blocks from the floor to the base the heights below are measured from. */
    static final double BASE = 2.5;
    private static final double MAX_WIDTH = 3.4;
    private static final float HOVER = 1.12f;

    private MannequinHologram() {}

    /** {@code cash}: the Cash icon as MiniMessage. */
    static @NotNull HologramDefinition build(@NotNull HologramId id, @NotNull String world, @NotNull MannequinConfig.Slot slot,
                                             @NotNull CatalogEntry entry, boolean owned, @NotNull String cash,
                                             @NotNull String price, @NotNull String command) {
        List<HologramElement> lines = new ArrayList<>();
        lines.add(line(entry.rarity().tag(), 0.75f, 2.02, slot.yaw(), List.of()));
        String name = "<b><color:" + entry.rarity().color() + ">" + MiniMessage.miniMessage().escapeTags(entry.name());
        lines.add(line(name, nameScale(entry.name()), 1.71, slot.yaw(), List.of()));
        if (owned) {
            lines.add(line("<b><#10fc46>É seu", 2.0f, 1.14, slot.yaw(), List.of(HologramEffect.hoverScale(HOVER))));
        } else {
            // the icon's font must not reach the digits: they would draw as boxes
            lines.add(line(cash + "<font:minecraft:default> <b><#fed44f>" + price, 2.5f, 1.12, slot.yaw(), List.of(HologramEffect.hoverScale(HOVER))));
            lines.add(line("<#cbd1d7>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴄᴏᴍᴘʀᴀʀ", 0.85f, 0.55, slot.yaw(),
                List.of(HologramEffect.hoverScale(HOVER), HologramEffect.hoverColor("#ffffff"))));
        }
        // the hitbox covers the text and the doll, from the floor
        return new HologramDefinition(id, new HologramPosition(world, slot.x(), slot.y() + BASE, slot.z()), lines,
            List.of(HologramAction.playerCommand(command)), InteractionBounds.of(2.4f, 4.8f, (float) -BASE));
    }

    /** 1.15, or less so a long name stays within {@value #MAX_WIDTH} blocks (a text pixel is 1/40 of a block). */
    static float nameScale(@NotNull String name) {
        int pixels = MinecraftFont.width(name) + name.length(); // bold adds one per character
        return (float) Math.min(1.15, MAX_WIDTH * 40 / Math.max(1, pixels));
    }

    /** {@code centre}: blocks over the base; a text display stands on its bottom, 1/8 of its scale lower. */
    private static HologramElement line(String text, float scale, double centre, float yaw, List<HologramEffect> effects) {
        return TextElement.of(text, new ElementTransform(scale, Billboard.VERTICAL, (float) (centre - scale * 0.125), yaw, 0f), effects)
            .withShadow(true);
    }
}
