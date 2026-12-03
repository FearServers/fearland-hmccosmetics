package com.hibiscusmc.hmccosmetics.fearland.spray;

/**
 * Where and how a spray {@code TextDisplay} sits on a block face (pure, unit-tested).
 * The text of a FIXED-billboard display faces the way the entity faces, so the entity looks along the face normal.
 * Minecraft yaw 0 faces +Z, 90 faces -X; pitch -90 faces up.
 */
public final class SprayGeometry {

    private SprayGeometry() {
    }

    public record Placement(double x, double y, double z, float yaw, float pitch) {
    }

    /**
     * @param normal      unit normal of the face (pointing out of the block), axis aligned
     * @param playerYaw   yaw of the player who sprays; floors and ceilings are oriented to read upright for them
     * @param offset      distance from the face, to avoid z-fighting
     */
    public static Placement place(double hitX, double hitY, double hitZ, int nx, int ny, int nz, float playerYaw, double offset) {
        double x = hitX + nx * offset;
        double y = hitY + ny * offset;
        double z = hitZ + nz * offset;
        if (ny != 0) {
            // looking down at the floor the top of the text must point away from the player (the text top points
            // against the entity's flat forward when facing up), so face the player's back; ceiling is the mirror
            float yaw = normalize(playerYaw + 180);
            return new Placement(x, y, z, yaw, ny > 0 ? -90f : 90f);
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-nx, nz));
        return new Placement(x, y, z, normalize(yaw), 0f);
    }

    static float normalize(float degrees) {
        float d = degrees % 360f;
        if (d >= 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return d;
    }
}
