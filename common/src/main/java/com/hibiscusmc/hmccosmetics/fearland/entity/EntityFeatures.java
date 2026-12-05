package com.hibiscusmc.hmccosmetics.fearland.entity;

import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Guards the only entities FearLand cosmetics still spawn (the preview mannequin and its props): tagged entities
 * cannot be interacted with, targeted or pick items up, and leftovers (of a crash, or of the removed pets and mounts
 * of the previous release, which carried the same tag) are purged on start and stop.
 */
public final class EntityFeatures implements FearlandFeature, Listener {

    @Override
    public void start(@NotNull Plugin plugin) {
        int leftovers = FearlandEntities.purgeLeftovers();
        if (leftovers > 0) plugin.getLogger().info("Removed " + leftovers + " leftover FearLand cosmetic entities");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void stop() {
        FearlandEntities.purgeLeftovers();
        org.bukkit.event.HandlerList.unregisterAll(this);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (FearlandEntities.isTagged(event.getRightClicked())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onInteractAt(PlayerInteractAtEntityEvent event) {
        if (FearlandEntities.isTagged(event.getRightClicked())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        Entity target = event.getTarget();
        if (FearlandEntities.isTagged(event.getEntity()) || (target != null && FearlandEntities.isTagged(target))) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (FearlandEntities.isTagged(event.getEntity())) event.setCancelled(true);
    }
}
