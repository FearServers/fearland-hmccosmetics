package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandEntities;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The live displays of one orbit (a wearer's aura or a preview mannequin). Positions are set by the owner's task
 * every {@value #UPDATE_TICKS} ticks with a matching teleport duration, so the client interpolates the motion.
 */
public final class Orbit {

    public static final int UPDATE_TICKS = 2;

    private final String cosmeticId;
    private final OrbitSpec spec;
    private final List<Display> displays = new ArrayList<>();
    private long ticks;

    private Orbit(String cosmeticId, OrbitSpec spec) {
        this.cosmeticId = cosmeticId;
        this.spec = spec;
    }

    /**
     * Spawns the elements around {@code base}. {@code only}: visible only to that player (preview); otherwise to
     * everyone except {@code hiddenFrom}. Null when the item/block cannot be resolved.
     */
    public static @Nullable Orbit spawn(@NotNull Plugin plugin, @NotNull String cosmeticId, @NotNull OrbitSpec spec,
                                        @NotNull Location base, @Nullable Player only, @Nullable Player hiddenFrom) {
        ItemStack item = spec.type() == DisplaySpec.Type.ITEM ? EffectMaterials.item(spec.content()) : null;
        BlockData block = spec.type() == DisplaySpec.Type.BLOCK ? EffectMaterials.block(spec.content()) : null;
        if ((spec.type() == DisplaySpec.Type.ITEM && item == null) || (spec.type() == DisplaySpec.Type.BLOCK && block == null)) return null;
        Orbit orbit = new Orbit(cosmeticId, spec);
        for (int i = 0; i < spec.elements(); i++) {
            Location at = orbit.position(base, i);
            Display display = switch (spec.type()) {
                case ITEM -> FearlandEntities.spawn(at, ItemDisplay.class, d -> {
                    orbit.init(d, only);
                    d.setItemStack(item);
                });
                case BLOCK -> FearlandEntities.spawn(at, BlockDisplay.class, d -> {
                    orbit.init(d, only);
                    d.setBlock(block);
                });
                case TEXT -> FearlandEntities.spawn(at, TextDisplay.class, d -> {
                    orbit.init(d, only);
                    d.text(MiniMessage.miniMessage().deserialize(spec.content()));
                    d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                    d.setBillboard(Display.Billboard.CENTER);
                });
            };
            orbit.displays.add(display);
            if (only != null) only.showEntity(plugin, display);
            else if (hiddenFrom != null) hiddenFrom.hideEntity(plugin, display);
        }
        return orbit;
    }

    private void init(Display display, @Nullable Player only) {
        if (only != null) display.setVisibleByDefault(false);
        display.setTeleportDuration(UPDATE_TICKS);
        display.setViewRange(0.5f);
        display.setShadowRadius(0);
        float s = spec.scale();
        Vector3f translation = spec.type() == DisplaySpec.Type.BLOCK ? new Vector3f(-s / 2, -s / 2, -s / 2) : new Vector3f();
        display.setTransformation(new Transformation(translation, new Quaternionf(), new Vector3f(s, s, s), new Quaternionf()));
    }

    private Location position(Location base, int index) {
        double[] offset = spec.offset(index, ticks);
        Location at = base.clone().add(offset[0], offset[1], offset[2]);
        // items face the direction of travel
        at.setYaw((float) (-Math.toDegrees(Math.atan2(offset[0], offset[2]))));
        at.setPitch(0);
        return at;
    }

    /** Moves the elements one update ({@value #UPDATE_TICKS} ticks) further around {@code base}. */
    public void update(@NotNull Location base) {
        ticks += UPDATE_TICKS;
        for (int i = 0; i < displays.size(); i++) {
            Display display = displays.get(i);
            if (display.isValid()) display.teleport(position(base, i));
        }
    }

    /** False when an element was removed by something else (chunk unload, purge) or is in another world. */
    public boolean healthy(@NotNull Location base) {
        for (Display display : displays) {
            if (!display.isValid() || display.getWorld() != base.getWorld()
                || display.getLocation().distanceSquared(base) > 64) return false;
        }
        return true;
    }

    public @NotNull String cosmeticId() {
        return cosmeticId;
    }

    public void remove() {
        for (Display display : displays) FearlandEntities.remove(display);
        displays.clear();
    }
}
