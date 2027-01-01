package com.hibiscusmc.hmccosmetics.fearland.catalog;

import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** {@code collection} of a cosmetic, {@code fearland.yml > collections} and the unsold event cosmetics. */
class CollectionReadTest {

    private static CatalogEntry read(String yaml) throws IOException {
        return CatalogReader.read("x", Category.AURAS, YamlConfigurationLoader.builder().buildAndLoadString(yaml), "X",
            CatalogReader.Problems.NONE);
    }

    @Test
    void theCollectionIsReadAsTextAndAnEventCosmeticIsNotSold() throws IOException {
        CatalogEntry entry = read("{price: 0, origin: evento, collection: 404}");
        assertEquals("404", entry.collection());
        assertEquals(Origin.EVENTO, entry.origin());
        assertFalse(entry.sold());
        assertFalse(entry.free());
        assertNull(read("{price: 0}").collection());
    }

    @Test
    void onlyTheCollectionsMarkedForTheMenuAreNamed() throws IOException {
        FearlandSettings settings = FearlandSettings.of(YamlConfigurationLoader.builder().buildAndLoadString(
            "collections:\n  67: {name: \"67\", menu: true}\n  horn: {name: Horn, menu: true}\n"
                + "  real: {name: Real, menu: false}\n  espacial: Espacial\n"));
        assertEquals(List.of("67", "horn"), List.copyOf(settings.collections().keySet()));
        assertEquals("Horn", settings.collections().get("horn"));
    }

    @Test
    void aCrateCosmeticIsNotSoldAndTheShowcaseTakesNoCollectionNorExtra() throws IOException {
        CatalogEntry crate = read("{price: 500, origin: caixa}");
        assertEquals(Origin.CAIXA, crate.origin());
        assertFalse(crate.sold());
        CatalogEntry loose = CatalogReader.read("h", Category.CHAPEU,
            YamlConfigurationLoader.builder().buildAndLoadString("{price: 500}"), "H", CatalogReader.Problems.NONE);
        assertTrue(loose.showcased());
        assertFalse(read("{price: 500}").showcased()); // an aura
        assertTrue(CatalogReader.read("v", Category.VITORIA, YamlConfigurationLoader.builder()
            .buildAndLoadString("{price: 500, origin: vitrine}"), "V", CatalogReader.Problems.NONE).showcased());
        assertFalse(CatalogReader.read("r", Category.CHAPEU, YamlConfigurationLoader.builder()
            .buildAndLoadString("{price: 500, collection: real}"), "R", CatalogReader.Problems.NONE).showcased());
    }
}
