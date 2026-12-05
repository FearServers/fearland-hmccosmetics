package com.hibiscusmc.hmccosmetics.fearland.service;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Which catalog cosmetics a player owned through the old permission nodes. Only nodes set explicitly on the player
 * count (exact keys, no wildcard): a resolved {@code hasPermission} would give everything to whoever has {@code *} or
 * {@code fearland.cosmetics.*}, for ever.
 */
public final class LegacyImport {

    /** A catalog cosmetic that used to need permission nodes (either may be null). */
    public record Requirement(@NotNull String id, @Nullable String categoryNode, @Nullable String node) {}

    private LegacyImport() {
    }

    public static @NotNull List<String> select(@NotNull Collection<Requirement> requirements, @NotNull Set<String> explicitNodes) {
        List<String> ids = new ArrayList<>();
        for (Requirement req : requirements) {
            boolean category = blank(req.categoryNode()) || explicitNodes.contains(req.categoryNode());
            boolean own = blank(req.node()) || explicitNodes.contains(req.node());
            if (category && own) ids.add(req.id());
        }
        return ids;
    }

    private static boolean blank(@Nullable String node) {
        return node == null || node.isBlank();
    }
}
