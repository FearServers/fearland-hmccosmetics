package com.hibiscusmc.hmccosmetics.fearland.mount;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Public entry point of the mounts (used by {@code /montaria} and the dialog). Main thread only. */
public final class MountService {

    static volatile MountFeature feature;

    private MountService() {
    }

    /**
     * Summons the mount equipped in the MOUNT slot and seats the player on it. Refused (action-bar notice,
     * returns false) while flying, gliding, in water or lava, in another vehicle, in a blocked world, when the
     * category is disabled, the cosmetics are hidden or the ModelEngine model is missing. Already mounted: no-op.
     */
    public static boolean summon(@NotNull Player player) {
        MountFeature active = feature;
        return active != null && active.summon(player);
    }

    /** Dismounts and removes the player's mount. Returns whether there was one. */
    public static boolean dismiss(@NotNull Player player) {
        MountFeature active = feature;
        return active != null && active.dismiss(player.getUniqueId());
    }

    public static boolean isMounted(@NotNull Player player) {
        MountFeature active = feature;
        return active != null && active.isMounted(player.getUniqueId());
    }
}
