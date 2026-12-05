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

    /** {@code 5h 12m}, or {@code 0h 00m} when it is over. */
    static @NotNull String hoursMinutes(@NotNull Duration left) {
        long minutes = Math.max(0, left.toMinutes());
        return (minutes / 60) + "h " + String.format("%02d", minutes % 60) + "m";
    }
}
