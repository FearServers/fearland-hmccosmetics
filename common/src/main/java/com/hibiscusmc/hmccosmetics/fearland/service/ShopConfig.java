package com.hibiscusmc.hmccosmetics.fearland.service;

import me.lojosho.shaded.configurate.ConfigurationNode;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * {@code shop.yml}: {@code period} (24h), {@code epoch} (ISO-8601, quote it), {@code size} (4), {@code seed} and
 * {@code pool} (cosmetic ids). Ids rejected by {@code keep} (not in the catalog, not sellable) are dropped before the
 * schedule is built.
 */
public final class ShopConfig {

    private ShopConfig() {
    }

    public static @NotNull ShowcaseSchedule read(@NotNull ConfigurationNode node, @NotNull Predicate<String> keep) {
        Duration period = Durations.parse(node.node("period").getString("24h"));
        Instant epoch = instant(node.node("epoch").getString("2026-12-05T00:00:00Z"));
        int size = Math.max(0, Math.min(8, node.node("size").getInt(4)));
        long seed = node.node("seed").getLong(0);
        List<String> pool = new ArrayList<>();
        for (ConfigurationNode id : node.node("pool").childrenList()) {
            String value = id.getString();
            if (value != null && !value.isBlank() && keep.test(value.trim())) pool.add(value.trim());
        }
        return new ShowcaseSchedule(period, epoch, size, seed, pool);
    }

    static Instant instant(String text) {
        String value = text.trim();
        try {
            return Instant.parse(value);
        } catch (java.time.format.DateTimeParseException ignored) {
            // fall through to the more lenient forms
        }
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (java.time.format.DateTimeParseException ignored) {
            // fall through
        }
        return LocalDate.parse(value.length() > 10 ? value.substring(0, 10) : value).atStartOfDay().toInstant(ZoneOffset.UTC);
    }
}
