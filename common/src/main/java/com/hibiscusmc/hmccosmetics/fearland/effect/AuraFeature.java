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
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Auras: ONE repeating task for the whole server, every {@value AuraRig#UPDATE_TICKS} ticks; each wearer has one
 * {@link AuraRig}. Two ways to declare an aura, which can be combined:
 * <pre>
 * slot: AURA
 * layers: [ ... ]          # any number of particle or display formations, see {@link AuraLayer}
 * every-ticks: 10          # classic particle step, every `every-ticks` (min {@value #PERIOD})
 * pattern: ring            # ring | random
 * ring-radius: 0.8         # ring only
 * points: 6                # ring only, 1..16 points per round
 * spin: 90                 # ring only, degrees per second
 * effect: {particle: ..., ...}   # EffectSpec; with ring it is played at each point
 * orbit: {...}             # optional OrbitSpec (one ring of displays)
 * </pre>
 * Rigs exist only for visible wearers ({@link PlayerGate}) and are closed on unequip, swap, hide, quit, world change,
 * death and disable. Each wearer uses at most {@value AuraSpec#MAX_ENTITIES} displays and the server at most
 * {@code fearland.yml > auras.max-displays} (320). {@code auras.show-to-owner} (default true) hides the aura from its
 * wearer when false.
 */
public final class AuraFeature implements FearlandFeature, Listener {

    static final int PERIOD = 5;
    /** Length of one particle round, for the preview. */
    public static final int PERIOD_TICKS = PERIOD;

    /** {@code every-ticks} to a number of {@value #PERIOD}-tick rounds, minimum 1. */
    static int everyRounds(int everyTicks) {
        return Math.max(1, Math.round(everyTicks / (float) PERIOD));
    }

    /** True when the run ending at {@code ticks} crossed into a new {@value #PERIOD}-tick round. */
    static boolean newRound(long ticks, int step) {
        return ticks / PERIOD != (ticks - step) / PERIOD;
    }

    /** Parsed once per cosmetic id. */
    private static final CosmeticCache<AuraSpec> AURAS = new CosmeticCache<>(cosmetic -> AuraSpec.parse(cosmetic.node(),
        message -> Logger.getLogger("HMCCosmetics").log(Level.WARNING, "Cosmetic " + cosmetic.getId() + ": " + message)));

    private final Map<UUID, AuraRig> rigs = new HashMap<>();
    private final Location base = new Location(null, 0, 0, 0);
    private Plugin plugin;
    private BukkitTask task;
    private long ticks;
    private boolean lastToOwner = true;

    @Override
    public void start(@NotNull Plugin owner) {
        stop();
        plugin = owner;
        owner.getServer().getPluginManager().registerEvents(this, owner);
        task = Bukkit.getScheduler().runTaskTimer(owner, this::tick, AuraRig.UPDATE_TICKS, AuraRig.UPDATE_TICKS);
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
        rigs.values().forEach(AuraRig::close);
        rigs.clear();
    }

    private void tick() {
        FearlandSettings settings = FearlandSettings.get();
        if (!settings.enabled(Category.AURAS)) {
            removeAll();
            return;
        }
        ticks += AuraRig.UPDATE_TICKS;
        boolean toOwner = settings.section("auras").node("show-to-owner").getBoolean(true);
        int maxDisplays = settings.section("auras").node("max-displays").getInt(320);
        if (toOwner != lastToOwner) {
            lastToOwner = toOwner;
            removeAll();
        }
        int live = 0;
        for (AuraRig rig : rigs.values()) live += rig.entities();
        Set<UUID> gone = new HashSet<>(rigs.keySet());
        for (CosmeticUser user : CosmeticUsers.values()) {
            Player player = user.getPlayer();
            if (player == null || user.isInWardrobe() || player.isDead()) continue;
            FearlandCosmetic cosmetic = PlayerGate.worn(user, player, CosmeticSlot.AURA);
            if (cosmetic == null) continue;
            AuraSpec spec = AURAS.get(cosmetic);
            if (spec.isEmpty()) continue;
            player.getLocation(base);
            UUID id = player.getUniqueId();
            gone.remove(id);
            AuraRig rig = rigs.get(id);
            AuraRig replaced = null;
            if (rig != null) {
                // a rig short of displays (server cap) is rebuilt once there is room again
                boolean starved = ticks % 100 == 0 && rig.entities() < spec.entities()
                    && live - rig.entities() + spec.entities() <= maxDisplays;
                if (starved || !rig.cosmeticId().equals(cosmetic.getId()) || !rig.healthy(base)) {
                    live -= rig.entities();
                    rig.close();
                    if (rig.cosmeticId().equals(cosmetic.getId())) replaced = rig;
                    rig = null;
                }
            }
            if (rig == null) {
                rig = AuraRig.open(plugin, cosmetic.getId(), spec, base, null, player, !toOwner,
                    Math.max(0, maxDisplays - live));
                if (replaced != null) rig.resume(replaced);
                live += rig.entities();
                rigs.put(id, rig);
            }
            rig.tick(base);
        }
        // unequipped, hidden, invisible, offline...
        gone.forEach(this::drop);
    }

    private void drop(UUID id) {
        AuraRig rig = rigs.remove(id);
        if (rig != null) rig.close();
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

    /** The parsed aura of a cosmetic. */
    static @NotNull AuraSpec specOf(@NotNull FearlandCosmetic cosmetic) {
        return AURAS.get(cosmetic);
    }

    /** The classic {@code orbit:} of an aura cosmetic, or null (the preview mannequin). */
    public static @Nullable OrbitSpec orbitOf(@NotNull FearlandCosmetic cosmetic) {
        return AURAS.get(cosmetic).orbit();
    }

    /**
     * The particles of one {@value #PERIOD}-tick round of {@code cosmetic}'s aura around {@code anchor}, for
     * {@code viewer} only. Displays of layers are not included: previews that want them use {@link AuraRig#preview}.
     */
    public static void playRound(@NotNull FearlandCosmetic cosmetic, @NotNull Location anchor, long round, @Nullable Player viewer) {
        AuraRig.particlesRound(AURAS.get(cosmetic), anchor, round, viewer);
    }
}
