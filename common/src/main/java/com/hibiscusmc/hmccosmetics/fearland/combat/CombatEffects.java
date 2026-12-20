package com.hibiscusmc.hmccosmetics.fearland.combat;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectCatalog;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/** The playback of kill/death effects of real eliminations (the preview runs the same sequence, cancellably). */
public final class CombatEffects {

    public enum Kind { KILL, DEATH }

    private CombatEffects() {
    }

    /**
     * Plays {@code cosmetic}'s effect sequence at {@code location} (the victim's position). {@code viewers}: only
     * those players see it (preview); null means everyone in range.
     */
    public static void play(@NotNull Plugin plugin, @NotNull Kind kind, @NotNull FearlandCosmetic cosmetic,
                            @NotNull Location location, @Nullable Collection<? extends Player> viewers,
                            @Nullable java.util.UUID owner) {
        // KILL and DEATH share the engine today; the kind is kept for logs and future differences
        EffectCatalog.sequence(cosmetic).playAt(plugin, location, viewers, owner);
    }
}
