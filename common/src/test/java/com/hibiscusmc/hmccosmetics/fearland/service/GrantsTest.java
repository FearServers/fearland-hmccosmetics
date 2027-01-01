package com.hibiscusmc.hmccosmetics.fearland.service;

import br.fearland.core.rarity.Rarity;
import br.fearland.cosmetics.api.CosmeticGrants.Grant;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.store.JdbcCosmeticStore;
import com.hibiscusmc.hmccosmetics.fearland.store.Schema;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@code CosmeticGrants} against real PostgreSQL (HMC_TEST_PG_URL, _USER, _PASSWORD; skipped without them). */
class GrantsTest {

    @Test
    void oneOperationOneAnswerAndNeverTwice() throws Exception {
        String url = System.getenv("HMC_TEST_PG_URL");
        Assumptions.assumeTrue(url != null, "HMC_TEST_PG_URL not set");
        PGSimpleDataSource source = new PGSimpleDataSource();
        source.setUrl(url);
        source.setUser(System.getenv("HMC_TEST_PG_USER"));
        source.setPassword(System.getenv("HMC_TEST_PG_PASSWORD"));
        String schema = "hmc_grants_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection c = source.getConnection(); Statement st = c.createStatement()) {
            st.execute("CREATE SCHEMA " + schema);
        }
        source.setCurrentSchema(schema);
        try (Connection c = source.getConnection()) {
            Schema.migrate(c);
            Schema.migrate(c); // every start runs it again
        }
        Map<String, CatalogEntry> catalog = Map.of(
            "hat", new CatalogEntry("hat", Category.CHAPEU, "Chapéu", Rarity.RARA, 500, Origin.LOJA, ""),
            "free", new CatalogEntry("free", Category.AURAS, "Grátis", Rarity.COMUM, 0, Origin.GRATIS, ""));
        Grants grants = new Grants(id -> Optional.ofNullable(catalog.get(id)), () -> new JdbcCosmeticStore(source),
            new Ownership(), Runnable::run, id -> null);
        UUID player = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        try {
            assertEquals(Set.of("free"), grants.owned(player, List.of("hat", "free", "gone")).join());
            assertEquals(Grant.GRANTED, grants.grant(player, "hat", first).join());
            assertEquals(Grant.GRANTED, grants.grant(player, "hat", first).join());
            assertEquals(Grant.ALREADY_OWNED, grants.grant(player, "hat", UUID.randomUUID()).join());
            assertEquals(Grant.ALREADY_OWNED, grants.grant(player, "free", first).join());
            assertEquals(Grant.UNKNOWN, grants.grant(player, "gone", first).join());
            assertEquals(Set.of("hat", "free"), grants.owned(player, List.of("hat", "free")).join());
        } finally {
            try (Connection c = source.getConnection(); Statement st = c.createStatement()) {
                st.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }
}
