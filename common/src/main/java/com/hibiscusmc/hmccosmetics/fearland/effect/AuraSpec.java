package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Everything an aura draws: the classic keys ({@code effect}/{@code pattern}/{@code orbit}, see {@link AuraFeature})
 * and any number of {@link AuraLayer layers}. Bad parts are reported and skipped, the rest still works.
 *
 * @param effect the classic particle step, played around the wearer (never null, may be empty)
 * @param layers {@code layers:} followed by the classic orbit, if any
 */
public record AuraSpec(@NotNull EffectSpec effect, int everyRounds, boolean ring, double ringRadius, int points,
                       double spin, @Nullable OrbitSpec orbit, @NotNull List<AuraLayer> layers) {

    public static final int MAX_LAYERS = 8;
    /** Display entities one wearer's aura may use; layers beyond it are not spawned. */
    public static final int MAX_ENTITIES = 16;

    public static @NotNull AuraSpec parse(@NotNull ConfigurationNode cosmetic, @NotNull Consumer<String> warn) {
        EffectSpec effect = EffectSpec.NONE;
        try {
            effect = EffectSpec.parse(cosmetic.node("effect"));
        } catch (RuntimeException e) {
            warn.accept("invalid aura effect: " + e.getMessage());
        }
        List<AuraLayer> layers = new ArrayList<>();
        List<? extends ConfigurationNode> list = cosmetic.node("layers").childrenList();
        if (list.size() > MAX_LAYERS) warn.accept("layers has " + list.size() + " entries; only the first " + MAX_LAYERS + " are used");
        for (ConfigurationNode node : list.subList(0, Math.min(list.size(), MAX_LAYERS))) {
            try {
                layers.add(AuraLayer.parse(node));
            } catch (RuntimeException e) {
                warn.accept("invalid aura layer: " + e.getMessage());
            }
        }
        OrbitSpec orbit = null;
        try {
            orbit = OrbitSpec.parse(cosmetic.node("orbit"));
        } catch (RuntimeException e) {
            warn.accept("invalid aura orbit: " + e.getMessage());
        }
        if (orbit != null) layers.add(AuraLayer.of(orbit));
        AuraSpec spec = new AuraSpec(effect, AuraFeature.everyRounds(cosmetic.node("every-ticks").getInt(10)),
            "ring".equalsIgnoreCase(cosmetic.node("pattern").getString("ring")),
            cosmetic.node("ring-radius").getDouble(0.8), Math.max(1, Math.min(16, cosmetic.node("points").getInt(6))),
            cosmetic.node("spin").getDouble(90), orbit, List.copyOf(layers));
        if (spec.declaredEntities() > MAX_ENTITIES) {
            warn.accept("aura asks for " + spec.declaredEntities() + " displays; only " + MAX_ENTITIES + " are spawned");
        }
        return spec;
    }

    int declaredEntities() {
        int total = 0;
        for (AuraLayer layer : layers) if (layer.isDisplay()) total += layer.count();
        return total;
    }

    /** Display entities one wearer of this aura uses. */
    public int entities() {
        return Math.min(MAX_ENTITIES, declaredEntities());
    }

    public boolean isEmpty() {
        return effect.isEmpty() && layers.isEmpty();
    }
}
