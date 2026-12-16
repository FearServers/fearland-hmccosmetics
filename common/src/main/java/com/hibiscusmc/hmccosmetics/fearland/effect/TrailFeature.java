package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * TRAIL: emitted from {@link PlayerMoveEvent} only when the position changed and the player travelled at least
 * {@code min-distance} (default 0.5) since the last emission; nothing while standing still. JUMP: Paper's
 * {@link PlayerJumpEvent} ({@code trigger: jump}, default) or the landing after it ({@code trigger: land},
 * {@link LandTracker}); visual only. Both accept {@code effect} or {@code effects}. Previews call
 * {@code EffectCatalog.sequence(cosmetic).playAt(plugin, location, viewers)} on each emission (the location's yaw
 * orients footprints).
 */
public final class TrailFeature implements FearlandFeature, Listener {

    record Trail(@NotNull EffectSequence sequence, double minDistance) {
    }

    private final CosmeticCache<Trail> trails = new CosmeticCache<>(cosmetic ->
        new Trail(EffectCatalog.sequence(cosmetic), Math.max(0.1, cosmetic.node("min-distance").getDouble(0.5))));
    private final Map<UUID, TrailThrottle> throttles = new HashMap<>();
    private final LandTracker lands = new LandTracker();
    private Plugin plugin;

    @Override
    public void start(@NotNull Plugin owner) {
        plugin = owner;
        Bukkit.getPluginManager().registerEvents(this, owner);
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
        throttles.clear();
        lands.clear();
    }

    @Override
    public void reload() {
        EffectCatalog.clear();
        trails.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) return;
        Player player = event.getPlayer();
        if (lands.airborne(player.getUniqueId())) land(player, event.getTo());
        FearlandCosmetic cosmetic = PlayerGate.worn(player, CosmeticSlot.TRAIL);
        if (cosmetic == null) return;
        Trail trail = trails.get(cosmetic);
        if (trail.sequence().isEmpty()) return;
        Location to = event.getTo();
        TrailThrottle throttle = throttles.computeIfAbsent(player.getUniqueId(), id -> new TrailThrottle());
        if (throttle.step(to.getWorld(), to.getX(), to.getY(), to.getZ(), trail.minDistance())) {
            trail.sequence().playBehind(plugin, behind(event.getFrom(), to), player);
        }
    }

    /** How far behind the walker a step of the trail is left, in blocks. */
    static final double BEHIND = 0.6;

    /**
     * Where a trail step lands: {@value #BEHIND} blocks back along the movement {@code from} to {@code to}, so it stays
     * on the path instead of inside the walker's body. Height and yaw (footprints) are those of {@code to}.
     */
    public static @NotNull Location behind(@NotNull Location from, @NotNull Location to) {
        Location at = to.clone();
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        double length = Math.hypot(dx, dz);
        if (length > 1e-4) at.add(-dx / length * BEHIND, 0, -dz / length * BEHIND);
        return at;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        Player player = event.getPlayer();
        FearlandCosmetic cosmetic = PlayerGate.worn(player, CosmeticSlot.JUMP);
        if (cosmetic == null) return;
        if (landTrigger(cosmetic)) lands.jumped(player.getUniqueId(), System.currentTimeMillis());
        else EffectCatalog.sequence(cosmetic).playAt(plugin, event.getFrom());
    }

    private void land(Player player, Location to) {
        @SuppressWarnings("deprecation") boolean onGround = player.isOnGround(); // client-claimed: enough for a visual
        if (!lands.landed(player.getUniqueId(), onGround, System.currentTimeMillis())) return;
        FearlandCosmetic cosmetic = PlayerGate.worn(player, CosmeticSlot.JUMP);
        if (cosmetic != null && landTrigger(cosmetic)) EffectCatalog.sequence(cosmetic).playAt(plugin, to);
    }

    /** {@code trigger: land} (else the default {@code jump}). */
    public static boolean landTrigger(@NotNull FearlandCosmetic cosmetic) {
        return "land".equalsIgnoreCase(cosmetic.node("trigger").getString("jump"));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        throttles.remove(event.getPlayer().getUniqueId());
        lands.forget(event.getPlayer().getUniqueId());
        EffectDisplays.removeOwned(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        EffectDisplays.removeOwned(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        EffectDisplays.removeOwned(event.getEntity().getUniqueId());
    }
}
