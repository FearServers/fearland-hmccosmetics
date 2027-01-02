package com.hibiscusmc.hmccosmetics.fearland;

import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import me.lojosho.shaded.configurate.ConfigurationNode;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * {@code plugins/HMCCosmetics/fearland.yml}: what this server allows. The catalog (cosmetics/*.yml) is the same
 * on every server, so equipped cosmetics survive a server switch; this file only turns behaviour on or off here.
 * A disabled category stays visible in the GUI as unavailable and its engine does nothing on this server.
 */
public final class FearlandSettings {

    public static final String DEFAULT_CURRENCY = "cash";
    public static final String DEFAULT_ULTRA_PERMISSION = "group.ultra";

    private static volatile FearlandSettings current = new FearlandSettings(ConfigurationNodeHolder.empty());

    private final ConfigurationNode root;
    private final Map<Category, Boolean> categories = new EnumMap<>(Category.class);

    private FearlandSettings(@NotNull ConfigurationNode root) {
        this.root = root;
        for (Category category : Category.values()) {
            categories.put(category, root.node("categories", category.settingsKey()).getBoolean(true));
        }
    }

    public static @NotNull FearlandSettings get() {
        return current;
    }

    /** Settings read from an already parsed tree (tests). */
    public static @NotNull FearlandSettings of(@NotNull ConfigurationNode root) {
        return new FearlandSettings(root);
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

    /** {@code girar}: the big piece of /cosmeticos turns. Off until seen turning in staging; off shows the sample. */
    public boolean girar() {
        return root.node("girar").getBoolean(false);
    }

    public boolean enabled(@NotNull Category category) {
        return categories.getOrDefault(category, true);
    }

    /** The section of one feature, e.g. {@code section("combat")}; virtual (all defaults) when absent. */
    public @NotNull ConfigurationNode section(@NotNull String name) {
        return root.node(name);
    }

    /**
     * The currency purchases are charged in ({@code economy.currency}). Default {@code cash}: ownership is network-wide,
     * and {@code coins} is SCOPED (a separate balance per server), so a cosmetic bought on one server would be paid with
     * a balance the player cannot see or spend on the others.
     */
    public @NotNull String currency() {
        String value = root.node("economy", "currency").getString(DEFAULT_CURRENCY);
        return value == null || value.isBlank() ? DEFAULT_CURRENCY : value.trim();
    }

    /**
     * The collections the menu shows, id to display name, in the order of the file: the ones written as
     * {@code horn: { name: "Horn", menu: true }}. A hidden one ({@code menu: false}, or the old {@code horn: "Horn"})
     * is not named anywhere; its cosmetics stay owned and wearable.
     */
    public @NotNull Map<String, String> collections() {
        Map<String, String> out = new LinkedHashMap<>();
        root.node("collections").childrenMap().forEach((key, value) -> {
            String id = String.valueOf(key).toLowerCase(Locale.ROOT);
            if (value.node("menu").getBoolean(false)) out.put(id, value.node("name").getString(id));
        });
        return out;
    }

    /**
     * The rank ladders of the tag variants ({@code tag-ladders}: lists of rank ids, highest first), or
     * {@link com.hibiscusmc.hmccosmetics.fearland.chat.RankTags#DEFAULT_LADDERS} when unset.
     */
    public @NotNull java.util.List<java.util.List<String>> tagLadders() {
        ConfigurationNode node = root.node("tag-ladders");
        if (node.virtual() || !node.isList()) return com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.DEFAULT_LADDERS;
        java.util.List<java.util.List<String>> out = new java.util.ArrayList<>();
        for (ConfigurationNode ladder : node.childrenList()) {
            java.util.List<String> ids = new java.util.ArrayList<>();
            for (ConfigurationNode id : ladder.childrenList()) {
                String value = id.getString();
                if (value != null && !value.isBlank()) ids.add(value.trim().toLowerCase(Locale.ROOT));
            }
            if (!ids.isEmpty()) out.add(java.util.List.copyOf(ids));
        }
        return out.isEmpty() ? com.hibiscusmc.hmccosmetics.fearland.chat.RankTags.DEFAULT_LADDERS : java.util.List.copyOf(out);
    }

    /** The permission node of VIP Ultra ({@code ultra-permission}). */
    public @NotNull String ultraPermission() {
        String value = root.node("ultra-permission").getString(DEFAULT_ULTRA_PERMISSION);
        return value == null || value.isBlank() ? DEFAULT_ULTRA_PERMISSION : value.trim();
    }

    /**
     * Price of preset slot {@code slot} (3 or 4); 0 for the free slots; -1 when {@code presets.price.<slot>} is unset or
     * not a non-negative number: the slot is then not for sale (never free by omission). An explicit 0 is a free unlock.
     */
    /** {@code capsules:} extra id -> how long one capsule lasts ({@code 10h}); a bad value leaves the extra out. */
    public @NotNull java.util.Map<String, java.time.Duration> capsules() {
        java.util.Map<String, java.time.Duration> out = new java.util.LinkedHashMap<>();
        root.node("capsules").childrenMap().forEach((key, value) -> {
            try {
                java.time.Duration each = com.hibiscusmc.hmccosmetics.fearland.service.Durations.parse(value.getString(""));
                if (each.toSeconds() > 0) out.put(String.valueOf(key), each);
            } catch (RuntimeException ignored) {
                // not a duration
            }
        });
        return out;
    }

    public long presetPrice(int slot) {
        if (slot <= 2) return 0;
        ConfigurationNode price = root.node("presets", "price", String.valueOf(slot));
        if (price.virtual()) price = root.node("presets", "price", slot); // YAML may read an unquoted 3: as an integer key
        if (price.virtual()) return -1;
        long value = price.getLong(-1);
        return Math.max(-1, value);
    }

    private static final class ConfigurationNodeHolder {
        static ConfigurationNode empty() {
            return YamlConfigurationLoader.builder().build().createNode();
        }
    }
}
