package com.hibiscusmc.hmccosmetics.fearland.nametag;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NameTagRedrawTest {

    private static final UUID ID = UUID.randomUUID();

    /** The two UNT methods used, by name and signature. */
    public static final class Unt {
        private final List<Object> tags = new ArrayList<>();
        private final List<UUID> refreshed = new ArrayList<>();

        public Collection<?> getPacketDisplayText(Player player) {
            return tags;
        }

        public void forceRefresh(UUID playerId) {
            refreshed.add(playerId);
        }
    }

    @Test
    void neverAsksForATagUntHasNotMadeYet() throws ReflectiveOperationException {
        Player player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
            (proxy, method, args) -> method.getName().equals("getUniqueId") ? ID : null);
        Unt unt = new Unt();

        NameAboveHatFeature.redraw(unt, player); // joining with a hat on
        NameAboveHatFeature.redraw(unt, null); // gone
        assertEquals(List.of(), unt.refreshed);

        unt.tags.add("tag");
        NameAboveHatFeature.redraw(unt, player);
        assertEquals(List.of(ID), unt.refreshed);
    }
}
