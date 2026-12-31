package com.hibiscusmc.hmccosmetics.fearland.conceal;

import br.fearland.core.Services;
import br.fearland.cosmetics.api.OwnCosmetics;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import com.hibiscusmc.hmccosmetics.user.manager.UserBalloonManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Publishes {@link OwnCosmetics}: PvP plugins (the Battle Pit, Practice matches) hide a player's own worn cosmetics
 * from that player only. Every send path asks {@link OwnConceal} (balloon, backpack, hats, aura, trails, effect
 * particles), so cosmetics equipped meanwhile and respawns after a death follow it too; a toggle only refreshes what the
 * player already wears, once.
 */
public final class OwnConcealFeature implements FearlandFeature, Listener, OwnCosmetics {

    private boolean registered;

    @Override
    public void start(@NotNull Plugin plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Services.register(OwnCosmetics.class, this);
        registered = true;
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
        if (registered) Services.unregister(OwnCosmetics.class);
        registered = false;
    }

    @Override
    public void conceal(@NotNull UUID playerId, @NotNull String reason) {
        if (OwnConceal.conceal(playerId, reason)) refresh(playerId);
    }

    @Override
    public void reveal(@NotNull UUID playerId, @NotNull String reason) {
        if (OwnConceal.reveal(playerId, reason)) refresh(playerId);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        OwnConceal.forget(event.getPlayer().getUniqueId());
    }

    /** Resends what the player wears so the owner's client drops it or gets it back; the others are not touched. */
    private static void refresh(@NotNull UUID playerId) {
        CosmeticUser user = CosmeticUsers.getUser(playerId);
        Player player = Bukkit.getPlayer(playerId);
        if (user == null || player == null || user.isInWardrobe()) return;
        UserBalloonManager balloon = user.getBalloonManager();
        if (balloon != null) balloon.applyOwnConceal();
        if (user.hasCosmeticInSlot(CosmeticSlot.BACKPACK) && user.isBackpackSpawned()) user.respawnBackpack();
        user.updateCosmetic();
        player.updateInventory();
    }
}
