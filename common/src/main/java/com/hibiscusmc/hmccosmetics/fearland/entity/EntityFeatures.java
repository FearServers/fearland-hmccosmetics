package com.hibiscusmc.hmccosmetics.fearland.entity;

import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.emote.EmoteFeature;
import com.hibiscusmc.hmccosmetics.fearland.mount.MountFeature;
import com.hibiscusmc.hmccosmetics.fearland.pet.PetFeature;
import com.hibiscusmc.hmccosmetics.fearland.spray.EmojiFeature;
import com.hibiscusmc.hmccosmetics.fearland.spray.SprayFeature;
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

import java.util.List;
import java.util.logging.Level;

/**
 * One entry in {@code FearlandCosmetics.FEATURES} for the entity cosmetics (pets, emotes, sprays and emojis,
 * mounts). Also guards tagged entities (no interaction, no targeting) and purges leftovers on start and stop.
 */
public final class EntityFeatures implements FearlandFeature, Listener {

    private final List<FearlandFeature> features = List.of(new PetFeature(), new EmoteFeature(), new SprayFeature(), new EmojiFeature(), new MountFeature());
    private Plugin plugin;

    @Override
    public void start(@NotNull Plugin plugin) {
        this.plugin = plugin;
        int leftovers = FearlandEntities.purgeLeftovers();
        if (leftovers > 0) plugin.getLogger().info("Removed " + leftovers + " leftover FearLand cosmetic entities");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        for (FearlandFeature feature : features) {
            try {
                feature.start(plugin);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.SEVERE, "FearLand feature " + feature.getClass().getSimpleName() + " failed to start", e);
            }
        }
    }

    @Override
    public void stop() {
        for (FearlandFeature feature : features.reversed()) {
            try {
                feature.stop();
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "FearLand feature " + feature.getClass().getSimpleName() + " failed to stop", e);
            }
        }
        FearlandEntities.purgeLeftovers();
        org.bukkit.event.HandlerList.unregisterAll(this);
    }

    @Override
    public void reload() {
        features.forEach(FearlandFeature::reload);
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
