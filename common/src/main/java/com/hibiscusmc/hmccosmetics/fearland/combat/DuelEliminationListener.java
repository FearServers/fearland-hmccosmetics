package com.hibiscusmc.hmccosmetics.fearland.combat;

import br.fearland.practice.event.DuelEliminationEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Practice rounds whose lethal hit is intercepted end without {@code PlayerDeathEvent}; Practice publishes
 * {@link DuelEliminationEvent} instead. Only loaded when the event class exists (FearLandAPI with Practice events),
 * so HMCC still starts without it. Read only.
 */
final class DuelEliminationListener implements Listener {

    static final String EVENT_CLASS = "br.fearland.practice.event.DuelEliminationEvent";

    private final CombatEffectsFeature feature;

    DuelEliminationListener(CombatEffectsFeature feature) {
        this.feature = feature;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onElimination(DuelEliminationEvent event) {
        feature.eliminated(event.victimId(), event.killerId(), event.location());
    }
}
