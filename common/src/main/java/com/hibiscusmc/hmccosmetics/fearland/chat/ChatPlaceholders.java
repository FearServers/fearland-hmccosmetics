package com.hibiscusmc.hmccosmetics.fearland.chat;

import com.hibiscusmc.hmccosmetics.HMCCosmeticsPlugin;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import me.clip.placeholderapi.PlaceholderAPI;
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
 *   <li>{@code %fearlandcosmetics_identity%} and {@code %fearlandcosmetics_prefix%}: {@code %rank_identity%} and
 *       {@code %luckperms_prefix%} with the Ultra tag swapped for the equipped "Cor da tag Ultra", only while the player
 *       is Ultra ({@code ultra-permission}); otherwise unchanged (the cosmetic stays equipped and stored). Chat, TAB and
 *       name tags use these, so the choice never hides the rank of someone without an Ultra tag in it. A rank tag variant
 *       ({@code rank} + {@code effect}, see {@link RankTags}) replaces the rank tag with the base glyph of that rank in
 *       the effect color, while the player holds that rank or one above it in its ladder.</li>
 * </ul>
 * A category that is off on this server changes nothing. Placeholders may be asked from the async chat thread: this only reads.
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
        String name = params.toLowerCase(java.util.Locale.ROOT);
        String source = switch (name) {
            case "identity" -> "%rank_identity%";
            case "prefix" -> "%luckperms_prefix%";
            default -> null;
        };
        // outside the try: a cosmetic failure must not take the rank out of the chat
        String base = source == null ? "" : PlaceholderAPI.setPlaceholders(player, source);
        try {
            FearlandSettings settings = FearlandSettings.get();
            if (source != null) {
                if (!settings.enabled(Category.TAG_ULTRA)) return base;
                RankTags.Rank rank = RankTags.rank(nodeOf(player, CosmeticSlot.ULTRA_TAG, "rank"));
                if (rank != null) {
                    // a rank tag variant: only while the player still holds that rank or one above it
                    String effect = RankTags.effect(nodeOf(player, CosmeticSlot.ULTRA_TAG, "effect"));
                    boolean allowed = effect != null && RankTags.allowed(group -> player.hasPermission("group." + group),
                        settings.tagLadders()).contains(rank.id());
                    return allowed ? RankTags.render(base, rank, effect) : base;
                }
                boolean on = player.hasPermission(settings.ultraPermission());
                return UltraTags.swap(base, on ? UltraTags.glyph(nodeOf(player, CosmeticSlot.ULTRA_TAG, "tag")) : null);
            }
            return resolve(params, settings.enabled(Category.CORES_CHAT) ? nodeOf(player, CosmeticSlot.CHAT_COLOR, "color") : null);
        } catch (RuntimeException e) {
            return base; // a chat message must never fail because of a cosmetic
        }
    }

    /** The {@code chat_color} value; separate from the Bukkit lookups so it is testable. */
    public static @NotNull String resolve(@NotNull String params, @Nullable String chatColor) {
        return params.equalsIgnoreCase("chat_color") ? ChatTags.open(chatColor) : "";
    }

    private static @Nullable String nodeOf(Player player, CosmeticSlot slot, String key) {
        CosmeticUser user = CosmeticUsers.getUser(player.getUniqueId());
        if (user == null) return null;
        Cosmetic cosmetic = user.getCosmetic(slot);
        return cosmetic instanceof FearlandCosmetic fearland ? fearland.node(key).getString() : null;
    }
}
