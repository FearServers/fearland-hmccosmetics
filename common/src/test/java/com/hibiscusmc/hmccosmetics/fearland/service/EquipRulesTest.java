package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.EquipResult;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import br.fearland.core.rarity.Rarity;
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
        assertEquals(EquipResult.UNAVAILABLE_HERE, EquipRules.refusal(false, true, Category.AURAS));
        assertEquals(EquipResult.UNAVAILABLE_HERE, EquipRules.refusal(false, false, Category.AURAS));
    }

    @Test
    void notOwnedIsRefused() {
        assertEquals(EquipResult.NOT_OWNED, EquipRules.refusal(true, false, Category.AURAS));
        assertNull(EquipRules.refusal(true, true, Category.AURAS));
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

    @Test
    void aVipCosmeticFollowsTheActiveVipAndNeverAStoredRow() {
        var vip = com.hibiscusmc.hmccosmetics.fearland.model.Origin.VIP;
        var shop = com.hibiscusmc.hmccosmetics.fearland.model.Origin.LOJA;
        org.junit.jupiter.api.Assertions.assertFalse(EquipRules.owned(vip, true, false));
        org.junit.jupiter.api.Assertions.assertTrue(EquipRules.owned(vip, false, true));
        org.junit.jupiter.api.Assertions.assertFalse(EquipRules.owned(shop, false, true));
    }
}
