package com.hibiscusmc.hmccosmetics.fearland.entity;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.mount.AnimationTracker;
import com.hibiscusmc.hmccosmetics.fearland.mount.MountSpec;
import com.hibiscusmc.hmccosmetics.fearland.pet.PetSpec;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An animated ModelEngine model on an invisible marker stand, driven by a state: the pets use it, and so can any
 * previews (a dialog's mannequin): {@link #of} for a cosmetic, {@link #teleport}, {@link #state} each tick, {@link #remove}.
 * Main thread only. Returns null from the factories when ModelEngine or the blueprint is missing.
 */
public final class ModelActor {

    /** Animation names and the ground speed (blocks/tick) at which the walk and run clips were authored (0 = 1x). */
    public record Clips(@Nullable String idle, @Nullable String walk, @Nullable String run, @Nullable String jump,
                        @Nullable String land, double walkRef, double runRef) {
    }

    private final ArmorStand base;
    private final FearlandModel model;
    private final Clips clips;
    private AnimationTracker.State current;

    private ModelActor(ArmorStand base, FearlandModel model, Clips clips) {
        this.base = base;
        this.model = model;
        this.clips = clips;
        model.play(clips.idle());
        this.current = AnimationTracker.State.IDLE;
    }

    public static @Nullable ModelActor spawn(@NotNull Location at, @NotNull String blueprint, double scale, @NotNull Clips clips) {
        return spawn(at, blueprint, scale, clips, stand -> {
        });
    }

    /** As {@link #spawn(Location, String, double, Clips)}, with {@code init} run on the base stand before it is added to the world. */
    public static @Nullable ModelActor spawn(@NotNull Location at, @NotNull String blueprint, double scale, @NotNull Clips clips,
                                             @NotNull java.util.function.Consumer<ArmorStand> init) {
        if (!Bukkit.getPluginManager().isPluginEnabled("ModelEngine")) return null;
        try {
            if (!FearlandModel.exists(blueprint)) return null;
        } catch (LinkageError e) {
            return null;
        }
        ArmorStand stand = FearlandEntities.spawn(at, ArmorStand.class, s -> {
            s.setInvisible(true);
            s.setMarker(true);
            s.setBasePlate(false);
            s.setArms(false);
            init.accept(s);
        });
        try {
            return new ModelActor(stand, new FearlandModel(stand, blueprint, scale), clips);
        } catch (RuntimeException | LinkageError e) {
            FearlandEntities.remove(stand);
            throw e;
        }
    }

    /** The model of a MODEL pet or MODEL mount cosmetic at {@code at}, or null when it has none. */
    public static @Nullable ModelActor of(@NotNull FearlandCosmetic cosmetic, @NotNull Location at) {
        return of(cosmetic, at, stand -> {
        });
    }

    /** As {@link #of(FearlandCosmetic, Location)}, with {@code init} run on the base stand before it is added to the world. */
    public static @Nullable ModelActor of(@NotNull FearlandCosmetic cosmetic, @NotNull Location at, @NotNull java.util.function.Consumer<ArmorStand> init) {
        if (!cosmetic.node("pet").virtual()) {
            PetSpec pet = PetSpec.parse(cosmetic);
            return pet.isModel() ? spawn(at, pet.model(), pet.scale(), new Clips(pet.idle(), pet.walk(), pet.run(), null, null, pet.walkRef(), pet.runRef()), init) : null;
        }
        if (!cosmetic.node("mount").virtual()) {
            MountSpec mount = MountSpec.parse(cosmetic);
            var g = mount.gait();
            return mount.type() == MountSpec.Type.MODEL
                ? spawn(at, mount.model(), mount.modelScale(), new Clips(g.idle(), g.walk(), g.run(), g.jump(), g.land(), g.walkRef(), g.runRef()), init) : null;
        }
        return null;
    }

    public void teleport(@NotNull Location to) {
        base.teleport(to);
    }

    /** The invisible base entity the model is attached to. */
    public @NotNull ArmorStand base() {
        return base;
    }

    public @NotNull Location location() {
        return base.getLocation();
    }

    /** Plays the clip of {@code state} (no-op while unchanged) and scales walk/run playback to {@code groundSpeed}. */
    public void state(@NotNull AnimationTracker.State state, double groundSpeed) {
        if (state != current) {
            current = state;
            model.play(switch (state) {
                case IDLE -> clips.idle();
                case WALK -> clips.walk();
                case RUN -> clips.run() != null ? clips.run() : clips.walk();
                case JUMP -> clips.jump() != null ? clips.jump() : clips.idle();
                case LAND -> clips.land() != null ? clips.land() : clips.idle();
            });
        }
        if (state == AnimationTracker.State.WALK || state == AnimationTracker.State.RUN) {
            double ref = state == AnimationTracker.State.RUN && clips.run() != null ? clips.runRef() : clips.walkRef();
            model.speed(ref > 0 ? Math.max(0.3, Math.min(2.5, groundSpeed / ref)) : 1.0);
        } else {
            model.speed(1.0);
        }
    }

    /** Draws {@code player}'s skin on the model's player-limb bones; see {@link FearlandModel#skinRider}. */
    public int skinRider(@NotNull org.bukkit.entity.Player player) {
        return model.skinRider(player);
    }

    public boolean isValid() {
        return base.isValid();
    }

    public void remove() {
        try {
            model.destroy();
        } catch (RuntimeException | LinkageError ignored) {
            // the stand is removed below anyway
        }
        FearlandEntities.remove(base);
    }
}
