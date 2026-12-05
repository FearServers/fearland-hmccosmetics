package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.service.LegacyImport.Requirement;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LegacyImportTest {

    final List<Requirement> catalog = List.of(
        new Requirement("hat", null, "fearland.cosmetics.hat"),
        new Requirement("wings", "fearland.cosmetics.cat.back", "fearland.cosmetics.wings"),
        new Requirement("cat_only", "fearland.cosmetics.cat.aura", null));

    @Test
    void wildcardsImportNothing() {
        assertEquals(List.of(), LegacyImport.select(catalog, Set.of("*", "fearland.cosmetics.*", "fearland.cosmetics.cat.*")));
    }

    @Test
    void exactNodesImportTheirCosmetic() {
        assertEquals(List.of("hat"), LegacyImport.select(catalog, Set.of("fearland.cosmetics.hat")));
    }

    @Test
    void bothNodesAreRequiredWhenBothAreSet() {
        assertEquals(List.of(), LegacyImport.select(catalog, Set.of("fearland.cosmetics.wings")));
        assertEquals(List.of("wings"), LegacyImport.select(catalog, Set.of("fearland.cosmetics.wings", "fearland.cosmetics.cat.back")));
    }

    @Test
    void categoryOnlyCosmeticNeedsTheCategoryNode() {
        assertEquals(List.of("cat_only"), LegacyImport.select(catalog, Set.of("fearland.cosmetics.cat.aura")));
    }

    @Test
    void noNodesImportNothing() {
        assertEquals(List.of(), LegacyImport.select(catalog, Set.of()));
    }
}
