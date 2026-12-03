package com.hibiscusmc.hmccosmetics.fearland.entity;

import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Short player notices of the entity cosmetics. Always the action bar (no chat spam); the text can be overridden
 * in {@code fearland.yml > messages.<key>} (MiniMessage, {@code <value>} placeholder).
 */
public final class FearlandMessages {

    private static final Map<String, String> DEFAULTS = Map.ofEntries(
        Map.entry("emote-unknown", "<red>Emote desconhecido."),
        Map.entry("emote-denied", "<red>Não tens este emote."),
        Map.entry("emote-disabled", "<red>Os emotes estão desativados aqui."),
        Map.entry("emote-busy", "<red>Não podes fazer um emote agora."),
        Map.entry("emote-stopped", "<gray>Emote terminado."),
        Map.entry("mount-none", "<red>Equipa uma montaria em /cosmeticos."),
        Map.entry("mount-denied", "<red>Não tens esta montaria."),
        Map.entry("mount-disabled", "<red>As montarias estão desativadas aqui."),
        Map.entry("mount-world", "<red>Não podes usar montarias neste mundo."),
        Map.entry("mount-busy", "<red>Não podes invocar a montaria agora."),
        Map.entry("mount-refused", "<red>Não podes usar a montaria agora."),
        Map.entry("mount-hidden", "<red>Os teus cosméticos estão ocultos."),
        Map.entry("mount-unavailable", "<red>Esta montaria não está disponível neste servidor."),
        Map.entry("spray-none", "<red>Equipa um spray em /cosmeticos."),
        Map.entry("spray-disabled", "<red>Os sprays estão desativados aqui."),
        Map.entry("spray-world", "<red>Não podes usar sprays neste mundo."),
        Map.entry("spray-target", "<red>Olha para uma parede ou chão sólido (até <value> blocos)."),
        Map.entry("spray-cooldown", "<red>Aguarda <value>s para usar outro spray."),
        Map.entry("spray-crowded", "<red>Já há demasiados sprays. Tenta mais tarde."),
        Map.entry("spray-close", "<red>Já há um spray aqui perto."),
        Map.entry("emoji-disabled", "<red>Os emojis estão desativados aqui."),
        Map.entry("emoji-denied", "<red>Não tens este emoji."),
        Map.entry("emoji-cooldown", "<red>Aguarda <value>s para outro emoji."),
        Map.entry("emoji-unknown", "<red>Emoji desconhecido.")
    );

    private FearlandMessages() {
    }

    public static @NotNull String raw(@NotNull String key) {
        String configured = FearlandSettings.get().section("messages").node(key).getString();
        return configured != null ? configured : DEFAULTS.getOrDefault(key, key);
    }

    public static void notice(@NotNull Player player, @NotNull String key) {
        notice(player, key, "");
    }

    public static void notice(@NotNull Player player, @NotNull String key, @NotNull Object value) {
        player.sendActionBar(MiniMessage.miniMessage().deserialize(raw(key), Placeholder.unparsed("value", String.valueOf(value))));
    }
}
