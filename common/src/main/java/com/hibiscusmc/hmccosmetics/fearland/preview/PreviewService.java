package com.hibiscusmc.hmccosmetics.fearland.preview;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Temporary demonstration of a cosmetic in front of the player (implemented by the preview feature). */
public final class PreviewService {

    static volatile PreviewFeature feature;

    private PreviewService() {}

    /** Starts a preview of {@code cosmeticId} for {@code player}; false if it could not start. */
    public static boolean preview(@NotNull Player player, @NotNull String cosmeticId) {
        PreviewFeature active = feature;
        return active != null && active.start(player, cosmeticId);
    }

    /** Ends the player's preview, removing everything it spawned. */
    public static void stop(@NotNull Player player) {
        PreviewFeature active = feature;
        if (active != null) active.end(player.getUniqueId());
    }
}
