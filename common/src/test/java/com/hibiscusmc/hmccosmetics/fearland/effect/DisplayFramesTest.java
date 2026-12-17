package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

/** Parsing and poses of offset, rotate, orient and frames. */
class DisplayFramesTest {

    private static DisplaySpec parse(String yaml) throws IOException {
        return DisplaySpec.parse(YamlConfigurationLoader.builder().buildAndLoadString(yaml));
    }

    @Test
    void framesKeepThePreviousValueOfEveryMissingField() throws IOException {
        DisplaySpec spec = parse("""
            type: item
            item: "nexo:fx_martelo"
            offset: [0, 3, 0]
            scale: 2.0
            orient: facing
            life: 40
            frames:
              - { t: 10, offset: [0, 0.2, 0] }
              - { t: 14, rotate: [90, 0, 0] }
              - { t: 30, scale: [1, 2, 3] }
            """);
        assertEquals(DisplaySpec.Orient.FACING, spec.orient());
        assertArrayEquals(new float[] {0, 3, 0}, spec.offset());
        assertEquals(3, spec.frames().size());
        assertArrayEquals(new float[] {0, 0.2f, 0}, spec.frames().get(1).offset());
        assertArrayEquals(new float[] {90, 0, 0}, spec.frames().get(2).rotate());
        assertArrayEquals(new float[] {2, 2, 2}, spec.frames().get(1).scale());
        assertArrayEquals(new float[] {1, 2, 3}, spec.frames().get(2).scale());
    }

    @Test
    void anOldDisplayKeepsItsRandomYawAndAPosedOneIsFixedInTheWorld() throws IOException {
        DisplaySpec old = parse("{type: item, item: STONE}");
        assertNull(old.orient());
        assertTrue(old.frames().isEmpty());
        assertEquals(DisplaySpec.Orient.WORLD, parse("{type: item, item: STONE, offset: [1, 0, 0]}").orient());
        assertEquals(DisplaySpec.Orient.FACING,
            parse("{type: item, item: STONE, offset: [1, 0, 0], follow-yaw: true}").orient());
    }

    @Test
    void badFramesAreRejectedAndOffsetsClamped() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> parse("{type: item, item: STONE, frames: [{t: 5}, {t: 5}]}"));
        assertThrows(IllegalArgumentException.class, () -> parse("{type: item, item: STONE, frames: [{offset: [0, 1, 0]}]}"));
        assertThrows(IllegalArgumentException.class, () -> parse("{type: item, item: STONE, offset: [1, 2]}"));
        StringBuilder many = new StringBuilder("{type: item, item: STONE, frames: [");
        for (int i = 1; i <= DisplaySpec.MAX_FRAMES + 1; i++) many.append("{t: ").append(i).append("},");
        assertThrows(IllegalArgumentException.class, () -> parse(many.append("]}").toString()));
        assertArrayEquals(new float[] {16, -16, 0}, parse("{type: item, item: STONE, offset: [99, -99, 0]}").offset());
    }

    @Test
    void aKeyframeIsOnePoseWithMinecraftSigns() throws IOException {
        DisplaySpec spec = parse("{type: item, item: STONE, frames: [{t: 10, offset: [0, 1, 2], rotate: [0, 90, 0]}]}");
        Transformation pose = EffectDisplays.transformation(spec, spec.frames().getFirst(), EffectDisplays.Variation.NONE);
        assertEquals(new Vector3f(0, 1, 2), pose.getTranslation());
        // yaw +90 turns "forward" (+z) to the right, which is -x
        Vector3f forward = pose.getLeftRotation().transform(new Vector3f(0, 0, 1));
        assertTrue(forward.distance(-1, 0, 0) < 1.0e-5, forward.toString());
        Vector3f down = EffectDisplays.rotation(new float[] {90, 0, 0}).transform(new Vector3f(0, 0, 1));
        assertTrue(down.distance(0, -1, 0) < 1.0e-5, down.toString());
        assertTrue(EffectDisplays.rotation(new float[3]).equals(new Quaternionf(), 1.0e-6f));
    }

    @Test
    void reducedSeesHalfOffNothingAndHidingOthersOnlyTheOwn() {
        ViewerPrefs.Prefs reduced = new ViewerPrefs.Prefs(ViewerPrefs.Intensity.REDUZIDA, true);
        assertTrue(reduced.allows(false, 0));
        assertFalse(reduced.allows(false, 1));
        assertFalse(new ViewerPrefs.Prefs(ViewerPrefs.Intensity.DESATIVADA, true).allows(true, 0));
        ViewerPrefs.Prefs hide = new ViewerPrefs.Prefs(ViewerPrefs.Intensity.COMPLETA, false);
        assertTrue(hide.allows(true, 1));
        assertFalse(hide.allows(false, 0));
        assertEquals(ViewerPrefs.Intensity.REDUZIDA, ViewerPrefs.Intensity.byId("Reduzida"));
        assertNull(ViewerPrefs.Intensity.byId("x"));
    }
}
