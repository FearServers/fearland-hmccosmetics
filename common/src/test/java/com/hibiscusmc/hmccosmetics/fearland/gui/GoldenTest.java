package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.paper.dialog.DialogArt;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.junit.jupiter.api.Test;

/**
 * Fingerprint of the drawn body of every page state: the engine moved to the API must draw exactly what it drew
 * before. {@code GOLDEN_WRITE=path} rewrites the file (review the diff); otherwise the test compares.
 */
class GoldenTest {

    private static final DialogArt ART = GuiArt.bundled();
    private static final SampleArt SAMPLES = SampleArt.bundled();
    private static final Instant NOW = Instant.parse("2026-12-05T12:00:00Z");

    static String fingerprint(Component c) {
        StringBuilder out = new StringBuilder();
        walk(c, out);
        return out.toString();
    }

    private static void walk(Component c, StringBuilder out) {
        out.append('{').append(c.getClass().getSimpleName()).append(':');
        if (c instanceof net.kyori.adventure.text.TextComponent t) out.append(t.content().replace("\n", "\\n"));
        out.append('|').append(c.font()).append('|').append(c.color()).append('|').append(c.shadowColor());
        out.append('|').append(c.decorations());
        ClickEvent<?> click = c.clickEvent();
        if (click != null) out.append("|click:").append(click.action());
        HoverEvent<?> hover = c.hoverEvent();
        if (hover != null) out.append("|hover:").append(hover.action());
        for (Component child : c.children()) walk(child, out);
        out.append('}');
    }

    private static Component body(FakeCosmetics fake, GuiState state) {
        Snapshot snap = Snapshot.collect(fake, null, state, NOW);
        Sheet sheet = Pages.sheet(ART, state);
        Pages.draw(new Painter(sheet, SAMPLES, Tips.PLAIN, Actions.NONE, snap, state, UUID.randomUUID()));
        return sheet.build();
    }

    private static List<String> lines() throws Exception {
        List<String> out = new ArrayList<>();
        FakeCosmetics fake = new FakeCosmetics(14);
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        record Case(String name, GuiState state) {}
        List<Case> cases = new ArrayList<>();
        for (Category c : Category.values()) {
            for (boolean only : new boolean[]{false, true}) {
                for (int page = 0; page < 3; page++) {
                    cases.add(new Case("col " + c + " only=" + only + " p=" + page,
                            GuiState.of(GuiState.Tab.COLECAO).withCategory(c).withOnlyOwned(only).withPage(page)));
                }
            }
        }
        for (int i = 0; i < 4; i++) cases.add(new Case("loja " + i, GuiState.of(GuiState.Tab.LOJA).withShopIndex(i)));
        cases.add(new Case("preset", GuiState.of(GuiState.Tab.PRESETS)));
        cases.add(new Case("confirm buy", GuiState.of(GuiState.Tab.LOJA).withConfirm(Confirm.buy("chapeu_0", "Acessórios 0", 500))));
        cases.add(new Case("confirm unlock", GuiState.of(GuiState.Tab.PRESETS).withConfirm(Confirm.unlock(3, 5000))));
        cases.add(new Case("confirm update", GuiState.of(GuiState.Tab.PRESETS).withConfirm(Confirm.update(1))));
        for (int rank : new int[]{1, 8, 11, 75, 150}) {
            Ranking r = FakeCosmetics.ranking(150, rank);
            for (int start : new int[]{0, 5, TopModel.ownPage(r)}) {
                cases.add(new Case("top #" + rank + " s=" + start,
                        GuiState.of(GuiState.Tab.TOP).withTopStart(start).withRanking(r)));
            }
        }
        for (Case c : cases) {
            String f = fingerprint(body(fake, c.state()));
            out.add(c.name() + " " + HexFormat.of().formatHex(sha.digest(f.getBytes(StandardCharsets.UTF_8))));
        }
        return out;
    }

    @Test
    void everyPageStateDrawsWhatItDrewBefore() throws Exception {
        List<String> now = lines();
        String write = System.getenv("GOLDEN_WRITE");
        if (write != null) {
            Files.write(Path.of(write), now);
            return;
        }
        try (InputStream in = GoldenTest.class.getResourceAsStream("/golden/cosmetics-bodies.txt")) {
            List<String> expected = List.of(new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\r?\n"));
            // the drawn lines are in the message: an intended change copies them into the resource
            assertEquals(expected, now, () -> "drawn now:\n" + String.join("\n", now) + "\n:end\n");
        }
    }
}
