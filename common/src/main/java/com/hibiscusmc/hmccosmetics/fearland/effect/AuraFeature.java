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
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Auras: ONE repeating task for the whole server (every {@value #PERIOD} ticks); each cosmetic's
 * {@code every-ticks} (min {@value #PERIOD}) decides which rounds it fires on.
 * <pre>
 * slot: AURA
 * every-ticks: 10
 * pattern: ring            # ring | random
 * ring-radius: 0.8         # ring only
 * points: 6                # ring only, 1..16 points per round
 * spin: 90                 # ring only, degrees per second
 * effect: {particle: ..., ...}   # EffectSpec; with ring it is played at each point
 * </pre>
 * {@code fearland.yml > auras.show-to-owner} (default true) hides the aura from its wearer when false.
 */
public final class AuraFeature implements FearlandFeature {

    static final int PERIOD = 5;

    /** Parsed once per cosmetic id. */
    record Aura(@NotNull EffectSpec spec, int everyRounds, boolean ring, double ringRadius, int points, double spin) {
        static Aura parse(@NotNull FearlandCosmetic cosmetic) {
            EffectSpec spec;
            try {
                spec = EffectSpec.parse(cosmetic.node("effect"));
            } catch (RuntimeException e) {
                Logger.getLogger("HMCCosmetics").log(Level.WARNING, "Cosmetic " + cosmetic.getId() + ": invalid aura effect: " + e.getMessage());
                spec = EffectSpec.NONE;
            }
            return new Aura(spec, AuraFeature.everyRounds(cosmetic.node("every-ticks").getInt(10)),
                "ring".equalsIgnoreCase(cosmetic.node("pattern").getString("ring")),
                cosmetic.node("ring-radius").getDouble(0.8), Math.max(1, Math.min(16, cosmetic.node("points").getInt(6))),
                cosmetic.node("spin").getDouble(90));
        }
    }

    /** {@code every-ticks} to a number of {@value #PERIOD}-tick rounds, minimum 1. */
    static int everyRounds(int everyTicks) {
        return Math.max(1, Math.round(everyTicks / (float) PERIOD));
    }

    private final CosmeticCache<Aura> auras = new CosmeticCache<>(Aura::parse);
    private final Location base = new Location(null, 0, 0, 0);
    private final Location point = new Location(null, 0, 0, 0);
    private BukkitTask task;
    private long round;

    @Override
    public void start(@NotNull Plugin plugin) {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, PERIOD, PERIOD);
    }

    @Override
    public void stop() {
        if (task != null) task.cancel();
        task = null;
    }

    @Override
    public void reload() {
        auras.clear();
    }

    private void tick() {
        FearlandSettings settings = FearlandSettings.get();
        if (!settings.enabled(Category.AURAS)) return;
        round++;
        boolean toOwner = settings.section("auras").node("show-to-owner").getBoolean(true);
        for (CosmeticUser user : CosmeticUsers.values()) {
            Player player = user.getPlayer();
            if (player == null || user.isInWardrobe()) continue;
            FearlandCosmetic cosmetic = PlayerGate.worn(user, player, CosmeticSlot.AURA);
            if (cosmetic == null) continue;
            Aura aura = auras.get(cosmetic);
            if (aura.spec().isEmpty() || round % aura.everyRounds() != 0) continue;
            player.getLocation(base);
            play(aura, base, round, toOwner ? null : player, point);
        }
    }

    /**
     * One round of {@code cosmetic}'s aura around {@code anchor} (the preview mannequin) when {@code round} is one of
     * its rounds; a round lasts {@value #PERIOD} ticks, as for the players' auras.
     */
    public static void playRound(@NotNull FearlandCosmetic cosmetic, @NotNull Location anchor, long round) {
        Aura aura = Aura.parse(cosmetic);
        if (aura.spec().isEmpty() || round % aura.everyRounds() != 0) return;
        play(aura, anchor, round, null, new Location(anchor.getWorld(), 0, 0, 0));
    }

    private static void play(Aura aura, Location base, long round, @Nullable Player hidden, Location point) {
        if (!aura.ring()) {
            aura.spec().play(base, hidden);
            return;
        }
        double start = Math.toRadians(aura.spin() * round * PERIOD / 20.0);
        double step = 2 * Math.PI / aura.points();
        point.setWorld(base.getWorld());
        for (int i = 0; i < aura.points(); i++) {
            double angle = start + step * i;
            point.set(base.getX() + Math.cos(angle) * aura.ringRadius(), base.getY(), base.getZ() + Math.sin(angle) * aura.ringRadius());
            aura.spec().play(point, hidden);
        }
    }
}
