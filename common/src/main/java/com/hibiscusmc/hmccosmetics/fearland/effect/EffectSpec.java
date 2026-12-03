package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * One burst of particles and/or one sound, read from a cosmetic node:
 * <pre>
 * particle: HEART          # org.bukkit.Particle name; DUST takes color + size
 * count: 2
 * offset: [0.4, 0.5, 0.4]
 * speed: 0.0
 * y: 1.0                   # height above the anchor (feet)
 * color: "#ff5577"         # DUST / DUST_COLOR_TRANSITION / ENTITY_EFFECT
 * size: 1.0
 * sound: minecraft:block.amethyst_block.chime
 * volume: 0.5
 * pitch: 1.2
 * </pre>
 * Viewers are limited to {@code radius} blocks (32 by default) so the cost stays bounded.
 */
public record EffectSpec(@Nullable Particle particle, int count, double ox, double oy, double oz, double speed,
                         double y, @Nullable Color color, float size, @Nullable Key sound, float volume, float pitch,
                         int radius) {

    public static final EffectSpec NONE = new EffectSpec(null, 0, 0, 0, 0, 0, 0, null, 1, null, 0, 1, 32);

    public static @NotNull EffectSpec parse(@NotNull ConfigurationNode node) {
        if (node.virtual()) return NONE;
        Particle particle = null;
        String particleName = node.node("particle").getString();
        if (particleName != null) {
            particle = Registry.PARTICLE_TYPE.get(org.bukkit.NamespacedKey.minecraft(particleName.toLowerCase(Locale.ROOT)));
            if (particle == null) throw new IllegalArgumentException("Unknown particle " + particleName);
        }
        List<? extends ConfigurationNode> offset = node.node("offset").childrenList();
        double ox = offset.size() > 0 ? offset.get(0).getDouble() : 0;
        double oy = offset.size() > 1 ? offset.get(1).getDouble() : 0;
        double oz = offset.size() > 2 ? offset.get(2).getDouble() : 0;
        String colorText = node.node("color").getString();
        Color color = colorText == null ? null : Color.fromRGB(Integer.parseInt(colorText.replace("#", ""), 16));
        String soundText = node.node("sound").getString();
        Key sound = soundText == null ? null : Key.key(soundText);
        return new EffectSpec(particle, node.node("count").getInt(1), ox, oy, oz, node.node("speed").getDouble(0),
            node.node("y").getDouble(0), color, (float) node.node("size").getDouble(1), sound,
            (float) node.node("volume").getDouble(0.6), (float) node.node("pitch").getDouble(1), node.node("radius").getInt(32));
    }

    public EffectSpec withVolume(float newVolume) {
        return new EffectSpec(particle, count, ox, oy, oz, speed, y, color, size, sound, newVolume, pitch, radius);
    }

    public EffectSpec withRadius(int newRadius) {
        return new EffectSpec(particle, count, ox, oy, oz, speed, y, color, size, sound, volume, pitch, newRadius);
    }

    /** Plays only the sound, only to { listener}, at { volumeScale} of the configured volume. */
    public void playSoundTo(@NotNull Player listener, @NotNull Location at, float volumeScale) {
        if (sound == null) return;
        listener.playSound(Sound.sound(sound, Sound.Source.PLAYER, volume * volumeScale, pitch), at.getX(), at.getY(), at.getZ());
    }

    public boolean isEmpty() {
        return particle == null && sound == null;
    }

    /** Plays at {@code anchor} (+ {@link #y}) for players within {@link #radius}. */
    public void play(@NotNull Location anchor) {
        play(anchor, null);
    }

    /** Like {@link #play(Location)}; {@code hiddenFrom} is skipped (e.g. the wearer for first-person auras). */
    public void play(@NotNull Location anchor, @Nullable Player hiddenFrom) {
        World world = anchor.getWorld();
        if (world == null) return;
        Location at = anchor.clone().add(0, y, 0);
        List<Player> viewers = world.getNearbyPlayers(at, radius).stream()
            .filter(viewer -> viewer != hiddenFrom)
            .map(Player.class::cast).toList();
        if (viewers.isEmpty()) return;
        if (particle != null && count > 0) {
            var builder = particle.builder().location(at).count(count).offset(ox, oy, oz).extra(speed).receivers(viewers);
            Class<?> data = particle.getDataType();
            if (data == Particle.DustOptions.class) {
                builder.data(new Particle.DustOptions(color == null ? Color.WHITE : color, size));
            } else if (data == Color.class) {
                builder.data(color == null ? Color.WHITE : color);
            } else if (data != Void.class) {
                return; // particles needing block/item data are not supported by this spec
            }
            builder.spawn();
        }
        if (sound != null) {
            Sound adventure = Sound.sound(sound, Sound.Source.PLAYER, volume, pitch);
            for (Player viewer : viewers) viewer.playSound(adventure, at.getX(), at.getY(), at.getZ());
        }
    }
}
