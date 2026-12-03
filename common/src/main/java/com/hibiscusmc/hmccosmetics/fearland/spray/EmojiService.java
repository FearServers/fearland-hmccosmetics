package com.hibiscusmc.hmccosmetics.fearland.spray;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Public entry point of the floating emojis (used by {@code /emoji} and the dialog). Main thread only. */
public final class EmojiService {

    static volatile EmojiFeature feature;

    private EmojiService() {
    }

    /** Shows {@code cosmetic} above the player's head. EMOJI cosmetics are actions: this checks the permission. */
    public static boolean show(@NotNull Player player, @NotNull FearlandCosmetic cosmetic) {
        EmojiFeature active = feature;
        return active != null && active.show(player, cosmetic);
    }
}
