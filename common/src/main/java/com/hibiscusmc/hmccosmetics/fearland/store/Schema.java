package com.hibiscusmc.hmccosmetics.fearland.store;

import org.jetbrains.annotations.NotNull;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * The FearLand Cosmetics tables. {@link #migrate} is idempotent ({@code CREATE TABLE IF NOT EXISTS}) and runs on every
 * start, on every server, before the first write. It first makes the one-time copy of the old equipment table
 * ({@code cosmeticdatabase_legacy_20261205}, only if it does not exist yet), because the new code stops saving the slots
 * of the removed cosmetics and the next save of a player would drop them from {@code cosmeticdatabase}.
 */
public final class Schema {

    public static final String LEGACY_COPY = "cosmeticdatabase_legacy_20261205";

    static final List<String> STATEMENTS = List.of(
        "CREATE TABLE IF NOT EXISTS fearland_cosmetics_owned (uuid uuid NOT NULL, cosmetic_id text NOT NULL, source text NOT NULL,"
            + " acquired_at timestamptz NOT NULL DEFAULT now(), PRIMARY KEY (uuid, cosmetic_id))",
        "CREATE INDEX IF NOT EXISTS fearland_cosmetics_owned_cosmetic ON fearland_cosmetics_owned (cosmetic_id)",
        // one row per CosmeticGrants operation: asked again, it gets the answer it got
        "CREATE TABLE IF NOT EXISTS fearland_cosmetics_grants (operation uuid PRIMARY KEY, uuid uuid NOT NULL,"
            + " cosmetic_id text NOT NULL, result text NOT NULL, at timestamptz NOT NULL DEFAULT now())",
        "CREATE TABLE IF NOT EXISTS fearland_cosmetics_presets (uuid uuid NOT NULL, slot integer NOT NULL, cosmetics text NOT NULL,"
            + " updated_at timestamptz NOT NULL DEFAULT now(), PRIMARY KEY (uuid, slot))",
        "CREATE TABLE IF NOT EXISTS fearland_cosmetics_preset_slots (uuid uuid NOT NULL, slot integer NOT NULL,"
            + " unlocked_at timestamptz NOT NULL DEFAULT now(), PRIMARY KEY (uuid, slot))",
        "CREATE TABLE IF NOT EXISTS fearland_cosmetics_players (uuid uuid PRIMARY KEY, name text NOT NULL,"
            + " seen_at timestamptz NOT NULL DEFAULT now())",
        "CREATE TABLE IF NOT EXISTS fearland_cosmetics_skins (uuid uuid PRIMARY KEY, url text NOT NULL, slim boolean NOT NULL,"
            + " seen_at timestamptz NOT NULL DEFAULT now())",
        "CREATE TABLE IF NOT EXISTS fearland_cosmetics_showcase_admin (id smallint PRIMARY KEY CHECK (id = 1),"
            + " mode text NOT NULL DEFAULT 'auto', products text NOT NULL DEFAULT '', salt integer NOT NULL DEFAULT 0,"
            + " changed_by text NOT NULL DEFAULT '', changed_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0)",
        "CREATE TABLE IF NOT EXISTS fearland_cosmetics_settings (uuid uuid PRIMARY KEY, effects text NOT NULL,"
            + " show_others boolean NOT NULL, updated_at timestamptz NOT NULL DEFAULT now())",
        "CREATE TABLE IF NOT EXISTS fearland_cosmetics_capsules (uuid uuid NOT NULL, cosmetic_id text NOT NULL,"
            + " capsules integer NOT NULL DEFAULT 0 CHECK (capsules >= 0),"
            + " seconds_left bigint NOT NULL DEFAULT 0 CHECK (seconds_left >= 0),"
            + " updated_at timestamptz NOT NULL DEFAULT now(), PRIMARY KEY (uuid, cosmetic_id))",
        // one row per capsule delivery: asked again, it gets the answer it got
        "CREATE TABLE IF NOT EXISTS fearland_cosmetics_capsule_grants (operation uuid PRIMARY KEY, uuid uuid NOT NULL,"
            + " cosmetic_id text NOT NULL, result text NOT NULL, given_at timestamptz NOT NULL DEFAULT now())"
    );

    private Schema() {
    }

    /**
     * Creates the legacy copy (when absent) and the tables. The caller owns the connection. Throws on failure: the
     * store then stays off, because nothing may be written without the copy.
     */
    public static void migrate(@NotNull Connection connection) throws SQLException {
        try (Statement st = connection.createStatement()) {
            if (!exists(connection, LEGACY_COPY) && exists(connection, "cosmeticdatabase")) {
                try {
                    st.execute("CREATE TABLE IF NOT EXISTS " + LEGACY_COPY + " AS SELECT * FROM cosmeticdatabase");
                } catch (SQLException e) {
                    // Two servers starting together: the other one created it between the check and now.
                    if (!exists(connection, LEGACY_COPY)) throw e;
                }
            }
            for (String sql : STATEMENTS) st.execute(sql);
        }
    }

    private static boolean exists(Connection connection, String table) throws SQLException {
        try (var ps = connection.prepareStatement("SELECT to_regclass(?) IS NOT NULL")) {
            ps.setString(1, table);
            try (var rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        }
    }
}
