package com.hibiscusmc.hmccosmetics.fearland.skin;

import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Keeps each player's applied texture (custom skins included) for the dialog to draw when they are offline or on another
 * server: saved on join and again on quit, so a skin changed during the session is kept too.
 */
public final class SkinRecorder implements Listener {

    private final Supplier<CosmeticStore> store;
    private final Executor executor;
    private final Logger log;

    public SkinRecorder(@NotNull Supplier<CosmeticStore> store, @NotNull Executor executor, @NotNull Logger log) {
        this.store = store;
        this.executor = executor;
        this.log = log;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        record(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        record(event.getPlayer());
    }

    private void record(Player player) {
        CosmeticStore db = store.get();
        if (!db.available()) return;
        UUID uuid = player.getUniqueId();
        ServerSource.texture(player.getPlayerProfile().getTextures()).ifPresent(texture -> executor.execute(() -> {
            try {
                db.saveSkin(uuid, texture.url(), texture.slim());
            } catch (RuntimeException e) {
                log.log(Level.WARNING, "could not save the skin of " + uuid, e);
            }
        }));
    }
}
