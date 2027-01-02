package com.hibiscusmc.hmccosmetics.fearland;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.logging.Level;

/** Entry point of the FearLand extension: loads fearland.yml and starts every feature. */
public final class FearlandCosmetics {

    /** Every feature, in start order. Add new features here. */
    private static final List<FearlandFeature> FEATURES = List.of(
        new com.hibiscusmc.hmccosmetics.fearland.service.CosmeticsFeature(),
        new com.hibiscusmc.hmccosmetics.fearland.effect.AuraFeature(),
        new com.hibiscusmc.hmccosmetics.fearland.effect.TrailFeature(),
        new com.hibiscusmc.hmccosmetics.fearland.combat.CombatEffectsFeature(),
        new com.hibiscusmc.hmccosmetics.fearland.message.JoinMessageFeature(),
        new com.hibiscusmc.hmccosmetics.fearland.message.QuitMessageFeature(),
        new com.hibiscusmc.hmccosmetics.fearland.entity.EntityFeatures(),
        new com.hibiscusmc.hmccosmetics.fearland.preview.PreviewFeature(),
        new com.hibiscusmc.hmccosmetics.fearland.conceal.OwnConcealFeature(),
        new com.hibiscusmc.hmccosmetics.fearland.glider.GliderFeature(),
        new com.hibiscusmc.hmccosmetics.fearland.situation.SituationFeature(),
        new com.hibiscusmc.hmccosmetics.fearland.nametag.NameAboveHatFeature(),
        new com.hibiscusmc.hmccosmetics.fearland.gui.CosmeticsGui(),
        new com.hibiscusmc.hmccosmetics.fearland.mannequin.MannequinFeature()
    );

    private static Plugin plugin;

    private FearlandCosmetics() {
    }

    public static void enable(@NotNull Plugin owner) {
        plugin = owner;
        loadSettings();
        for (FearlandFeature feature : FEATURES) {
            try {
                feature.start(owner);
            } catch (RuntimeException e) {
                owner.getLogger().log(Level.SEVERE, "FearLand feature " + feature.getClass().getSimpleName() + " failed to start", e);
            }
        }
    }

    /** After the catalog was reloaded (HMCCosmeticsPlugin.setup on /cosmetics reload). */
    public static void reload() {
        if (plugin == null) return; // first setup runs before enable
        try {
            loadSettings();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "fearland.yml could not be reloaded; keeping the previous settings", e);
        }
        FEATURES.forEach(FearlandFeature::reload);
    }

    public static void disable() {
        for (FearlandFeature feature : FEATURES.reversed()) {
            try {
                feature.stop();
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "FearLand feature " + feature.getClass().getSimpleName() + " failed to stop", e);
            }
        }
    }

    private static void loadSettings() {
        try (InputStream defaults = plugin.getResource("fearland.yml")) {
            if (defaults == null) throw new IllegalStateException("fearland.yml missing from the jar");
            FearlandSettings.load(plugin.getDataFolder(), defaults);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read fearland.yml", e);
        }
    }
}
