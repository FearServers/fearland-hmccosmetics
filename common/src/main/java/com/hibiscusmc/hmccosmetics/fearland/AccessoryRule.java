package com.hibiscusmc.hmccosmetics.fearland;

import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticEquipEvent;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * One accessory at a time: equipping a hat, mask, glasses (HELMET), wings or backpack (BACKPACK) or a hand
 * accessory (OFFHAND) removes the accessory in the other two slots, without asking. Saved cosmetics are loaded through
 * the same {@code addCosmetic}, so a player saved with two accessories keeps only the last one loaded.
 */
public final class AccessoryRule implements FearlandFeature, Listener {

    static final List<CosmeticSlot> SLOTS = List.of(CosmeticSlot.HELMET, CosmeticSlot.BACKPACK, CosmeticSlot.OFFHAND);

    @Override
    public void start(@NotNull Plugin plugin) {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
    }

    @Override
    public void reload() {
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEquip(PlayerCosmeticEquipEvent event) {
        CosmeticSlot slot = event.getCosmetic().getSlot();
        if (!SLOTS.contains(slot)) return;
        CosmeticUser user = event.getUser();
        for (CosmeticSlot other : SLOTS) {
            if (other != slot && user.hasCosmeticInSlot(other)) user.removeCosmeticSlot(other);
        }
    }
}
