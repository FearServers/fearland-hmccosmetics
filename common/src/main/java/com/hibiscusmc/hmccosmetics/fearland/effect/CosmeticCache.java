package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Parsed form of a cosmetic's node, built once and kept by cosmetic id until {@link #clear()} (on reload). */
public final class CosmeticCache<T> {

    private final Map<String, T> values = new ConcurrentHashMap<>();
    private final Function<FearlandCosmetic, T> parser;

    public CosmeticCache(@NotNull Function<FearlandCosmetic, T> parser) {
        this.parser = parser;
    }

    public @NotNull T get(@NotNull FearlandCosmetic cosmetic) {
        return values.computeIfAbsent(cosmetic.getId(), id -> parser.apply(cosmetic));
    }

    public void clear() {
        values.clear();
    }
}
