package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * Category ESPECIAIS: TELEPORT_EFFECT (command/plugin teleports of more than {@value #MIN_TELEPORT} blocks or
 * across worlds: at the origin now and at the destination next tick), RESPAWN_EFFECT and VICTORY_EFFECT.
 * The victory event ({@code br.fearland.practice.event.DuelMatchEndEvent}) belongs to the FearLandAPI plugin: it is
 * registered by class name once the class can be loaded, with no compile dependency.
 */
public final class SpecialEffectsFeature implements FearlandFeature, Listener {

    static final double MIN_TELEPORT = 4.0;
    private static final String DUEL_END = "br.fearland.practice.event.DuelMatchEndEvent";

    private Plugin plugin;
    private final Listener victoryListener = new Listener() {
    };
    private boolean victoryRegistered;
    private Method getWinners;

    @Override
    public void start(@NotNull Plugin owner) {
        plugin = owner;
        Bukkit.getPluginManager().registerEvents(this, owner);
        registerVictory();
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
        HandlerList.unregisterAll(victoryListener);
        victoryRegistered = false;
    }

    @Override
    public void reload() {
        EffectCatalog.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        PlayerTeleportEvent.TeleportCause cause = event.getCause();
        if (cause != PlayerTeleportEvent.TeleportCause.COMMAND && cause != PlayerTeleportEvent.TeleportCause.PLUGIN) return;
        Location from = event.getFrom(), to = event.getTo();
        boolean far = from.getWorld() != to.getWorld() || from.distanceSquared(to) > MIN_TELEPORT * MIN_TELEPORT;
        if (!far) return;
        Player player = event.getPlayer();
        FearlandCosmetic cosmetic = PlayerGate.worn(player, CosmeticSlot.TELEPORT_EFFECT);
        if (cosmetic == null) return;
        EffectSequence sequence = EffectCatalog.sequence(cosmetic);
        if (sequence.isEmpty()) return;
        sequence.playAt(plugin, from);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && PlayerGate.worn(player, CosmeticSlot.TELEPORT_EFFECT) != null) {
                sequence.playAt(plugin, player.getLocation());
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerPostRespawnEvent event) {
        Player player = event.getPlayer();
        FearlandCosmetic cosmetic = PlayerGate.worn(player, CosmeticSlot.RESPAWN_EFFECT);
        if (cosmetic != null) EffectCatalog.sequence(cosmetic).playAt(plugin, player.getLocation());
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        if (!victoryRegistered) registerVictory();
    }

    @SuppressWarnings("unchecked")
    private void registerVictory() {
        if (victoryRegistered) return;
        try {
            Class<? extends Event> type = (Class<? extends Event>) Class.forName(DUEL_END, false, plugin.getClass().getClassLoader()).asSubclass(Event.class);
            getWinners = type.getMethod("getWinners");
            Bukkit.getPluginManager().registerEvent(type, victoryListener, EventPriority.MONITOR, (listener, event) -> {
                if (type.isInstance(event)) onVictory(event);
            }, plugin);
            victoryRegistered = true;
        } catch (ClassNotFoundException | NoClassDefFoundError e) {
            // FearLandAPI not loaded yet (retried on the next PluginEnableEvent) or absent on this server.
        } catch (ReflectiveOperationException | RuntimeException e) {
            victoryRegistered = true; // incompatible event: do not retry
            plugin.getLogger().warning("Victory effects disabled: " + DUEL_END + " is not as expected (" + e + ")");
        }
    }

    private void onVictory(Event event) {
        try {
            for (Object id : (List<?>) getWinners.invoke(event)) {
                Player winner = Bukkit.getPlayer((UUID) id);
                if (winner == null) continue;
                FearlandCosmetic cosmetic = PlayerGate.worn(winner, CosmeticSlot.VICTORY_EFFECT);
                if (cosmetic != null) EffectCatalog.sequence(cosmetic).playAt(plugin, winner.getLocation());
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            plugin.getLogger().warning("Victory effect failed: " + e);
        }
    }
}
