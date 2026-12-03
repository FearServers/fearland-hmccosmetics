package com.hibiscusmc.hmccosmetics.fearland.emote;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Public entry point of the emotes (used by {@code /emote} and the dialog). Main thread only. */
public final class EmoteService {

    static volatile EmoteFeature feature;

    private EmoteService() {
    }

    /**
     * Plays {@code cosmetic} for {@code player}. EMOTE cosmetics are not equipped: this requires
     * {@code canEquipCosmetic}. A failure tells the player on the action bar and returns false.
     */
    public static boolean play(@NotNull Player player, @NotNull FearlandCosmetic cosmetic) {
        EmoteFeature active = feature;
        return active != null && active.play(player, cosmetic);
    }

    /** Ends the player's emote, restoring pose, sneak, seat and position. Returns whether one was running. */
    public static boolean stop(@NotNull Player player) {
        EmoteFeature active = feature;
        return active != null && active.stop(player);
    }

    public static boolean isPlaying(@NotNull Player player) {
        EmoteFeature active = feature;
        return active != null && active.isPlaying(player);
    }
}
