package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.TextWidth;

import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PainterTest {

    /** A gradient colors every character apart: a word must not break between two of its characters. */
    @Test
    void wrapsWholeWordsAcrossPerCharacterSegments() {
        List<Painter.Seg> segs = new ArrayList<>();
        String text = "FLVisual: Olá, FearLand!";
        for (int i = 0; i < text.length(); i++) {
            segs.add(new Painter.Seg(String.valueOf(text.charAt(i)), TextColor.color(i * 9, 0, 0), false));
        }
        int max = TextWidth.of("FLVisual: Olá, Fea", false);

        List<List<Painter.Seg>> rows = Painter.rows(segs, max, 3);

        assertEquals(List.of("FLVisual: Olá,", "FearLand!"), rows.stream().map(PainterTest::joined).toList());
    }

    @Test
    void cutsAWordWiderThanTheRow() {
        List<Painter.Seg> segs = List.of(new Painter.Seg("Supercalifragilístico", TextColor.color(0xFFFFFF), false));
        int max = TextWidth.of("Super", false);

        List<List<Painter.Seg>> rows = Painter.rows(segs, max, 2);

        assertEquals(List.of(TextWidth.fit("Supercalifragilístico", max, false)), rows.stream().map(PainterTest::joined).toList());
    }

    private static String joined(List<Painter.Seg> row) {
        StringBuilder b = new StringBuilder();
        for (Painter.Seg s : row) b.append(s.text());
        return b.toString();
    }
}
