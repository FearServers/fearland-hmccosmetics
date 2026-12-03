package com.hibiscusmc.hmccosmetics.fearland.entity;

import me.lojosho.shaded.configurate.ConfigurationNode;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;

/** An allowlist (empty = all worlds) plus a blocklist of world names. */
public record WorldFilter(@NotNull Set<String> allowed, @NotNull Set<String> blocked) {

    public static final WorldFilter ALL = new WorldFilter(Set.of(), Set.of());

    public static @NotNull WorldFilter parse(@NotNull ConfigurationNode section, @NotNull String allowKey, @NotNull String blockKey) {
        return new WorldFilter(names(section.node(allowKey)), names(section.node(blockKey)));
    }

    private static Set<String> names(ConfigurationNode node) {
        List<String> list = node.childrenList().stream().map(ConfigurationNode::getString).filter(s -> s != null && !s.isBlank()).toList();
        return Set.copyOf(list);
    }

    public boolean allows(@NotNull String world) {
        if (blocked.contains(world)) return false;
        return allowed.isEmpty() || allowed.contains(world);
    }
}
