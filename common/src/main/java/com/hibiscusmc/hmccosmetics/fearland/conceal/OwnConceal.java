package com.hibiscusmc.hmccosmetics.fearland.conceal;

import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Players whose own worn cosmetics are hidden from themselves (balloon, backpack and wings, hats, aura, trails and the
 * particles of their effects) for one or more named reasons, such as a PvP region or a match. The others keep seeing
 * everything; nothing is unequipped or saved. Reasons are forgotten when the player quits.
 */
public final class OwnConceal {

    private static final Map<UUID, Set<String>> REASONS = new ConcurrentHashMap<>();

    private OwnConceal() {
    }

    /** @return true when the player had no reason before, so the worn cosmetics must be refreshed */
    public static boolean conceal(@NotNull UUID owner, @NotNull String reason) {
        boolean[] first = {false};
        REASONS.compute(owner, (id, reasons) -> {
            Set<String> next = reasons == null ? ConcurrentHashMap.newKeySet() : reasons;
            first[0] = next.isEmpty();
            next.add(reason);
            return next;
        });
        return first[0];
    }

    /** @return true when that was the last reason, so the worn cosmetics must be refreshed */
    public static boolean reveal(@NotNull UUID owner, @NotNull String reason) {
        boolean[] last = {false};
        REASONS.computeIfPresent(owner, (id, reasons) -> {
            last[0] = reasons.remove(reason) && reasons.isEmpty();
            return reasons.isEmpty() ? null : reasons;
        });
        return last[0];
    }

    public static void forget(@NotNull UUID owner) {
        REASONS.remove(owner);
    }

    public static boolean active(@NotNull UUID owner) {
        return REASONS.containsKey(owner);
    }
}
