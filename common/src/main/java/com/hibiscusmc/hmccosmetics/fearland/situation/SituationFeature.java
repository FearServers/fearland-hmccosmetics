package com.hibiscusmc.hmccosmetics.fearland.situation;

import br.fearland.combatlog.api.CombatStatus;
import br.fearland.core.Services;
import br.fearland.cosmetics.api.PlayerActivity;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.victory.VictoryEffects;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

/** Publishes {@link PlayerActivity} for the games and follows CombatLog, applying {@link Situations}. */
public final class SituationFeature implements FearlandFeature, Listener, PlayerActivity {

    private Plugin plugin;
    private BukkitTask task;
    private boolean registered;

    @Override
    public void start(@NotNull Plugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Services.register(PlayerActivity.class, this);
        registered = true;
        // CombatLog has no event for "fight over": ask twice a second.
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> Bukkit.getOnlinePlayers()
                .forEach(player -> update(player.getUniqueId())), 10, 10);
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
        if (task != null) task.cancel();
        if (registered) Services.unregister(PlayerActivity.class);
        registered = false;
    }

    @Override
    public void enter(@NotNull UUID player, @NotNull String source) {
        Situations.enter(player, source);
        update(player);
    }

    @Override
    public void leave(@NotNull UUID player, @NotNull String source) {
        Situations.leave(player, source);
        update(player);
    }

    @Override
    public void won(@NotNull Player winner, @NotNull Collection<? extends Player> viewers) {
        if (plugin != null) VictoryEffects.play(plugin, winner, viewers);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Situations.forget(event.getPlayer().getUniqueId());
        VictoryEffects.forget(event.getPlayer().getUniqueId());
    }

    private static void update(UUID playerId) {
        boolean combat = Services.find(CombatStatus.class).map(status -> status.isInCombat(playerId)).orElse(false);
        if (!Situations.update(playerId, combat)) return;
        CosmeticUser user = CosmeticUsers.getUser(playerId);
        Player player = Bukkit.getPlayer(playerId);
        if (user == null || player == null || user.isInWardrobe() || user.isHidden()) return;
        if (Situations.hides(playerId, CosmeticSlot.BALLOON)) {
            user.despawnBalloon();
            user.despawnBackpack();
        } else {
            user.respawnBalloon();
            user.respawnBackpack();
        }
        user.updateCosmetic();
        player.updateInventory();
    }
}
