package com.hibiscusmc.hmccosmetics.fearland.entity;

import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetics;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Lookups of FearLand cosmetics for a player. */
public final class Equipped {

    private Equipped() {
    }

    /** The FearLand cosmetic in {@code slot}, when equipped, allowed here and not hidden. */
    public static @Nullable FearlandCosmetic active(@NotNull Player player, @NotNull CosmeticSlot slot) {
        CosmeticUser user = CosmeticUsers.getUser(player);
        if (user == null || user.isHidden()) return null;
        return equipped(user, slot);
    }

    /** Like {@link #active} but hidden cosmetics still count (used to decide what must be removed). */
    public static @Nullable FearlandCosmetic equipped(@NotNull CosmeticUser user, @NotNull CosmeticSlot slot) {
        if (!(user.getCosmetic(slot) instanceof FearlandCosmetic cosmetic)) return null;
        return FearlandSettings.get().enabled(cosmetic.category()) ? cosmetic : null;
    }

    /** Catalog lookup of a FearLand cosmetic of {@code slot} by id. */
    public static @Nullable FearlandCosmetic byId(@NotNull String id, @NotNull CosmeticSlot slot) {
        Cosmetic cosmetic = Cosmetics.getCosmetic(id);
        return cosmetic instanceof FearlandCosmetic fearland && fearland.getSlot() == slot ? fearland : null;
    }

    /** Ids of the cosmetics of {@code slot} the player may use (for tab completion). */
    public static @NotNull List<String> owned(@NotNull Player player, @NotNull CosmeticSlot slot) {
        CosmeticUser user = CosmeticUsers.getUser(player);
        if (user == null) return List.of();
        return Cosmetics.values().stream()
            .filter(c -> c instanceof FearlandCosmetic && c.getSlot() == slot && user.canEquipCosmetic(c, true))
            .map(Cosmetic::getId).sorted().toList();
    }

    /** Resolves a command argument: the full cosmetic id, or the short name without {@code prefix} (e.g. {@code acenar} for {@code emote_acenar}). */
    public static @Nullable FearlandCosmetic resolve(@NotNull String argument, @NotNull CosmeticSlot slot, @NotNull String prefix) {
        FearlandCosmetic exact = byId(argument, slot);
        return exact != null ? exact : byId(prefix + argument, slot);
    }

    /** Short names ({@code prefix} removed) of the owned cosmetics of {@code slot}, for tab completion. */
    public static @NotNull List<String> ownedShort(@NotNull Player player, @NotNull CosmeticSlot slot, @NotNull String prefix) {
        return owned(player, slot).stream().map(id -> id.startsWith(prefix) ? id.substring(prefix.length()) : id).toList();
    }

    public static boolean canUse(@NotNull Player player, @NotNull Cosmetic cosmetic) {
        CosmeticUser user = CosmeticUsers.getUser(player);
        return user != null && user.canEquipCosmetic(cosmetic, true);
    }
}
