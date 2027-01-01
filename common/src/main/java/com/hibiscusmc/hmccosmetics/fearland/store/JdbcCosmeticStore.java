package com.hibiscusmc.hmccosmetics.fearland.store;

import com.hibiscusmc.hmccosmetics.fearland.effect.ViewerPrefs;
import br.fearland.cosmetics.api.CosmeticGrants;
import org.jetbrains.annotations.NotNull;

import javax.sql.DataSource;
import com.hibiscusmc.hmccosmetics.fearland.model.ShowcaseAdminState;
import com.hibiscusmc.hmccosmetics.fearland.model.ShowcaseMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** {@link CosmeticStore} on the PostgreSQL pool the fork already has ({@code database-settings.type: postgresql}). */
public final class JdbcCosmeticStore implements CosmeticStore {

    private final DataSource source;

    public JdbcCosmeticStore(@NotNull DataSource source) {
        this.source = source;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public @NotNull Set<String> owned(@NotNull UUID player) {
        return query("owned of " + player, c -> {
            Set<String> ids = new HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT cosmetic_id FROM fearland_cosmetics_owned WHERE uuid = ?")) {
                ps.setObject(1, player);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) ids.add(rs.getString(1));
                }
            }
            return ids;
        });
    }

    @Override
    public boolean grant(@NotNull UUID player, @NotNull String cosmeticId, @NotNull String source) {
        return query("grant " + cosmeticId + " to " + player, c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO fearland_cosmetics_owned (uuid, cosmetic_id, source, acquired_at)"
                + " VALUES (?, ?, ?, now()) ON CONFLICT (uuid, cosmetic_id) DO NOTHING")) {
                ps.setObject(1, player);
                ps.setString(2, cosmeticId);
                ps.setString(3, source);
                return ps.executeUpdate() == 1;
            }
        });
    }

    @Override
    public @NotNull Optional<CosmeticGrants.Grant> grantResult(@NotNull UUID operation) {
        return query("grant operation " + operation, c -> recorded(c, operation));
    }

    private static Optional<CosmeticGrants.Grant> recorded(Connection c, UUID operation) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT result FROM fearland_cosmetics_grants WHERE operation = ?")) {
            ps.setObject(1, operation);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(CosmeticGrants.Grant.valueOf(rs.getString(1))) : Optional.empty();
            }
        }
    }

    @Override
    public @NotNull CosmeticGrants.Grant grantOnce(@NotNull UUID player, @NotNull String cosmeticId, boolean free, @NotNull UUID operation) {
        return query("grant " + cosmeticId + " to " + player, c -> {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try (PreparedStatement claim = c.prepareStatement("INSERT INTO fearland_cosmetics_grants (operation, uuid, cosmetic_id, result)"
                    + " VALUES (?, ?, ?, 'ALREADY_OWNED') ON CONFLICT (operation) DO NOTHING");
                 PreparedStatement give = c.prepareStatement("INSERT INTO fearland_cosmetics_owned (uuid, cosmetic_id, source, acquired_at)"
                    + " VALUES (?, ?, 'grant', now()) ON CONFLICT (uuid, cosmetic_id) DO NOTHING");
                 PreparedStatement given = c.prepareStatement("UPDATE fearland_cosmetics_grants SET result = 'GRANTED' WHERE operation = ?")) {
                claim.setObject(1, operation);
                claim.setObject(2, player);
                claim.setString(3, cosmeticId);
                CosmeticGrants.Grant result = CosmeticGrants.Grant.ALREADY_OWNED;
                if (claim.executeUpdate() == 0) { // ran before (or is running: the insert above waited for it)
                    result = recorded(c, operation).orElseThrow();
                } else if (!free) {
                    give.setObject(1, player);
                    give.setString(2, cosmeticId);
                    if (give.executeUpdate() == 1) {
                        given.setObject(1, operation);
                        given.executeUpdate();
                        result = CosmeticGrants.Grant.GRANTED;
                    }
                }
                c.commit();
                return result;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
        });
    }

    @Override
    public int grantAll(@NotNull UUID player, @NotNull Collection<String> cosmeticIds, @NotNull String source) {
        if (cosmeticIds.isEmpty()) return 0;
        return query("grant " + cosmeticIds.size() + " cosmetics to " + player, c -> {
            int added = 0;
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO fearland_cosmetics_owned (uuid, cosmetic_id, source, acquired_at)"
                + " VALUES (?, ?, ?, now()) ON CONFLICT (uuid, cosmetic_id) DO NOTHING")) {
                for (String id : cosmeticIds) {
                    ps.setObject(1, player);
                    ps.setString(2, id);
                    ps.setString(3, source);
                    added += ps.executeUpdate();
                }
            }
            return added;
        });
    }

    @Override
    public void touch(@NotNull UUID player, @NotNull String name) {
        query("touch " + player, c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO fearland_cosmetics_players (uuid, name, seen_at) VALUES (?, ?, now())"
                + " ON CONFLICT (uuid) DO UPDATE SET name = EXCLUDED.name, seen_at = EXCLUDED.seen_at")) {
                ps.setObject(1, player);
                ps.setString(2, name);
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public @NotNull java.util.Optional<ViewerPrefs.Prefs> settings(@NotNull UUID player) {
        return query("settings of " + player, c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT effects, show_others FROM fearland_cosmetics_settings WHERE uuid = ?")) {
                ps.setObject(1, player);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return java.util.Optional.empty();
                    ViewerPrefs.Intensity intensity = ViewerPrefs.Intensity.byId(rs.getString(1));
                    return java.util.Optional.of(new ViewerPrefs.Prefs(
                        intensity == null ? ViewerPrefs.Intensity.COMPLETA : intensity, rs.getBoolean(2)));
                }
            }
        });
    }

    @Override
    public void saveSettings(@NotNull UUID player, @NotNull ViewerPrefs.Prefs prefs) {
        query("settings " + player, c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO fearland_cosmetics_settings (uuid, effects, show_others, updated_at)"
                + " VALUES (?, ?, ?, now()) ON CONFLICT (uuid) DO UPDATE SET effects = EXCLUDED.effects,"
                + " show_others = EXCLUDED.show_others, updated_at = EXCLUDED.updated_at")) {
                ps.setObject(1, player);
                ps.setString(2, prefs.intensity().id());
                ps.setBoolean(3, prefs.showOthers());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public void saveSkin(@NotNull UUID player, @NotNull String url, boolean slim) {
        query("skin " + player, c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO fearland_cosmetics_skins (uuid, url, slim, seen_at) VALUES (?, ?, ?, now())"
                + " ON CONFLICT (uuid) DO UPDATE SET url = EXCLUDED.url, slim = EXCLUDED.slim, seen_at = EXCLUDED.seen_at")) {
                ps.setObject(1, player);
                ps.setString(2, url);
                ps.setBoolean(3, slim);
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public @NotNull java.util.Optional<SavedPlayer> savedPlayer(@NotNull UUID player) {
        return query("saved skin of " + player, c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT p.name, s.url, s.slim FROM (SELECT ?::uuid AS uuid) q"
                + " LEFT JOIN fearland_cosmetics_players p ON p.uuid = q.uuid LEFT JOIN fearland_cosmetics_skins s ON s.uuid = q.uuid")) {
                ps.setObject(1, player);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? java.util.Optional.of(new SavedPlayer(rs.getString(1), rs.getString(2), rs.getBoolean(3)))
                        : java.util.Optional.<SavedPlayer>empty();
                }
            }
        });
    }

    @Override
    public @NotNull Map<Integer, List<String>> presets(@NotNull UUID player) {
        return query("presets of " + player, c -> {
            Map<Integer, List<String>> presets = new HashMap<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT slot, cosmetics FROM fearland_cosmetics_presets WHERE uuid = ?")) {
                ps.setObject(1, player);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) presets.put(rs.getInt(1), split(rs.getString(2)));
                }
            }
            return presets;
        });
    }

    @Override
    public void savePreset(@NotNull UUID player, int slot, @NotNull List<String> cosmeticIds) {
        query("save preset " + slot + " of " + player, c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO fearland_cosmetics_presets (uuid, slot, cosmetics, updated_at) VALUES (?, ?, ?, now())"
                + " ON CONFLICT (uuid, slot) DO UPDATE SET cosmetics = EXCLUDED.cosmetics, updated_at = EXCLUDED.updated_at")) {
                ps.setObject(1, player);
                ps.setInt(2, slot);
                ps.setString(3, String.join(",", cosmeticIds));
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public @NotNull Set<Integer> unlockedSlots(@NotNull UUID player) {
        return query("preset slots of " + player, c -> {
            Set<Integer> slots = new HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT slot FROM fearland_cosmetics_preset_slots WHERE uuid = ?")) {
                ps.setObject(1, player);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) slots.add(rs.getInt(1));
                }
            }
            return slots;
        });
    }

    @Override
    public boolean unlockSlot(@NotNull UUID player, int slot) {
        return query("unlock preset slot " + slot + " of " + player, c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO fearland_cosmetics_preset_slots (uuid, slot, unlocked_at) VALUES (?, ?, now())"
                + " ON CONFLICT (uuid, slot) DO NOTHING")) {
                ps.setObject(1, player);
                ps.setInt(2, slot);
                return ps.executeUpdate() == 1;
            }
        });
    }

    @Override
    public @NotNull List<RankRow> totals(@NotNull java.util.Collection<String> catalogIds) {
        if (catalogIds.isEmpty()) return List.of();
        return query("ranking totals", c -> {
            List<RankRow> rows = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT o.uuid, COALESCE(p.name, ''), count(*), max(o.acquired_at)"
                + " FROM fearland_cosmetics_owned o LEFT JOIN fearland_cosmetics_players p ON p.uuid = o.uuid"
                + " WHERE o.cosmetic_id = ANY (?) GROUP BY o.uuid, p.name")) {
                ps.setArray(1, c.createArrayOf("text", catalogIds.toArray(new String[0])));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rows.add(new RankRow(rs.getObject(1, UUID.class), rs.getString(2), rs.getInt(3), rs.getTimestamp(4).toInstant()));
                    }
                }
            }
            return rows;
        });
    }

    @Override
    public @NotNull java.util.Optional<ShowcaseAdminState> showcaseAdmin() {
        return query("showcase admin", c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT mode, products, salt, changed_by, changed_at, version"
                + " FROM fearland_cosmetics_showcase_admin WHERE id = 1");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? java.util.Optional.of(adminRow(rs)) : java.util.Optional.<ShowcaseAdminState>empty();
            }
        });
    }

    @Override
    public @NotNull ShowcaseAdminState saveShowcaseAdmin(@NotNull ShowcaseMode mode, @NotNull List<String> products, int saltDelta, @NotNull String changedBy) {
        return query("save showcase admin", c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO fearland_cosmetics_showcase_admin AS t (id, mode, products, salt, changed_by, changed_at, version)"
                + " VALUES (1, ?, ?, ?, ?, now(), 1)"
                + " ON CONFLICT (id) DO UPDATE SET mode = EXCLUDED.mode, products = EXCLUDED.products, salt = t.salt + ?,"
                + " changed_by = EXCLUDED.changed_by, changed_at = now(), version = t.version + 1"
                + " RETURNING mode, products, salt, changed_by, changed_at, version")) {
                ps.setString(1, mode.id());
                ps.setString(2, String.join(",", products));
                ps.setInt(3, saltDelta);
                ps.setString(4, changedBy);
                ps.setInt(5, saltDelta);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new SQLException("no row returned");
                    return adminRow(rs);
                }
            }
        });
    }

    private static ShowcaseAdminState adminRow(ResultSet rs) throws SQLException {
        return new ShowcaseAdminState(ShowcaseMode.parse(rs.getString(1)), split(rs.getString(2)), rs.getInt(3),
            rs.getString(4), rs.getTimestamp(5).toInstant(), rs.getLong(6));
    }

    static List<String> split(String stored) {
        if (stored == null || stored.isBlank()) return List.of();
        List<String> ids = new ArrayList<>();
        for (String id : stored.split(",")) if (!id.isBlank()) ids.add(id.trim());
        return List.copyOf(ids);
    }

    private interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    private <T> T query(String what, Work<T> work) {
        try (Connection c = source.getConnection()) {
            return work.run(c);
        } catch (SQLException e) {
            throw new StoreException("Database failure (" + what + "): " + e.getMessage(), e);
        }
    }
}
