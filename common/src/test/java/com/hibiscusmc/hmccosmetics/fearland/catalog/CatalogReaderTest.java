package com.hibiscusmc.hmccosmetics.fearland.catalog;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.Rarity;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogReaderTest {

    static ConfigurationNode yaml(String text) throws IOException {
        return YamlConfigurationLoader.builder().source(() -> new java.io.BufferedReader(new java.io.StringReader(text))).build().load();
    }

    @Test
    void readsAllKeys() throws IOException {
        ConfigurationNode node = yaml("rarity: Épica\nprice: 1200\norigin: vitrine\nname: Chapéu\ndescription: Um chapéu\norder: 3\n");
        CatalogEntry e = CatalogReader.read("hat", Category.ACESSORIOS, node, "Item", CatalogReader.Problems.NONE);
        assertEquals(Rarity.EPICA, e.rarity());
        assertEquals(1200, e.price());
        assertEquals(Origin.VITRINE, e.origin());
        assertEquals("Chapéu", e.name());
        assertEquals("Um chapéu", e.description());
        assertEquals(3, CatalogReader.order(node));
    }

    @Test
    void defaultsFollowThePrice() throws IOException {
        CatalogEntry sold = CatalogReader.read("a", Category.AURAS, yaml("price: 50\n"), null, CatalogReader.Problems.NONE);
        CatalogEntry unsold = CatalogReader.read("b", Category.AURAS, yaml("rarity: rara\n"), "Nome do item", CatalogReader.Problems.NONE);
        assertEquals(Origin.LOJA, sold.origin());
        assertEquals("a", sold.name());
        assertEquals(Origin.EVENTO, unsold.origin());
        assertEquals("Nome do item", unsold.name());
        assertEquals(Integer.MAX_VALUE, CatalogReader.order(yaml("rarity: rara\n")));
    }

    @Test
    void badValuesAreReportedNotFatal() throws IOException {
        List<String> problems = new ArrayList<>();
        CatalogEntry e = CatalogReader.read("x", Category.KILL, yaml("rarity: mitica\nprice: muito\norigin: ???\n"), null, problems::add);
        assertEquals(Rarity.COMUM, e.rarity());
        assertEquals(0, e.price());
        assertEquals(3, problems.size());
        assertTrue(e.price() == 0 && !e.sold());
    }
}
