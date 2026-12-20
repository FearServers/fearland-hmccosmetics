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

    /** Upper bounds per wearer: what one aura or one sprinting trail may cost each viewer. */
    private static final int MAX_AURA_DISPLAYS = 12;
    private static final double MAX_AURA_PARTICLES_PER_TICK = 20;
    private static final double MAX_TRAIL_PARTICLES_PER_SECOND = 150;
    /** Sprinting speed, blocks per second: the worst case of a distance-based trail. */
    private static final double SPRINT = 5.6;

    /** Writes the cost table to {@code build/reports/effect-costs.tsv} and checks the limits. */
    @Test
    void trailDisplaysAreReadable() throws IOException {
        ConfigurationNode trails = load("rastros.yml");
        for (var entry : trails.childrenMap().entrySet()) {
            for (ConfigurationNode step : entry.getValue().node("effects").childrenList()) {
                DisplaySpec display = DisplaySpec.parse(step.node("display"));
                if (display == null) continue;
                if (display.type() == DisplaySpec.Type.TEXT) assertEquals(0, display.roll(), "tilted text " + entry.getKey());
                if (display.type() == DisplaySpec.Type.ITEM && display.item().startsWith("minecraft:")) {
                    // a flat model seen edge-on is a streak
                    assertEquals(org.bukkit.entity.Display.Billboard.CENTER, display.billboard(), "flat item " + entry.getKey());
                    assertEquals(0, display.spin(), "flat item " + entry.getKey());
                }
            }
        }
        ConfigurationNode sixSeven = trails.node("rastro_67", "effects").childrenList().getFirst().node("display");
        for (String text : DisplaySpec.parse(sixSeven).variants()) assertTrue(text.endsWith("67"), "a lone digit: " + text);
    }

    @Test
    void everyAuraAndTrailIsWithinItsCostLimits() throws IOException {
        StringBuilder out = new StringBuilder("id\tkind\tdisplays\tparticles_per_tick\tdisplay_packets_per_tick\n");
        for (var entry : load("auras.yml").childrenMap().entrySet()) {
            String id = String.valueOf(entry.getKey());
            ConfigurationNode cosmetic = entry.getValue();
            for (ConfigurationNode layer : cosmetic.node("layers").childrenList()) {
                if (layer.node("particle").virtual()) continue;
                int count = layer.node("particle", "count").getInt(1);
                layer.node("particle").set(null);
                layer.node("particle", "count").set(count);
                layer.node("particle", "sound").set("minecraft:ui.toast.in");
            }
            stripParticle(cosmetic.node("effect"));
            AuraSpec spec = AuraSpec.parse(cosmetic, warning -> fail(id + ": " + warning));
            double particles = 0;
            for (AuraLayer layer : spec.layers()) {
                if (!layer.isDisplay()) particles += layer.count() * Math.min(4, layer.particle().count()) / (double) layer.every();
            }
            if (!spec.effect().isEmpty()) {
                particles += (spec.ring() ? spec.points() : 1) * spec.effect().shape().size() * spec.effect().countPerPoint()
                    / (double) (spec.everyRounds() * AuraFeature.PERIOD);
            }
            out.append(row(id, "aura", spec.entities(), particles, spec.entities() / (double) AuraRig.UPDATE_TICKS));
            assertTrue(spec.entities() <= MAX_AURA_DISPLAYS, id + " displays " + spec.entities());
            assertTrue(particles <= MAX_AURA_PARTICLES_PER_TICK, id + " particles per tick " + particles);
        }
        for (var entry : load("rastros.yml").childrenMap().entrySet()) {
            String id = String.valueOf(entry.getKey());
            ConfigurationNode cosmetic = entry.getValue();
            List<ConfigurationNode> steps = new ArrayList<>(cosmetic.node("effects").childrenList());
            if (steps.isEmpty()) steps.add(cosmetic.node("effect"));
            double emissions = SPRINT / Math.max(0.1, cosmetic.node("min-distance").getDouble(0.5));
            double particles = 0, live = 0, spawns = 0;
            for (ConfigurationNode step : steps) {
                boolean hasParticle = step.node("particle").getString() != null;
                stripParticle(step);
                EffectSpec spec = EffectSpec.parse(step);
                if (hasParticle) particles += spec.shape().size() * spec.countPerPoint() * emissions;
                if (spec.display() != null) {
                    live += spec.displayCount() * emissions * spec.display().life() / 20.0;
                    spawns += spec.displayCount() * emissions;
                }
            }
            double capped = Math.min(EffectDisplays.PER_OWNER, live);
            // spawn, metadata, about three transformation updates and the removal of each display
            out.append(row(id, "trail", (int) Math.ceil(capped), particles / 20, spawns * 6 / 20));
            assertTrue(particles <= MAX_TRAIL_PARTICLES_PER_SECOND, id + " particles per second " + particles);
            assertTrue(live <= EffectDisplays.PER_OWNER, id + " would hit the per-wearer cap: " + live);
        }
        Files.createDirectories(Path.of("build", "reports"));
        Files.writeString(Path.of("build", "reports", "effect-costs.tsv"), out);
    }

    private static String row(String id, String kind, int displays, double particles, double packets) {
        return String.format(Locale.ROOT, "%s\t%s\t%d\t%.1f\t%.1f%n", id, kind, displays, particles, packets);
    }
}
