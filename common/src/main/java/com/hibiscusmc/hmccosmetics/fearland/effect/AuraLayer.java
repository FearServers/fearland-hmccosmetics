package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import org.bukkit.Color;
import org.bukkit.entity.Display;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One layer of an aura ({@code layers:} of a {@code slot: AURA} cosmetic): a formation of {@code count} elements that
 * move around the wearer, drawn either as particles or as Display entities (item, block or text).
 * <pre>
 * - path: ring          # ring|helix|rise|scatter|bolt
 *   count: 4            # elements: displays 1..12, particle points 1..48
 *   radius: 1.0
 *   radius-to: 0.2      # helix/rise: radius at the end of the path (default: radius)
 *   y: 1.0              # height of the formation above the feet
 *   height: 2.0         # helix/rise/scatter/bolt: vertical span
 *   speed: 90           # degrees per second around the wearer, negative = the other way
 *   phase: 0            # degrees
 *   tilt: 30            # degrees: tilts the orbit plane (90 = vertical ring)
 *   tilt-yaw: 90        # degrees: direction of the tilt
 *   precess: 0          # degrees per second the tilt direction turns
 *   turns: 2            # helix: revolutions along the path
 *   strands: 2          # helix/bolt: number of parallel strands
 *   flow: 0.5           # helix/rise: trips along the path per second, negative = backwards (downwards)
 *   bob: 0.1            # vertical oscillation amplitude
 *   bob-speed: 0.15     # radians per tick
 *   every: 4            # ticks between particle emissions / re-rolls of scatter and bolt (even, >= 2)
 *   window: {period: 60, from: 0, ticks: 30}   # sequences: active only inside this window
 *   particle: {particle: flame, count: 1}      # EffectSpec keys; exactly one of particle/item/block/text
 *   item: "minecraft:blaze_powder"             # or block: / text: (MiniMessage)
 *   frames: ["..", ".."]                       # item or text variants, cycled every frame-ticks
 *   frame-ticks: 6
 *   scale: 0.4
 *   pulse: 0.2          # displays: scale grows and shrinks by this fraction, every frame-ticks
 *   spin: 180           # displays: degrees per second around their own vertical axis (fixed billboard)
 *   billboard: center   # default center for text, fixed otherwise
 *   glow: "#ffd866"
 *   brightness: 15
 * </pre>
 */
public record AuraLayer(@NotNull Path path, int count, int strands, double radius, double radiusTo, double y,
                        double height, double speed, double phase, double tilt, double tiltYaw, double precess,
                        double turns, double flow, double bob, double bobSpeed, int every, int windowPeriod,
                        int windowFrom, int windowTicks, @Nullable EffectSpec particle,
                        @Nullable DisplaySpec.Type type, @NotNull List<String> frames, int frameTicks, float scale,
                        double pulse, double spin, @NotNull Display.Billboard billboard, @Nullable Color glow,
                        int brightness) {

    public static final int MAX_DISPLAYS = 12;
    public static final int MAX_POINTS = 48;

    public enum Path { RING, HELIX, RISE, SCATTER, BOLT }

    public boolean isDisplay() {
        return type != null;
    }

    /** Parses one entry of {@code layers:}; anything wrong throws (the caller logs it and skips the layer). */
    public static @NotNull AuraLayer parse(@NotNull ConfigurationNode node) {
        Path path = Path.valueOf(node.node("path").getString("ring").toUpperCase(Locale.ROOT));
        DisplaySpec.Type type = null;
        List<String> frames = new ArrayList<>();
        for (DisplaySpec.Type candidate : DisplaySpec.Type.values()) {
            String content = node.node(candidate.name().toLowerCase(Locale.ROOT)).getString();
            if (content != null) {
                type = candidate;
                frames.add(content);
                break;
            }
        }
        EffectSpec particle = node.node("particle").virtual() ? null : EffectSpec.parse(node.node("particle"));
        if ((type == null) == (particle == null)) {
            throw new IllegalArgumentException("a layer needs exactly one of particle, item, block or text");
        }
        List<? extends ConfigurationNode> more = node.node("frames").childrenList();
        if (type != null && !more.isEmpty()) {
            frames.clear();
            more.forEach(frame -> frames.add(frame.getString("")));
        }
        int max = type == null ? MAX_POINTS : MAX_DISPLAYS;
        double radius = clamp(node.node("radius").getDouble(0.9), 0, 4);
        String glow = node.node("glow").getString();
        String billboard = node.node("billboard").getString(type == DisplaySpec.Type.TEXT ? "center" : "fixed");
        ConfigurationNode window = node.node("window");
        return new AuraLayer(path,
            (int) clamp(node.node("count").getInt(type == null ? 8 : 3), 1, max),
            (int) clamp(node.node("strands").getInt(1), 1, 6),
            radius, clamp(node.node("radius-to").getDouble(radius), 0, 4),
            clamp(node.node("y").getDouble(1.0), -0.5, 4), clamp(node.node("height").getDouble(1.8), 0, 4),
            clamp(node.node("speed").getDouble(90), -720, 720), node.node("phase").getDouble(0),
            node.node("tilt").getDouble(0), node.node("tilt-yaw").getDouble(0),
            clamp(node.node("precess").getDouble(0), -360, 360),
            clamp(node.node("turns").getDouble(1), 0, 8), clamp(node.node("flow").getDouble(0), -3, 3),
            clamp(node.node("bob").getDouble(0), 0, 1), clamp(node.node("bob-speed").getDouble(0.15), 0, 1),
            even(node.node("every").getInt(4)),
            Math.max(0, window.node("period").getInt(0)), Math.max(0, window.node("from").getInt(0)),
            Math.max(0, window.node("ticks").getInt(0)),
            particle, type, List.copyOf(frames), even(node.node("frame-ticks").getInt(6)),
            (float) clamp(node.node("scale").getDouble(0.35), 0.05, 4), clamp(node.node("pulse").getDouble(0), 0, 0.8),
            clamp(node.node("spin").getDouble(0), -720, 720),
            Display.Billboard.valueOf(billboard.toUpperCase(Locale.ROOT)),
            EffectSpec.color(glow),
            node.node("brightness").virtual() ? -1 : (int) clamp(node.node("brightness").getInt(15), 0, 15));
    }

    /** The classic {@code orbit:} key as a ring layer (same positions as {@link OrbitSpec#offset}). */
    public static @NotNull AuraLayer of(@NotNull OrbitSpec orbit) {
        return new AuraLayer(Path.RING, orbit.elements(), 1, orbit.radius(), orbit.radius(), orbit.y(), 0,
            orbit.speed(), 0, orbit.tilt(), 0, 0, 1, 0, orbit.bob(), 0.15, 4, 0, 0, 0, null, orbit.type(),
            List.of(orbit.content()), 6, orbit.scale(), 0, 0,
            orbit.type() == DisplaySpec.Type.TEXT ? Display.Billboard.CENTER : Display.Billboard.FIXED, null, -1);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Aura updates run every 2 ticks: intervals are rounded to a multiple of that. */
    private static int even(int ticks) {
        return Math.max(2, ticks + (ticks & 1));
    }

    /** True when the layer shows at {@code ticks} ({@code window:}; always without one). */
    public boolean active(long ticks) {
        if (windowPeriod <= 0 || windowTicks <= 0) return true;
        long at = ticks % windowPeriod;
        return at >= windowFrom && at < windowFrom + windowTicks;
    }

    /** Frame of element {@code index} at {@code ticks}. */
    public int frame(int index, long ticks) {
        return frames.isEmpty() ? 0 : (int) ((ticks / frameTicks + index) % frames.size());
    }

    /** Writes into {@code out} (x, y, z) the offset of element {@code index} from the wearer's feet. */
    public void offset(int index, long ticks, double @NotNull [] out) {
        double seconds = ticks / 20.0;
        double turn = Math.toRadians(phase + speed * seconds);
        double x;
        double z;
        double up = 0;
        switch (path) {
            case RING -> {
                double angle = turn + 2 * Math.PI * index / count;
                x = Math.cos(angle) * radius;
                z = Math.sin(angle) * radius;
            }
            case HELIX -> {
                int strand = index % strands;
                int perStrand = (count + strands - 1) / strands;
                double f = frac((index / strands) / (double) perStrand + flow * seconds);
                double angle = turn + 2 * Math.PI * (strand / (double) strands + turns * f);
                double r = radius + (radiusTo - radius) * f;
                x = Math.cos(angle) * r;
                z = Math.sin(angle) * r;
                up = height * f;
            }
            case RISE -> {
                // fixed columns (golden angle), each element at its own point of the climb
                double f = frac(index * 0.618034 + flow * seconds);
                double angle = turn + index * 2.399963;
                double r = radius + (radiusTo - radius) * f;
                x = Math.cos(angle) * r;
                z = Math.sin(angle) * r;
                up = height * f;
            }
            case SCATTER -> {
                long roll = ticks / every;
                double angle = 2 * Math.PI * noise(index, roll, 1);
                double r = radius * (0.4 + 0.6 * noise(index, roll, 2));
                x = Math.cos(angle) * r;
                z = Math.sin(angle) * r;
                up = height * noise(index, roll, 3);
            }
            case BOLT -> {
                // zigzag between two random points of a cylinder, re-rolled every `every` ticks
                long roll = ticks / every;
                int strand = index % strands;
                int perStrand = (count + strands - 1) / strands;
                double f = perStrand == 1 ? 0 : (index / strands) / (double) (perStrand - 1);
                double a = 2 * Math.PI * noise(strand, roll, 4);
                double b = a + (noise(strand, roll, 5) - 0.5) * 2.5;
                double from = height * noise(strand, roll, 6);
                double to = height * noise(strand, roll, 7);
                double jitter = f == 0 || f == 1 ? 0 : 0.36;
                x = radius * (Math.cos(a) * (1 - f) + Math.cos(b) * f) + jitter * (noise(index, roll, 8) - 0.5);
                z = radius * (Math.sin(a) * (1 - f) + Math.sin(b) * f) + jitter * (noise(index, roll, 9) - 0.5);
                up = from + (to - from) * f + jitter * (noise(index, roll, 10) - 0.5);
            }
            default -> throw new IllegalStateException(path.name());
        }
        if (tilt != 0) {
            double a = Math.toRadians(tilt);
            up += z * Math.sin(a);
            z *= Math.cos(a);
            double direction = Math.toRadians(tiltYaw + precess * seconds);
            if (direction != 0) {
                double rx = x * Math.cos(direction) - z * Math.sin(direction);
                z = x * Math.sin(direction) + z * Math.cos(direction);
                x = rx;
            }
        }
        double wave = bob == 0 ? 0 : Math.sin(ticks * bobSpeed + index * 1.3) * bob;
        out[0] = x;
        out[1] = y + up + wave;
        out[2] = z;
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }

    /** Deterministic pseudo-random in 0..1 (same frame for every viewer, no allocation). */
    static double noise(long index, long roll, int salt) {
        long h = index * 0x9E3779B97F4A7C15L + roll * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53;
    }
}
