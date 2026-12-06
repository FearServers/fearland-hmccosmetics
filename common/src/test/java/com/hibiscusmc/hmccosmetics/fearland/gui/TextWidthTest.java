package com.hibiscusmc.hmccosmetics.fearland.gui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextWidthTest {

    // A card name is wrapped on two lines instead of being cut: "Coroa do Rei Car..." was the old card.
    @Test
    void aLongNameWrapsOnTwoLinesWithoutLosingWords() {
        List<String> lines = TextWidth.lines("Coroa do Rei Carmesim", 80, false, 2);
        assertEquals(2, lines.size());
        assertEquals("Coroa do Rei Carmesim", String.join(" ", lines));
        for (String l : lines) assertTrue(TextWidth.of(l, false) <= 80, l);
    }

    @Test
    void aShortNameStaysOnOneLine() {
        assertEquals(List.of("Baiacu"), TextWidth.lines("Baiacu", 80, false, 2));
    }

    @Test
    void whatDoesNotFitInTheLinesEndsWithDots() {
        List<String> lines = TextWidth.lines("Asas Celestiais do Guardião Eterno da Montanha", 80, true, 2);
        assertEquals(2, lines.size());
        assertTrue(lines.get(1).endsWith("..."), lines.get(1));
        for (String l : lines) assertTrue(TextWidth.of(l, true) <= 80, l);
    }

    @Test
    void aWordWiderThanTheLineIsCut() {
        List<String> lines = TextWidth.lines("Supercalifragilisticoexpialidoso", 40, false, 2);
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).endsWith("...") && TextWidth.of(lines.get(0), false) <= 40);
    }
}
