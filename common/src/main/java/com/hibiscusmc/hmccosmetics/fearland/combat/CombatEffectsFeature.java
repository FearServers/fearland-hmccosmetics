package com.hibiscusmc.hmccosmetics.fearland.combat;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.effect.Cooldowns;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectCatalog;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectSequence;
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

/**
 * Category COMBATE, driven by {@link PlayerDeathEvent} when another player is the killer: KILL_EFFECT (of the
 * killer, at the victim), KILL_SOUND (killer hears it fully, the victim at {@code combat.victim-volume}, default
 * 0.4) and DEATH_EFFECT (of the victim, at the victim). The event is only read, never modified. Each player
 * triggers at most one kill and one death effect per {@code combat.cooldown-ms} (default 500).
 */
public final class CombatEffectsFeature implements FearlandFeature, Listener {

    private final Cooldowns kills = new Cooldowns();
    private final Cooldowns deaths = new Cooldowns();
    private Plugin plugin;

    @Override
    public void start(@NotNull Plugin owner) {
        plugin = owner;
        Bukkit.getPluginManager().registerEvents(this, owner);
    }

    @Override
    public void stop() {
        HandlerList.unregisterAll(this);
        kills.clear();
        deaths.clear();
    }

    @Override
    public void reload() {
        EffectCatalog.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer == victim) return;
        var section = FearlandSettings.get().section("combat");
        long cooldown = Math.max(0, section.node("cooldown-ms").getLong(500));
        float victimVolume = (float) section.node("victim-volume").getDouble(0.4);
        long now = System.currentTimeMillis();
        Location at = victim.getLocation();

        FearlandCosmetic killEffect = PlayerGate.worn(killer, CosmeticSlot.KILL_EFFECT);
        FearlandCosmetic killSound = PlayerGate.worn(killer, CosmeticSlot.KILL_SOUND);
        if ((killEffect != null || killSound != null) && kills.tryAcquire(killer.getUniqueId(), now, cooldown)) {
            if (killEffect != null) EffectCatalog.sequence(killEffect).playAt(plugin, at);
            if (killSound != null) {
                EffectSequence sequence = EffectCatalog.sequence(killSound);
                sequence.run(plugin, spec -> {
                    if (killer.isOnline()) spec.playSoundTo(killer, at, 1f);
                    if (victim.isOnline() && victimVolume > 0) spec.playSoundTo(victim, at, victimVolume);
                });
            }
        }
        FearlandCosmetic deathEffect = PlayerGate.worn(victim, CosmeticSlot.DEATH_EFFECT);
        if (deathEffect != null && deaths.tryAcquire(victim.getUniqueId(), now, cooldown)) {
            EffectCatalog.sequence(deathEffect).playAt(plugin, at);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        kills.forget(event.getPlayer().getUniqueId());
        deaths.forget(event.getPlayer().getUniqueId());
    }
}
