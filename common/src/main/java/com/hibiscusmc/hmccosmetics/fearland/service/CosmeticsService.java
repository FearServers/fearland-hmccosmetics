package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.EquipResult;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.PresetView;
import com.hibiscusmc.hmccosmetics.fearland.model.PurchaseResult;
import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Everything the /cosmeticos GUI asks of the backend. The backend is the source of truth: every action re-checks
 * ownership, permissions, the server switch and the balance, whatever the GUI showed. Futures complete off the main
 * thread; callers hop back with the scheduler before touching Bukkit.
 */
public interface CosmeticsService {

    /** Capsules of the extras the player does not have for good, by cosmetic id. */
    default java.util.@NotNull Map<String, com.hibiscusmc.hmccosmetics.fearland.model.Capsule> capsules(@NotNull Player player) {
        return java.util.Map.of();
    }

    /** Spends one capsule of the extra; false when nothing was spent. */
    default java.util.concurrent.@NotNull CompletableFuture<Boolean> activateCapsule(@NotNull Player player, @NotNull String cosmeticId) {
        return java.util.concurrent.CompletableFuture.completedFuture(false);
    }

    /** The active implementation, set by the plugin on enable (null before and after). */
    static @NotNull CosmeticsService get() {
        CosmeticsService s = Holder.instance;
        if (s == null) throw new IllegalStateException("FearLand Cosmetics is not enabled");
        return s;
    }

    // Catalog
    @NotNull List<CatalogEntry> catalog(@NotNull Category category);

    @NotNull Optional<CatalogEntry> entry(@NotNull String cosmeticId);

    /** False when {@code fearland.yml > categories.<id>} turns the category off on this server. */
    boolean enabledHere(@NotNull Category category);

    /** Applies the player's effect preferences now and saves them; completes false when they could not be saved. */
    default @NotNull java.util.concurrent.CompletableFuture<Boolean> effectPrefs(@NotNull Player player,
            @NotNull com.hibiscusmc.hmccosmetics.fearland.effect.ViewerPrefs.Prefs prefs) {
        com.hibiscusmc.hmccosmetics.fearland.effect.ViewerPrefs.set(player.getUniqueId(), prefs);
        return java.util.concurrent.CompletableFuture.completedFuture(false);
    }

    /** The configured collections (id to name), in order. */
    default @NotNull java.util.Map<String, String> collections() {
        return java.util.Map.of();
    }

    /**
     * Equips what the player may use of the collection, one per category, leaving the other categories as they are;
     * completes with how many of the collection they now wear.
     */
    default @NotNull java.util.concurrent.CompletableFuture<Integer> equipCollection(@NotNull Player player, @NotNull String collection) {
        return java.util.concurrent.CompletableFuture.completedFuture(0);
    }

    // Collection
    @NotNull OwnState state(@NotNull Player player, @NotNull String cosmeticId);

    /** Number of cosmetics of the category the player owns. */
    int ownedCount(@NotNull Player player, @NotNull Category category);

    /** Equips, or removes when already equipped; replaces the other cosmetic of the category (one accessory total). */
    @NotNull EquipResult toggle(@NotNull Player player, @NotNull String cosmeticId);

    /** Everything the player wears now, in catalog order of the categories. Ownership is not touched. */
    @NotNull List<CatalogEntry> equippedEntries(@NotNull Player player);

    /** Removes the cosmetic only when worn: idempotent, never equips (a stale click cannot re-equip). True when it removed. */
    boolean unequip(@NotNull Player player, @NotNull String cosmeticId);

    /** Removes everything worn, category by category; ownership, purchases and presets stay. Returns how many were removed. */
    int unequipAll(@NotNull Player player);

    /**
     * False for a tag the player may not wear: a rank tag variant above their rank (or of a ladder they hold no rank
     * in), or an Ultra variant without Ultra. Such a tag is not shown at all; every other cosmetic is visible.
     */
    default boolean visible(@NotNull Player player, @NotNull CatalogEntry entry) {
        return true;
    }

    /** True if the player may apply Cor da tag Ultra cosmetics (VIP Ultra). */
    boolean ultra(@NotNull Player player);

    // Economy
    long balance(@NotNull Player player);

    @NotNull String currencySymbol();

    /** Buys a cosmetic with coins: charged once, owned once, refund on a failed grant. */
    @NotNull CompletableFuture<PurchaseResult> buy(@NotNull Player player, @NotNull String cosmeticId);

    /** Grants a catalog cosmetic without charging; intended for controlled staff commands. */
    default @NotNull CompletableFuture<Boolean> grant(@NotNull UUID player, @NotNull String cosmeticId) {
        return CompletableFuture.completedFuture(false);
    }

    // Shop
    @NotNull Showcase showcase(@NotNull Instant now);

    // Presets
    @NotNull List<PresetView> presets(@NotNull Player player);

    @NotNull CompletableFuture<PurchaseResult> unlockPreset(@NotNull Player player, int slot);

    /** Saves what the player wears now in the slot (replacing it). */
    @NotNull CompletableFuture<Boolean> savePreset(@NotNull Player player, int slot);

    /** Applies the saved cosmetics the player still owns and may use; returns how many were equipped. */
    @NotNull CompletableFuture<Integer> applyPreset(@NotNull Player player, int slot);

    // Preview
    /** Starts the in-world NPC preview (physical) or sends the formatted chat sample (chat categories). */
    boolean preview(@NotNull Player player, @NotNull String cosmeticId);

    /** As {@link #preview(Player, String)}; {@code onFinish} runs once when the preview ends normally (click or timeout), never on a silent end. */
    default boolean preview(@NotNull Player player, @NotNull String cosmeticId, @Nullable Runnable onFinish) {
        return preview(player, cosmeticId);
    }

    /**
     * The formatted example of a chat cosmetic as the player would see it (chat color, join/quit message, Ultra tag
     * color), for the right panel of the GUI. Empty for physical cosmetics and when the backend has none.
     */
    default @NotNull Optional<Component> chatSample(@NotNull Player player, @NotNull String cosmeticId) {
        return Optional.empty();
    }

    /** The shared admin of the rotating Vitrine ({@code /cosmeticos admin}); null when the backend has none. */
    default @org.jetbrains.annotations.Nullable ShowcaseAdminService showcaseAdmin() {
        return null;
    }

    final class Holder {
        static volatile CosmeticsService instance;

        private Holder() {}

        public static void set(CosmeticsService service) {
            instance = service;
        }
    }
}
