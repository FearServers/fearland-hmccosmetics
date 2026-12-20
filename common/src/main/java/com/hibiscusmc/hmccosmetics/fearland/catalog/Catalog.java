package com.hibiscusmc.hmccosmetics.fearland.catalog;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** An immutable snapshot of the catalog: entries by category in a stable order ({@code order}, then id). */
public final class Catalog {

    public static final Catalog EMPTY = new Catalog(List.of());

    /** One cosmetic with its sort key. */
    public record Sorted(@NotNull CatalogEntry entry, int order) {}

    private final Map<String, CatalogEntry> byId = new LinkedHashMap<>();
    private final Map<Category, List<CatalogEntry>> byCategory = new EnumMap<>(Category.class);

    public Catalog(@NotNull List<Sorted> items) {
        List<Sorted> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparingInt(Sorted::order).thenComparing(s -> s.entry().id()));
        for (Category category : Category.values()) byCategory.put(category, new ArrayList<>());
        for (Sorted item : sorted) {
            if (byId.putIfAbsent(item.entry().id(), item.entry()) == null) byCategory.get(item.entry().category()).add(item.entry());
        }
        byCategory.replaceAll((category, list) -> List.copyOf(list));
    }

    public @NotNull List<CatalogEntry> of(@NotNull Category category) {
        return byCategory.get(category);
    }

    public @NotNull Optional<CatalogEntry> find(@NotNull String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public @NotNull List<CatalogEntry> all() {
        return List.copyOf(byId.values());
    }

    public int size() {
        return byId.size();
    }
}
