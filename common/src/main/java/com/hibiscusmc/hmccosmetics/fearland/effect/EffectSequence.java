package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The effect(s) of a cosmetic: either one {@code effect:} or {@code effects: [ {delay: <ticks>, ...EffectSpec} ]}.
 * Delayed steps are one scheduled task each; sequences belong to rare events (jump, teleport, kill), never per tick.
 */
public final class EffectSequence {

    public static final int MAX_STEPS = 30;
    public static final int MAX_DELAY_TICKS = 1200;
    public static final EffectSequence EMPTY = new EffectSequence(List.of());

    public record Step(int delay, @NotNull EffectSpec spec) {
    }

    private final List<Step> steps;

    EffectSequence(List<Step> steps) {
        this.steps = steps;
    }

    /** Reads {@code effects} (preferred) or {@code effect} from a cosmetic's node; bad steps are logged and skipped. */
    public static @NotNull EffectSequence parse(@NotNull ConfigurationNode cosmetic, @NotNull String id) {
        List<Step> steps = new ArrayList<>();
        List<? extends ConfigurationNode> list = cosmetic.node("effects").childrenList();
        if (!list.isEmpty()) {
            if (list.size() > MAX_STEPS) warn(id, "effects has " + list.size() + " steps; only the first " + MAX_STEPS + " are used", null);
            for (ConfigurationNode child : list.subList(0, Math.min(list.size(), MAX_STEPS))) {
                int delay = Math.max(0, Math.min(MAX_DELAY_TICKS, child.node("delay").getInt(0)));
                add(steps, delay, child, id);
            }
        } else {
            add(steps, 0, cosmetic.node("effect"), id);
        }
        return steps.isEmpty() ? EMPTY : new EffectSequence(List.copyOf(steps));
    }

    private static void add(List<Step> steps, int delay, ConfigurationNode node, String id) {
        try {
            EffectSpec spec = EffectSpec.parse(node);
            if (!spec.isEmpty()) steps.add(new Step(delay, spec));
        } catch (RuntimeException e) {
            warn(id, "invalid effect: " + e.getMessage(), e);
        }
    }

    private static void warn(String id, String message, Throwable error) {
        Logger.getLogger("HMCCosmetics").log(Level.WARNING, "Cosmetic " + id + ": " + message);
    }

    public boolean isEmpty() {
        return steps.isEmpty();
    }

    public @NotNull List<Step> steps() {
        return steps;
    }

    /** Ticks until the last step is gone: its delay plus the life of its display (particles: about a second). */
    public int durationTicks() {
        return steps.stream().mapToInt(s -> s.delay() + (s.spec().display() == null ? 20 : s.spec().display().life())).max().orElse(0);
    }

    /** Runs {@code action} for each step, immediately or after its delay. */
    public void run(@NotNull Plugin plugin, @NotNull Consumer<EffectSpec> action) {
        for (Step step : steps) {
            if (step.delay() == 0) {
                action.accept(step.spec());
            } else if (plugin.isEnabled()) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> action.accept(step.spec()), step.delay());
            }
        }
    }

    private static final java.util.Map<java.util.UUID, Integer> EMISSIONS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * A trail emission of {@code wearer} at {@code anchor} (their position: its yaw orients footprints). A delayed step
     * is dropped when {@code alive} turns false (the trail was taken off or swapped meanwhile).
     */
    public void playBehind(@NotNull Plugin plugin, @NotNull Location anchor, @NotNull Player wearer,
                           @NotNull BooleanSupplier alive) {
        int emission = EMISSIONS.merge(wearer.getUniqueId(), 1, Integer::sum);
        playTrail(plugin, anchor, wearer, null, EffectDisplays.Budget.sequence().countingFrom(emission & 1), alive);
    }

    /** The same emission for a preview: seen by {@code viewer} only, with the same per-wearer cap. */
    public void previewBehind(@NotNull Plugin plugin, @NotNull Location anchor, @NotNull Player viewer,
                              @NotNull EffectDisplays.Budget budget, @NotNull BooleanSupplier alive) {
        playTrail(plugin, anchor, viewer, List.of(viewer), budget, alive);
    }

    /** At a fixed anchor for exactly {@code only}, who already passed the viewer preferences; stops with {@code alive}. */
    public void playFor(@NotNull Plugin plugin, @NotNull Location anchor, @NotNull Player wearer,
                        @NotNull List<Player> only, @NotNull BooleanSupplier alive) {
        playTrail(plugin, anchor, wearer, only, EffectDisplays.Budget.sequence(), alive);
    }

    private void playTrail(Plugin plugin, Location anchor, Player wearer, @Nullable List<Player> only,
                           EffectDisplays.Budget budget, BooleanSupplier alive) {
        if (steps.isEmpty()) return;
        Location fixed = anchor.clone();
        run(plugin, spec -> {
            if (alive.getAsBoolean() && wearer.isOnline() && wearer.getWorld() == fixed.getWorld()) {
                spec.play(plugin, fixed, null, only, budget, wearer);
            }
        });
    }

    /** Plays every step at a fixed anchor ({@code anchor} is copied: later delayed steps ignore its movement). */
    public void playAt(@NotNull Plugin plugin, @NotNull Location anchor) {
        playAt(plugin, anchor, null, null);
    }

    /**
     * Like {@link #playAt(Plugin, Location)}; a non-null {@code viewers} restricts particles, sounds and displays to
     * those players (previews). {@code owner} is whose cosmetic plays, for the viewers' preferences. Displays share one
     * {@link EffectDisplays.Budget} per playback.
     */
    public void playAt(@NotNull Plugin plugin, @NotNull Location anchor, @Nullable Collection<? extends Player> viewers,
                       @Nullable UUID owner) {
        if (steps.isEmpty()) return;
        Location fixed = anchor.clone();
        List<Player> only = viewers == null ? null : List.copyOf(viewers);
        EffectDisplays.Budget budget = EffectDisplays.Budget.sequence(owner);
        run(plugin, spec -> spec.play(plugin, fixed, null, only, budget));
    }
}
