package com.hibiscusmc.hmccosmetics.fearland.mount;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectSpec;
import me.lojosho.shaded.configurate.ConfigurationNode;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * <pre>
 * mount:
 *   type: MODEL | DISPLAY | ENTITY
 *   model: fearland_horn_mount          # MODEL: ModelEngine blueprint
 *   model-scale: 1.0                    # MODEL and ENTITY
 *   entity: SKELETON_HORSE              # ENTITY: a living mob, no AI
 *   blocks:                             # DISPLAY: BlockDisplays; translation = min corner relative to the point
 *     - {block: WHITE_WOOL, scale: [1.6, 0.5, 1.6], translation: [-0.8, 0.0, -0.8]}   # on the ground under the rider
 *   seat-height: 0.9                    # MODEL/DISPLAY: height of the rider's feet above the ground
 *   speed: 0.2                          # blocks/tick, clamped to 0.28 (sprint)
 *   jump: 0.42                          # vertical velocity of a jump; 0 = no jump
 *   hover: 0.0                          # constant lift above the ground (<= 0.6), no flight
 *   run-speed: 0.27                     # while sprinting, clamped to 0.28
 *   seat-back: 0.3                      # MODEL: rider sits this far behind the model origin
 *   animations: {idle: ., walk: ., run: ., jump: ., land: .}   # MODEL, names after the last dot of the blueprint animation
 *   animation-speed: {walk: 0.14, run: 0.29}   # ground speed at which the clips were authored
 *   seat-bob: {walk: [0.034, 2, 0], run: [0.08, 1, 0.1]}   # rider seat bob: amplitude, cycles per clip, phase
 * ENTITY mounts are ridden vanilla mobs: the client moves them (speed/jump clamped via attributes), no physics here.
 * effect: {...}                         # optional ambient EffectSpec, every effect-every ticks (10)
 * </pre>
 */
public record MountSpec(@NotNull String cosmeticId, @NotNull Type type, @Nullable String model, double modelScale,
                        @Nullable EntityType entity, @NotNull List<Part> blocks, double seatHeight, double speed,
                        double jump, double hover, @NotNull Gait gait, @NotNull EffectSpec effect, int effectEvery) {

    /**
     * Animation names and how the rider and the clips follow the gait: {@code runSpeed} (blocks/tick) while sprinting,
     * {@code walkRef}/{@code runRef} the ground speed at which the walk/run clip was authored (playback speed =
     * ground speed / ref, so the feet do not slide), {@code bob*} = {amplitude blocks, cycles per clip, phase} of the
     * rider's seat, {@code seatBack} how far behind the model origin the rider sits.
     */
    public record Gait(@Nullable String idle, @Nullable String walk, @Nullable String run, @Nullable String jump, @Nullable String land,
                       double runSpeed, double walkRef, double runRef, double[] bobWalk, double[] bobRun, double seatBack) {
    }

    public enum Type { MODEL, DISPLAY, ENTITY }

    /** One BlockDisplay of a DISPLAY mount. */
    public record Part(@NotNull BlockData block, float sx, float sy, float sz, float tx, float ty, float tz) {
    }

    public static @NotNull MountSpec parse(@NotNull FearlandCosmetic cosmetic) {
        ConfigurationNode mount = cosmetic.node("mount");
        Type type = Type.valueOf(mount.node("type").getString("ENTITY").toUpperCase(Locale.ROOT));
        String model = mount.node("model").getString();
        EntityType entity = null;
        List<Part> parts = new ArrayList<>();
        switch (type) {
            case MODEL -> {
                if (model == null) throw new IllegalArgumentException("mount " + cosmetic.getId() + ": MODEL needs mount.model");
            }
            case ENTITY -> {
                entity = EntityType.valueOf(mount.node("entity").getString("SKELETON_HORSE").toUpperCase(Locale.ROOT));
                Class<?> cls = entity.getEntityClass();
                if (cls == null || !org.bukkit.entity.LivingEntity.class.isAssignableFrom(cls) || org.bukkit.entity.Player.class.isAssignableFrom(cls)) {
                    throw new IllegalArgumentException("mount " + cosmetic.getId() + ": " + entity + " is not a living mob");
                }
            }
            case DISPLAY -> {
                for (ConfigurationNode block : mount.node("blocks").childrenList()) {
                    Material material = Material.matchMaterial(block.node("block").getString("WHITE_WOOL"));
                    if (material == null || !material.isBlock()) throw new IllegalArgumentException("mount " + cosmetic.getId() + ": unknown block " + block.node("block").getString());
                    float[] scale = vec(block.node("scale"), 1);
                    float[] translation = vec(block.node("translation"), 0);
                    parts.add(new Part(Bukkit.createBlockData(material), scale[0], scale[1], scale[2], translation[0], translation[1], translation[2]));
                }
                if (parts.isEmpty()) throw new IllegalArgumentException("mount " + cosmetic.getId() + ": DISPLAY needs mount.blocks");
            }
        }
        ConfigurationNode animations = mount.node("animations");
        double speed = Math.min(mount.node("speed").getDouble(0.2), MountPhysics.MAX_SPEED);
        Gait gait = new Gait(animations.node("idle").getString(), animations.node("walk").getString(), animations.node("run").getString(),
            animations.node("jump").getString(), animations.node("land").getString(),
            Math.max(speed, Math.min(mount.node("run-speed").getDouble(speed), MountPhysics.MAX_SPEED)),
            mount.node("animation-speed", "walk").getDouble(0), mount.node("animation-speed", "run").getDouble(0),
            triple(mount.node("seat-bob", "walk")), triple(mount.node("seat-bob", "run")), mount.node("seat-back").getDouble(0));
        EffectSpec effect = cosmetic.node("effect").virtual() ? EffectSpec.NONE : EffectSpec.parse(cosmetic.node("effect"));
        return new MountSpec(cosmetic.getId(), type, model, mount.node("model-scale").getDouble(1.0), entity, List.copyOf(parts),
            mount.node("seat-height").getDouble(0.0), speed,
            clampJump(mount.node("jump").getDouble(0.42)), Math.max(0, Math.min(0.6, mount.node("hover").getDouble(0.0))),
            gait, effect, Math.max(1, cosmetic.node("effect-every").getInt(10)));
    }

    /** Highest jump velocity a mount may have (a player jumps at ~0.42). */
    public static final double MAX_JUMP = 0.6;

    public static double clampJump(double jump) {
        return Math.max(0, Math.min(MAX_JUMP, jump));
    }

    private static double[] triple(ConfigurationNode node) {
        List<? extends ConfigurationNode> list = node.childrenList();
        double[] v = {0, 1, 0};
        for (int i = 0; i < 3 && i < list.size(); i++) v[i] = list.get(i).getDouble(v[i]);
        return v;
    }

    private static float[] vec(ConfigurationNode node, float fallback) {
        List<? extends ConfigurationNode> list = node.childrenList();
        float[] v = {fallback, fallback, fallback};
        for (int i = 0; i < 3 && i < list.size(); i++) v[i] = (float) list.get(i).getDouble(fallback);
        return v;
    }
}
