package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import org.jetbrains.annotations.NotNull;

/** Shared parse cache of the {@code effect}/{@code effects} sequences, by cosmetic id. Cleared on reload. */
public final class EffectCatalog {

    private static final CosmeticCache<EffectSequence> SEQUENCES =
        new CosmeticCache<>(cosmetic -> EffectSequence.parse(cosmetic.node(), cosmetic.getId()));

    private EffectCatalog() {
    }

    public static @NotNull EffectSequence sequence(@NotNull FearlandCosmetic cosmetic) {
        return SEQUENCES.get(cosmetic);
    }

    public static void clear() {
        SEQUENCES.clear();
        EffectMaterials.clear();
    }
}
