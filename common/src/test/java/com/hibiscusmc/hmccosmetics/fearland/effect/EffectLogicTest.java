package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EffectLogicTest {

    private static ConfigurationNode yaml(String text) throws IOException {
        return YamlConfigurationLoader.builder().buildAndLoadString(text);
    }

    @Test
    void singleEffectBecomesOneImmediateStep() throws IOException {
        EffectSequence sequence = EffectSequence.parse(yaml("""
            effect:
              sound: minecraft:block.amethyst_block.chime
              volume: 0.4
            """), "t");
        assertEquals(1, sequence.steps().size());
        assertEquals(0, sequence.steps().getFirst().delay());
        assertEquals(0.4f, sequence.steps().getFirst().spec().volume());
    }

    @Test
    void effectsListKeepsDelaysAndWinsOverEffect() throws IOException {
        EffectSequence sequence = EffectSequence.parse(yaml("""
            effect: {sound: minecraft:entity.player.levelup}
            effects:
              - {sound: minecraft:block.note_block.bell}
              - {delay: 10, sound: minecraft:block.note_block.chime, pitch: 2.0}
              - {delay: 99999, sound: minecraft:block.note_block.harp}
            """), "t");
        assertEquals(3, sequence.steps().size());
        assertEquals(0, sequence.steps().get(0).delay());
        assertEquals(10, sequence.steps().get(1).delay());
        assertEquals(2.0f, sequence.steps().get(1).spec().pitch());
        assertEquals(EffectSequence.MAX_DELAY_TICKS, sequence.steps().get(2).delay());
    }

    @Test
    void sequenceIsCappedAndBadStepsSkipped() throws IOException {
        StringBuilder text = new StringBuilder("effects:\n");
        for (int i = 0; i < 30; i++) text.append("  - {delay: ").append(i).append(", sound: minecraft:block.note_block.harp}\n");
        assertEquals(EffectSequence.MAX_STEPS, EffectSequence.parse(yaml(text.toString()), "t").steps().size());
        // a step with a malformed colour is dropped, the rest survives
        EffectSequence partial = EffectSequence.parse(yaml("""
            effects:
              - {sound: minecraft:block.note_block.harp, color: "zzz"}
              - {sound: minecraft:block.note_block.bell}
            """), "t");
        assertEquals(1, partial.steps().size());
    }

    @Test
    void missingOrEmptyEffectIsEmpty() throws IOException {
        assertTrue(EffectSequence.parse(yaml("slot: AURA\n"), "t").isEmpty());
        assertTrue(EffectSequence.parse(yaml("effect: {count: 3}\n"), "t").isEmpty());
    }

    @Test
    void specParsesSoundFieldsAndDefaults() throws IOException {
        EffectSpec spec = EffectSpec.parse(yaml("sound: minecraft:ui.toast.in\nradius: 12\n"));
        assertEquals("minecraft:ui.toast.in", spec.sound().asString());
        assertEquals(12, spec.radius());
        assertEquals(0.6f, spec.volume());
        assertEquals(0.2f, spec.withVolume(0.2f).volume());
        assertEquals(8, spec.withRadius(8).radius());
        assertTrue(EffectSpec.parse(yaml("{}")).isEmpty() || EffectSpec.parse(yaml("{}")) == EffectSpec.NONE);
    }

    @Test
    void trailEmitsOnlyAfterMinDistanceAndNeverStanding() {
        TrailThrottle throttle = new TrailThrottle();
        Object world = new Object();
        assertFalse(throttle.step(world, 0, 0, 0, 0.5), "first position only records");
        assertFalse(throttle.step(world, 0, 0, 0, 0.5), "standing still");
        assertFalse(throttle.step(world, 0.3, 0, 0, 0.5), "below the minimum");
        assertTrue(throttle.step(world, 0.6, 0, 0, 0.5));
        assertFalse(throttle.step(world, 0.7, 0, 0, 0.5), "measured from the last emission, not the last move");
        assertTrue(throttle.step(world, 0.6, 0, 0.5, 0.5));
        assertFalse(throttle.step(new Object(), 50, 0, 0, 0.5), "a world change only re-anchors");
    }

    @Test
    void strideFiresEveryStrideAndResetsAfterAPause() {
        StrideAccumulator walker = new StrideAccumulator();
        long t = 1000;
        assertFalse(walker.add(0.8, t, 1.7));
        assertFalse(walker.add(0.8, t += 50, 1.7));
        assertTrue(walker.add(0.3, t += 50, 1.7)); // 1.9 >= 1.7
        assertFalse(walker.add(1.0, t += 50, 1.7)); // 0.2 left + 1.0
        assertFalse(walker.add(1.2, t + 1000, 1.7), "a pause forgets the distance walked before it");
        assertFalse(walker.add(StrideAccumulator.MAX_STEP + 1, t + 1050, 1.7), "teleports do not count");
        assertFalse(walker.add(0.3, t + 1100, 1.7));
        assertTrue(walker.add(0.3, t + 1150, 1.7));
    }

    @Test
    void cooldownsEnforceTheWindowPerPlayer() {
        Cooldowns cooldowns = new Cooldowns();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        long window = 30 * 60_000L;
        assertTrue(cooldowns.tryAcquire(a, 0, window));
        assertFalse(cooldowns.tryAcquire(a, window - 1, window), "lobby -> smp -> lobby inside the window");
        assertTrue(cooldowns.tryAcquire(b, 10, window));
        assertTrue(cooldowns.tryAcquire(a, window, window));
        assertTrue(cooldowns.tryAcquire(a, window + 1, 0), "window 0 always announces");
        cooldowns.forget(a);
        assertTrue(cooldowns.tryAcquire(a, window + 2, window));
    }

    @Test
    void auraRoundsFollowEveryTicks() {
        assertEquals(1, AuraFeature.everyRounds(1));
        assertEquals(1, AuraFeature.everyRounds(5));
        assertEquals(2, AuraFeature.everyRounds(10));
        assertEquals(4, AuraFeature.everyRounds(20));
    }
}
