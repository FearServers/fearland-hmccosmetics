package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandEntities;
import com.hibiscusmc.hmccosmetics.fearland.entity.ModelActor;
import com.hibiscusmc.hmccosmetics.fearland.mount.AnimationTracker.State;
import com.hibiscusmc.hmccosmetics.fearland.mount.MountSpec;
import com.hibiscusmc.hmccosmetics.fearland.pet.PetSpec;
import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Slime;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Pets and mounts shown with the preview mannequin, using the same models and clips as the real ones: a pet stands
 * beside the mannequin, then walks and runs around it; a mount stands still, then runs side to side (with one jump)
 * carrying the viewer's skin on its player-limb bones, or the mannequin when the model has no rider bones.
 */
final class PreviewHooks {

    /** A pet or mount demonstrated with the mannequin; ticked by the preview and removed when it ends. */
    interface Handle {
        @NotNull List<Entity> entities();

        void tick(int tick, int duration);

        void remove();
    }

    static final int IDLE_TICKS = 40;
    static final int JUMP_TICKS = 10;

    private PreviewHooks() {
    }

    static @Nullable Handle pet(@NotNull Mannequin npc, @NotNull Player viewer, @NotNull FearlandCosmetic cosmetic) {
        PetSpec spec = PetSpec.parse(cosmetic);
        Location center = npc.getLocation();
        double radius = 1.4;
        Location at = center.clone().add(side(center).multiply(radius));
        ModelActor actor = spec.isModel() ? ModelActor.of(cosmetic, at, e -> e.setVisibleByDefault(false)) : null;
        Entity body;
        if (actor != null) {
            body = actor.base();
        } else if (spec.type() != null && spec.type().getEntityClass() != null) {
            body = FearlandEntities.spawn(at, spec.type().getEntityClass(), mob -> {
                mob.setVisibleByDefault(false); // only the viewer sees the demonstration
                if (mob instanceof Slime slime) slime.setSize(1);
                if (mob instanceof LivingEntity living) {
                    living.setInvisible(false);
                    FearlandEntities.setScale(living, spec.scale());
                }
            });
        } else {
            return null;
        }
        double walk = spec.walkRef() > 0 ? spec.walkRef() : 0.1;
        double run = spec.runRef() > 0 ? spec.runRef() : 0.25;
        return new Handle() {
            double angle = Math.toRadians(center.getYaw()); // the start point, side(center) * radius

            @Override
            public @NotNull List<Entity> entities() {
                return List.of(body);
            }

            @Override
            public void tick(int tick, int duration) {
                State state = phase(tick, duration);
                double speed = state == State.RUN ? run : state == State.WALK ? walk : 0;
                angle += speed / radius;
                double x = center.getX() + Math.cos(angle) * radius;
                double z = center.getZ() + Math.sin(angle) * radius;
                // moving: along the circle (direction (-sin a, cos a) is yaw a); still: facing the viewer like the mannequin
                float yaw = speed > 0 ? (float) Math.toDegrees(angle) : center.getYaw();
                Location to = new Location(center.getWorld(), x, center.getY() + spec.hover(), z, yaw, 0);
                if (actor != null) {
                    actor.teleport(to);
                    actor.state(state, speed);
                } else {
                    body.teleport(to);
                }
            }

            @Override
            public void remove() {
                if (actor != null) actor.remove();
                else FearlandEntities.remove(body);
            }
        };
    }

    static @Nullable Handle mount(@NotNull Mannequin npc, @NotNull Player viewer, @NotNull FearlandCosmetic cosmetic) {
        MountSpec spec = MountSpec.parse(cosmetic);
        Location center = npc.getLocation();
        ModelActor actor = spec.type() == MountSpec.Type.MODEL ? ModelActor.of(cosmetic, center, e -> e.setVisibleByDefault(false)) : null;
        Entity body;
        boolean riderInModel = false;
        if (actor != null) {
            body = actor.base();
            riderInModel = actor.skinRider(viewer) > 0;
        } else if (spec.entity() != null && spec.entity().getEntityClass() != null) {
            body = FearlandEntities.spawn(center, spec.entity().getEntityClass(), e -> e.setVisibleByDefault(false));
        } else {
            return null;
        }
        // the rider drawn by the model replaces the mannequin; otherwise the mannequin rides
        if (riderInModel) npc.setInvisible(true);
        else body.addPassenger(npc);
        Vector side = side(center);
        double runSpeed = spec.gait().runSpeed() > 0 ? spec.gait().runSpeed() : 0.3;
        double span = 2.5;
        return new Handle() {
            double offset;
            int dir = 1;
            int jumpAt = -1;

            @Override
            public @NotNull List<Entity> entities() {
                return List.of(body);
            }

            @Override
            public void tick(int tick, int duration) {
                State state = phase(tick, duration) == State.IDLE ? State.IDLE : State.RUN;
                double lift = 0;
                if (state == State.RUN) {
                    offset += dir * runSpeed;
                    if (Math.abs(offset) >= span) {
                        offset = Math.signum(offset) * span;
                        dir = -dir;
                        if (jumpAt < 0) jumpAt = tick; // one jump after the first turn
                    }
                    if (jumpAt >= 0 && tick - jumpAt < JUMP_TICKS) {
                        double t = (tick - jumpAt) / (double) JUMP_TICKS;
                        lift = 4 * t * (1 - t) * Math.max(0.6, spec.jump());
                        state = State.JUMP;
                    }
                }
                Vector heading = side.clone().multiply(dir);
                float yaw = state == State.IDLE ? center.getYaw()
                    : (float) Math.toDegrees(Math.atan2(-heading.getX(), heading.getZ()));
                Location to = center.clone().add(side.clone().multiply(offset)).add(0, lift, 0);
                to.setYaw(yaw);
                to.setPitch(0);
                if (actor != null) {
                    actor.teleport(to);
                    actor.state(state, state == State.IDLE ? 0 : runSpeed);
                } else {
                    body.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN, TeleportFlag.EntityState.RETAIN_PASSENGERS);
                }
            }

            @Override
            public void remove() {
                body.eject();
                if (actor != null) actor.remove();
                else FearlandEntities.remove(body);
            }
        };
    }

    /** Idle first and last; moving in between, walking for the first third and running after. */
    static @NotNull State phase(int tick, int duration) {
        if (tick < IDLE_TICKS || tick > duration - 20) return State.IDLE;
        int moving = Math.max(1, duration - 20 - IDLE_TICKS);
        return tick - IDLE_TICKS < moving / 3 ? State.WALK : State.RUN;
    }

    /** Horizontal unit vector at {@code at}'s yaw in the x/z plane (the pet's start point and the mount's run line). */
    private static Vector side(Location at) {
        double rad = Math.toRadians(at.getYaw());
        return new Vector(Math.cos(rad), 0, Math.sin(rad));
    }
}
