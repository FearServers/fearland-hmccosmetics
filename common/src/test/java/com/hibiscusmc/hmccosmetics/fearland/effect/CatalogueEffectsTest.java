package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.shaded.configurate.ConfigurationNode;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.bukkit.Particle;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The real aura and trail catalogue of the fearland-server checkout ({@code FEARLAND_SERVER_DIR}). The particle
 * registry needs a server, so particle names are checked against the enum and left out of the parse.
 */
class CatalogueEffectsTest {

    private static final List<String> SERVERS = List.of("lobby", "smp", "practice");

    private static Path cosmetics(String server, String file) {
        String dir = System.getenv("FEARLAND_SERVER_DIR");
        assumeTrue(dir != null, "set FEARLAND_SERVER_DIR");
        return Path.of(dir, "servers", server, "plugins", "HMCCosmetics", "cosmetics", file);
    }

    private static ConfigurationNode load(String file) throws IOException {
        return YamlConfigurationLoader.builder().path(cosmetics("lobby", file)).build().load();
    }

    @Test
    void theThreeServersShareTheEffectCatalogue() throws IOException {
        for (String file : List.of("auras.yml", "rastros.yml")) {
            String lobby = Files.readString(cosmetics("lobby", file));
            for (String server : SERVERS) assertEquals(lobby, Files.readString(cosmetics(server, file)), server + " " + file);
        }
    }

    /** Checks the particle name and takes the particle out, so the rest parses without a server. */
    private static void stripParticle(ConfigurationNode node) throws IOException {
        String name = node.node("particle").getString();
        if (name == null) return;
        Particle.valueOf(name.toUpperCase(Locale.ROOT));
        node.node("particle").set(null);
        node.node("sound").set("minecraft:ui.toast.in");
    }

    @Test
    void everyAuraParsesWithoutWarningsAndWithinItsEntityBudget() throws IOException {
        List<String> ids = new ArrayList<>();
        for (var entry : load("auras.yml").childrenMap().entrySet()) {
            String id = String.valueOf(entry.getKey());
            ConfigurationNode cosmetic = entry.getValue();
            ids.add(id);
            stripParticle(cosmetic.node("effect"));
            for (ConfigurationNode layer : cosmetic.node("layers").childrenList()) {
                if (layer.node("particle").virtual()) continue;
                Particle.valueOf(layer.node("particle", "particle").getString("").toUpperCase(Locale.ROOT));
                layer.node("particle").set(null);
                layer.node("particle", "sound").set("minecraft:ui.toast.in");
            }
            List<String> warnings = new ArrayList<>();
            AuraSpec spec = AuraSpec.parse(cosmetic, warnings::add);
            assertEquals(List.of(), warnings, id);
            assertFalse(spec.isEmpty(), id);
        }
        assertTrue(ids.containsAll(List.of("buraco_negro", "aura_67", "aura_mil", "infernal", "satelite", "eletricidade",
            "angelical", "aura_glitch", "cerebro_fritando", "aura_galaxia")), ids.toString());
    }

    @Test
    void everyTrailStepParses() throws IOException {
        List<String> ids = new ArrayList<>();
        for (var entry : load("rastros.yml").childrenMap().entrySet()) {
            String id = String.valueOf(entry.getKey());
            ConfigurationNode cosmetic = entry.getValue();
            ids.add(id);
            List<ConfigurationNode> steps = new ArrayList<>(cosmetic.node("effects").childrenList());
            if (steps.isEmpty()) steps.add(cosmetic.node("effect"));
            for (ConfigurationNode step : steps) {
                stripParticle(step);
                assertFalse(EffectSpec.parse(step).isEmpty(), id);
            }
        }
        assertTrue(ids.containsAll(List.of("rastro_67", "rastro_ezz", "rastro_gg", "rastro_l", "rastro_w", "rastro_404",
            "rastro_zzz", "rastro_duvidas", "rastro_cash", "rastro_pegadas", "rastro_glitch", "rastro_horn")), ids.toString());
    }
}
