package com.hibiscusmc.hmccosmetics.fearland.preview;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Temporary demonstration of a cosmetic in front of the player (implemented by the preview feature). */
public final class PreviewService {

    private PreviewService() {}

    /** Starts a preview of {@code cosmeticId} for {@code player}; false if it could not start. */
    public static boolean preview(@NotNull Player player, @NotNull String cosmeticId) {
        return false;
    }
}
