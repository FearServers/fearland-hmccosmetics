package com.hibiscusmc.hmccosmetics.fearland.nametag;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HatHeightTest {

    private static final double DELTA = 1e-3;

    private static String model(double top, String head) {
        return "{\"elements\":[{\"from\":[0,0,0],\"to\":[16," + top + ",16]}],\"display\":{\"head\":" + head + "}}";
    }

    private static double height(Map<String, String> models, String key) {
        return HatHeight.aboveHead(key, k -> models.containsKey(k) ? JsonParser.parseString(models.get(k)).getAsJsonObject() : null);
    }

    @Test
    void lowTallAndScaledHats() {
        // A plain block on the head sits one pixel over it.
        assertEquals(0.0625, height(Map.of("a:b", model(16, "{}")), "a:b"), DELTA);
        // Froggy hat and royal crown, numbers from the pack.
        assertEquals(0.365, height(Map.of("a:b", model(8, "{\"translation\":[0,15.75,1.75],\"scale\":[1.8,1.8,1.8]}")), "a:b"), DELTA);
        assertEquals(0.75, height(Map.of("a:b", model(14, "{\"translation\":[0,16,0.5],\"scale\":[1.6,1.6,1.6]}")), "a:b"), DELTA);
        assertEquals(0.628, NameAboveHatFeature.offset(0.75), DELTA);
        assertEquals(0, NameAboveHatFeature.offset(0.0625), DELTA); // already under the name
    }

    @Test
    void parentGivesWhatTheChildLacksAndNoModelMeansNothing() {
        Map<String, String> models = Map.of(
            "a:child", "{\"parent\":\"a:base\",\"display\":{\"head\":{\"translation\":[0,16,0]}}}",
            "a:base", model(16, "{}"));
        assertEquals(0.6875, height(models, "a:child"), DELTA);
        assertEquals(0, height(models, "a:missing"), DELTA);
    }

    @Test
    void readsTheModelFromAnExternalPackZip(@TempDir Path pack) throws IOException {
        Files.createDirectories(pack.resolve("external_packs"));
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(pack.resolve("external_packs/Catalog.zip")))) {
            zip.putNextEntry(new ZipEntry("assets/hibiscus/models/cosmetics/hat.json"));
            zip.write(model(16, "{}").getBytes());
        }
        JsonObject read = ModelSources.read(pack.toFile(), "hibiscus:cosmetics/hat");
        assertEquals(1, read.getAsJsonArray("elements").size());
        assertNull(ModelSources.read(pack.toFile(), "hibiscus:cosmetics/other"));
    }
}
