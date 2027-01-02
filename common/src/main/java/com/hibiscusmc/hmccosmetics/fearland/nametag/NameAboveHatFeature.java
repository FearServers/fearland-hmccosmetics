package com.hibiscusmc.hmccosmetics.fearland.nametag;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticHideEvent;
import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticPostEquipEvent;
import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticRemoveEvent;
import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticShowEvent;
import com.hibiscusmc.hmccosmetics.config.Settings;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import com.nexomc.nexo.api.NexoItems;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Keeps the UnlimitedNameTags name above the worn hat. UNT's own Nexo measure reads the built pack and finds nothing
 * (renamed models), so we add a hat hook with our measure; UNT takes the highest of all hooks.
 * UNT asks from its own threads: the hook only reads values published from the server thread.
 * Reflection keeps the third-party jar out of the build: only a few methods of its API are used.
 */
public final class NameAboveHatFeature implements FearlandFeature, Listener {

    /** UNT multiplies a hook's value by this inverse (Advanced.helmetHeightYOffsetMultiplier default, no advanced.yml). */
    private static final double UNT_UNITS_PER_BLOCK = 56;

    private static final long RETRY_MILLIS = 30_000;
    /** Runs of the 10-tick task between two redraws of the raised names. */
    private static final int REDRAW_EVERY = 10;
    /** Key prefix of a Nexo item worn for real; cosmetic ids have no colon. */
    private static final String WORN = "nexo:";

    private final Map<String, Double> heights = new ConcurrentHashMap<>();
    /** Hats whose model could not be read, and when to try again. */
    private final Map<String, Long> unread = new HashMap<>();
    /** In UNT units, only for players whose name goes up. */
    private final Map<UUID, Double> published = new ConcurrentHashMap<>();
    private BukkitTask task;
    private int runs;
    private Plugin plugin;
    private Object api;
    private Object hook;

    @Override
    public void start(@NotNull Plugin owner) {
        plugin = owner;
        Bukkit.getScheduler().runTask(owner, this::hook); // UNT enables after us
    }

    private void hook() {
        Plugin unt = Bukkit.getPluginManager().getPlugin("UnlimitedNameTags");
        if (unt == null || !unt.isEnabled() || !Bukkit.getPluginManager().isPluginEnabled("Nexo")) return;
        try {
            ClassLoader loader = unt.getClass().getClassLoader();
            Class<?> apiType = Class.forName("org.alexdev.unlimitednametags.api.UNTAPI", true, loader);
            Class<?> hookType = Class.forName("org.alexdev.unlimitednametags.hook.hat.HatHook", true, loader);
            api = apiType.getMethod("getInstance").invoke(null);
            hook = Proxy.newProxyInstance(loader, new Class<?>[]{hookType}, (proxy, method, args) -> switch (method.getName()) {
                case "getHigh" -> published.getOrDefault((UUID) args[0], 0.0);
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                default -> "FearLandHatHook";
            });
            apiType.getMethod("addHatHook", hookType).invoke(api, hook);
            Bukkit.getPluginManager().registerEvents(this, plugin);
            // Catches what has no event here: join, a Nexo load still running, vanish.
            task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                // UNT ignores a refresh that arrives while it is still building the tag (join, reload) and never asks
                // again, so raised names are redrawn now and then even when nothing changed.
                boolean redraw = ++runs % REDRAW_EVERY == 0;
                Bukkit.getOnlinePlayers().forEach(player -> publish(player.getUniqueId(), redraw));
            }, 10, 10);
        } catch (ReflectiveOperationException e) {
            api = null;
            plugin.getLogger().log(Level.WARNING, "UnlimitedNameTags changed its API: names are not raised above hats", e);
        }
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
        if (task != null) task.cancel();
        published.clear();
        if (api == null) return;
        try {
            api.getClass().getMethod("removeHatHook", hook.getClass().getInterfaces()[0]).invoke(api, hook);
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().log(Level.WARNING, "Could not remove the hat hook", e);
        }
        api = null;
    }

    @Override
    public void reload() {
        heights.clear();
        unread.clear();
    }

    /** Server thread: measures, publishes, and redraws the name when it changed (or a raised one when asked). */
    private void publish(UUID playerId, boolean redraw) {
        if (api == null) return;
        double units = measure(playerId);
        Double before = units > 0 ? published.put(playerId, units) : published.remove(playerId);
        if (units == (before == null ? 0 : before) && !(redraw && units > 0)) return;
        try {
            redraw(api, Bukkit.getPlayer(playerId));
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().log(Level.WARNING, "Could not refresh the name tag", e);
        }
    }

    /**
     * Only a tag UNT already made. Asked before that (a player joining with a hat on), UNT makes the tag right there
     * without its configured yOffset, and then skips its own creation: the name stays 0.3 too low until `unt reload`.
     * Nothing is lost by waiting: UNT reads our height when it makes the tag.
     */
    static void redraw(@NotNull Object api, @Nullable Player player) throws ReflectiveOperationException {
        if (player == null) return;
        Collection<?> tags = (Collection<?>) api.getClass().getMethod("getPacketDisplayText", Player.class).invoke(api, player);
        if (!tags.isEmpty()) api.getClass().getMethod("forceRefresh", UUID.class).invoke(api, player.getUniqueId());
    }

    /** In UNT units; 0 leaves the name where it was. */
    private double measure(UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) return 0;
        CosmeticUser user = CosmeticUsers.getUser(playerId);
        Cosmetic cosmetic = user == null || user.isHidden() ? null : user.getCosmetic(CosmeticSlot.HELMET);
        ItemStack worn = player.getInventory().getHelmet();
        boolean helmet = worn != null && !worn.getType().isAir();
        String hat = seenHat(cosmetic == null ? null : cosmetic.getId(), helmet, helmet ? NexoItems.idFromItem(worn) : null,
            Settings.getSlotOption(EquipmentSlot.HEAD).isRequireEmpty());
        if (hat == null) return 0;
        Double blocks = heights.get(hat);
        if (blocks == null) {
            if (System.currentTimeMillis() < unread.getOrDefault(hat, 0L)) return 0;
            ItemStack item = hat.startsWith(WORN) ? worn : user.getUserCosmeticItem(CosmeticSlot.HELMET);
            var builder = item == null ? null : NexoItems.builderFromItem(item);
            var meta = builder == null ? null : builder.getNexoMeta();
            if (meta == null || meta.getModel() == null) return 0; // Nexo still loading: ask again next time
            File pack = new File(plugin.getDataFolder().getParentFile(), "Nexo/pack");
            OptionalDouble measured = HatHeight.aboveHead(meta.getModel().asString(), key -> ModelSources.read(pack, key));
            if (measured.isEmpty()) {
                unread.put(hat, System.currentTimeMillis() + RETRY_MILLIS);
                plugin.getLogger().warning("Hat " + hat + ": model " + meta.getModel().asString() + " could not be read");
                return 0;
            }
            blocks = measured.getAsDouble();
            heights.put(hat, blocks);
        }
        return offset(blocks) * UNT_UNITS_PER_BLOCK;
    }

    /**
     * The hat the others see: the cosmetic, or the Nexo item really in the helmet slot when no cosmetic covers it
     * (UNT finds no model for those either). Null when there is nothing for us to measure.
     */
    static @Nullable String seenHat(@Nullable String cosmeticId, boolean helmet, @Nullable String nexoId, boolean requireEmpty) {
        if (cosmeticId != null && !(helmet && requireEmpty)) return cosmeticId;
        return nexoId == null ? null : WORN + nexoId;
    }

    /**
     * Blocks the name has to go up so it sits 0.15 above the hat. Without a hat it is already 0.225 above the head
     * (passenger at 1.8, UNT yOffset 0.3, head top at 1.875).
     */
    static double offset(double aboveHead) {
        return Math.max(0, aboveHead * 0.9375 - 0.075);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEquip(PlayerCosmeticPostEquipEvent event) {
        refresh(event.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRemove(PlayerCosmeticRemoveEvent event) {
        refresh(event.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHide(PlayerCosmeticHideEvent event) {
        refresh(event.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShow(PlayerCosmeticShowEvent event) {
        refresh(event.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onArmor(PlayerArmorChangeEvent event) {
        if (event.getSlot() == EquipmentSlot.HEAD) refresh(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        published.remove(event.getPlayer().getUniqueId());
    }

    /** Next tick: these events fire before the cosmetic has changed. */
    private void refresh(UUID playerId) {
        Bukkit.getScheduler().runTask(plugin, () -> publish(playerId, false));
    }
}
