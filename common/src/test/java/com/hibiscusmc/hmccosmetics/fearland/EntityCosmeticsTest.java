package com.hibiscusmc.hmccosmetics.fearland;

import com.hibiscusmc.hmccosmetics.fearland.effect.EffectSpec;
import com.hibiscusmc.hmccosmetics.fearland.emote.EmoteScript;
import com.hibiscusmc.hmccosmetics.fearland.entity.Cooldowns;
import com.hibiscusmc.hmccosmetics.fearland.mount.AnimationTracker;
import com.hibiscusmc.hmccosmetics.fearland.mount.MountPhysics;
import com.hibiscusmc.hmccosmetics.fearland.pet.PetMath;
import com.hibiscusmc.hmccosmetics.fearland.spray.SprayBook;
import com.hibiscusmc.hmccosmetics.fearland.spray.SprayGeometry;
import me.lojosho.shaded.configurate.ConfigurationNode;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.bukkit.entity.Pose;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/** Pure logic of the entity cosmetics: emote scripts, mount movement, spray limits, emoji cooldown, geometry. */
class EntityCosmeticsTest {

    private static ConfigurationNode yaml(String text) throws IOException {
        return YamlConfigurationLoader.builder().source(() -> new BufferedReader(new StringReader(text))).build().load();
    }

    // ---- emotes

    @Test
    void emoteFramesParseAndRepeatInTheLoop() throws IOException {
        EmoteScript script = EmoteScript.parse(yaml("""
            duration: 100
            loop: 20
            pose: SLEEPING
            frames:
              - {at: 0, swing: MAIN, sneak: true}
              - {at: 10, swing: both, sneak: false, jump: 0.2}
              - {at: 10, effect: {particle: HEART}}
            """), node -> EffectSpec.NONE);
        assertEquals(Pose.SLEEPING, script.pose());
        assertEquals(1, script.framesAt(0).size());
        assertEquals(EmoteScript.Swing.MAIN, script.framesAt(0).get(0).swing());
        assertTrue(script.framesAt(0).get(0).sneak());
        assertEquals(2, script.framesAt(30).size()); // 30 % 20 = 10
        assertEquals(EmoteScript.Swing.BOTH, script.framesAt(30).get(0).swing());
        assertFalse(script.framesAt(30).get(0).sneak());
        assertEquals(0.2, script.framesAt(10).get(0).jump());
        assertTrue(script.framesAt(5).isEmpty());
        assertNull(script.framesAt(10).get(1).sneak()); // unset stays null (leave as is)
    }

    @Test
    void emoteWithoutLoopFiresOnceAtItsAbsoluteTick() throws IOException {
        EmoteScript script = EmoteScript.parse(yaml("duration: 40\nframes:\n  - {at: 25, swing: OFF}\n"), n -> EffectSpec.NONE);
        assertTrue(script.framesAt(5).isEmpty());
        assertEquals(1, script.framesAt(25).size());
        assertTrue(script.framesAt(45).isEmpty());
    }

    @Test
    void emoteDurationIsCappedAndZeroRunsTheCap() {
        EmoteScript timed = new EmoteScript(80, 0, null, false, List.of());
        EmoteScript open = new EmoteScript(0, 0, null, false, List.of());
        assertEquals(80, timed.effectiveDuration(400));
        assertEquals(50, new EmoteScript(80, 0, null, false, List.of()).effectiveDuration(50));
        assertEquals(400, open.effectiveDuration(400));
        assertFalse(timed.finished(79, 400));
        assertTrue(timed.finished(80, 400));
        assertTrue(open.finished(400, 400));
        assertFalse(open.finished(399, 400));
    }

    @Test
    void emoteRejectsInvalidScripts() {
        assertThrows(IllegalArgumentException.class, () -> new EmoteScript(0, 0, Pose.SNEAKING, false, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new EmoteScript(0, 10, null, false,
            List.of(new EmoteScript.Frame(10, null, null, 0, EffectSpec.NONE)))); // at must be < loop
        assertThrows(IllegalArgumentException.class, () -> new EmoteScript(-1, 0, null, false, List.of()));
    }

    @Test
    void shippedExampleHasTheTenEmotesAndTheyParse() throws IOException {
        try (var in = getClass().getResourceAsStream("/cosmetics/fearland-entidades.example.yml")) {
            assertNotNull(in);
            ConfigurationNode root = YamlConfigurationLoader.builder()
                .source(() -> new BufferedReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))).build().load();
            List<String> expected = List.of("acenar", "aplausos", "danca", "danca_divertida", "sentar", "deitar", "comemorar", "facepalm", "saudacao", "rir");
            for (String id : expected) {
                ConfigurationNode emote = root.node("emote_" + id);
                assertFalse(emote.virtual(), id);
                assertEquals("EMOTE", emote.node("slot").getString());
                assertNotNull(emote.node("description").getString(), id);
                EmoteScript script = EmoteScript.parse(emote.node("emote"), n -> EffectSpec.NONE);
                assertTrue(script.effectiveDuration(400) > 0, id);
            }
            assertEquals(Pose.SLEEPING, EmoteScript.parse(root.node("emote_deitar", "emote"), n -> EffectSpec.NONE).pose());
            assertTrue(EmoteScript.parse(root.node("emote_sentar", "emote"), n -> EffectSpec.NONE).seat());
            // "OFF" quoted and unquoted both mean the off hand
            assertEquals(EmoteScript.Swing.OFF, EmoteScript.parse(root.node("emote_danca", "emote"), n -> EffectSpec.NONE).framesAt(10).get(0).swing());
            for (String mount : List.of("horn", "nuvem", "vassoura", "cavalo_espectral")) {
                assertEquals("MOUNT", root.node("mount_" + mount, "slot").getString(), mount);
            }
        }
    }

    // ---- mounts

    /** Stone floor at y=0..1 (top 1.0) for every x/z; extra blocks added per test. */
    private static MountPhysics.World floor(java.util.function.IntFunction<Double>... none) {
        return (x, y, z) -> y == 0 ? 1.0 : 0.0;
    }

    private static final MountPhysics.Params PARAMS = new MountPhysics.Params(0.2, 0.42, 0.8, 2.0, 1.0);
    private static final MountPhysics.Input FORWARD = new MountPhysics.Input(true, false, false, false, false);

    private static MountPhysics.State standing(double x, double z) {
        return new MountPhysics.State(x, 1.0, z, 0, true);
    }

    @Test
    void mountDoesNotGainHeightOnFlatGround() {
        MountPhysics.State s = standing(0.5, 0.5);
        for (int i = 0; i < 100; i++) s = MountPhysics.step(s, FORWARD, 0f, PARAMS, floor());
        assertEquals(1.0, s.y(), 1e-9);
        assertTrue(s.grounded());
        assertEquals(0.5 + 100 * 0.2, s.z(), 1e-6); // yaw 0 walks +Z
        assertEquals(0.5, s.x(), 1e-9);
    }

    @Test
    void mountSpeedIsClampedToSprint() {
        assertEquals(MountPhysics.MAX_SPEED, new MountPhysics.Params(5.0, 0.42, 0.8, 2, 1).speed());
        MountPhysics.State s = MountPhysics.step(standing(0.5, 0.5), FORWARD, 0f,
            new MountPhysics.Params(5.0, 0.42, 0.8, 2, 1), floor());
        assertEquals(MountPhysics.MAX_SPEED, s.z() - 0.5, 1e-9);
        // diagonal input is normalised, not faster
        MountPhysics.State d = MountPhysics.step(standing(0.5, 0.5), new MountPhysics.Input(true, false, false, true, false), 0f, PARAMS, floor());
        assertEquals(0.2, Math.hypot(d.x() - 0.5, d.z() - 0.5), 1e-9);
    }

    @Test
    void idleGroundedMountDoesNotScanTheWorldAndJumpIsCapped() {
        MountPhysics.State idle = standing(0.5, 0.5);
        MountPhysics.State after = MountPhysics.step(idle, MountPhysics.Input.NONE, 0f, PARAMS, (x, y, z) -> {
            throw new AssertionError("no collision scan while idle");
        });
        assertEquals(idle, after);
        assertEquals(com.hibiscusmc.hmccosmetics.fearland.mount.MountSpec.MAX_JUMP, com.hibiscusmc.hmccosmetics.fearland.mount.MountSpec.clampJump(5.0));
        assertEquals(0.42, com.hibiscusmc.hmccosmetics.fearland.mount.MountSpec.clampJump(0.42));
        assertEquals(0.0, com.hibiscusmc.hmccosmetics.fearland.mount.MountSpec.clampJump(-1));
    }

    @Test
    void mountJumpsOnlyWhenGroundedAndLandsBack() {
        MountPhysics.State s = standing(0.5, 0.5);
        MountPhysics.Input jump = new MountPhysics.Input(false, false, false, false, true);
        s = MountPhysics.step(s, jump, 0f, PARAMS, floor());
        assertFalse(s.grounded());
        assertTrue(s.y() > 1.0);
        double peak = s.y();
        for (int i = 0; i < 60 && !s.grounded(); i++) {
            s = MountPhysics.step(s, jump, 0f, PARAMS, floor()); // holding jump in the air does nothing
            peak = Math.max(peak, s.y());
        }
        assertTrue(s.grounded());
        assertEquals(1.0, s.y(), 1e-9);
        assertTrue(peak > 2.0 && peak < 2.5, "jump apex " + peak); // ~1.25 blocks above the floor, like a player
        // no jump input: never leaves the ground
        MountPhysics.State flat = standing(0.5, 0.5);
        for (int i = 0; i < 20; i++) flat = MountPhysics.step(flat, FORWARD, 0f, PARAMS, floor());
        assertEquals(1.0, flat.y(), 1e-9);
    }

    @Test
    void mountStepsUpOneBlockButStopsAtTwo() {
        // block at z=2 (1 high above the floor), wall of two at z=5
        MountPhysics.World world = (x, y, z) -> {
            if (y == 0) return 1.0;
            if (z == 2 && y == 1) return 1.0;
            if (z >= 5 && (y == 1 || y == 2)) return 1.0;
            return 0.0;
        };
        MountPhysics.State s = standing(0.5, 0.5);
        for (int i = 0; i < 12 && s.z() < 2.3; i++) s = MountPhysics.step(s, FORWARD, 0f, PARAMS, world);
        assertEquals(2.0, s.y(), 1e-9, "stepped up one block");
        assertTrue(s.grounded());
        // z=2 is the only raised cell: leaving it drops back down
        for (int i = 0; i < 40; i++) s = MountPhysics.step(s, FORWARD, 0f, PARAMS, world);
        assertEquals(1.0, s.y(), 1e-6);
        assertTrue(s.z() < 5 - 0.4 + 1e-6, "stopped at the 2-high wall, z=" + s.z());
        assertTrue(s.z() > 4.0);
    }

    @Test
    void mountStopsAtWallsAndSlidesAlongThem() {
        MountPhysics.World wall = (x, y, z) -> y == 0 ? 1.0 : (x >= 3 && y <= 3 ? 1.0 : 0.0); // 3-high wall at x>=3
        MountPhysics.State s = standing(0.5, 0.5);
        MountPhysics.Input diagonal = new MountPhysics.Input(true, false, true, false, false); // forward + left
        for (int i = 0; i < 60; i++) s = MountPhysics.step(s, diagonal, -90f, PARAMS, wall); // yaw -90 faces +X
        assertTrue(s.x() <= 3 - 0.4 + 1e-6, "x=" + s.x());
        assertEquals(1.0, s.y(), 1e-9);
        assertTrue(s.z() != 0.5, "slid along the wall"); // left of facing +X is +Z? whichever, it moved
    }

    @Test
    void mountWalksOffLedgesAndFalls() {
        MountPhysics.World ledge = (x, y, z) -> (y == 0 && z < 3) ? 1.0 : 0.0; // floor only for z < 3, void after
        MountPhysics.State s = standing(0.5, 0.5);
        for (int i = 0; i < 40; i++) s = MountPhysics.step(s, FORWARD, 0f, PARAMS, ledge);
        assertFalse(s.grounded());
        assertTrue(s.y() < 1.0, "falling, y=" + s.y());
        assertTrue(s.vy() < 0);
    }

    @Test
    void mountHeadroomBlocksLowCeilings() {
        MountPhysics.World tunnel = (x, y, z) -> y == 0 ? 1.0 : (z >= 3 && y == 2 ? 1.0 : 0.0); // ceiling 1 above feet, body is 2 high
        MountPhysics.State s = standing(0.5, 0.5);
        for (int i = 0; i < 40; i++) s = MountPhysics.step(s, FORWARD, 0f, PARAMS, tunnel);
        assertTrue(s.z() < 3.0, "blocked by the low ceiling, z=" + s.z());
    }

    @Test
    void animationChangesOnlyOnStateChange() {
        AnimationTracker t = new AnimationTracker(0.23);
        assertNull(t.update(true, 0)); // already idle
        assertEquals(AnimationTracker.State.WALK, t.update(true, 0.2));
        assertNull(t.update(true, 0.2));
        assertNull(t.update(true, 0)); // touching a wall for a tick does not flicker
        assertNull(t.update(true, 0));
        assertEquals(AnimationTracker.State.IDLE, t.update(true, 0)); // third still tick
        assertEquals(AnimationTracker.State.JUMP, t.update(false, 0));
        assertNull(t.update(false, 0));
        assertEquals(AnimationTracker.State.LAND, t.update(true, 0.2)); // touchdown plays the landing first
        for (int i = 0; i < 7; i++) assertNull(t.update(true, 0.2));
        assertEquals(AnimationTracker.State.WALK, t.update(true, 0.2)); // then the gait
    }

    @Test
    void runStartsAboveTheThresholdAndGoesBackToWalk() {
        AnimationTracker t = new AnimationTracker(0.23);
        assertEquals(AnimationTracker.State.WALK, t.update(true, 0.18));
        assertEquals(AnimationTracker.State.RUN, t.update(true, 0.27));
        assertNull(t.update(true, 0.27));
        assertEquals(AnimationTracker.State.WALK, t.update(true, 0.18));
        // a landing without moving ends in idle, not in a stuck landing
        t.update(false, 0);
        assertEquals(AnimationTracker.State.LAND, t.update(true, 0));
        AnimationTracker.State last = null;
        for (int i = 0; i < 12; i++) { var c = t.update(true, 0); if (c != null) last = c; }
        assertEquals(AnimationTracker.State.IDLE, last);
    }

    @Test
    void sprintRunsFasterButNeverAboveASprintingPlayer() {
        MountPhysics.Params p = new MountPhysics.Params(0.18, 0.5, 0.42, 0.8, 2.0, 1.0);
        assertEquals(MountPhysics.MAX_SPEED, p.runSpeed());
        MountPhysics.Params q = new MountPhysics.Params(0.18, 0.27, 0.42, 0.8, 2.0, 1.0);
        MountPhysics.Input sprint = new MountPhysics.Input(true, false, false, false, false, true);
        assertEquals(0.27, MountPhysics.step(standing(0.5, 0.5), sprint, 0f, q, floor()).z() - 0.5, 1e-9);
        assertEquals(0.18, MountPhysics.step(standing(0.5, 0.5), FORWARD, 0f, q, floor()).z() - 0.5, 1e-9);
        // sprinting backwards or sideways does not speed up
        MountPhysics.Input back = new MountPhysics.Input(false, true, false, false, false, true);
        assertTrue(Math.abs(MountPhysics.step(standing(0.5, 0.5), back, 0f, q, floor()).z() - 0.5) < 0.18);
    }

    // ---- sprays and emojis

    private final AtomicLong clock = new AtomicLong(1_000);

    private SprayBook book(int perPlayer, int total) {
        return new SprayBook(new SprayBook.Limits(60_000, 30_000, perPlayer, total, 0.5), clock::get);
    }

    @Test
    void sprayCooldownAndExpiry() {
        SprayBook book = book(2, 10);
        UUID a = UUID.randomUUID();
        assertEquals(SprayBook.Verdict.OK, book.check(a, "w", 0, 0, 0));
        book.add(a, UUID.randomUUID(), "w", 0, 0, 0);
        assertEquals(SprayBook.Verdict.COOLDOWN, book.check(a, "w", 10, 0, 0));
        assertEquals(30_000, book.cooldownRemainingMillis(a));
        clock.addAndGet(30_001);
        assertEquals(SprayBook.Verdict.OK, book.check(a, "w", 10, 0, 0));
        assertTrue(book.expire().isEmpty());
        clock.addAndGet(30_000); // 60s after placing
        assertEquals(1, book.expire().size());
        assertEquals(0, book.size());
    }

    @Test
    void sprayLimitPerPlayerReplacesTheOldestAndGlobalLimitDenies() {
        SprayBook book = book(1, 2);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        book.add(a, first, "w", 0, 0, 0);
        clock.addAndGet(31_000);
        assertEquals(SprayBook.Verdict.OK, book.check(a, "w", 5, 0, 0));
        UUID second = UUID.randomUUID();
        assertEquals(List.of(first), book.add(a, second, "w", 5, 0, 0)); // oldest of a replaced
        assertEquals(1, book.ownedBy(a));
        book.add(b, UUID.randomUUID(), "w", 9, 0, 0);
        assertEquals(2, book.size());
        assertEquals(SprayBook.Verdict.CROWDED, book.check(c, "w", 20, 0, 0)); // max-total 2
        clock.addAndGet(31_000);
        assertEquals(SprayBook.Verdict.OK, book.check(a, "w", 30, 0, 0)); // a replaces its own, total unchanged
    }

    @Test
    void sprayMinimumSpacing() {
        SprayBook book = book(3, 10);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        book.add(a, UUID.randomUUID(), "w", 0, 0, 0);
        assertEquals(SprayBook.Verdict.TOO_CLOSE, book.check(b, "w", 0.3, 0, 0));
        assertEquals(SprayBook.Verdict.OK, book.check(b, "w", 0.6, 0, 0));
        assertEquals(SprayBook.Verdict.OK, book.check(b, "other", 0.3, 0, 0));
    }

    @Test
    void sprayGeometryFacesTheBlockNormal() {
        SprayGeometry.Placement north = SprayGeometry.place(1, 2, 3, 0, 0, -1, 0, 0.02);
        assertEquals(3 - 0.02, north.z(), 1e-9);
        assertEquals(-180f, Math.abs(north.yaw()) == 180f ? -180f : north.yaw()); // faces -Z
        assertEquals(0f, SprayGeometry.place(0, 0, 0, 0, 0, 1, 90, 0).yaw(), 1e-4);      // +Z -> yaw 0
        assertEquals(90f, SprayGeometry.place(0, 0, 0, -1, 0, 0, 0, 0).yaw(), 1e-4);     // -X -> yaw 90
        assertEquals(-90f, SprayGeometry.place(0, 0, 0, 1, 0, 0, 0, 0).yaw(), 1e-4);     // +X -> yaw -90
        assertEquals(-90f, SprayGeometry.place(0, 0, 0, 0, 1, 0, 0, 0).pitch());          // floor faces up
        assertEquals(90f, SprayGeometry.place(0, 0, 0, 0, -1, 0, 0, 0).pitch());          // ceiling faces down
        assertEquals(0.02, SprayGeometry.place(0, 0, 0, 0, 1, 0, 0, 0.02).y(), 1e-9);
    }

    @Test
    void emojiCooldown() {
        Cooldowns cooldowns = new Cooldowns(clock::get);
        UUID player = UUID.randomUUID();
        assertTrue(cooldowns.tryUse(player, 4_000));
        assertFalse(cooldowns.tryUse(player, 4_000));
        assertEquals(4, Cooldowns.seconds(cooldowns.remainingMillis(player)));
        clock.addAndGet(1_500);
        assertEquals(3, Cooldowns.seconds(cooldowns.remainingMillis(player))); // 2.5s left, rounded up
        clock.addAndGet(2_500);
        assertTrue(cooldowns.tryUse(player, 4_000));
        assertTrue(cooldowns.tryUse(UUID.randomUUID(), 4_000)); // independent per player
    }

    // ---- pets

    @Test
    void petStopsNearTheOwnerAndWalksOrRunsByDistance() {
        PetMath.Gait gait = new PetMath.Gait(1.8, 3.0, 0.12, 0.28, 6.0, 24);
        // inside the stop radius: no move
        PetMath.Step idle = PetMath.follow(new PetMath.Point(1, 0, 0), new PetMath.Point(0, 0, 0), gait, false);
        assertEquals(0, idle.speed(), 1e-9);
        // a little far: walks toward the owner along the line, never past the stop radius
        PetMath.Step walk = PetMath.follow(new PetMath.Point(4, 0, 0), new PetMath.Point(0, 0, 0), gait, false);
        assertEquals(0.12, walk.speed(), 1e-9);
        assertEquals(3.88, walk.to().x(), 1e-9);
        // far: runs
        assertEquals(0.28, PetMath.follow(new PetMath.Point(9, 0, 0), new PetMath.Point(0, 0, 0), gait, false).speed(), 1e-9);
        // very far: teleports beside the owner
        PetMath.Step tp = PetMath.follow(new PetMath.Point(40, 0, 0), new PetMath.Point(0, 0, 0), gait, false);
        assertTrue(tp.teleport());
        assertEquals(1.8, Math.hypot(tp.to().x(), tp.to().z()), 1e-9);
        // arrives exactly at the stop radius instead of crossing the owner
        PetMath.Step last = PetMath.follow(new PetMath.Point(1.85, 0, 0), new PetMath.Point(0, 0, 0), gait, true);
        assertTrue(last.to().x() >= 1.8 - 1e-9);
    }

    @Test
    void petKeepsRunningUntilItIsCloseAgain() {
        PetMath.Gait gait = new PetMath.Gait(1.8, 3.0, 0.12, 0.28, 6.0, 24);
        // already moving: keeps going from the resume radius (3.0) inwards, not stopping at once
        assertTrue(PetMath.follow(new PetMath.Point(2.5, 0, 0), new PetMath.Point(0, 0, 0), gait, true).speed() > 0);
        assertEquals(0, PetMath.follow(new PetMath.Point(2.5, 0, 0), new PetMath.Point(0, 0, 0), gait, false).speed(), 1e-9);
    }

    @Test
    void petGroundSnapFindsTheSurfaceBelow() {
        MountPhysics.World world = (x, y, z) -> y <= 2 ? 1.0 : 0.0; // solid up to y=3
        assertEquals(3.0, PetMath.groundY(world, 5.5, 5.5, 6.0, 8), 1e-9);
        assertEquals(6.0, PetMath.groundY((x, y, z) -> 0.0, 5.5, 5.5, 6.0, 8), 1e-9); // nothing: keeps the reference height
    }
}
