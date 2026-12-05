package com.hibiscusmc.hmccosmetics.fearland.message;

import com.hibiscusmc.hmccosmetics.api.events.PlayerLoadEvent;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.effect.Cooldowns;
import com.hibiscusmc.hmccosmetics.fearland.effect.PlayerGate;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.logging.Level;

/**
 * JOIN_MESSAGE: announces the equipped {@code message} (MiniMessage, {@code <player>} = the name, PlaceholderAPI
 * first when present) once the HMCC user is loaded ({@link PlayerLoadEvent}, the moment the equipped data exists).
 * Per player at most once per {@code join-messages.repeat-after-minutes} (default 30), kept in memory on each server:
 * the cooldown is per server, so hopping between servers can announce again. The vanilla join message is not touched:
 * FearLandEssentials owns it.
 */
public final class JoinMessageFeature implements FearlandFeature, Listener {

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

    @EventHandler
    public void onLoad(PlayerLoadEvent event) {
        Player player = event.getUser().getPlayer();
        if (player == null) return;
        var section = FearlandSettings.get().section("join-messages");
        if (!FearlandSettings.get().enabled(Category.ENTRADA) || !section.node("enabled").getBoolean(true)) return;
        FearlandCosmetic cosmetic = PlayerGate.wornForAnnouncement(event.getUser(), player, CosmeticSlot.JOIN_MESSAGE);
        if (cosmetic == null) return;
        String raw = cosmetic.node("message").getString();
        if (raw == null || raw.isBlank()) return;
        long window = (long) (Math.max(0, section.node("repeat-after-minutes").getDouble(30)) * 60_000);
        if (!announced.tryAcquire(player.getUniqueId(), System.currentTimeMillis(), window)) return;
        try {
            Bukkit.getServer().sendMessage(render(player, raw));
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Join message of " + cosmetic.getId() + " is invalid: " + e.getMessage());
        }
    }

    /** The announcement {@code raw} as {@code player} would make it (also the preview, sent only to the player). */
    public static @NotNull net.kyori.adventure.text.Component render(@NotNull Player player, @NotNull String raw) {
        return MiniMessage.miniMessage().deserialize(resolve(player, raw), Placeholder.unparsed("player", player.getName()));
    }

    private static String resolve(Player player, String raw) {
        return Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI") ? Papi.apply(player, raw) : raw;
    }

    /** Isolated so the class loads only when PlaceholderAPI is present. */
    private static final class Papi {
        static String apply(Player player, String raw) {
            return PlaceholderAPI.setPlaceholders(player, raw);
        }
    }
}
