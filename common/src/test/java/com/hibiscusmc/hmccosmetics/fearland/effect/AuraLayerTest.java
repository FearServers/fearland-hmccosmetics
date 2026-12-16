package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AuraLayerTest {

    private static final double EPS = 1e-6;

    private static ConfigurationNode yaml(String text) throws IOException {
        return YamlConfigurationLoader.builder().buildAndLoadString(text);
    }

    private static AuraLayer layer(String text) throws IOException {
        return AuraLayer.parse(yaml(text));
    }

    private static double[] at(AuraLayer layer, int index, long ticks) {
        double[] out = new double[3];
        layer.offset(index, ticks, out);
        return out;
    }

    @Test
    void ringTurnsAtItsSpeedAndDirection() throws IOException {
        AuraLayer ring = layer("{path: ring, count: 4, text: a, radius: 1.5, y: 1.0, speed: 90}");
        assertArrayEquals(new double[] {1.5, 1.0, 0}, at(ring, 0, 0), EPS);
        assertArrayEquals(new double[] {0, 1.0, 1.5}, at(ring, 0, 20), EPS);
        assertArrayEquals(new double[] {0, 1.0, 1.5}, at(ring, 1, 0), EPS);
        AuraLayer back = layer("{path: ring, count: 4, text: a, radius: 1.5, speed: -90}");
        assertEquals(-1.5, at(back, 0, 20)[2], EPS);
    }

    @Test
    void tiltLeavesThePlaneAndKeepsTheRadius() throws IOException {
        AuraLayer tilted = layer("{path: ring, count: 8, text: a, radius: 1, y: 1, speed: 0, tilt: 90, tilt-yaw: 90}");
        double highest = 0;
        for (int i = 0; i < 8; i++) {
            double[] p = at(tilted, i, 0);
            assertEquals(1, Math.sqrt(p[0] * p[0] + (p[1] - 1) * (p[1] - 1) + p[2] * p[2]), EPS);
            highest = Math.max(highest, p[1]);
        }
        assertEquals(2, highest, EPS);
    }

    @Test
    void helixNarrowsAlongItsPathAndFlows() throws IOException {
        AuraLayer helix = layer("{path: helix, count: 10, text: a, radius: 2, radius-to: 0, height: 2, y: 0, speed: 0}");
        for (int i = 0; i < 10; i++) {
            double[] p = at(helix, i, 0);
            assertEquals(2 * (1 - i / 10.0), Math.hypot(p[0], p[2]), EPS);
            assertEquals(2 * i / 10.0, p[1], EPS);
        }
        AuraLayer flowing = layer("{path: helix, count: 10, text: a, height: 2, y: 0, flow: 0.5}");
        assertEquals(1.0, at(flowing, 0, 20)[1], EPS);
    }

    @Test
    void scatterAndBoltStayInTheirCylinderAndReRollEveryPeriod() throws IOException {
        for (String path : List.of("scatter", "bolt")) {
            AuraLayer l = layer("{path: " + path + ", count: 24, strands: 3, particle: {sound: minecraft:ui.toast.in}, radius: 1, height: 2, y: 0.5, every: 4}");
            for (long ticks = 0; ticks < 80; ticks += 2) {
                for (int i = 0; i < l.count(); i++) {
                    double[] p = at(l, i, ticks);
                    assertTrue(Math.hypot(p[0], p[2]) < 1.3, path);
                    assertTrue(p[1] >= 0.3 && p[1] <= 2.7, path + " " + p[1]);
                }
            }
            assertArrayEquals(at(l, 5, 8), at(l, 5, 10), EPS, path + ": same roll");
            assertNotEquals(at(l, 5, 8)[0], at(l, 5, 12)[0], path + ": next roll");
        }
    }

    @Test
    void windowMakesSequencesAndFramesCycle() throws IOException {
        AuraLayer l = layer("{text: a, frames: [a, b, c], frame-ticks: 4, window: {period: 40, from: 10, ticks: 10}}");
        assertFalse(l.active(0));
        assertTrue(l.active(10));
        assertTrue(l.active(58));
        assertFalse(l.active(20));
        assertEquals(List.of("a", "b", "c"), l.frames());
        assertEquals(0, l.frame(0, 0));
        assertEquals(1, l.frame(0, 4));
        assertEquals(0, l.frame(0, 12));
        assertEquals(2, l.frame(2, 0));
    }

    @Test
    void countsAreCappedAndTheContentIsExactlyOne() throws IOException {
        assertEquals(AuraLayer.MAX_DISPLAYS, layer("{text: a, count: 99}").count());
        assertEquals(AuraLayer.MAX_POINTS, layer("{particle: {sound: minecraft:ui.toast.in}, count: 999}").count());
        assertThrows(IllegalArgumentException.class, () -> layer("{count: 2}"));
        assertThrows(IllegalArgumentException.class, () -> layer("{text: a, particle: {sound: minecraft:ui.toast.in}}"));
        assertThrows(IllegalArgumentException.class, () -> layer("{path: cube, text: a}"));
        assertEquals(4, layer("{text: a, every: 3}").every(), "updates run every 2 ticks");
    }

    @Test
    void theClassicOrbitKeepsItsPositionsAsALayer() throws IOException {
        OrbitSpec orbit = OrbitSpec.parse(yaml("{item: 'minecraft:stick', elements: 5, radius: 0.9, y: 1.1, bob: 0.2, speed: -130, tilt: 30}"));
        AuraLayer l = AuraLayer.of(orbit);
        for (long ticks = 0; ticks < 100; ticks += 14) {
            for (int i = 0; i < 5; i++) assertArrayEquals(orbit.offset(i, ticks), at(l, i, ticks), EPS);
        }
    }

    @Test
    void auraMixesClassicKeysAndLayersAndCapsDisplays() throws IOException {
        List<String> warnings = new ArrayList<>();
        AuraSpec spec = AuraSpec.parse(yaml("""
            effect: {sound: minecraft:ui.toast.in}
            orbit: {text: x, elements: 6}
            layers:
              - {text: a, count: 12}
              - {path: nope, text: b}
              - {particle: {sound: minecraft:ui.toast.in}}
            """), warnings::add);
        assertEquals(3, spec.layers().size(), "the bad layer is dropped, the orbit becomes a layer");
        assertEquals(AuraSpec.MAX_ENTITIES, spec.entities());
        assertEquals(2, warnings.size(), warnings.toString());
        assertTrue(AuraSpec.parse(yaml("{}"), warnings::add).isEmpty());
    }

    @Test
    void trailDisplayVariantsAndRandomLook() throws IOException {
        DisplaySpec text = DisplaySpec.parse(yaml("display: {type: text, texts: [a, b], roll: 30, scale-random: 0.5, fade: true, flicker: 3, scatter: [0.5, 0, 9]}").node("display"));
        assertEquals(List.of("a", "b"), text.variants());
        assertEquals("a", text.text());
        assertArrayEquals(new double[] {0.5, 0, 4}, text.scatter(), EPS);
        assertEquals(2f, EffectDisplays.transformation(text, 0, new EffectDisplays.Variation(2, 0)).getScale().x, EPS);
        assertEquals(0f, EffectDisplays.transformation(text, 1, new EffectDisplays.Variation(0, 0)).getScale().x, EPS);
        assertEquals(List.of("minecraft:stick"), DisplaySpec.parse(yaml("display: {item: 'minecraft:stick'}").node("display")).variants());
    }
}
