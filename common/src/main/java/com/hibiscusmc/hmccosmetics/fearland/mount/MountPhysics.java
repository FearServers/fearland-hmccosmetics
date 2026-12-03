package com.hibiscusmc.hmccosmetics.fearland.mount;

/**
 * The movement of a mount for one tick: input to velocity, gravity, ground snap, 1-block step-up, wall stop, no
 * flight. Pure (the world is a function giving collision heights), so it is unit-tested without a server.
 *
 * <p>Axis-aligned box of {@code width} x {@code bodyHeight}, X and Z resolved separately so the mount slides
 * along walls. The step-up only applies while grounded; an airborne mount that meets a wall stops against it.
 */
public final class MountPhysics {

    /** Vanilla sprint speed is ~0.28 blocks/tick; a mount never exceeds it. */
    public static final double MAX_SPEED = 0.28;
    static final double EPS = 1e-4;
    static final double BACKWARD_FACTOR = 0.6;
    static final double GRAVITY = 0.08;
    static final double DRAG = 0.98;
    static final double TERMINAL = -3.0;

    private MountPhysics() {
    }

    /** Collision of the world: {@code height(x, y, z)} is the top of the collision shape inside that block cell, 0 when passable (1 full block, 0.5 slab, 1.5 fence). */
    @FunctionalInterface
    public interface World {
        double height(int x, int y, int z);
    }

    public record Params(double speed, double runSpeed, double jump, double width, double bodyHeight, double stepHeight) {
        public Params {
            speed = Math.max(0, Math.min(speed, MAX_SPEED));
            runSpeed = Math.max(speed, Math.min(runSpeed, MAX_SPEED));
        }

        public Params(double speed, double jump, double width, double bodyHeight, double stepHeight) {
            this(speed, speed, jump, width, bodyHeight, stepHeight);
        }
    }

    public record Input(boolean forward, boolean backward, boolean left, boolean right, boolean jump, boolean sprint) {
        public static final Input NONE = new Input(false, false, false, false, false, false);

        public Input(boolean forward, boolean backward, boolean left, boolean right, boolean jump) {
            this(forward, backward, left, right, jump, false);
        }
    }

    public record State(double x, double y, double z, double vy, boolean grounded) {
    }

    public static State step(State s, Input in, float yawDegrees, Params p, World world) {
        double x = s.x();
        double y = s.y();
        double z = s.z();
        double vy = s.vy();
        boolean grounded = s.grounded();

        // horizontal wish
        double f = (in.forward() ? 1 : 0) - (in.backward() ? 1 : 0);
        double r = (in.right() ? 1 : 0) - (in.left() ? 1 : 0);
        double dx = 0;
        double dz = 0;
        if (f != 0 || r != 0) {
            double yaw = Math.toRadians(yawDegrees);
            double fx = -Math.sin(yaw), fz = Math.cos(yaw);
            double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
            double wx = fx * f + rx * r;
            double wz = fz * f + rz * r;
            double length = Math.sqrt(wx * wx + wz * wz);
            double speed = (in.sprint() && f > 0 ? p.runSpeed() : p.speed()) * (f < 0 && r == 0 ? BACKWARD_FACTOR : 1.0);
            dx = wx / length * speed;
            dz = wz / length * speed;
        }
        if (grounded && dx == 0 && dz == 0 && !in.jump()) return s; // idle on the ground: nothing to scan
        double step = grounded ? p.stepHeight() : 0;
        double[] moved = tryMove(world, p, x + dx, z, x, y, z, step);
        x = moved[0];
        y = moved[1];
        moved = tryMove(world, p, x, z + dz, x, y, z, step);
        z = moved[2];
        y = moved[1];

        // vertical
        if (grounded && in.jump()) {
            vy = p.jump();
            grounded = false;
        }
        if (grounded) {
            double surface = surface(world, p, x, z, y - 0.1, y + EPS);
            if (Double.isNaN(surface)) {
                grounded = false; // walked off a ledge
                vy = 0;
            } else {
                y = surface;
            }
        }
        if (!grounded) {
            double next = y + vy;
            if (vy <= 0) {
                double surface = surface(world, p, x, z, next - EPS, y + EPS);
                if (!Double.isNaN(surface)) {
                    y = surface;
                    vy = 0;
                    grounded = true;
                } else {
                    y = next;
                    vy = Math.max(TERMINAL, (vy - GRAVITY) * DRAG);
                }
            } else if (overlap(world, p, x, z, next) > next + EPS) {
                vy = 0; // bumped the ceiling
            } else {
                y = next;
                vy = (vy - GRAVITY) * DRAG;
            }
        }
        return new State(x, y, z, vy, grounded);
    }

    /** Result {x, y, z}: the new position when the box fits at (nx, nz) (stepping up when allowed), else the old one. */
    private static double[] tryMove(World world, Params p, double nx, double nz, double x, double y, double z, double step) {
        if (nx == x && nz == z) return new double[] {x, y, z};
        double top = overlap(world, p, nx, nz, y);
        if (top <= y + EPS) return new double[] {nx, y, nz};
        double raise = top - y;
        if (raise > step + EPS) return new double[] {x, y, z};
        double raised = top;
        if (overlap(world, p, nx, nz, raised) > raised + EPS) return new double[] {x, y, z};
        return new double[] {nx, raised, nz};
    }

    /**
     * The highest top among the blocks overlapping the body box at (x, y, z), or {@code y} when it fits. A block
     * counts when its top is above the feet (y + EPS) and its cell starts below the head.
     */
    static double overlap(World world, Params p, double x, double z, double y) {
        double half = p.width() / 2;
        int x0 = (int) Math.floor(x - half), x1 = (int) Math.floor(x + half);
        int z0 = (int) Math.floor(z - half), z1 = (int) Math.floor(z + half);
        int y0 = (int) Math.floor(y + EPS), y1 = (int) Math.floor(y + p.bodyHeight());
        double highest = y;
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                for (int cy = y0; cy <= y1; cy++) {
                    double h = world.height(cx, cy, cz);
                    if (h <= 0) continue;
                    double top = cy + h;
                    if (top > y + EPS) highest = Math.max(highest, top);
                }
            }
        }
        return highest;
    }

    /** Highest surface top within [lo, hi] under the footprint, or NaN when there is none. */
    static double surface(World world, Params p, double x, double z, double lo, double hi) {
        double half = p.width() / 2;
        int x0 = (int) Math.floor(x - half), x1 = (int) Math.floor(x + half);
        int z0 = (int) Math.floor(z - half), z1 = (int) Math.floor(z + half);
        int top = (int) Math.floor(hi);
        int bottom = (int) Math.floor(lo) - 1;
        double best = Double.NaN;
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                for (int cy = top; cy >= bottom; cy--) {
                    double h = world.height(cx, cy, cz);
                    if (h <= 0) continue;
                    double t = cy + h;
                    if (t >= lo && t <= hi) {
                        if (Double.isNaN(best) || t > best) best = t;
                        break; // lower blocks of this column are below this surface
                    }
                }
            }
        }
        return best;
    }
}
