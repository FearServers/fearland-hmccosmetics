package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.EquipResult;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The equip rules of the catalog, as pure functions so the GUI, the native commands and the stored equipment share them. */
final class EquipRules {

    private EquipRules() {
    }

    /**
     * Whether the player owns it: a VIP cosmetic follows the live permission and ignores any stored row, everything
     * else follows the store.
     */
    static boolean owned(@NotNull Origin origin, boolean stored, boolean permitted) {
        return origin == Origin.VIP ? permitted : stored;
    }

    /**
     * Why a catalog cosmetic cannot be worn, or null. Order: category off on this server, not owned (a store that is
     * down or a player that is not loaded owns nothing but free cosmetics).
     */
    static @Nullable EquipResult refusal(boolean enabledHere, boolean owned, @NotNull Category category) {
        return refusal(enabledHere, owned, false, category);
    }

    /** Same, with {@code allAccess} ({@code fearland.cosmetics.all}): it replaces ownership only. */
    static @Nullable EquipResult refusal(boolean enabledHere, boolean owned, boolean allAccess, @NotNull Category category) {
        if (!enabledHere) return EquipResult.UNAVAILABLE_HERE;
        if (!owned && !allAccess) return EquipResult.NOT_OWNED;
        return null;
    }

    /** The other slots of the category: only one of them may be worn. */
    static @NotNull List<CosmeticSlot> rivals(@NotNull Category category, @NotNull CosmeticSlot slot) {
        List<CosmeticSlot> out = new ArrayList<>();
        for (CosmeticSlot other : category.slots()) if (other != slot) out.add(other);
        return out;
    }

    /**
     * True when a worn cosmetic must come off because it is not truly owned (no row, not free) and the player has no
     * {@code fearland.cosmetics.all} (lost it, or never had it). Only decided for a player whose ownership is loaded:
     * an unloaded player (store down) must not lose what they paid for.
     */
    static boolean mustRemove(boolean ownershipLoaded, boolean owned, boolean allAccess) {
        return ownershipLoaded && !owned && !allAccess;
    }
}
