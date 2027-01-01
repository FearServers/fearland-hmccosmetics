package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The one place that decides whether a player's equipped FearLand cosmetic may act right now. */
public final class PlayerGate {

    private PlayerGate() {
    }

    /**
     * The cosmetic in {@code slot} when its category is enabled on this server and the player is visible: not
     * hidden by HMCC (vanish, world, gamemode), not invisible and not a spectator. Null otherwise.
     */
    public static @Nullable FearlandCosmetic worn(@NotNull Player player, @NotNull CosmeticSlot slot) {
        Category category = Category.of(slot);
        if (category == null || !FearlandSettings.get().enabled(category)) return null;
        CosmeticUser user = CosmeticUsers.getUser(player);
        if (user == null || user.isHidden() || com.hibiscusmc.hmccosmetics.fearland.situation.Situations.hides(player.getUniqueId(), slot)) return null;
        return visible(player) ? cosmetic(user, slot) : null;
    }

    /** Like {@link #worn} for an already resolved user (the aura loop). */
    public static @Nullable FearlandCosmetic worn(@NotNull CosmeticUser user, @NotNull Player player, @NotNull CosmeticSlot slot) {
        if (user.isHidden() || !visible(player) || com.hibiscusmc.hmccosmetics.fearland.situation.Situations.hides(player.getUniqueId(), slot)) return null;
        return cosmetic(user, slot);
    }

    /** For announcements: only vanish and spectator suppress them (the world/gamemode hides do not). */
    public static @Nullable FearlandCosmetic wornForAnnouncement(@NotNull CosmeticUser user, @NotNull Player player, @NotNull CosmeticSlot slot) {
        Category category = Category.of(slot);
        if (category == null || !FearlandSettings.get().enabled(category)) return null;
        if (user.isHidden(CosmeticUser.HiddenReason.VANISH) || player.getGameMode() == GameMode.SPECTATOR) return null;
        return cosmetic(user, slot);
    }

    /**
     * For kill/death effects, which play at a location rather than on the player: only vanish suppresses them. The
     * victim is often already dead, a spectator or in a world where HMCC hides worn cosmetics (duel arenas); those
     * must not cancel the effect.
     */
    public static @Nullable FearlandCosmetic wornForCombat(@NotNull Player player, @NotNull CosmeticSlot slot) {
        Category category = Category.of(slot);
        if (category == null || !FearlandSettings.get().enabled(category)) return null;
        CosmeticUser user = CosmeticUsers.getUser(player);
        if (user == null || user.isHidden(CosmeticUser.HiddenReason.VANISH)
            || com.hibiscusmc.hmccosmetics.fearland.situation.Situations.hides(player.getUniqueId(), slot)) return null;
        return cosmetic(user, slot);
    }

    private static boolean visible(Player player) {
        return player.getGameMode() != GameMode.SPECTATOR && !player.isInvisible();
    }

    private static @Nullable FearlandCosmetic cosmetic(CosmeticUser user, CosmeticSlot slot) {
        Cosmetic cosmetic = user.getCosmetic(slot);
        return cosmetic instanceof FearlandCosmetic fearland ? fearland : null;
    }
}
