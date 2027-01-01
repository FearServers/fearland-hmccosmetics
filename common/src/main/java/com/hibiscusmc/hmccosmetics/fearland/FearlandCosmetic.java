package com.hibiscusmc.hmccosmetics.fearland;

import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import me.lojosho.shaded.configurate.ConfigurationNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A cosmetic of one of the FearLand slots (auras, trails, emotes, pets, mounts...). HMCCosmetics keeps owning
 * permissions, equip state and persistence; the behaviour reads its keys from {@link #node(Object...)}.
 * Extra keys every FearLand cosmetic may carry: {@code description} (plain text for the dialog).
 */
public final class FearlandCosmetic extends Cosmetic {

    public FearlandCosmetic(@NotNull String id, @NotNull ConfigurationNode config) {
        super(id, config);
    }

    /** True for the slots whose cosmetics are built by this class. */
    public static boolean handles(@NotNull CosmeticSlot slot) {
        return Category.of(slot) != null && slot != CosmeticSlot.HELMET && slot != CosmeticSlot.BACKPACK
            && slot != CosmeticSlot.OFFHAND && slot != CosmeticSlot.BALLOON;
    }

    /** A child node of this cosmetic's configuration (virtual when absent). */
    public @NotNull ConfigurationNode node(Object... path) {
        ConfigurationNode config = getConfig();
        if (config == null) throw new IllegalStateException("FearLand cosmetic " + getId() + " has no configuration");
        return config.node(path);
    }

    public @Nullable String description() {
        return node("description").getString();
    }

    public @NotNull Category category() {
        Category category = Category.of(getSlot());
        if (category == null) throw new IllegalStateException("Slot " + getSlot() + " has no category");
        return category;
    }
}
