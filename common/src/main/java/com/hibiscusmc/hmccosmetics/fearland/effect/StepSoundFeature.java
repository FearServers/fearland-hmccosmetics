package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import me.lojosho.shaded.configurate.ConfigurationNode;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * STEP_SOUND: horizontal distance walked on the ground (not sneaking, flying, gliding, swimming or riding) is
 * accumulated per player; one {@code effect} plays every {@code stride} blocks (default 1.7). Without explicit
 * values the sound is quiet (volume 0.3) and audible within 16 blocks.
 */
public final class StepSoundFeature implements FearlandFeature, Listener {

    static final double DEFAULT_STRIDE = 1.7;
    static final float DEFAULT_VOLUME = 0.3f;
    static final int DEFAULT_RADIUS = 16;

    record Step(@NotNull EffectSpec spec, double stride) {
        static Step parse(@NotNull FearlandCosmetic cosmetic) {
            ConfigurationNode node = cosmetic.node("effect");
            EffectSpec spec;
            try {
                spec = EffectSpec.parse(node);
            } catch (RuntimeException e) {
                Logger.getLogger("HMCCosmetics").log(Level.WARNING, "Cosmetic " + cosmetic.getId() + ": invalid step effect: " + e.getMessage());
                spec = EffectSpec.NONE;
            }
            if (node.node("volume").virtual()) spec = spec.withVolume(DEFAULT_VOLUME);
            if (node.node("radius").virtual()) spec = spec.withRadius(DEFAULT_RADIUS);
            return new Step(spec, Math.max(0.5, cosmetic.node("stride").getDouble(DEFAULT_STRIDE)));
        }
    }

    private final CosmeticCache<Step> steps = new CosmeticCache<>(Step::parse);
    private final Map<UUID, StrideAccumulator> walkers = new HashMap<>();

    @Override
    public void start(@NotNull Plugin plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
        walkers.clear();
    }

    @Override
    public void reload() {
        steps.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) return;
        Player player = event.getPlayer();
        FearlandCosmetic cosmetic = PlayerGate.worn(player, CosmeticSlot.STEP_SOUND);
        if (cosmetic == null) return;
        StrideAccumulator walker = walkers.computeIfAbsent(player.getUniqueId(), id -> new StrideAccumulator());
        if (!player.isOnGround() || player.isSneaking() || player.isFlying() || player.isGliding()
            || player.isSwimming() || player.isInsideVehicle()) {
            walker.reset();
            return;
        }
        Step step = steps.get(cosmetic);
        if (step.spec().isEmpty()) return;
        Location from = event.getFrom(), to = event.getTo();
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        if (walker.add(Math.sqrt(dx * dx + dz * dz), System.currentTimeMillis(), step.stride())) step.spec().play(to);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        walkers.remove(event.getPlayer().getUniqueId());
    }
}
