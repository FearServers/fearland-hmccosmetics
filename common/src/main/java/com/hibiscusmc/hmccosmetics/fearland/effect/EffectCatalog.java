package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetics;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import org.jetbrains.annotations.NotNull;

import java.util.logging.Logger;

/** Shared parse cache of the {@code effect}/{@code effects} sequences, by cosmetic id. Cleared on reload. */
public final class EffectCatalog {

    private static final CosmeticCache<EffectSequence> SEQUENCES =
        new CosmeticCache<>(cosmetic -> EffectSequence.parse(cosmetic.node(), cosmetic.getId()));

    private EffectCatalog() {
    }

    public static @NotNull EffectSequence sequence(@NotNull FearlandCosmetic cosmetic) {
        return SEQUENCES.get(cosmetic);
    }

    /**
     * Parses every loaded effect and aura once, so a bad entry is reported at start/reload instead of the first time
     * someone uses it. Bad steps are already logged one by one by the parsers; this logs the summary.
     */
    public static void validate(@NotNull Logger log) {
        int effects = 0, empty = 0, auras = 0;
        for (Cosmetic cosmetic : Cosmetics.values()) {
            if (!(cosmetic instanceof FearlandCosmetic fc)) continue;
            boolean declared = !fc.node().node("effects").virtual() || !fc.node().node("effect").virtual();
            if (declared) {
                effects++;
                if (sequence(fc).isEmpty()) {
                    empty++;
                    log.warning("Cosmetic " + fc.getId() + ": no valid effect step");
                }
            }
            if (fc.getSlot() == CosmeticSlot.AURA) {
                auras++;
                AuraSpec aura = AuraSpec.parse(fc.node(), message -> log.warning("Cosmetic " + fc.getId() + ": " + message));
                if (aura.isEmpty()) log.warning("Cosmetic " + fc.getId() + ": aura with nothing to show");
            }
        }
        if (effects + auras > 0) {
            log.info("Effects checked: " + effects + " sequences (" + empty + " empty), " + auras + " auras");
        }
    }

    public static void clear() {
        SEQUENCES.clear();
        EffectMaterials.clear();
    }
}
