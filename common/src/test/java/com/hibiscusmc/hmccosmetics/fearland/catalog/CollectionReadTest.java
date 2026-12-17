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
    void theCollectionsKeepTheOrderOfTheFile() throws IOException {
        FearlandSettings settings = FearlandSettings.of(YamlConfigurationLoader.builder()
            .buildAndLoadString("collections:\n  67: \"67\"\n  espacial: Espacial\n"));
        assertEquals(List.of("67", "espacial"), List.copyOf(settings.collections().keySet()));
        assertEquals("Espacial", settings.collections().get("espacial"));
    }
}
