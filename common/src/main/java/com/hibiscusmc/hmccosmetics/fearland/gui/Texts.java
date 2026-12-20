package com.hibiscusmc.hmccosmetics.fearland.gui;

import me.lojosho.shaded.configurate.ConfigurationNode;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;

/** The texts of the dialog, read once from {@code fearland/texts.yml} in the jar; the code only asks for a key. */
public final class Texts {

    private static final Map<String, String> VALUES = load();

    private Texts() {}

    /** The text of {@code key} with {@code {0}}, {@code {1}}... replaced; an unknown key shows as itself so it is seen. */
    public static @NotNull String t(@NotNull String key, Object... args) {
        String value = VALUES.get(key);
        if (value == null) return key;
        for (int i = 0; i < args.length; i++) value = value.replace("{" + i + "}", String.valueOf(args[i]));
        return value;
    }

    static boolean has(@NotNull String key) {
        return VALUES.containsKey(key);
    }

    static @NotNull Map<String, String> all() {
        return VALUES;
    }

    private static Map<String, String> load() {
        try (InputStream in = Texts.class.getResourceAsStream("/fearland/texts.yml")) {
            if (in == null) throw new IllegalStateException("fearland/texts.yml is missing from the jar");
            ConfigurationNode root = YamlConfigurationLoader.builder()
                    .source(() -> new java.io.BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))).build().load();
            Map<String, String> out = new TreeMap<>();
            flatten("", root, out);
            return Map.copyOf(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void flatten(String prefix, ConfigurationNode node, Map<String, String> out) {
        if (node.isMap()) {
            for (Map.Entry<Object, ? extends ConfigurationNode> e : node.childrenMap().entrySet()) {
                flatten(prefix.isEmpty() ? e.getKey().toString() : prefix + "." + e.getKey(), e.getValue(), out);
            }
        } else if (node.getString() != null) {
            out.put(prefix, node.getString());
        }
    }
}
