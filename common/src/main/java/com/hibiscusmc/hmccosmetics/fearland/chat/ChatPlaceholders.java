package com.hibiscusmc.hmccosmetics.fearland.chat;

import com.hibiscusmc.hmccosmetics.HMCCosmeticsPlugin;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * PlaceholderAPI expansion {@code fearlandcosmetics} for the chat format (fearland-chat):
 * <ul>
 *   <li>{@code %fearlandcosmetics_chat_color%}: the opening MiniMessage tag of the equipped "Cor do chat" (key
 *       {@code color} of the cosmetic, e.g. {@code <#71C7FF>} or {@code <gradient:#a:#b>}), or empty.</li>
 *   <li>{@code %fearlandcosmetics_ultra_color%}: the same for the equipped "Cor da tag Ultra", only while the player is
 *       Ultra ({@code ultra-permission}); empty otherwise (the cosmetic stays equipped and stored).</li>
 * </ul>
 * Empty also when the category is off on this server. Placeholders may be asked from the async chat thread: this only reads.
 */
public final class ChatPlaceholders extends PlaceholderExpansion {

    @Override
    public @NotNull String getIdentifier() {
        return "fearlandcosmetics";
    }

    @Override
    public @NotNull String getAuthor() {
        return "FearLand";
    }

    @Override
    @SuppressWarnings("deprecation")
    public @NotNull String getVersion() {
        return HMCCosmeticsPlugin.getInstance().getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offline, @NotNull String params) {
        if (!(offline instanceof Player player) || !player.isOnline()) return "";
        try {
            FearlandSettings settings = FearlandSettings.get();
            boolean chat = settings.enabled(Category.CORES_CHAT);
            boolean tag = settings.enabled(Category.TAG_ULTRA);
            return resolve(params,
                chat ? colorOf(player, CosmeticSlot.CHAT_COLOR) : null,
                tag ? colorOf(player, CosmeticSlot.ULTRA_TAG) : null,
                tag && player.hasPermission(settings.ultraPermission()));
        } catch (RuntimeException e) {
            return ""; // a chat message must never fail because of a cosmetic
        }
    }

    /** The placeholder value; separate from the Bukkit lookups so it is testable. */
    public static @NotNull String resolve(@NotNull String params, @Nullable String chatColor, @Nullable String ultraColor, boolean ultra) {
        return switch (params.toLowerCase(java.util.Locale.ROOT)) {
            case "chat_color" -> ChatTags.open(chatColor);
            case "ultra_color" -> ultra ? ChatTags.open(ultraColor) : "";
            default -> "";
        };
    }

    private static @Nullable String colorOf(Player player, CosmeticSlot slot) {
        CosmeticUser user = CosmeticUsers.getUser(player.getUniqueId());
        if (user == null) return null;
        Cosmetic cosmetic = user.getCosmetic(slot);
        return cosmetic instanceof FearlandCosmetic fearland ? fearland.node("color").getString() : null;
    }
}
