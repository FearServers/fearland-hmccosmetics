package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import org.bukkit.entity.Entity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** What a trail left behind goes with it: unequip and swap (both HMCC's remove event) and a trail preview. */
class TrailRemovalTest {

    private final UUID wearer = UUID.randomUUID(), other = UUID.randomUUID();
    private final TrailFeature trails = new TrailFeature();

    @AfterEach
    void clean() {
        EffectDisplays.clear();
        TrailFeature.release(wearer);
    }

    private static Entity display(boolean[] alive) {
        return (Entity) Proxy.newProxyInstance(Entity.class.getClassLoader(), new Class<?>[] {Entity.class},
            (self, method, args) -> switch (method.getName()) {
                case "isValid" -> alive[0];
                case "remove" -> {
                    alive[0] = false;
                    yield null;
                }
                case "hashCode" -> System.identityHashCode(self);
                case "equals" -> self == args[0];
                default -> null;
            });
    }

    private static boolean[] track(UUID owner) {
        boolean[] alive = {true};
        EffectDisplays.track(display(alive), owner);
        return alive;
    }

    @Test
    void removingTheTrailSlotTakesOnlyThatWearersDisplays() {
        boolean[] mine = track(wearer), theirs = track(other);

        trails.removed(wearer, CosmeticSlot.AURA);
        assertTrue(mine[0]);

        trails.removed(wearer, CosmeticSlot.TRAIL);
        assertFalse(mine[0]);
        assertTrue(theirs[0]);
        assertEquals(1, EffectDisplays.live());
    }

    @Test
    void aTrailPreviewRemovesAndSuppressesTheWornTrail() {
        boolean[] mine = track(wearer);

        TrailFeature.suppress(wearer);
        assertFalse(mine[0]);
        assertTrue(TrailFeature.suppressed(wearer));
        assertFalse(TrailFeature.suppressed(other));

        TrailFeature.release(wearer);
        assertFalse(TrailFeature.suppressed(wearer));
    }
}
