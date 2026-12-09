package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandEntities;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Temporary Display entities of effect steps. Each is spawned through {@link FearlandEntities} (not persistent,
 * PDC-tagged), animated by client interpolation from the start transformation to the end one (one update one tick
 * after the spawn, or one per spin segment) and removed at the end of its life, on {@link #clear()} (disable) and by
 * the orphan purge. At most {@code effects.max-displays} (160) live at once on the server, {@link #PER_SEQUENCE} per
 * playback and {@link #PER_STEP} per step. Main thread only.
 */
public final class EffectDisplays {

    public static final int PER_SEQUENCE = 24;
    public static final int PER_STEP = 12;

    private static final Set<Entity> LIVE = new HashSet<>();

    private EffectDisplays() {
    }

    /** Displays still allowed in one playback (a sequence and its delayed steps). */
    public static final class Budget {
        private int left;

        public Budget(int left) {
            this.left = left;
        }

        public static Budget sequence() {
            return new Budget(PER_SEQUENCE);
        }

        boolean take() {
            if (left <= 0) return false;
            left--;
            return true;
        }

        public int left() {
            return left;
        }
    }

    public static int maxDisplays() {
        return Math.max(0, FearlandSettings.get().section("effects").node("max-displays").getInt(160));
    }

    /**
     * Spawns one display of {@code spec} at {@code at}. {@code only}: visible to those players only (previews);
     * otherwise visible to everyone except {@code hiddenFrom}.
     */
    public static void spawn(@NotNull Plugin plugin, @NotNull DisplaySpec spec, @NotNull Location at,
                             @Nullable Collection<? extends Player> only, @Nullable Player hiddenFrom, @NotNull Budget budget) {
        if (!plugin.isEnabled() || at.getWorld() == null) return;
        LIVE.removeIf(entity -> !entity.isValid());
        if (LIVE.size() >= maxDisplays() || !budget.take()) return;
        Display display = switch (spec.type()) {
            case ITEM -> {
                ItemStack item = EffectMaterials.item(spec.item());
                yield item == null ? null : FearlandEntities.spawn(at, ItemDisplay.class, d -> {
                    init(d, spec, only);
                    d.setItemStack(item);
                });
            }
            case BLOCK -> {
                BlockData block = EffectMaterials.block(spec.block());
                yield block == null ? null : FearlandEntities.spawn(at, BlockDisplay.class, d -> {
                    init(d, spec, only);
                    d.setBlock(block);
                });
            }
            case TEXT -> FearlandEntities.spawn(at, TextDisplay.class, d -> {
                init(d, spec, only);
                d.text(MiniMessage.miniMessage().deserialize(spec.text()));
                d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                d.setShadowed(true);
            });
        };
        if (display == null) return;
        LIVE.add(display);
        if (only != null) {
            for (Player viewer : only) viewer.showEntity(plugin, display);
        } else if (hiddenFrom != null) {
            hiddenFrom.hideEntity(plugin, display);
        }
        animate(plugin, display, spec);
    }

    private static void init(Display display, DisplaySpec spec, @Nullable Collection<? extends Player> only) {
        if (only != null) display.setVisibleByDefault(false);
        display.setBillboard(spec.billboard());
        display.setViewRange(0.6f); // 0.6 * 64 blocks, like particles' default reach
        display.setShadowRadius(0);
        display.setTransformation(transformation(spec, 0));
        if (spec.glow() != null) {
            display.setGlowing(true);
            display.setGlowColorOverride(spec.glow());
        }
        if (spec.brightness() >= 0) display.setBrightness(new Display.Brightness(spec.brightness(), spec.brightness()));
    }

    private static void animate(Plugin plugin, Display display, DisplaySpec spec) {
        int segments = spec.segments();
        boolean moves = segments > 1 || spec.rise() != 0 || !java.util.Arrays.equals(spec.scale(), spec.toScale());
        int life = spec.life();
        if (moves) {
            int each = Math.max(1, (life - 1) / segments);
            for (int k = 1; k <= segments; k++) {
                float fraction = k / (float) segments;
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!display.isValid()) return;
                    display.setInterpolationDelay(0);
                    display.setInterpolationDuration(each);
                    display.setTransformation(transformation(spec, fraction));
                }, 1L + (long) (k - 1) * each);
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            LIVE.remove(display);
            FearlandEntities.remove(display);
        }, life);
    }

    /** Transformation at {@code fraction} (0..1) of the life: scale lerp, rise and spin. */
    static Transformation transformation(DisplaySpec spec, float fraction) {
        float[] a = spec.scale(), b = spec.toScale();
        Vector3f scale = new Vector3f(a[0] + (b[0] - a[0]) * fraction, a[1] + (b[1] - a[1]) * fraction, a[2] + (b[2] - a[2]) * fraction);
        Vector3f translation = new Vector3f(0, (float) (spec.rise() * fraction), 0);
        Quaternionf spin = new Quaternionf(new AxisAngle4f((float) Math.toRadians(spec.spin() * fraction), 0, 1, 0));
        // item/text models are centred on the point; a block model has its corner there: spin it around its centre
        if (spec.type() == DisplaySpec.Type.BLOCK) translation.add(spin.transform(new Vector3f(-scale.x / 2, 0, -scale.z / 2)));
        return new Transformation(translation, spin, scale, new Quaternionf());
    }

    /** Removes every live effect display (disable). */
    public static void clear() {
        for (Entity entity : List.copyOf(LIVE)) FearlandEntities.remove(entity);
        LIVE.clear();
    }

    public static int live() {
        LIVE.removeIf(entity -> !entity.isValid());
        return LIVE.size();
    }
}
