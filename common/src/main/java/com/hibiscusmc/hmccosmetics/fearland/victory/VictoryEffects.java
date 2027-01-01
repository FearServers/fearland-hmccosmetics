package com.hibiscusmc.hmccosmetics.fearland.victory;

import br.fearland.combatlog.api.CombatStatus;
import br.fearland.core.Services;
import br.fearland.core.rarity.Rarity;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectCatalog;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectMaterials;
import com.hibiscusmc.hmccosmetics.fearland.effect.PlayerGate;
import com.hibiscusmc.hmccosmetics.fearland.effect.ViewerPrefs;
import com.hibiscusmc.hmccosmetics.fearland.preview.PreviewService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * VICTORY_EFFECT, played when a game says who won: the cosmetic's sequence where the winner stands, and optionally
 * {@code winner: {hand: "nexo:...", jump: true}}. The item in the hand is only what the others are shown; nothing
 * enters the inventory. Who sees it also reads the "usou" line; the winner does not.
 */
public final class VictoryEffects {

    public static final int TICKS = 64;
    private static final double LEAVE_DISTANCE = 8;

    /** The winner's current run: a new one, quitting or moving away drops the delayed steps of the old one. */
    private static final Map<UUID, Integer> RUNS = new HashMap<>();
    private static int next;
    /** Puts the real item back for whoever was shown the fake one. */
    private static final Map<UUID, Runnable> CUPS = new HashMap<>();

    private VictoryEffects() {
    }

    public static void play(@NotNull Plugin plugin, @NotNull Player winner, @NotNull Collection<? extends Player> viewers) {
        UUID id = winner.getUniqueId();
        release(id); // before anything else: a new win must not strand the item of the last one
        FearlandCosmetic cosmetic = PlayerGate.wornForCombat(winner, CosmeticSlot.VICTORY_EFFECT);
        if (cosmetic == null) return;
        int run = ++next;
        RUNS.put(id, run);
        Location at = winner.getLocation();
        // One audience for the effect, the item and the line: who the game names, if they want others' effects.
        List<Player> audience = Stream.concat(Stream.of(winner), viewers.stream()).distinct()
            .filter(viewer -> (viewer == winner || viewer.canSee(winner)) && ViewerPrefs.sees(viewer, id, 0))
            .map(Player.class::cast).toList();
        EffectCatalog.sequence(cosmetic).playFor(plugin, at, winner, audience, () -> current(id, run) && stillThere(winner, at));

        if (cosmetic.node("winner", "jump").getBoolean(false) && winner.isOnGround() && !winner.isInsideVehicle()) {
            winner.setVelocity(new Vector(0, 0.42, 0));
        }
        List<Player> others = audience.stream().filter(viewer -> viewer != winner).toList();
        String hand = cosmetic.node("winner", "hand").getString();
        ItemStack held = hand == null ? null : EffectMaterials.item(hand);
        if (held != null) {
            others.forEach(viewer -> viewer.sendEquipmentChange(winner, EquipmentSlot.HAND, held));
            hold(id, () -> {
                if (!winner.isOnline()) return; // gone has nothing to restore
                ItemStack real = winner.getInventory().getItemInMainHand();
                others.stream().filter(viewer -> viewer.isOnline() && viewer.getWorld() == winner.getWorld())
                    .forEach(viewer -> viewer.sendEquipmentChange(winner, EquipmentSlot.HAND, real));
            });
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (current(id, run)) release(id);
            }, TICKS);
        }
        Component line = line(winner.getName(), cosmetic.node("rarity").getString(), name(cosmetic));
        for (Player viewer : others) {
            UUID viewerId = viewer.getUniqueId();
            boolean combat = Services.find(CombatStatus.class).map(status -> status.isInCombat(viewerId)).orElse(false);
            if (reads(combat, PreviewService.holdsActionBar(viewerId))) viewer.sendActionBar(line);
        }
    }

    static void hold(UUID winner, Runnable restore) {
        release(winner);
        CUPS.put(winner, restore);
    }

    static void release(UUID winner) {
        Runnable restore = CUPS.remove(winner);
        if (restore != null) restore.run();
    }

    public static void forget(@NotNull UUID winner) {
        RUNS.remove(winner);
        CUPS.remove(winner);
    }

    static boolean current(UUID winner, int run) {
        return Integer.valueOf(run).equals(RUNS.get(winner));
    }

    private static boolean stillThere(Player winner, Location at) {
        return winner.isOnline() && winner.getWorld() == at.getWorld()
            && winner.getLocation().distanceSquared(at) <= LEAVE_DISTANCE * LEAVE_DISTANCE;
    }

    /**
     * shortcut: the server has no shared action bar order, so only a fight and a preview keep the line away; other
     * games overwrite it with their next update. Use the shared order when there is one.
     */
    static boolean reads(boolean inCombat, boolean holdsActionBar) {
        return !inCombat && !holdsActionBar;
    }

    static @NotNull Component line(@NotNull String winner, @Nullable String rarity, @NotNull Component effect) {
        String tag = Rarity.parse(rarity).map(value -> value.tag() + " ").orElse("");
        return MiniMessage.miniMessage().deserialize("<white><winner></white> <gray>usou</gray> " + tag + "<effect>",
            Placeholder.unparsed("winner", winner), Placeholder.component("effect", effect));
    }

    private static Component name(FearlandCosmetic cosmetic) {
        ItemStack item = cosmetic.getItem();
        ItemMeta meta = item == null ? null : item.getItemMeta();
        Component name = meta == null ? null : meta.hasDisplayName() ? meta.displayName() : meta.hasItemName() ? meta.itemName() : null;
        return name == null ? Component.text(cosmetic.getId()) : name;
    }
}
