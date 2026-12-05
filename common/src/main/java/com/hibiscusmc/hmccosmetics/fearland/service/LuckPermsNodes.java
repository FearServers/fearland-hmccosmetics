package com.hibiscusmc.hmccosmetics.fearland.service;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** The exact permission nodes of a player in LuckPerms, own and inherited from groups (wildcards are never expanded). Only load this class when the LuckPerms plugin is enabled. */
final class LuckPermsNodes {

    private LuckPermsNodes() {
    }

    /** The granted, permanent (value true, no expiry) keys of the player and of the groups it inherits, or null when LuckPerms cannot answer. */
    static @Nullable Set<String> explicit(@NotNull UUID uuid) {
        try {
            LuckPerms api = LuckPermsProvider.get();
            User user = api.getUserManager().getUser(uuid);
            if (user == null) return null;
            Set<String> keys = new HashSet<>();
            for (Node node : user.resolveInheritedNodes(user.getQueryOptions())) {
                if (node.getValue() && !node.hasExpiry()) keys.add(node.getKey());
            }
            return keys;
        } catch (IllegalStateException | NoClassDefFoundError e) {
            return null;
        }
    }
}
