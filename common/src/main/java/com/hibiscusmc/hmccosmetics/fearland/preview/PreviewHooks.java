package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Pets and mounts shown on the preview mannequin, built by their own features. */
final class PreviewHooks {

    /** A pet or mount demonstrated with the mannequin; ticked by the preview and removed when it ends. */
    interface Handle {
        @NotNull List<Entity> entities();

        void tick(int tick, int duration);

        void remove();
    }

    private PreviewHooks() {
    }

    static @Nullable Handle pet(@NotNull Mannequin npc, @NotNull Player viewer, @NotNull FearlandCosmetic cosmetic) {
        return null;
    }

    static @Nullable Handle mount(@NotNull Mannequin npc, @NotNull Player viewer, @NotNull FearlandCosmetic cosmetic) {
        return null;
    }
}
