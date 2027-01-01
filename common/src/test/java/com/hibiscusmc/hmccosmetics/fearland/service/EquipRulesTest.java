package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.EquipResult;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.Rarity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class EquipRulesTest {

    @Test
    void categoryOffBeatsEverything() {
        assertEquals(EquipResult.UNAVAILABLE_HERE, EquipRules.refusal(false, true, Category.AURAS, true));
        assertEquals(EquipResult.UNAVAILABLE_HERE, EquipRules.refusal(false, false, Category.TAG_ULTRA, false));
    }

    @Test
    void notOwnedIsRefusedBeforeUltra() {
        assertEquals(EquipResult.NOT_OWNED, EquipRules.refusal(true, false, Category.TAG_ULTRA, false));
    }

    @Test
    void ultraTagNeedsUltraButOtherCategoriesDoNot() {
        assertEquals(EquipResult.REQUIRES_ULTRA, EquipRules.refusal(true, true, Category.TAG_ULTRA, false));
        assertNull(EquipRules.refusal(true, true, Category.TAG_ULTRA, true));
        assertNull(EquipRules.refusal(true, true, Category.AURAS, false));
    }

    @Test
    void hatBackpackAndHandHaveNoRivals() {
        for (Category category : List.of(Category.CHAPEU, Category.MOCHILA, Category.MAO)) {
            assertEquals(List.of(), EquipRules.rivals(category, category.slots().getFirst()));
            assertEquals("acessorios", category.settingsKey());
        }
    }

    @Test
    void unloadedPlayerOwnsOnlyFreeCosmetics() {
        Ownership ownership = new Ownership();
        UUID player = UUID.randomUUID();
        CatalogEntry paid = new CatalogEntry("hat", Category.CHAPEU, "Chapeu", Rarity.RARA, 500, Origin.LOJA, "");
        CatalogEntry free = new CatalogEntry("f", Category.AURAS, "F", Rarity.COMUM, 0, Origin.GRATIS, "");
        assertFalse(ownership.owns(player, paid));
        assertEquals(true, ownership.owns(player, free));
        ownership.put(player, new Ownership.Player(Set.of("hat"), Map.of(), Set.of()));
        assertEquals(true, ownership.owns(player, paid));
    }
}
