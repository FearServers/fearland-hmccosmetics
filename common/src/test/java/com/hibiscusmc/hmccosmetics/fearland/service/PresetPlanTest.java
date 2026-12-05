package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.Rarity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PresetPlanTest {

    static CatalogEntry e(String id, Category c) {
        return new CatalogEntry(id, c, id, Rarity.COMUM, 10, Origin.LOJA, "");
    }

    final Map<String, CatalogEntry> catalog = Map.of(
        "a1", e("a1", Category.ACESSORIOS), "a2", e("a2", Category.ACESSORIOS),
        "au", e("au", Category.AURAS), "ul", e("ul", Category.TAG_ULTRA));

    @Test
    void keepsOwnedUsableOnePerCategoryAndDropsUnknownOnes() {
        Set<String> owned = Set.of("a1", "a2", "ul");
        var plan = PresetPlan.compute(List.of("a2", "a1", "gone", "au", "ul"), id -> Optional.ofNullable(catalog.get(id)),
            c -> owned.contains(c.id()) && c.category() != Category.TAG_ULTRA);
        assertEquals(Set.of(Category.ACESSORIOS), plan.keySet()); // au not owned, ul needs Ultra, gone is unknown
        assertEquals("a2", plan.get(Category.ACESSORIOS).id());
    }

    @Test
    void emptyPresetClearsEverything() {
        assertTrue(PresetPlan.compute(List.of(), id -> Optional.empty(), c -> true).isEmpty());
    }
}
