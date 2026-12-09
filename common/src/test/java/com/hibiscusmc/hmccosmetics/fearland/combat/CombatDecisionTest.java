package com.hibiscusmc.hmccosmetics.fearland.combat;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CombatDecisionTest {

    private final UUID victim = UUID.randomUUID();
    private final UUID killer = UUID.randomUUID();

    @Test
    void killAndDeathBothPlayForAPlayerKill() {
        CombatDecision.Plan plan = new CombatDecision().decide(victim, killer, 0, 500);
        assertNotNull(plan);
        assertEquals(victim, plan.victim());
        assertEquals(killer, plan.killer());
    }

    @Test
    void deathWithoutPlayerSourceOrSuicideHasNoKill() {
        CombatDecision decision = new CombatDecision();
        assertNull(decision.decide(victim, null, 0, 500).killer());
        assertNull(decision.decide(killer, killer, 0, 500).killer());
    }

    @Test
    void sameEliminationFromBothSourcesPlaysOnce() {
        CombatDecision decision = new CombatDecision();
        assertNotNull(decision.decide(victim, killer, 1000, 500), "DuelEliminationEvent");
        assertNull(decision.decide(victim, killer, 1100, 500), "PlayerDeathEvent of the same elimination");
        assertNotNull(decision.decide(killer, victim, 1100, 500), "another victim is independent");
        assertNotNull(decision.decide(victim, killer, 1500, 500), "next round after the window");
    }

    @Test
    void forgetAndZeroWindow() {
        CombatDecision decision = new CombatDecision();
        assertNotNull(decision.decide(victim, killer, 0, 500));
        decision.forget(victim);
        assertNotNull(decision.decide(victim, killer, 1, 500));
        assertNotNull(decision.decide(victim, killer, 1, 0));
    }
}
