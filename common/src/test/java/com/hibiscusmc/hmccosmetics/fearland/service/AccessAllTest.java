package com.hibiscusmc.hmccosmetics.fearland.service;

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
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The gate rule of {@code fearland.cosmetics.all}: pure decisions plus the ownership they must never touch. */
class AccessAllTest {

    static final UUID PLAYER = UUID.randomUUID();

    static CatalogEntry entry(String id, Category category, Origin origin, long price) {
        return new CatalogEntry(id, category, id, Rarity.COMUM, price, origin, "");
    }

    static Ownership loaded(String... owned) {
        Ownership ownership = new Ownership();
        ownership.put(PLAYER, new Ownership.Player(Set.of(owned), Map.of(), Set.of()));
        return ownership;
    }

    /** What OwnershipGate.check answers for the entry: refusal == null. */
    static EquipResult refusal(Ownership ownership, CatalogEntry entry, boolean all) {
        return EquipRules.refusal(true, ownership.owns(PLAYER, entry), all, entry.category());
    }

    @Test
    void ownedAndFreeAreAllowedWithoutThePermission() {
        Ownership ownership = loaded("bought");
        assertNull(refusal(ownership, entry("bought", Category.AURAS, Origin.LOJA, 100), false));
        assertNull(refusal(ownership, entry("free", Category.AURAS, Origin.GRATIS, 0), false));
    }

    @Test
    void notOwnedIsRefusedWithoutThePermission() {
        assertEquals(EquipResult.NOT_OWNED, refusal(loaded(), entry("x", Category.AURAS, Origin.LOJA, 100), false));
    }

    @Test
    void allAccessUsesAnyCategoryWithoutOwning() {
        Ownership ownership = loaded();
        for (Category category : Category.values()) {
            assertNull(refusal(ownership, entry("x", category, Origin.VITRINE, 500), true), category.id());
        }
    }

    @Test
    void allAccessDoesNotOverrideACategoryTurnedOffHere() {
        assertEquals(EquipResult.UNAVAILABLE_HERE, EquipRules.refusal(false, false, true, Category.AURAS));
    }

    @Test
    void usingItWritesNoRowAndCountsNothing() {
        Ownership ownership = loaded();
        CatalogEntry entry = entry("x", Category.AURAS, Origin.LOJA, 100);
        assertNull(refusal(ownership, entry, true));
        assertFalse(ownership.hasRow(PLAYER, "x")); // no row: not "comprado", not in the ranking totals
        assertFalse(ownership.owns(PLAYER, entry));
        assertEquals(0, ownership.count(PLAYER, List.of(entry)));
    }

    @Test
    void permissionLostRemovesWhatIsNotOwned() {
        Ownership ownership = loaded("bought");
        CatalogEntry bought = entry("bought", Category.AURAS, Origin.LOJA, 100);
        CatalogEntry borrowed = entry("borrowed", Category.RASTROS, Origin.LOJA, 100);
        CatalogEntry free = entry("free", Category.SALTOS, Origin.GRATIS, 0);
        boolean loadedOwnership = ownership.loaded(PLAYER);
        assertFalse(EquipRules.mustRemove(loadedOwnership, ownership.owns(PLAYER, bought), false));
        assertFalse(EquipRules.mustRemove(loadedOwnership, ownership.owns(PLAYER, free), false));
        assertTrue(EquipRules.mustRemove(loadedOwnership, ownership.owns(PLAYER, borrowed), false));
        assertFalse(EquipRules.mustRemove(loadedOwnership, ownership.owns(PLAYER, borrowed), true)); // still has .all
    }

    @Test
    void anUnloadedPlayerIsNeverStrippedByTheSweep() {
        Ownership ownership = new Ownership(); // store down: nothing loaded
        CatalogEntry paid = entry("paid", Category.AURAS, Origin.LOJA, 100);
        assertFalse(EquipRules.mustRemove(ownership.loaded(PLAYER), ownership.owns(PLAYER, paid), false));
    }
}
