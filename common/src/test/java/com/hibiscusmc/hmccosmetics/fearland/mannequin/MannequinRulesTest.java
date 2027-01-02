package com.hibiscusmc.hmccosmetics.fearland.mannequin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.fearland.core.rarity.Rarity;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MannequinRulesTest {

    private static CatalogEntry entry(String id, Category category, long price, Origin origin) {
        return new CatalogEntry(id, category, id, Rarity.EPICA, price, origin, "");
    }

    private static final Map<String, CatalogEntry> CATALOGUE = Map.of(
        "asas", entry("asas", Category.MOCHILA, 1400, Origin.LOJA),
        "coroa", entry("coroa", Category.CHAPEU, 0, Origin.EVENTO),
        "ola", entry("ola", Category.ENTRADA, 500, Origin.LOJA));
    private static final Function<String, Optional<CatalogEntry>> FIND = id -> Optional.ofNullable(CATALOGUE.get(id));

    @Test
    void showsTheShowcaseSlotOrTheChosenId() {
        assertEquals("asas", MannequinRules.resolve("vitrine:2", List.of("ola", "asas"), FIND).entry().id());
        assertEquals("asas", MannequinRules.resolve("asas", List.of(), FIND).entry().id());
    }

    @Test
    void staysEmptyAndSaysWhy() {
        for (String source : List.of("vitrine:3", "vitrine:9", "sumiu", "coroa", "ola")) {
            var resolved = MannequinRules.resolve(source, List.of("asas"), FIND);
            assertNull(resolved.entry(), source);
            assertNotNull(resolved.problem(), source);
        }
    }

    @Test
    void everyCategoryHasAnAnswer() {
        for (Category category : Category.values()) MannequinRules.look(category);
        assertNull(MannequinRules.look(Category.PLANADORES));
        assertEquals(MannequinRules.Look.BACK, MannequinRules.look(Category.MOCHILA));
    }

    @Test
    void configurationSurvivesWriteAndRead() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("mundo: lobby\nmanequins:\n  1: { x: 30.5, y: -15.0, z: -31.5, yaw: 0.0, mostra: \"vitrine:1\" }\n  2: { x: 1 }\n");
        MannequinConfig read = MannequinConfig.read(yaml);
        assertEquals(java.util.Set.of(1), read.slots().keySet());
        MannequinConfig changed = read.with(3, new MannequinConfig.Slot(1, 2, 3, 90f, "asas"));
        YamlConfiguration again = new YamlConfiguration();
        again.loadFromString(changed.write());
        assertEquals(changed, MannequinConfig.read(again));
        assertTrue(MannequinHologram.nameScale("Cabeça de Dragão do Aether") < MannequinHologram.nameScale("Asas"));
    }
}
