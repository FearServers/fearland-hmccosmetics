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
    void theShopIsSoundAndBuyingAsksFirst() {
        FakeCosmetics fake = new FakeCosmetics(9);
        GuiState shop = GuiState.of(GuiState.Tab.LOJA);
        for (long balance : new long[] {0, 1_000_000_000L}) {
            fake.balance = balance;
            for (int i = 0; i < 4; i++) {
                draw(fake, shop.withShopIndex(i));
                draw(fake, shop.withShopIndex(i).withConfirm(Confirm.buy("coroa_rei", "Coroa do Rei", 3000)));
            }
        }
        fake.states.put("coroa_rei", OwnState.LOCKED);
        Sheet sheet = draw(fake, shop);
        assertNotNull(sheet.clickAt(236, 154)); // Comprar, edges and centre
        assertNotNull(sheet.clickAt(373, 170));
        assertNotNull(sheet.clickAt(305, 162));
        fake.balance = 0;
        // without balance the same button opens the Cash store
        assertEquals(net.kyori.adventure.text.event.ClickEvent.Action.OPEN_URL, draw(fake, shop).clickAt(305, 162).action());
    }

    @Test
    void thePlacesAreClickableWhereTheyAreDrawn() {
        Sheet sheet = draw(new FakeCosmetics(3), GuiState.of(GuiState.Tab.VISUAL));
        // the first place, 68 x 48 at 236,26: its centre and its corners
        for (int[] at : new int[][] {{270, 50}, {236, 27}, {303, 70}}) assertNotNull(sheet.clickAt(at[0], at[1]), at[0] + "," + at[1]);
        assertNull(sheet.clickAt(233, 50));
        assertNull(sheet.clickAt(305, 50)); // between the two columns
    }

    @Test
    void theAlbumShowsEveryPieceOfTheOnlyCollectionAndOpensOne() {
        FakeCosmetics fake = new FakeCosmetics(2);
        fake.collections.put("horn", "Horn");
        fake.states.put("coroa_rei", com.hibiscusmc.hmccosmetics.fearland.model.OwnState.LOCKED);
        for (int n : new int[]{1, 9, 12, 13, 18, 19, 27, 28}) {
            var list = fake.catalog.get(com.hibiscusmc.hmccosmetics.fearland.model.Category.CHAPEU);
            list.clear();
            fake.catalog.values().forEach(java.util.List::clear);
            for (int i = 0; i < n; i++) {
                String id = "horn_" + i;
                list.add(new com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry(id, com.hibiscusmc.hmccosmetics.fearland.model.Category.CHAPEU,
                        "Peça " + i, br.fearland.core.rarity.Rarity.LENDARIA, 0, com.hibiscusmc.hmccosmetics.fearland.model.Origin.CAIXA,
                        "x", "horn", null));
                fake.states.put(id, com.hibiscusmc.hmccosmetics.fearland.model.OwnState.values()[i % 2]);
            }
            for (int page = 0; page < 2; page++) {
                var sheet = draw(fake, GuiState.of(GuiState.Tab.COLECAO).withPage(page));
                assertEquals(java.util.List.of(), sheet.problems(), n + " pieces, page " + page);
            }
            var detail = draw(fake, GuiState.of(GuiState.Tab.COLECAO).withCollection("horn").withDetail("horn_0"));
            assertEquals(java.util.List.of(), detail.problems(), "piece of " + n);
        }
    }

    @Test
    void bedrockGetsAListThatOnlyOffersWhatCanBeDone() {
        FakeCosmetics fake = new FakeCosmetics(3);
        GuiState places = GuiState.of(GuiState.Tab.VISUAL);
        Instant now = Instant.parse("2026-12-05T12:00:00Z");
        var root = BedrockList.options(Actions.NONE, Snapshot.collect(fake, null, places, now), places);
        assertEquals(VisualPage.PLACES.size() + 1 + 3, root.size()); // places, Extras, Loja, Coleção and Chat
        GuiState hats = places.withPlace(Category.CHAPEU);
        Snapshot snap = Snapshot.collect(fake, null, hats, now);
        long owned = snap.cards().stream().filter(c -> c.state() != OwnState.LOCKED).count();
        assertEquals(owned + 1, BedrockList.options(Actions.NONE, snap, hats).size()); // and Voltar
        assertTrue(BedrockList.is(new UUID(0, 7)));
        assertTrue(!BedrockList.is(UUID.randomUUID()));
    }

    @Test
    void bedrockKeepsChatCosmeticsAndPresetsUsable() {
        FakeCosmetics fake = new FakeCosmetics(3);
        fake.presets = new java.util.ArrayList<>(List.of(
                new com.hibiscusmc.hmccosmetics.fearland.model.PresetView(1, "1", true, false, 0, List.of("coroa_rei")),
                new com.hibiscusmc.hmccosmetics.fearland.model.PresetView(3, "3", false, true, 2000, List.of())));
        Instant now = Instant.parse("2026-12-05T12:00:00Z");
        for (GuiState.Tab tab : List.of(GuiState.Tab.CHAT, GuiState.Tab.PRESETS)) {
            GuiState state = GuiState.of(tab);
            var options = BedrockList.options(Actions.NONE, Snapshot.collect(fake, null, state, now), state);
            assertTrue(options.size() > 4, tab + " offers more than the way out");
        }
        GuiState asking = GuiState.of(GuiState.Tab.PRESETS).withConfirm(Confirm.unlock(3, 2000));
        Snapshot snap = Snapshot.collect(fake, null, asking, now);
        assertEquals(2, BedrockList.options(Actions.NONE, snap, asking).size()); // Confirmar and Voltar
        assertTrue(BedrockList.lines(snap, asking).getFirst().contains("3"));
    }

    @Test
    void aFreeExtraAloneShowsNoExtrasSlot() {
        FakeCosmetics fake = new FakeCosmetics(0);
        var aura = new com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry("livre", Category.AURAS, "Livre",
                br.fearland.core.rarity.Rarity.COMUM, 0, com.hibiscusmc.hmccosmetics.fearland.model.Origin.GRATIS, "x", null, null);
        fake.catalog.get(Category.AURAS).add(aura);
        fake.states.put("livre", OwnState.EQUIPPED);
        GuiState state = GuiState.of(GuiState.Tab.VISUAL);
        assertTrue(!Snapshot.collect(fake, null, state, Instant.EPOCH).hasExtras());
    }

    @Test
    void aShopCardIsClickedExactlyWhereItIsPainted() {
        var sheet = draw(new FakeCosmetics(3), GuiState.of(GuiState.Tab.LOJA));
        for (int y : ShopPage.CARD_Y) assertEquals(0, y % 9);
        assertTrue(sheet.areas().stream().filter(a -> a.width() == ShopPage.CARD_W).allMatch(a -> a.line() >= 3));
    }

    @Test
    void everyVisibleCollectionIsReachableAndAPieceKeepsItsPage() {
        FakeCosmetics fake = new FakeCosmetics(0);
        fake.catalog.values().forEach(java.util.List::clear);
        for (int i = 0; i < 10; i++) {
            fake.collections.put("c" + i, "C" + i);
            var e = new com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry("p" + i, Category.CHAPEU, "P" + i,
                    br.fearland.core.rarity.Rarity.COMUM, 0, com.hibiscusmc.hmccosmetics.fearland.model.Origin.CAIXA, "x", "c" + i, null);
            fake.catalog.get(Category.CHAPEU).add(e);
            fake.states.put(e.id(), OwnState.OWNED);
        }
        assertTrue(plain(draw(fake, GuiState.of(GuiState.Tab.COLECAO).withPage(1))).contains("C9"));
        GuiState piece = GuiState.of(GuiState.Tab.COLECAO).withCollection("c1").withPage(1).withDetail("p1");
        assertEquals(1, piece.withDetail(null).page());
    }

    private static String plain(Sheet sheet) {
        StringBuilder b = new StringBuilder();
        for (Painter.Seg s : Painter.flatten(sheet.build())) b.append(s.text());
        return b.toString();
    }

    @Test
    void extrasShowTheFourStatesAndTheCapsulesToActivate() {
        FakeCosmetics fake = new FakeCosmetics(0);
        String[] ids = {"nova", "ligada", "parada", "sempre"};
        OwnState[] states = {OwnState.LOCKED, OwnState.EQUIPPED, OwnState.OWNED, OwnState.OWNED};
        for (int i = 0; i < ids.length; i++) {
            fake.catalog.get(Category.AURAS).add(new com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry(ids[i], Category.AURAS, ids[i],
                    br.fearland.core.rarity.Rarity.RARA, 0, com.hibiscusmc.hmccosmetics.fearland.model.Origin.EVENTO, "x", null, null));
            fake.states.put(ids[i], states[i]);
        }
        fake.capsules.put("nova", new com.hibiscusmc.hmccosmetics.fearland.model.Capsule(2, 0, 36_000));
        fake.capsules.put("ligada", new com.hibiscusmc.hmccosmetics.fearland.model.Capsule(1, 7 * 3600 + 1200, 36_000));
        fake.capsules.put("parada", new com.hibiscusmc.hmccosmetics.fearland.model.Capsule(0, 540));
        GuiState extras = GuiState.of(GuiState.Tab.VISUAL).withEquipped(true);
        String first = plain(draw(fake, extras.withSelected("nova")));
        assertTrue(first.contains("Cápsula, 10h"), first);
        assertTrue(first.contains("Ativar cápsula"), first);
        assertTrue(first.contains("Ativo, 7h 20m"), first);
        assertTrue(first.contains("Desligado, 9m"), first);
        assertTrue(plain(draw(fake, extras.withSelected("ligada"))).contains("+10h"));
        assertTrue(plain(draw(fake, extras.withPage(1).withSelected("sempre"))).contains("Ligar"));
        assertTrue(plain(draw(fake, GuiState.of(GuiState.Tab.VISUAL))).contains("3")); // capsules still to activate
    }
}
