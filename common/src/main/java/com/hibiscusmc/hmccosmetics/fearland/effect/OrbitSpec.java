package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Elements orbiting an aura's wearer ({@code orbit:} of a {@code slot: AURA} cosmetic):
 * <pre>
 * orbit:
 *   elements: 4                       # 1..6 displays per wearer
 *   item: "minecraft:amethyst_shard"  # or block: / text:
 *   scale: 0.35
 *   radius: 0.9
 *   y: 1.1
 *   bob: 0.15                         # vertical oscillation
 *   speed: 120                        # degrees per second
 *   tilt: 0                           # degrees: tilts the orbit plane
 * </pre>
 */
public record OrbitSpec(int elements, @NotNull DisplaySpec.Type type, @NotNull String content, float scale,
                        double radius, double y, double bob, double speed, double tilt) {

    public static final int MAX_ELEMENTS = 6;

    /** Null when absent; an orbit without item/block/text throws (logged by the caller, the orbit is skipped). */
    public static @Nullable OrbitSpec parse(@NotNull ConfigurationNode node) {
        if (node.virtual()) return null;
        DisplaySpec.Type type;
        String content;
        if (node.node("item").getString() != null) {
            type = DisplaySpec.Type.ITEM;
            content = node.node("item").getString();
        } else if (node.node("block").getString() != null) {
            type = DisplaySpec.Type.BLOCK;
            content = node.node("block").getString();
        } else if (node.node("text").getString() != null) {
            type = DisplaySpec.Type.TEXT;
            content = node.node("text").getString();
        } else {
            throw new IllegalArgumentException("orbit needs item, block or text");
        }
        return new OrbitSpec(Math.max(1, Math.min(MAX_ELEMENTS, node.node("elements").getInt(3))), type, content,
            (float) Math.max(0.05, Math.min(4, node.node("scale").getDouble(0.35))),
            Math.max(0, Math.min(4, node.node("radius").getDouble(0.9))),
            node.node("y").getDouble(1.1), Math.max(0, Math.min(1, node.node("bob").getDouble(0.15))),
            Math.max(-720, Math.min(720, node.node("speed").getDouble(120))), node.node("tilt").getDouble(0));
    }

    /** Offset (x, y, z) of element {@code index} from the wearer's feet, {@code ticks} after the orbit started. */
    public double[] offset(int index, long ticks) {
        double angle = Math.toRadians(speed * ticks / 20.0) + 2 * Math.PI * index / elements;
        double x = Math.cos(angle) * radius;
        double z = Math.sin(angle) * radius;
        double lift = 0;
        if (tilt != 0) {
            double a = Math.toRadians(tilt);
            lift = z * Math.sin(a);
            z = z * Math.cos(a);
        }
        double wave = bob == 0 ? 0 : Math.sin(ticks * 0.15 + index * 1.3) * bob;
        return new double[] {x, y + lift + wave, z};
    }
}
