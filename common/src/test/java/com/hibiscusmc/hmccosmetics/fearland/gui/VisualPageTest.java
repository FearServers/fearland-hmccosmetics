package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.Sheet;

import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** "Meu visual": every state fits the 380 x 180 body and a place is clickable from its centre to its edges. */
class VisualPageTest {

    private static final DialogArt ART = GuiArt.bundled();
    private static final SampleArt SAMPLES = SampleArt.bundled();

    private static Sheet draw(FakeCosmetics fake, GuiState state) {
        Snapshot snap = Snapshot.collect(fake, null, state, Instant.parse("2026-12-05T12:00:00Z"));
        Sheet sheet = Pages.sheet(ART, state);
        Pages.draw(new Painter(sheet, SAMPLES, Tips.PLAIN, Actions.NONE, snap, state, UUID.randomUUID()));
        assertEquals(List.of(), sheet.problems(), state.toString());
        sheet.build();
        return sheet;
    }

    @Test
    void theOverviewAndEveryPlaceAreSound() {
        for (int pieces : new int[] {0, 3, 40}) {
            FakeCosmetics fake = new FakeCosmetics(pieces);
            fake.balance = 1_000_000_000L;
            GuiState state = GuiState.of(GuiState.Tab.VISUAL);
            draw(fake, state);
            for (Category place : VisualPage.PLACES) {
                draw(fake, state.withPlace(place));
                draw(fake, state.withPlace(place).withPage(99));
            }
        }
    }

    @Test
    void extrasListOnlyWhatIsNotFreeAndEveryPageIsSound() {
        FakeCosmetics fake = new FakeCosmetics(9);
        GuiState extras = GuiState.of(GuiState.Tab.VISUAL).withEquipped(true);
        for (int page : new int[] {0, 1, 99}) draw(fake, extras.withPage(page));
        Snapshot snap = Snapshot.collect(fake, null, extras, Instant.parse("2026-12-05T12:00:00Z"));
        assertTrue(snap.products().stream().noneMatch(c -> c.entry().free() && c.state() != OwnState.EQUIPPED));
        assertTrue(Snapshot.collect(new FakeCosmetics(0), null, extras, Instant.EPOCH).products().isEmpty());
        draw(new FakeCosmetics(0), extras);
    }

    @Test
    void thePlacesAreClickableWhereTheyAreDrawn() {
        Sheet sheet = draw(new FakeCosmetics(3), GuiState.of(GuiState.Tab.VISUAL));
        // the first place, 68 x 48 at 236,26: its centre and its corners
        for (int[] at : new int[][] {{270, 50}, {236, 27}, {303, 70}}) assertNotNull(sheet.clickAt(at[0], at[1]), at[0] + "," + at[1]);
        assertNull(sheet.clickAt(233, 50));
        assertNull(sheet.clickAt(305, 50)); // between the two columns
    }
}
