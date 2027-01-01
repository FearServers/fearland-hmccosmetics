package com.hibiscusmc.hmccosmetics.fearland.situation;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Free, playing or in combat, with the same rule on every server: a player who is playing (any source) or in combat
 * shows only the hat of what is worn, to everyone. Kill and victory effects always play. Nothing is unequipped.
 */
public final class Situations {

    /** What goes away while playing or in combat. */
    private static final Set<CosmeticSlot> HIDDEN = Set.of(CosmeticSlot.BACKPACK, CosmeticSlot.OFFHAND,
            CosmeticSlot.BALLOON, CosmeticSlot.AURA, CosmeticSlot.TRAIL, CosmeticSlot.JUMP,
            CosmeticSlot.DEATH_EFFECT);

    private static final Map<UUID, Set<String>> PLAYING = new ConcurrentHashMap<>();
    private static final Set<UUID> BUSY = ConcurrentHashMap.newKeySet();

    private Situations() {
    }

    public static boolean hides(@NotNull UUID player, @NotNull CosmeticSlot slot) {
        return BUSY.contains(player) && HIDDEN.contains(slot);
    }

    static void enter(UUID player, String source) {
        PLAYING.computeIfAbsent(player, id -> ConcurrentHashMap.newKeySet()).add(source);
    }

    static void leave(UUID player, String source) {
        PLAYING.computeIfPresent(player, (id, sources) -> {
            sources.remove(source);
            return sources.isEmpty() ? null : sources;
        });
    }

    /** @return true when what others see changed */
    static boolean update(UUID player, boolean inCombat) {
        return inCombat || PLAYING.containsKey(player) ? BUSY.add(player) : BUSY.remove(player);
    }

    static void forget(UUID player) {
        PLAYING.remove(player);
        BUSY.remove(player);
    }
}
