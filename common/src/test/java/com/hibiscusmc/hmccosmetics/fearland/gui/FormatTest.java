package com.hibiscusmc.hmccosmetics.fearland.gui;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The short balance of the header: never more than it is, the full value stays one hover away. */
class FormatTest {

    @Test
    void smallAmountsStayWhole() {
        assertEquals("0", Format.compact(0));
        assertEquals("999", Format.compact(999));
        assertEquals("12.345", Format.compact(12_345));
        assertEquals("99.999", Format.compact(99_999));
    }

    @Test
    void largeAmountsAreShortenedDownNeverUp() {
        assertEquals("100 mil", Format.compact(100_000));
        assertEquals("450,7 mil", Format.compact(450_799));
        assertEquals("999,9 mil", Format.compact(999_999));
        assertEquals("1 mi", Format.compact(1_000_000));
        assertEquals("12,4 mi", Format.compact(12_450_780));
        assertEquals("999,9 mi", Format.compact(999_999_999));
        assertEquals("1,2 bi", Format.compact(1_250_000_000L));
        assertEquals("9.223.372.036,8 bi", Format.compact(Long.MAX_VALUE));
    }

    @Test
    void negativeAmountsKeepTheirSign() {
        assertEquals("-12,4 mi", Format.compact(-12_450_780));
        assertEquals("-50", Format.compact(-50));
    }

    @Test
    void theCountdownSaysWhenLessThanAMinuteIsLeft() {
        assertEquals("5h 07m", Format.hoursMinutes(Duration.ofMinutes(307)));
        assertEquals("0h 12m", Format.hoursMinutes(Duration.ofMinutes(12)));
        assertEquals("menos de 1m", Format.hoursMinutes(Duration.ofSeconds(40)));
        assertEquals("menos de 1m", Format.hoursMinutes(Duration.ofSeconds(-5)));
    }
}
