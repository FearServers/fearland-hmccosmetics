package com.hibiscusmc.hmccosmetics.fearland.entity;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/**
 * Shared rules for every entity a FearLand cosmetic spawns: never persisted (so a restart or crash leaves no
 * orphans), tagged in the PDC, invulnerable, silent, without gravity/AI and not collidable.
 */
public final class FearlandEntities {

    public static final NamespacedKey KEY = new NamespacedKey("hmccosmetics", "fearland_entity");

    private FearlandEntities() {
    }

    /** Spawns {@code type} at {@code at} with the common flags applied before {@code init} runs. */
    public static <T extends Entity> @NotNull T spawn(@NotNull org.bukkit.Location at, @NotNull Class<T> type, @NotNull Consumer<T> init) {
        World world = at.getWorld();
        if (world == null) throw new IllegalArgumentException("Location without world");
        return world.spawn(at, type, entity -> {
            applyCommon(entity);
            init.accept(entity);
        });
    }

    public static void applyCommon(@NotNull Entity entity) {
        entity.setPersistent(false);
        entity.getPersistentDataContainer().set(KEY, PersistentDataType.BYTE, (byte) 1);
        entity.setInvulnerable(true);
        entity.setSilent(true);
        entity.setGravity(false);
        if (entity instanceof LivingEntity living) {
            living.setCollidable(false);
            living.setCanPickupItems(false);
            living.setRemoveWhenFarAway(false);
        }
        if (entity instanceof Mob mob) {
            mob.setAware(false);
            mob.setAI(false);
            // lobby/builds/login run on peaceful: without this Paper removes SLIME/VEX pets (shouldDespawnInPeaceful) every tick
            mob.setDespawnInPeacefulOverride(net.kyori.adventure.util.TriState.FALSE);
        }
    }

    public static boolean isTagged(@NotNull Entity entity) {
        return entity.getPersistentDataContainer().has(KEY, PersistentDataType.BYTE);
    }

    public static void remove(Entity entity) {
        if (entity != null && entity.isValid()) entity.remove();
    }

    public static void setScale(@NotNull LivingEntity entity, double scale) {
        var attribute = entity.getAttribute(Attribute.SCALE);
        if (attribute != null) attribute.setBaseValue(scale);
    }

    /** Removes every tagged entity left in the loaded worlds; returns how many. */
    public static int purgeLeftovers() {
        int removed = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (isTagged(entity)) {
                    entity.remove();
                    removed++;
                }
            }
        }
        return removed;
    }
}
