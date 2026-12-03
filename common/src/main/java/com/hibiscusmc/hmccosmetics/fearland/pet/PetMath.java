package com.hibiscusmc.hmccosmetics.fearland.pet;

import com.hibiscusmc.hmccosmetics.fearland.mount.MountPhysics;

/** Pure movement of the pets (unit-tested): follow without crossing the owner, ground snap. */
public final class PetMath {

    private PetMath() {
    }

    public record Point(double x, double y, double z) {
    }

    /**
     * @param stop             distance to the owner at which a moving pet stops
     * @param resume           distance at which a resting pet starts to follow again (> stop, so it does not jitter)
     * @param walkSpeed        blocks/tick when moderately far
     * @param runSpeed         blocks/tick beyond {@code runDistance}
     * @param teleportDistance beyond this the pet reappears beside the owner
     */
    public record Gait(double stop, double resume, double walkSpeed, double runSpeed, double runDistance, double teleportDistance) {
    }

    /** {@code to}: new horizontal position; {@code speed}: blocks moved this tick (drives the animation). */
    public record Step(Point to, double speed, boolean teleport) {
    }

    /**
     * Walks the pet straight toward the owner (so it never crosses to the other side), stops at {@code stop}, runs
     * when far, and teleports beside the owner when very far. Horizontal only; the caller snaps to the ground.
     */
    public static Step follow(Point pet, Point owner, Gait gait, boolean moving) {
        double dx = owner.x() - pet.x();
        double dz = owner.z() - pet.z();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > gait.teleportDistance()) {
            double ux = distance < 1e-6 ? 1 : -dx / distance;
            double uz = distance < 1e-6 ? 0 : -dz / distance;
            return new Step(new Point(owner.x() + ux * gait.stop(), pet.y(), owner.z() + uz * gait.stop()), 0, true);
        }
        if (distance <= (moving ? gait.stop() : gait.resume())) return new Step(pet, 0, false);
        double speed = Math.min(distance > gait.runDistance() ? gait.runSpeed() : gait.walkSpeed(), distance - gait.stop());
        return new Step(new Point(pet.x() + dx / distance * speed, pet.y(), pet.z() + dz / distance * speed), speed, false);
    }

    /** Height of the highest surface at most {@code depth} below {@code fromY} under (x, z); {@code fromY} when none. */
    public static double groundY(MountPhysics.World world, double x, double z, double fromY, int depth) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int top = (int) Math.floor(fromY);
        for (int cy = top; cy >= top - depth; cy--) {
            double h = world.height(bx, cy, bz);
            if (h > 0 && cy + h <= fromY + 1e-6) return cy + h;
        }
        return fromY;
    }
}
