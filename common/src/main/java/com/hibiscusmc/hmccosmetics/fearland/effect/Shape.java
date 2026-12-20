package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * Where the particles (or displays) of one step are placed around the anchor: a list of offsets computed once when
 * the catalog is parsed.
 * <pre>
 * shape:
 *   type: ring        # point|ring|disc|sphere|helix|spiral|beam|line|star|polygon|arc
 *   radius: 1.2
 *   points: 16        # 1..64
 *   height: 2.0       # helix/spiral/beam/line (vertical span)
 *   turns: 2          # helix/spiral
 *   sides: 5          # star/polygon
 *   rotate: 0         # degrees around Y
 *   tilt: 0           # degrees around X (90 = vertical plane)
 *   motion: none      # none|outward|inward|up|down
 *   motion-speed: 0.2
 * </pre>
 * Shapes: {@code ring} a circle; {@code disc} a filled circle; {@code sphere} a sphere surface; {@code helix} a
 * spring of constant radius rising {@code height}; {@code spiral} like helix with the radius growing from 0;
 * {@code beam} a vertical column of {@code height}; {@code line} a segment along X from -radius to +radius rising
 * {@code height}; {@code star} the outline of a {@code sides}-pointed star; {@code polygon} the outline of a regular
 * polygon; {@code arc} half a circle (with {@code tilt: 90} an arch over the anchor).
 */
public record Shape(@NotNull Type type, double radius, int points, double height, double turns, int sides,
                    double rotate, double tilt, @NotNull Motion motion, double motionSpeed,
                    double @NotNull [] offsets, double @NotNull [] directions) {

    public static final int MAX_POINTS = 64;

    public enum Type { POINT, RING, DISC, SPHERE, HELIX, SPIRAL, BEAM, LINE, STAR, POLYGON, ARC }

    public enum Motion { NONE, OUTWARD, INWARD, UP, DOWN }

    /** A single point at the anchor (no {@code shape:}). */
    public static final Shape POINT = build(Type.POINT, 0, 1, 0, 0, 0, 0, 0, Motion.NONE, 0);

    /** Null when the node is absent; unknown names throw (the step is skipped with a warning). */
    public static Shape parse(@NotNull ConfigurationNode node) {
        if (node.virtual()) return null;
        Type type = Type.valueOf(node.node("type").getString("point").toUpperCase(Locale.ROOT));
        Motion motion = Motion.valueOf(node.node("motion").getString("none").toUpperCase(Locale.ROOT));
        int defaultPoints = type == Type.POINT ? 1 : 16;
        return build(type, Math.max(0, Math.min(16, node.node("radius").getDouble(1.0))),
            Math.max(1, Math.min(MAX_POINTS, node.node("points").getInt(defaultPoints))),
            Math.max(-16, Math.min(16, node.node("height").getDouble(type == Type.LINE ? 0 : 2.0))),
            Math.max(0.1, Math.min(10, node.node("turns").getDouble(2))),
            Math.max(3, Math.min(12, node.node("sides").getInt(5))),
            node.node("rotate").getDouble(0), node.node("tilt").getDouble(0), motion,
            Math.max(0, Math.min(2, node.node("motion-speed").getDouble(0.2))));
    }

    static Shape build(Type type, double radius, int points, double height, double turns, int sides,
                       double rotate, double tilt, Motion motion, double motionSpeed) {
        int count = type == Type.POINT ? 1 : points;
        double[] offsets = new double[count * 3];
        for (int i = 0; i < count; i++) {
            double[] p = local(type, i, count, radius, height, turns, sides);
            orient(p, rotate, tilt);
            offsets[i * 3] = p[0];
            offsets[i * 3 + 1] = p[1];
            offsets[i * 3 + 2] = p[2];
        }
        double[] directions = new double[count * 3];
        for (int i = 0; i < count; i++) {
            double x = offsets[i * 3], y = offsets[i * 3 + 1], z = offsets[i * 3 + 2];
            double[] d = switch (motion) {
                case NONE -> new double[] {0, 0, 0};
                case UP -> new double[] {0, 1, 0};
                case DOWN -> new double[] {0, -1, 0};
                case OUTWARD, INWARD -> {
                    double length = Math.sqrt(x * x + y * y + z * z);
                    double sign = motion == Motion.OUTWARD ? 1 : -1;
                    yield length < 1e-6 ? new double[] {0, sign, 0} : new double[] {sign * x / length, sign * y / length, sign * z / length};
                }
            };
            System.arraycopy(d, 0, directions, i * 3, 3);
        }
        return new Shape(type, radius, count, height, turns, sides, rotate, tilt, motion, motionSpeed, offsets, directions);
    }

    /** Point {@code i} of {@code n} before rotation, in a frame where Y is up. */
    private static double[] local(Type type, int i, int n, double r, double height, double turns, int sides) {
        double t = n == 1 ? 0 : i / (double) (n - 1); // 0..1 inclusive, for open shapes
        double around = 2 * Math.PI * i / n;          // closed shapes
        return switch (type) {
            case POINT -> new double[] {0, 0, 0};
            case RING -> new double[] {Math.cos(around) * r, 0, Math.sin(around) * r};
            case DISC -> {
                // sunflower: even density inside the circle
                double radius = r * Math.sqrt((i + 0.5) / n);
                double angle = i * Math.PI * (3 - Math.sqrt(5));
                yield new double[] {Math.cos(angle) * radius, 0, Math.sin(angle) * radius};
            }
            case SPHERE -> {
                // Fibonacci sphere
                double y = n == 1 ? 0 : 1 - 2 * (i + 0.5) / n;
                double ring = Math.sqrt(Math.max(0, 1 - y * y));
                double angle = i * Math.PI * (3 - Math.sqrt(5));
                yield new double[] {Math.cos(angle) * ring * r, y * r, Math.sin(angle) * ring * r};
            }
            case HELIX -> {
                double angle = 2 * Math.PI * turns * t;
                yield new double[] {Math.cos(angle) * r, height * t, Math.sin(angle) * r};
            }
            case SPIRAL -> {
                double angle = 2 * Math.PI * turns * t;
                yield new double[] {Math.cos(angle) * r * t, height * t, Math.sin(angle) * r * t};
            }
            case BEAM -> new double[] {0, height * t, 0};
            case LINE -> new double[] {-r + 2 * r * t, height * t, 0};
            case POLYGON -> outline(i, n, sides, r, r);
            case STAR -> outline(i, n, sides * 2, r, r * 0.45);
            case ARC -> {
                double angle = Math.PI * t;
                yield new double[] {Math.cos(angle) * r, 0, Math.sin(angle) * r};
            }
        };
    }

    /** Point {@code i} of {@code n} spread evenly along a closed outline of {@code corners} alternating radii. */
    private static double[] outline(int i, int n, int corners, double outer, double inner) {
        double position = corners * (double) i / n; // which edge, plus fraction along it
        int edge = (int) Math.floor(position);
        double f = position - edge;
        double[] a = corner(edge, corners, outer, inner);
        double[] b = corner(edge + 1, corners, outer, inner);
        return new double[] {a[0] + (b[0] - a[0]) * f, 0, a[1] + (b[1] - a[1]) * f};
    }

    private static double[] corner(int k, int corners, double outer, double inner) {
        double radius = k % 2 == 0 ? outer : inner;
        double angle = 2 * Math.PI * k / corners - Math.PI / 2;
        return new double[] {Math.cos(angle) * radius, Math.sin(angle) * radius};
    }

    /** Tilts around X then rotates around Y, in place. */
    private static void orient(double[] p, double rotate, double tilt) {
        if (tilt != 0) {
            double a = Math.toRadians(tilt);
            double y = p[1] * Math.cos(a) - p[2] * Math.sin(a);
            double z = p[1] * Math.sin(a) + p[2] * Math.cos(a);
            p[1] = y;
            p[2] = z;
        }
        if (rotate != 0) {
            double a = Math.toRadians(rotate);
            double x = p[0] * Math.cos(a) + p[2] * Math.sin(a);
            double z = -p[0] * Math.sin(a) + p[2] * Math.cos(a);
            p[0] = x;
            p[2] = z;
        }
    }

    public int size() {
        return offsets.length / 3;
    }
}
