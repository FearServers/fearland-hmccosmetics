package com.hibiscusmc.hmccosmetics.fearland.chat;

import br.fearland.core.Services;
import br.fearland.core.player.PlayerIdentityService;
import com.hibiscusmc.hmccosmetics.HMCCosmeticsPlugin;
import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code %fearlandcosmetics_identity%}, {@code _prefix%} and {@code _suffix%}: the player's identity as the rank gives it.
 * The cosmetics have no chat tags any more (tags live in /tag); these stay only while fearland-clan and fearland-lobby
 * still ask for {@code identity}. shortcut: delete this class when both use {@code %rank_identity%}.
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
        String key = params.toLowerCase(java.util.Locale.ROOT);
        String fallback = switch (key) {
            case "identity" -> "%rank_identity%";
            case "prefix" -> "%luckperms_prefix%";
            case "suffix" -> "%luckperms_suffix%";
            default -> null;
        };
        if (fallback == null) return "";
        String value = Services.find(PlayerIdentityService.class)
                .map(service -> service.current(player.getUniqueId(), player.getName()).placeholder(key))
                .orElseGet(() -> PlaceholderAPI.setPlaceholders(player, fallback));
        // the suffix is the coloured name: name tags and TAB show it as it is
        return key.equals("suffix") ? value.replace("%player_name%", player.getName()) : value;
    }
}
