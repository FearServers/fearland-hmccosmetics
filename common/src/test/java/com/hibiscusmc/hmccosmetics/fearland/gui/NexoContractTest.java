package com.hibiscusmc.hmccosmetics.fearland.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.TextWidth;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The charmap the /cosmeticos dialog bundles and the font the resource pack (Nexo, fearland-server) ships must agree, or the
 * dialog draws the wrong glyphs. The pack is found through {@code FEARLAND_SERVER_DIR} or, in the FearLand
 * workspace, next to the checkouts; a build without the workspace skips the check.
 */
class NexoContractTest {

    static Path fonts() {
        String dir = System.getenv("FEARLAND_SERVER_DIR");
        if (dir != null) return Path.of(dir, "nexo/assets/fearland/font");
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent()) {
            for (String candidate : List.of("fearland-server", "dev/fearland-server")) {
                Path fonts = p.resolve(candidate).resolve("nexo/assets/fearland/font");
                if (Files.isDirectory(fonts)) return fonts;
            }
        }
        return null;
    }

    /** A word wider than a collection card (78 px) is cut in the middle: every cosmetic name must avoid that. */
    @Test
    void noWordOfACosmeticNameIsCutOnACard() throws IOException {
        Path fonts = fonts();
        assumeTrue(fonts != null, "fearland-server not found: set FEARLAND_SERVER_DIR");
        Path servers = fonts.toAbsolutePath().getParent().getParent().getParent().getParent().resolve("servers");
        Pattern name = Pattern.compile("^\\s+item:.*\\bname: \"([^\"]*)\"");
        List<String> cut = new ArrayList<>();
        for (String server : List.of("lobby", "battlepit")) {
            try (Stream<Path> files = Files.list(servers.resolve(server).resolve("plugins/HMCCosmetics/cosmetics"))) {
                for (Path file : files.filter(f -> f.toString().endsWith(".yml")).toList()) {
                    for (String line : Files.readAllLines(file)) {
                        Matcher m = name.matcher(line);
                        if (!m.find()) continue;
                        for (String word : m.group(1).replaceAll("<[^>]*>", "").split(" ")) {
                            if (TextWidth.visible(word, false) > 78) cut.add(server + ": " + word);
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), cut);
    }

    /** A {@code tag} the code cannot read falls back to the default tag, and every color looks the same. */
    @Test
    void everyUltraColorOfTheServerNamesItsOwnTag() throws IOException {
        Path fonts = fonts();
        assumeTrue(fonts != null, "fearland-server not found: set FEARLAND_SERVER_DIR");
        Path server = fonts.toAbsolutePath();
        while (server != null && !Files.isDirectory(server.resolve("servers"))) server = server.getParent();
        assertTrue(server != null, "no servers/ above " + fonts);
        for (String name : new String[] {"lobby", "battlepit"}) {
            Path yml = server.resolve("servers/" + name + "/plugins/HMCCosmetics/cosmetics/tag-ultra.yml");
            assumeTrue(Files.isRegularFile(yml), "tag-ultra.yml left the server (change tags-menu-unico); its code goes in that change");
            Matcher m = Pattern.compile("(?m)^\\s+tag:\\s*\"?([^\"\\r\\n]+)\"?").matcher(Files.readString(yml));
            List<String> glyphs = new ArrayList<>();
            while (m.find()) {
                String glyph = com.hibiscusmc.hmccosmetics.fearland.chat.UltraTags.glyph(m.group(1));
                assertTrue(glyph != null, yml + ": unknown tag " + m.group(1));
                glyphs.add(glyph);
            }
            assertTrue(glyphs.size() > 1, yml + ": no tags");
            assertEquals(glyphs.size(), glyphs.stream().distinct().count(), yml + ": two colors share a tag");
        }
    }

    @Test
    void theUltraTagsAndTheFontsOfThePackAgree() throws IOException {
        Path fonts = fonts();
        assumeTrue(fonts != null, "fearland-server not found: set FEARLAND_SERVER_DIR");
        DialogArt art = GuiArt.ultraTags();
        String name = art.font().value();
        try (Reader font = Files.newBufferedReader(fonts.resolve(name + ".json"))) {
            assertEquals(List.of(), art.problemsAgainst(font));
        }
        for (int dy = 1; dy <= 8; dy++) {
            assertTrue(Files.exists(fonts.resolve(name + "_y" + dy + ".json")), "the shifted font _y" + dy + " is missing from the pack");
        }
    }

    @Test
    void theCharmapAndTheFontOfThePackAgree() throws IOException {
        Path fonts = fonts();
        assumeTrue(fonts != null, "fearland-server not found: set FEARLAND_SERVER_DIR");
        DialogArt art = GuiArt.bundled();
        String name = art.font().value();
        try (Reader font = Files.newBufferedReader(fonts.resolve(name + ".json"))) {
            assertEquals(List.of(), art.problemsAgainst(font));
        }
        for (int dy = 1; dy <= 8; dy++) {
            assertTrue(Files.exists(fonts.resolve(name + "_y" + dy + ".json")), "the shifted font _y" + dy + " is missing from the pack");
            Path text = fonts.resolve(name + "_t" + dy + ".json");
            assertTrue(Files.exists(text), "the text font " + text.getFileName() + " is missing from the pack");
        }
    }
}
