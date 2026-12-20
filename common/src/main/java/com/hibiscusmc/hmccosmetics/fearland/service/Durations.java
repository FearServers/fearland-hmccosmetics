package com.hibiscusmc.hmccosmetics.fearland.service;

import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses {@code 24h}, {@code 90m}, {@code 30s}, {@code 7d}, {@code 1d12h} or ISO-8601 ({@code PT24H}). */
public final class Durations {

    private static final Pattern PART = Pattern.compile("(\\d+)\\s*([smhdw])");

    private Durations() {
    }

    public static @NotNull Duration parse(@NotNull String text) {
        String value = text.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith("p")) return Duration.parse(value);
        Matcher matcher = PART.matcher(value);
        Duration total = Duration.ZERO;
        int end = 0;
        while (matcher.find()) {
            if (!value.substring(end, matcher.start()).isBlank()) throw new IllegalArgumentException("Invalid duration '" + text + "'");
            long amount = Long.parseLong(matcher.group(1));
            total = total.plus(switch (matcher.group(2)) {
                case "s" -> Duration.ofSeconds(amount);
                case "m" -> Duration.ofMinutes(amount);
                case "h" -> Duration.ofHours(amount);
                case "d" -> Duration.ofDays(amount);
                default -> Duration.ofDays(7 * amount);
            });
            end = matcher.end();
        }
        if (end == 0 || !value.substring(end).isBlank()) throw new IllegalArgumentException("Invalid duration '" + text + "'");
        return total;
    }
}
