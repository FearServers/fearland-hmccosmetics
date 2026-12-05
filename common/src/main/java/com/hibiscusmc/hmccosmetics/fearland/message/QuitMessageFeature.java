package com.hibiscusmc.hmccosmetics.fearland.message;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.effect.Cooldowns;
import com.hibiscusmc.hmccosmetics.fearland.effect.PlayerGate;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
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
import org.jetbrains.annotations.NotNull;

import java.util.logging.Level;

/**
 * QUIT_MESSAGE: the same as {@link JoinMessageFeature}, announced when the player leaves. Read before HMCC unloads the
 * user ({@code PlayerQuitEvent} at HIGH; HMCC's own handler is MONITOR). Per player at most once per
 * {@code quit-messages.repeat-after-minutes} (default 30), kept in memory on each server: the cooldown is per server, so hopping between servers can announce again.
 * The vanilla quit message is not touched: FearLandEssentials owns it.
 */
public final class QuitMessageFeature implements FearlandFeature, Listener {

    private final Cooldowns announced = new Cooldowns();
    private Plugin plugin;

    @Override
    public void start(@NotNull Plugin owner) {
        plugin = owner;
        Bukkit.getPluginManager().registerEvents(this, owner);
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
        announced.clear();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        var section = FearlandSettings.get().section("quit-messages");
        if (!FearlandSettings.get().enabled(Category.SAIDA) || !section.node("enabled").getBoolean(true)) return;
        CosmeticUser user = CosmeticUsers.getUser(player.getUniqueId());
        if (user == null) return;
        FearlandCosmetic cosmetic = PlayerGate.wornForAnnouncement(user, player, CosmeticSlot.QUIT_MESSAGE);
        if (cosmetic == null) return;
        String raw = cosmetic.node("message").getString();
        if (raw == null || raw.isBlank()) return;
        long window = (long) (Math.max(0, section.node("repeat-after-minutes").getDouble(30)) * 60_000);
        if (!announced.tryAcquire(player.getUniqueId(), System.currentTimeMillis(), window)) return;
        try {
            Bukkit.getServer().sendMessage(JoinMessageFeature.render(player, raw));
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Quit message of " + cosmetic.getId() + " is invalid: " + e.getMessage());
        }
    }
}
