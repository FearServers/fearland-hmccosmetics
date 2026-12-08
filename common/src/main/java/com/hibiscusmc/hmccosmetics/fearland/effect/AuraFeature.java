package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Auras: ONE repeating task for the whole server, every {@value Orbit#UPDATE_TICKS} ticks. Particle rounds last
 * {@value #PERIOD} ticks; each cosmetic's {@code every-ticks} (min {@value #PERIOD}) decides which rounds it fires
 * on. Orbit elements ({@code orbit:}, see {@link OrbitSpec}) are moved on every run.
 * <pre>
 * slot: AURA
 * every-ticks: 10
 * pattern: ring            # ring | random
 * ring-radius: 0.8         # ring only
 * points: 6                # ring only, 1..16 points per round
 * spin: 90                 # ring only, degrees per second
 * effect: {particle: ..., ...}   # EffectSpec; with ring it is played at each point
 * orbit: {...}             # optional OrbitSpec
 * </pre>
 * Orbits exist only for visible wearers ({@link PlayerGate}) and are removed on unequip, swap, hide, quit, world
 * change, death and disable. {@code fearland.yml > auras.show-to-owner} (default true) hides the aura (particles
 * and orbit) from its wearer when false.
 */
public final class AuraFeature implements FearlandFeature, Listener {

    static final int PERIOD = 5;
    /** Length of one particle round, for the preview. */
    public static final int PERIOD_TICKS = PERIOD;

    /** Parsed once per cosmetic id. */
    record Aura(@NotNull EffectSpec spec, int everyRounds, boolean ring, double ringRadius, int points, double spin,
                @Nullable OrbitSpec orbit) {
        static Aura parse(@NotNull FearlandCosmetic cosmetic) {
            EffectSpec spec;
            try {
                spec = EffectSpec.parse(cosmetic.node("effect"));
            } catch (RuntimeException e) {
                warn(cosmetic, "invalid aura effect: " + e.getMessage());
                spec = EffectSpec.NONE;
            }
            OrbitSpec orbit;
            try {
                orbit = OrbitSpec.parse(cosmetic.node("orbit"));
            } catch (RuntimeException e) {
                warn(cosmetic, "invalid aura orbit: " + e.getMessage());
                orbit = null;
            }
            return new Aura(spec, AuraFeature.everyRounds(cosmetic.node("every-ticks").getInt(10)),
                "ring".equalsIgnoreCase(cosmetic.node("pattern").getString("ring")),
                cosmetic.node("ring-radius").getDouble(0.8), Math.max(1, Math.min(16, cosmetic.node("points").getInt(6))),
                cosmetic.node("spin").getDouble(90), orbit);
        }

        private static void warn(FearlandCosmetic cosmetic, String message) {
            Logger.getLogger("HMCCosmetics").log(Level.WARNING, "Cosmetic " + cosmetic.getId() + ": " + message);
        }
    }

    /** {@code every-ticks} to a number of {@value #PERIOD}-tick rounds, minimum 1. */
    static int everyRounds(int everyTicks) {
        return Math.max(1, Math.round(everyTicks / (float) PERIOD));
    }

    /** True when the run ending at {@code ticks} crossed into a new {@value #PERIOD}-tick round. */
    static boolean newRound(long ticks, int step) {
        return ticks / PERIOD != (ticks - step) / PERIOD;
    }

    private static final CosmeticCache<Aura> AURAS = new CosmeticCache<>(Aura::parse);

    private final Map<UUID, Orbit> orbits = new HashMap<>();
    private final Location base = new Location(null, 0, 0, 0);
    private final Location point = new Location(null, 0, 0, 0);
    private Plugin plugin;
    private BukkitTask task;
    private long ticks;
    private boolean lastToOwner = true;

    @Override
    public void start(@NotNull Plugin owner) {
        stop();
        plugin = owner;
        owner.getServer().getPluginManager().registerEvents(this, owner);
        task = Bukkit.getScheduler().runTaskTimer(owner, this::tick, Orbit.UPDATE_TICKS, Orbit.UPDATE_TICKS);
    }

    @Override
    public void stop() {
        if (task != null) task.cancel();
        task = null;
        HandlerList.unregisterAll(this);
        removeAll();
        EffectDisplays.clear();
    }

    @Override
    public void reload() {
        AURAS.clear();
        removeAll(); // re-created from the new catalog on the next run
    }

    private void removeAll() {
        orbits.values().forEach(Orbit::remove);
        orbits.clear();
    }

    private void tick() {
        FearlandSettings settings = FearlandSettings.get();
        if (!settings.enabled(Category.AURAS)) {
            removeAll();
            return;
        }
        ticks += Orbit.UPDATE_TICKS;
        boolean particles = newRound(ticks, Orbit.UPDATE_TICKS);
        long round = ticks / PERIOD;
        boolean toOwner = settings.section("auras").node("show-to-owner").getBoolean(true);
        if (toOwner != lastToOwner) {
            lastToOwner = toOwner;
            removeAll();
        }
        Set<UUID> seen = new HashSet<>();
        for (CosmeticUser user : CosmeticUsers.values()) {
            Player player = user.getPlayer();
            if (player == null || user.isInWardrobe() || player.isDead()) continue;
            FearlandCosmetic cosmetic = PlayerGate.worn(user, player, CosmeticSlot.AURA);
            if (cosmetic == null) continue;
            Aura aura = AURAS.get(cosmetic);
            player.getLocation(base);
            if (aura.orbit() != null) {
                seen.add(player.getUniqueId());
                orbit(player, cosmetic, aura.orbit(), toOwner);
            }
            if (particles && !aura.spec().isEmpty() && round % aura.everyRounds() == 0) {
                play(aura, base, round, toOwner ? null : player, point);
            }
        }
        // unequipped, swapped to an aura without orbit, hidden, invisible, offline...
        orbits.entrySet().removeIf(entry -> {
            if (seen.contains(entry.getKey())) return false;
            entry.getValue().remove();
            return true;
        });
    }

    private void orbit(Player player, FearlandCosmetic cosmetic, OrbitSpec spec, boolean toOwner) {
        Orbit current = orbits.get(player.getUniqueId());
        if (current != null && (!current.cosmeticId().equals(cosmetic.getId()) || !current.healthy(base))) {
            current.remove();
            orbits.remove(player.getUniqueId());
            current = null;
        }
        if (current == null) {
            Orbit created = Orbit.spawn(plugin, cosmetic.getId(), spec, base, null, toOwner ? null : player);
            if (created != null) orbits.put(player.getUniqueId(), created);
        } else {
            current.update(base);
        }
    }

    private void drop(UUID id) {
        Orbit orbit = orbits.remove(id);
        if (orbit != null) orbit.remove();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        drop(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        drop(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        drop(event.getEntity().getUniqueId());
    }

    /** The parsed orbit of an aura cosmetic, or null (the preview mannequin). */
    public static @Nullable OrbitSpec orbitOf(@NotNull FearlandCosmetic cosmetic) {
        return AURAS.get(cosmetic).orbit();
    }

    /**
     * One round of {@code cosmetic}'s aura around {@code anchor} (the preview mannequin) when {@code round} is one of
     * its rounds; a round lasts {@value #PERIOD} ticks, as for the players' auras. {@code viewer}: the only player
     * who sees it.
     */
    public static void playRound(@NotNull FearlandCosmetic cosmetic, @NotNull Location anchor, long round, @Nullable Player viewer) {
        Aura aura = AURAS.get(cosmetic);
        if (aura.spec().isEmpty() || round % aura.everyRounds() != 0) return;
        Location point = new Location(anchor.getWorld(), 0, 0, 0);
        if (!aura.ring()) {
            aura.spec().play(null, anchor, null, viewer == null ? null : java.util.List.of(viewer), null);
            return;
        }
        ring(aura, anchor, round, point, at -> aura.spec().play(null, at, null, viewer == null ? null : java.util.List.of(viewer), null));
    }

    private static void play(Aura aura, Location base, long round, @Nullable Player hidden, Location point) {
        if (!aura.ring()) {
            aura.spec().play(base, hidden);
            return;
        }
        ring(aura, base, round, point, at -> aura.spec().play(at, hidden));
    }

    private static void ring(Aura aura, Location base, long round, Location point, java.util.function.Consumer<Location> action) {
        double start = Math.toRadians(aura.spin() * round * PERIOD / 20.0);
        double step = 2 * Math.PI / aura.points();
        point.setWorld(base.getWorld());
        for (int i = 0; i < aura.points(); i++) {
            double angle = start + step * i;
            point.set(base.getX() + Math.cos(angle) * aura.ringRadius(), base.getY(), base.getZ() + Math.sin(angle) * aura.ringRadius());
            action.accept(point);
        }
    }
}
