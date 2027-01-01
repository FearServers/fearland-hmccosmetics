package com.hibiscusmc.hmccosmetics.fearland.gui;

import org.jetbrains.annotations.NotNull;

import java.time.Duration;

/** Small formatters of the GUI. */
final class Format {

    private Format() {}

    /** 12345 as {@code 12.345}. */
    static @NotNull String number(long value) {
        String digits = Long.toString(Math.abs(value));
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) out.append('.');
            out.append(digits.charAt(i));
        }
        return (value < 0 ? "-" : "") + out;
    }

    /**
     * A balance short enough for the header: whole up to 99.999, then {@code 450,7 mil}, {@code 12,4 mi},
     * {@code 1,2 bi}, always cut down (never more than the player has). The full value goes in the hover.
     */
    static @NotNull String compact(long value) {
        if (value < 0) return "-" + compact(value == Long.MIN_VALUE ? Long.MAX_VALUE : -value);
        if (value < 100_000) return number(value);
        long unit;
        String name;
        if (value >= 1_000_000_000L) {
            unit = 1_000_000_000L;
            name = " bi";
        } else if (value >= 1_000_000L) {
            unit = 1_000_000L;
            name = " mi";
        } else {
            unit = 1_000L;
            name = " mil";
        }
        long whole = value / unit;
        long tenth = (value % unit) / (unit / 10);
        return number(whole) + (tenth == 0 ? "" : "," + tenth) + name;
    }

    /** Hours of use left, rounded up to the minute: {@code 10h}, {@code 7h 20m}, {@code 9m}. */
    static @NotNull String hours(long seconds) {
        long minutes = (seconds + 59) / 60;
        if (minutes < 60) return minutes + "m";
        return (minutes / 60) + "h" + (minutes % 60 == 0 ? "" : " " + (minutes % 60) + "m");
    }

    /** {@code 5h 12m}; {@code menos de 1m} in the last minute or when it is over. */
    static @NotNull String hoursMinutes(@NotNull Duration left) {
        long minutes = left.toMinutes();
        if (minutes <= 0) return "menos de 1m";
        return (minutes / 60) + "h " + String.format("%02d", minutes % 60) + "m";
    }
}
