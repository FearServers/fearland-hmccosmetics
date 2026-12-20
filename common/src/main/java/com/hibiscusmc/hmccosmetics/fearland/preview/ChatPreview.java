package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.chat.ChatTags;
import com.hibiscusmc.hmccosmetics.fearland.chat.UltraTags;
import com.hibiscusmc.hmccosmetics.fearland.message.JoinMessageFeature;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Group;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The preview of the chat categories: no NPC, the player gets the formatted sample in their own chat (only them).
 * Cor do chat: {@code Nome: Olá, FearLand!} in the color; entrada/saída: the message with their name; Cor da tag Ultra: the
 * real tag glyph of the pack before their name. Texts can be overridden under {@code fearland.yml > preview.messages} (MiniMessage).
 */
public final class ChatPreview {

    private static final String SAMPLE = "Olá, FearLand!";

    private ChatPreview() {
    }

    /** False for the categories shown on a character (the NPC preview); true for the chat categories. */
    static boolean physical(@NotNull CosmeticSlot slot) {
        Category category = Category.of(slot);
        return category == null || category.group() != Group.CHAT;
    }

    static void send(@NotNull Player player, @NotNull Cosmetic cosmetic) {
        Category category = Category.of(cosmetic.getSlot());
        if (category == null) return;
        String intro = FearlandSettings.get().section("preview").node("messages", "chat-intro")
            .getString("<#848c94>Assim fica no chat (só tu vês):");
        player.sendMessage(MiniMessage.miniMessage().deserialize(intro));
        player.sendMessage(sample(player, category, cosmetic));
    }

    public static @NotNull Component sample(@NotNull Player player, @NotNull Category category, @NotNull Cosmetic cosmetic) {
        String key = switch (category) {
            case ENTRADA, SAIDA -> "message";
            case TAG_ULTRA -> cosmetic instanceof FearlandCosmetic fc && fc.node("rank").getString() != null ? "rank" : "tag";
            default -> "color";
        };
        String raw = cosmetic instanceof FearlandCosmetic fc ? fc.node(key).getString() : null;
        MiniMessage mm = MiniMessage.miniMessage();
        return switch (category) {
            case ENTRADA, SAIDA -> raw == null || raw.isBlank() ? Component.empty() : JoinMessageFeature.render(player, raw);
            case CORES_CHAT -> mm.deserialize("<white><name><#848c94>: </#848c94>" + ChatTags.open(raw) + "<text>",
                Placeholder.unparsed("name", player.getName()), Placeholder.unparsed("text", SAMPLE));
            case TAG_ULTRA -> {
                com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.Rank rank = com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.rank(raw);
                String effect = cosmetic instanceof FearlandCosmetic fc
                    ? com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.effect(fc.node("tint").getString()) : null;
                if (rank != null && com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.suffix(effect) != null) {
                    yield mm.deserialize("<white><font:minecraft:default>" + com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.render("", rank, effect)
                        + "</font> " + com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.suffix(effect) + "<name>",
                        Placeholder.unparsed("name", player.getName()));
                }
                String glyph = UltraTags.glyph(raw);
                char shown = glyph == null ? UltraTags.DEFAULT : glyph.charAt(0);
                yield mm.deserialize("<white><font:minecraft:default>" + shown + "</font></white> " + UltraTags.suffix(shown) + "<name>",
                    Placeholder.unparsed("name", player.getName()));
            }
            default -> Component.empty();
        };
    }
}
