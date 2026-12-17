package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * One step of an effect: particles (optionally laid out by a {@link Shape}), a sound and/or temporary
 * {@link DisplaySpec display} entities, read from a cosmetic node:
 * <pre>
 * particle: HEART          # org.bukkit.Particle name
 * count: 2
 * offset: [0.4, 0.5, 0.4]
 * speed: 0.0
 * y: 1.0                   # height above the anchor (feet)
 * color: "#ff5577"         # DUST, DUST_COLOR_TRANSITION (start), ENTITY_EFFECT, TINTED_LEAVES...
 * to-color: "#ff6a00"      # DUST_COLOR_TRANSITION (end)
 * size: 1.0
 * block: minecraft:amethyst_block   # BLOCK, BLOCK_CRUMBLE, BLOCK_MARKER, FALLING_DUST, DUST_PILLAR
 * item: minecraft:gold_ingot        # ITEM
 * sound: minecraft:block.amethyst_block.chime
 * volume: 0.5
 * pitch: 1.2
 * radius: 32               # viewers' reach
 * shape: {...}             # Shape
 * display: {...}           # DisplaySpec
 * </pre>
 * Particles are clamped to {@value #MAX_PARTICLES} per step (points × count).
 */
public record EffectSpec(@Nullable Particle particle, int count, double ox, double oy, double oz, double speed,
                         double y, @Nullable Color color, float size, @Nullable Key sound, float volume, float pitch,
                         int radius, @Nullable Color toColor, @Nullable String block, @Nullable String item,
                         @NotNull Shape shape, @Nullable DisplaySpec display) {

    public static final int MAX_PARTICLES = 256;

    public static final EffectSpec NONE = new EffectSpec(null, 0, 0, 0, 0, 0, 0, null, 1, null, 0, 1, 32,
        null, null, null, Shape.POINT, null);

    public static @NotNull EffectSpec parse(@NotNull ConfigurationNode node) {
        if (node.virtual()) return NONE;
        Particle particle = null;
        String particleName = node.node("particle").getString();
        if (particleName != null) {
            particle = Registry.PARTICLE_TYPE.get(org.bukkit.NamespacedKey.minecraft(particleName.toLowerCase(Locale.ROOT)));
            if (particle == null) throw new IllegalArgumentException("Unknown particle " + particleName);
        }
        List<? extends ConfigurationNode> offset = node.node("offset").childrenList();
        double ox = offset.size() > 0 ? offset.get(0).getDouble() : 0;
        double oy = offset.size() > 1 ? offset.get(1).getDouble() : 0;
        double oz = offset.size() > 2 ? offset.get(2).getDouble() : 0;
        String soundText = node.node("sound").getString();
        Key sound = soundText == null ? null : Key.key(soundText);
        Shape shape = Shape.parse(node.node("shape"));
        return new EffectSpec(particle, Math.max(0, node.node("count").getInt(1)), ox, oy, oz, node.node("speed").getDouble(0),
            node.node("y").getDouble(0), color(node.node("color").getString()), (float) node.node("size").getDouble(1), sound,
            (float) node.node("volume").getDouble(0.6), (float) node.node("pitch").getDouble(1), node.node("radius").getInt(32),
            color(node.node("to-color").getString()), node.node("block").getString(), node.node("item").getString(),
            shape == null ? Shape.POINT : shape, DisplaySpec.parse(node.node("display")));
    }

    static @Nullable Color color(@Nullable String text) {
        return text == null ? null : Color.fromRGB(Integer.parseInt(text.replace("#", ""), 16));
    }

    public EffectSpec withVolume(float newVolume) {
        return new EffectSpec(particle, count, ox, oy, oz, speed, y, color, size, sound, newVolume, pitch, radius,
            toColor, block, item, shape, display);
    }

    public EffectSpec withRadius(int newRadius) {
        return new EffectSpec(particle, count, ox, oy, oz, speed, y, color, size, sound, volume, pitch, newRadius,
            toColor, block, item, shape, display);
    }

    public boolean isEmpty() {
        return particle == null && sound == null && display == null;
    }

    /** Particles per point so that points × count stays within {@value #MAX_PARTICLES}. */
    public int countPerPoint() {
        int points = shape.size();
        return Math.max(0, Math.min(count, Math.max(1, MAX_PARTICLES / points)));
    }

    /** Displays of this step: one per shape point, at most {@link EffectDisplays#PER_STEP}. */
    public int displayCount() {
        return display == null ? 0 : Math.min(shape.size(), EffectDisplays.PER_STEP);
    }

    /** Plays at {@code anchor} (+ {@link #y}) for players within {@link #radius}. Particles and sound only. */
    public void play(@NotNull Location anchor) {
        play(null, anchor, null, null, null);
    }

    /** Like {@link #play(Location)}; {@code hiddenFrom} is skipped (e.g. the wearer for first-person auras). */
    public void play(@NotNull Location anchor, @Nullable Player hiddenFrom) {
        play(null, anchor, hiddenFrom, null, null);
    }

    /**
     * Plays the step at {@code anchor}. {@code only} restricts every viewer (particles, sound, displays) to those
     * players (previews); null means everyone within {@link #radius} except {@code hiddenFrom}. Displays need
     * {@code plugin} and a {@code budget}; without them only particles and sound play.
     */
    public void play(@Nullable Plugin plugin, @NotNull Location anchor, @Nullable Player hiddenFrom,
                     @Nullable Collection<? extends Player> only, @Nullable EffectDisplays.Budget budget) {
        play(plugin, anchor, hiddenFrom, only, budget, null);
    }

    /** Like above for an effect that follows {@code wearer} (trails): players who cannot see them see nothing. */
    void play(@Nullable Plugin plugin, @NotNull Location anchor, @Nullable Player hiddenFrom,
              @Nullable Collection<? extends Player> only, @Nullable EffectDisplays.Budget budget, @Nullable Player wearer) {
        play(plugin, anchor, hiddenFrom, only, budget, wearer, 0);
    }

    /**
     * The viewers' preferences ({@link ViewerPrefs}) apply unless {@code only} is set (a preview the viewer asked for);
     * {@code ordinal} numbers the calls of one formation, so reduced intensity skips every other one.
     */
    void play(@Nullable Plugin plugin, @NotNull Location anchor, @Nullable Player hiddenFrom,
              @Nullable Collection<? extends Player> only, @Nullable EffectDisplays.Budget budget, @Nullable Player wearer,
              int ordinal) {
        World world = anchor.getWorld();
        if (world == null) return;
        Location at = anchor.clone().add(0, y, 0);
        List<Player> viewers = world.getNearbyPlayers(at, radius).stream()
            .filter(viewer -> viewer != hiddenFrom && (only == null || only.contains(viewer)))
            .filter(viewer -> wearer == null || viewer == wearer || ((Player) viewer).canSee(wearer))
            .map(Player.class::cast)
            .filter(viewer -> only != null || ViewerPrefs.sees(viewer, owner(wearer, budget), ordinal))
            .toList();
        if (particle != null && count > 0 && !viewers.isEmpty()) particles(at, viewers);
        if (sound != null && !viewers.isEmpty()) {
            Sound adventure = Sound.sound(sound, Sound.Source.PLAYER, volume, pitch);
            for (Player viewer : viewers) viewer.playSound(adventure, at.getX(), at.getY(), at.getZ());
        }
        if (display != null && plugin != null && budget != null) {
            double[] offsets = shape.offsets();
            Location point = at.clone();
            for (int i = 0; i < displayCount(); i++) {
                point.set(at.getX() + offsets[i * 3], at.getY() + offsets[i * 3 + 1], at.getZ() + offsets[i * 3 + 2]);
                EffectDisplays.spawn(plugin, display, point, only, hiddenFrom, budget, wearer);
            }
        }
    }

    private static @Nullable UUID owner(@Nullable Player wearer, @Nullable EffectDisplays.Budget budget) {
        if (wearer != null) return wearer.getUniqueId();
        return budget == null ? null : budget.owner();
    }

    /** One send per kind of viewer: reduced intensity gets half, a forced one passes the client's "minimal". */
    private void particles(Location at, List<Player> viewers) {
        Object data = data();
        if (data == UNSUPPORTED) return;
        Map<Integer, List<Player>> groups = new HashMap<>(4);
        for (Player viewer : viewers) {
            int key = (ViewerPrefs.get(viewer.getUniqueId()).intensity() == ViewerPrefs.Intensity.REDUZIDA ? 1 : 0)
                + (ViewerPrefs.force(viewer) ? 2 : 0);
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(viewer);
        }
        groups.forEach((key, group) -> send(at, group, data, (key & 1) != 0, (key & 2) != 0));
    }

    @SuppressWarnings("removal") // extra(): the same speed semantics as before; speed(x, y, z) is the new per-axis form
    private void send(Location at, List<Player> viewers, @Nullable Object data, boolean reduced, boolean force) {
        double[] offsets = shape.offsets();
        double[] directions = shape.directions();
        boolean directional = shape.motion() != Shape.Motion.NONE;
        int perPoint = countPerPoint();
        int stride = 1;
        if (reduced && perPoint > 1) perPoint /= 2;
        else if (reduced) stride = 2;
        Location point = at.clone();
        for (int i = 0; i < shape.size(); i += stride) {
            point.set(at.getX() + offsets[i * 3], at.getY() + offsets[i * 3 + 1], at.getZ() + offsets[i * 3 + 2]);
            var builder = particle.builder().location(point).receivers(viewers).force(force);
            if (data != null) builder.data(data);
            if (directional) {
                // count 0: the offset is the direction and extra the speed (one particle per call)
                builder.count(0).offset(directions[i * 3], directions[i * 3 + 1], directions[i * 3 + 2]).extra(shape.motionSpeed());
                for (int k = 0; k < perPoint; k++) builder.spawn();
            } else {
                builder.count(perPoint).offset(ox, oy, oz).extra(speed).spawn();
            }
        }
    }

    /**
     * One emission at a point for {@code viewers} (aura layers, which lay out the points themselves). {@code count: 0}
     * keeps the vanilla meaning: the offset is a direction and {@code speed} the velocity.
     */
    void emit(@NotNull List<Player> viewers, double x, double py, double z, boolean skipReduced) {
        if (particle == null) return;
        Object data = data();
        if (data == UNSUPPORTED) return;
        int full = Math.min(count, 4);
        for (int i = 0; i < viewers.size(); i++) {
            Player viewer = viewers.get(i);
            boolean reduced = ViewerPrefs.get(viewer.getUniqueId()).intensity() == ViewerPrefs.Intensity.REDUZIDA;
            if (reduced && skipReduced) continue;
            int sent = reduced && full > 1 ? full / 2 : full;
            viewer.spawnParticle(particle, x, py, z, sent, ox, oy, oz, speed, data, ViewerPrefs.force(viewer));
        }
    }

    private static final Object UNSUPPORTED = new Object();

    /** The particle's data, null when it takes none, {@link #UNSUPPORTED} when it cannot be built. */
    private @Nullable Object data() {
        Class<?> type = particle.getDataType();
        Color start = color == null ? Color.WHITE : color;
        if (type == Void.class) return null;
        if (type == Particle.DustOptions.class) return new Particle.DustOptions(start, size);
        if (type == Particle.DustTransition.class) return new Particle.DustTransition(start, toColor == null ? start : toColor, size);
        if (type == Color.class) return start;
        if (type == BlockData.class) {
            BlockData data = block == null ? null : EffectMaterials.block(block);
            return data == null ? UNSUPPORTED : data;
        }
        if (type == ItemStack.class) {
            ItemStack data = item == null ? null : EffectMaterials.item(item);
            return data == null ? UNSUPPORTED : data;
        }
        if (type == Float.class) return size;
        if (type == Integer.class) return 0;
        return UNSUPPORTED;
    }
}
