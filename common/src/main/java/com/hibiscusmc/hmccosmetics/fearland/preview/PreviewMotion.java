package com.hibiscusmc.hmccosmetics.fearland.preview;

import java.util.ArrayList;
import java.util.List;

/**
 * The movement of the preview's character, as pure math on ticks (no Bukkit, unit-tested). Yaws are Minecraft degrees
 * (0 = +Z, 90 = -X); every movement loops forever.
 */
final class PreviewMotion {

    /** Degrees per tick of an accessory's turn (one lap in 6 s). */
    static final float TURN_SPEED = 3f;
    /** Ticks of one front, turn, back, turn round of a backpack. */
    static final int FRONT_BACK_CYCLE = 120;
    private static final int HOLD = 40, TURN = 20;

    static final int JUMP_CYCLE = 36, JUMP_TAKEOFF = 12, JUMP_LANDING = 24;
    private static final double JUMP_HEIGHT = 1.25;

    /** A balloon's owner walks this many ticks, then stands for the rest of the stroll so the balloon settles. */
    static final int STROLL_WALK = 90, STROLL_CYCLE = 130;

    private PreviewMotion() {
    }

    /** A point of the walk: offset from the centre of the circle and the yaw of the heading. */
    record Step(double dx, double dz, float yaw) {
    }

    /**
     * {@code distance} blocks travelled along a circle of {@code radius} around the character's place; {@code yaw} is
     * the yaw of the character there (towards the viewer): the walk starts on that side.
     */
    static Step circle(double distance, double radius, float yaw) {
        double angle = Math.toRadians(yaw + 90) + distance / radius;
        double dx = Math.cos(angle) * radius, dz = Math.sin(angle) * radius;
        // heading (-sin angle, cos angle): in Minecraft yaw that is the angle itself
        return new Step(dx, dz, (float) Math.toDegrees(angle));
    }

    /** Ticks walked until {@code tick} by a balloon's owner, who pauses in every stroll. */
    static int walkedTicks(int tick) {
        return tick / STROLL_CYCLE * STROLL_WALK + Math.min(tick % STROLL_CYCLE, STROLL_WALK);
    }

    static boolean walking(int tick) {
        return tick % STROLL_CYCLE < STROLL_WALK;
    }

    /** How far from facing the viewer a backpack wearer is turned: 0 front, 180 back, with eased turns. */
    static float frontBackYaw(int tick) {
        int phase = tick % FRONT_BACK_CYCLE;
        if (phase < HOLD) return 0;
        if (phase < HOLD + TURN) return 180 * ease((phase - HOLD) / (float) TURN);
        if (phase < 2 * HOLD + TURN) return 180;
        return 180 + 180 * ease((phase - 2 * HOLD - TURN) / (float) TURN);
    }

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }

    /** Height above the ground of the jumping character at {@code tick}. */
    static double jumpHeight(int tick) {
        int phase = tick % JUMP_CYCLE;
        if (phase <= JUMP_TAKEOFF || phase >= JUMP_LANDING) return 0;
        double t = (phase - JUMP_TAKEOFF) / (double) (JUMP_LANDING - JUMP_TAKEOFF);
        return 4 * JUMP_HEIGHT * t * (1 - t);
    }

    /** One update of a balloon trailing its target: {@code factor} of the remaining way. */
    static double follow(double current, double target, double factor) {
        return current + (target - current) * factor;
    }

    /**
     * Where the character may stand, best first, as offsets from the player: straight ahead at {@code distance}, then
     * closer, turned to the sides, and behind.
     */
    static List<double[]> spots(float yaw, double distance) {
        List<double[]> spots = new ArrayList<>();
        for (int angle : new int[]{0, -30, 30, -60, 60, -90, 90, 180}) {
            for (double length : new double[]{distance, distance * 0.7}) {
                double radians = Math.toRadians(yaw + angle);
                spots.add(new double[]{-Math.sin(radians) * length, Math.cos(radians) * length});
            }
        }
        return spots;
    }
}
