package com.hibiscusmc.hmccosmetics.fearland.preview;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Private demonstration of a cosmetic in front of the player (implemented by the preview feature). */
public final class PreviewService {

    static volatile PreviewFeature feature;

    private PreviewService() {}

    /**
     * Starts a preview of {@code cosmeticId} for {@code player}; false if it could not start. {@code onFinish} runs
     * once, on the main thread, only when the preview ends normally (a click on the character, {@code /cosmeticos}, or its safety timeout):
     * not on quit, death, teleport, world change, leaving the zone, a new preview or a disable.
     */
    public static boolean preview(@NotNull Player player, @NotNull String cosmeticId, @Nullable Runnable onFinish) {
        PreviewFeature active = feature;
        return active != null && active.start(player, cosmeticId, onFinish);
    }

    public static boolean preview(@NotNull Player player, @NotNull String cosmeticId) {
        return preview(player, cosmeticId, null);
    }

    /** True while a preview (or the reason one was refused) is in the player's action bar. */
    public static boolean holdsActionBar(@NotNull java.util.UUID player) {
        PreviewFeature active = feature;
        return active != null && active.holdsActionBar(player);
    }

    /** Ends the player's preview in silence, removing everything it sent. */
    public static void stop(@NotNull Player player) {
        PreviewFeature active = feature;
        if (active != null) active.end(player.getUniqueId(), PreviewSession.Reason.COMMAND);
    }
}
