package com.hibiscusmc.hmccosmetics.fearland.effect;

/** Decides when a moving player has travelled far enough since the last trail emission. Never fires while still. */
public final class TrailThrottle {

    private Object world;
    private double lx, ly, lz;

    /**
     * @return true when the point is at least {@code minDistance} from the previous emission (and records it).
     * The first call, and the first after a world change, only records the position.
     */
    public boolean step(Object currentWorld, double x, double y, double z, double minDistance) {
        if (world != currentWorld) {
            world = currentWorld;
            lx = x;
            ly = y;
            lz = z;
            return false;
        }
        double dx = x - lx, dy = y - ly, dz = z - lz;
        if (dx * dx + dy * dy + dz * dz < minDistance * minDistance) return false;
        lx = x;
        ly = y;
        lz = z;
        return true;
    }
}
