package com.hibiscusmc.hmccosmetics.fearland.nametag;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Model files as they are before Nexo builds the pack: {@code Nexo/pack/assets} and {@code Nexo/pack/external_packs}.
 * The built pack.zip renames the models (obfuscation), and not every server keeps one.
 */
final class ModelSources {

    private ModelSources() {
    }

    static @Nullable JsonObject read(@NotNull File pack, @NotNull String key) {
        int colon = key.indexOf(':');
        String path = "assets/" + (colon < 0 ? "minecraft" : key.substring(0, colon)) + "/models/" + key.substring(colon + 1) + ".json";
        try {
            File file = new File(pack, path);
            if (file.isFile()) return parse(Files.newBufferedReader(file.toPath()));
            File[] externals = new File(pack, "external_packs").listFiles();
            if (externals == null) return null;
            for (File external : externals) {
                File loose = new File(external, path);
                if (loose.isFile()) return parse(Files.newBufferedReader(loose.toPath()));
                if (!external.getName().endsWith(".zip")) continue;
                try (ZipFile zip = new ZipFile(external)) {
                    ZipEntry entry = zip.getEntry(path);
                    if (entry != null) return parse(new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8));
                }
            }
        } catch (IOException | RuntimeException e) {
            return null; // unreadable model: the name stays where it was
        }
        return null;
    }

    private static JsonObject parse(Reader reader) throws IOException {
        try (reader) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
