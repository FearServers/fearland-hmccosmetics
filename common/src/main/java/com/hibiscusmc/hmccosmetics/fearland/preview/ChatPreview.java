package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.message.JoinMessageFeature;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Group;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The preview of the join and quit messages: no NPC, the player gets the message with their name in their own chat (only
 * them). The intro can be overridden under {@code fearland.yml > preview.messages} (MiniMessage).
 */
public final class ChatPreview {

    private ChatPreview() {
    }

    /** False for the categories shown on a character (the NPC preview); true for the messages. */
    static boolean physical(@NotNull CosmeticSlot slot) {
        Category category = Category.of(slot);
        return category == null || category.group() != Group.CHAT;
    }

    static void send(@NotNull Player player, @NotNull Cosmetic cosmetic) {
        String intro = FearlandSettings.get().section("preview").node("messages", "chat-intro")
            .getString("<#848c94>Assim fica no chat (só tu vês):");
        player.sendMessage(MiniMessage.miniMessage().deserialize(intro));
        String raw = cosmetic instanceof FearlandCosmetic fc ? fc.node("message").getString() : null;
        if (raw != null && !raw.isBlank()) player.sendMessage(JoinMessageFeature.render(player, raw));
    }
}
