package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.hibiscusmc.hmccosmetics.fearland.effect.DisplaySpec;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectMaterials;
import com.hibiscusmc.hmccosmetics.fearland.effect.Orbit;
import com.hibiscusmc.hmccosmetics.fearland.effect.OrbitSpec;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The aura's orbit in a preview, as virtual displays (the wearer's own aura stays {@link Orbit}, real entities for
 * everyone). Same geometry: {@link OrbitSpec#offset}; positions are teleports interpolated by the client.
 */
final class PreviewOrbit {

    private final PreviewPackets packets;
    private final OrbitSpec spec;
    private final List<Integer> ids = new ArrayList<>();
    private long ticks;

    private PreviewOrbit(PreviewPackets packets, OrbitSpec spec) {
        this.packets = packets;
        this.spec = spec;
    }

    /** Null when the item or block of the spec cannot be resolved. */
    static @Nullable PreviewOrbit spawn(@NotNull PreviewPackets packets, @NotNull OrbitSpec spec, @NotNull Location base) {
        ItemStack item = spec.type() == DisplaySpec.Type.ITEM ? EffectMaterials.item(spec.content()) : null;
        BlockData block = spec.type() == DisplaySpec.Type.BLOCK ? EffectMaterials.block(spec.content()) : null;
        if ((spec.type() == DisplaySpec.Type.ITEM && item == null) || (spec.type() == DisplaySpec.Type.BLOCK && block == null)) return null;
        Component text = spec.type() == DisplaySpec.Type.TEXT ? MiniMessage.miniMessage().deserialize(spec.content()) : null;
        PreviewOrbit orbit = new PreviewOrbit(packets, spec);
        for (int i = 0; i < spec.elements(); i++) {
            orbit.ids.add(packets.orbitElement(spec.type(), item, block, text, spec.scale(), Orbit.UPDATE_TICKS, orbit.position(base, i)));
        }
        return orbit;
    }

    private Location position(Location base, int index) {
        double[] offset = spec.offset(index, ticks);
        Location at = base.clone().add(offset[0], offset[1], offset[2]);
        at.setYaw((float) (-Math.toDegrees(Math.atan2(offset[0], offset[2]))));
        at.setPitch(0);
        return at;
    }

    /** One update ({@value Orbit#UPDATE_TICKS} ticks) further around {@code base}. */
    void update(@NotNull Location base) {
        ticks += Orbit.UPDATE_TICKS;
        for (int i = 0; i < ids.size(); i++) packets.teleport(ids.get(i), position(base, i));
    }
}
