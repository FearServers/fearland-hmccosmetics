package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.EquipResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The equip rules of the catalog, as pure functions so the GUI, the native commands and the stored equipment share them. */
final class EquipRules {

    private EquipRules() {
    }

    /**
     * Why a catalog cosmetic cannot be worn, or null. Order: category off on this server, not owned (a store that is
     * down or a player that is not loaded owns nothing but free cosmetics), Ultra tag without Ultra.
     */
    static @Nullable EquipResult refusal(boolean enabledHere, boolean owned, @NotNull Category category, boolean ultra) {
        if (!enabledHere) return EquipResult.UNAVAILABLE_HERE;
        if (!owned) return EquipResult.NOT_OWNED;
        if (category == Category.TAG_ULTRA && !ultra) return EquipResult.REQUIRES_ULTRA;
        return null;
    }

    /** The other slots of the category (the accessory has three, only one may be worn). */
    static @NotNull List<CosmeticSlot> rivals(@NotNull Category category, @NotNull CosmeticSlot slot) {
        List<CosmeticSlot> out = new ArrayList<>();
        for (CosmeticSlot other : category.slots()) if (other != slot) out.add(other);
        return out;
    }
}
