package com.hibiscusmc.hmccosmetics.fearland.preview;

import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Players watching a preview: their own worn effects (aura, balloon leash) are not drawn for them meanwhile, so
 * nothing covers the character. What the others see does not change.
 */
public final class PreviewConceal {

    private static final Set<UUID> OWNERS = ConcurrentHashMap.newKeySet();

    private PreviewConceal() {
    }

    static void add(@NotNull UUID owner) {
        OWNERS.add(owner);
    }

    static void remove(@NotNull UUID owner) {
        OWNERS.remove(owner);
    }

    public static boolean active(@NotNull UUID owner) {
        return OWNERS.contains(owner);
    }
}
