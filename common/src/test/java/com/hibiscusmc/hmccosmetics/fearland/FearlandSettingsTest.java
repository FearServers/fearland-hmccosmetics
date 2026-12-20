package com.hibiscusmc.hmccosmetics.fearland;

import me.lojosho.shaded.configurate.ConfigurationNode;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FearlandSettingsTest {

    private static FearlandSettings of(String... lines) throws IOException {
        String yaml = String.join("\n", lines) + "\n";
        ConfigurationNode root = YamlConfigurationLoader.builder().source(() -> new BufferedReader(new StringReader(yaml))).build().load();
        return FearlandSettings.of(root);
    }

    @Test
    void missingPresetPriceMeansNotForSale() throws IOException {
        assertEquals(-1, of("categories: {}").presetPrice(3));
        assertEquals(-1, of("presets:", "  price:", "    3: 2500").presetPrice(4));
    }

    @Test
    void configuredPricesAreRead() throws IOException {
        FearlandSettings settings = of("presets:", "  price:", "    3: 2500", "    4: 0");
        assertEquals(2500, settings.presetPrice(3));
        assertEquals(0, settings.presetPrice(4));
        assertEquals(0, settings.presetPrice(1));
    }

    @Test
    void negativeOrBrokenPriceIsNotForSale() throws IOException {
        FearlandSettings settings = of("presets:", "  price:", "    3: -5", "    4: abc");
        assertEquals(-1, settings.presetPrice(3));
        assertEquals(-1, settings.presetPrice(4));
    }
}
