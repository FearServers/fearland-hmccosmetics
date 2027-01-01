package com.hibiscusmc.hmccosmetics.fearland.service;

import br.fearland.core.rarity.Rarity;
import br.fearland.cosmetics.api.CosmeticGrants.Grant;
import com.hibiscusmc.hmccosmetics.fearland.model.Capsule;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import com.hibiscusmc.hmccosmetics.fearland.store.JdbcCosmeticStore;
import com.hibiscusmc.hmccosmetics.fearland.store.Schema;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Capsules against an embedded PostgreSQL: given once, spent once, hours that add up and never go below zero. */
class CapsuleTest {

    @Test
    void givenOnceSpentOnceAndCountedDown() throws Exception {
        try (EmbeddedPostgres pg = EmbeddedPostgres.start()) {
            var source = pg.getPostgresDatabase();
            try (Connection c = source.getConnection()) {
                Schema.migrate(c);
                Schema.migrate(c);
            }
            var db = new JdbcCosmeticStore(source);
            UUID player = UUID.randomUUID();
            List<UUID> changed = new ArrayList<>();
            Grants grants = new Grants(id -> Optional.empty(), () -> db, new Ownership(), Runnable::run, id -> null,
                () -> Map.of("aura", Duration.ofHours(10), "mine", Duration.ofHours(10)), changed::add);
            UUID delivery = UUID.randomUUID();
            assertEquals(Grant.GRANTED, grants.grantCapsule(player, "aura", delivery).join());
            assertEquals(Grant.GRANTED, grants.grantCapsule(player, "aura", delivery).join()); // a retry
            assertEquals(new Capsule(1, 0), db.capsules(player).get("aura"));
            assertEquals(Grant.UNKNOWN, grants.grantCapsule(player, "hat", UUID.randomUUID()).join());
            db.grant(player, "mine", "test");
            assertEquals(Grant.ALREADY_OWNED, grants.grantCapsule(player, "mine", UUID.randomUUID()).join());
            assertFalse(db.capsules(player).containsKey("mine"));

            assertEquals(Optional.of(new Capsule(0, 36_000)), db.activateCapsule(player, "aura", 36_000));
            assertEquals(Optional.empty(), db.activateCapsule(player, "aura", 36_000)); // the second click
            db.useCapsule(player, "aura", 36_000 - 3 * 3600);
            grants.grantCapsule(player, "aura", UUID.randomUUID()).join();
            assertEquals(Optional.of(new Capsule(0, 13 * 3600)), db.activateCapsule(player, "aura", 36_000));
            db.useCapsule(player, "aura", 100_000);
            assertEquals(new Capsule(0, 0), db.capsules(player).get("aura"));
        }
    }

    @Test
    void theClockWarnsOnceEndsAndSavesWhatPassed() {
        UUID player = UUID.randomUUID();
        List<Long> saved = new ArrayList<>();
        CosmeticStore db = (CosmeticStore) Proxy.newProxyInstance(CosmeticStore.class.getClassLoader(), new Class<?>[] {CosmeticStore.class},
            (proxy, method, args) -> {
                assertEquals("useCapsule", method.getName());
                saved.add((Long) args[2]);
                return 602 - saved.stream().mapToLong(Long::longValue).sum();
            });
        Ownership ownership = new Ownership();
        CapsuleClock clock = new CapsuleClock(() -> db, ownership, Runnable::run, Logger.getAnonymousLogger());
        var data = new Ownership.Player(Set.of(), Map.of(), Set.of());
        data.capsules.put("aura", new Capsule(0, 602));
        ownership.put(player, data);
        CatalogEntry aura = new CatalogEntry("aura", Category.AURAS, "Aura", Rarity.RARA, 10, Origin.LOJA, "");
        assertTrue(ownership.owns(player, aura));
        List<CapsuleClock.Tick> said = new ArrayList<>();
        for (int i = 0; i < 700; i++) {
            CapsuleClock.Tick tick = clock.second(player, data, "aura");
            if (tick != CapsuleClock.Tick.NONE) said.add(tick);
        }
        assertEquals(List.of(CapsuleClock.Tick.WARN, CapsuleClock.Tick.END), said);
        assertEquals(602, saved.stream().mapToLong(Long::longValue).sum());
        assertEquals(CapsuleClock.SAVE_EVERY, saved.getFirst());
        assertFalse(ownership.owns(player, aura));
    }

    @Test
    void spentTimeNeverComesBackAndAnotherServersLateSaveIsPickedUp() throws Exception {
        try (EmbeddedPostgres pg = EmbeddedPostgres.start()) {
            var source = pg.getPostgresDatabase();
            try (Connection c = source.getConnection()) {
                Schema.migrate(c);
            }
            var db = new JdbcCosmeticStore(source);
            UUID player = UUID.randomUUID();
            db.grantCapsule(player, "aura", true, UUID.randomUUID());
            db.grantCapsule(player, "aura", true, UUID.randomUUID());
            db.activateCapsule(player, "aura", 1000);
            Ownership ownership = new Ownership();
            List<Runnable> later = new ArrayList<>(); // saves not yet run
            CapsuleClock clock = new CapsuleClock(() -> db, ownership, later::add, Logger.getAnonymousLogger());
            var data = new Ownership.Player(Set.of(), Map.of(), Set.of());
            ownership.put(player, data);
            clock.refresh(player, data);
            for (int i = 0; i < CapsuleClock.SAVE_EVERY; i++) clock.second(player, data, "aura");
            clock.refresh(player, data); // a grant or a reload before the save ran
            assertEquals(940, data.capsules.get("aura").seconds());
            assertTrue(clock.activate(player, "aura", 1000));
            assertEquals(1940, data.capsules.get("aura").seconds());

            db.useCapsule(player, "aura", 5000); // the server left behind writes after this one loaded
            later.forEach(Runnable::run);
            assertEquals(1, data.capsules.get("aura").seconds());
            assertEquals(CapsuleClock.Tick.END, clock.second(player, data, "aura"));
        }
    }
}
