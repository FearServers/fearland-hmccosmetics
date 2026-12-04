package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.Card;
import com.hibiscusmc.hmccosmetics.fearland.Category;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Objects;

/**
 * Texts of the /cosmeticos dialog, from {@code fearland/dialog.yml}. The copy bundled in the jar is the default of
 * every key; {@code plugins/HMCCosmetics/dialog.yml} only needs the keys it changes.
 */
public final class DialogConfig {

    private static final String RESOURCE = "/fearland/dialog.yml";

    private final YamlConfiguration yaml;

    private DialogConfig(YamlConfiguration yaml) {
        this.yaml = yaml;
    }

    public static @NotNull DialogConfig bundled() {
        return new DialogConfig(defaults());
    }

    /** Copies the default file to {@code file} when it does not exist, then reads it over the defaults. */
    public static @NotNull DialogConfig load(@NotNull File file) {
        if (!file.exists()) {
            try (InputStream in = DialogConfig.class.getResourceAsStream(RESOURCE)) {
                Files.createDirectories(file.getAbsoluteFile().toPath().getParent());
                Files.copy(Objects.requireNonNull(in, "fearland/dialog.yml missing from the jar"), file.toPath());
            } catch (IOException e) {
                throw new IllegalStateException("could not write " + file, e);
            }
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.setDefaults(defaults());
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException e) {
            throw new IllegalStateException("could not read " + file, e);
        }
        return new DialogConfig(yaml);
    }

    /**
     * The text at {@code path}: the installed file, else the jar's default, else {@code fallback}. ({@code getString(path, def)}
     * would skip the jar's defaults, so an older installed file showed raw slot names such as HELMET.)
     */
    private @NotNull String string(@NotNull String path, @NotNull String fallback) {
        String value = yaml.getString(path);
        return value != null ? value : fallback;
    }

    private static YamlConfiguration defaults() {
        try (InputStream in = Objects.requireNonNull(DialogConfig.class.getResourceAsStream(RESOURCE),
                "fearland/dialog.yml missing from the jar");
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(reader);
        } catch (IOException e) {
            throw new IllegalStateException("could not read fearland/dialog.yml", e);
        }
    }

    /** The text at {@code texts.<key>}, with {@code {name}} replaced by the pairs that follow. */
    public @NotNull String text(@NotNull String key, @NotNull String... pairs) {
        String value = yaml.getString("texts." + key);
        if (value == null) throw new IllegalArgumentException("no text \"" + key + "\" in fearland/dialog.yml");
        for (int i = 0; i + 1 < pairs.length; i += 2) value = value.replace("{" + pairs[i] + "}", pairs[i + 1]);
        return value;
    }

    public @NotNull String title(@NotNull Category category) {
        return string("categories." + category.id() + ".title", category.title());
    }

    public @NotNull String title(@NotNull Card card) {
        return string("cards." + card.id() + ".title", card.title());
    }

    /** What the card holds, a line or two under its title. */
    public @NotNull String description(@NotNull Card card) {
        return string("cards." + card.id() + ".description", "");
    }

    /** The sub-type a cosmetic of {@code slot} is listed as ("Chapéu"); the slot's own name when the config has none. */
    public @NotNull String slotLabel(@NotNull CosmeticSlot slot) {
        return string("slots." + slot.toString().toLowerCase(Locale.ROOT), slot.toString());
    }

    /**
     * What a locked cosmetic asks of the player, phrased for them: the text of the first word of
     * {@code requirements} that is a part of the permission node ("fearland.cosmetics.vip.x" has "vip").
     * {@code null} when the node says nothing the config knows.
     */
    public @Nullable String requirement(@Nullable String... nodes) {
        ConfigurationSection words = yaml.getConfigurationSection("requirements");
        if (words == null || nodes == null) return null;
        for (String word : words.getKeys(false)) {
            for (String node : nodes) {
                if (node == null) continue;
                for (String part : node.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
                    if (part.equals(word.toLowerCase(Locale.ROOT))) return words.getString(word);
                }
            }
        }
        return null;
    }
}
