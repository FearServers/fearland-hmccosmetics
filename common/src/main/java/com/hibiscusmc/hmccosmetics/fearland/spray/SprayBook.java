package com.hibiscusmc.hmccosmetics.fearland.spray;

import com.hibiscusmc.hmccosmetics.fearland.entity.Cooldowns;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * The bookkeeping of placed sprays: cooldown per player, limit per player (the oldest is replaced), global limit,
 * minimum spacing and expiry. Pure (the entities live in {@link SprayFeature}); unit-tested.
 */
public final class SprayBook {

    public record Limits(long durationMillis, long cooldownMillis, int maxPerPlayer, int maxTotal, double minSpacing) {
    }

    public record Placed(@NotNull UUID id, @NotNull UUID owner, @NotNull String world, double x, double y, double z, long expiresAt) {
    }

    public enum Verdict { OK, COOLDOWN, CROWDED, TOO_CLOSE }

    private final LongSupplier clock;
    private final Cooldowns cooldowns;
    private final Map<UUID, Placed> placed = new LinkedHashMap<>(); // insertion order = age
    private Limits limits;

    public SprayBook(@NotNull Limits limits, @NotNull LongSupplier clockMillis) {
        this.limits = limits;
        this.clock = clockMillis;
        this.cooldowns = new Cooldowns(clockMillis);
    }

    public void limits(@NotNull Limits limits) {
        this.limits = limits;
    }

    public @NotNull Limits limits() {
        return limits;
    }

    public long cooldownRemainingMillis(@NotNull UUID owner) {
        return cooldowns.remainingMillis(owner);
    }

    public @NotNull Verdict check(@NotNull UUID owner, @NotNull String world, double x, double y, double z) {
        if (cooldowns.remainingMillis(owner) > 0) return Verdict.COOLDOWN;
        for (Placed other : placed.values()) {
            if (!other.world().equals(world)) continue;
            double dx = other.x() - x, dy = other.y() - y, dz = other.z() - z;
            if (dx * dx + dy * dy + dz * dz < limits.minSpacing() * limits.minSpacing()) return Verdict.TOO_CLOSE;
        }
        boolean replacesOwn = ownedBy(owner) >= limits.maxPerPlayer();
        if (placed.size() - (replacesOwn ? 1 : 0) >= limits.maxTotal()) return Verdict.CROWDED;
        return Verdict.OK;
    }

    /** Registers a spray (call after {@link #check} returned OK); returns the ids that must be removed. */
    public @NotNull List<UUID> add(@NotNull UUID owner, @NotNull UUID id, @NotNull String world, double x, double y, double z) {
        List<UUID> evicted = new ArrayList<>();
        while (ownedBy(owner) >= Math.max(1, limits.maxPerPlayer())) {
            UUID oldest = placed.values().stream().filter(p -> p.owner().equals(owner)).map(Placed::id).findFirst().orElseThrow();
            placed.remove(oldest);
            evicted.add(oldest);
        }
        placed.put(id, new Placed(id, owner, world, x, y, z, clock.getAsLong() + limits.durationMillis()));
        cooldowns.tryUse(owner, limits.cooldownMillis());
        return evicted;
    }

    /** Removes and returns the ids of the sprays whose time is up. */
    public @NotNull List<UUID> expire() {
        long now = clock.getAsLong();
        List<UUID> expired = new ArrayList<>();
        for (Iterator<Placed> it = placed.values().iterator(); it.hasNext(); ) {
            Placed p = it.next();
            if (p.expiresAt() <= now) {
                expired.add(p.id());
                it.remove();
            }
        }
        return expired;
    }

    public void remove(@NotNull UUID id) {
        placed.remove(id);
    }

    public @NotNull List<UUID> ids() {
        return List.copyOf(placed.keySet());
    }

    public int size() {
        return placed.size();
    }

    public int ownedBy(@NotNull UUID owner) {
        int count = 0;
        for (Placed p : placed.values()) if (p.owner().equals(owner)) count++;
        return count;
    }

    public void clearCooldown(@NotNull UUID owner) {
        cooldowns.clear(owner);
    }

    public void clear() {
        placed.clear();
    }
}
