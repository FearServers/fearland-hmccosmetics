package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.DialogScreen;
import br.fearland.paper.dialog.Sheet;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.set.RegistrySet;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.UseCooldownComponent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The large piece turning in the panel (CMN-03): an item body drawn over the sheet, whose pack definition
 * {@code fearland:spin/<id>} picks one of 72 angles from the item's cooldown. The server only renews a cooldown
 * once per turn. The client never says a dialog was closed, but with one open the player cannot look or move:
 * the first renewal that finds them turned or moved ends the turning.
 */
final class Spin {

    /** 26.1: the first version whose item definitions take a transformation. */
    static final int MIN_PROTOCOL = 775;
    /** 4 s a turn. */
    static final int TURN = 80;
    /** 1 minute: Escape is not told to the server, so this bounds what runs after a close. */
    static final int MAX_TURNS = 15;

    private final Plugin plugin;
    private final Map<UUID, ScheduledTask> tasks = new ConcurrentHashMap<>();

    Spin(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    static @NotNull ItemStack item(@NotNull String cosmeticId) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey("fearland", "spin/" + cosmeticId));
        UseCooldownComponent cooldown = meta.getUseCooldown();
        cooldown.setCooldownSeconds(TURN / 20f);
        cooldown.setCooldownGroup(new NamespacedKey("fearland", "spin"));
        meta.setUseCooldown(cooldown);
        item.setItemMeta(meta);
        return item;
    }

    /** {@link DialogScreen#dialog} with the item as a second body: drawn after the sheet, so on top of it. */
    static @NotNull Dialog dialog(@NotNull DialogArt art, @NotNull String title, @NotNull Sheet sheet, @NotNull ItemStack item) {
        var base = DialogScreen.base(art, title, sheet).body(List.of(
                DialogBody.plainMessage(sheet.build(), sheet.bodyWidth()),
                DialogBody.item(item).showDecorations(false).showTooltip(false).width(1).height(1).build())).build();
        return Dialog.create(factory -> factory.empty().base(base)
                .type(DialogType.dialogList(RegistrySet.valueSet(RegistryKey.DIALOG, List.of())).build()));
    }

    void start(@NotNull Player player, @NotNull ItemStack item) {
        stop(player);
        Location seen = player.getLocation();
        int[] turns = {0};
        player.setCooldown(item, TURN);
        ScheduledTask task = player.getScheduler().runAtFixedRate(plugin, self -> {
            if (++turns[0] >= MAX_TURNS || !seen.equals(player.getLocation())) {
                self.cancel();
                tasks.remove(player.getUniqueId(), self);
            } else {
                player.setCooldown(item, TURN);
            }
        }, () -> tasks.remove(player.getUniqueId()), TURN, TURN);
        if (task != null) tasks.put(player.getUniqueId(), task);
    }

    void stop(@NotNull Player player) {
        ScheduledTask task = tasks.remove(player.getUniqueId());
        if (task != null) task.cancel();
    }

    void stopAll() {
        tasks.values().forEach(ScheduledTask::cancel);
        tasks.clear();
    }
}
