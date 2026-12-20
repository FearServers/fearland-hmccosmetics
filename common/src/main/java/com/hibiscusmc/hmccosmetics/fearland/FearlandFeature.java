package com.hibiscusmc.hmccosmetics.fearland;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** One FearLand behaviour (auras, pets, emotes, the dialog...). Started once on enable, stopped on disable. */
public interface FearlandFeature {

    void start(@NotNull Plugin plugin);

    /** Removes everything the feature spawned and cancels its tasks. Must be safe to call more than once. */
    void stop();

    /** Called after {@code /cosmetics reload} re-read the catalog and fearland.yml. */
    default void reload() {
    }
}
