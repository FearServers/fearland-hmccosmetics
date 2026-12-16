package com.hibiscusmc.hmccosmetics.fearland.preview;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewMotionTest {

    @Test
    void theWalkStaysOnItsCircleAndFacesWhereItGoes() {
        PreviewMotion.Step before = PreviewMotion.circle(0, 1.6, 0);
        for (int i = 1; i <= 100; i++) {
            PreviewMotion.Step step = PreviewMotion.circle(i * 0.18, 1.6, 0);
            assertEquals(1.6, Math.hypot(step.dx(), step.dz()), 1e-9);
            // the Minecraft forward vector of the yaw points along the movement
            double yaw = Math.toRadians(step.yaw());
            double along = -Math.sin(yaw) * (step.dx() - before.dx()) + Math.cos(yaw) * (step.dz() - before.dz());
            assertTrue(along > 0.17, "step " + i);
            before = step;
        }
    }

    @Test
    void theWalkStartsOnTheViewersSide() {
        // a character facing +Z (yaw 0) has its viewer at +Z
        PreviewMotion.Step start = PreviewMotion.circle(0, 2, 0);
        assertEquals(0, start.dx(), 1e-9);
        assertEquals(2, start.dz(), 1e-9);
    }

    @Test
    void theBackpackShowsFrontThenBackAndLoopsWithoutJumping() {
        assertEquals(0, PreviewMotion.frontBackYaw(0));
        assertEquals(180, PreviewMotion.frontBackYaw(60));
        assertEquals(180, PreviewMotion.frontBackYaw(99));
        for (int tick = 1; tick <= 2 * PreviewMotion.FRONT_BACK_CYCLE; tick++) {
            float step = Math.abs(PreviewMotion.frontBackYaw(tick) - PreviewMotion.frontBackYaw(tick - 1)) % 360;
            assertTrue(Math.min(step, 360 - step) < 15, "tick " + tick);
        }
    }

    @Test
    void theJumpLeavesAndReturnsToTheGroundEveryCycle() {
        for (int cycle = 0; cycle < 3; cycle++) {
            int base = cycle * PreviewMotion.JUMP_CYCLE;
            assertEquals(0, PreviewMotion.jumpHeight(base + PreviewMotion.JUMP_TAKEOFF));
            assertEquals(1.25, PreviewMotion.jumpHeight(base + 18), 1e-9);
            assertEquals(0, PreviewMotion.jumpHeight(base + PreviewMotion.JUMP_LANDING));
        }
    }

    @Test
    void theStrollPausesWithoutLosingItsPlace() {
        assertTrue(PreviewMotion.walking(0));
        assertFalse(PreviewMotion.walking(PreviewMotion.STROLL_WALK));
        assertEquals(PreviewMotion.STROLL_WALK, PreviewMotion.walkedTicks(PreviewMotion.STROLL_CYCLE - 1));
        assertEquals(PreviewMotion.STROLL_WALK + 1, PreviewMotion.walkedTicks(PreviewMotion.STROLL_CYCLE + 1));
    }

    @Test
    void theBalloonTrailsAndSettles() {
        double at = 0;
        for (int i = 0; i < 100; i++) {
            double next = PreviewMotion.follow(at, 5, 0.12);
            assertTrue(next > at && next <= 5);
            at = next;
        }
        assertEquals(5, at, 0.001);
    }

    @Test
    void theFirstSpotIsStraightAheadAndTheOthersSurroundThePlayer() {
        var spots = PreviewMotion.spots(90, 3); // yaw 90 looks to -X
        assertEquals(-3, spots.getFirst()[0], 1e-9);
        assertEquals(0, spots.getFirst()[1], 1e-9);
        assertTrue(spots.stream().anyMatch(s -> s[0] > 2.9)); // behind
    }
}
