package com.hibiscusmc.hmccosmetics.fearland.combat;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Which kill/death effects one elimination plays, whatever its source (vanilla {@code PlayerDeathEvent} or
 * Practice's {@code DuelEliminationEvent}): the victim's death effect always, the killer's kill effect when another
 * player killed. A victim is handled at most once per window (default 500 ms), so the same elimination reported
 * by both sources plays once. Main thread only.
 */
public final class CombatDecision {

    private static final int PRUNE_ABOVE = 512;

    /** {@code killer} null: no kill effect (no player source, or suicide). */
    public record Plan(@NotNull UUID victim, @Nullable UUID killer) {
    }

    private final Map<UUID, Long> lastByVictim = new HashMap<>();

    /** The plan for this elimination, or null when the victim was already handled within {@code windowMillis}. */
    public @Nullable Plan decide(@NotNull UUID victim, @Nullable UUID killer, long nowMillis, long windowMillis) {
        Long previous = lastByVictim.get(victim);
        if (previous != null && nowMillis - previous < windowMillis) return null;
        if (lastByVictim.size() > PRUNE_ABOVE) lastByVictim.values().removeIf(at -> nowMillis - at >= windowMillis);
        lastByVictim.put(victim, nowMillis);
        return new Plan(victim, victim.equals(killer) ? null : killer);
    }

    public void forget(@NotNull UUID id) {
        lastByVictim.remove(id);
    }

    public void clear() {
        lastByVictim.clear();
    }
}
