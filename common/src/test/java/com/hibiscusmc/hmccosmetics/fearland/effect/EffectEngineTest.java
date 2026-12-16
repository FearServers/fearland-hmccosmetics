package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.bukkit.entity.Display;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EffectEngineTest {

    private static final double EPS = 1e-6;

    private static ConfigurationNode yaml(String text) throws IOException {
        return YamlConfigurationLoader.builder().buildAndLoadString(text);
    }

    private static double horizontal(Shape shape, int i) {
        double[] o = shape.offsets();
        return Math.hypot(o[i * 3], o[i * 3 + 2]);
    }

    @Test
    void absentShapeIsNullAndPointIsOne() throws IOException {
        assertNull(Shape.parse(yaml("{}").node("shape")));
        assertEquals(1, Shape.POINT.size());
        assertEquals(1, Shape.parse(yaml("shape: {type: point, points: 30}").node("shape")).size());
    }

    @Test
    void ringPointsLieOnTheRadius() throws IOException {
        Shape ring = Shape.parse(yaml("shape: {type: ring, radius: 1.5, points: 12}").node("shape"));
        assertEquals(12, ring.size());
        for (int i = 0; i < 12; i++) {
            assertEquals(1.5, horizontal(ring, i), EPS);
            assertEquals(0, ring.offsets()[i * 3 + 1], EPS);
        }
    }

    @Test
    void pointsAreClampedAndDefaulted() throws IOException {
        assertEquals(Shape.MAX_POINTS, Shape.parse(yaml("shape: {type: sphere, points: 500}").node("shape")).size());
        assertEquals(1, Shape.parse(yaml("shape: {type: ring, points: -3}").node("shape")).size());
        assertEquals(16, Shape.parse(yaml("shape: {type: disc}").node("shape")).size());
    }

    @Test
    void sphereAndDiscStayInsideTheRadius() throws IOException {
        Shape sphere = Shape.parse(yaml("shape: {type: sphere, radius: 2, points: 40}").node("shape"));
        Shape disc = Shape.parse(yaml("shape: {type: disc, radius: 2, points: 40}").node("shape"));
        for (int i = 0; i < 40; i++) {
            double[] o = sphere.offsets();
            assertEquals(2, Math.sqrt(o[i * 3] * o[i * 3] + o[i * 3 + 1] * o[i * 3 + 1] + o[i * 3 + 2] * o[i * 3 + 2]), EPS);
            assertTrue(horizontal(disc, i) <= 2 + EPS);
        }
    }

    @Test
    void helixRisesToItsHeightAndBeamIsVertical() throws IOException {
        Shape helix = Shape.parse(yaml("shape: {type: helix, radius: 1, height: 3, turns: 2, points: 20}").node("shape"));
        assertEquals(0, helix.offsets()[1], EPS);
        assertEquals(3, helix.offsets()[19 * 3 + 1], EPS);
        for (int i = 0; i < 20; i++) assertEquals(1, horizontal(helix, i), EPS);
        Shape beam = Shape.parse(yaml("shape: {type: beam, height: 4, points: 5}").node("shape"));
        for (int i = 0; i < 5; i++) assertEquals(0, horizontal(beam, i), EPS);
        assertEquals(4, beam.offsets()[4 * 3 + 1], EPS);
        Shape spiral = Shape.parse(yaml("shape: {type: spiral, radius: 2, points: 10}").node("shape"));
        assertEquals(0, horizontal(spiral, 0), EPS);
        assertEquals(2, horizontal(spiral, 9), EPS);
    }

    @Test
    void starAlternatesOuterAndInnerAndPolygonStaysWithinRadius() throws IOException {
        Shape star = Shape.parse(yaml("shape: {type: star, radius: 1, sides: 5, points: 10}").node("shape"));
        assertEquals(10, star.size());
        assertEquals(1, horizontal(star, 0), EPS);      // outer tip
        assertEquals(0.45, horizontal(star, 1), EPS);   // inner corner
        Shape polygon = Shape.parse(yaml("shape: {type: polygon, radius: 1, sides: 4, points: 16}").node("shape"));
        for (int i = 0; i < 16; i++) assertTrue(horizontal(polygon, i) <= 1 + EPS);
    }

    @Test
    void tiltNinetyMakesARingVerticalAndMotionPointsOutward() throws IOException {
        Shape ring = Shape.parse(yaml("shape: {type: ring, radius: 1, points: 8, tilt: 90, motion: outward}").node("shape"));
        double maxY = 0;
        for (int i = 0; i < 8; i++) maxY = Math.max(maxY, Math.abs(ring.offsets()[i * 3 + 1]));
        assertEquals(1, maxY, EPS);
        double[] o = ring.offsets(), d = ring.directions();
        assertEquals(1, o[0] * d[0] + o[1] * d[1] + o[2] * d[2], EPS); // unit direction along the offset
        Shape up = Shape.parse(yaml("shape: {type: ring, motion: up}").node("shape"));
        assertEquals(1, up.directions()[1], EPS);
    }

    @Test
    void unknownShapeOrMotionFails() {
        assertThrows(IllegalArgumentException.class, () -> Shape.parse(yaml("shape: {type: cube}").node("shape")));
        assertThrows(IllegalArgumentException.class, () -> Shape.parse(yaml("shape: {motion: sideways}").node("shape")));
    }

    @Test
    void displayDefaultsAndClamps() throws IOException {
        DisplaySpec item = DisplaySpec.parse(yaml("display: {item: 'nexo:cosm_crown', life: 500, spin: 360, scale: 0.6, to-scale: [1.2, 1.4, 1.2], brightness: 40}").node("display"));
        assertEquals(DisplaySpec.Type.ITEM, item.type());
        assertEquals(DisplaySpec.MAX_LIFE, item.life());
        assertArrayEquals(new float[] {0.6f, 0.6f, 0.6f}, item.scale());
        assertArrayEquals(new float[] {1.2f, 1.4f, 1.2f}, item.toScale());
        assertEquals(15, item.brightness());
        assertEquals(Display.Billboard.FIXED, item.billboard());
        assertEquals(3, item.segments(), "360 degrees in 120-degree segments");

        DisplaySpec text = DisplaySpec.parse(yaml("display: {type: text, text: '<#fcc850>✦', life: 1}").node("display"));
        assertEquals(DisplaySpec.MIN_LIFE, text.life());
        assertEquals(Display.Billboard.CENTER, text.billboard());
        assertArrayEquals(text.scale(), text.toScale());
        assertEquals(-1, text.brightness());
        assertEquals(1, text.segments());
        assertNull(DisplaySpec.parse(yaml("{}").node("display")));
    }

    @Test
    void displayWithoutContentFails() {
        assertThrows(IllegalArgumentException.class, () -> DisplaySpec.parse(yaml("display: {type: block}").node("display")));
        assertThrows(IllegalArgumentException.class, () -> DisplaySpec.parse(yaml("display: {type: item, block: 'minecraft:stone'}").node("display")));
    }

    @Test
    void sequenceKeepsDisplayStepsAndCapsDisplaysPerStep() throws IOException {
        EffectSequence sequence = EffectSequence.parse(yaml("""
            effects:
              - display: {type: block, block: 'minecraft:black_concrete', rise: 0.8}
                shape: {type: ring, points: 40}
              - {delay: 5, display: {type: text}}
            """), "t");
        assertEquals(1, sequence.steps().size(), "the text display without text is skipped");
        EffectSpec step = sequence.steps().getFirst().spec();
        assertFalse(step.isEmpty());
        assertEquals(EffectDisplays.PER_STEP, step.displayCount());
    }

    @Test
    void displayBudgetStopsAtItsLimit() {
        EffectDisplays.Budget budget = EffectDisplays.Budget.sequence();
        int taken = 0;
        while (budget.take()) taken++;
        assertEquals(EffectDisplays.PER_SEQUENCE, taken);
    }

    @Test
    void particlesPerStepAreClamped() throws IOException {
        EffectSpec spec = EffectSpec.parse(yaml("sound: minecraft:ui.toast.in\ncount: 50\nshape: {type: sphere, points: 64}\n"));
        assertEquals(64, spec.shape().size());
        assertTrue(spec.countPerPoint() * spec.shape().size() <= EffectSpec.MAX_PARTICLES);
        assertEquals(4, spec.countPerPoint());
        EffectSpec single = EffectSpec.parse(yaml("sound: minecraft:ui.toast.in\ncount: 3\n"));
        assertEquals(3, single.countPerPoint());
        assertEquals(1, single.shape().size());
    }

    @Test
    void orbitParsesClampsAndCircles() throws IOException {
        OrbitSpec orbit = OrbitSpec.parse(yaml("orbit: {elements: 9, item: 'minecraft:amethyst_shard', radius: 0.9, y: 1.1, bob: 0, speed: 120}").node("orbit"));
        assertEquals(OrbitSpec.MAX_ELEMENTS, orbit.elements());
        assertEquals(DisplaySpec.Type.ITEM, orbit.type());
        double[] a = orbit.offset(0, 0);
        assertEquals(0.9, Math.hypot(a[0], a[2]), EPS);
        assertEquals(1.1, a[1], EPS);
        double[] later = orbit.offset(0, 20); // one second at 120 deg/s
        assertEquals(Math.toRadians(120), Math.atan2(later[2], later[0]), EPS);
        assertNull(OrbitSpec.parse(yaml("{}").node("orbit")));
        assertThrows(IllegalArgumentException.class, () -> OrbitSpec.parse(yaml("orbit: {elements: 2}").node("orbit")));
        assertEquals(DisplaySpec.Type.TEXT, OrbitSpec.parse(yaml("orbit: {text: '✦'}").node("orbit")).type());
    }

    @Test
    void landFiresOnceAfterMinimumAirTime() {
        LandTracker lands = new LandTracker();
        UUID a = UUID.randomUUID();
        assertFalse(lands.landed(a, true, 0), "no jump, no landing");
        lands.jumped(a, 1000);
        assertTrue(lands.airborne(a));
        assertFalse(lands.landed(a, true, 1050), "still the jump's own ground packets");
        assertFalse(lands.landed(a, false, 1300), "in the air");
        assertTrue(lands.landed(a, true, 1400));
        assertFalse(lands.landed(a, true, 1450), "once per jump");
        lands.jumped(a, 2000);
        assertFalse(lands.landed(a, true, 2000 + LandTracker.MAX_AIR_MILLIS + 1), "a jump too old is forgotten");
        assertFalse(lands.airborne(a));
        lands.jumped(a, 0);
        lands.forget(a);
        assertFalse(lands.airborne(a));
    }

    @Test
    void auraParticleRoundsKeepFiveTickCadence() {
        int rounds = 0;
        for (long ticks = 2; ticks <= 100; ticks += 2) if (AuraFeature.newRound(ticks, 2)) rounds++;
        assertEquals(20, rounds);
    }

    @Test
    void textFadeStaysInsideTheLifeWithItsJumpBetweenTheRamps() {
        for (int life = DisplaySpec.MIN_LIFE; life <= DisplaySpec.MAX_LIFE; life++) {
            EffectDisplays.Fade fade = EffectDisplays.Fade.of(life);
            assertEquals(fade.start() + fade.first(), fade.jump(), "life " + life);
            assertTrue(fade.jump() + 1 + fade.second() <= life + 1, "life " + life);
        }
    }
}
