package com.hibiscusmc.hmccosmetics.fearland.gui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CDR-12: every text of the pages is in the config, in Brazilian Portuguese. */
class TextsTest {

    private static final Path GUI = Path.of("src/main/java/com/hibiscusmc/hmccosmetics/fearland/gui");

    @Test
    void everyKeyAskedInTheCodeExists() throws IOException {
        Pattern call = Pattern.compile("Texts\\.t\\(\\s*\"([^\"]+)\"");
        Set<String> missing = new HashSet<>();
        try (Stream<Path> files = Files.list(GUI)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = call.matcher(Files.readString(f));
                while (m.find()) if (!m.group(1).endsWith(".") && !Texts.has(m.group(1))) missing.add(f.getFileName() + ":" + m.group(1));
            }
        }
        assertEquals(Set.of(), missing);
    }

    @Test
    void placeholdersAreFilled() {
        assertEquals("Você comprou Coroa.", Texts.t("gui.aviso.comprou", "Coroa"));
        assertEquals("gui.nao.existe", Texts.t("gui.nao.existe"));
    }

    @Test
    void noEuropeanPortugueseInTheTexts() {
        // forms of the 2nd person singular and verbs the Brazilian text does not use
        Pattern pt = Pattern.compile("(?iU)\\b(tua|teu|tuas|teus|tens|escolhe|equipa|guarda|compraste|ficas|tenta|contacta|cá)\\b");
        for (var e : Texts.all().entrySet()) {
            assertFalse(pt.matcher(e.getValue()).find(), e.getKey() + " -> " + e.getValue());
        }
        assertTrue(Texts.all().size() > 100);
    }
}
