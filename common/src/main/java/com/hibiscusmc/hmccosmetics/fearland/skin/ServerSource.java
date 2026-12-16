package com.hibiscusmc.hmccosmetics.fearland.skin;

import br.fearland.paper.dialog.PlayerSkins;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.hibiscusmc.hmccosmetics.fearland.store.CosmeticStore.SavedPlayer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.profile.PlayerTextures;
import org.jetbrains.annotations.NotNull;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** {@link NetworkSkins.Source} on Paper, Mojang's API and the game's texture server. */
final class ServerSource implements NetworkSkins.Source {

    private static final int MAX_BYTES = 64 * 1024;
    private static final Pattern ID = Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-fA-F]{32})\"");

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final Function<UUID, Optional<SavedPlayer>> saved;

    ServerSource(@NotNull Function<UUID, Optional<SavedPlayer>> saved) {
        this.saved = saved;
    }

    /** The texture a profile carries, when it carries one. */
    static @NotNull Optional<NetworkSkins.Texture> texture(@NotNull PlayerTextures textures) {
        URL url = textures.getSkin();
        if (url == null) return Optional.empty();
        return Optional.of(new NetworkSkins.Texture(url.toString(), textures.getSkinModel() == PlayerTextures.SkinModel.SLIM));
    }

    @Override
    public @NotNull Optional<NetworkSkins.Texture> online(@NotNull UUID player) {
        Player online = Bukkit.getPlayer(player);
        return online == null ? Optional.empty() : texture(online.getPlayerProfile().getTextures());
    }

    @Override
    public @NotNull Optional<SavedPlayer> saved(@NotNull UUID player) {
        return saved.apply(player);
    }

    @Override
    public @NotNull Optional<NetworkSkins.Texture> mojang(@NotNull UUID account) {
        PlayerProfile profile = Bukkit.createProfile(account);
        // update() and complete(true) follow proxies.velocity.online-mode (false here) and would never ask Mojang
        profile.complete(true, true);
        return texture(profile.getTextures());
    }

    @Override
    public @NotNull Optional<UUID> account(@NotNull String name) {
        try {
            HttpResponse<String> response = http.send(get(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name)),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 404 || response.statusCode() == 204) return Optional.empty();
            if (response.statusCode() != 200) throw new IllegalStateException("Mojang name lookup: HTTP " + response.statusCode());
            Matcher id = ID.matcher(response.body());
            if (!id.find()) return Optional.empty();
            String hex = id.group(1);
            return Optional.of(new UUID(Long.parseUnsignedLong(hex.substring(0, 16), 16), Long.parseUnsignedLong(hex.substring(16), 16)));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }

    @Override
    public PlayerSkins.@NotNull Skin download(@NotNull NetworkSkins.Texture texture) {
        URI url = URI.create(texture.url());
        // only the game's texture server, always over https (profiles carry http URLs)
        if (url.getHost() == null || !url.getHost().endsWith(".minecraft.net")) {
            throw new IllegalStateException("skin host " + url.getHost());
        }
        try {
            HttpResponse<InputStream> response = http.send(get(URI.create("https://" + url.getHost() + url.getRawPath())),
                    HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() != 200) throw new IllegalStateException("skin download: HTTP " + response.statusCode());
                byte[] bytes = body.readNBytes(MAX_BYTES + 1);
                if (bytes.length > MAX_BYTES) throw new IllegalStateException("skin over " + MAX_BYTES + " bytes");
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
                if (image == null) throw new IllegalStateException("unreadable skin");
                return PlayerSkins.Skin.of(image, texture.slim());
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }

    private static HttpRequest get(URI uri) {
        return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).GET().build();
    }
}
