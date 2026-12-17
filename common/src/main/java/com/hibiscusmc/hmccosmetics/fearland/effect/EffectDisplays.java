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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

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

    /** Live displays one wearer's trail may have. */
    public static final int PER_OWNER = 20;

    /** Display to the wearer it follows (null: kill, death, previews...). */
    private static final Map<Entity, UUID> LIVE = new HashMap<>();

    /** One spawn's random look. */
    record Variation(float scale, float roll) {
        static final Variation NONE = new Variation(1, 0);
    }

    private EffectDisplays() {
    }

    /** Displays still allowed in one playback (a sequence and its delayed steps). */
    public static final class Budget {
        private int left;
        /** Whose cosmetic is playing, for the viewers' preferences; null: nobody's. */
        private final @Nullable UUID owner;
        private final java.util.List<Entity> spawned = new java.util.ArrayList<>();
        /** Where this playback's displays count from, so "reduzida" also thins one-display trail emissions. */
        private int firstOrdinal;

        public Budget(int left) {
            this(left, null);
        }

        private Budget(int left, @Nullable UUID owner) {
            this.left = left;
            this.owner = owner;
        }

        public static Budget sequence() {
            return new Budget(PER_SEQUENCE);
        }

        public static Budget sequence(@Nullable UUID owner) {
            return new Budget(PER_SEQUENCE, owner);
        }

        Budget countingFrom(int ordinal) {
            firstOrdinal = ordinal;
            return this;
        }

        @Nullable UUID owner() {
            return owner;
        }

        boolean take() {
            if (left <= 0) return false;
            left--;
            return true;
        }

        public int left() {
            return left;
        }

        /** Removes what this playback spawned before its life ends and refuses anything more (a closed preview). */
        public void discard() {
            left = 0;
            for (Entity entity : spawned) {
                LIVE.remove(entity);
                FearlandEntities.remove(entity);
            }
            spawned.clear();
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
        spawn(plugin, spec, at, only, hiddenFrom, budget, null);
    }

    /** Like above for a display that belongs to {@code wearer}: counted, hidden with them and removed with them. */
    static void spawn(@NotNull Plugin plugin, @NotNull DisplaySpec spec, @NotNull Location at,
                      @Nullable Collection<? extends Player> only, @Nullable Player hiddenFrom, @NotNull Budget budget,
                      @Nullable Player wearer) {
        if (!plugin.isEnabled() || at.getWorld() == null) return;
        LIVE.keySet().removeIf(entity -> !entity.isValid());
        if (wearer != null && ownedBy(wearer.getUniqueId()) >= PER_OWNER) return;
        if (LIVE.size() >= maxDisplays() || !budget.take()) return;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Variation variation = new Variation((float) (1 + spec.scaleRandom() * (random.nextDouble() * 2 - 1)),
            (float) (spec.roll() * (random.nextDouble() * 2 - 1)));
        Location place = at.clone().add(spread(random, spec.scatter()[0]), spread(random, spec.scatter()[1]),
            spread(random, spec.scatter()[2]));
        place.setPitch(0);
        if (spec.orient() == DisplaySpec.Orient.WORLD) place.setYaw(0);
        else if (spec.orient() == null && !spec.followYaw() && spec.billboard() == Display.Billboard.FIXED) {
            place.setYaw((float) (random.nextDouble() * 360));
        }
        String variant = spec.variants().isEmpty() ? null : spec.variants().get(random.nextInt(spec.variants().size()));
        Display display = switch (spec.type()) {
            case ITEM -> {
                ItemStack item = EffectMaterials.item(variant);
                yield item == null ? null : FearlandEntities.spawn(place, ItemDisplay.class, d -> {
                    init(d, spec, only, variation);
                    d.setItemStack(item);
                });
            }
            case BLOCK -> {
                BlockData block = EffectMaterials.block(spec.block());
                yield block == null ? null : FearlandEntities.spawn(place, BlockDisplay.class, d -> {
                    init(d, spec, only, variation);
                    d.setBlock(block);
                });
            }
            case TEXT -> FearlandEntities.spawn(place, TextDisplay.class, d -> {
                init(d, spec, only, variation);
                d.text(MiniMessage.miniMessage().deserialize(variant));
                d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                d.setShadowed(true);
            });
        };
        if (display == null) return;
        int ordinal = budget.firstOrdinal + budget.spawned.size();
        track(display, wearer == null ? null : wearer.getUniqueId());
        budget.spawned.add(display);
        if (only != null) {
            for (Player viewer : only) viewer.showEntity(plugin, display);
        } else {
            if (hiddenFrom != null) hiddenFrom.hideEntity(plugin, display);
            UUID owner = wearer != null ? wearer.getUniqueId() : budget.owner();
            for (Player viewer : place.getWorld().getPlayers()) {
                if (!ViewerPrefs.sees(viewer, owner, ordinal)
                    || wearer != null && viewer != wearer && !viewer.canSee(wearer)) viewer.hideEntity(plugin, display);
            }
        }
        animate(plugin, display, spec, variation);
    }

    static void track(@NotNull Entity display, @Nullable UUID owner) {
        LIVE.put(display, owner);
    }

    private static double spread(ThreadLocalRandom random, double amount) {
        return amount == 0 ? 0 : (random.nextDouble() * 2 - 1) * amount;
    }

    private static int ownedBy(UUID owner) {
        int count = 0;
        for (UUID id : LIVE.values()) if (owner.equals(id)) count++;
        return count;
    }

    /** Removes the displays following {@code owner} (quit, world change, death). */
    public static void removeOwned(@NotNull UUID owner) {
        LIVE.entrySet().removeIf(entry -> {
            if (!owner.equals(entry.getValue())) return false;
            FearlandEntities.remove(entry.getKey());
            return true;
        });
    }

    private static void init(Display display, DisplaySpec spec, @Nullable Collection<? extends Player> only,
                             Variation variation) {
        if (only != null) display.setVisibleByDefault(false);
        display.setBillboard(spec.billboard());
        display.setViewRange(0.6f); // 0.6 * 64 blocks, like particles' default reach
        display.setShadowRadius(0);
        display.setTransformation(transformation(spec, 0, variation));
        if (spec.glow() != null) {
            display.setGlowing(true);
            display.setGlowColorOverride(spec.glow());
        }
        if (spec.brightness() >= 0) display.setBrightness(new Display.Brightness(spec.brightness(), spec.brightness()));
    }

    private static void animate(Plugin plugin, Display display, DisplaySpec spec, Variation variation) {
        int segments = spec.segments();
        boolean keyed = !spec.frames().isEmpty();
        boolean moves = !keyed && (segments > 1 || spec.rise() != 0 || spec.fade()
            || !java.util.Arrays.equals(spec.scale(), spec.toScale()));
        int life = spec.life();
        int previous = 0;
        for (DisplaySpec.Frame frame : spec.frames()) {
            int duration = frame.t() - previous;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!display.isValid()) return;
                display.setInterpolationDelay(0);
                display.setInterpolationDuration(duration);
                display.setTransformation(transformation(spec, frame, variation));
            }, 1L + previous);
            previous = frame.t();
        }
        if (moves) {
            int each = Math.max(1, (life - 1) / segments);
            for (int k = 1; k <= segments; k++) {
                float fraction = k / (float) segments;
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!display.isValid()) return;
                    display.setInterpolationDelay(0);
                    display.setInterpolationDuration(each);
                    display.setTransformation(transformation(spec, fraction, variation));
                }, 1L + (long) (k - 1) * each);
            }
        }
        if (spec.fade() && display instanceof TextDisplay text) {
            fadeText(plugin, text, spec, variation);
        } else if (spec.fade() && !keyed) {
            int half = Math.max(2, life / 2);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!display.isValid()) return;
                display.setInterpolationDelay(0);
                display.setInterpolationDuration(life - half);
                display.setTransformation(transformation(spec, 1, new Variation(0, variation.roll())));
            }, half);
        }
        if (spec.flicker() > 0 && spec.variants().size() > 1 && display instanceof TextDisplay text) {
            for (int at = spec.flicker(); at < life; at += spec.flicker()) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!text.isValid()) return;
                    String next = spec.variants().get(ThreadLocalRandom.current().nextInt(spec.variants().size()));
                    text.text(MiniMessage.miniMessage().deserialize(next));
                }, at);
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            LIVE.remove(display);
            FearlandEntities.remove(display);
        }, life);
    }

    /**
     * The fade of a text over the second half of its life. The client interpolates the opacity as a SIGNED byte: going
     * straight from 255 (-1) to 8 runs through 0, so the text would vanish (or flash) at once. Instead it fades 255 to
     * 128, jumps to 127 in one tick without interpolation, and fades 127 to 8 (under the shader's cut-off).
     */
    private static void fadeText(Plugin plugin, TextDisplay text, DisplaySpec spec, Variation variation) {
        int life = spec.life();
        Fade fade = Fade.of(life);
        boolean keyed = !spec.frames().isEmpty(); // keyframes own the transformation
        step(plugin, text, fade.start(), fade.first(), (byte) -128,
            keyed ? null : transformation(spec, fade.jump() / (float) life, variation));
        step(plugin, text, fade.jump(), 0, (byte) 127, null);
        step(plugin, text, fade.jump() + 1, fade.second(), (byte) 8, keyed ? null : transformation(spec, 1, variation));
    }

    private static void step(Plugin plugin, TextDisplay text, int at, int duration, byte opacity,
                             @Nullable Transformation transformation) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!text.isValid()) return;
            text.setInterpolationDelay(0);
            text.setInterpolationDuration(duration);
            text.setTextOpacity(opacity);
            if (transformation != null) text.setTransformation(transformation);
        }, at);
    }

    /** Ticks of a text fade: first ramp from {@code start} lasting {@code first}, jump at {@code jump}, then {@code second}. */
    record Fade(int start, int first, int jump, int second) {
        static Fade of(int life) {
            int start = Math.max(2, life / 2);
            int first = Math.max(1, (life - start) / 2);
            return new Fade(start, first, start + first, Math.max(1, life - start - first - 1));
        }
    }

    /** Transformation at {@code fraction} (0..1) of the life: scale lerp, rise and spin. */
    static Transformation transformation(DisplaySpec spec, float fraction) {
        return transformation(spec, fraction, Variation.NONE);
    }

    static Transformation transformation(DisplaySpec spec, float fraction, Variation variation) {
        float[] a = spec.scale(), b = spec.toScale();
        Vector3f scale = new Vector3f(a[0] + (b[0] - a[0]) * fraction, a[1] + (b[1] - a[1]) * fraction, a[2] + (b[2] - a[2]) * fraction)
            .mul(variation.scale());
        float[] offset = spec.offset();
        Vector3f translation = new Vector3f(offset[0], offset[1] + (float) (spec.rise() * fraction), offset[2]);
        Quaternionf spin = new Quaternionf(new AxisAngle4f((float) Math.toRadians(spec.spin() * fraction), 0, 1, 0));
        return build(spec, translation, spin.mul(rotation(spec.rotate())), scale, variation);
    }

    /** The transformation of one keyframe. */
    static Transformation transformation(DisplaySpec spec, DisplaySpec.Frame frame, Variation variation) {
        float[] offset = frame.offset(), scale = frame.scale();
        return build(spec, new Vector3f(offset[0], offset[1], offset[2]), rotation(frame.rotate()),
            new Vector3f(scale[0], scale[1], scale[2]).mul(variation.scale()), variation);
    }

    /** {@code [pitch, yaw, roll]} degrees with Minecraft's signs: yaw first, then pitch, then roll. */
    static Quaternionf rotation(float[] degrees) {
        return new Quaternionf().rotationY((float) Math.toRadians(-degrees[1]))
            .rotateX((float) Math.toRadians(degrees[0])).rotateZ((float) Math.toRadians(degrees[2]));
    }

    private static Transformation build(DisplaySpec spec, Vector3f translation, Quaternionf rotation, Vector3f scale,
                                        Variation variation) {
        // item/text models are centred on the point; a block model has its corner there: turn it around its centre
        if (spec.type() == DisplaySpec.Type.BLOCK) translation.add(rotation.transform(new Vector3f(-scale.x / 2, 0, -scale.z / 2)));
        if (variation.roll() != 0) rotation.rotateZ((float) Math.toRadians(variation.roll()));
        return new Transformation(translation, rotation, scale, new Quaternionf());
    }

    /** Removes every live effect display (disable). */
    public static void clear() {
        for (Entity entity : List.copyOf(LIVE.keySet())) FearlandEntities.remove(entity);
        LIVE.clear();
    }

    public static int live() {
        LIVE.keySet().removeIf(entity -> !entity.isValid());
        return LIVE.size();
    }
}
