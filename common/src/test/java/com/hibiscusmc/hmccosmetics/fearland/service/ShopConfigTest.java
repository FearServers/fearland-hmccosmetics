package com.hibiscusmc.hmccosmetics.fearland.service;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ShopConfigTest {

    @Test
    void durations() {
        assertEquals(Duration.ofHours(24), Durations.parse("24h"));
        assertEquals(Duration.ofDays(1).plusHours(12), Durations.parse("1d12h"));
        assertEquals(Duration.ofMinutes(90), Durations.parse(" 90m "));
        assertEquals(Duration.ofDays(14), Durations.parse("2w"));
        assertEquals(Duration.ofHours(24), Durations.parse("PT24H"));
        assertThrows(IllegalArgumentException.class, () -> Durations.parse("soon"));
        assertThrows(IllegalArgumentException.class, () -> Durations.parse("12 hours"));
    }

    @Test
    void instants() {
        Instant expected = Instant.parse("2026-12-05T00:00:00Z");
        assertEquals(expected, ShopConfig.instant("2026-12-05T00:00:00Z"));
        assertEquals(expected, ShopConfig.instant("2026-12-05"));
        assertEquals(expected, ShopConfig.instant("2026-12-04T21:00:00-03:00"));
    }
}
