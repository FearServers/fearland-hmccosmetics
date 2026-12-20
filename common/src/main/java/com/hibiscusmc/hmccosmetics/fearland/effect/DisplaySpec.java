package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import org.bukkit.Color;
import org.bukkit.entity.Display;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A temporary Display entity of one effect step ({@code display:}); see {@link EffectDisplays} for the spawning.
 * <pre>
 * display:
 *   type: item                 # item|block|text
 *   item: "nexo:cosm_crown"    # or minecraft:&lt;item&gt;
 *   block: "minecraft:black_concrete"
 *   text: "&lt;#fcc850&gt;✦"        # MiniMessage from the catalog
 *   scale: [0.6, 0.6, 0.6]     # or a number
 *   to-scale: [1.2, 1.2, 1.2]  # default: scale
 *   rise: 0.8                  # blocks risen during the life
 *   spin: 360                  # degrees around Y during the life
 *   life: 30                   # ticks, 5..100
 *   billboard: fixed           # fixed|center|vertical|horizontal
 *   glow: "#ffd866"
 *   brightness: 15             # 0..15
 *   offset: [0, 3, 0]          # start position relative to the anchor, blocks (+/-16)
 *   rotate: [0, 0, 0]          # degrees pitch, yaw, roll (Minecraft signs: pitch+ looks down, yaw+ turns right)
 *   orient: facing             # facing: offset [left, up, forward] and yaw follow the target; world: world axes
 *   frames:                    # up to 8 keyframes; a missing field keeps the previous value
 *     - { t: 10, offset: [0, 0.2, 0], rotate: [0, 0, 0], scale: 2.0 }
 * </pre>
 * {@code t} is the tick (from the spawn) at which the state is reached; the client interpolates, one transformation
 * update per keyframe (it takes the short way round, so keep each step under 180 degrees). With {@code frames},
 * {@code rise}, {@code spin} and {@code to-scale} are ignored and {@code fade} only fades text. Without {@code orient},
 * a display with offset, rotate or frames is {@code world} (or {@code facing} with {@code follow-yaw}); any other keeps
 * its random or followed yaw. With a non-fixed billboard x and z of the offset are relative to the viewer's camera.
 * Trails and sequences may also vary and fade each spawn:
 * <pre>
 *   texts: ["6", "7"]          # or items: [...]; one is picked at random (instead of text/item)
 *   scatter: [0.4, 0.3, 0.4]   # random offset, +/- blocks per axis
 *   scale-random: 0.3          # +/- fraction of the scale
 *   roll: 30                   # random roll, +/- degrees (also with billboard center)
 *   follow-yaw: true           # keep the anchor's yaw (footprints); default: random yaw when fixed
 *   fade: true                 # second half of the life: text fades out, items and blocks shrink away
 *   flicker: 4                 # pick another text every N ticks (glitch)
 * </pre>
 * Only strings are kept; items and blocks are resolved on first use ({@link EffectMaterials}).
 */
public record DisplaySpec(@NotNull Type type, @Nullable String item, @Nullable String block, @Nullable String text,
                          float @NotNull [] scale, float @NotNull [] toScale, double rise, double spin, int life,
                          @NotNull Display.Billboard billboard, @Nullable Color glow, int brightness,
                          @NotNull List<String> variants, double @NotNull [] scatter, double scaleRandom, double roll,
                          boolean followYaw, boolean fade, int flicker,
                          float @NotNull [] offset, float @NotNull [] rotate, @Nullable Orient orient,
                          @NotNull List<Frame> frames) {

    public static final int MIN_LIFE = 5;
    public static final int MAX_LIFE = 100;
    public static final double MAX_SPIN = 1440;

    public static final int MAX_FRAMES = 8;
    public static final double MAX_OFFSET = 16;

    public enum Type { ITEM, BLOCK, TEXT }

    public enum Orient { FACING, WORLD }

    /** The complete state at tick {@code t} (inherited values already filled in). */
    public record Frame(int t, float @NotNull [] offset, float @NotNull [] rotate, float @NotNull [] scale) {
    }

    /** Null when absent. Missing content for the type throws (the step is skipped with a warning). */
    public static @Nullable DisplaySpec parse(@NotNull ConfigurationNode node) {
        if (node.virtual()) return null;
        Type type = Type.valueOf(node.node("type").getString("item").toUpperCase(Locale.ROOT));
        List<String> variants = node.node(type == Type.TEXT ? "texts" : "items").childrenList().stream()
            .map(child -> child.getString("")).filter(v -> !v.isBlank()).toList();
        String first = variants.isEmpty() ? null : variants.getFirst();
        String item = node.node("item").getString(type == Type.ITEM && first != null ? first : "");
        String block = node.node("block").getString();
        String text = node.node("text").getString(type == Type.TEXT && first != null ? first : "");
        switch (type) {
            case ITEM -> require(item, "display.item");
            case BLOCK -> require(block, "display.block");
            case TEXT -> require(text, "display.text");
        }
        if (variants.isEmpty() && type != Type.BLOCK) variants = List.of(type == Type.ITEM ? item : text);
        double[] scatter = new double[3];
        List<? extends ConfigurationNode> spread = node.node("scatter").childrenList();
        for (int i = 0; i < Math.min(3, spread.size()); i++) scatter[i] = Math.max(0, Math.min(4, spread.get(i).getDouble()));
        float[] scale = vector(node.node("scale"), type == Type.TEXT ? 1f : 0.5f);
        float[] toScale = node.node("to-scale").virtual() ? scale.clone() : vector(node.node("to-scale"), scale[0]);
        String glowText = node.node("glow").getString();
        Color glow = glowText == null ? null : Color.fromRGB(Integer.parseInt(glowText.replace("#", ""), 16));
        int brightness = node.node("brightness").virtual() ? -1 : Math.max(0, Math.min(15, node.node("brightness").getInt(15)));
        float[] offset = triple(node.node("offset"), new float[3], MAX_OFFSET);
        float[] rotate = triple(node.node("rotate"), new float[3], MAX_SPIN);
        List<Frame> frames = frames(node.node("frames"), offset, rotate, scale);
        boolean posed = !node.node("offset").virtual() || !node.node("rotate").virtual() || !frames.isEmpty();
        boolean followYaw = node.node("follow-yaw").getBoolean(false);
        String orientText = node.node("orient").getString();
        Orient orient = orientText != null ? Orient.valueOf(orientText.toUpperCase(Locale.ROOT))
            : posed ? (followYaw ? Orient.FACING : Orient.WORLD) : null;
        return new DisplaySpec(type, item, block, text, scale, toScale,
            Math.max(-8, Math.min(8, node.node("rise").getDouble(0))),
            Math.max(-MAX_SPIN, Math.min(MAX_SPIN, node.node("spin").getDouble(0))),
            Math.max(MIN_LIFE, Math.min(MAX_LIFE, node.node("life").getInt(30))),
            Display.Billboard.valueOf(node.node("billboard").getString(type == Type.TEXT ? "center" : "fixed").toUpperCase(Locale.ROOT)),
            glow, brightness, variants, scatter, Math.max(0, Math.min(0.9, node.node("scale-random").getDouble(0))),
            Math.max(0, Math.min(180, node.node("roll").getDouble(0))), followYaw,
            node.node("fade").getBoolean(false), Math.max(0, Math.min(MAX_LIFE, node.node("flicker").getInt(0))),
            offset, rotate, orient, frames);
    }

    /** At most {@value #MAX_FRAMES} keyframes with strictly increasing {@code t} (1..100); others throw. */
    private static List<Frame> frames(ConfigurationNode node, float[] offset, float[] rotate, float[] scale) {
        List<? extends ConfigurationNode> list = node.childrenList();
        if (list.size() > MAX_FRAMES) throw new IllegalArgumentException("display.frames has more than " + MAX_FRAMES);
        List<Frame> frames = new ArrayList<>(list.size());
        int previous = 0;
        for (ConfigurationNode child : list) {
            int t = Math.min(MAX_LIFE, child.node("t").getInt(0));
            if (t <= previous) throw new IllegalArgumentException("display.frames: t must be 1.." + MAX_LIFE + " and increase");
            previous = t;
            offset = triple(child.node("offset"), offset, MAX_OFFSET);
            rotate = triple(child.node("rotate"), rotate, MAX_SPIN);
            if (!child.node("scale").virtual()) scale = vector(child.node("scale"), scale[0]);
            frames.add(new Frame(t, offset, rotate, scale));
        }
        return List.copyOf(frames);
    }

    /** A list of 3 numbers clamped to +/-{@code max}; {@code previous} when absent. */
    private static float[] triple(ConfigurationNode node, float[] previous, double max) {
        if (node.virtual()) return previous;
        List<? extends ConfigurationNode> list = node.childrenList();
        if (list.size() != 3) throw new IllegalArgumentException("display offset and rotate need [a, b, c]");
        float[] out = new float[3];
        for (int i = 0; i < 3; i++) out[i] = (float) Math.max(-max, Math.min(max, list.get(i).getDouble()));
        return out;
    }

    private static void require(String value, String key) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(key + " is required");
    }

    /** A number (uniform) or a list of 3; each axis clamped to 0..8. */
    static float[] vector(ConfigurationNode node, float fallback) {
        List<? extends ConfigurationNode> list = node.childrenList();
        if (list.isEmpty()) {
            float v = clampScale((float) node.getDouble(fallback));
            return new float[] {v, v, v};
        }
        float x = clampScale((float) list.get(0).getDouble(fallback));
        float y = list.size() > 1 ? clampScale((float) list.get(1).getDouble(fallback)) : x;
        float z = list.size() > 2 ? clampScale((float) list.get(2).getDouble(fallback)) : x;
        return new float[] {x, y, z};
    }

    private static float clampScale(float v) {
        return Math.max(0f, Math.min(8f, v));
    }

    /**
     * Client interpolation slerps rotations the short way, so a spin is split into segments of at most 120 degrees,
     * each one transformation update; without spin there is a single update.
     */
    public int segments() {
        return Math.max(1, (int) Math.ceil(Math.abs(spin) / 120.0));
    }
}
