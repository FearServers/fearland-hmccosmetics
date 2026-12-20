package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticHideEvent;
import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticRemoveEvent;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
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
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * TRAIL: emitted from {@link PlayerMoveEvent} only when the position changed and the player travelled at least
 * {@code min-distance} (default 0.5) since the last emission; nothing while standing still. JUMP: Paper's
 * {@link PlayerJumpEvent} ({@code trigger: jump}, default) or the landing after it ({@code trigger: land},
 * {@link LandTracker}); visual only. Both accept {@code effect} or {@code effects}. Previews call
 * {@code EffectSequence.previewBehind} on each emission (the location's yaw
 * orients footprints).
 *
 * <p>Nothing of a trail outlives what produced it: its displays are removed on unequip and swap (HMCC's own remove
 * event), hide, teleport, quit, world change, death, reload and disable; and while its wearer previews a trail the
 * real one is {@link #suppress suppressed}, so two never show together.
 */
public final class TrailFeature implements FearlandFeature, Listener {

    record Trail(@NotNull EffectSequence sequence, double minDistance) {
    }

    private final CosmeticCache<Trail> trails = new CosmeticCache<>(cosmetic ->
        new Trail(EffectCatalog.sequence(cosmetic), Math.max(0.1, cosmetic.node("min-distance").getDouble(0.5))));
    private final Map<UUID, TrailThrottle> throttles = new HashMap<>();
    /** Bumped whenever a wearer's trail is taken away, so its delayed steps never mix with the next one. */
    private final Map<UUID, Integer> generations = new HashMap<>();
    private final LandTracker lands = new LandTracker();
    private static final Set<UUID> SUPPRESSED = new HashSet<>();
    private Plugin plugin;

    /** Stops the worn trail of {@code player} and removes what it left (they are previewing a trail). */
    public static void suppress(@NotNull UUID player) {
        SUPPRESSED.add(player);
        EffectDisplays.removeOwned(player);
    }

    public static void release(@NotNull UUID player) {
        SUPPRESSED.remove(player);
    }

    static boolean suppressed(@NotNull UUID player) {
        return SUPPRESSED.contains(player);
    }

    @Override
    public void start(@NotNull Plugin owner) {
        plugin = owner;
        Bukkit.getPluginManager().registerEvents(this, owner);
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
        throttles.clear();
        generations.clear();
        lands.clear();
        SUPPRESSED.clear();
    }

    @Override
    public void reload() {
        throttles.clear();
        generations.replaceAll((id, generation) -> generation + 1);
        EffectDisplays.clear();
        EffectCatalog.clear();
        trails.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) return;
        Player player = event.getPlayer();
        if (lands.airborne(player.getUniqueId())) land(player, event.getTo());
        FearlandCosmetic cosmetic = PlayerGate.worn(player, CosmeticSlot.TRAIL);
        if (cosmetic == null || suppressed(player.getUniqueId())) return;
        Trail trail = trails.get(cosmetic);
        if (trail.sequence().isEmpty()) return;
        Location to = event.getTo();
        TrailThrottle throttle = throttles.computeIfAbsent(player.getUniqueId(), id -> new TrailThrottle());
        if (throttle.step(to.getWorld(), to.getX(), to.getY(), to.getZ(), trail.minDistance())) {
            UUID id = player.getUniqueId();
            int generation = generations.computeIfAbsent(id, key -> 0);
            trail.sequence().playBehind(plugin, behind(event.getFrom(), to), player,
                () -> generations.getOrDefault(id, -1) == generation && !suppressed(id));
        }
    }

    /** How far behind the walker a step of the trail is left, in blocks. */
    static final double BEHIND = 1.2;

    /**
     * Where a trail step lands: {@value #BEHIND} blocks back along the movement {@code from} to {@code to}, so it stays
     * on the path instead of inside the walker's body. Height is that of {@code to}; the yaw
     * (footprints) is the direction of the movement, not where the walker looks.
     */
    public static @NotNull Location behind(@NotNull Location from, @NotNull Location to) {
        Location at = to.clone();
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        double length = Math.hypot(dx, dz);
        if (length > 1e-4) {
            at.add(-dx / length * BEHIND, 0, -dz / length * BEHIND);
            at.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        }
        return at;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        Player player = event.getPlayer();
        FearlandCosmetic cosmetic = PlayerGate.worn(player, CosmeticSlot.JUMP);
        if (cosmetic == null) return;
        if (landTrigger(cosmetic)) lands.jumped(player.getUniqueId(), System.currentTimeMillis());
        else EffectCatalog.sequence(cosmetic).playAt(plugin, event.getFrom(), null, player.getUniqueId());
    }

    private void land(Player player, Location to) {
        @SuppressWarnings("deprecation") boolean onGround = player.isOnGround(); // client-claimed: enough for a visual
        if (!lands.landed(player.getUniqueId(), onGround, System.currentTimeMillis())) return;
        FearlandCosmetic cosmetic = PlayerGate.worn(player, CosmeticSlot.JUMP);
        if (cosmetic != null && landTrigger(cosmetic)) EffectCatalog.sequence(cosmetic).playAt(plugin, to, null, player.getUniqueId());
    }

    /** {@code trigger: land} (else the default {@code jump}). */
    public static boolean landTrigger(@NotNull FearlandCosmetic cosmetic) {
        return "land".equalsIgnoreCase(cosmetic.node("trigger").getString("jump"));
    }

    /** HMCC's unequip, also fired for the old cosmetic of a swap. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRemove(PlayerCosmeticRemoveEvent event) {
        Cosmetic cosmetic = event.getCosmetic();
        if (cosmetic != null) removed(event.getUniqueId(), cosmetic.getSlot());
    }

    void removed(@NotNull UUID wearer, @Nullable CosmeticSlot slot) {
        if (slot == CosmeticSlot.TRAIL) forget(wearer);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHide(PlayerCosmeticHideEvent event) {
        forget(event.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        forget(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        forget(event.getPlayer().getUniqueId());
        SUPPRESSED.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        forget(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        forget(event.getEntity().getUniqueId());
    }

    private void forget(UUID player) {
        throttles.remove(player);
        generations.computeIfPresent(player, (id, generation) -> generation + 1);
        lands.forget(player);
        EffectDisplays.removeOwned(player);
    }
}
