package com.hibiscusmc.hmccosmetics.fearland.pet;

/** Pure geometry of the pet follow (unit-tested). */
public final class PetMath {

    private PetMath() {
    }

    public record Point(double x, double y, double z) {
    }

    /**
     * Where the pet wants to be: {@code side} to the owner's right (negative = left), {@code up} above the feet,
     * {@code back} behind the owner, relative to the owner's yaw (Minecraft yaw: 0 faces +Z, 90 faces -X), plus a
     * vertical bob of {@code bob} blocks amplitude at {@code phase} radians.
     */
    public static Point target(double x, double y, double z, float yawDegrees, double side, double up, double back, double bob, double phase) {
        double yaw = Math.toRadians(yawDegrees);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double rightX = -Math.cos(yaw);
        double rightZ = -Math.sin(yaw);
        return new Point(
            x + rightX * side - forwardX * back,
            y + up + Math.sin(phase) * bob,
            z + rightZ * side - forwardZ * back);
    }

    /** Moves {@code from} toward {@code to} by {@code factor} (0..1); snaps when farther than {@code snapDistance}. */
    public static Point approach(Point from, Point to, double factor, double snapDistance) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        if (dx * dx + dy * dy + dz * dz > snapDistance * snapDistance) return to;
        return new Point(from.x + dx * factor, from.y + dy * factor, from.z + dz * factor);
    }
}
