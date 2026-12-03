package com.hibiscusmc.hmccosmetics.fearland.emote;

import com.hibiscusmc.hmccosmetics.fearland.effect.EffectSpec;
import me.lojosho.shaded.configurate.ConfigurationNode;
import org.bukkit.entity.Pose;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * The frame script of one emote (design.md, EMOTE). Pure data plus the scheduling rules, so it is unit-tested
 * without a server.
 * <pre>
 * emote:
 *   duration: 80        # ticks; 0 = until cancelled (capped by emotes.max-duration-ticks)
 *   loop: 20            # frames repeat every N ticks; 0 = frames fire once at their absolute tick
 *   pose: SLEEPING      # SWIMMING | SLEEPING, fixed pose for the whole emote
 *   seat: true          # mount an invisible seat at the feet (vanilla sitting)
 *   frames:
 *     - {at: 0, swing: MAIN, sneak: true, jump: 0.2, effect: {...EffectSpec}}
 * </pre>
 */
public final class EmoteScript {

    public enum Swing { MAIN, OFF, BOTH }

    /** One step; unset members do nothing. {@code sneak} is tri-state (null = leave as is). */
    public record Frame(int at, @Nullable Swing swing, @Nullable Boolean sneak, double jump, @NotNull EffectSpec effect) {
    }

    private final int duration;
    private final int loop;
    private final Pose pose;
    private final boolean seat;
    private final Map<Integer, List<Frame>> byTick;

    public EmoteScript(int duration, int loop, @Nullable Pose pose, boolean seat, @NotNull List<Frame> frames) {
        if (duration < 0 || loop < 0) throw new IllegalArgumentException("duration and loop must be >= 0");
        if (pose != null && pose != Pose.SWIMMING && pose != Pose.SLEEPING) {
            throw new IllegalArgumentException("pose must be SWIMMING or SLEEPING, not " + pose);
        }
        this.duration = duration;
        this.loop = loop;
        this.pose = pose;
        this.seat = seat;
        Map<Integer, List<Frame>> index = new HashMap<>();
        for (Frame frame : frames) {
            if (frame.at() < 0) throw new IllegalArgumentException("frame at must be >= 0");
            if (loop > 0 && frame.at() >= loop) throw new IllegalArgumentException("frame at " + frame.at() + " is outside loop " + loop);
            index.computeIfAbsent(frame.at(), k -> new ArrayList<>()).add(frame);
        }
        this.byTick = index;
    }

    public static @NotNull EmoteScript parse(@NotNull ConfigurationNode node, @NotNull Function<ConfigurationNode, EffectSpec> effects) {
        String poseName = node.node("pose").getString();
        Pose pose = poseName == null ? null : Pose.valueOf(poseName.toUpperCase(Locale.ROOT));
        List<Frame> frames = new ArrayList<>();
        for (ConfigurationNode frame : node.node("frames").childrenList()) {
            String swing = frame.node("swing").getString();
            Boolean sneak = frame.node("sneak").virtual() ? null : frame.node("sneak").getBoolean();
            ConfigurationNode effect = frame.node("effect");
            frames.add(new Frame(frame.node("at").getInt(0),
                swing == null ? null : swing(swing),
                sneak, frame.node("jump").getDouble(0), effect.virtual() ? EffectSpec.NONE : effects.apply(effect)));
        }
        return new EmoteScript(node.node("duration").getInt(0), node.node("loop").getInt(0), pose, node.node("seat").getBoolean(false), frames);
    }

    /** YAML 1.1 reads an unquoted OFF as false; accept both so a missing quote does not break the emote. */
    private static Swing swing(String text) {
        String upper = text.toUpperCase(Locale.ROOT);
        return upper.equals("FALSE") ? Swing.OFF : Swing.valueOf(upper);
    }

    public int duration() {
        return duration;
    }

    public int loop() {
        return loop;
    }

    public @Nullable Pose pose() {
        return pose;
    }

    public boolean seat() {
        return seat;
    }

    /** Frames that fire at {@code tick} (ticks since the start; the loop wraps it). */
    public @NotNull List<Frame> framesAt(int tick) {
        int inLoop = loop > 0 ? tick % loop : tick;
        return byTick.getOrDefault(inLoop, List.of());
    }

    /** The real length: the script's duration, never above {@code maxTicks}; "until cancelled" runs the cap. */
    public int effectiveDuration(int maxTicks) {
        return duration > 0 ? Math.min(duration, maxTicks) : maxTicks;
    }

    public boolean finished(int tick, int maxTicks) {
        return tick >= effectiveDuration(maxTicks);
    }
}
