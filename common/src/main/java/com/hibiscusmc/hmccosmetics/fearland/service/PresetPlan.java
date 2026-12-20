package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import org.jetbrains.annotations.NotNull;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What applying a preset equips: from the saved ids, the ones that still exist, that the player may use now (owned,
 * category on here, Ultra when needed), at most one per category (the first saved wins). Every other category is
 * cleared when the plan is applied, so a preset is a complete outfit.
 */
public final class PresetPlan {

    private PresetPlan() {
    }

    public static @NotNull Map<Category, CatalogEntry> compute(@NotNull List<String> saved,
                                                              @NotNull Function<String, Optional<CatalogEntry>> catalog,
                                                              @NotNull Predicate<CatalogEntry> usable) {
        Map<Category, CatalogEntry> plan = new EnumMap<>(Category.class);
        for (String id : saved) {
            Optional<CatalogEntry> entry = catalog.apply(id);
            if (entry.isEmpty() || plan.containsKey(entry.get().category()) || !usable.test(entry.get())) continue;
            plan.put(entry.get().category(), entry.get());
        }
        return plan;
    }
}
