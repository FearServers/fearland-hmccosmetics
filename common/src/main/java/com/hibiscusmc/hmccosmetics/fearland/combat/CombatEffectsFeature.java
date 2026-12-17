package com.hibiscusmc.hmccosmetics.fearland.combat;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectCatalog;
import com.hibiscusmc.hmccosmetics.fearland.effect.PlayerGate;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.logging.Level;

/**
 * Categories KILL and MORTE. An elimination comes from the vanilla {@link PlayerDeathEvent} (MONITOR, read only;
 * the killer is {@code Player#getKiller}) or from Practice's {@code DuelEliminationEvent} (rounds whose lethal hit is
 * intercepted, so no vanilla death happens; registered only when the class exists). Per elimination: the victim's
 * DEATH_EFFECT and, when another player killed, the killer's KILL_EFFECT, both at the victim's position, each victim
 * at most once per {@code combat.cooldown-ms} (default 500) across both sources ({@link CombatDecision}). Drops,
 * damage, inventory, score and respawn are never touched.
 */
public final class CombatEffectsFeature implements FearlandFeature, Listener {

    private final CombatDecision decision = new CombatDecision();
    private Plugin plugin;
    private Listener duelListener;

    @Override
    public void start(@NotNull Plugin owner) {
        plugin = owner;
        Bukkit.getPluginManager().registerEvents(this, owner);
        EffectCatalog.validate(owner.getLogger());
        if (duelEventsAvailable()) {
            try {
                duelListener = new DuelEliminationListener(this);
                Bukkit.getPluginManager().registerEvents(duelListener, owner);
                owner.getLogger().info("Kill/death effects also follow Practice eliminations (DuelEliminationEvent)");
            } catch (LinkageError e) {
                duelListener = null;
                owner.getLogger().log(Level.WARNING, "DuelEliminationEvent present but not usable; only vanilla deaths trigger kill/death effects", e);
            }
        }
    }

    private static boolean duelEventsAvailable() {
        try {
            Class.forName(DuelEliminationListener.EVENT_CLASS, false, CombatEffectsFeature.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
        if (duelListener != null) HandlerList.unregisterAll(duelListener);
        duelListener = null;
        decision.clear();
    }

    @Override
    public void reload() {
        EffectCatalog.clear();
        if (plugin != null) EffectCatalog.validate(plugin.getLogger());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        eliminated(victim.getUniqueId(), killer == null ? null : killer.getUniqueId(), victim.getLocation());
    }

    /** One elimination from any source. */
    void eliminated(@NotNull UUID victimId, @Nullable UUID killerId, @NotNull Location at) {
        if (at.getWorld() == null) return;
        long window = Math.max(0, FearlandSettings.get().section("combat").node("cooldown-ms").getLong(500));
        CombatDecision.Plan plan = decision.decide(victimId, killerId, System.currentTimeMillis(), window);
        if (plan == null) return;
        Player killer = plan.killer() == null ? null : Bukkit.getPlayer(plan.killer());
        if (killer != null) {
            FearlandCosmetic kill = PlayerGate.wornForCombat(killer, CosmeticSlot.KILL_EFFECT);
            if (kill != null) CombatEffects.play(plugin, CombatEffects.Kind.KILL, kill, at, null, plan.killer());
        }
        Player victim = Bukkit.getPlayer(plan.victim());
        if (victim != null) {
            FearlandCosmetic death = PlayerGate.wornForCombat(victim, CosmeticSlot.DEATH_EFFECT);
            if (death != null) CombatEffects.play(plugin, CombatEffects.Kind.DEATH, death, at, null, plan.victim());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        decision.forget(event.getPlayer().getUniqueId());
    }
}
