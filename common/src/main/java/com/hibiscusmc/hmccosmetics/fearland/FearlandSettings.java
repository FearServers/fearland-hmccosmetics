package com.hibiscusmc.hmccosmetics.fearland;

import me.lojosho.shaded.configurate.ConfigurationNode;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.Map;

/**
 * {@code plugins/HMCCosmetics/fearland.yml}: what this server allows. The catalog (cosmetics/*.yml) is the same
 * on every server, so equipped cosmetics survive a server switch; this file only turns behaviour on or off here.
 * A disabled category stays visible in the dialog as unavailable and its engine does nothing on this server.
 */
public final class FearlandSettings {

    private static volatile FearlandSettings current = new FearlandSettings(ConfigurationNodeHolder.empty());

    private final ConfigurationNode root;
    private final Map<Category, Boolean> categories = new EnumMap<>(Category.class);

    private FearlandSettings(@NotNull ConfigurationNode root) {
        this.root = root;
        for (Category category : Category.values()) {
            categories.put(category, root.node("categories", category.id()).getBoolean(true));
        }
    }

    public static @NotNull FearlandSettings get() {
        return current;
    }

    /** Copies the default file on first start and (re)reads it. */
    static void load(@NotNull File dataFolder, @NotNull InputStream defaults) throws IOException {
        File file = new File(dataFolder, "fearland.yml");
        if (!file.exists()) {
            Files.createDirectories(dataFolder.toPath());
            Files.copy(defaults, file.toPath());
        }
        current = new FearlandSettings(YamlConfigurationLoader.builder().path(file.toPath()).build().load());
    }

    public boolean enabled(@NotNull Category category) {
        return categories.getOrDefault(category, true);
    }

    /** The section of one feature, e.g. {@code section("sprays")}; virtual (all defaults) when absent. */
    public @NotNull ConfigurationNode section(@NotNull String name) {
        return root.node(name);
    }

    private static final class ConfigurationNodeHolder {
        static ConfigurationNode empty() {
            return YamlConfigurationLoader.builder().build().createNode();
        }
    }
}
