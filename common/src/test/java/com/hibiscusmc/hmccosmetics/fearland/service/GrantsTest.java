package com.hibiscusmc.hmccosmetics.fearland.service;

import br.fearland.core.rarity.Rarity;
import br.fearland.cosmetics.api.CosmeticGrants.Grant;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.store.JdbcCosmeticStore;
import com.hibiscusmc.hmccosmetics.fearland.store.Schema;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code CosmeticGrants} and the ownership a load publishes, against an embedded PostgreSQL. */
class GrantsTest {

    private static CatalogEntry entry(String id, long price, Origin origin) {
        return new CatalogEntry(id, Category.CHAPEU, id, Rarity.RARA, price, origin, "");
    }

    @Test
    void oneOperationOneAnswerAndNeverTwice() throws Exception {
        try (EmbeddedPostgres pg = EmbeddedPostgres.start()) {
            var source = pg.getPostgresDatabase();
            try (Connection c = source.getConnection()) {
                Schema.migrate(c);
                Schema.migrate(c); // every start runs it again
            }
            Map<String, CatalogEntry> catalog = new HashMap<>(Map.of(
                "hat", entry("hat", 500, Origin.LOJA), "free", entry("free", 0, Origin.GRATIS)));
            Grants grants = new Grants(id -> Optional.ofNullable(catalog.get(id)), () -> new JdbcCosmeticStore(source),
                new Ownership(), Runnable::run, id -> null);
            UUID player = UUID.randomUUID();
            UUID first = UUID.randomUUID();
            UUID second = UUID.randomUUID();
            assertEquals(Set.of("free"), grants.owned(player, List.of("hat", "free", "gone")).join());
            assertEquals(Grant.GRANTED, grants.grant(player, "hat", first).join());
            assertEquals(Grant.GRANTED, grants.grant(player, "hat", first).join());
            assertEquals(Grant.ALREADY_OWNED, grants.grant(player, "hat", second).join());
            assertEquals(Grant.ALREADY_OWNED, grants.grant(player, "free", UUID.randomUUID()).join());
            assertEquals(Grant.UNKNOWN, grants.grant(player, "gone", UUID.randomUUID()).join());
            assertEquals(Set.of("hat", "free"), grants.owned(player, List.of("hat", "free")).join());
            catalog.clear(); // removed from the catalog: the recorded answers stay
            assertEquals(Grant.GRANTED, grants.grant(player, "hat", first).join());
            assertEquals(Grant.ALREADY_OWNED, grants.grant(player, "hat", second).join());
        }
    }

    @Test
    void aGrantDuringALoadSurvivesTheOlderSnapshot() {
        Ownership ownership = new Ownership();
        UUID player = UUID.randomUUID();
        CatalogEntry hat = entry("hat", 500, Origin.LOJA);
        ownership.loading(player);
        Ownership.Player readBeforeTheGrant = new Ownership.Player(Set.of(), Map.of(), Set.of());
        ownership.addOwned(player, "hat");
        ownership.put(player, readBeforeTheGrant);
        assertTrue(ownership.owns(player, hat));
        ownership.loading(player); // a later load that reads no row (revoked) is not overridden by the old grant
        ownership.put(player, new Ownership.Player(Set.of(), Map.of(), Set.of()));
        assertFalse(ownership.owns(player, hat));
    }
}
